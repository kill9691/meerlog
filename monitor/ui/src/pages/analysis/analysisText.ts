import type { AnalysisStatus, AnalysisSummary } from '../../api/types';
import type { BadgeTone } from '../../components/dataDisplay/Badge';
import { t } from '../../i18n';
import type { MessageKey } from '../../messages/types';

export const DEFAULT_HOURS = 24;
export const PERIODS: [number, MessageKey][] = [
  [1, 'logs.period.1'],
  [DEFAULT_HOURS, 'logs.period.24'],
  [72, 'logs.period.72'],
  [168, 'logs.period.168'],
];
const PROBLEMS: Record<string, MessageKey> = {
  timeout: 'ai.problem.timeout',
  'connection failed': 'ai.problem.connection',
  'HTTP 400': 'ai.problem.badRequest',
  'HTTP 401': 'ai.problem.key',
  'HTTP 403': 'ai.problem.key',
  'HTTP 404': 'ai.problem.notFound',
  'HTTP 429': 'ai.problem.busy',
  'HTTP 503': 'ai.problem.busy',
  'HTTP 529': 'ai.problem.busy',
  'invalid response': 'ai.problem.invalid',
  'no answer': 'ai.problem.noAnswer',
  interrupted: 'ai.problem.interrupted',
  'not configured': 'ai.problem.notConfigured',
};
const HTTP_PREFIX = 'HTTP ';
const STEPS: Record<string, MessageKey> = {
  list_issues: 'analysis.step.list_issues',
  get_issue: 'analysis.step.get_issue',
  search_logs: 'analysis.step.search_logs',
  count_logs: 'analysis.step.count_logs',
  count_logs_by_time: 'analysis.step.count_logs_by_time',
};

export function isUnfinished(status: AnalysisStatus) {
  return status === 'QUEUED' || status === 'RUNNING';
}

export function statusTone(status: AnalysisStatus): BadgeTone {
  switch (status) {
    case 'QUEUED':
      return 'neutral';
    case 'RUNNING':
      return 'warning';
    case 'DONE':
      return 'accent';
    case 'FAILED':
      return 'error';
  }
}

export function statusLabel(status: AnalysisStatus): MessageKey {
  switch (status) {
    case 'QUEUED':
      return 'analysis.status.QUEUED';
    case 'RUNNING':
      return 'analysis.status.RUNNING';
    case 'DONE':
      return 'analysis.status.DONE';
    case 'FAILED':
      return 'analysis.status.FAILED';
  }
}

export function titleOf({ question, issueId, hours }: AnalysisSummary) {
  if (question) {
    return question;
  }
  if (issueId !== null) {
    return t('analysis.issueTitle', { id: String(issueId) });
  }
  const period = PERIODS.find(([value]) => value === hours);
  if (period) {
    return t('analysis.checkTitle', { period: t(period[1]) });
  }
  return t('analysis.checkTitle', { period: `${hours}h` });
}

export function describeProblem(detail: string | null) {
  if (detail && Object.hasOwn(PROBLEMS, detail)) {
    return t(PROBLEMS[detail]);
  }
  if (detail?.startsWith(HTTP_PREFIX)) {
    return t('ai.problem.http', { detail });
  }
  return t('ai.problem.internal');
}

export function splitStep(step: string) {
  const [name] = step.split(' ', 1);
  const args = step.slice(name.length + 1);
  if (Object.hasOwn(STEPS, name)) {
    return { label: t(STEPS[name]), args };
  }
  return { label: name, args };
}

export function serverOf(baseUrl: string) {
  try {
    return new URL(baseUrl).host;
  } catch {
    return baseUrl;
  }
}
