import { type ChangeEvent, type FormEvent, useState } from 'react';
import { Button } from '../../components/inputs/Button';
import { FilterChip } from '../../components/inputs/FilterChip';
import { Select } from '../../components/inputs/Select';
import { TextInput } from '../../components/inputs/TextInput';
import { toDateTimeInput } from '../../format';
import { t } from '../../i18n';
import type { MessageKey } from '../../messages/types';
import { logsLink, navigate, type Query, toSearch } from '../../route';
import { LogResults } from './LogResults';
import styles from './LogsPage.module.scss';

const DEFAULT_HOURS = '24';
const CUSTOM = 'custom';
const SECOND_MILLIS = 1000;
const MINUTE_MILLIS = 60 * SECOND_MILLIS;
const DAY_MILLIS = 24 * 60 * MINUTE_MILLIS;
const WITH_SECONDS = /T\d{2}:\d{2}:\d{2}/;
const LEVELS = ['ERROR', 'WARN', 'INFO', 'DEBUG', 'TRACE'];
const PERIODS: [string, MessageKey][] = [
  ['1', 'logs.period.1'],
  ['24', 'logs.period.24'],
  ['72', 'logs.period.72'],
  ['168', 'logs.period.168'],
  ['720', 'logs.period.720'],
  [CUSTOM, 'logs.period.custom'],
];

function hasSeconds(value: string) {
  return WITH_SECONDS.test(value);
}

function inclusiveMillis(value: string) {
  if (hasSeconds(value)) {
    return SECOND_MILLIS;
  }
  return MINUTE_MILLIS;
}

function inputStep(usesSeconds: boolean) {
  if (usesSeconds) {
    return 1;
  }
  return undefined;
}

function withSeconds(value: string) {
  if (value === '' || hasSeconds(value)) {
    return value;
  }
  return `${value}:00`;
}

function withSecondsPeriod(query: Query, usesSeconds: boolean): Query {
  if (!usesSeconds) {
    return query;
  }
  return { ...query, from: withSeconds(query.from), to: withSeconds(query.to) };
}

function periodQuery({ hours, from, to }: Query): Query {
  if (hours !== CUSTOM) {
    return { hours };
  }
  const period: Query = {};
  if (from) {
    period.from = new Date(from).toISOString();
  }
  if (to) {
    period.to = new Date(Date.parse(to) + inclusiveMillis(to)).toISOString();
  }
  return period;
}

function selectedPeriod(draft: Query, previousHours: string): Query {
  const { hours, from, to } = draft;
  if (hours !== CUSTOM) {
    return { hours, from: '', to: '' };
  }
  if (previousHours === CUSTOM) {
    return { hours, from, to };
  }
  const now = Date.now();
  return { hours, from: toDateTimeInput(now - DAY_MILLIS), to: toDateTimeInput(now) };
}

export function LogsPage({ query }: { query: Query }) {
  const { app = '', host = '', level = '', keyword = '', hours = DEFAULT_HOURS } = query;
  const { from = '', to = '' } = query;
  const filters = { app, host, level, keyword, hours, from, to };
  const isReversed =
    hours === CUSTOM && from !== '' && to !== '' && Date.parse(from) > Date.parse(to);
  const params = { app, host, level, keyword, ...periodQuery(filters) };
  const [draft, setDraft] = useState<Query>(filters);
  const [shownSearch, setShownSearch] = useState(toSearch(filters));
  const usesSeconds = [from, to, draft.from, draft.to].some(hasSeconds);

  if (shownSearch !== toSearch(filters)) {
    setShownSearch(toSearch(filters));
    setDraft(filters);
  }

  function searchWith(next: Query) {
    const submitted = withSecondsPeriod({ ...next, keyword: next.keyword.trim() }, usesSeconds);
    setDraft(submitted);
    navigate(logsLink(submitted));
  }

  function search(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    searchWith(draft);
  }

  function changeDraft(event: ChangeEvent<HTMLInputElement>) {
    const { name, value } = event.currentTarget;
    setDraft({ ...draft, [name]: value });
  }

  function changeFilter(event: ChangeEvent<HTMLSelectElement>) {
    const { name, value } = event.currentTarget;
    const next = { ...draft, [name]: value };
    searchWith({ ...next, ...selectedPeriod(next, draft.hours) });
  }

  return (
    <>
      <h1>{t('nav.logs')}</h1>
      <form className={styles.filters} onSubmit={search}>
        <TextInput
          className={styles.search}
          type="search"
          name="keyword"
          value={draft.keyword}
          onChange={changeDraft}
          placeholder={t('logs.search')}
          aria-label={t('logs.search')}
        />
        <Select
          name="level"
          value={draft.level}
          onChange={changeFilter}
          aria-label={t('logs.level')}
        >
          <option value="">{t('logs.allLevels')}</option>
          {LEVELS.map((name) => (
            <option key={name}>{name}</option>
          ))}
        </Select>
        <Select
          name="hours"
          value={draft.hours}
          onChange={changeFilter}
          aria-label={t('logs.period')}
        >
          {PERIODS.map(([value, label]) => (
            <option key={value} value={value}>
              {t(label)}
            </option>
          ))}
        </Select>
        {hours === CUSTOM && (
          <span className={styles.period}>
            <TextInput
              type="datetime-local"
              name="from"
              step={inputStep(usesSeconds)}
              value={draft.from}
              onChange={changeDraft}
              aria-label={t('logs.from')}
            />
            ~
            <TextInput
              type="datetime-local"
              name="to"
              step={inputStep(usesSeconds)}
              value={draft.to}
              onChange={changeDraft}
              aria-label={t('logs.to')}
            />
          </span>
        )}
        <Button type="submit">{t('logs.submit')}</Button>
        {app && (
          <FilterChip
            label={t('logs.appFilter', { app })}
            clearHref={logsLink({ ...filters, app: '' })}
          />
        )}
        {host && (
          <FilterChip
            label={t('logs.hostFilter', { host })}
            clearHref={logsLink({ ...filters, host: '' })}
          />
        )}
      </form>
      <LogResults params={params} key={toSearch(params)}>
        {isReversed && t('logs.reversed')}
        {!isReversed && t('logs.empty')}
      </LogResults>
    </>
  );
}
