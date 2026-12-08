import type { ReactNode } from 'react';
import { classes } from '../classes';
import styles from './Tab.module.scss';

export type TabSize = 'medium' | 'large';

type LinkProps = { href: string; current: boolean; size: TabSize; children: ReactNode };
type ButtonProps = { pressed: boolean; size: TabSize; onClick: () => void; children: ReactNode };

function sizeClass(size: TabSize) {
  switch (size) {
    case 'medium':
      return styles.medium;
    case 'large':
      return styles.large;
  }
}

function currentPage(current: boolean) {
  if (current) {
    return 'page';
  }
  return undefined;
}

export function TabLink({ href, current, size, children }: LinkProps) {
  return (
    <a
      className={classes(styles.tab, sizeClass(size))}
      href={href}
      aria-current={currentPage(current)}
    >
      {children}
    </a>
  );
}

export function TabButton({ pressed, size, onClick, children }: ButtonProps) {
  return (
    <button
      type="button"
      className={classes(styles.tab, sizeClass(size))}
      aria-pressed={pressed}
      onClick={onClick}
    >
      {children}
    </button>
  );
}
