@param long datasetId
@param int targetPoints
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Compare All – Downsampling Workbench</title>
  <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/uplot@1.6.31/dist/uPlot.min.css">
  <style>
    *, *::before, *::after { box-sizing: border-box; }
    body { font-family: system-ui, sans-serif; max-width: 960px; margin: 0 auto; padding: 2rem 1rem; color: #1a1a1a; }
    a { color: #2563eb; text-decoration: none; }
    a:hover { text-decoration: underline; }
    h1 { font-size: 1.4rem; margin: 0.75rem 0 1.5rem; }
    form { display: flex; gap: 1rem; align-items: flex-end; flex-wrap: wrap; margin-bottom: 1.5rem; }
    label { display: flex; flex-direction: column; gap: 0.25rem; font-size: 0.875rem; color: #444; }
    input[type=number] { font-size: 0.95rem; padding: 0.4rem 0.6rem; border: 1px solid #ccc; border-radius: 4px; }
    button { padding: 0.45rem 1.1rem; background: #2563eb; color: #fff; border: none; border-radius: 4px; cursor: pointer; font-size: 0.95rem; }
    button:hover { background: #1d4ed8; }
    #chart { width: 100%; }
    table.stats { border-collapse: collapse; width: 100%; font-size: 0.875rem; margin-top: 1rem; }
    table.stats th { text-align: left; padding: 0.5rem 0.75rem; border-bottom: 2px solid #e5e5e5; font-weight: 600; color: #444; }
    table.stats td { padding: 0.5rem 0.75rem; border-bottom: 1px solid #f0f0f0; font-variant-numeric: tabular-nums; }
    table.stats .best { font-weight: 700; color: #1a1a1a; }
    .nav { display: flex; gap: 1.5rem; }
    .reset-zoom { margin-top: 0.75rem; padding: 0.35rem 0.9rem; background: #f3f4f6; color: #374151; border: 1px solid #d1d5db; border-radius: 4px; cursor: pointer; font-size: 0.85rem; }
    .reset-zoom:hover { background: #e5e7eb; }
  </style>
</head>
<body>
  <div class="nav">
    <a href="/">← All datasets</a>
    <a href="/series/${datasetId}">Single algorithm</a>
  </div>
  <h1>Compare all algorithms</h1>

  <form method="get">
    <label>
      Target points
      <input type="number" name="targetPoints" value="${targetPoints}" min="2" step="1" placeholder="e.g. 100">
    </label>
    <button type="submit">Apply</button>
  </form>

  <div id="chart"
       data-compare-all
       data-dataset-id="${datasetId}"
       data-target-points="${targetPoints}">
  </div>

  <script type="module" src="/static/js/compare-all.js"></script>
</body>
</html>
