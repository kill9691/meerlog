import { useState } from 'react';
import type { Problem } from './api';
import { copyText } from './clipboard';
import { t, tOrEmpty } from './i18n';

export function CodeBlock({ title, code }: { title: string; code: string }) {
  const [message, setMessage] = useState<Problem>('');

  async function copy() {
    if (await copyText(code)) {
      setMessage('copy.done');
    } else {
      setMessage('copy.failed');
    }
  }

  return (
    <div className="code-block">
      <div className="code-head">
        <h3>{title}</h3>
        <span role="status">{tOrEmpty(message)}</span>
        <button type="button" aria-label={t('copy.label', { title })} onClick={copy}>
          {t('copy.button')}
        </button>
      </div>
      <pre>{code}</pre>
    </div>
  );
}
