import uPlot from "uplot";

interface AlgorithmResult {
  algorithm: string;
  paramLabel: string;
  paramValue: string;
  reduced: { x: number; y: number }[];
  processingTimeMs: number;
  compressionRatio: number;
  outputPoints: number;
  rmse: number;
  maxDeviation: number;
}

interface MultiComparisonResponse {
  original: { x: number; y: number }[];
  results: AlgorithmResult[];
}

const COLORS: Record<string, string> = {
  lttb: "#2563eb",
  rdp: "#dc2626",
  pip: "#16a34a",
};

const LABELS: Record<string, string> = {
  lttb: "LTTB",
  rdp: "RDP",
  pip: "PIP",
};

function mountCompareAll(container: HTMLElement): void {
  const datasetId = container.dataset.datasetId!;
  const targetPoints = container.dataset.targetPoints ?? "100";

  let currentPlot: uPlot | null = null;
  let statsEl: HTMLTableElement | null = null;
  let resetBtn: HTMLButtonElement | null = null;
  let userZoomed = false;
  let zoomed = false;

  function fetchAndRender(xMin?: number, xMax?: number): void {
    let url =
      `/api/series/${datasetId}/compare-all?targetPoints=${targetPoints}`;
    if (xMin != null && xMax != null) url += `&xMin=${xMin}&xMax=${xMax}`;

    fetch(url)
      .then((r) => r.json() as Promise<MultiComparisonResponse>)
      .then((data) => render(data, xMin, xMax))
      .catch((err) => {
        console.error(err);
        container.textContent = `Failed to load: ${err}`;
      });
  }

  function render(
    data: MultiComparisonResponse,
    xMin?: number,
    xMax?: number,
  ): void {
    if (data.original.length === 0) {
      container.innerHTML =
        `<p style="color:#888;padding:2rem;text-align:center">
           No data points found for this series.<br>
           Run <code>deno task ingest</code> to load test datasets.
         </p>`;
      return;
    }

    zoomed = xMin != null && xMax != null;

    const xs = data.original.map((s) => s.x);
    const origYs = data.original.map((s) => s.y);

    const series: uPlot.Series[] = [
      {},
      {
        label: "Original",
        stroke: "#9ca3af",
        width: 1,
        points: { show: false },
      },
    ];
    const plotData: (number | null)[][] = [xs, origYs];

    for (const result of data.results) {
      const reducedMap = new Map(result.reduced.map((s) => [s.x, s.y]));
      const ys = data.original.map((s) =>
        reducedMap.get(s.x) ?? null
      ) as (number | null)[];
      const color = COLORS[result.algorithm] ?? "#888";

      series.push({
        label: LABELS[result.algorithm] ?? result.algorithm.toUpperCase(),
        stroke: color,
        width: 2,
        spanGaps: true,
        points: { show: true, size: 4, fill: color },
      });
      plotData.push(ys);
    }

    const opts: uPlot.Options = {
      width: container.clientWidth || 900,
      height: 500,
      series,
      axes: [
        { label: container.dataset.xLabel ?? "x" },
        { label: container.dataset.yLabel ?? "y" },
      ],
      legend: { show: true },
      hooks: {
        setSelect: [() => {
          userZoomed = true;
        }],
        setScale: [(u: uPlot, scaleKey: string) => {
          if (scaleKey !== "x" || !userZoomed) return;
          userZoomed = false;

          const min = u.scales.x.min!;
          const max = u.scales.x.max!;
          fetchAndRender(min, max);
        }],
      },
    };

    if (currentPlot) currentPlot.destroy();
    if (statsEl) statsEl.remove();
    if (resetBtn) resetBtn.remove();

    container.innerHTML = "";
    currentPlot = new uPlot(opts, plotData as uPlot.AlignedData, container);

    statsEl = renderStatsTable(container, data.original.length, data.results);

    if (zoomed) {
      resetBtn = document.createElement("button");
      resetBtn.textContent = "Reset zoom";
      resetBtn.className = "reset-zoom";
      resetBtn.addEventListener("click", () => fetchAndRender());
      container.appendChild(resetBtn);
    }
  }

  fetchAndRender();
}

function renderStatsTable(
  container: HTMLElement,
  originalCount: number,
  results: AlgorithmResult[],
): HTMLTableElement {
  const bestRmse = Math.min(...results.map((r) => r.rmse));
  const bestMaxDev = Math.min(...results.map((r) => r.maxDeviation));
  const bestTime = Math.min(...results.map((r) => r.processingTimeMs));

  const table = document.createElement("table");
  table.className = "stats";
  table.innerHTML = `
    <thead>
      <tr>
        <th>Algorithm</th>
        <th>Parameter</th>
        <th>Output points</th>
        <th>Compression</th>
        <th>Time (ms)</th>
        <th>RMSE</th>
        <th>Max deviation</th>
      </tr>
    </thead>
    <tbody>
      <tr style="color:#888">
        <td style="font-weight:600">Original</td>
        <td>—</td>
        <td>${originalCount.toLocaleString()}</td>
        <td>1.0×</td>
        <td>—</td>
        <td>—</td>
        <td>—</td>
      </tr>
      ${
    results.map((r) => `
        <tr>
          <td style="font-weight:600">${
      LABELS[r.algorithm] ?? r.algorithm.toUpperCase()
    }</td>
          <td>${r.paramLabel} = ${r.paramValue}</td>
          <td>${r.outputPoints.toLocaleString()}</td>
          <td>${r.compressionRatio.toFixed(1)}×</td>
          <td class="${r.processingTimeMs === bestTime ? "best" : ""}">${
      r.processingTimeMs.toFixed(2)
    }</td>
          <td class="${r.rmse === bestRmse ? "best" : ""}">${
      r.rmse.toFixed(6)
    }</td>
          <td class="${r.maxDeviation === bestMaxDev ? "best" : ""}">${
      r.maxDeviation.toFixed(6)
    }</td>
        </tr>
      `).join("")
  }
    </tbody>
  `;
  container.appendChild(table);
  return table;
}

document.querySelectorAll<HTMLElement>("[data-compare-all]").forEach(
  mountCompareAll,
);
