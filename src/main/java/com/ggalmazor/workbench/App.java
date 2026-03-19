package com.ggalmazor.workbench;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.resolve.DirectoryCodeResolver;
import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;
import io.javalin.rendering.template.JavalinJte;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.Map;

/** Application entry point: configures Javalin routes and starts the HTTP server. */
public class App {

  private static final Logger log = LoggerFactory.getLogger(App.class);

  /** Starts the Downsampling Workbench server. */
  public static void main(String[] args) {
    var env = System.getenv();

    var dbHost     = env.getOrDefault("DB_HOST",     "localhost");
    var dbPort     = env.getOrDefault("DB_PORT",     "5432");
    var dbName     = env.getOrDefault("DB_NAME",     "workbench");
    var dbUser     = env.getOrDefault("DB_USER",     "workbench");
    var dbPassword = env.getOrDefault("DB_PASSWORD", "workbench");
    var dbUrl      = "jdbc:postgresql://" + dbHost + ":" + dbPort + "/" + dbName;

    var dataSource = buildDataSource(dbUrl, dbUser, dbPassword);
    var dsl = DSL.using(dataSource, SQLDialect.POSTGRES);
    var templateEngine = buildTemplateEngine();

    var app = buildApp(dsl, templateEngine);
    var port = Integer.parseInt(env.getOrDefault("PORT", "7070"));
    app.start(port);

    log.info("Downsampling Workbench running on http://localhost:{}", port);
    Runtime.getRuntime().addShutdownHook(new Thread(app::stop));
  }

  static Javalin buildApp(DSLContext dsl, TemplateEngine templateEngine) {
    var workbench = new Workbench(dsl);

    return Javalin.create(config -> {
      config.fileRenderer(new JavalinJte(templateEngine));
      config.staticFiles.add(sf -> {
        sf.hostedPath = "/static";
        sf.directory  = "/static";
        sf.location   = Location.CLASSPATH;
      });

      config.routes.get("/", ctx ->
        ctx.render("index.jte", Map.of("datasets", workbench.listDatasets()))
      );

      config.routes.get("/series/{id}", ctx -> {
        var id = Long.parseLong(ctx.pathParam("id"));
        var algorithm = ctx.queryParamAsClass("algorithm", String.class).getOrDefault("lttb");
        var param     = ctx.queryParamAsClass("param",     Double.class).getOrDefault(100.0);
        ctx.render("comparison.jte", Map.of("datasetId", id, "algorithm", algorithm, "param", param));
      });

      config.routes.get("/series/{id}/compare-all", ctx -> {
        var id           = Long.parseLong(ctx.pathParam("id"));
        var targetPoints = ctx.queryParamAsClass("targetPoints", Integer.class).getOrDefault(100);
        ctx.render("compare-all.jte", Map.of("datasetId", id, "targetPoints", targetPoints));
      });

      config.routes.get("/api/series/{id}/compare-all", ctx -> {
        var id           = Long.parseLong(ctx.pathParam("id"));
        var targetPoints = ctx.queryParamAsClass("targetPoints", Integer.class).getOrDefault(100);
        var xMin         = ctx.queryParam("xMin") != null ? Double.parseDouble(ctx.queryParam("xMin")) : null;
        var xMax         = ctx.queryParam("xMax") != null ? Double.parseDouble(ctx.queryParam("xMax")) : null;
        ctx.json(workbench.compareAll(id, targetPoints, xMin, xMax));
      });

      config.routes.get("/api/series/{id}/compare", ctx -> {
        var id        = Long.parseLong(ctx.pathParam("id"));
        var algorithm = ctx.queryParamAsClass("algorithm", String.class).getOrDefault("lttb");
        var param     = ctx.queryParamAsClass("param",     Double.class).getOrDefault(100.0);
        var xMin      = ctx.queryParam("xMin") != null ? Double.parseDouble(ctx.queryParam("xMin")) : null;
        var xMax      = ctx.queryParam("xMax") != null ? Double.parseDouble(ctx.queryParam("xMax")) : null;
        var reduction = Reduction.from(algorithm, param);
        ctx.json(workbench.compare(id, reduction, xMin, xMax));
      });
    });
  }

  private static HikariDataSource buildDataSource(String url, String user, String password) {
    var config = new HikariConfig();
    config.setJdbcUrl(url);
    config.setUsername(user);
    config.setPassword(password);
    return new HikariDataSource(config);
  }

  private static TemplateEngine buildTemplateEngine() {
    var resolver = new DirectoryCodeResolver(Path.of("src/main/jte"));
    return TemplateEngine.create(resolver, Path.of("build/jte-classes"), ContentType.Html);
  }
}
