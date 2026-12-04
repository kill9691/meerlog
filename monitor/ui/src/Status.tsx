import type { ReactNode } from 'react';

type Props = { failed: boolean; loading: boolean; empty: boolean; children: ReactNode };

export function Status({ failed, loading, empty, children }: Props) {
  if (failed) {
    return (
      <p className="notice error" role="alert">
        서버에서 정보를 가져오지 못했어요. 자동으로 다시 시도하고 있어요.
      </p>
    );
  }
  if (loading) {
    return <p className="notice">불러오는 중이에요.</p>;
  }
  return empty && <p className="notice">{children}</p>;
}
