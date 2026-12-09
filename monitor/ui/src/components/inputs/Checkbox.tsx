import type { ComponentProps } from 'react';
import styles from './Checkbox.module.scss';

type Props = Omit<ComponentProps<'input'>, 'type'> & { label: string };

export function Checkbox({ label, ...props }: Props) {
  return (
    <label className={styles.checkbox}>
      <input type="checkbox" className={styles.box} {...props} />
      {label}
    </label>
  );
}
