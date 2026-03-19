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
    var points = dsl.selectFrom(DATA_POINTS)
      .where(DATA_POINTS.SERIES_ID.eq(datasetId))
      .orderBy(DATA_POINTS.X)
      .fetch(r -> DoublePoint.of(r.getX(), r.getY()));

    if (points.isEmpty())
      return new Comparison(List.of(), List.of(), 0.0, 0.0, 0.0, 0.0);

    var start = System.nanoTime();
    var reduced = switch (reduction) {
      case Reduction.Lttb(int buckets)   -> Downsampling.lttb(points, buckets);
      case Reduction.Rdp(double epsilon) -> Downsampling.rdp(points, epsilon);
      case Reduction.Pip(int targetSize) -> Downsampling.pip(points, targetSize);
    };
    var processingTimeMs = (System.nanoTime() - start) / 1_000_000.0;

    var originalSamples  = points.stream().map(p -> new Sample(p.x(), p.y())).toList();
    var reducedSamples   = reduced.stream().map(p -> new Sample(p.x(), p.y())).toList();
    var compressionRatio = (double) originalSamples.size() / reducedSamples.size();
    var fitness          = computeFitness(originalSamples, reducedSamples);

    return new Comparison(
      originalSamples, reducedSamples,
      processingTimeMs, compressionRatio,
      fitness[0], fitness[1]
    );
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

  /** Returns [rmse, maxDeviation] by linearly interpolating the reduced series at each original x. */
  private static double[] computeFitness(List<Sample> original, List<Sample> reduced) {
    if (reduced.isEmpty()) return new double[]{0.0, 0.0};

    var rxs = reduced.stream().mapToDouble(Sample::x).toArray();
    var rys = reduced.stream().mapToDouble(Sample::y).toArray();

    double sumSquaredError = 0.0;
    double maxDeviation    = 0.0;

    for (var p : original) {
      int idx = Arrays.binarySearch(rxs, p.x());
      double yInterp;
      if (idx >= 0) {
        yInterp = rys[idx];
      } else {
        int hi = -(idx + 1);
        int lo = hi - 1;
        if      (lo < 0)           yInterp = rys[0];
        else if (hi >= rxs.length) yInterp = rys[rxs.length - 1];
        else {
          double t = (p.x() - rxs[lo]) / (rxs[hi] - rxs[lo]);
          yInterp = rys[lo] + t * (rys[hi] - rys[lo]);
        }
      }
      double error = Math.abs(p.y() - yInterp);
      sumSquaredError += error * error;
      maxDeviation     = Math.max(maxDeviation, error);
    }

    return new double[]{
      Math.sqrt(sumSquaredError / original.size()),
      maxDeviation
    };
  }
}
