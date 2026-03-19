/**
 * Pulls well-known public time-series datasets and loads them into the
 * workbench database.  Safe to re-run: existing rows for each dataset are
 * replaced rather than duplicated.
 *
 * Usage:
 *   deno task ingest
 */

import postgres from "postgres";
import { unzipSync } from "fflate";

// region Environment

async function loadEnv(): Promise<Record<string, string>> {
  const defaults: Record<string, string> = {
    DB_HOST: "localhost",
    DB_PORT: "5432",
    DB_NAME: "workbench",
    DB_USER: "workbench",
    DB_PASSWORD: "workbench",
  };
  try {
    const text = await Deno.readTextFile(".env");
    for (const line of text.split("\n")) {
      const t = line.trim();
      if (!t || t.startsWith("#")) continue;
      const eq = t.indexOf("=");
      if (eq > 0) defaults[t.slice(0, eq).trim()] = t.slice(eq + 1).trim();
    }
  } catch { /* no .env — use defaults */ }
  return defaults;
}

// endregion

// region Helpers

type Sql = ReturnType<typeof postgres>;
type Point = [number, number]; // [x, y]

/** Converts any ISO-8601 timestamp string to a floating-point decimal year. */
function toDecimalYear(iso: string): number {
  const d = new Date(iso);
  if (isNaN(d.getTime())) throw new Error(`Invalid date: ${iso}`);
  const year = d.getUTCFullYear();
  const start = Date.UTC(year, 0, 1);
  const end = Date.UTC(year + 1, 0, 1);
  return year + (d.getTime() - start) / (end - start);
}

async function fetchText(url: string, retries = 3): Promise<string> {
  for (let attempt = 0; attempt < retries; attempt++) {
    try {
      const res = await fetch(url);
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.text();
    } catch (err) {
      if (attempt === retries - 1) throw err;
      await sleep(1_000 * (attempt + 1));
    }
  }
  throw new Error("unreachable");
}

function sleep(ms: number): Promise<void> {
  return new Promise((r) => setTimeout(r, ms));
}

async function upsertSeries(
  sql: Sql,
  name: string,
  description: string,
  sourceUrl: string,
  xLabel: string,
  yLabel: string,
): Promise<number> {
  await sql`DELETE FROM data_points WHERE series_id IN (
              SELECT id FROM series WHERE name = ${name})`;
  await sql`DELETE FROM series WHERE name = ${name}`;
  const [{ id }] = await sql`
    INSERT INTO series (name, description, source_url, x_label, y_label)
    VALUES (${name}, ${description}, ${sourceUrl}, ${xLabel}, ${yLabel})
    RETURNING id`;
  return id as number;
}

async function insertPoints(
  sql: Sql,
  seriesId: number,
  points: Point[],
  batchSize = 2_000,
): Promise<void> {
  for (let i = 0; i < points.length; i += batchSize) {
    const chunk = points.slice(i, i + batchSize);
    await sql`INSERT INTO data_points ${
      sql(
        chunk.map(([x, y]) => ({ series_id: seriesId, x, y })),
        "series_id",
        "x",
        "y",
      )
    }`;
  }
  await sql`UPDATE series SET point_count = ${points.length} WHERE id = ${seriesId}`;
}

// endregion

// region Dataset: Daily Sunspot Number (SILSO, 1818–present, ~73 k points)

async function ingestSunspots(sql: Sql): Promise<void> {
  const url = "https://www.sidc.be/SILSO/DATA/SN_d_tot_V2.0.csv";
  console.log("Downloading sunspot data …");
  const text = await fetchText(url);

  const points: Point[] = [];
  for (const line of text.split("\n")) {
    const cols = line.trim().split(";");
    if (cols.length < 5) continue;
    const x = parseFloat(cols[3]); // decimal year
    const y = parseInt(cols[4]); // sunspot number (-1 = missing)
    if (!isFinite(x) || !isFinite(y) || y < 0) continue;
    points.push([x, y]);
  }

  console.log(`  Parsed ${points.length.toLocaleString()} readings`);
  const id = await upsertSeries(
    sql,
    "Daily Sunspot Number",
    "International Sunspot Number v2.0 — daily observations from 1818 to present.",
    url,
    "Year",
    "Sunspot count",
  );
  await insertPoints(sql, id, points);
  console.log(`  ✓ Inserted (series id=${id})`);
}

