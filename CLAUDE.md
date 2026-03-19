# Downsampling Workbench

Interactive workbench for comparing time-series downsampling algorithms (LTTB,
RDP, PIP) against real datasets.

## Tech stack

- **Backend**: Java 25, Javalin 7, jOOQ 3.20, PostgreSQL 17, JTE templates,
  Jackson
- **Frontend**: Vanilla TypeScript, uPlot, Deno + esbuild
- **Build**: Gradle (Kotlin DSL), Flyway migrations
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
deno task build:frontend            # bundle TypeScript → static JS
./gradlew run                       # start server on http://localhost:7070
```

## Project structure

```
src/main/java/com/ggalmazor/workbench/
  App.java            # HTTP wiring, Javalin setup, route handlers
  Workbench.java      # Service: query, reduce, measure fitness
  Reduction.java      # Sealed interface: Lttb | Rdp | Pip
  Comparison.java     # Record: original + reduced + statistics
  Dataset.java        # Record: series metadata
  Sample.java         # Record: (x, y) point
src/main/jte/         # JTE templates (index.jte, comparison.jte)
src/main/resources/
  db/migration/       # Flyway SQL migrations (V1__initial_schema.sql)
  static/             # Static assets served at /static
frontend/
  src/chart.ts        # uPlot chart rendering
  build.ts            # esbuild bundler script
scripts/
  ingest.ts           # Dataset ingestion script (Deno)
src/test/java/com/ggalmazor/workbench/
  WorkbenchTest.java  # Integration tests
  TestDatabase.java   # Schema-isolated test DB helper
src/main/java/com/ggalmazor/workbench/db/generated/  # jOOQ generated sources (run ./gradlew setup to regenerate)
```

## Development commands

| Task                           | Command                    |
| ------------------------------ | -------------------------- |
| Run migrations + generate jOOQ | `./gradlew setup`          |
| Run app                        | `./gradlew run`            |
| Run tests                      | `./gradlew test`           |
| Build frontend                 | `deno task build:frontend` |
| Watch frontend                 | `deno task watch:frontend` |
| Ingest datasets                | `deno task ingest`         |

Environment variables are loaded from `.env` by the Gradle build. DB defaults:
host=localhost, port=5432, db=workbench, user=workbench, password=workbench.

## Architecture conventions

- **Records for all data carriers** — no mutable POJOs. `Comparison`, `Dataset`,
  `Sample` are all records.
- **Sealed interfaces for closed type hierarchies** — `Reduction` is
  `sealed interface` with `Lttb | Rdp | Pip` record variants.
- **Pattern matching in switch expressions** for algorithm dispatch (see
  `Workbench.applyReduction`).
- **Flat package** — all domain classes live in `com.ggalmazor.workbench`. Don't
  split until there are 15+ classes.
- **Workbench is the sole service class**; App handles HTTP wiring only.
- **jOOQ for all database access** — no raw SQL strings. Generated sources are
  in `build/generated/jooq/`.

## Testing conventions

- **Integration tests against real PostgreSQL** — no mocks, no embedded DB.
- `TestDatabase` provides an isolated `workbench_test` schema via jOOQ
  `RenderMapping` that rewrites `public` → `workbench_test`.
- `@BeforeEach` calls `TestDatabase.reset()` which does Flyway clean + migrate
  for a fresh schema each test.
- **Hamcrest matchers** for assertions (`assertThat` + `is`, `contains`,
  `greaterThanOrEqualTo`, etc.).
- **Region comments** (`// region` / `// endregion`) group tests by feature
  area.

## Frontend conventions

- Vanilla TypeScript — no framework.
- uPlot for charting.
- Deno + esbuild bundles `frontend/src/chart.ts` →
  `src/main/resources/static/js/workbench.js`.
- JTE templates render server-side HTML; JS enhances with charts.

## Database

- **PostgreSQL 17** via Docker Compose.
- **Flyway** migrations in `src/main/resources/db/migration/`.
- **Schema**: `series` (metadata + point_count) + `data_points` (series_id, x,
  y) with composite index on (series_id, x).
- jOOQ generated sources in
  `src/main/java/com/ggalmazor/workbench/db/generated/` — run `./gradlew setup`
  to regenerate after schema changes.
