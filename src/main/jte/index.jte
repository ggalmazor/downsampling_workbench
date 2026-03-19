@import java.util.List
@import com.ggalmazor.workbench.Dataset
@param List<Dataset> datasets
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Downsampling Workbench</title>
  <style>
    *, *::before, *::after { box-sizing: border-box; }
    body { font-family: system-ui, sans-serif; max-width: 960px; margin: 0 auto; padding: 2rem 1rem; color: #1a1a1a; }
    h1 { font-size: 1.5rem; margin: 0 0 0.25rem; }
    p.subtitle { color: #666; margin: 0 0 2rem; font-size: 0.95rem; }
    table { border-collapse: collapse; width: 100%; font-size: 0.95rem; }
    th { text-align: left; padding: 0.5rem 0.75rem; border-bottom: 2px solid #e5e5e5; font-weight: 600; color: #444; }
    td { padding: 0.6rem 0.75rem; border-bottom: 1px solid #f0f0f0; }
    tr:last-child td { border-bottom: none; }
    a { color: #2563eb; text-decoration: none; }
    a:hover { text-decoration: underline; }
    .count { text-align: right; font-variant-numeric: tabular-nums; color: #555; }
    .empty { color: #888; font-style: italic; padding: 2rem 0; }
  </style>
</head>
<body>
  <h1>Downsampling Workbench</h1>
  <p class="subtitle">Compare LTTB, RDP, and PIP downsampling algorithms on real time-series datasets.</p>

  @if(datasets.isEmpty())
    <p class="empty">No datasets loaded yet — run the ingestion script to get started.</p>
  @else
    <table>
      <thead>
        <tr>
          <th>Dataset</th>
          <th>Description</th>
          <th>X</th>
          <th>Y</th>
          <th class="count">Points</th>
        </tr>
      </thead>
      <tbody>
        @for(var ds : datasets)
          <tr>
            <td><a href="/series/${ds.id()}">${ds.name()}</a> · <a href="/series/${ds.id()}/compare-all" style="font-size:0.85rem;color:#666">compare all</a></td>
            <td>${ds.description() != null ? ds.description() : ""}</td>
            <td>${ds.xLabel() != null ? ds.xLabel() : ""}</td>
            <td>${ds.yLabel() != null ? ds.yLabel() : ""}</td>
            <td class="count">${ds.pointCount()}</td>
          </tr>
        @endfor
      </tbody>
    </table>
  @endif
</body>
</html>
