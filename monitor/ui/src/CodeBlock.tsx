import { useState } from 'react';
import { copyText } from './clipboard';

export function CodeBlock({ title, code }: { title: string; code: string }) {
  const [message, setMessage] = useState('');

  async function copy() {
    if (await copyText(code)) {
      setMessage('복사했어요.');
    } else {
      setMessage('복사하지 못했어요. 코드를 직접 선택해 복사해 주세요.');
    }
  }

  return (
    <div className="code-block">
      <div className="code-head">
        <h3>{title}</h3>
        <span role="status">{message}</span>
        <button type="button" aria-label={`${title} 복사`} onClick={copy}>
          복사
        </button>
      </div>
      <pre>{code}</pre>
    </div>
  );
}
