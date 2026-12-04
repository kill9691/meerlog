-- 같은 에러를 묶은 이슈
CREATE TABLE issue (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    app         TEXT        NOT NULL,
    fingerprint TEXT        NOT NULL,   -- 같은 에러인지 판단하는 값
    title       TEXT        NOT NULL,
    location    TEXT,                   -- 에러가 난 코드 위치
    event_count BIGINT      NOT NULL,
    first_seen  TIMESTAMPTZ NOT NULL,
    last_seen   TIMESTAMPTZ NOT NULL,
    hosts       TEXT[]      NOT NULL,   -- 에러가 난 PC 이름들
    UNIQUE (app, fingerprint)
);

CREATE INDEX ix_issue_last_seen ON issue (last_seen DESC);

ALTER TABLE log ADD COLUMN issue_id BIGINT;
CREATE INDEX ix_log_issue_id ON log (issue_id, logged_at DESC) WHERE issue_id IS NOT NULL;
