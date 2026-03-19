package com.ggalmazor.workbench;

import org.jooq.DSLContext;

import java.util.List;

import static com.ggalmazor.workbench.db.generated.Tables.SERIES;

public class Workbench {

  private final DSLContext dsl;

  public Workbench(DSLContext dsl) {
    this.dsl = dsl;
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
