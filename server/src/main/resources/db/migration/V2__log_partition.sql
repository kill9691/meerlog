-- log를 날짜별(UTC) 파티션 테이블로 바꾸고 기존 로그를 옮긴다
ALTER TABLE log RENAME TO log_before_partition;
ALTER TABLE log_before_partition DROP CONSTRAINT log_pkey;
ALTER SEQUENCE log_id_seq RENAME TO log_before_partition_id_seq;
DROP INDEX ix_log_logged_at;

CREATE TABLE log (
    id          BIGSERIAL,
    logged_at   TIMESTAMPTZ NOT NULL,                -- 앱이 로그를 남긴 시각
    received_at TIMESTAMPTZ NOT NULL DEFAULT now(),  -- 서버가 받은 시각
    host        TEXT        NOT NULL,                -- 수집기가 실행 중인 PC 이름
    app         TEXT        NOT NULL,
    level       TEXT        NOT NULL,
    logger      TEXT        NOT NULL,
    message     TEXT        NOT NULL,                -- 스택트레이스 포함
    PRIMARY KEY (id, logged_at)
) PARTITION BY RANGE (logged_at);

CREATE INDEX ix_log_logged_at ON log (logged_at DESC);

DO $$
DECLARE
    day DATE;
BEGIN
    FOR day IN SELECT DISTINCT (logged_at AT TIME ZONE 'UTC')::date FROM log_before_partition LOOP
        EXECUTE format('CREATE TABLE %I PARTITION OF log FOR VALUES FROM (%L) TO (%L)',
                       'log_' || to_char(day, 'YYYYMMDD'), day || ' 00:00:00+00', (day + 1) || ' 00:00:00+00');
    END LOOP;
END $$;

INSERT INTO log (logged_at, received_at, host, app, level, logger, message)
SELECT logged_at, received_at, host, app, level, logger, message
FROM log_before_partition
ORDER BY id;

DROP TABLE log_before_partition;
