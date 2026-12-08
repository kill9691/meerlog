CREATE TABLE collector_heartbeat (
    id           BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    collector_id BIGINT      NOT NULL REFERENCES collector (id) ON DELETE CASCADE,
    host         TEXT        NOT NULL,
    received_at  TIMESTAMPTZ NOT NULL,
    UNIQUE (collector_id, host)
);

CREATE TABLE collector_heartbeat_app (
    heartbeat_id BIGINT NOT NULL REFERENCES collector_heartbeat (id) ON DELETE CASCADE,
    sort_order   INT    NOT NULL,
    name         TEXT   NOT NULL,
    log_status   TEXT   NOT NULL,
    last_log_at  TIMESTAMPTZ,
    health       TEXT,
    PRIMARY KEY (heartbeat_id, sort_order)
);
