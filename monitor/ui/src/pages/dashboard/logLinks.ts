import { toDateTimeSecondsInput } from '../../format';
import { logsLink } from '../../route';

const SECOND_MILLIS = 1000;
const CUSTOM_PERIOD = 'custom';

export type RangeLink = (fromMillis: number, toMillis: number, level?: string) => string;

export function logsRangeLink(app: string): RangeLink {
  return (fromMillis, toMillis, level = '') =>
    logsLink({
      app,
      level,
      hours: CUSTOM_PERIOD,
      from: toDateTimeSecondsInput(fromMillis),
      to: toDateTimeSecondsInput(toMillis - SECOND_MILLIS),
    });
}
