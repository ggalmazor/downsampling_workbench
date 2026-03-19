import uPlot from "uplot";

interface ComparisonResponse {
  original:         { x: number; y: number }[];
  reduced:          { x: number; y: number }[];
  processingTimeMs: number;
  compressionRatio: number;
  rmse:             number;
  maxDeviation:     number;
}

function mountChart(container: HTMLElement): void {
  const datasetId = container.dataset.datasetId!;
  const algorithm = container.dataset.algorithm ?? "lttb";
  const param     = container.dataset.param ?? "100";

  fetch(`/api/series/${datasetId}/compare?algorithm=${algorithm}&param=${param}`)
    .then(r => r.json() as Promise<ComparisonResponse>)
    .then(data => renderChart(container, data))
    .catch(err => { console.error(err); container.textContent = `Failed to load: ${err}`; });
}

function renderChart(container: HTMLElement, data: ComparisonResponse): void {
  container.innerHTML = "";

  if (data.original.length === 0) {
    container.innerHTML =
      `<p style="color:#888;padding:2rem;text-align:center">
         No data points found for this series.<br>
         Run <code>deno task ingest</code> to load test datasets.
       </p>`;
    return;
  }

  // The downsampled series is a subset of the original points.
  // Align it to the shared x-axis by using null where a point was not selected.
  // uPlot will draw a continuous line between non-null values, which gives the
  // correct visual: the piecewise-linear approximation overlaid on the original.
  const reducedMap = new Map(data.reduced.map(s => [s.x, s.y]));
  const xs     = data.original.map(s => s.x);
  const origYs = data.original.map(s => s.y);
  const redYs  = data.original.map(s => reducedMap.get(s.x) ?? null) as (number | null)[];

  const opts: uPlot.Options = {
    width:  container.clientWidth || 900,
    height: 500,
    series: [
      {},
      {
        label:  "Original",
        stroke: "#9ca3af",
        width:  1,
        points: { show: false },
      },
      {
        label:    "Downsampled",
        stroke:   "#2563eb",
        width:    2,
        spanGaps: true,
        points:   { show: true, size: 5, fill: "#2563eb" },
      },
    ],
    axes: [
      { label: container.dataset.xLabel ?? "x" },
      { label: container.dataset.yLabel ?? "y" },
    ],
    legend: { show: true },
  };

  new uPlot(opts, [xs, origYs, redYs], container);
  renderStats(container, data);
}

function renderStats(container: HTMLElement, data: ComparisonResponse): void {
  const stats = document.createElement("dl");
  stats.style.cssText =
    "display:flex;gap:2rem;margin:0.75rem 0 0;font-size:0.875rem;color:#555;list-style:none;padding:0";

  const entries: [string, string][] = [
    ["Original points",    data.original.length.toLocaleString()],
    ["Downsampled points", data.reduced.length.toLocaleString()],
    ["Compression ratio",  data.compressionRatio.toFixed(1) + "×"],
    ["Algorithm time",     data.processingTimeMs.toFixed(2) + " ms"],
    ["RMSE",               data.rmse.toFixed(4)],
    ["Max deviation",      data.maxDeviation.toFixed(4)],
  ];

  for (const [label, value] of entries) {
    const dt = document.createElement("dt");
    dt.style.cssText = "font-weight:600;color:#111";
    dt.textContent   = value;

    const dd = document.createElement("dd");
    dd.style.margin  = "0";
    dd.textContent   = label;

    const item = document.createElement("div");
    item.style.cssText = "display:flex;flex-direction:column;gap:0.1rem";
    item.append(dt, dd);
    stats.appendChild(item);
  }

  container.appendChild(stats);
}

document.querySelectorAll<HTMLElement>("[data-dataset-id]").forEach(mountChart);
