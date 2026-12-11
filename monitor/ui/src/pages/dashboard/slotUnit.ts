import { t } from '../../i18n';
import type { MessageKey } from '../../messages/types';

const UNIT_KEYS: Record<number, MessageKey> = {
  1: 'slot.1s',
  5: 'slot.5s',
  10: 'slot.10s',
  60: 'slot.1m',
  300: 'slot.5m',
  900: 'slot.15m',
  3600: 'slot.1h',
};

export function slotUnit(seconds: number) {
  const key = UNIT_KEYS[seconds];
  if (key === undefined) {
    return t('slot.seconds', { seconds });
  }
  return t(key);
}
