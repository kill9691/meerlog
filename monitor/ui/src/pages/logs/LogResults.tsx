import { type ReactNode, useState } from 'react';
import { fetchLogs, useLogs } from '../../api/queries';
import type { Log, Params } from '../../api/types';
import { LogList } from '../../components/dataDisplay/LogList';
import { Notice } from '../../components/feedback/Notice';
import { Status } from '../../components/feedback/Status';
import { Button } from '../../components/inputs/Button';
import { t } from '../../i18n';
import styles from './LogResults.module.scss';

const PAGE_SIZE = 200;

type Props = { params: Params; children: ReactNode };
type Expanded = { logs: Log[]; hasMore: boolean };

export function LogResults({ params, children }: Props) {
  const [expanded, setExpanded] = useState<Expanded>();
  const [loadingMore, setLoadingMore] = useState(false);
  const [moreFailed, setMoreFailed] = useState(false);
  const pageParams = { ...params, limit: String(PAGE_SIZE) };
  const latest = useLogs(pageParams, expanded === undefined);
  const logs = expanded?.logs ?? latest.data;
  const hasMore = expanded?.hasMore ?? latest.data?.length === PAGE_SIZE;

  async function loadMore(shown: Log[]) {
    const last = shown[shown.length - 1];
    setLoadingMore(true);
    setMoreFailed(false);
    try {
      const older = await fetchLogs({
        ...pageParams,
        before: last.loggedAt,
        beforeId: String(last.id),
      });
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
        <Notice>
          {t('logs.paused')}{' '}
          <Button variant="link" onClick={() => setExpanded(undefined)}>
            {t('logs.showLatest')}
          </Button>
        </Notice>
      )}
      {logs && <LogList logs={logs} showIssueLink />}
      {moreFailed && <Notice tone="error">{t('logs.moreFailed')}</Notice>}
      {logs && hasMore && (
        <p className={styles.more}>
          <Button disabled={loadingMore} onClick={() => loadMore(logs)}>
            {t('logs.more')}
          </Button>
        </p>
      )}
    </>
  );
}
