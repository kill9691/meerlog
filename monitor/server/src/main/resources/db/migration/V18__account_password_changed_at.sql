-- 비밀번호 마지막 변경 시각. 설정한 일수가 지나면 로그인 후 변경을 요구한다.
-- 기존 설치는 업그레이드 시점을 기준으로 삼아(DEFAULT now()) 바로 잠기지 않게 한다.
ALTER TABLE account ADD COLUMN password_changed_at TIMESTAMPTZ NOT NULL DEFAULT now();
