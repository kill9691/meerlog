import { type ReactNode, useState } from 'react';
import styles from './Disclosure.module.scss';

type Props = {
  summary: ReactNode;
  initiallyOpen?: boolean;
  forcedOpen?: boolean;
  children: ReactNode;
};

export function Disclosure({
  summary,
  initiallyOpen = false,
  forcedOpen = false,
  children,
}: Props) {
  const [userOpen, setUserOpen] = useState(initiallyOpen);
  const open = userOpen || forcedOpen;
  return (
    <details
      className={styles.disclosure}
      open={open}
      onToggle={(event) => setUserOpen(event.currentTarget.open)}
    >
      <summary className={styles.summary}>{summary}</summary>
      {open && <div className={styles.body}>{children}</div>}
    </details>
  );
}
