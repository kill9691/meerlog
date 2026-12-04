const dateTime = new Intl.DateTimeFormat('ko-KR', {
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
  hour12: false,
});
const clock = new Intl.DateTimeFormat('ko-KR', {
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
  hour12: false,
});
const fullDateTime = new Intl.DateTimeFormat('ko-KR', { dateStyle: 'long', timeStyle: 'medium' });
const relative = new Intl.RelativeTimeFormat('ko-KR', { numeric: 'auto' });

const MINUTE = 60;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;

export function formatTime(iso: string) {
  return dateTime.format(new Date(iso));
}

export function formatClock(iso: string) {
  return clock.format(new Date(iso));
}

export function formatFullTime(iso: string) {
  return fullDateTime.format(new Date(iso));
}

export function formatAgo(iso: string) {
  const seconds = Math.max(0, Math.round((Date.now() - Date.parse(iso)) / 1000));
  if (seconds < MINUTE) {
    return '방금 전';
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
  return count.toLocaleString('ko-KR');
}

export function toDateTimeInput(millis: number) {
  const pad = (value: number) => String(value).padStart(2, '0');
  const date = new Date(millis);
  const day = [date.getFullYear(), pad(date.getMonth() + 1), pad(date.getDate())].join('-');
  return `${day}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}
