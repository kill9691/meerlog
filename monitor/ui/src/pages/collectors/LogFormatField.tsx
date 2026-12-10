import { isEqual, truncate } from 'lodash-es';
import { useId, useState } from 'react';
import { statusOf } from '../../api/client';
import { testLogFormat } from '../../api/mutations';
import { LOGGED_OUT_PROBLEM, type Problem } from '../../api/problems';
import type {
  AppState,
  LogFormatStatus,
  LogFormatTest,
  LogFormatTestLine,
  LogFormatTestResult,
} from '../../api/types';
import { Disclosure } from '../../components/dataDisplay/Disclosure';
import { Button } from '../../components/inputs/Button';
import { Field, FieldMessage } from '../../components/inputs/Field';
import { TextArea } from '../../components/inputs/TextArea';
import { TextField } from '../../components/inputs/TextField';
import { getLanguage, t, tNodes, tOrEmpty } from '../../i18n';
import { describeLogFormat } from '../../logFormatStatus';
import type { MessageKey } from '../../messages/types';
import { findLogFormatProblem, LOG_FORMAT_PROBLEMS, MAX_LOG_FORMAT_LENGTH } from './collectorRules';
import styles from './LogFormatField.module.scss';

const SUMMARY_LENGTH = 60;
const MAX_SAMPLE_LINES = 20;
const MAX_SAMPLE_LINE_LENGTH = 2000;
const SAMPLE_ROWS = 4;
const LINE_BREAK = /\r?\n/;
const TEST_PROBLEMS: Record<number, MessageKey> = {
  400: 'problem.invalid',
  401: LOGGED_OUT_PROBLEM,
};

const STATUS_DETAILS: Partial<Record<LogFormatStatus, MessageKey>> = {
  NO_MATCH: 'logFormat.statusDetail.NO_MATCH',
  INVALID: 'logFormat.statusDetail.INVALID',
  OUTDATED: 'logFormat.statusDetail.OUTDATED',
};

const PLACEHOLDER_HELP: [string, MessageKey][] = [
  ['{time}', 'logFormat.syntax.time'],
  ['{time:yyyy-MM-dd HH:mm:ss}', 'logFormat.syntax.timePattern'],
  ['{level}', 'logFormat.syntax.level'],
  ['{logger}', 'logFormat.syntax.logger'],
  ['{message}', 'logFormat.syntax.message'],
  ['{*}', 'logFormat.syntax.any'],
  ['{{  }}', 'logFormat.syntax.braces'],
];

const EXAMPLES: [string, MessageKey][] = [
  ['{time} [{level}] {logger} - {message}', 'logFormat.example.common'],
  ['{time:yyyy/MM/dd HH:mm:ss.SSS} {level} [{*}] {message}', 'logFormat.example.pattern'],
  [
    'regex:^(?<time>\\d{4}/\\d{2}/\\d{2} \\d{2}:\\d{2}:\\d{2}) \\[(?<level>\\w+)\\] \\d+#\\d+: (?:\\*\\d+ )?(?<message>.*)',
    'logFormat.example.nginx',
  ],
];

type Props = {
  value: string;
  timeZone: string;
  state?: AppState;
  onChange: (value: string) => void;
};

type Outcome =
  { kind: 'result'; result: LogFormatTestResult } | { kind: 'problem'; problem: Problem };

type Tested = { test: LogFormatTest; outcome: Outcome };

function summaryOf(value: string) {
  if (value.trim() === '') {
    return t('logFormat.summaryAuto');
  }
  return tNodes('logFormat.summaryCustom', {
    format: <code>{truncate(value.trim(), { length: SUMMARY_LENGTH })}</code>,
  });
}

function messageTone(warning: boolean) {
  if (warning) {
    return 'warning';
  }
  return 'hint';
}

function statusDetail(state: AppState | undefined) {
  const key = state?.logFormatStatus && STATUS_DETAILS[state.logFormatStatus];
  if (!key) {
    return '';
  }
  return t(key);
}

export function LogFormatField({ value, timeZone, state, onChange }: Props) {
  const problem = findLogFormatProblem(value);
  const status = state && describeLogFormat(state);
  return (
    <div className={styles.logFormat}>
      <Disclosure
        summary={summaryOf(value)}
        initiallyOpen={value.trim() !== ''}
        forcedOpen={problem !== ''}
      >
        <TextField
          label={t('logFormat.label')}
          labelTone="subtle"
          placeholder={EXAMPLES[0][0]}
          maxLength={MAX_LOG_FORMAT_LENGTH}
          font="code"
          value={value}
          problem={problem}
          onChange={onChange}
        >
          <FieldMessage tone="hint">{t('logFormat.emptyHint')}</FieldMessage>
        </TextField>
        <Disclosure summary={t('logFormat.syntax.title')}>
          <SyntaxHelp />
        </Disclosure>
        <SampleTest logFormat={value} timeZone={timeZone} ready={problem === ''} />
      </Disclosure>
      {status && (
        <FieldMessage tone={messageTone(status.warning)}>
          {status.text} {statusDetail(state)}
        </FieldMessage>
      )}
    </div>
  );
}

