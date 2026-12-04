import { useState } from 'react';
import { hideIssue, type Issue, useApi } from '../api';
import { formatAgo, formatCount, formatFullTime } from '../format';
import { IconButton, TRASH_PATH } from '../IconButton';
import { Status } from '../Status';

const LIMIT = 200;
const NOT_FOUND = 404;

export function IssuesPage() {
  const { data, failed } = useApi<Issue[]>(`/api/issues?limit=${LIMIT}`);
  const [hiddenIssues, setHiddenIssues] = useState<Record<number, Issue>>({});
  const [problem, setProblem] = useState('');
  const issues = data?.filter((issue) => !isUnchanged(issue, hiddenIssues[issue.id]));

  async function hide(issue: Issue) {
    setProblem('');
    try {
      await hideIssue(issue.id);
    } catch (error) {
      if (!(error instanceof Error) || error.cause !== NOT_FOUND) {
        setProblem('숨기지 못했어요. 잠시 후 다시 시도해 주세요.');
        return;
      }
    }
    setHiddenIssues((previous) => ({ ...previous, [issue.id]: issue }));
  }

  return (
    <>
      <h1>이슈</h1>
      <Status failed={failed} loading={!issues} empty={issues?.length === 0}>
        보여줄 이슈가 없어요. 수집기가 보낸 에러 로그가 여기에 묶여서 나타나요.
      </Status>
      {problem && (
        <p className="notice error" role="alert">
          {problem}
        </p>
      )}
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
              <IconButton
                label={`${issue.title} 숨기기`}
                path={TRASH_PATH}
                onClick={() => hide(issue)}
              />
            </li>
          ))}
        </ul>
      )}
      {data?.length === LIMIT && <p className="notice">최근 이슈 {LIMIT}개만 보여요.</p>}
    </>
  );
}

function isUnchanged(issue: Issue, hidden?: Issue) {
  return issue.eventCount === hidden?.eventCount && issue.lastSeen === hidden.lastSeen;
}
