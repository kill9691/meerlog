import type { ReactNode } from 'react';
import styles from './Actions.module.scss';

export function Actions({ children }: { children: ReactNode }) {
  return <div className={styles.actions}>{children}</div>;
}
