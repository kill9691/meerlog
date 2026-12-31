-- AI 분석에 쓸 AI 서버(OpenAI 호환 API) 설정. 한 행만 둔다
CREATE TABLE ai_setting (
    id       BOOLEAN PRIMARY KEY DEFAULT TRUE CHECK (id),
    base_url TEXT NOT NULL,
    model    TEXT NOT NULL,
    api_key  TEXT
);

-- AI가 로그를 분석한 기록
CREATE TABLE analysis (
    id          BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    issue_id    BIGINT      REFERENCES issue (id) ON DELETE CASCADE,   -- 이슈 하나를 분석할 때
    question    TEXT,
    hours       INTEGER     NOT NULL,   -- 최근 몇 시간을 분석하는지
    language    TEXT        NOT NULL,
    time_zone   TEXT        NOT NULL,
    status      TEXT        NOT NULL,   -- QUEUED, RUNNING, DONE, FAILED
    model       TEXT,
    steps       TEXT[]      NOT NULL DEFAULT '{}',   -- AI가 조회한 내용
    result      TEXT,
    problem     TEXT,
    created_at  TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ
);
CREATE INDEX ix_analysis_issue_id ON analysis (issue_id);
CREATE INDEX ix_analysis_created_at ON analysis (created_at DESC);
