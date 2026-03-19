import uPlot from "uplot";

interface ComparisonResponse {
  reduced: { x: number; y: number }[];
}

function mountChart(container: HTMLElement): void {
  const datasetId = container.dataset.datasetId!;
  const algorithm = container.dataset.algorithm ?? "lttb";
  const param     = container.dataset.param ?? "100";

  fetch(`/api/series/${datasetId}/compare?algorithm=${algorithm}&param=${param}`)
    .then(r => r.json() as Promise<ComparisonResponse>)
    .then(data => renderChart(container, data))
    .catch(err => { container.textContent = `Failed to load data: ${err}`; });
}

function renderChart(container: HTMLElement, data: ComparisonResponse): void {
  container.innerHTML = "";

  const xs = data.reduced.map(s => s.x);
  const ys = data.reduced.map(s => s.y);

  const opts: uPlot.Options = {
    width:  container.clientWidth || 900,
    height: 320,
    series: [
      {},
      { label: "Downsampled", stroke: "#2563eb", width: 2 },
    ],
    axes: [
      { label: container.dataset.xLabel ?? "x" },
      { label: container.dataset.yLabel ?? "y" },
    ],
  };

  new uPlot(opts, [xs, ys], container);
}

document.querySelectorAll<HTMLElement>("[data-dataset-id]").forEach(mountChart);
