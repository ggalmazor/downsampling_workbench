package com.ggalmazor.workbench;

import java.util.List;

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
