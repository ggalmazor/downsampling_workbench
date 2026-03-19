CREATE TABLE series (
    id          BIGSERIAL           PRIMARY KEY,
    name        VARCHAR(255)        NOT NULL,
    description TEXT,
    source_url  TEXT,
    x_label     VARCHAR(100),
    y_label     VARCHAR(100),
    point_count BIGINT              NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ         NOT NULL DEFAULT NOW()
);

CREATE TABLE data_points (
    series_id   BIGINT              NOT NULL REFERENCES series(id) ON DELETE CASCADE,
    x           DOUBLE PRECISION    NOT NULL,
    y           DOUBLE PRECISION    NOT NULL
);

CREATE INDEX idx_data_points_series_id_x ON data_points (series_id, x);
