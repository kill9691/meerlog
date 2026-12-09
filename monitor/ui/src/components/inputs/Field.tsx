import type { ReactNode } from 'react';
import { classes } from '../classes';
import styles from './Field.module.scss';

export type LabelTone = 'strong' | 'subtle';
export type MessageTone = 'problem' | 'warning' | 'hint';

type FieldProps = {
  label: string;
  htmlFor: string;
  variable?: string;
  labelTone?: LabelTone;
  children: ReactNode;
};

type MessageProps = { id?: string; tone: MessageTone; children: ReactNode };

function labelToneClass(tone: LabelTone) {
  switch (tone) {
    case 'strong':
      return undefined;
    case 'subtle':
      return styles.subtle;
  }
}

function messageToneClass(tone: MessageTone) {
  switch (tone) {
    case 'problem':
      return styles.problem;
    case 'warning':
      return styles.warning;
    case 'hint':
      return styles.hint;
  }
}

export function Field({ label, htmlFor, variable, labelTone = 'strong', children }: FieldProps) {
  return (
    <div className={styles.field}>
      <label htmlFor={htmlFor} className={classes(styles.label, labelToneClass(labelTone))}>
        {label} {variable && <code>{variable}</code>}
      </label>
      {children}
    </div>
  );
}

export function FieldMessage({ id, tone, children }: MessageProps) {
  return (
    <p id={id} className={classes(styles.message, messageToneClass(tone))}>
      {children}
    </p>
  );
}

type FieldsetProps = { legend: string; variable?: string; children: ReactNode };

export function Fieldset({ legend, variable, children }: FieldsetProps) {
  return (
    <fieldset className={styles.fieldset}>
      <legend className={styles.label}>
        {legend} {variable && <code>{variable}</code>}
      </legend>
      {children}
    </fieldset>
  );
}
