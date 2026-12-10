import type { ComponentProps } from 'react';
import { classes } from '../classes';
import styles from './TextArea.module.scss';
import controlStyles from './control.module.scss';
import { type ControlFont, type ControlWidth, fontClass, widthClass } from './controlClasses';

type Props = ComponentProps<'textarea'> & { width?: ControlWidth; font?: ControlFont };

export function TextArea({ width = 'auto', font = 'text', className, ...props }: Props) {
  return (
    <textarea
      className={classes(
        controlStyles.control,
        styles.textArea,
        widthClass(width),
        fontClass(font),
        className,
      )}
      {...props}
    />
  );
}
