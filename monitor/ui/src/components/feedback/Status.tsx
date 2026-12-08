import type { ReactNode } from 'react';
import { t } from '../../i18n';
import { Notice } from './Notice';

type Props = { failed: boolean; loading: boolean; empty: boolean; children: ReactNode };

export function Status({ failed, loading, empty, children }: Props) {
  if (failed) {
    return <Notice tone="error">{t('status.failed')}</Notice>;
  }
  if (loading) {
    return <Notice>{t('status.loading')}</Notice>;
  }
  return empty && <Notice>{children}</Notice>;
}
