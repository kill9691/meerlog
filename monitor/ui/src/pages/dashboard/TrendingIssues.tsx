import { sortBy } from 'lodash-es';
import { useTrendingIssues } from '../../api/queries';
import type { IssueKind, TrendingIssue } from '../../api/types';
import { Badge, type BadgeTone } from '../../components/dataDisplay/Badge';
import { Notice } from '../../components/feedback/Notice';
import { Status } from '../../components/feedback/Status';
import { RowLink, RowList } from '../../components/table/RowList';
import { formatAgo, formatCount, formatFullTime } from '../../format';
import { t } from '../../i18n';
import type { MessageKey } from '../../messages/types';
import styles from './TrendingIssues.module.scss';

const LIMIT = 5;
const KIND_ORDER: IssueKind[] = ['SURGING', 'REOPENED', 'NEW'];
const AVERAGE_DIGITS = 1;

function kindTone(kind: IssueKind): BadgeTone {
  switch (kind) {
    case 'SURGING':
      return 'error';
    case 'REOPENED':
      return 'warning';
    case 'NEW':
      return 'accent';
  }
}

function kindLabel(kind: IssueKind): MessageKey {
  switch (kind) {
    case 'SURGING':
      return 'trending.kind.SURGING';
    case 'REOPENED':
      return 'trending.kind.REOPENED';
    case 'NEW':
      return 'trending.kind.NEW';
  }
}

function formatAverage(average: number) {
  return formatCount(Number(average.toFixed(AVERAGE_DIGITS)));
}

function IssueRow({ issue }: { issue: TrendingIssue }) {
  const kinds = sortBy(issue.kinds, (kind) => KIND_ORDER.indexOf(kind));
  return (
    <li>
      <RowLink className={styles.row} href={`/issues/${issue.id}`}>
        <span className={styles.kinds}>
          {kinds.map((kind) => (
            <Badge key={kind} tone={kindTone(kind)}>
              {t(kindLabel(kind))}
            </Badge>
          ))}
        </span>
        <span className={styles.title}>
          <strong>{issue.title}</strong>
          <code>{issue.location}</code>
        </span>
        <span className={styles.meta}>
          <span className={styles.source}>{issue.app}</span>
          <span className={styles.count}>
            {t('trending.recent', { count: formatCount(issue.recentCount) })}
            {issue.kinds.includes('SURGING') && (
              <span> {t('trending.usual', { average: formatAverage(issue.hourlyAverage) })}</span>
            )}
          </span>
          <time
            className={styles.time}
            dateTime={issue.lastSeen}
            title={formatFullTime(issue.lastSeen)}
          >
            {formatAgo(issue.lastSeen)}
          </time>
        </span>
      </RowLink>
    </li>
  );
}

export function TrendingIssues() {
  const { data: issues, failed } = useTrendingIssues(LIMIT);
  return (
    <section className={styles.trending} aria-labelledby="trending-title">
      <h2 id="trending-title">{t('trending.title')}</h2>
      <Status failed={failed} loading={!issues} empty={issues?.length === 0}>
        {t('trending.empty')}
      </Status>
      {issues && issues.length > 0 && (
        <RowList>
          {issues.map((issue) => (
            <IssueRow key={issue.id} issue={issue} />
          ))}
        </RowList>
      )}
      {issues && (
        <Notice>
          <a href="/issues">{t('trending.all')}</a>
        </Notice>
      )}
    </section>
  );
}
