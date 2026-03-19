package com.ggalmazor.workbench;

import java.util.List;

/** Result of comparing all three algorithms against the same dataset. */
public record MultiComparison(
  List<Sample> original,
  List<AlgorithmResult> results
) {

  record AlgorithmResult(
    String algorithm,
    String paramLabel,
    String paramValue,
    List<Sample> reduced,
    double processingTimeMs,
    double compressionRatio,
    int outputPoints,
    double rmse,
    double maxDeviation
  ) {}
}
