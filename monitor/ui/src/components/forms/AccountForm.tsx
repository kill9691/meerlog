import { type FormEvent, type HTMLInputAutoCompleteAttribute, useId, useState } from 'react';
import { findProblem, type Problem } from '../../api/problems';
import { t, tOrEmpty } from '../../i18n';
import type { MessageKey } from '../../messages/types';
import { Button } from '../inputs/Button';
import { Field } from '../inputs/Field';
import { TextInput } from '../inputs/TextInput';
import { Actions } from '../layout/Actions';
import { FormLayout } from '../layout/FormLayout';

const MAX_USERNAME_LENGTH = 50;
const MIN_PASSWORD_LENGTH = 10;
const MAX_PASSWORD_BYTES = 72;
const HAS_LETTER = /\p{L}/u;
const HAS_DIGIT = /\p{Nd}/u;
const HAS_SPECIAL = /[^\p{L}\p{Nd}]/u;

type Values = Record<string, string>;

type Props = {
  fields: FieldProps[];
  submitLabel: MessageKey;
  successMessage?: Problem;
  problems: Record<number, Problem>;
  onSubmit: (values: Values) => Promise<void>;
};

export type FieldProps = {
  name: string;
  label: MessageKey;
  autoComplete: HTMLInputAutoCompleteAttribute;
};

export const USERNAME_FIELD: FieldProps = {
  name: 'username',
  label: 'account.username',
  autoComplete: 'username',
};

export function AccountForm({
  fields,
  submitLabel,
  successMessage = '',
  problems,
  onSubmit,
}: Props) {
  const [message, setMessage] = useState<Problem>('');
  const [sending, setSending] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const values = readValues(form);
    const passwordProblem = findNewPasswordProblem(values);
    if (passwordProblem) {
      setMessage(passwordProblem);
      return;
    }
    setMessage('');
    setSending(true);
    const problem = await findProblem(onSubmit(values), problems);
    setSending(false);
    setMessage(problem || successMessage);
    if (!problem) {
      form.reset();
    }
  }

  return (
    <FormLayout width="narrow" onSubmit={submit}>
      {fields.map((field) => (
        <AccountField key={field.name} {...field} />
      ))}
      <Actions>
        <Button type="submit" disabled={sending}>
          {t(submitLabel)}
        </Button>
        <span role="status">{tOrEmpty(message)}</span>
      </Actions>
    </FormLayout>
  );
}

function AccountField({ name, label, autoComplete }: FieldProps) {
  const id = useId();
  const isUsername = name === USERNAME_FIELD.name;
  return (
    <Field label={t(label)} htmlFor={id}>
      {isUsername && (
        <TextInput
          width="full"
          id={id}
          name={name}
          autoComplete={autoComplete}
          autoCapitalize="none"
          spellCheck={false}
          maxLength={MAX_USERNAME_LENGTH}
          required
        />
      )}
      {!isUsername && (
        <TextInput
          width="full"
          id={id}
          name={name}
          type="password"
          autoComplete={autoComplete}
          required
        />
      )}
    </Field>
  );
}

function readValues(form: HTMLFormElement): Values {
  return Object.fromEntries([...new FormData(form)].map(([name, value]) => [name, String(value)]));
}

function findNewPasswordProblem({ newPassword, confirmation }: Values): Problem {
  if (newPassword === undefined) {
    return '';
  }
  if ([...newPassword].length < MIN_PASSWORD_LENGTH) {
    return 'account.passwordTooShort';
  }
  if (new TextEncoder().encode(newPassword).length > MAX_PASSWORD_BYTES) {
    return 'account.passwordTooLong';
  }
  if (
    !HAS_LETTER.test(newPassword) ||
    !HAS_DIGIT.test(newPassword) ||
    !HAS_SPECIAL.test(newPassword)
  ) {
    return 'account.passwordNeedsVariety';
  }
  if (newPassword !== confirmation) {
    return 'account.passwordMismatch';
  }
  return '';
}
