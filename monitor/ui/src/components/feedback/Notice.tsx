import type { ReactNode } from 'react';
import { classes } from '../classes';
import styles from './Notice.module.scss';

export type NoticeTone = 'muted' | 'error';
export type NoticeElement = 'p' | 'span';

type Props = { tone?: NoticeTone; element?: NoticeElement; children: ReactNode };

function toneClass(tone: NoticeTone) {
  switch (tone) {
    case 'muted':
      return undefined;
    case 'error':
      return styles.error;
  }
}

function roleOf(tone: NoticeTone) {
  switch (tone) {
    case 'muted':
      return undefined;
    case 'error':
      return 'alert';
  }
}

export function Notice({ tone = 'muted', element = 'p', children }: Props) {
  const className = classes(styles.notice, toneClass(tone));
  if (element === 'span') {
    return (
      <span className={className} role={roleOf(tone)}>
        {children}
      </span>
    );
  }
  return (
    <p className={className} role={roleOf(tone)}>
      {children}
    </p>
  );
}
