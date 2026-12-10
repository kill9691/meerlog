import type { AppState } from './api/types';
import { t } from './i18n';

export type LogFormatState = { warning: boolean; text: string };

export function describeLogFormat({ logFormatStatus, formats }: AppState): LogFormatState | null {
  switch (logFormatStatus) {
    case 'NO_MATCH':
      return { warning: true, text: t('logFormat.status.NO_MATCH') };
    case 'INVALID':
      return { warning: true, text: t('logFormat.status.INVALID') };
    case 'OUTDATED':
      return { warning: true, text: t('logFormat.status.OUTDATED') };
    case 'APPLIED':
      return { warning: false, text: t('logFormat.status.APPLIED') };
    case 'AUTO':
      return describeAuto(formats);
    case null:
      return null;
  }
}

function describeAuto(formats: string[]): LogFormatState {
  if (formats.length === 0) {
    return { warning: false, text: t('logFormat.status.AUTO') };
  }
  return {
    warning: false,
    text: t('logFormat.status.autoFormats', { formats: formats.join(', ') }),
  };
}

export function describeFormats({ formats }: AppState) {
  if (formats.length === 0) {
    return '';
  }
  return t('logFormat.formats', { formats: formats.join(', ') });
}
