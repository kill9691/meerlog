import { useState } from 'react';
import type { Problem } from '../../api/problems';
import { copyText } from '../../clipboard';
import { t, tOrEmpty } from '../../i18n';
import { Button } from '../inputs/Button';
import styles from './CodeBlock.module.scss';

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
    <div className={styles.codeBlock}>
      <div className={styles.head}>
        <h3 className={styles.title}>{title}</h3>
        <span className={styles.status} role="status">
          {tOrEmpty(message)}
        </span>
        <Button aria-label={t('copy.label', { title })} onClick={copy}>
          {t('copy.button')}
        </Button>
      </div>
      <pre className={styles.code}>{code}</pre>
    </div>
  );
}
