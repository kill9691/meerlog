-- 현황 그래프용 로그 건수. 로그 저장과 같은 트랜잭션에서 더한다
CREATE TABLE log_count_minute (
    bucket_at TIMESTAMPTZ NOT NULL,   -- 분 시작(UTC epoch 기준 내림)
    app       TEXT        NOT NULL,
    level     TEXT        NOT NULL,
    count     BIGINT      NOT NULL,
    PRIMARY KEY (bucket_at, app, level)
);

CREATE TABLE log_count_hour (
    bucket_at TIMESTAMPTZ NOT NULL,   -- 시 시작(UTC epoch 기준 내림)
    app       TEXT        NOT NULL,
    level     TEXT        NOT NULL,
    count     BIGINT      NOT NULL,
    PRIMARY KEY (bucket_at, app, level)
);

-- 기존 로그 최근 7일 채우기
INSERT INTO log_count_minute (bucket_at, app, level, count)
SELECT to_timestamp(floor(extract(epoch FROM logged_at) / 60) * 60), app, level, count(*)
FROM log
WHERE logged_at >= to_timestamp(floor(extract(epoch FROM now() - interval '7 days') / 3600) * 3600)
GROUP BY 1, 2, 3;

INSERT INTO log_count_hour (bucket_at, app, level, count)
SELECT to_timestamp(floor(extract(epoch FROM bucket_at) / 3600) * 3600), app, level, sum(count)
FROM log_count_minute
GROUP BY 1, 2, 3;
