import type { ReactNode } from 'react';
import { t } from './i18n';

type Props = { failed: boolean; loading: boolean; empty: boolean; children: ReactNode };

export function Status({ failed, loading, empty, children }: Props) {
  if (failed) {
    return (
      <p className="notice error" role="alert">
        {t('status.failed')}
      </p>
    );
  }
  if (loading) {
    return <p className="notice">{t('status.loading')}</p>;
  }
  return empty && <p className="notice">{children}</p>;
}
