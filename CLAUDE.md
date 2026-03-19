# Downsampling Workbench

Interactive workbench for comparing time-series downsampling algorithms (LTTB,
RDP, PIP) against real datasets.

## Tech stack

- **Backend**: Java 25, Javalin 7, jOOQ 3.20, PostgreSQL 17, JTE templates,
  Jackson
- **Frontend**: Vanilla TypeScript, uPlot, Deno + esbuild
- **Build**: Gradle (Kotlin DSL), Flyway migrations
- **Quality**: Checkstyle (Java), Deno lint + check (TypeScript)
- **Runtime tooling**: mise (Java 25, Deno 2.7)

## Prerequisites

- Docker (PostgreSQL via compose)
- Java 25 (via mise or manual install)
- Deno 2.7+ (via mise or manual install)

## Quick start

```sh
docker compose up -d                # start PostgreSQL
./gradlew setup                     # run Flyway migrations + generate jOOQ classes
deno task ingest                    # load datasets into the database
./gradlew dev                       # build frontend + start server on http://localhost:7070
```

## Project structure

```
src/main/java/com/ggalmazor/workbench/
  App.java            # HTTP wiring, Javalin setup, route handlers
  Workbench.java      # Service: query, reduce, measure fitness
  Reduction.java      # Sealed interface: Lttb | Rdp | Pip
  Comparison.java     # Record: single-algorithm comparison result
  MultiComparison.java # Record: all-algorithm comparison result
  Dataset.java        # Record: series metadata
  Sample.java         # Record: (x, y) point
src/main/jte/         # JTE templates (index.jte, comparison.jte, compare-all.jte)
src/main/resources/
  db/migration/       # Flyway SQL migrations
  static/             # Static assets served at /static
frontend/
  src/chart.ts        # Single-algorithm chart (uPlot)
  src/compare-all.ts  # Multi-algorithm chart (uPlot)
  build.ts            # esbuild bundler script
scripts/
  ingest.ts           # Dataset ingestion script (Deno)
config/
  checkstyle/         # Checkstyle rules and suppressions
src/test/java/com/ggalmazor/workbench/
  WorkbenchTest.java  # Workbench integration tests
  AppTest.java        # HTTP endpoint tests
  ReductionTest.java  # Reduction factory and validation tests
  TestDatabase.java   # Schema-isolated test DB helper
src/main/java/com/ggalmazor/workbench/db/generated/
                      # jOOQ generated sources (run ./gradlew setup to regenerate)
```

## Development commands

| Task                                | Command                    |
| ----------------------------------- | -------------------------- |
| Build frontend + run server         | `./gradlew dev`            |
| Run migrations + generate jOOQ      | `./gradlew setup`          |
| Run app                             | `./gradlew run`            |
| Run tests                           | `./gradlew test`           |
| Lint Java                           | `./gradlew checkstyleMain` |
| Lint TypeScript                     | `deno lint`                |
| Type check TypeScript               | `deno check`               |
| Build frontend                      | `deno task build:frontend` |
| Watch frontend                      | `deno task watch:frontend` |
| Ingest datasets                     | `deno task ingest`         |

Environment variables are loaded from `.env` by the Gradle build. DB defaults:
host=localhost, port=5432, db=workbench, user=workbench, password=workbench.

## Architecture conventions

- **Records for all data carriers** — no mutable POJOs. `Comparison`, `Dataset`,
  `Sample`, `MultiComparison` are all records.
- **Sealed interfaces for closed type hierarchies** — `Reduction` is
  `sealed interface` with `Lttb | Rdp | Pip` record variants.
- **Pattern matching in switch expressions** for algorithm dispatch (see
  `Workbench.applyReduction`).
- **Flat package** — all domain classes live in `com.ggalmazor.workbench`. Don't
  split until there are 15+ classes.
- **Workbench is the sole service class**; App handles HTTP wiring only.
- **jOOQ for all database access** — no raw SQL strings. Generated sources are
  in `src/main/java/com/ggalmazor/workbench/db/generated/`.
- **Javadoc on all public types and methods**.
- **2-space indentation** throughout Java sources.

## Code quality

- **Java**: Checkstyle with project-specific rules in `config/checkstyle/`.
  Run `./gradlew checkstyleMain checkstyleTest`. Generated jOOQ code is
  suppressed. Tests allow snake_case method names and star imports.
- **TypeScript**: `deno lint` for linting, `deno check` for type checking.
  Dependencies declared as bare specifiers in `deno.json` (no inline
  `npm:`/`jsr:` prefixes).

## Testing conventions

- **Integration tests against real PostgreSQL** — no mocks, no embedded DB.
- `TestDatabase` provides an isolated `workbench_test` schema via jOOQ
  `RenderMapping` that rewrites `public` -> `workbench_test`.
- `@BeforeEach` calls `TestDatabase.reset()` which does Flyway clean + migrate
  for a fresh schema each test.
- **Hamcrest matchers** for assertions (`assertThat` + `is`, `contains`,
  `greaterThanOrEqualTo`, etc.).
- **Region comments** (`// region` / `// endregion`) group tests by feature
  area.
- **snake_case test method names** for readability.

## Frontend conventions

- Vanilla TypeScript — no framework.
- uPlot for charting.
- Deno + esbuild bundles `frontend/src/chart.ts` and
  `frontend/src/compare-all.ts` to `src/main/resources/static/js/`.
- JTE templates render server-side HTML; JS enhances with charts.
- Zoom-to-re-downsample via uPlot's `setSelect` hook (fires only on user
  drag-select, not programmatic scale changes).

## Commit conventions

- **Cohesive small chunks** — each commit should be a single logical change.
- **Do not sign commits as Claude** — no `Co-Authored-By` trailer.
- **Run all checks before committing**: `./gradlew checkstyleMain checkstyleTest
  test`, `deno lint`, `deno check`, `deno task build:frontend`.
- Commit message: short imperative summary (1 line), optional blank line +
  body for context.

## Database

- **PostgreSQL 17** via Docker Compose.
- **Flyway** migrations in `src/main/resources/db/migration/`.
- **Schema**: `series` (metadata + point_count) + `data_points` (series_id, x,
  y) with composite index on (series_id, x).
- jOOQ generated sources in
  `src/main/java/com/ggalmazor/workbench/db/generated/` — run `./gradlew setup`
  to regenerate after schema changes.
