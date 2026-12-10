import { type ReactNode, useId } from 'react';
import type { Problem } from '../../api/problems';
import { tOrEmpty } from '../../i18n';
import { Field, FieldMessage, type LabelTone } from './Field';
import type { ControlFont } from './controlClasses';
import { TextInput } from './TextInput';

type Props = {
  label: string;
  variable?: string;
  labelTone?: LabelTone;
  placeholder?: string;
  maxLength: number;
  font?: ControlFont;
  value: string;
  problem: Problem;
  onChange: (value: string) => void;
  children?: ReactNode;
};

export function TextField({
  label,
  variable,
  labelTone,
  problem,
  onChange,
  children,
  ...input
}: Props) {
  const id = useId();
  const showsProblem = input.value !== '' && problem !== '';
  return (
    <Field label={label} htmlFor={id} variable={variable} labelTone={labelTone}>
      <TextInput
        {...input}
        width="full"
        id={id}
        autoComplete="off"
        spellCheck={false}
        aria-invalid={showsProblem}
        aria-describedby={`${id}-problem`}
        ref={(element) => element?.setCustomValidity(tOrEmpty(problem))}
        onChange={(event) => onChange(event.target.value)}
      />
      <FieldMessage id={`${id}-problem`} tone="problem">
        {showsProblem && tOrEmpty(problem)}
      </FieldMessage>
      {children}
    </Field>
  );
}
