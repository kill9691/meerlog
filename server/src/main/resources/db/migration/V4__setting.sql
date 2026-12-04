-- 화면에서 바꾼 설정. 저장된 적이 없으면 환경 변수 값을 쓴다
CREATE TABLE setting (
    id                 BOOLEAN PRIMARY KEY DEFAULT TRUE CHECK (id),   -- 항상 한 줄
    log_retention_days INT     NOT NULL CHECK (log_retention_days >= 1)
);
