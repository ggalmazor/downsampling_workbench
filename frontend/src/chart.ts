import uPlot from "uplot";

interface ComparisonResponse {
  original: { x: number; y: number }[];
  reduced:  { x: number; y: number }[];
}

function mountChart(container: HTMLElement): void {
  const datasetId = container.dataset.datasetId!;
  const algorithm = container.dataset.algorithm ?? "lttb";
  const param     = container.dataset.param ?? "100";

  fetch(`/api/series/${datasetId}/compare?algorithm=${algorithm}&param=${param}`)
    .then(r => r.json() as Promise<ComparisonResponse>)
    .then(data => renderChart(container, data))
    .catch(err => { container.textContent = `Failed to load: ${err}`; });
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

  const origXs = data.original.map(s => s.x);
  const origYs = data.original.map(s => s.y);
  const redXs  = data.reduced.map(s => s.x);
  const redYs  = data.reduced.map(s => s.y);

  // uPlot requires a shared x-axis; we render original and reduced as separate
  // charts stacked inside the same container so x scales stay aligned.
  renderSingleSeries(container, origXs, origYs, {
    label:  "Original",
    stroke: "#d1d5db",
    width:  1,
    xLabel: container.dataset.xLabel ?? "x",
    yLabel: container.dataset.yLabel ?? "y",
    height: 160,
  });

  renderSingleSeries(container, redXs, redYs, {
    label:  "Downsampled",
    stroke: "#2563eb",
    width:  2,
    points: { show: true, size: 4, fill: "#2563eb" },
    xLabel: container.dataset.xLabel ?? "x",
    yLabel: container.dataset.yLabel ?? "y",
    height: 160,
  });
}

interface SeriesOpts {
  label:  string;
  stroke: string;
  width:  number;
  points?: { show: boolean; size: number; fill: string };
  xLabel: string;
  yLabel: string;
  height: number;
}

function renderSingleSeries(
  container: HTMLElement,
  xs: number[],
  ys: number[],
  opts: SeriesOpts,
): void {
  const div = document.createElement("div");
  container.appendChild(div);

  const uOpts: uPlot.Options = {
    width:  container.clientWidth || 900,
    height: opts.height,
    series: [
      {},
      { label: opts.label, stroke: opts.stroke, width: opts.width, points: opts.points },
    ],
    axes: [
      { label: opts.xLabel },
      { label: opts.yLabel },
    ],
    legend: { show: true },
  };

  new uPlot(uOpts, [xs, ys], div);
}

document.querySelectorAll<HTMLElement>("[data-dataset-id]").forEach(mountChart);
