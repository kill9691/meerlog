import { uniq } from 'lodash-es';
import { type FormEvent, type ReactNode, useId, useRef, useState } from 'react';
import { statusOf } from '../../api/client';
import { LOGGED_OUT_PROBLEM, type Problem } from '../../api/problems';
import type { AppState, CollectorApp, CollectorValues } from '../../api/types';
import { Hint } from '../../components/feedback/Hint';
import { Button } from '../../components/inputs/Button';
import { Field, FieldMessage, Fieldset } from '../../components/inputs/Field';
import { Select } from '../../components/inputs/Select';
import { TextField } from '../../components/inputs/TextField';
import { Actions } from '../../components/layout/Actions';
import { FormLayout } from '../../components/layout/FormLayout';
import { t, tOrEmpty } from '../../i18n';
import type { MessageKey } from '../../messages/types';
import styles from './CollectorForm.module.scss';
import {
  cleanValues,
  findAppNameProblem,
  findHealthUrlProblem,
  findLogDirProblem,
  findNameProblem,
  findServerUrlProblem,
  isThisPcUrl,
} from './collectorRules';
import { LogFormatField } from './LogFormatField';

const MAX_APPS = 50;
const MAX_NAME_LENGTH = 100;
const MAX_TEXT_LENGTH = 500;
const CHARSETS = ['UTF-8', 'MS949'];
const TIME_ZONES = ['UTC', ...Intl.supportedValuesOf('timeZone')];
const EMPTY_APP: CollectorApp = { name: '', logDir: '', healthUrl: null, logFormat: null };
const BAD_REQUEST = 400;
const SAVE_PROBLEMS: Record<number, MessageKey> = {
  400: 'problem.invalid',
  401: LOGGED_OUT_PROBLEM,
  404: 'collectorForm.alreadyDeleted',
  409: 'collectorForm.duplicateName',
};

type Props = {
  initialValues: CollectorValues;
  onSave: (values: CollectorValues) => Promise<void>;
  appStates?: AppState[];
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

export function CollectorForm({ initialValues, onSave, appStates = [], children }: Props) {
  const [values, setValues] = useState(initialValues);
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState<Problem>('');
  const [rowKeys, setRowKeys] = useState(() => initialValues.apps.map((_, index) => index));
  const nextRowKey = useRef(initialValues.apps.length);

  function change(changed: Partial<CollectorValues>) {
    setValues({ ...values, ...changed });
    setMessage('');
  }

  function changeApp(index: number, changed: Partial<CollectorApp>) {
    change({ apps: values.apps.with(index, { ...values.apps[index], ...changed }) });
  }

  function addApp() {
    change({ apps: [...values.apps, EMPTY_APP] });
    setRowKeys([...rowKeys, nextRowKey.current]);
    nextRowKey.current += 1;
  }

  function removeApp(index: number) {
    change({ apps: values.apps.toSpliced(index, 1) });
    setRowKeys(rowKeys.toSpliced(index, 1));
  }

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSaving(true);
    try {
      await onSave(cleanValues(values));
      setMessage('collectorForm.saved');
    } catch (error) {
      setMessage(describeSaveProblem(error, values.apps));
    }
    setSaving(false);
  }

  return (
    <FormLayout width="wide" onSubmit={save}>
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
          <FieldMessage tone="warning">{t('collectorForm.localhostWarning')}</FieldMessage>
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
      <Fieldset legend={t('collectorForm.apps')} variable="LOG_DIR">
        <Hint spacing="compact">{t('collectorForm.appsHint')}</Hint>
        <Hint spacing="compact">{t('collectorForm.healthUrlHint')}</Hint>
        {values.apps.map((app, index) => (
          <div className={styles.appRow} key={rowKeys[index]}>
            <TextField
              label={t('collectorForm.appName')}
              labelTone="subtle"
              placeholder="order"
              maxLength={MAX_NAME_LENGTH}
              value={app.name}
              problem={findAppNameProblem(values.apps, index)}
              onChange={(name) => changeApp(index, { name })}
            />
            <TextField
              label={t('collectorForm.logDir')}
              labelTone="subtle"
              placeholder="/var/log/order"
              maxLength={MAX_TEXT_LENGTH}
              value={app.logDir}
              problem={findLogDirProblem(app.logDir)}
              onChange={(logDir) => changeApp(index, { logDir })}
            />
            <TextField
              label={t('collectorForm.healthUrl')}
              labelTone="subtle"
              placeholder="http://localhost:8080/actuator/health"
              maxLength={MAX_TEXT_LENGTH}
              value={app.healthUrl ?? ''}
              problem={findHealthUrlProblem(app.healthUrl ?? '')}
              onChange={(healthUrl) => changeApp(index, { healthUrl })}
            >
              {isThisPcUrl(app.healthUrl ?? '') && (
                <FieldMessage tone="warning">
                  {t('collectorForm.healthUrlLocalhostWarning')}
                </FieldMessage>
              )}
            </TextField>
            <div className={styles.logFormat}>
              <LogFormatField
                value={app.logFormat ?? ''}
                timeZone={values.timeZone}
                state={appStates.find((state) => state.name === app.name.trim())}
                onChange={(logFormat) => changeApp(index, { logFormat })}
              />
            </div>
            <Button
              variant="outlined"
              className={styles.removeApp}
              aria-label={t('collectorForm.removeApp', { number: index + 1 })}
              disabled={values.apps.length === 1}
              onClick={() => removeApp(index)}
            >
              {t('collectorForm.remove')}
            </Button>
          </div>
        ))}
        <Button variant="outlined" disabled={values.apps.length >= MAX_APPS} onClick={addApp}>
          {t('collectorForm.addApp')}
        </Button>
      </Fieldset>
      <Actions>
        <Button type="submit" disabled={saving}>
          {t('common.save')}
        </Button>
        {children}
        <span role="status">{tOrEmpty(message)}</span>
      </Actions>
    </FormLayout>
  );
}

function describeSaveProblem(error: unknown, apps: CollectorApp[]): MessageKey {
  const status = statusOf(error);
  if (status === BAD_REQUEST && apps.some(({ logFormat }) => (logFormat ?? '').trim() !== '')) {
    return 'collectorForm.invalidWithLogFormat';
  }
  if (status !== undefined && status in SAVE_PROBLEMS) {
    return SAVE_PROBLEMS[status];
  }
  return 'problem.saveFailed';
}

type SelectFieldProps = {
  label: string;
  variable?: string;
  value: string;
  options: string[];
  onChange: (value: string) => void;
};

function SelectField({ label, variable, value, options, onChange }: SelectFieldProps) {
  const id = useId();
  return (
    <Field label={label} htmlFor={id} variable={variable}>
      <Select width="full" id={id} value={value} onChange={(event) => onChange(event.target.value)}>
        {uniq([...options, value]).map((option) => (
          <option key={option}>{option}</option>
        ))}
      </Select>
    </Field>
  );
}
