/**
 * Pulls well-known public time-series datasets and loads them into the
 * workbench database.  Safe to re-run: existing rows for each dataset are
 * replaced rather than duplicated.
 *
 * Usage:
 *   deno task ingest
 */

import postgres from "npm:postgres@3";

// ---------------------------------------------------------------------------
// Environment
// ---------------------------------------------------------------------------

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
      const trimmed = line.trim();
      if (!trimmed || trimmed.startsWith("#")) continue;
      const eq = trimmed.indexOf("=");
      if (eq > 0) defaults[trimmed.slice(0, eq).trim()] = trimmed.slice(eq + 1).trim();
    }
  } catch { /* no .env — use defaults */ }
  return defaults;
}

// ---------------------------------------------------------------------------
// Database helpers
// ---------------------------------------------------------------------------

type Sql = ReturnType<typeof postgres>;
type Point = [number, number]; // [x, y]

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

async function insertPoints(sql: Sql, seriesId: number, points: Point[]): Promise<void> {
  const BATCH = 1_000;
  for (let i = 0; i < points.length; i += BATCH) {
    const chunk = points.slice(i, i + BATCH);
    await sql`INSERT INTO data_points ${
                sql(chunk.map(([x, y]) => ({ series_id: seriesId, x, y })), "series_id", "x", "y")
              }`;
  }
  await sql`UPDATE series SET point_count = ${points.length} WHERE id = ${seriesId}`;
}

// ---------------------------------------------------------------------------
// Dataset: Daily Sunspot Number (SILSO, 1818–present, ~75 k points)
// ---------------------------------------------------------------------------

async function ingestSunspots(sql: Sql): Promise<void> {
  const url = "https://www.sidc.be/SILSO/DATA/SN_d_tot_V2.0.csv";
  console.log("Downloading sunspot data …");
  const text = await fetch(url).then(r => r.text());

  const points: Point[] = [];
  for (const line of text.split("\n")) {
    const cols = line.trim().split(";");
    if (cols.length < 5) continue;
    const x = parseFloat(cols[3]); // decimal year
    const y = parseInt(cols[4]);   // sunspot number (-1 = missing)
    if (!isFinite(x) || !isFinite(y) || y < 0) continue;
    points.push([x, y]);
  }

  console.log(`  Parsed ${points.length} sunspot readings`);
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

// ---------------------------------------------------------------------------
// Dataset: Atmospheric CO₂ at Mauna Loa (NOAA GML, 1958–present, ~800 points)
// ---------------------------------------------------------------------------

async function ingestCO2(sql: Sql): Promise<void> {
  const url = "https://gml.noaa.gov/webdata/ccgg/trends/co2/co2_mm_mlo.csv";
  console.log("Downloading Mauna Loa CO₂ data …");
  const text = await fetch(url).then(r => r.text());

  // Format: year,month,decimal date,average,deseasonalized,ndays,sdev,unc
  // Lines starting with # are comments; average < 0 means missing.
  const points: Point[] = [];
  for (const line of text.split("\n")) {
    const trimmed = line.trim();
    if (!trimmed || trimmed.startsWith("#")) continue;
    const cols = trimmed.split(",");
    if (cols.length < 4) continue;
    const x = parseFloat(cols[2]); // decimal date
    const y = parseFloat(cols[3]); // monthly mean CO₂ (ppm)
    if (!isFinite(x) || !isFinite(y) || y < 0) continue;
    points.push([x, y]);
  }

  console.log(`  Parsed ${points.length} CO₂ readings`);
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

// ---------------------------------------------------------------------------
// Main
// ---------------------------------------------------------------------------

const env = await loadEnv();
const sql = postgres({
  host:     env.DB_HOST,
  port:     parseInt(env.DB_PORT),
  database: env.DB_NAME,
  username: env.DB_USER,
  password: env.DB_PASSWORD,
});

console.log("Connected to database\n");
await ingestSunspots(sql);
console.log();
await ingestCO2(sql);
console.log("\nDone.");
await sql.end();
