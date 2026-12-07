import type { Log } from './api';
import { formatFullTime, formatTime } from './format';
import { t } from './i18n';
import { logsLink } from './route';

type Props = { logs: Log[]; showIssueLink: boolean };

export function LogList({ logs, showIssueLink }: Props) {
  return (
    <ul className="logs">
      {logs.map((log) => (
        <li key={log.id}>
          <details>
            <summary>
              <time dateTime={log.loggedAt}>{formatTime(log.loggedAt)}</time>
              <span className={`level ${log.level}`}>{log.level}</span>
              <span className="source">
                {log.host} · {log.app}
              </span>
              <span className="first-line">{log.message.split('\n', 1)[0]}</span>
            </summary>
            <div className="log-detail">
              <p className="log-meta">
                {formatFullTime(log.loggedAt)} · {log.logger}
              </p>
              <pre>{log.message}</pre>
              <p className="log-links">
                {showIssueLink && log.issueId !== null && (
                  <a href={`/issues/${log.issueId}`}>{t('log.issueLink')}</a>
                )}
                <a href={logsLink({ app: log.app })}>{t('log.onlyApp', { app: log.app })}</a>
                <a href={logsLink({ host: log.host })}>
                  {t('log.onlyHost', { host: log.host })}
                </a>
              </p>
            </div>
          </details>
        </li>
      ))}
    </ul>
  );
}
