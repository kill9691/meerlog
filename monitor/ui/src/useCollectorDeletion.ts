import { useState } from 'react';
import { type Collector, deleteCollector } from './api';

const NOT_FOUND = 404;

export function useCollectorDeletion(onDeleted: (id: number) => void) {
  const [problem, setProblem] = useState('');

  async function confirmAndDelete({ id, name }: Collector) {
    const question = `${name} 수집기 설정을 지울까요? 지우면 이 수집기는 더 이상 로그를 보내지 못해요. PC에 설치된 수집기와 수집된 로그는 지워지지 않아요.`;
    if (!window.confirm(question)) {
      return;
    }
    setProblem('');
    try {
      await deleteCollector(id);
    } catch (error) {
      if (!(error instanceof Error) || error.cause !== NOT_FOUND) {
        setProblem('지우지 못했어요. 잠시 후 다시 시도해 주세요.');
        return;
      }
    }
    onDeleted(id);
  }

  return { problem, confirmAndDelete };
}
