-- 이슈 생성 시각(서버 기준)과 마지막 재발 시각
ALTER TABLE issue ADD COLUMN created_at TIMESTAMPTZ;
UPDATE issue SET created_at = first_seen;
ALTER TABLE issue ALTER COLUMN created_at SET NOT NULL;
ALTER TABLE issue ALTER COLUMN created_at SET DEFAULT now();
ALTER TABLE issue ADD COLUMN reopened_at TIMESTAMPTZ;
CREATE INDEX ix_issue_created_at ON issue (created_at DESC);
CREATE INDEX ix_issue_reopened_at ON issue (reopened_at DESC) WHERE reopened_at IS NOT NULL;

-- 이슈별 10분 칸 횟수 (급증 판별)
CREATE TABLE issue_count (
    issue_id  BIGINT      NOT NULL REFERENCES issue (id) ON DELETE CASCADE,
    bucket_at TIMESTAMPTZ NOT NULL,   -- 10분 시작(UTC epoch 기준 내림)
    count     BIGINT      NOT NULL,
    PRIMARY KEY (issue_id, bucket_at)
);
CREATE INDEX ix_issue_count_bucket_at ON issue_count (bucket_at);

-- 기존 로그 최근 2일 채우기
INSERT INTO issue_count (issue_id, bucket_at, count)
SELECT issue_id, to_timestamp(floor(extract(epoch FROM logged_at) / 600) * 600), count(*)
FROM log
WHERE issue_id IS NOT NULL AND logged_at >= now() - interval '2 days'
GROUP BY 1, 2;
