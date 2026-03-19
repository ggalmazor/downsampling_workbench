package com.ggalmazor.workbench;

import com.ggalmazor.downsampling.Downsampling;
import com.ggalmazor.downsampling.DoublePoint;
import org.jooq.DSLContext;

import java.util.Arrays;
import java.util.List;

import static com.ggalmazor.workbench.db.generated.Tables.DATA_POINTS;
import static com.ggalmazor.workbench.db.generated.Tables.SERIES;

public class Workbench {

  private final DSLContext dsl;

  public Workbench(DSLContext dsl) {
    this.dsl = dsl;
  }

  public Comparison compare(long datasetId, Reduction reduction) {
    var raw = fetchDataPoints(datasetId);
    if (raw.isEmpty())
      return new Comparison(List.of(), List.of(), 0.0, 0.0, 0.0, 0.0);

    var start   = System.nanoTime();
    var reduced = applyReduction(raw, reduction);
    var elapsed = (System.nanoTime() - start) / 1_000_000.0;

    var original         = asSamples(raw);
    var downsampled      = asSamples(reduced);
    var compressionRatio = (double) original.size() / downsampled.size();
    var fitness          = measureFitness(original, downsampled);

    return new Comparison(original, downsampled, elapsed, compressionRatio, fitness.rmse(), fitness.maxDeviation());
  }

  public List<Dataset> listDatasets() {
    return dsl.selectFrom(SERIES)
      .orderBy(SERIES.NAME)
      .fetch(r -> new Dataset(
        r.getId(),
        r.getName(),
        r.getDescription(),
        r.getSourceUrl(),
        r.getXLabel(),
        r.getYLabel(),
        r.getPointCount()
      ));
  }

  private List<DoublePoint> fetchDataPoints(long datasetId) {
    return dsl.selectFrom(DATA_POINTS)
      .where(DATA_POINTS.SERIES_ID.eq(datasetId))
      .orderBy(DATA_POINTS.X)
      .fetch(r -> DoublePoint.of(r.getX(), r.getY()));
  }

  private static List<DoublePoint> applyReduction(List<DoublePoint> points, Reduction reduction) {
    return switch (reduction) {
      case Reduction.Lttb(int buckets)   -> Downsampling.lttb(points, buckets);
      case Reduction.Rdp(double epsilon) -> Downsampling.rdp(points, epsilon);
      case Reduction.Pip(int targetSize) -> Downsampling.pip(points, targetSize);
    };
  }

  private static List<Sample> asSamples(List<DoublePoint> points) {
    return points.stream().map(p -> new Sample(p.x(), p.y())).toList();
  }

  record Fitness(double rmse, double maxDeviation) {}

  /** Measures fitness by linearly interpolating the reduced series at each original x. */
  static Fitness measureFitness(List<Sample> original, List<Sample> reduced) {
    if (reduced.isEmpty()) return new Fitness(0.0, 0.0);

    var rxs = reduced.stream().mapToDouble(Sample::x).toArray();
    var rys = reduced.stream().mapToDouble(Sample::y).toArray();

    double sumSquaredError = 0.0;
    double maxDeviation    = 0.0;

    for (var p : original) {
      double yInterp = interpolate(rxs, rys, p.x());
      double error   = Math.abs(p.y() - yInterp);
      sumSquaredError += error * error;
      maxDeviation     = Math.max(maxDeviation, error);
    }

    return new Fitness(
      Math.sqrt(sumSquaredError / original.size()),
      maxDeviation
    );
  }

  private static double interpolate(double[] xs, double[] ys, double x) {
    int idx = Arrays.binarySearch(xs, x);
    if (idx >= 0) return ys[idx];

    int hi = -(idx + 1);
    int lo = hi - 1;
    if (lo < 0)           return ys[0];
    if (hi >= xs.length)  return ys[xs.length - 1];

    double t = (x - xs[lo]) / (xs[hi] - xs[lo]);
    return ys[lo] + t * (ys[hi] - ys[lo]);
  }
}
