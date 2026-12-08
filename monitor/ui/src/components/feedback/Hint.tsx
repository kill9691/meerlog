import type { ReactNode } from 'react';
import { classes } from '../classes';
import styles from './Hint.module.scss';

export type HintSpacing = 'normal' | 'compact';

type Props = { spacing?: HintSpacing; children: ReactNode };

function spacingClass(spacing: HintSpacing) {
  switch (spacing) {
    case 'normal':
      return undefined;
    case 'compact':
      return styles.compact;
  }
}

export function Hint({ spacing = 'normal', children }: Props) {
  return <p className={classes(styles.hint, spacingClass(spacing))}>{children}</p>;
}
