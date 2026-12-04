import { type FormEvent, type ReactNode, useId, useState } from 'react';
import { type CollectorApp, type CollectorValues, LOGGED_OUT_PROBLEM } from './api';
import {
  cleanValues,
  findAppNameProblem,
  findLogDirProblem,
  findNameProblem,
  findServerUrlProblem,
  isThisPcUrl,
} from './collectorRules';

const MAX_APPS = 50;
const MAX_NAME_LENGTH = 100;
const MAX_TEXT_LENGTH = 500;
const CHARSETS = ['UTF-8', 'MS949'];
const TIME_ZONES = ['UTC', ...Intl.supportedValuesOf('timeZone')];
const EMPTY_APP: CollectorApp = { name: '', logDir: '' };
const SAVE_PROBLEMS: Record<number, string> = {
  400: '입력한 값이 올바르지 않아요. 다시 확인해 주세요.',
  401: LOGGED_OUT_PROBLEM,
  404: '이미 지워진 수집기예요.',
  409: '같은 PC 이름이 이미 있어요. 다른 이름을 써 주세요.',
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
  const [message, setMessage] = useState('');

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
      setMessage('저장했어요. PC에 반영하려면 아래 설치 코드를 다시 실행해 주세요.');
    } catch (error) {
      setMessage(describeSaveProblem(error));
    }
    setSaving(false);
  }

  return (
    <form className="collector-form" onSubmit={save}>
      <TextField
        label="PC 이름"
        variable="HOST_NAME"
        placeholder="PC1"
        maxLength={MAX_NAME_LENGTH}
        value={values.name}
        problem={findNameProblem(values.name)}
        onChange={(name) => change({ name })}
      />
      <TextField
        label="모니터링 서버 주소"
        variable="SERVER_URL"
        placeholder="http://10.0.0.5:8081"
        maxLength={MAX_TEXT_LENGTH}
        value={values.serverUrl}
        problem={findServerUrlProblem(values.serverUrl)}
        onChange={(serverUrl) => change({ serverUrl })}
      >
        {isThisPcUrl(values.serverUrl) && (
          <p className="warning">
            이 주소로는 다른 PC나 컨테이너에서 접속할 수 없어요. 모니터링 서버의 IP를 적어 주세요.
          </p>
        )}
      </TextField>
      <SelectField
        label="로그 인코딩"
        variable="LOG_CHARSET"
        options={CHARSETS}
        value={values.logCharset}
        onChange={(logCharset) => change({ logCharset })}
      />
      <SelectField
        label="시간대"
        variable="TZ"
        options={TIME_ZONES}
        value={values.timeZone}
        onChange={(timeZone) => change({ timeZone })}
      />
      <fieldset>
        <legend>
          앱 <code>LOG_DIR</code>
        </legend>
        <p className="hint">앱마다 로그 폴더를 하나씩 적어 주세요. 폴더 안의 *.log를 수집해요.</p>
        {values.apps.map((app, index) => (
          <div className="app-row" key={index}>
            <TextField
              label="앱 이름"
              placeholder="order"
              maxLength={MAX_NAME_LENGTH}
              value={app.name}
              problem={findAppNameProblem(values.apps, index)}
              onChange={(name) => changeApp(index, { name })}
            />
            <TextField
              label="로그 폴더"
              placeholder="/var/log/order"
              maxLength={MAX_TEXT_LENGTH}
              value={app.logDir}
              problem={findLogDirProblem(app.logDir)}
              onChange={(logDir) => changeApp(index, { logDir })}
            />
            <button
              type="button"
              className="plain"
              aria-label={`앱 ${index + 1} 삭제`}
              disabled={values.apps.length === 1}
              onClick={() => change({ apps: values.apps.toSpliced(index, 1) })}
            >
              삭제
            </button>
          </div>
        ))}
        <button
          type="button"
          className="plain"
          disabled={values.apps.length >= MAX_APPS}
          onClick={() => change({ apps: [...values.apps, EMPTY_APP] })}
        >
          앱 추가
        </button>
      </fieldset>
      <div className="actions">
        <button type="submit" disabled={saving}>
          저장
        </button>
        {children}
        <span role="status">{message}</span>
      </div>
    </form>
  );
}

function describeSaveProblem(error: unknown) {
  if (error instanceof Error && Number(error.cause) in SAVE_PROBLEMS) {
    return SAVE_PROBLEMS[Number(error.cause)];
  }
  return '저장하지 못했어요. 잠시 후 다시 시도해 주세요.';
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
  problem: string;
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
        ref={(element) => element?.setCustomValidity(problem)}
        onChange={(event) => onChange(event.target.value)}
      />
      <p className="problem" id={`${id}-problem`}>
        {showsProblem && problem}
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
