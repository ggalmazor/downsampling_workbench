package com.ggalmazor.workbench;

import java.util.List;

/** Result of a single-algorithm comparison: original and reduced series with statistics. */
public record Comparison(
  List<Sample> original,
  List<Sample> reduced,
  double processingTimeMs,
  double compressionRatio,
  double rmse,
  double maxDeviation
) {}
