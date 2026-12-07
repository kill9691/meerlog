import { type Issue, type Log, useApi } from '../api';
import { formatFullTime } from '../format';
import { t } from '../i18n';
import { LogList } from '../LogList';
import { toSearch } from '../route';
import { Status } from '../Status';

const LIMIT = 50;
const NOT_FOUND = 404;

export function IssuePage({ id }: { id: string }) {
  const { data: issue, failed, status } = useApi<Issue>(`/api/issues/${id}`);
  if (status === NOT_FOUND) {
    return <p className="notice">{t('issue.notFound')}</p>;
  }
  return (
    <>
      <p className="back">
        <a href="/issues">{t('issue.back')}</a>
      </p>
      <Status failed={failed} loading={!issue} empty={false}>
        {null}
      </Status>
      {issue && (
        <>
          <h1 className="issue-heading">{issue.title}</h1>
          <dl className="facts">
            <div>
              <dt>{t('issue.events')}</dt>
              <dd>{t('issue.eventCount', { count: issue.eventCount })}</dd>
            </div>
            <div>
              <dt>{t('issue.app')}</dt>
              <dd>{issue.app}</dd>
            </div>
            <div>
              <dt>{t('issue.hosts')}</dt>
              <dd>{issue.hosts.join(', ')}</dd>
            </div>
            <div>
              <dt>{t('issue.firstSeen')}</dt>
              <dd>{formatFullTime(issue.firstSeen)}</dd>
            </div>
            <div>
              <dt>{t('issue.lastSeen')}</dt>
              <dd>{formatFullTime(issue.lastSeen)}</dd>
            </div>
            {issue.location && (
              <div>
                <dt>{t('issue.location')}</dt>
                <dd>
                  <code>{issue.location}</code>
                </dd>
              </div>
            )}
          </dl>
          <h2>{t('issue.recentLogs')}</h2>
          <IssueLogs id={id} firstSeen={issue.firstSeen} />
        </>
      )}
    </>
  );
}

function IssueLogs({ id, firstSeen }: { id: string; firstSeen: string }) {
  const query = toSearch({ issueId: id, from: firstSeen, limit: String(LIMIT) });
  const { data: logs, failed } = useApi<Log[]>(`/api/logs?${query}`);
  return (
    <>
      <Status failed={failed} loading={!logs} empty={logs?.length === 0}>
        {t('issue.logsExpired')}
      </Status>
      {logs && <LogList logs={logs} showIssueLink={false} />}
    </>
  );
}
