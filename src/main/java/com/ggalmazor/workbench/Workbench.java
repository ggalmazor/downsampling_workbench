package com.ggalmazor.workbench;

import com.ggalmazor.downsampling.Downsampling;
import com.ggalmazor.downsampling.DoublePoint;
import org.jooq.DSLContext;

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
      return new Comparison(List.of(), List.of(), 0.0, 0.0);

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
    return new Comparison(originalSamples, reducedSamples, processingTimeMs, compressionRatio);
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
}
