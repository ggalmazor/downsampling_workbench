# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-03-19

### Added

- **Single-algorithm comparison view** (`/series/{id}`): select LTTB, RDP, or
  PIP with a configurable parameter, overlay the downsampled series on the
  original, and view fitness statistics (RMSE, max deviation, compression ratio,
  processing time).
- **Compare-all view** (`/series/{id}/compare-all`): run all three algorithms
  side by side with a single target-points parameter. LTTB (blue), RDP (red),
  and PIP (green) are overlaid on the same chart with a stats comparison table
  that highlights the best values per metric.
- **RDP epsilon estimation**: binary search finds an RDP epsilon that produces
  approximately the target number of output points, enabling apples-to-apples
  comparison with LTTB and PIP.
- **Zoom to re-downsample**: drag-select a region in either view to re-fetch
  data for the visible x-range and re-run algorithms on that subset. A reset
  zoom button returns to the full series.
- **Six bundled datasets** via `deno task ingest`: Daily Sunspot Number (~73k),
  Atmospheric CO2 — Mauna Loa (~800), Global Earthquakes M>=4.0 (~519k),
  California Seismicity M>=3.0 (~11k), Chicago O'Hare Hourly Temperature
  (~458k), Household Power Consumption (~2M).
- **Input validation** on `Reduction` constructors: rejects negative buckets,
  negative epsilon, and target sizes below 2.
- **`Reduction.from()` factory**: parses algorithm name + numeric parameter into
  a typed `Reduction`, keeping HTTP route handlers free of dispatch logic.
- **`Fitness` record**: replaces raw `double[]` return from `measureFitness`
  with a self-documenting record.
- **Gradle `dev` task**: `./gradlew dev` builds the frontend and starts the
  server in one command.
- **Checkstyle**: project-specific rules in `config/checkstyle/` enforcing
  2-space indent, no star imports, javadoc on public API, naming conventions,
  and brace style. Generated code and test conventions are suppressed.
- **Javadoc** on all public types and methods.
- **Integration tests** for Workbench (listDatasets, compare, compareAll,
  fitness correctness, empty series), Reduction (factory, validation), and HTTP
  endpoints (JSON structure, defaults, query params).
- **Batch inserts** in test helpers for improved performance.
- **jOOQ generated sources** committed to `src/main/java/` instead of
  `build/generated/`.
- **`deno.lock`** committed to pin dependency versions.
- **`.gitignore`** entries for Eclipse/IDE artifacts (`.classpath`, `.project`,
  `.settings/`, `bin/`).
- **CLAUDE.md** with project conventions and quick-start guide.
- **README.md** with algorithm overview, architecture, and usage guide.
