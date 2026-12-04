import { type Issue, useApi } from '../api';
import { formatAgo, formatCount, formatFullTime } from '../format';
import { Status } from '../Status';

const LIMIT = 200;

export function IssuesPage() {
  const { data: issues, failed } = useApi<Issue[]>(`/api/issues?limit=${LIMIT}`);
  return (
    <>
      <h1>이슈</h1>
      <Status failed={failed} loading={!issues} empty={issues?.length === 0}>
        아직 에러가 없어요. 수집기가 보낸 에러 로그가 여기에 묶여서 나타나요.
      </Status>
      {issues && issues.length > 0 && (
        <ul className="issues">
          {issues.map((issue) => (
            <li key={issue.id}>
              <a href={`/issues/${issue.id}`}>
                <span className="count">
                  <strong>{formatCount(issue.eventCount)}</strong>번
                </span>
                <span className="issue-title">
                  <strong>{issue.title}</strong>
                  <code>{issue.location}</code>
                </span>
                <span className="source">
                  {issue.app} · {issue.hosts.join(', ')}
                </span>
                <time dateTime={issue.lastSeen} title={formatFullTime(issue.lastSeen)}>
                  {formatAgo(issue.lastSeen)}
                </time>
              </a>
            </li>
          ))}
        </ul>
      )}
      {issues?.length === LIMIT && <p className="notice">최근 이슈 {LIMIT}개만 보여요.</p>}
    </>
  );
}
