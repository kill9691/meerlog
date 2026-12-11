import { useDashboardSummary } from '../../api/queries';
import type { CollectorState, DashboardSummary } from '../../api/types';
import { type StatTone, StatCard } from '../../components/dataDisplay/StatCard';
import { Notice } from '../../components/feedback/Notice';
import { formatCount, startOfToday } from '../../format';
import { t } from '../../i18n';
import { logsLink, toSearch } from '../../route';
import { logsRangeLink } from './logLinks';
import styles from './SummaryCards.module.scss';
import { countOnline, findProblems, type Problems } from './topologyProblems';

const NO_VALUE = '–';
const PERCENT = 100;
const ERROR_LEVEL = 'ERROR';
const ALL_APPS = '';
const RECENT_ERRORS_LINK = logsLink({ level: ERROR_LEVEL, hours: '1' });

type Props = { collectors?: CollectorState[]; onShowProblems: () => void };

function countByStatus(collectors: CollectorState[], status: CollectorState['status']) {
  return collectors.filter((collector) => collector.status === status).length;
}

function collectorTone(online: number, total: number): StatTone {
  if (online < total) {
    return 'error';
  }
  return 'normal';
}

function collectorDetail(collectors: CollectorState[]) {
  const offline = countByStatus(collectors, 'OFFLINE');
  const never = countByStatus(collectors, 'NEVER');
  if (offline === 0 && never === 0) {
    return t('summary.collectorsAllOnline');
  }
  return t('summary.collectorsOffline', { offline, never });
}

function problemTone({ any }: Problems): StatTone {
  if (any) {
    return 'error';
  }
  return 'normal';
}

function problemDetail({ notConnected, problemApps }: Problems) {
  if (problemApps > 0) {
    return t('summary.problemAppsHint');
  }
  if (notConnected > 0) {
    return t('problems.notConnected', { count: notConnected });
  }
  return t('summary.problemAppsNone');
}

function errorsLink({ errorFrom }: DashboardSummary) {
  return logsRangeLink(ALL_APPS)(Date.parse(errorFrom), Date.now(), ERROR_LEVEL);
}

function signed(value: number) {
  if (value > 0) {
    return `+${formatCount(value)}`;
  }
  return formatCount(value);
}

function errorDetail({ errorCount, previousErrorCount }: DashboardSummary) {
  const diff = errorCount - previousErrorCount;
  if (diff === 0) {
    return t('summary.errorsSame');
  }
  if (previousErrorCount === 0) {
    return t('summary.errorsUpFromZero', { diff: formatCount(diff) });
  }
  const percent = signed(Math.round((diff / previousErrorCount) * PERCENT));
  if (diff > 0) {
    return t('summary.errorsUp', { diff: formatCount(diff), percent });
  }
  return t('summary.errorsDown', { diff: formatCount(-diff), percent });
}

function errorTone({ errorCount, previousErrorCount }: DashboardSummary): StatTone {
  if (errorCount > previousErrorCount) {
    return 'warning';
  }
  return 'normal';
}

function newIssueTone({ newIssueCount }: DashboardSummary): StatTone {
  if (newIssueCount > 0) {
    return 'warning';
  }
  return 'normal';
}

function ActivityCards() {
  const today = startOfToday();
  const { data: summary, failed } = useDashboardSummary(today);
  const newIssuesLink = `/issues?${toSearch({ createdFrom: today })}`;
  if (failed || !summary) {
    const detail = failed && (
      <Notice tone="error" element="span">
        {t('summary.failed')}
      </Notice>
    );
    return (
      <>
        <StatCard
          title={t('summary.errors')}
          value={NO_VALUE}
          detail={detail}
          href={RECENT_ERRORS_LINK}
        />
        <StatCard
          title={t('summary.newIssues')}
          value={NO_VALUE}
          detail={detail}
          href={newIssuesLink}
        />
      </>
    );
  }
  return (
    <>
      <StatCard
        title={t('summary.errors')}
        value={formatCount(summary.errorCount)}
        detail={errorDetail(summary)}
        tone={errorTone(summary)}
        href={errorsLink(summary)}
      />
      <StatCard
        title={t('summary.newIssues')}
        value={formatCount(summary.newIssueCount)}
        detail={t('summary.newIssuesHint')}
        tone={newIssueTone(summary)}
        href={newIssuesLink}
      />
    </>
  );
}

function CollectorCards({ collectors, onShowProblems }: Required<Props>) {
  const online = countOnline(collectors);
  const problems = findProblems(collectors);
  return (
    <>
      <StatCard
        title={t('summary.collectors')}
        value={`${formatCount(online)}/${formatCount(collectors.length)}`}
        detail={collectorDetail(collectors)}
        tone={collectorTone(online, collectors.length)}
        href="/collectors"
      />
      <StatCard
        title={t('summary.problemApps')}
        value={formatCount(problems.problemApps)}
        detail={problemDetail(problems)}
        tone={problemTone(problems)}
        onClick={onShowProblems}
      />
    </>
  );
}

export function SummaryCards({ collectors, onShowProblems }: Props) {
  return (
    <div className={styles.cards}>
      <ActivityCards />
      {collectors && <CollectorCards collectors={collectors} onShowProblems={onShowProblems} />}
    </div>
  );
}