// endregion

// region Dataset: Atmospheric CO₂ — Mauna Loa (NOAA GML, 1958–present, ~800 points)

async function ingestCO2(sql: Sql): Promise<void> {
  const url = "https://gml.noaa.gov/webdata/ccgg/trends/co2/co2_mm_mlo.csv";
  console.log("Downloading Mauna Loa CO₂ data …");
  const text = await fetchText(url);

  // Format: year,month,decimal date,average,deseasonalized,ndays,sdev,unc
  // Lines starting with # are comments; average < 0 means missing.
  const points: Point[] = [];
  for (const line of text.split("\n")) {
    const t = line.trim();
    if (!t || t.startsWith("#")) continue;
    const cols = t.split(",");
    if (cols.length < 4) continue;
    const x = parseFloat(cols[2]); // decimal date
    const y = parseFloat(cols[3]); // monthly mean CO₂ (ppm)
    if (!isFinite(x) || !isFinite(y) || y < 0) continue;
    points.push([x, y]);
  }

  console.log(`  Parsed ${points.length.toLocaleString()} readings`);
  const id = await upsertSeries(
    sql,
    "Atmospheric CO₂ — Mauna Loa",
    "Monthly mean CO₂ concentration at Mauna Loa Observatory, Hawaii (NOAA GML).",
    url,
    "Year",
    "CO₂ (ppm)",
  );
  await insertPoints(sql, id, points);
  console.log(`  ✓ Inserted (series id=${id})`);
}

// endregion

// region Dataset: Global Earthquakes M≥4.0 (USGS ComCat, 1973–present, ~700 k points)

async function ingestGlobalEarthquakes(sql: Sql): Promise<void> {
  const BASE = "https://earthquake.usgs.gov/fdsnws/event/1/query";
  const lastYear = new Date().getUTCFullYear() - 1;
  const points: Point[] = [];

  console.log(`Fetching USGS global earthquakes M≥4.0 (1973–${lastYear}) …`);
  for (let year = 1973; year <= lastYear; year++) {
    const url = `${BASE}?format=csv&starttime=${year}-01-01T00:00:00` +
      `&endtime=${year + 1}-01-01T00:00:00&minmagnitude=4.0&orderby=time-asc`;
    try {
      const text = await fetchText(url);
      const lines = text.split("\n").slice(1); // skip header
      let count = 0;
      for (const line of lines) {
        if (!line.trim()) continue;
        const cols = line.split(",");
        const timeStr = cols[0]?.replace(/^"|"$/g, "");
        const mag = parseFloat(cols[4]);
        if (!timeStr || isNaN(mag) || mag < 0) continue;
        try {
          const x = toDecimalYear(timeStr);
          if (isFinite(x)) {
            points.push([x, mag]);
            count++;
          }
        } catch { /* skip malformed timestamp */ }
      }
      if (count >= 20_000) {
        console.warn(
          `  ⚠ ${year}: hit 20 k limit — some events may be missing`,
        );
      }
    } catch (err) {
      console.error(`  Error fetching ${year}: ${err}`);
    }
    await sleep(150); // be polite to USGS servers
  }

  console.log(`  Parsed ${points.length.toLocaleString()} events`);
  const id = await upsertSeries(
    sql,
    "Global Earthquakes M≥4.0",
    "All earthquakes of magnitude 4.0 or greater worldwide from 1973 to present (USGS ComCat).",
    BASE,
    "Year",
    "Magnitude (Mw)",
  );
  await insertPoints(sql, id, points);
  console.log(`  ✓ Inserted (series id=${id})`);
}

