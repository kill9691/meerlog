import { useState } from 'react';
import { statusOf } from '../../api/client';
import { useDeleteCollector } from '../../api/mutations';
import type { Problem } from '../../api/problems';
import type { Collector } from '../../api/types';
import { t } from '../../i18n';

const NOT_FOUND = 404;

export function useCollectorDeletion(onDeleted: (id: number) => void) {
  const [problem, setProblem] = useState<Problem>('');
  const deleteCollector = useDeleteCollector();

  async function confirmAndDelete({ id, name }: Collector) {
    if (!window.confirm(t('collectors.deleteQuestion', { name }))) {
      return;
    }
    setProblem('');
    try {
      await deleteCollector(id);
    } catch (error) {
      if (statusOf(error) !== NOT_FOUND) {
        setProblem('collectors.deleteFailed');
        return;
      }
    }
    onDeleted(id);
  }

  return { problem, confirmAndDelete };
}
