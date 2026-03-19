# Downsampling Workbench

Interactive workbench for comparing time-series downsampling algorithms against
real datasets. Visualize how LTTB, RDP, and PIP reduce large series and compare
their fidelity, compression ratio, and speed side by side.

## Quick start

```sh
docker compose up -d          # start PostgreSQL
./gradlew setup               # run migrations + generate jOOQ classes
deno task ingest               # load datasets
./gradlew dev                  # build frontend + start server
```

Open http://localhost:7070.

## Prerequisites

- Docker
- Java 25 (via [mise](https://mise.jdx.dev/) or manual install)
- Deno 2.7+

Versions are pinned in `mise.toml`. Run `mise install` to set up both.

## Algorithms

The workbench ships three downsampling algorithms from the
[downsampling](https://github.com/ggalmazor/downsampling) library:

| Algorithm                                 | Parameter                    | Strategy                                                                                                |
| ----------------------------------------- | ---------------------------- | ------------------------------------------------------------------------------------------------------- |
| **LTTB** (Largest Triangle Three Buckets) | bucket count                 | Splits series into equal-width buckets, picks the point forming the largest triangle with its neighbors |
| **RDP** (Ramer-Douglas-Peucker)           | epsilon (distance threshold) | Recursively removes points within epsilon of the line segment between retained endpoints                |
| **PIP** (Perceptually Important Points)   | target point count           | Iteratively selects the point with the largest perpendicular distance to its neighbors                  |

## Views

### Single algorithm (`/series/{id}`)

Compare one algorithm's output against the original series. Select the algorithm
and its parameter, then view the overlay chart with fitness statistics (RMSE, max
deviation, compression ratio, processing time).

### Compare all (`/series/{id}/compare-all`)

Run all three algorithms on the same dataset with a single **target points**
parameter and see them overlaid in one chart — LTTB in blue, RDP in red, PIP in
green — with a comparison stats table highlighting the best values.

#### RDP epsilon estimation

LTTB and PIP accept a target point count directly, but RDP takes an epsilon
(distance threshold) whose output size depends on the data's shape. To enable
apples-to-apples comparison, the workbench uses **binary search** to find an
epsilon that produces approximately the target number of points:

1. Start with epsilon bounds `[0, max(y) - min(y)]`
2. If the upper bound still produces too many points, double it
3. Binary search (up to 30 iterations): test the midpoint epsilon, track which
   epsilon produced the output size closest to the target
4. Return the best epsilon found

The resolved epsilon is shown in the stats table so you can see the exact value
used.

### Zoom to re-downsample

In both views, drag-select a region to zoom in. The workbench re-fetches only
the data points in the visible range and re-runs the algorithms on that subset,
giving you a detailed view of how each algorithm handles local features. A
**Reset zoom** button appears to return to the full series.

## Bundled datasets

The ingestion script (`deno task ingest`) loads six public time-series datasets:

| Dataset                         | Points | Source                |
| ------------------------------- | -----: | --------------------- |
| Daily Sunspot Number            |  ~73k  | SILSO                 |
| Atmospheric CO2 — Mauna Loa    |  ~800  | NOAA GML              |
| Global Earthquakes M>=4.0       | ~519k  | USGS ComCat           |
| California Seismicity M>=3.0    |  ~11k  | USGS ComCat           |
| Chicago O'Hare Hourly Temp      | ~458k  | NOAA ASOS via IEM     |
| Household Power Consumption     |   ~2M  | UCI ML Repository     |

## Development

| Task                                | Command                    |
| ----------------------------------- | -------------------------- |
| Build frontend + run server         | `./gradlew dev`            |
| Run server only                     | `./gradlew run`            |
| Build frontend                      | `deno task build:frontend` |
| Watch frontend                      | `deno task watch:frontend` |
| Run tests                           | `./gradlew test`           |
| Lint (Java)                         | `./gradlew checkstyleMain` |
| Lint (TypeScript)                   | `deno lint`                |
| Type check (TypeScript)             | `deno check`               |
| Regenerate jOOQ after schema change | `./gradlew setup`          |
| Ingest datasets                     | `deno task ingest`         |

## Tech stack

- **Backend**: Java 25, Javalin 7, jOOQ 3.20, PostgreSQL 17, JTE, Jackson
- **Frontend**: Vanilla TypeScript, uPlot, Deno + esbuild
- **Build**: Gradle (Kotlin DSL), Flyway migrations
- **Quality**: Checkstyle (Java), Deno lint + check (TypeScript)
