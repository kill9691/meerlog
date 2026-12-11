import type { AppState, CollectorState } from '../../api/types';

export function isProblemApp({ status, logFormatStatus }: AppState) {
  if (status === 'DOWN' || status === 'UNKNOWN') {
    return true;
  }
  switch (logFormatStatus) {
    case 'NO_MATCH':
    case 'INVALID':
    case 'OUTDATED':
      return true;
    default:
      return false;
  }
}

export function countProblemApps(collectors: CollectorState[]) {
  return collectors.flatMap(({ apps }) => apps).filter(isProblemApp).length;
}

export function countOnline(collectors: CollectorState[]) {
  return collectors.filter(({ status }) => status === 'ONLINE').length;
}

export type Problems = { notConnected: number; problemApps: number; any: boolean };

export function findProblems(collectors: CollectorState[]): Problems {
  const notConnected = collectors.length - countOnline(collectors);
  const problemApps = countProblemApps(collectors);
  return { notConnected, problemApps, any: notConnected > 0 || problemApps > 0 };
}

export function hasProblem(collectors: CollectorState[]) {
  return findProblems(collectors).any;
}
