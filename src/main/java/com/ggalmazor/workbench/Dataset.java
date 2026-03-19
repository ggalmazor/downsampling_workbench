package com.ggalmazor.workbench;

/** Metadata for an ingested time-series dataset. */
public record Dataset(
  long id,
  String name,
  String description,
  String sourceUrl,
  String xLabel,
  String yLabel,
  long pointCount
) {}
