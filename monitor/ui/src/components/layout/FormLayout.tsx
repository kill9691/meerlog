import type { ComponentProps } from 'react';
import { classes } from '../classes';
import styles from './FormLayout.module.scss';

export type FormWidth = 'narrow' | 'wide';

type Props = ComponentProps<'form'> & { width: FormWidth };

function widthClass(width: FormWidth) {
  switch (width) {
    case 'narrow':
      return styles.narrow;
    case 'wide':
      return styles.wide;
  }
}

export function FormLayout({ width, ...props }: Props) {
  return <form className={classes(styles.form, widthClass(width))} {...props} />;
}