// endregion

// region Dataset: California Seismicity M≥3.0 (USGS, 2000–present, ~35 k points, clustered)
//
// Exhibits strong temporal clustering: aftershock sequences after major events
// (e.g. 2019 Ridgecrest M7.1) produce dense bursts followed by long quiet
// stretches — a good stress-test for how algorithms handle sparse+bursty data.

async function ingestCaliforniaSeismicity(sql: Sql): Promise<void> {
  const BASE = "https://earthquake.usgs.gov/fdsnws/event/1/query";
  const BOUNDS =
    "minlatitude=32&maxlatitude=42&minlongitude=-124&maxlongitude=-114";
  const lastYear = new Date().getUTCFullYear() - 1;
  const points: Point[] = [];

  console.log(`Fetching USGS California seismicity M≥3.0 (2000–${lastYear}) …`);
  for (let year = 2000; year <= lastYear; year++) {
    const url = `${BASE}?format=csv&starttime=${year}-01-01T00:00:00` +
      `&endtime=${
        year + 1
      }-01-01T00:00:00&minmagnitude=3.0&${BOUNDS}&orderby=time-asc`;
    try {
      const text = await fetchText(url);
      const lines = text.split("\n").slice(1);
      let count = 0;
      for (const line of lines) {
        if (!line.trim()) continue;
        const cols = line.split(",");
        const timeStr = cols[0]?.replace(/^"|"$/g, "");
        const mag = parseFloat(cols[4]);
        if (!timeStr || isNaN(mag) || mag < 0) continue;
        try {
          const x = toDecimalYear(timeStr);
          if (isFinite(x)) {
            points.push([x, mag]);
            count++;
          }
        } catch { /* skip */ }
      }
      console.log(`  ${year}: ${count} events`);
    } catch (err) {
      console.error(`  Error fetching ${year}: ${err}`);
    }
    await sleep(150);
  }

  console.log(`  Total: ${points.length.toLocaleString()} records`);
  const id = await upsertSeries(
    sql,
    "California Seismicity M≥3.0",
    "Earthquakes of magnitude 3.0 or greater in California from 2000 to present (USGS ComCat). " +
      "Contains dense aftershock bursts (e.g. 2019 Ridgecrest M7.1) separated by quiet periods — " +
      "useful for evaluating how algorithms cope with temporally clustered, sparse data.",
    BASE,
    "Year",
    "Magnitude (Mw)",
  );
  await insertPoints(sql, id, points);
  console.log(`  ✓ Inserted (series id=${id})`);
}

// endregion

// region Dataset: Chicago O'Hare Hourly Temperature (NOAA ASOS via IEM, ~456 k points)

async function ingestChicagoTemperature(sql: Sql): Promise<void> {
  // Fetch decade-by-decade to avoid server timeouts on a 50-year single request.
  const DECADES: [number, number][] = [
    [1973, 1983],
    [1983, 1993],
    [1993, 2003],
    [2003, 2013],
    [2013, 2026],
  ];
  const points: Point[] = [];

  console.log(
    "Downloading Chicago O'Hare hourly temperature (NOAA ASOS via IEM) …",
  );
  for (const [y1, y2] of DECADES) {
    const url = `https://mesonet.agron.iastate.edu/cgi-bin/request/asos.py` +
      `?station=KORD&data=tmpf` +
      `&year1=${y1}&month1=1&day1=1&year2=${y2}&month2=1&day2=1` +
      `&tz=Etc/UTC&format=comma&latlon=no&elev=no&missing=M&trace=T&direct=no&report_type=3`;

    console.log(`  ${y1}–${y2} …`);
    const text = await fetchText(url, 3);
    let count = 0;

    // Format: station,valid,tmpf — valid is "YYYY-MM-DD HH:MM", tmpf is °F or "M"
    for (const line of text.split("\n")) {
      const t = line.trim();
      if (!t || t.startsWith("#") || t.startsWith("station")) continue;
      const cols = t.split(",");
      if (cols.length < 3) continue;
      const validStr = cols[1].trim();
      const tmpf = cols[2].trim();
      if (!validStr || tmpf === "M" || tmpf === "T" || tmpf === "") continue;
      const temp = parseFloat(tmpf);
      if (isNaN(temp)) continue;
      try {
        const x = toDecimalYear(validStr.replace(" ", "T") + ":00Z");
        if (isFinite(x)) {
          points.push([x, temp]);
          count++;
        }
      } catch { /* skip */ }
    }
    console.log(`  → ${count.toLocaleString()} readings`);
  }

  console.log(`  Total: ${points.length.toLocaleString()} hourly readings`);
  const id = await upsertSeries(
    sql,
    "Chicago O'Hare Hourly Temperature",
    "Hourly surface air temperature (°F) at Chicago O'Hare International Airport (KORD) " +
      "from 1973 to 2025 (NOAA ASOS via Iowa Environmental Mesonet).",
    "https://mesonet.agron.iastate.edu/ASOS/",
    "Year",
    "Temperature (°F)",
  );
  await insertPoints(sql, id, points);
  console.log(`  ✓ Inserted (series id=${id})`);
}

