import type { ComponentProps } from 'react';
import { classes } from '../classes';
import styles from './control.module.scss';
import { type ControlSize, type ControlWidth, sizeClass, widthClass } from './controlClasses';

type Props = Omit<ComponentProps<'select'>, 'size'> & { width?: ControlWidth; size?: ControlSize };

export function Select({ width = 'auto', size = 'medium', className, ...props }: Props) {
  return (
    <select
      className={classes(styles.control, widthClass(width), sizeClass(size), className)}
      {...props}
    />
  );
}
