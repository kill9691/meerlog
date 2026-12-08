import type { ComponentProps } from 'react';
import { classes } from '../classes';
import styles from './control.module.scss';
import { widthClass, type ControlWidth } from './controlClasses';

type Props = ComponentProps<'input'> & { width?: ControlWidth };

export function TextInput({ width = 'auto', className, ...props }: Props) {
  return <input className={classes(styles.control, widthClass(width), className)} {...props} />;
}
