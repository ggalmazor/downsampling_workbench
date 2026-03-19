@param long datasetId
@param String algorithm
@param double param
!{boolean lttbSelected = "lttb".equals(algorithm);}
!{boolean rdpSelected  = "rdp".equals(algorithm);}
!{boolean pipSelected  = "pip".equals(algorithm);}
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Comparison – Downsampling Workbench</title>
  <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/uplot@1.6.31/dist/uPlot.min.css">
  <style>
    *, *::before, *::after { box-sizing: border-box; }
    body { font-family: system-ui, sans-serif; max-width: 960px; margin: 0 auto; padding: 2rem 1rem; color: #1a1a1a; }
    a { color: #2563eb; text-decoration: none; }
    a:hover { text-decoration: underline; }
    h1 { font-size: 1.4rem; margin: 0.75rem 0 1.5rem; }
    form { display: flex; gap: 1rem; align-items: flex-end; flex-wrap: wrap; margin-bottom: 1.5rem; }
    label { display: flex; flex-direction: column; gap: 0.25rem; font-size: 0.875rem; color: #444; }
    select, input[type=number] { font-size: 0.95rem; padding: 0.4rem 0.6rem; border: 1px solid #ccc; border-radius: 4px; }
    button { padding: 0.45rem 1.1rem; background: #2563eb; color: #fff; border: none; border-radius: 4px; cursor: pointer; font-size: 0.95rem; }
    button:hover { background: #1d4ed8; }
    #chart { width: 100%; }
    .reset-zoom { margin-top: 0.75rem; padding: 0.35rem 0.9rem; background: #f3f4f6; color: #374151; border: 1px solid #d1d5db; border-radius: 4px; cursor: pointer; font-size: 0.85rem; }
    .reset-zoom:hover { background: #e5e7eb; }
  </style>
</head>
<body>
  <div style="display:flex;gap:1.5rem">
    <a href="/">← All datasets</a>
    <a href="/series/${datasetId}/compare-all">Compare all algorithms</a>
  </div>
  <h1>Downsampled series</h1>

  <form method="get">
    <label>
      Algorithm
      <select id="algorithm-select" name="algorithm">
        <option value="lttb" selected="${lttbSelected}">LTTB</option>
        <option value="rdp"  selected="${rdpSelected}">RDP</option>
        <option value="pip"  selected="${pipSelected}">PIP</option>
      </select>
    </label>
    <label id="param-label">
      Buckets
      <input id="param-input" type="number" name="param"
             value="${param}" placeholder="e.g. 100">
    </label>
    <button type="submit">Apply</button>
  </form>

  <div id="chart"
       data-dataset-id="${datasetId}"
       data-algorithm="${algorithm}"
       data-param="${param}">
  </div>

  <script>
    const PARAM_META = {
      lttb: { label: "Buckets",       placeholder: "e.g. 100",  step: "1",   min: "2"  },
      rdp:  { label: "Epsilon",       placeholder: "e.g. 1.0",  step: "any", min: "0"  },
      pip:  { label: "Target points", placeholder: "e.g. 100",  step: "1",   min: "2"  },
    };

    const sel   = document.getElementById("algorithm-select");
    const lbl   = document.getElementById("param-label");
    const input = document.getElementById("param-input");

    function syncParam(clearValue = false) {
      const meta = PARAM_META[sel.value] ?? PARAM_META.lttb;
      lbl.firstChild.textContent = meta.label;
      input.placeholder = meta.placeholder;
      input.step        = meta.step;
      input.min         = meta.min;
      if (clearValue) input.value = "";
    }

    sel.addEventListener("change", () => syncParam(true));
    syncParam(); // apply on page load without clearing the current value
  </script>

  <script type="module" src="/static/js/workbench.js"></script>
</body>
</html>
