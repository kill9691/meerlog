import type { AnalysisSummary } from '../../api/types';
import { Badge } from '../../components/dataDisplay/Badge';
import { Notice } from '../../components/feedback/Notice';
import { RowLink, RowList } from '../../components/table/RowList';
import { formatAgo, formatFullTime } from '../../format';
import { t } from '../../i18n';
import styles from './AnalysisList.module.scss';
import { statusLabel, statusTone, titleOf } from './analysisText';

export function AnalysisList({ analyses }: { analyses: AnalysisSummary[] }) {
  return (
    <RowList>
      {analyses.map((analysis) => (
        <li key={analysis.id}>
          <RowLink className={styles.row} href={`/analysis/${analysis.id}`}>
            <span>
              <Badge tone={statusTone(analysis.status)}>{t(statusLabel(analysis.status))}</Badge>
            </span>
            <strong className={styles.title}>{titleOf(analysis)}</strong>
            <Notice element="span">
              <time dateTime={analysis.createdAt} title={formatFullTime(analysis.createdAt)}>
                {formatAgo(analysis.createdAt)}
              </time>
            </Notice>
          </RowLink>
        </li>
      ))}
    </RowList>
  );
}
