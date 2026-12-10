import type { ComponentProps } from 'react';
import { classes } from '../classes';
import styles from './control.module.scss';
import { type ControlFont, type ControlWidth, fontClass, widthClass } from './controlClasses';

type Props = ComponentProps<'input'> & { width?: ControlWidth; font?: ControlFont };

export function TextInput({ width = 'auto', font = 'text', className, ...props }: Props) {
  return (
    <input
      className={classes(styles.control, widthClass(width), fontClass(font), className)}
      {...props}
    />
  );
}
