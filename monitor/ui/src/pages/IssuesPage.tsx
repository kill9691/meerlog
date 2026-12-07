import { useState } from 'react';
import { hideIssue, type Issue, type Problem, useApi } from '../api';
import { formatAgo, formatCount, formatFullTime } from '../format';
import { t, tNodes, tOrEmpty } from '../i18n';
import { IconButton, TRASH_PATH } from '../IconButton';
import { Status } from '../Status';

const LIMIT = 200;
const NOT_FOUND = 404;

export function IssuesPage() {
  const { data, failed } = useApi<Issue[]>(`/api/issues?limit=${LIMIT}`);
  const [hiddenIssues, setHiddenIssues] = useState<Record<number, Issue>>({});
  const [problem, setProblem] = useState<Problem>('');
  const issues = data?.filter((issue) => !isUnchanged(issue, hiddenIssues[issue.id]));

  async function hide(issue: Issue) {
    setProblem('');
    try {
      await hideIssue(issue.id);
    } catch (error) {
      if (!(error instanceof Error) || error.cause !== NOT_FOUND) {
        setProblem('issues.hideFailed');
        return;
      }
    }
    setHiddenIssues((previous) => ({ ...previous, [issue.id]: issue }));
  }

  return (
    <>
      <h1>{t('nav.issues')}</h1>
      <Status failed={failed} loading={!issues} empty={issues?.length === 0}>
        {t('issues.empty')}
      </Status>
      {problem && (
        <p className="notice error" role="alert">
          {tOrEmpty(problem)}
        </p>
      )}
      {issues && issues.length > 0 && (
        <ul className="issues">
          {issues.map((issue) => (
            <li key={issue.id}>
              <a href={`/issues/${issue.id}`}>
                <span className="count">
                  {tNodes(
                    'issue.eventCount',
                    { count: <strong>{formatCount(issue.eventCount)}</strong> },
                    issue.eventCount,
                  )}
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
                label={t('issues.hide', { title: issue.title })}
                path={TRASH_PATH}
                onClick={() => hide(issue)}
              />
            </li>
          ))}
        </ul>
      )}
      {data?.length === LIMIT && (
        <p className="notice">{t('issues.limited', { count: LIMIT })}</p>
      )}
    </>
  );
}

function isUnchanged(issue: Issue, hidden?: Issue) {
  return issue.eventCount === hidden?.eventCount && issue.lastSeen === hidden.lastSeen;
}
