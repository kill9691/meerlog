import type { Log } from '../../api/types';
import { formatFullTime, formatTime } from '../../format';
import { t } from '../../i18n';
import { logsLink } from '../../route';
import { classes } from '../classes';
import { RowList } from '../table/RowList';
import styles from './LogList.module.scss';

type Props = { logs: Log[]; showIssueLink: boolean };

function levelClass(level: string) {
  switch (level) {
    case 'ERROR':
      return styles.error;
    case 'WARN':
      return styles.warn;
    default:
      return undefined;
  }
}

export function LogList({ logs, showIssueLink }: Props) {
  return (
    <RowList>
      {logs.map((log) => (
        <li key={log.id}>
          <details>
            <summary className={styles.summary}>
              <time className={styles.time} dateTime={log.loggedAt}>
                {formatTime(log.loggedAt)}
              </time>
              <span className={classes(styles.level, levelClass(log.level))}>{log.level}</span>
              <span className={styles.source}>
                {log.host} · {log.app}
              </span>
              <span className={styles.firstLine}>{log.message.split('\n', 1)[0]}</span>
            </summary>
            <div className={styles.detail}>
              <p className={styles.meta}>
                {formatFullTime(log.loggedAt)} · {log.logger}
              </p>
              <pre className={styles.message}>{log.message}</pre>
              <p className={styles.links}>
                {showIssueLink && log.issueId !== null && (
                  <a href={`/issues/${log.issueId}`}>{t('log.issueLink')}</a>
                )}
                <a href={logsLink({ app: log.app })}>{t('log.onlyApp', { app: log.app })}</a>
                <a href={logsLink({ host: log.host })}>{t('log.onlyHost', { host: log.host })}</a>
              </p>
            </div>
          </details>
        </li>
      ))}
    </RowList>
  );
}
