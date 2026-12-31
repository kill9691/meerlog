import { useAiSettings, useAnalyses } from '../../api/queries';
import { Notice } from '../../components/feedback/Notice';
import { Button } from '../../components/inputs/Button';
import { t, tOrEmpty } from '../../i18n';
import { AnalysisList } from './AnalysisList';
import { DEFAULT_HOURS } from './analysisText';
import { useStartAnalysis } from './useStartAnalysis';

const LIMIT = 3;

// AI를 연결하지 않은 곳에서는 아무것도 보이지 않는다
export function IssueAnalyses({ issueId }: { issueId: number }) {
  const { data: settings } = useAiSettings();
  const { data: analyses } = useAnalyses(LIMIT, String(issueId));
  const { start, problem, sending } = useStartAnalysis();
  const connected = Boolean(settings?.baseUrl);
  const hasAnalyses = analyses !== undefined && analyses.length > 0;
  if (!connected && !hasAnalyses) {
    return null;
  }
  return (
    <section>
      <h2>{t('nav.analysis')}</h2>
      {hasAnalyses && <AnalysisList analyses={analyses} />}
      {connected && (
        <p>
          <Button
            variant="outlined"
            disabled={sending}
            onClick={() => start({ issueId, question: null, hours: DEFAULT_HOURS })}
          >
            {t('analysis.startIssue')}
          </Button>
        </p>
      )}
      {problem && <Notice tone="error">{tOrEmpty(problem)}</Notice>}
    </section>
  );
}
