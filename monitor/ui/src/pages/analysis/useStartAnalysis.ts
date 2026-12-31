import { useState } from 'react';
import { useCreateAnalysis } from '../../api/mutations';
import { findProblem, type Problem } from '../../api/problems';
import type { AnalysisValues } from '../../api/types';
import { getLanguage } from '../../i18n';
import { navigate } from '../../route';

const PROBLEMS: Record<number, Problem> = {
  404: 'issue.notFound',
  409: 'analysis.notConfigured',
  429: 'analysis.tooMany',
};

type Target = Pick<AnalysisValues, 'issueId' | 'question' | 'hours'>;

export function useStartAnalysis() {
  const createAnalysis = useCreateAnalysis();
  const [problem, setProblem] = useState<Problem>('');
  const [sending, setSending] = useState(false);

  async function start({ issueId, question, hours }: Target) {
    setSending(true);
    const request = createAnalysis({
      issueId,
      question,
      hours,
      language: getLanguage(),
      timeZone: Intl.DateTimeFormat().resolvedOptions().timeZone,
    }).then(({ id }) => navigate(`/analysis/${id}`));
    setProblem(await findProblem(request, PROBLEMS));
    setSending(false);
  }

  return { start, problem, sending };
}
