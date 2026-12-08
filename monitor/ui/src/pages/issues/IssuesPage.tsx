import { useState } from 'react';
import { statusOf } from '../../api/client';
import { useHideIssue } from '../../api/mutations';
import type { Problem } from '../../api/problems';
import { useIssues } from '../../api/queries';
import type { Issue } from '../../api/types';
import { Notice } from '../../components/feedback/Notice';
import { Status } from '../../components/feedback/Status';
import { IconButton, TRASH_PATH } from '../../components/inputs/IconButton';
import { ActionRow, RowLink, RowList } from '../../components/table/RowList';
import { formatAgo, formatCount, formatFullTime } from '../../format';
import { t, tNodes, tOrEmpty } from '../../i18n';
import styles from './IssuesPage.module.scss';

const LIMIT = 200;
const NOT_FOUND = 404;

export function IssuesPage() {
  const { data, failed } = useIssues(LIMIT);
  const hideIssue = useHideIssue();
  const [hiddenIssues, setHiddenIssues] = useState<Record<number, Issue>>({});
  const [problem, setProblem] = useState<Problem>('');
  const issues = data?.filter((issue) => !isUnchanged(issue, hiddenIssues[issue.id]));

  async function hide(issue: Issue) {
    setProblem('');
    try {
      await hideIssue(issue.id);
    } catch (error) {
      if (statusOf(error) !== NOT_FOUND) {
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
      {problem && <Notice tone="error">{tOrEmpty(problem)}</Notice>}
      {issues && issues.length > 0 && (
        <RowList>
          {issues.map((issue) => (
            <ActionRow
              key={issue.id}
              action={
                <IconButton
                  label={t('issues.hide', { title: issue.title })}
                  path={TRASH_PATH}
                  onClick={() => hide(issue)}
                />
              }
            >
              <RowLink className={styles.row} href={`/issues/${issue.id}`}>
                <span className={styles.count}>
                  {tNodes(
                    'issue.eventCount',
                    { count: <strong>{formatCount(issue.eventCount)}</strong> },
                    issue.eventCount,
                  )}
                </span>
                <span className={styles.title}>
                  <strong>{issue.title}</strong>
                  <code>{issue.location}</code>
                </span>
                <span className={styles.source}>
                  {issue.app} · {issue.hosts.join(', ')}
                </span>
                <time
                  className={styles.time}
                  dateTime={issue.lastSeen}
                  title={formatFullTime(issue.lastSeen)}
                >
                  {formatAgo(issue.lastSeen)}
                </time>
              </RowLink>
            </ActionRow>
          ))}
        </RowList>
      )}
      {data?.length === LIMIT && <Notice>{t('issues.limited', { count: LIMIT })}</Notice>}
    </>
  );
}

function isUnchanged(issue: Issue, hidden?: Issue) {
  return issue.eventCount === hidden?.eventCount && issue.lastSeen === hidden.lastSeen;
}
