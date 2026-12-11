import type { ReactNode } from 'react';
import styles from './ChipGroup.module.scss';

export type Chip = { value: string; label: ReactNode; extra?: ReactNode };

type Props = {
  label: string;
  chips: Chip[];
  value: string;
  onChange: (value: string) => void;
};

export function ChipGroup({ label, chips, value, onChange }: Props) {
  return (
    <div className={styles.group} role="group" aria-label={label}>
      {chips.map((chip) => (
        <button
          type="button"
          key={chip.value}
          className={styles.chip}
          aria-pressed={chip.value === value}
          onClick={() => onChange(chip.value)}
        >
          {chip.label}
          {chip.extra}
        </button>
      ))}
    </div>
  );
}
