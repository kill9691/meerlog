CREATE TABLE log (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    logged_at   TIMESTAMPTZ NOT NULL,                -- 앱이 로그를 남긴 시각
    received_at TIMESTAMPTZ NOT NULL DEFAULT now(),  -- 서버가 받은 시각
    host        TEXT        NOT NULL,                -- 수집기가 실행 중인 PC 이름
    app         TEXT        NOT NULL,
    level       TEXT        NOT NULL,
    logger      TEXT        NOT NULL,
    message     TEXT        NOT NULL                 -- 스택트레이스 포함
);

CREATE INDEX ix_log_logged_at ON log (logged_at DESC);
