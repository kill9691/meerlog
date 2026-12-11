import type { ReactNode } from 'react';
import { classes } from '../classes';
import styles from './Badge.module.scss';

export type BadgeTone = 'neutral' | 'accent' | 'warning' | 'error';

type Props = { tone?: BadgeTone; children: ReactNode };

function toneClass(tone: BadgeTone) {
  switch (tone) {
    case 'neutral':
      return undefined;
    case 'accent':
      return styles.accent;
    case 'warning':
      return styles.warning;
    case 'error':
      return styles.error;
  }
}

export function Badge({ tone = 'neutral', children }: Props) {
  return <span className={classes(styles.badge, toneClass(tone))}>{children}</span>;
}
