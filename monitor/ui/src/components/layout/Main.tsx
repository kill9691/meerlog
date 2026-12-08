import type { ReactNode } from 'react';
import { classes } from '../classes';
import styles from './Main.module.scss';

export type MainWidth = 'wide' | 'narrow';

type Props = { width?: MainWidth; children: ReactNode };

function widthClass(width: MainWidth) {
  switch (width) {
    case 'wide':
      return undefined;
    case 'narrow':
      return styles.narrow;
  }
}

export function Main({ width = 'wide', children }: Props) {
  return <main className={classes(styles.main, widthClass(width))}>{children}</main>;
}