function SyntaxHelp() {
  return (
    <div className={styles.help}>
      <dl className={styles.terms}>
        {PLACEHOLDER_HELP.map(([code, description]) => (
          <div key={code}>
            <dt>
              <code>{code}</code>
            </dt>
            <dd>{t(description)}</dd>
          </div>
        ))}
      </dl>
      <p>{t('logFormat.syntax.spaces')}</p>
      <p>{t('logFormat.syntax.matching')}</p>
      <p>{tNodes('logFormat.syntax.regex', { prefix: <code>regex:</code> })}</p>
      <h4 className={styles.helpTitle}>{t('logFormat.example.title')}</h4>
      <dl className={styles.examples}>
        {EXAMPLES.map(([code, description]) => (
          <div key={code}>
            <dt>{t(description)}</dt>
            <dd>
              <code>{code}</code>
            </dd>
          </div>
        ))}
      </dl>
    </div>
  );
}

function sampleLines(sample: string) {
  const lines = sample.split(LINE_BREAK);
  while (lines.length > 0 && lines[lines.length - 1].trim() === '') {
    lines.pop();
  }
  return lines;
}

function findSampleProblem(lines: string[]): Problem {
  if (lines.length > MAX_SAMPLE_LINES) {
    return 'logFormat.test.tooManyLines';
  }
  if (lines.some((line) => line.length > MAX_SAMPLE_LINE_LENGTH)) {
    return 'logFormat.test.lineTooLong';
  }
  return '';
}

function describeTestProblem(error: unknown): Problem {
  const status = statusOf(error);
  if (status !== undefined && status in TEST_PROBLEMS) {
    return TEST_PROBLEMS[status];
  }
  return 'problem.failed';
}

type SampleTestProps = { logFormat: string; timeZone: string; ready: boolean };

function SampleTest({ logFormat, timeZone, ready }: SampleTestProps) {
  const id = useId();
  const [sample, setSample] = useState('');
  const [sending, setSending] = useState(false);
  const [tested, setTested] = useState<Tested | null>(null);
  const lines = sampleLines(sample);
  const sampleProblem = findSampleProblem(lines);
  const test: LogFormatTest = { logFormat: logFormat.trim(), timeZone, lines };
  const canTest =
    ready && test.logFormat !== '' && lines.length > 0 && sampleProblem === '' && !sending;

  async function run() {
    setSending(true);
    try {
      setTested({ test, outcome: { kind: 'result', result: await testLogFormat(test) } });
    } catch (error) {
      setTested({ test, outcome: { kind: 'problem', problem: describeTestProblem(error) } });
    }
    setSending(false);
  }

  return (
    <div className={styles.sample}>
      <Field label={t('logFormat.test.label')} htmlFor={id} labelTone="subtle">
        <TextArea
          id={id}
          width="full"
          font="code"
          rows={SAMPLE_ROWS}
          spellCheck={false}
          placeholder={t('logFormat.test.placeholder')}
          value={sample}
          onChange={(event) => setSample(event.target.value)}
        />
        <FieldMessage tone="problem">{tOrEmpty(sampleProblem)}</FieldMessage>
      </Field>
      <div className={styles.testActions}>
        <Button variant="outlined" disabled={!canTest} onClick={run}>
          {t('logFormat.test.run')}
        </Button>
        <span className={styles.testHint}>{t('logFormat.test.hint', { timeZone })}</span>
      </div>
      <div role="status">
        {tested && isEqual(tested.test, test) && (
          <TestOutcome outcome={tested.outcome} lines={lines} timeZone={timeZone} />
        )}
      </div>
    </div>
  );
}

type TestOutcomeProps = { outcome: Outcome; lines: string[]; timeZone: string };

function TestOutcome({ outcome, lines, timeZone }: TestOutcomeProps) {
  if (outcome.kind === 'problem') {
    return <FieldMessage tone="problem">{tOrEmpty(outcome.problem)}</FieldMessage>;
  }
  const { result } = outcome;
  if (!result.valid) {
    return <InvalidFormat result={result} />;
  }
  return (
    <>
      {result.timedOut && (
        <FieldMessage tone="warning">{t('logFormat.test.timedOut')}</FieldMessage>
      )}
      <StartWarning results={result.results} />
      <ResultTable results={result.results} lines={lines} timeZone={timeZone} />
    </>
  );
}

