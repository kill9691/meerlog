CREATE TABLE collector (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        TEXT NOT NULL UNIQUE,
    server_url  TEXT NOT NULL,
    log_charset TEXT NOT NULL,
    time_zone   TEXT NOT NULL
);

CREATE TABLE collector_app (
    collector_id BIGINT NOT NULL REFERENCES collector (id) ON DELETE CASCADE,
    sort_order   INT    NOT NULL,
    name         TEXT   NOT NULL,
    log_dir      TEXT   NOT NULL,
    PRIMARY KEY (collector_id, sort_order)
);
