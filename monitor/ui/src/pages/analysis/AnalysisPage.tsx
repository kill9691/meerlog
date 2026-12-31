import { useState } from 'react';
import { useDeleteAnalysis } from '../../api/mutations';
import { findProblem, type Problem } from '../../api/problems';
import { useAnalysis } from '../../api/queries';
import type { Analysis } from '../../api/types';
import { Badge } from '../../components/dataDisplay/Badge';
import { Disclosure } from '../../components/dataDisplay/Disclosure';
import { Hint } from '../../components/feedback/Hint';
import { Notice } from '../../components/feedback/Notice';
import { Status } from '../../components/feedback/Status';
import { Button } from '../../components/inputs/Button';
import { Actions } from '../../components/layout/Actions';
import { BackLink } from '../../components/navigation/BackLink';
import { formatFullTime } from '../../format';
import { t, tOrEmpty } from '../../i18n';
import { navigate } from '../../route';
import styles from './AnalysisPage.module.scss';
import {
  describeProblem,
  isUnfinished,
  splitStep,
  statusLabel,
  statusTone,
  titleOf,
} from './analysisText';
import { Report } from './Report';
import { useStartAnalysis } from './useStartAnalysis';

const NOT_FOUND = 404;

export function AnalysisPage({ id }: { id: string }) {
  const { data: analysis, failed, status } = useAnalysis(id);
  if (status === NOT_FOUND) {
    return (
      <>
        <BackLink href="/analysis">{t('analysis.back')}</BackLink>
        <Notice>{t('analysis.notFound')}</Notice>
      </>
    );
  }
  return (
    <>
      <BackLink href="/analysis">{t('analysis.back')}</BackLink>
      <Status failed={failed} loading={!analysis} empty={false}>
        {null}
      </Status>
      {analysis && <AnalysisDetail analysis={analysis} />}
    </>
  );
}

function AnalysisDetail({ analysis }: { analysis: Analysis }) {
  const unfinished = isUnfinished(analysis.status);
  return (
    <>
      <h1 className={styles.heading}>{titleOf(analysis)}</h1>
      <p className={styles.facts}>
        <Badge tone={statusTone(analysis.status)}>{t(statusLabel(analysis.status))}</Badge>
        <time dateTime={analysis.createdAt}>{formatFullTime(analysis.createdAt)}</time>
        {analysis.issueId !== null && (
          <a href={`/issues/${analysis.issueId}`}>{t('analysis.openIssue')}</a>
        )}
      </p>
      <div role="status">
        {analysis.status === 'QUEUED' && <Notice>{t('analysis.queued')}</Notice>}
        {analysis.status === 'RUNNING' && <Notice>{t('analysis.running')}</Notice>}
      </div>
      {analysis.status === 'FAILED' && (
        <Notice tone="error">{describeProblem(analysis.problem)}</Notice>
      )}
      {analysis.result && (
        <>
          <Report text={analysis.result} />
          <Hint>{t('analysis.model', { model: analysis.model ?? '' })}</Hint>
        </>
      )}
      <Steps steps={analysis.steps} open={unfinished} />
      <AnalysisActions analysis={analysis} />
    </>
  );
}

function Steps({ steps, open }: { steps: string[]; open: boolean }) {
  if (steps.length === 0) {
    return null;
  }
  return (
    <Disclosure summary={t('analysis.steps', { count: steps.length })} forcedOpen={open}>
      <ol className={styles.steps}>
        {steps.map((step, index) => {
          const { label, args } = splitStep(step);
          return (
            <li key={index}>
              {label} <code>{args}</code>
            </li>
          );
        })}
      </ol>
    </Disclosure>
  );
}

function AnalysisActions({ analysis }: { analysis: Analysis }) {
  const deleteAnalysis = useDeleteAnalysis();
  const { start, problem: startProblem, sending } = useStartAnalysis();
  const [deleteProblem, setDeleteProblem] = useState<Problem>('');
  const unfinished = isUnfinished(analysis.status);
  const problem = deleteProblem || startProblem;

  async function confirmAndDelete() {
    if (!window.confirm(t('analysis.deleteQuestion'))) {
      return;
    }
    const found = await findProblem(deleteAnalysis(analysis.id), { [NOT_FOUND]: '' });
    setDeleteProblem(found);
    if (!found) {
      navigate('/analysis');
    }
  }

  return (
    <div className={styles.actions}>
      <Actions>
        {!unfinished && (
          <Button variant="outlined" disabled={sending} onClick={() => start(analysis)}>
            {t('analysis.again')}
          </Button>
        )}
        <Button variant="danger" onClick={confirmAndDelete}>
          {unfinished && t('analysis.stop')}
          {!unfinished && t('analysis.delete')}
        </Button>
      </Actions>
      {problem && <Notice tone="error">{tOrEmpty(problem)}</Notice>}
    </div>
  );
}
