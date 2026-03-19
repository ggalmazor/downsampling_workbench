package com.ggalmazor.workbench;

public record Dataset(
  long id,
  String name,
  String description,
  String sourceUrl,
  String xLabel,
  String yLabel,
  long pointCount
) {}
