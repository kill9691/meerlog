import type { ReactNode } from 'react';
import { classes } from '../classes';
import styles from './StatCard.module.scss';

export type StatTone = 'normal' | 'warning' | 'error';

type Props = {
  title: string;
  value: ReactNode;
  detail?: ReactNode;
  tone?: StatTone;
  href?: string;
  onClick?: () => void;
};

function toneClass(tone: StatTone) {
  switch (tone) {
    case 'normal':
      return undefined;
    case 'warning':
      return styles.warning;
    case 'error':
      return styles.error;
  }
}

function Content({ title, value, detail }: Pick<Props, 'title' | 'value' | 'detail'>) {
  return (
    <>
      <span className={styles.title}>{title}</span>
      <strong className={styles.value}>{value}</strong>
      {detail && <span className={styles.detail}>{detail}</span>}
    </>
  );
}

export function StatCard({ title, value, detail, tone = 'normal', href, onClick }: Props) {
  const className = classes(styles.card, toneClass(tone));
  const content = <Content title={title} value={value} detail={detail} />;
  if (href !== undefined) {
    return (
      <a className={classes(className, styles.action)} href={href}>
        {content}
      </a>
    );
  }
  if (onClick !== undefined) {
    return (
      <button type="button" className={classes(className, styles.action)} onClick={onClick}>
        {content}
      </button>
    );
  }
  return <div className={className}>{content}</div>;
}
