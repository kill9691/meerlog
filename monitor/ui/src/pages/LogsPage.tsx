import type { ChangeEvent, FormEvent } from 'react';
import { toDateTimeInput } from '../format';
import { t } from '../i18n';
import { LogResults } from '../LogResults';
import type { MessageKey } from '../messages/types';
import { logsLink, navigate, type Query, toSearch } from '../route';

const DEFAULT_HOURS = '24';
const CUSTOM = 'custom';
const MINUTE_MILLIS = 60 * 1000;
const DAY_MILLIS = 24 * 60 * MINUTE_MILLIS;
const LEVELS = ['ERROR', 'WARN', 'INFO', 'DEBUG', 'TRACE'];
const PERIODS: [string, MessageKey][] = [
  ['1', 'logs.period.1'],
  ['24', 'logs.period.24'],
  ['72', 'logs.period.72'],
  ['168', 'logs.period.168'],
  ['720', 'logs.period.720'],
  [CUSTOM, 'logs.period.custom'],
];

function periodQuery({ hours, from, to }: Query): Query {
  if (hours !== CUSTOM) {
    return { hours };
  }
  const period: Query = {};
  if (from) {
    period.from = new Date(from).toISOString();
  }
  if (to) {
    period.to = new Date(Date.parse(to) + MINUTE_MILLIS).toISOString();
  }
  return period;
}

function selectedPeriod(form: FormData): Query {
  const hours = String(form.get('hours'));
  if (hours !== CUSTOM) {
    return { hours, from: '', to: '' };
  }
  if (form.has('from')) {
    return { hours, from: String(form.get('from')), to: String(form.get('to')) };
  }
  const now = Date.now();
  return { hours, from: toDateTimeInput(now - DAY_MILLIS), to: toDateTimeInput(now) };
}

export function LogsPage({ query }: { query: Query }) {
  const { app = '', host = '', level = '', keyword = '', hours = DEFAULT_HOURS } = query;
  const { from = '', to = '' } = query;
  const filters = { app, host, level, keyword, hours, from, to };
  const isReversed = hours === CUSTOM && from !== '' && to !== '' && from > to;
  const url = `/api/logs?${toSearch({ app, host, level, keyword, ...periodQuery(filters) })}`;

  function search(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    navigate(
      logsLink({
        ...filters,
        keyword: String(form.get('keyword')).trim(),
        level: String(form.get('level')),
        ...selectedPeriod(form),
      }),
    );
  }

  function submitForm(event: ChangeEvent<HTMLSelectElement>) {
    event.currentTarget.form?.requestSubmit();
  }

  return (
    <>
      <h1>{t('nav.logs')}</h1>
      <form className="filters" onSubmit={search} key={toSearch(filters)}>
        <input
          type="search"
          name="keyword"
          defaultValue={keyword}
          placeholder={t('logs.search')}
          aria-label={t('logs.search')}
        />
        <select name="level" defaultValue={level} onChange={submitForm} aria-label={t('logs.level')}>
          <option value="">{t('logs.allLevels')}</option>
          {LEVELS.map((name) => (
            <option key={name}>{name}</option>
          ))}
        </select>
        <select name="hours" defaultValue={hours} onChange={submitForm} aria-label={t('logs.period')}>
          {PERIODS.map(([value, label]) => (
            <option key={value} value={value}>
              {t(label)}
            </option>
          ))}
        </select>
        {hours === CUSTOM && (
          <span className="period">
            <input
              type="datetime-local"
              name="from"
              defaultValue={from}
              aria-label={t('logs.from')}
            />
            ~
            <input type="datetime-local" name="to" defaultValue={to} aria-label={t('logs.to')} />
          </span>
        )}
        <button type="submit">{t('logs.submit')}</button>
        {app && (
          <a className="chip" href={logsLink({ ...filters, app: '' })}>
            {t('logs.appFilter', { app })} <span aria-label={t('logs.clearFilter')}>×</span>
          </a>
        )}
        {host && (
          <a className="chip" href={logsLink({ ...filters, host: '' })}>
            {t('logs.hostFilter', { host })} <span aria-label={t('logs.clearFilter')}>×</span>
          </a>
        )}
      </form>
      <LogResults url={url} key={url}>
        {isReversed && t('logs.reversed')}
        {!isReversed && t('logs.empty')}
      </LogResults>
    </>
  );
}
