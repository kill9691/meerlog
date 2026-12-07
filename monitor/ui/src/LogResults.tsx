import { type ReactNode, useState } from 'react';
import { type Log, request, useApi } from './api';
import { t } from './i18n';
import { LogList } from './LogList';
import { toSearch } from './route';
import { Status } from './Status';

const PAGE_SIZE = 200;

type Props = { url: string; children: ReactNode };
type Expanded = { logs: Log[]; hasMore: boolean };

export function LogResults({ url, children }: Props) {
  const [expanded, setExpanded] = useState<Expanded>();
  const [loadingMore, setLoadingMore] = useState(false);
  const [moreFailed, setMoreFailed] = useState(false);
  const pageUrl = `${url}&limit=${PAGE_SIZE}`;
  const latest = useApi<Log[]>(pageUrl, expanded !== undefined);
  const logs = expanded?.logs ?? latest.data;
  const hasMore = expanded?.hasMore ?? latest.data?.length === PAGE_SIZE;

  async function loadMore(shown: Log[]) {
    const last = shown[shown.length - 1];
    setLoadingMore(true);
    setMoreFailed(false);
    try {
      const position = toSearch({ before: last.loggedAt, beforeId: String(last.id) });
      const response = await request(`${pageUrl}&${position}`);
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`);
      }
      const older: Log[] = await response.json();
      setExpanded({ logs: [...shown, ...older], hasMore: older.length === PAGE_SIZE });
    } catch {
      setMoreFailed(true);
    }
    setLoadingMore(false);
  }

  return (
    <>
      <Status failed={!expanded && latest.failed} loading={!logs} empty={logs?.length === 0}>
        {children}
      </Status>
      {expanded && (
        <p className="notice">
          {t('logs.paused')}{' '}
          <button type="button" className="link" onClick={() => setExpanded(undefined)}>
            {t('logs.showLatest')}
          </button>
        </p>
      )}
      {logs && <LogList logs={logs} showIssueLink />}
      {moreFailed && (
        <p className="notice error" role="alert">
          {t('logs.moreFailed')}
        </p>
      )}
      {logs && hasMore && (
        <p className="more">
          <button type="button" disabled={loadingMore} onClick={() => loadMore(logs)}>
            {t('logs.more')}
          </button>
        </p>
      )}
    </>
  );
}
