package com.ggalmazor.workbench;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.resolve.DirectoryCodeResolver;
import io.javalin.Javalin;
import io.javalin.rendering.template.JavalinJte;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

public class App {

  private static final Logger log = LoggerFactory.getLogger(App.class);

  public static void main(String[] args) {
    var env = System.getenv();

    var dataSource = buildDataSource(
      env.getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/workbench"),
      env.getOrDefault("DB_USER", "workbench"),
      env.getOrDefault("DB_PASSWORD", "workbench"));

    var dsl = DSL.using(dataSource, SQLDialect.POSTGRES);
    var templateEngine = buildTemplateEngine();

    var app = buildApp(dsl, templateEngine);
    app.start(Integer.parseInt(env.getOrDefault("PORT", "7070")));

    log.info("Downsampling Workbench running on http://localhost:{}", env.getOrDefault("PORT", "7070"));
    Runtime.getRuntime().addShutdownHook(new Thread(app::stop));
  }

  static Javalin buildApp(DSLContext dsl, TemplateEngine templateEngine) {
    return Javalin.create(config -> {
      config.fileRenderer(new JavalinJte(templateEngine));
      config.routes.get("/", ctx -> ctx.render("index.jte"));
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
