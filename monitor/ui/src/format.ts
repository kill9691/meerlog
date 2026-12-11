import { getLanguage, t } from './i18n';

type Formatters = {
  dateTime: Intl.DateTimeFormat;
  clock: Intl.DateTimeFormat;
  fullDateTime: Intl.DateTimeFormat;
  relative: Intl.RelativeTimeFormat;
  number: Intl.NumberFormat;
};

const MINUTE = 60;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;
const formattersByLanguage = new Map<string, Formatters>();

function createFormatters(language: string): Formatters {
  return {
    dateTime: new Intl.DateTimeFormat(language, {
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hourCycle: 'h23',
    }),
    clock: new Intl.DateTimeFormat(language, {
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hourCycle: 'h23',
    }),
    fullDateTime: new Intl.DateTimeFormat(language, { dateStyle: 'long', timeStyle: 'medium' }),
    relative: new Intl.RelativeTimeFormat(language, { numeric: 'auto' }),
    number: new Intl.NumberFormat(language),
  };
}

function formatters() {
  const language = getLanguage();
  const cached = formattersByLanguage.get(language);
  if (cached) {
    return cached;
  }
  const created = createFormatters(language);
  formattersByLanguage.set(language, created);
  return created;
}

export function formatTime(iso: string) {
  return formatters().dateTime.format(new Date(iso));
}

export function formatClock(iso: string) {
  return formatters().clock.format(new Date(iso));
}

export function formatFullTime(iso: string) {
  return formatters().fullDateTime.format(new Date(iso));
}

export function formatAgo(iso: string) {
  const { relative } = formatters();
  const seconds = Math.max(0, Math.round((Date.now() - Date.parse(iso)) / 1000));
  if (seconds < MINUTE) {
    return t('time.justNow');
  }
  if (seconds < HOUR) {
    return relative.format(-Math.floor(seconds / MINUTE), 'minute');
  }
  if (seconds < DAY) {
    return relative.format(-Math.floor(seconds / HOUR), 'hour');
  }
  return relative.format(-Math.floor(seconds / DAY), 'day');
}

export function formatCount(count: number) {
  return formatters().number.format(count);
}

function pad(value: number) {
  return String(value).padStart(2, '0');
}

export function toDateTimeInput(millis: number) {
  const date = new Date(millis);
  const day = [date.getFullYear(), pad(date.getMonth() + 1), pad(date.getDate())].join('-');
  return `${day}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export function toDateTimeSecondsInput(millis: number) {
  return `${toDateTimeInput(millis)}:${pad(new Date(millis).getSeconds())}`;
}

export function startOfToday() {
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  return today.toISOString();
}
