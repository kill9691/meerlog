import { useIssue, useLogs } from '../../api/queries';
import { LogList } from '../../components/dataDisplay/LogList';
import { Notice } from '../../components/feedback/Notice';
import { Status } from '../../components/feedback/Status';
import { BackLink } from '../../components/navigation/BackLink';
import { formatFullTime } from '../../format';
import { t } from '../../i18n';
import { IssueAnalyses } from '../analysis/IssueAnalyses';
import styles from './IssuePage.module.scss';

const LIMIT = 50;
const NOT_FOUND = 404;

export function IssuePage({ id }: { id: string }) {
  const { data: issue, failed, status } = useIssue(id);
  if (status === NOT_FOUND) {
    return <Notice>{t('issue.notFound')}</Notice>;
  }
  return (
    <>
      <BackLink href="/issues">{t('issue.back')}</BackLink>
      <Status failed={failed} loading={!issue} empty={false}>
        {null}
      </Status>
      {issue && (
        <>
          <h1 className={styles.heading}>{issue.title}</h1>
          <dl className={styles.facts}>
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
          <IssueAnalyses issueId={issue.id} />
          <h2>{t('issue.recentLogs')}</h2>
          <IssueLogs id={id} firstSeen={issue.firstSeen} />
        </>
      )}
    </>
  );
}

function IssueLogs({ id, firstSeen }: { id: string; firstSeen: string }) {
  const { data: logs, failed } = useLogs({ issueId: id, from: firstSeen, limit: String(LIMIT) });
  return (
    <>
      <Status failed={failed} loading={!logs} empty={logs?.length === 0}>
        {t('issue.logsExpired')}
      </Status>
      {logs && <LogList logs={logs} showIssueLink={false} />}
    </>
  );
}
