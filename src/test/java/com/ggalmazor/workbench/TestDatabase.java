package com.ggalmazor.workbench;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.conf.MappedSchema;
import org.jooq.conf.RenderMapping;
import org.jooq.conf.Settings;
import org.jooq.impl.DSL;

import javax.sql.DataSource;

/**
 * Shared test database helper. Uses the same PostgreSQL instance as the app
 * but isolates test state in the {@code workbench_test} schema.
 *
 * <p>Connection parameters are resolved from system properties set by
 * Gradle's {@code test} task (which reads them from {@code .env}), falling
 * back to environment variables and then hardcoded defaults.
 *
 * <p>The pool connects to the default ({@code public}) schema so that
 * connections survive Flyway's clean/migrate cycle on {@code workbench_test}.
 * A jOOQ {@link RenderMapping} transparently rewrites every {@code "public"}
 * schema reference in generated SQL to {@code "workbench_test"}, keeping
 * test data fully isolated from the live schema.
 *
 * <p>Call {@link #reset()} in {@code @BeforeEach} to wipe and re-migrate
 * the schema, giving every test a clean slate.
 */
public final class TestDatabase {

  static final String SCHEMA = "workbench_test";

  private static final String HOST     = prop("DB_HOST",     "localhost");
  private static final String PORT     = prop("DB_PORT",     "5432");
  private static final String NAME     = prop("DB_NAME",     "workbench");
  private static final String USER     = prop("DB_USER",     "workbench");
  private static final String PASSWORD = prop("DB_PASSWORD", "workbench");

  private static final String BASE_URL = "jdbc:postgresql://" + HOST + ":" + PORT + "/" + NAME;

  private static final DataSource DATA_SOURCE = buildDataSource();

  public static DSLContext dsl() {
    var settings = new Settings()
      .withRenderMapping(new RenderMapping()
        .withSchemata(new MappedSchema()
          .withInput("public")
          .withOutput(SCHEMA)));
    return DSL.using(DATA_SOURCE, SQLDialect.POSTGRES, settings);
  }

  /**
   * Drops and re-creates the {@code workbench_test} schema, then runs all
   * Flyway migrations into it. Safe to call before every test.
   */
  public static void reset() {
    Flyway.configure()
      .dataSource(BASE_URL, USER, PASSWORD)
      .defaultSchema(SCHEMA)
      .schemas(SCHEMA)
      .locations("classpath:db/migration")
      .cleanDisabled(false)
      .load()
      .clean();

    Flyway.configure()
      .dataSource(BASE_URL, USER, PASSWORD)
      .defaultSchema(SCHEMA)
      .schemas(SCHEMA)
      .locations("classpath:db/migration")
      .load()
      .migrate();
  }

  private static DataSource buildDataSource() {
    var config = new HikariConfig();
    config.setJdbcUrl(BASE_URL);
    config.setUsername(USER);
    config.setPassword(PASSWORD);
    return new HikariDataSource(config);
  }

  /** System property (Gradle) → env var → default. */
  private static String prop(String key, String defaultValue) {
    var sysProp = System.getProperty(key);
    if (sysProp != null) return sysProp;
    var envVar = System.getenv(key);
    return envVar != null ? envVar : defaultValue;
  }

  private TestDatabase() {}
}
