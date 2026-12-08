import type { ReactNode } from 'react';
import styles from './Caution.module.scss';

export function Caution({ children }: { children: ReactNode }) {
  return <p className={styles.caution}>{children}</p>;
}
