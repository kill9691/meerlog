import { useState } from 'react';
import { type Collector, deleteCollector, type Problem } from './api';
import { t } from './i18n';

const NOT_FOUND = 404;

export function useCollectorDeletion(onDeleted: (id: number) => void) {
  const [problem, setProblem] = useState<Problem>('');

  async function confirmAndDelete({ id, name }: Collector) {
    if (!window.confirm(t('collectors.deleteQuestion', { name }))) {
      return;
    }
    setProblem('');
    try {
      await deleteCollector(id);
    } catch (error) {
      if (!(error instanceof Error) || error.cause !== NOT_FOUND) {
        setProblem('collectors.deleteFailed');
        return;
      }
    }
    onDeleted(id);
  }

  return { problem, confirmAndDelete };
}
