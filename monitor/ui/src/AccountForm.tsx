import { type FormEvent, type HTMLInputAutoCompleteAttribute, useId, useState } from 'react';
import { findProblem } from './api';

const MAX_USERNAME_LENGTH = 50;
const MIN_PASSWORD_BYTES = 8;
const MAX_PASSWORD_BYTES = 72;

type Values = Record<string, string>;

type Props = {
  fields: FieldProps[];
  submitLabel: string;
  successMessage?: string;
  problems: Record<number, string>;
  onSubmit: (values: Values) => Promise<void>;
};

type FieldProps = { name: string; label: string; autoComplete: HTMLInputAutoCompleteAttribute };

export const USERNAME_FIELD: FieldProps = {
  name: 'username',
  label: '아이디',
  autoComplete: 'username',
};

export function AccountForm({
  fields,
  submitLabel,
  successMessage = '',
  problems,
  onSubmit,
}: Props) {
  const [message, setMessage] = useState('');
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
    <form className="account-form" onSubmit={submit}>
      {fields.map((field) => (
        <Field key={field.name} {...field} />
      ))}
      <div className="actions">
        <button type="submit" disabled={sending}>
          {submitLabel}
        </button>
        <span role="status">{message}</span>
      </div>
    </form>
  );
}

function Field({ name, label, autoComplete }: FieldProps) {
  const id = useId();
  const isUsername = name === USERNAME_FIELD.name;
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      {isUsername && (
        <input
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
        <input id={id} name={name} type="password" autoComplete={autoComplete} required />
      )}
    </div>
  );
}

function readValues(form: HTMLFormElement): Values {
  return Object.fromEntries(
    [...new FormData(form)].map(([name, value]) => [name, String(value)]),
  );
}

function findNewPasswordProblem({ newPassword, confirmation }: Values) {
  if (newPassword === undefined) {
    return '';
  }
  const bytes = new TextEncoder().encode(newPassword).length;
  if (bytes < MIN_PASSWORD_BYTES) {
    return '비밀번호는 8자 이상으로 정해 주세요.';
  }
  if (bytes > MAX_PASSWORD_BYTES) {
    return '비밀번호가 너무 길어요. 영문은 72자, 한글은 24자까지 쓸 수 있어요.';
  }
  if (newPassword !== confirmation) {
    return '비밀번호 확인이 달라요.';
  }
  return '';
}
