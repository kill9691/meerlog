import type { ChangeEvent, FormEvent } from 'react';
import { type Log, useApi } from '../api';
import { toDateTimeInput } from '../format';
import { LogList } from '../LogList';
import { logsLink, navigate, type Query, toSearch } from '../route';
import { Status } from '../Status';

const LIMIT = 200;
const DEFAULT_HOURS = '24';
const CUSTOM = 'custom';
const MINUTE_MILLIS = 60 * 1000;
const DAY_MILLIS = 24 * 60 * MINUTE_MILLIS;
const LEVELS = ['ERROR', 'WARN', 'INFO', 'DEBUG', 'TRACE'];
const PERIODS = [
  ['1', '최근 1시간'],
  ['24', '최근 24시간'],
  ['72', '최근 3일'],
  ['168', '최근 7일'],
  ['720', '최근 30일'],
  [CUSTOM, '직접 선택'],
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
  const { data: logs, failed } = useApi<Log[]>(
    `/api/logs?${toSearch({ app, host, level, keyword, ...periodQuery(filters), limit: String(LIMIT) })}`,
  );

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
      <h1>로그</h1>
      <form className="filters" onSubmit={search} key={toSearch(filters)}>
        <input
          type="search"
          name="keyword"
          defaultValue={keyword}
          placeholder="로그 내용 검색"
          aria-label="로그 내용 검색"
        />
        <select name="level" defaultValue={level} onChange={submitForm} aria-label="로그 등급">
          <option value="">모든 등급</option>
          {LEVELS.map((name) => (
            <option key={name}>{name}</option>
          ))}
        </select>
        <select name="hours" defaultValue={hours} onChange={submitForm} aria-label="기간">
          {PERIODS.map(([value, label]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </select>
        {hours === CUSTOM && (
          <span className="period">
            <input type="datetime-local" name="from" defaultValue={from} aria-label="시작 시각" />
            ~
            <input type="datetime-local" name="to" defaultValue={to} aria-label="끝 시각" />
          </span>
        )}
        <button type="submit">검색</button>
        {app && (
          <a className="chip" href={logsLink({ ...filters, app: '' })}>
            앱: {app} <span aria-label="조건 지우기">×</span>
          </a>
        )}
        {host && (
          <a className="chip" href={logsLink({ ...filters, host: '' })}>
            PC: {host} <span aria-label="조건 지우기">×</span>
          </a>
        )}
      </form>
      <Status failed={failed} loading={!logs} empty={logs?.length === 0}>
        {isReversed && '시작 시각이 끝 시각보다 늦어요.'}
        {!isReversed && '조건에 맞는 로그가 없어요. 기간을 늘리거나 조건을 지워 보세요.'}
      </Status>
      {logs && <LogList logs={logs} showIssueLink />}
      {logs?.length === LIMIT && (
        <p className="notice">최근 {LIMIT}건만 보여요. 검색어나 기간으로 좁혀 보세요.</p>
      )}
    </>
  );
}
