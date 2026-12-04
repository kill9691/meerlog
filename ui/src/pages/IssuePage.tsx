import { type Issue, type Log, useApi } from '../api';
import { formatCount, formatFullTime } from '../format';
import { LogList } from '../LogList';
import { Status } from '../Status';

const LIMIT = 50;
const ALL_HOURS = 24 * 3650;
const NOT_FOUND = 404;

export function IssuePage({ id }: { id: string }) {
  const { data: issue, failed, status } = useApi<Issue>(`/api/issues/${id}`);
  const logs = useApi<Log[]>(`/api/logs?issueId=${id}&hours=${ALL_HOURS}&limit=${LIMIT}`);
  if (status === NOT_FOUND) {
    return <p className="notice">없는 이슈예요.</p>;
  }
  return (
    <>
      <p className="back">
        <a href="/issues">← 이슈 목록</a>
      </p>
      <Status failed={failed} loading={!issue} empty={false}>
        {null}
      </Status>
      {issue && (
        <>
          <h1 className="issue-heading">{issue.title}</h1>
          <dl className="facts">
            <div>
              <dt>발생 횟수</dt>
              <dd>{formatCount(issue.eventCount)}번</dd>
            </div>
            <div>
              <dt>앱</dt>
              <dd>{issue.app}</dd>
            </div>
            <div>
              <dt>PC</dt>
              <dd>{issue.hosts.join(', ')}</dd>
            </div>
            <div>
              <dt>처음 발생</dt>
              <dd>{formatFullTime(issue.firstSeen)}</dd>
            </div>
            <div>
              <dt>마지막 발생</dt>
              <dd>{formatFullTime(issue.lastSeen)}</dd>
            </div>
            {issue.location && (
              <div>
                <dt>코드 위치</dt>
                <dd>
                  <code>{issue.location}</code>
                </dd>
              </div>
            )}
          </dl>
          <h2>최근 로그</h2>
          <Status failed={logs.failed} loading={!logs.data} empty={logs.data?.length === 0}>
            보관 기간이 지나 로그가 지워졌어요.
          </Status>
          {logs.data && <LogList logs={logs.data} showIssueLink={false} />}
        </>
      )}
    </>
  );
}
