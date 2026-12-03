-- 이슈: (서비스, fingerprint)당 1행
CREATE TABLE issue (
    id               BIGSERIAL     PRIMARY KEY,
    service_name     VARCHAR(255)  NOT NULL,
    fingerprint      VARCHAR(64)   NOT NULL,
    exception_type   VARCHAR(500),
    title            VARCHAR(1000) NOT NULL,
    culprit          VARCHAR(1000),
    status           VARCHAR(20)   NOT NULL,
    event_count      BIGINT        NOT NULL,
    first_seen       TIMESTAMPTZ   NOT NULL,
    last_seen        TIMESTAMPTZ   NOT NULL,
    resolved_at      TIMESTAMPTZ,
    regression_count INT           NOT NULL DEFAULT 0,
    last_trace_id    VARCHAR(32),
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uk_issue_service_fingerprint UNIQUE (service_name, fingerprint),
    CONSTRAINT ck_issue_status CHECK (status IN ('UNRESOLVED', 'RESOLVED', 'IGNORED'))
);

CREATE INDEX ix_issue_last_seen ON issue (last_seen DESC);

-- 폴링 커서. 위치는 ClickHouse Timestamp(DateTime64(9))와 맞추려고 epoch 나노초로 저장
CREATE TABLE poll_cursor (
    name           VARCHAR(64) PRIMARY KEY,
    position_nanos BIGINT      NOT NULL,
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 처리한 로그 키 (lookback 재조회 시 중복 집계 방지). 오래된 키는 폴러가 정리
CREATE TABLE processed_event (
    event_key        BIGINT PRIMARY KEY,
    event_time_nanos BIGINT NOT NULL
);

CREATE INDEX ix_processed_event_time ON processed_event (event_time_nanos);
