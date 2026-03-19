package com.ggalmazor.workbench;

import com.ggalmazor.downsampling.DoublePoint;
import com.ggalmazor.downsampling.Downsampling;
import org.jooq.DSLContext;

import java.util.Arrays;
import java.util.List;

import static com.ggalmazor.workbench.db.generated.Tables.DATA_POINTS;
import static com.ggalmazor.workbench.db.generated.Tables.SERIES;

/** Core service: fetches time-series data, applies downsampling, and measures fitness. */
public class Workbench {

  private final DSLContext dsl;

  /** Creates a Workbench backed by the given jOOQ context. */
  public Workbench(DSLContext dsl) {
    this.dsl = dsl;
  }

  /** Compares original and downsampled series using the full x-range. */
  public Comparison compare(long datasetId, Reduction reduction) {
    return compare(datasetId, reduction, null, null);
  }

  /** Compares original and downsampled series, optionally filtered to an x-range. */
  public Comparison compare(long datasetId, Reduction reduction, Double xMin, Double xMax) {
    var raw = fetchDataPoints(datasetId, xMin, xMax);
    if (raw.isEmpty()) return new Comparison(List.of(), List.of(), 0.0, 0.0, 0.0, 0.0);

    var start = System.nanoTime();
    var reduced = applyReduction(raw, reduction);
    var elapsed = (System.nanoTime() - start) / 1_000_000.0;

    var original = asSamples(raw);
    var downsampled = asSamples(reduced);
    var compressionRatio = (double) original.size() / downsampled.size();
    var fitness = measureFitness(original, downsampled);

    return new Comparison(original, downsampled, elapsed, compressionRatio, fitness.rmse(), fitness.maxDeviation());
  }

  /** Returns all datasets ordered by name. */
  public List<Dataset> listDatasets() {
    return dsl.selectFrom(SERIES)
      .orderBy(SERIES.NAME)
      .fetch(r -> new Dataset(
        r.getId(), r.getName(), r.getDescription(),
        r.getSourceUrl(), r.getXLabel(), r.getYLabel(), r.getPointCount()
      ));
  }

  /** Runs all three algorithms against the same dataset using the full x-range. */
  public MultiComparison compareAll(long datasetId, int targetPoints) {
    return compareAll(datasetId, targetPoints, null, null);
  }

  /** Runs all three algorithms against the same dataset, optionally filtered to an x-range. */
  public MultiComparison compareAll(long datasetId, int targetPoints, Double xMin, Double xMax) {
    var raw = fetchDataPoints(datasetId, xMin, xMax);
    if (raw.isEmpty()) return new MultiComparison(List.of(), List.of());

    var original = asSamples(raw);
    var rdpEpsilon = findRdpEpsilon(raw, targetPoints);
    var results = List.of(
      buildResult("lttb", "buckets", String.valueOf(targetPoints), raw, original, Reduction.lttb(targetPoints)),
      buildResult("rdp", "epsilon", String.format("%.6f", rdpEpsilon), raw, original, Reduction.rdp(rdpEpsilon)),
      buildResult("pip", "target", String.valueOf(targetPoints), raw, original, Reduction.pip(targetPoints))
    );
    return new MultiComparison(original, results);
  }

  private static MultiComparison.AlgorithmResult buildResult(
    String name, String paramLabel, String paramValue,
    List<DoublePoint> raw, List<Sample> original, Reduction reduction
  ) {
    var start = System.nanoTime();
    var reduced = applyReduction(raw, reduction);
    var elapsed = (System.nanoTime() - start) / 1_000_000.0;

    var downsampled = asSamples(reduced);
    var compressionRatio = (double) original.size() / downsampled.size();
    var fitness = measureFitness(original, downsampled);

    return new MultiComparison.AlgorithmResult(
      name, paramLabel, paramValue, downsampled, elapsed,
      compressionRatio, downsampled.size(), fitness.rmse(), fitness.maxDeviation()
    );
  }

  /**
   * Binary-searches for an RDP epsilon that produces approximately {@code targetSize} points.
   */
  static double findRdpEpsilon(List<DoublePoint> points, int targetSize) {
    double lo = 0.0;
    double hi = points.stream().mapToDouble(DoublePoint::y).summaryStatistics().getMax()
      - points.stream().mapToDouble(DoublePoint::y).summaryStatistics().getMin();
    if (hi <= 0) hi = 1.0;

    while (Downsampling.rdp(points, hi).size() > targetSize && hi < 1e15) hi *= 2;

    double bestEpsilon = hi;
    int bestDiff = Math.abs(Downsampling.rdp(points, hi).size() - targetSize);

    for (int i = 0; i < 30 && bestDiff > 0; i++) {
      double mid = (lo + hi) / 2;
      int size = Downsampling.rdp(points, mid).size();
      int diff = Math.abs(size - targetSize);

      if (diff < bestDiff) {
        bestDiff = diff;
        bestEpsilon = mid;
      }

      if (size > targetSize) lo = mid;
      else hi = mid;
    }

    return bestEpsilon;
  }

  private static List<DoublePoint> applyReduction(List<DoublePoint> points, Reduction reduction) {
    int n = points.size();
    return switch (reduction) {
      case Reduction.Lttb(int buckets) -> n <= buckets + 2 ? points : Downsampling.lttb(points, buckets);
      case Reduction.Rdp(double epsilon) -> Downsampling.rdp(points, epsilon);
      case Reduction.Pip(int targetSize) -> n <= targetSize ? points : Downsampling.pip(points, targetSize);
    };
  }

  private static List<Sample> asSamples(List<DoublePoint> points) {
    return points.stream().map(p -> new Sample(p.x(), p.y())).toList();
  }

  /** Measures fitness by linearly interpolating the reduced series at each original x. */
  static Fitness measureFitness(List<Sample> original, List<Sample> reduced) {
    if (reduced.isEmpty()) return new Fitness(0.0, 0.0);

    var rxs = reduced.stream().mapToDouble(Sample::x).toArray();
    var rys = reduced.stream().mapToDouble(Sample::y).toArray();

    double sumSquaredError = 0.0;
    double maxDeviation = 0.0;

    for (var p : original) {
      double yInterp = interpolate(rxs, rys, p.x());
      double error = Math.abs(p.y() - yInterp);
      sumSquaredError += error * error;
      maxDeviation = Math.max(maxDeviation, error);
    }

    return new Fitness(Math.sqrt(sumSquaredError / original.size()), maxDeviation);
  }

  private static double interpolate(double[] xs, double[] ys, double x) {
    int idx = Arrays.binarySearch(xs, x);
    if (idx >= 0) return ys[idx];

    int hi = -(idx + 1);
    int lo = hi - 1;
    if (lo < 0) return ys[0];
    if (hi >= xs.length) return ys[xs.length - 1];

    double t = (x - xs[lo]) / (xs[hi] - xs[lo]);
    return ys[lo] + t * (ys[hi] - ys[lo]);
  }

  private List<DoublePoint> fetchDataPoints(long datasetId, Double xMin, Double xMax) {
    var condition = DATA_POINTS.SERIES_ID.eq(datasetId);
    if (xMin != null) condition = condition.and(DATA_POINTS.X.ge(xMin));
    if (xMax != null) condition = condition.and(DATA_POINTS.X.le(xMax));

    return dsl.selectFrom(DATA_POINTS)
      .where(condition)
      .orderBy(DATA_POINTS.X)
      .fetch(r -> DoublePoint.of(r.getX(), r.getY()));
  }

  /** RMSE and max deviation between original and reduced series. */
  record Fitness(double rmse, double maxDeviation) {}
}
