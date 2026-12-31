import { type FormEvent, useId } from 'react';
import { useAiSettings, useAnalyses } from '../../api/queries';
import { Hint } from '../../components/feedback/Hint';
import { Notice } from '../../components/feedback/Notice';
import { Status } from '../../components/feedback/Status';
import { Button, ButtonLink } from '../../components/inputs/Button';
import { Field } from '../../components/inputs/Field';
import { Select } from '../../components/inputs/Select';
import { TextArea } from '../../components/inputs/TextArea';
import { Actions } from '../../components/layout/Actions';
import { FormLayout } from '../../components/layout/FormLayout';
import { t, tOrEmpty } from '../../i18n';
import { AnalysisList } from './AnalysisList';
import { DEFAULT_HOURS, PERIODS, serverOf } from './analysisText';
import { useStartAnalysis } from './useStartAnalysis';

const LIMIT = 50;
const MAX_QUESTION_LENGTH = 2000;
const QUESTION_ROWS = 3;

export function AnalysesPage() {
  const { data: settings, failed } = useAiSettings();
  const { data: analyses, failed: listFailed } = useAnalyses(LIMIT);
  return (
    <>
      <h1>{t('nav.analysis')}</h1>
      <Hint>{t('analysis.hint')}</Hint>
      <Status failed={failed} loading={!settings} empty={false}>
        {null}
      </Status>
      {settings?.baseUrl && <AnalysisForm server={serverOf(settings.baseUrl)} />}
      {settings && !settings.baseUrl && (
        <>
          <p>{t('analysis.notConfigured')}</p>
          <ButtonLink href="/settings#ai">{t('analysis.openSettings')}</ButtonLink>
        </>
      )}
      <h2>{t('analysis.history')}</h2>
      <Status failed={listFailed} loading={!analyses} empty={analyses?.length === 0}>
        {t('analysis.empty')}
      </Status>
      {analyses && analyses.length > 0 && <AnalysisList analyses={analyses} />}
    </>
  );
}

function AnalysisForm({ server }: { server: string }) {
  const id = useId();
  const { start, problem, sending } = useStartAnalysis();

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const values = new FormData(event.currentTarget);
    void start({
      issueId: null,
      question: String(values.get('question')),
      hours: Number(values.get('hours')),
    });
  }

  return (
    <FormLayout width="wide" onSubmit={submit}>
      <Field label={t('analysis.question')} htmlFor={`${id}-question`}>
        <TextArea
          id={`${id}-question`}
          name="question"
          width="full"
          rows={QUESTION_ROWS}
          maxLength={MAX_QUESTION_LENGTH}
          placeholder={t('analysis.questionPlaceholder')}
        />
      </Field>
      <Actions>
        <Select name="hours" aria-label={t('analysis.period')} defaultValue={DEFAULT_HOURS}>
          {PERIODS.map(([hours, label]) => (
            <option key={hours} value={hours}>
              {t(label)}
            </option>
          ))}
        </Select>
        <Button type="submit" disabled={sending}>
          {t('analysis.start')}
        </Button>
      </Actions>
      <Hint>{t('analysis.sendsLogs', { server })}</Hint>
      {problem && <Notice tone="error">{tOrEmpty(problem)}</Notice>}
    </FormLayout>
  );
}
