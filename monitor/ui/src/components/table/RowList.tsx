import type { ReactNode } from 'react';
import { classes } from '../classes';
import styles from './RowList.module.scss';

type ActionRowProps = { action: ReactNode; children: ReactNode };
type RowLinkProps = { href: string; className?: string; children: ReactNode };

export function RowList({ children }: { children: ReactNode }) {
  return <ul className={styles.list}>{children}</ul>;
}

export function ActionRow({ action, children }: ActionRowProps) {
  return (
    <li className={styles.actionRow}>
      {children}
      {action}
    </li>
  );
}

export function RowLink({ href, className, children }: RowLinkProps) {
  return (
    <a className={classes(styles.rowLink, className)} href={href}>
      {children}
    </a>
  );
}

export function RowContent({ children }: { children: ReactNode }) {
  return <div className={styles.rowContent}>{children}</div>;
}