function problemMessage({ problem }: LogFormatTestResult): MessageKey {
  if (problem !== null && problem in LOG_FORMAT_PROBLEMS) {
    return LOG_FORMAT_PROBLEMS[problem];
  }
  return 'logFormat.problem.unknown';
}

function InvalidFormat({ result }: { result: LogFormatTestResult }) {
  return (
    <FieldMessage tone="problem">
      {t(problemMessage(result))}
      {result.problemDetail && <code className={styles.detail}>{result.problemDetail}</code>}
    </FieldMessage>
  );
}

function StartWarning({ results }: { results: LogFormatTestLine[] }) {
  if (results.length === 0) {
    return null;
  }
  if (!results.some(({ start }) => start)) {
    return <FieldMessage tone="warning">{t('logFormat.test.noStart')}</FieldMessage>;
  }
  if (!results[0].start) {
    return <FieldMessage tone="hint">{t('logFormat.test.firstDropped')}</FieldMessage>;
  }
  return null;
}

function createTimeFormat(timeZone: string) {
  const options: Intl.DateTimeFormatOptions = {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    fractionalSecondDigits: 3,
    hourCycle: 'h23',
  };
  try {
    return new Intl.DateTimeFormat(getLanguage(), { ...options, timeZone });
  } catch {
    return new Intl.DateTimeFormat(getLanguage(), options);
  }
}

type ResultTableProps = { results: LogFormatTestLine[]; lines: string[]; timeZone: string };

function ResultTable({ results, lines, timeZone }: ResultTableProps) {
  const timeFormat = createTimeFormat(timeZone);
  const labels: Labels = {
    line: t('logFormat.test.line'),
    start: t('logFormat.test.start'),
    time: t('logFormat.test.time', { timeZone }),
    level: t('logFormat.test.level'),
    logger: t('logFormat.test.logger'),
    message: t('logFormat.test.message'),
  };
  return (
    <div className={styles.results}>
      <table>
        <thead>
          <tr>
            <th>{labels.line}</th>
            <th>{labels.start}</th>
            <th>{labels.time}</th>
            <th>{labels.level}</th>
            <th>{labels.logger}</th>
            <th>{labels.message}</th>
          </tr>
        </thead>
        <tbody>
          {results.map((line, index) => (
            <ResultRow
              key={index}
              number={index + 1}
              line={line}
              raw={lines[index] ?? ''}
              timeFormat={timeFormat}
              labels={labels}
            />
          ))}
        </tbody>
      </table>
    </div>
  );
}

type Labels = Record<'line' | 'start' | 'time' | 'level' | 'logger' | 'message', string>;

type ResultRowProps = {
  number: number;
  line: LogFormatTestLine;
  raw: string;
  timeFormat: Intl.DateTimeFormat;
  labels: Labels;
};

function ResultRow({ number, line, raw, timeFormat, labels }: ResultRowProps) {
  if (!line.start) {
    return (
      <tr className={styles.continued}>
        <td data-label={labels.line}>{number}</td>
        <td data-label={labels.start}>{t('logFormat.test.continued')}</td>
        <td className={styles.blank} />
        <td className={styles.blank} />
        <td className={styles.blank} />
        <td className={styles.message} data-label={labels.message}>
          {raw}
        </td>
      </tr>
    );
  }
  return (
    <tr>
      <td data-label={labels.line}>{number}</td>
      <td className={styles.started} data-label={labels.start}>
        {t('logFormat.test.newLog')}
      </td>
      <td data-label={labels.time}>
        <TimeCell time={line.time} timeFormat={timeFormat} />
      </td>
      <td data-label={labels.level}>{line.level}</td>
      <td data-label={labels.logger}>
        <Fallback value={line.logger} empty="logFormat.test.appName" />
      </td>
      <td className={styles.message} data-label={labels.message}>
        {line.message}
      </td>
    </tr>
  );
}

function TimeCell({ time, timeFormat }: { time: string | null; timeFormat: Intl.DateTimeFormat }) {
  if (time === null) {
    return <span className={styles.fallback}>{t('logFormat.test.collectedTime')}</span>;
  }
  return <span title={time}>{timeFormat.format(new Date(time))}</span>;
}

function Fallback({ value, empty }: { value: string | null; empty: MessageKey }) {
  if (value === null) {
    return <span className={styles.fallback}>{t(empty)}</span>;
  }
  return value;
}
