package com.ggalmazor.workbench;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.resolve.DirectoryCodeResolver;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;

import static com.ggalmazor.workbench.db.generated.Tables.DATA_POINTS;
import static com.ggalmazor.workbench.db.generated.Tables.SERIES;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

class AppTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final HttpClient   HTTP   = HttpClient.newHttpClient();

  private Javalin app;
  private int     port;
  private long    seriesId;

  @BeforeEach
  void setUp() {
    TestDatabase.reset();

    var dsl = TestDatabase.dsl();

    seriesId = dsl.insertInto(SERIES)
      .set(SERIES.NAME, "test-series")
      .set(SERIES.POINT_COUNT, 200L)
      .returningResult(SERIES.ID)
      .fetchOne(SERIES.ID);

    var batch = dsl.batch(
      dsl.insertInto(DATA_POINTS)
        .set(DATA_POINTS.SERIES_ID, (Long) null)
        .set(DATA_POINTS.X, (Double) null)
        .set(DATA_POINTS.Y, (Double) null)
    );
    for (int i = 0; i < 200; i++)
      batch.bind(seriesId, (double) i, Math.sin(i * Math.PI / 50.0));
    batch.execute();

    var templateEngine = TemplateEngine.create(
      new DirectoryCodeResolver(Path.of("src/main/jte")),
      Path.of("build/jte-classes"),
      ContentType.Html
    );

    app  = App.buildApp(dsl, templateEngine).start(0);
    port = app.port();
  }

  @AfterEach
  void tearDown() {
    app.stop();
  }

  // region /api/series/{id}/compare

  @Test
  void compare_endpoint_returns_json_with_expected_fields() throws Exception {
    var response = get("/api/series/" + seriesId + "/compare");

    assertThat(response.statusCode(), is(200));

    var body = MAPPER.readTree(response.body());
    assertThat(body.has("original"),         is(true));
    assertThat(body.has("reduced"),          is(true));
    assertThat(body.has("processingTimeMs"), is(true));
    assertThat(body.has("compressionRatio"), is(true));
    assertThat(body.has("rmse"),             is(true));
    assertThat(body.has("maxDeviation"),     is(true));
  }

  @Test
  void compare_endpoint_defaults_to_lttb_with_100_buckets() throws Exception {
    var response = get("/api/series/" + seriesId + "/compare");

    var body    = MAPPER.readTree(response.body());
    int reduced = body.get("reduced").size();

    // LTTB with 100 buckets produces 102 points (100 buckets + first + last)
    assertThat(reduced, is(102));
  }

  @Test
  void compare_endpoint_respects_algorithm_and_param_query_params() throws Exception {
    var response = get("/api/series/" + seriesId + "/compare?algorithm=pip&param=20");

    var body    = MAPPER.readTree(response.body());
    int reduced = body.get("reduced").size();

    assertThat(reduced, is(20));
  }

  // endregion

  // region /api/series/{id}/compare-all

  @Test
  void compare_all_endpoint_returns_json_with_expected_structure() throws Exception {
    var response = get("/api/series/" + seriesId + "/compare-all?targetPoints=30");

    assertThat(response.statusCode(), is(200));

    var body = MAPPER.readTree(response.body());
    assertThat(body.has("original"), is(true));
    assertThat(body.has("results"),  is(true));
    assertThat(body.get("results").size(), is(3));

    var first = body.get("results").get(0);
    assertThat(first.has("algorithm"),        is(true));
    assertThat(first.has("reduced"),          is(true));
    assertThat(first.has("processingTimeMs"), is(true));
    assertThat(first.has("compressionRatio"), is(true));
    assertThat(first.has("outputPoints"),     is(true));
    assertThat(first.has("rmse"),             is(true));
    assertThat(first.has("maxDeviation"),     is(true));
  }

  @Test
  void compare_all_endpoint_defaults_to_100_target_points() throws Exception {
    var response = get("/api/series/" + seriesId + "/compare-all");

    var body    = MAPPER.readTree(response.body());
    var results = body.get("results");

    // LTTB with 100 buckets → 102 points; PIP with 100 → 100 points
    assertThat(results.get(0).get("outputPoints").asInt(), is(102));
    assertThat(results.get(2).get("outputPoints").asInt(), is(100));
  }

  // endregion

  // region helpers

  private HttpResponse<String> get(String path) throws Exception {
    var request = HttpRequest.newBuilder()
      .uri(URI.create("http://localhost:" + port + path))
      .GET()
      .build();
    return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
  }

  // endregion
}
