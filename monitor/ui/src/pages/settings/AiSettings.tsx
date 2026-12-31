import { type FormEvent, useEffect, useId, useRef, useState } from 'react';
import { testAiSettings, useSaveAiSettings } from '../../api/mutations';
import { findProblem, type Problem } from '../../api/problems';
import { useAiSettings } from '../../api/queries';
import type { AiSettings as Settings } from '../../api/types';
import { Caution } from '../../components/feedback/Caution';
import { Hint } from '../../components/feedback/Hint';
import { Notice } from '../../components/feedback/Notice';
import { Status } from '../../components/feedback/Status';
import { Button } from '../../components/inputs/Button';
import { Field, FieldMessage } from '../../components/inputs/Field';
import { TextField } from '../../components/inputs/TextField';
import { TextInput } from '../../components/inputs/TextInput';
import { Actions } from '../../components/layout/Actions';
import { FormLayout } from '../../components/layout/FormLayout';
import { t, tOrEmpty } from '../../i18n';
import { describeProblem } from '../analysis/analysisText';

const MAX_URL_LENGTH = 500;
const MAX_MODEL_LENGTH = 200;
const MAX_KEY_LENGTH = 1000;
const HASH = '#ai';
const UNNEEDED_URL_END = /(\/chat\/completions)?\/*$/;
const BASE_URL = /^https?:\/\/[^\s?#]+$/;

function findUrlProblem(url: string): Problem {
  if (url === '' || BASE_URL.test(url)) {
    return '';
  }
  return 'ai.rules.url';
}

export function AiSettings() {
  const { data: settings, failed } = useAiSettings();
  const section = useRef<HTMLElement>(null);
  const loaded = settings !== undefined;

  useEffect(() => {
    if (loaded && window.location.hash === HASH) {
      section.current?.scrollIntoView();
    }
  }, [loaded]);

  return (
    <section ref={section}>
      <h2>{t('ai.title')}</h2>
      <Hint>{t('ai.hint')}</Hint>
      <Status failed={failed} loading={!settings} empty={false}>
        {null}
      </Status>
      {settings && <AiForm settings={settings} />}
    </section>
  );
}

function AiForm({ settings }: { settings: Settings }) {
  const keyId = useId();
  const saveSettings = useSaveAiSettings();
  const [baseUrl, setBaseUrl] = useState(settings.baseUrl ?? '');
  const [model, setModel] = useState(settings.model ?? '');
  const [apiKey, setApiKey] = useState('');
  const [message, setMessage] = useState('');
  const [problem, setProblem] = useState('');
  const [busy, setBusy] = useState(false);
  const changed =
    baseUrl !== (settings.baseUrl ?? '') || model !== (settings.model ?? '') || apiKey !== '';

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setMessage('');
    const savedUrl = baseUrl.replace(UNNEEDED_URL_END, '');
    const values = { baseUrl: savedUrl, model: model.trim(), apiKey: apiKey || null };
    const found = await findProblem(saveSettings(values), { 400: 'problem.invalid' });
    setProblem(tOrEmpty(found));
    if (!found) {
      setApiKey('');
      setBaseUrl(savedUrl);
      setModel(model.trim());
      setMessage(t('ai.saved'));
    }
    setBusy(false);
  }

  async function test() {
    setBusy(true);
    setProblem('');
    setMessage(t('ai.testing'));
    try {
      const { success, detail } = await testAiSettings();
      setMessage('');
      if (success) {
        setMessage(t('ai.testOk'));
      } else {
        setProblem(describeProblem(detail));
      }
    } catch {
      setMessage('');
      setProblem(t('problem.failed'));
    }
    setBusy(false);
  }

  return (
    <FormLayout width="wide" onSubmit={save}>
      <TextField
        label={t('ai.baseUrl')}
        placeholder="http://10.0.0.5:11434/v1"
        maxLength={MAX_URL_LENGTH}
        value={baseUrl}
        problem={findUrlProblem(baseUrl)}
        onChange={(value) => setBaseUrl(value.trim())}
      >
        <FieldMessage tone="hint">{t('ai.baseUrlHint')}</FieldMessage>
      </TextField>
      <TextField
        label={t('ai.model')}
        placeholder="qwen3:14b"
        maxLength={MAX_MODEL_LENGTH}
        value={model}
        problem=""
        onChange={setModel}
      >
        <FieldMessage tone="hint">{t('ai.modelHint')}</FieldMessage>
      </TextField>
      <Field label={t('ai.apiKey')} htmlFor={keyId}>
        <TextInput
          id={keyId}
          type="password"
          width="full"
          autoComplete="new-password"
          maxLength={MAX_KEY_LENGTH}
          value={apiKey}
          onChange={(event) => setApiKey(event.target.value.trim())}
        />
        <FieldMessage tone="hint">{settings.hasApiKey && t('ai.apiKeySaved')}</FieldMessage>
      </Field>
      <Caution>{t('ai.caution')}</Caution>
      <Actions>
        <Button type="submit" disabled={busy}>
          {t('common.save')}
        </Button>
        {settings.baseUrl && (
          <Button variant="outlined" disabled={busy || changed} onClick={test}>
            {t('ai.test')}
          </Button>
        )}
      </Actions>
      <p role="status">{message}</p>
      {problem && <Notice tone="error">{problem}</Notice>}
    </FormLayout>
  );
}
