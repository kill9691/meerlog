import { type FormEvent, type ReactNode, useId, useState } from 'react';
import { type CollectorApp, type CollectorValues, LOGGED_OUT_PROBLEM, type Problem } from './api';
import {
  cleanValues,
  findAppNameProblem,
  findLogDirProblem,
  findNameProblem,
  findServerUrlProblem,
  isThisPcUrl,
} from './collectorRules';
import { t, tOrEmpty } from './i18n';
import type { MessageKey } from './messages/types';

const MAX_APPS = 50;
const MAX_NAME_LENGTH = 100;
const MAX_TEXT_LENGTH = 500;
const CHARSETS = ['UTF-8', 'MS949'];
const TIME_ZONES = ['UTC', ...Intl.supportedValuesOf('timeZone')];
const EMPTY_APP: CollectorApp = { name: '', logDir: '' };
const SAVE_PROBLEMS: Record<number, MessageKey> = {
  400: 'problem.invalid',
  401: LOGGED_OUT_PROBLEM,
  404: 'collectorForm.alreadyDeleted',
  409: 'collectorForm.duplicateName',
};

type Props = {
  initialValues: CollectorValues;
  onSave: (values: CollectorValues) => Promise<void>;
  children?: ReactNode;
};

export function newCollectorValues(): CollectorValues {
  return {
    name: '',
    serverUrl: window.location.origin,
    logCharset: CHARSETS[0],
    timeZone: Intl.DateTimeFormat().resolvedOptions().timeZone,
    apps: [EMPTY_APP],
  };
}

export function CollectorForm({ initialValues, onSave, children }: Props) {
  const [values, setValues] = useState(initialValues);
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState<Problem>('');

  function change(changed: Partial<CollectorValues>) {
    setValues({ ...values, ...changed });
    setMessage('');
  }

  function changeApp(index: number, changed: Partial<CollectorApp>) {
    change({ apps: values.apps.with(index, { ...values.apps[index], ...changed }) });
  }

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSaving(true);
    try {
      await onSave(cleanValues(values));
      setMessage('collectorForm.saved');
    } catch (error) {
      setMessage(describeSaveProblem(error));
    }
    setSaving(false);
  }

  return (
    <form className="collector-form" onSubmit={save}>
      <TextField
        label={t('collectorForm.hostName')}
        variable="HOST_NAME"
        placeholder="PC1"
        maxLength={MAX_NAME_LENGTH}
        value={values.name}
        problem={findNameProblem(values.name)}
        onChange={(name) => change({ name })}
      />
      <TextField
        label={t('collectorForm.serverUrl')}
        variable="SERVER_URL"
        placeholder="http://10.0.0.5:8081"
        maxLength={MAX_TEXT_LENGTH}
        value={values.serverUrl}
        problem={findServerUrlProblem(values.serverUrl)}
        onChange={(serverUrl) => change({ serverUrl })}
      >
        {isThisPcUrl(values.serverUrl) && (
          <p className="warning">{t('collectorForm.localhostWarning')}</p>
        )}
      </TextField>
      <SelectField
        label={t('collectorForm.charset')}
        variable="LOG_CHARSET"
        options={CHARSETS}
        value={values.logCharset}
        onChange={(logCharset) => change({ logCharset })}
      />
      <SelectField
        label={t('collectorForm.timeZone')}
        variable="TZ"
        options={TIME_ZONES}
        value={values.timeZone}
        onChange={(timeZone) => change({ timeZone })}
      />
      <fieldset>
        <legend>
          {t('collectorForm.apps')} <code>LOG_DIR</code>
        </legend>
        <p className="hint">{t('collectorForm.appsHint')}</p>
        {values.apps.map((app, index) => (
          <div className="app-row" key={index}>
            <TextField
              label={t('collectorForm.appName')}
              placeholder="order"
              maxLength={MAX_NAME_LENGTH}
              value={app.name}
              problem={findAppNameProblem(values.apps, index)}
              onChange={(name) => changeApp(index, { name })}
            />
            <TextField
              label={t('collectorForm.logDir')}
              placeholder="/var/log/order"
              maxLength={MAX_TEXT_LENGTH}
              value={app.logDir}
              problem={findLogDirProblem(app.logDir)}
              onChange={(logDir) => changeApp(index, { logDir })}
            />
            <button
              type="button"
              className="plain"
              aria-label={t('collectorForm.removeApp', { number: index + 1 })}
              disabled={values.apps.length === 1}
              onClick={() => change({ apps: values.apps.toSpliced(index, 1) })}
            >
              {t('collectorForm.remove')}
            </button>
          </div>
        ))}
        <button
          type="button"
          className="plain"
          disabled={values.apps.length >= MAX_APPS}
          onClick={() => change({ apps: [...values.apps, EMPTY_APP] })}
        >
          {t('collectorForm.addApp')}
        </button>
      </fieldset>
      <div className="actions">
        <button type="submit" disabled={saving}>
          {t('common.save')}
        </button>
        {children}
        <span role="status">{tOrEmpty(message)}</span>
      </div>
    </form>
  );
}

function describeSaveProblem(error: unknown): MessageKey {
  if (error instanceof Error && Number(error.cause) in SAVE_PROBLEMS) {
    return SAVE_PROBLEMS[Number(error.cause)];
  }
  return 'problem.saveFailed';
}

type FieldProps = {
  label: string;
  variable?: string;
  value: string;
  onChange: (value: string) => void;
};

type TextFieldProps = FieldProps & {
  placeholder: string;
  maxLength: number;
  problem: Problem;
  children?: ReactNode;
};

function TextField({ label, variable, problem, onChange, children, ...input }: TextFieldProps) {
  const id = useId();
  const showsProblem = input.value !== '' && problem !== '';
  return (
    <div className="field">
      <label htmlFor={id}>
        {label} {variable && <code>{variable}</code>}
      </label>
      <input
        {...input}
        id={id}
        autoComplete="off"
        spellCheck={false}
        aria-invalid={showsProblem}
        aria-describedby={`${id}-problem`}
        ref={(element) => element?.setCustomValidity(tOrEmpty(problem))}
        onChange={(event) => onChange(event.target.value)}
      />
      <p className="problem" id={`${id}-problem`}>
        {showsProblem && tOrEmpty(problem)}
      </p>
      {children}
    </div>
  );
}

type SelectFieldProps = FieldProps & { options: string[] };

function SelectField({ label, variable, value, options, onChange }: SelectFieldProps) {
  const id = useId();
  return (
    <div className="field">
      <label htmlFor={id}>
        {label} <code>{variable}</code>
      </label>
      <select id={id} value={value} onChange={(event) => onChange(event.target.value)}>
        {[...new Set([...options, value])].map((option) => (
          <option key={option}>{option}</option>
        ))}
      </select>
    </div>
  );
}