// endregion

// region Dataset: Household Power Consumption (UCI ML, 2006–2010, ~2 M points)

async function ingestPowerConsumption(sql: Sql): Promise<void> {
  const url =
    "https://archive.ics.uci.edu/ml/machine-learning-databases/00235/household_power_consumption.zip";

  console.log("Downloading UCI Household Power Consumption (~12 MB) …");
  const res = await fetch(url);
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  const zipBytes = new Uint8Array(await res.arrayBuffer());

  console.log("  Decompressing …");
  const files = unzipSync(zipBytes);
  const csv = new TextDecoder("utf-8").decode(Object.values(files)[0]);

  // Format: Date;Time;Global_active_power;...
  // Date: DD/MM/YYYY   Time: HH:MM:SS   power: kW or "?" when missing
  const points: Point[] = [];
  const lines = csv.split("\n");
  for (let i = 1; i < lines.length; i++) {
    const line = lines[i].trim();
    if (!line) continue;
    const cols = line.split(";");
    if (cols.length < 3) continue;
    const [dd, mm, yyyy] = cols[0].split("/");
    const timeStr = cols[1];
    const powerStr = cols[2];
    if (!dd || !timeStr || powerStr === "?" || !powerStr) continue;
    const power = parseFloat(powerStr);
    if (isNaN(power)) continue;
    try {
      const x = toDecimalYear(
        `${yyyy}-${mm.padStart(2, "0")}-${dd.padStart(2, "0")}T${timeStr}Z`,
      );
      if (isFinite(x)) points.push([x, power]);
    } catch { /* skip */ }
  }

  console.log(
    `  Parsed ${points.length.toLocaleString()} minute-level readings`,
  );
  const id = await upsertSeries(
    sql,
    "Household Power Consumption",
    "Minute-level electricity consumption of a single household in Sceaux, France " +
      "from December 2006 to November 2010 (UCI ML Repository).",
    url,
    "Year",
    "Active power (kW)",
  );
  await insertPoints(sql, id, points, 5_000); // larger batches for 2 M rows
  console.log(`  ✓ Inserted (series id=${id})`);
}

// endregion

// region Main

const env = await loadEnv();
const sql = postgres({
  host: env.DB_HOST,
  port: parseInt(env.DB_PORT),
  database: env.DB_NAME,
  username: env.DB_USER,
  password: env.DB_PASSWORD,
});

console.log("Connected to database\n");

await ingestSunspots(sql);
console.log();
await ingestCO2(sql);
console.log();
await ingestGlobalEarthquakes(sql);
console.log();
await ingestCaliforniaSeismicity(sql);
console.log();
await ingestChicagoTemperature(sql);
console.log();
await ingestPowerConsumption(sql);

console.log("\nDone.");
await sql.end();

// endregion
