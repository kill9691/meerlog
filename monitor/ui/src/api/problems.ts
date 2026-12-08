import type { MessageKey } from '../messages/types';
import { statusOf } from './client';

export type Problem = MessageKey | '';

export const LOGGED_OUT_PROBLEM: MessageKey = 'problem.loggedOut';

export async function findProblem(
  action: Promise<unknown>,
  problemsByStatus: Record<number, Problem> = {},
): Promise<Problem> {
  const problems: Record<number, Problem> = { 401: LOGGED_OUT_PROBLEM, ...problemsByStatus };
  try {
    await action;
    return '';
  } catch (error) {
    const status = statusOf(error);
    if (status !== undefined && status in problems) {
      return problems[status];
    }
    return 'problem.failed';
  }
}
