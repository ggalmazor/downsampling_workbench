package com.ggalmazor.workbench;

import java.util.List;

public record Comparison(
  List<Sample> original,
  List<Sample> reduced,
  double processingTimeMs,
  double compressionRatio,
  double rmse,
  double maxDeviation
) {}
