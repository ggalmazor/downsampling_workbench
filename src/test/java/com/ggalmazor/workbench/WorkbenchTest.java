package com.ggalmazor.workbench;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.ggalmazor.workbench.db.generated.Tables.DATA_POINTS;
import static com.ggalmazor.workbench.db.generated.Tables.SERIES;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

class WorkbenchTest {

  @BeforeEach
  void setUp() {
    TestDatabase.reset();
  }

  // region listDatasets

  @Test
  void returns_empty_catalogue_when_no_datasets_exist() {
    assertThat(new Workbench(TestDatabase.dsl()).listDatasets(), is(empty()));
  }

  @Test
  void returns_all_datasets_ordered_by_name() {
    var dsl = TestDatabase.dsl();
    dsl.insertInto(SERIES).set(SERIES.NAME, "Zebra").execute();
    dsl.insertInto(SERIES).set(SERIES.NAME, "Alpha").execute();

    var names = new Workbench(dsl).listDatasets().stream()
      .map(Dataset::name)
      .toList();

    assertThat(names, contains("Alpha", "Zebra"));
  }

  @Test
  void dataset_carries_all_descriptive_metadata() {
    var dsl = TestDatabase.dsl();
    dsl.insertInto(SERIES)
      .set(SERIES.NAME, "CO₂ Levels")
      .set(SERIES.DESCRIPTION, "Mauna Loa CO₂ readings")
      .set(SERIES.SOURCE_URL, "https://example.com/co2.csv")
      .set(SERIES.X_LABEL, "Year")
      .set(SERIES.Y_LABEL, "ppm")
      .set(SERIES.POINT_COUNT, 800L)
      .execute();

    var dataset = new Workbench(dsl).listDatasets().getFirst();

    assertThat(dataset.name(), is("CO₂ Levels"));
    assertThat(dataset.description(), is("Mauna Loa CO₂ readings"));
    assertThat(dataset.sourceUrl(), is("https://example.com/co2.csv"));
    assertThat(dataset.xLabel(), is("Year"));
    assertThat(dataset.yLabel(), is("ppm"));
    assertThat(dataset.pointCount(), is(800L));
  }

  // endregion

  // region compare

  @Test
  void lttb_reduces_series_to_exactly_buckets_plus_two_points() {
    var dsl = TestDatabase.dsl();
    long id = insertSineWave(dsl, 500);

    var comparison = new Workbench(dsl).compare(id, Reduction.lttb(50));

    assertThat(comparison.reduced().size(), is(52)); // 50 buckets + first + last
  }

  @Test
  void rdp_reduces_series_to_fewer_points_than_original() {
    var dsl = TestDatabase.dsl();
    long id = insertSineWave(dsl, 500);

    var comparison = new Workbench(dsl).compare(id, Reduction.rdp(0.5));

    assertThat(comparison.reduced().size(), lessThan(500));
  }

  @Test
  void pip_reduces_series_to_exactly_the_target_size() {
    var dsl = TestDatabase.dsl();
    long id = insertSineWave(dsl, 500);

    var comparison = new Workbench(dsl).compare(id, Reduction.pip(40));

    assertThat(comparison.reduced().size(), is(40));
  }

  // endregion

  // region original series

  @Test
  void comparison_includes_every_original_point() {
    var dsl = TestDatabase.dsl();
    long id = insertSineWave(dsl, 300);

    var comparison = new Workbench(dsl).compare(id, Reduction.lttb(50));

    assertThat(comparison.original().size(), is(300));
  }

  @Test
  void original_points_are_ordered_by_x() {
    var dsl = TestDatabase.dsl();
    long id = insertSineWave(dsl, 100);

    var xs = new Workbench(dsl).compare(id, Reduction.lttb(20))
      .original().stream().map(Sample::x).toList();

    for (int i = 1; i < xs.size(); i++)
      assertThat(xs.get(i), greaterThanOrEqualTo(xs.get(i - 1)));
  }

  // endregion

  // region reduction statistics

  @Test
  void fitness_statistics_are_non_negative() {
    var dsl = TestDatabase.dsl();
    long id = insertSineWave(dsl, 300);

    var comparison = new Workbench(dsl).compare(id, Reduction.lttb(50));

    assertThat(comparison.rmse(),         greaterThanOrEqualTo(0.0));
    assertThat(comparison.maxDeviation(), greaterThanOrEqualTo(0.0));
  }

  @Test
  void more_buckets_produces_lower_or_equal_rmse() {
    var dsl = TestDatabase.dsl();
    long id = insertSineWave(dsl, 500);

    double coarseRmse = new Workbench(dsl).compare(id, Reduction.lttb(10)).rmse();
    double fineRmse   = new Workbench(dsl).compare(id, Reduction.lttb(100)).rmse();

    assertThat(fineRmse, lessThanOrEqualTo(coarseRmse));
  }

  @Test
  void comparison_records_non_negative_processing_time() {
    var dsl = TestDatabase.dsl();
    long id = insertSineWave(dsl, 200);

    var comparison = new Workbench(dsl).compare(id, Reduction.lttb(50));

    assertThat(comparison.processingTimeMs(), greaterThanOrEqualTo(0.0));
  }

  @Test
  void compression_ratio_equals_original_count_over_reduced_count() {
    var dsl = TestDatabase.dsl();
    long id = insertSineWave(dsl, 200);

    var comparison = new Workbench(dsl).compare(id, Reduction.lttb(50));

    double expected = 200.0 / comparison.reduced().size();
    assertThat(comparison.compressionRatio(), is(expected));
  }

  // endregion

  // region helpers

  private long insertSineWave(org.jooq.DSLContext dsl, int n) {
    long id = dsl.insertInto(SERIES)
      .set(SERIES.NAME, "sine-" + n)
      .set(SERIES.POINT_COUNT, (long) n)
      .returningResult(SERIES.ID)
      .fetchOne(SERIES.ID);

    var batch = dsl.batch(
      dsl.insertInto(DATA_POINTS)
        .set(DATA_POINTS.SERIES_ID, (Long) null)
        .set(DATA_POINTS.X, (Double) null)
        .set(DATA_POINTS.Y, (Double) null)
    );
    for (int i = 0; i < n; i++)
      batch.bind(id, (double) i, Math.sin(i * Math.PI / 50.0));
    batch.execute();

    return id;
  }

  // endregion
}
