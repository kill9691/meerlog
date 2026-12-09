import { type FormEvent, useState } from 'react';
import { statusOf } from '../../api/client';
import {
  testNotificationChannel,
  useDeleteNotificationChannel,
  useSaveSettings,
} from '../../api/mutations';
import { findProblem, LOGGED_OUT_PROBLEM, type Problem } from '../../api/problems';
import { useNotificationChannels } from '../../api/queries';
import type { NotificationChannel, NotificationTestResult, Settings } from '../../api/types';
import { Hint } from '../../components/feedback/Hint';
import { Notice } from '../../components/feedback/Notice';
import { Status } from '../../components/feedback/Status';
import { Button } from '../../components/inputs/Button';
import { FieldMessage } from '../../components/inputs/Field';
import { IconButton, TRASH_PATH } from '../../components/inputs/IconButton';
import { TextField } from '../../components/inputs/TextField';
import { Actions } from '../../components/layout/Actions';
import { FormLayout } from '../../components/layout/FormLayout';
import { ActionRow, RowContent, RowList } from '../../components/table/RowList';
import { t, tOrEmpty } from '../../i18n';
import {
  EVENT_KEYS,
  EVENT_LABELS,
  NotificationChannelForm,
  TYPE_LABELS,
} from './NotificationChannelForm';
import styles from './Notifications.module.scss';
import { cleanPublicUrl, findPublicUrlProblem, MAX_URL_LENGTH } from './notificationRules';

const NOT_FOUND = 404;
const NEW_CHANNEL = 'new';
const TEST_PROBLEMS: Record<number, Problem> = {
  401: LOGGED_OUT_PROBLEM,
  404: 'notifications.alreadyDeleted',
};

type Editing = NotificationChannel | typeof NEW_CHANNEL | undefined;

type TestState =
  | { kind: 'idle' }
  | { kind: 'sending' }
  | { kind: 'done'; result: NotificationTestResult }
  | { kind: 'problem'; problem: Problem };

export function Notifications({ settings }: { settings?: Settings }) {
  const { data: channels, failed } = useNotificationChannels();
  const deleteChannel = useDeleteNotificationChannel();
  const [editing, setEditing] = useState<Editing>();
  const [problem, setProblem] = useState<Problem>('');
  const [saved, setSaved] = useState(false);

  function startEditing(next: Editing) {
    setEditing(next);
    setSaved(false);
    setProblem('');
  }

  async function confirmAndDelete(channel: NotificationChannel) {
    if (!window.confirm(t('notifications.deleteQuestion', { name: channel.name }))) {
      return;
    }
    setSaved(false);
    setProblem(await findProblem(deleteChannel(channel.id), { [NOT_FOUND]: '' }));
    if (editing !== NEW_CHANNEL && editing?.id === channel.id) {
      setEditing(undefined);
    }
  }

  function finishSaving() {
    setEditing(undefined);
    setSaved(true);
  }

  return (
    <section>
      <h2>{t('notifications.title')}</h2>
      <Hint>{t('notifications.hint')}</Hint>
      {settings && <PublicUrlForm initialUrl={settings.publicUrl ?? ''} />}
      <h3 className={styles.subtitle}>{t('notifications.channels')}</h3>
      <Status failed={failed} loading={!channels} empty={channels?.length === 0}>
        {t('notifications.empty')}
      </Status>
      {problem && <Notice tone="error">{tOrEmpty(problem)}</Notice>}
      {channels && channels.length > 0 && (
        <RowList>
          {channels.map((channel) => (
            <ChannelRow
              key={channel.id}
              channel={channel}
              onEdit={() => startEditing(channel)}
              onDelete={() => confirmAndDelete(channel)}
            />
          ))}
        </RowList>
      )}
      {saved && <p role="status">{t('notifications.saved')}</p>}
      <ChannelEditor
        editing={editing}
        onAdd={() => startEditing(NEW_CHANNEL)}
        onSaved={finishSaving}
        onCancel={() => setEditing(undefined)}
      />
    </section>
  );
}

type EditorProps = {
  editing: Editing;
  onAdd: () => void;
  onSaved: () => void;
  onCancel: () => void;
};

function ChannelEditor({ editing, onAdd, onSaved, onCancel }: EditorProps) {
  if (editing === undefined) {
    return (
      <div className={styles.addButton}>
        <Button variant="outlined" onClick={onAdd}>
          {t('notifications.add')}
        </Button>
      </div>
    );
  }
  if (editing === NEW_CHANNEL) {
    return (
      <>
        <h3 className={styles.subtitle}>{t('notifications.add')}</h3>
        <NotificationChannelForm onSaved={onSaved} onCancel={onCancel} />
      </>
    );
  }
  return (
    <>
      <h3 className={styles.subtitle}>{t('notifications.editTitle', { name: editing.name })}</h3>
      <NotificationChannelForm
        key={editing.id}
        channel={editing}
        onSaved={onSaved}
        onCancel={onCancel}
      />
    </>
  );
}

type RowProps = {
  channel: NotificationChannel;
  onEdit: () => void;
  onDelete: () => void;
};

function ChannelRow({ channel, onEdit, onDelete }: RowProps) {
  const [test, setTest] = useState<TestState>({ kind: 'idle' });

  async function sendTest() {
    setTest({ kind: 'sending' });
    try {
      setTest({ kind: 'done', result: await testNotificationChannel(channel.id) });
    } catch (error) {
      setTest({ kind: 'problem', problem: describeTestProblem(error) });
    }
  }

  return (
    <ActionRow
      action={
        <IconButton
          label={t('common.deleteNamed', { name: channel.name })}
          path={TRASH_PATH}
          onClick={onDelete}
        />
      }
    >
      <RowContent>
        <strong>
          {channel.name}
          {!channel.enabled && <span className={styles.off}> · {t('notifications.disabled')}</span>}
        </strong>
        <Notice element="span">
          {t(TYPE_LABELS[channel.type])} · {channel.target}
        </Notice>
        <Notice element="span">
          {t('notifications.eventsSummary', { events: describeEvents(channel) })}
        </Notice>
        <div className={styles.rowActions}>
          <Actions>
            <Button
              variant="outlined"
              aria-label={t('notifications.testNamed', { name: channel.name })}
              disabled={test.kind === 'sending'}
              onClick={sendTest}
            >
              {t('notifications.test')}
            </Button>
            <Button
              variant="outlined"
              aria-label={t('notifications.editTitle', { name: channel.name })}
              onClick={onEdit}
            >
              {t('notifications.edit')}
            </Button>
            <TestMessage test={test} />
          </Actions>
        </div>
      </RowContent>
    </ActionRow>
  );
}

function TestMessage({ test }: { test: TestState }) {
  switch (test.kind) {
    case 'idle':
      return <span role="status" />;
    case 'sending':
      return <span role="status">{t('notifications.testing')}</span>;
    case 'done':
      if (test.result.success) {
        return <span role="status">{t('notifications.testSent')}</span>;
      }
      return (
        <Notice tone="error" element="span">
          {t('notifications.testFailed', { detail: describeDetail(test.result.detail) })}
        </Notice>
      );
    case 'problem':
      return (
        <Notice tone="error" element="span">
          {tOrEmpty(test.problem)}
        </Notice>
      );
  }
}

function describeTestProblem(error: unknown): Problem {
  const status = statusOf(error);
  if (status !== undefined && status in TEST_PROBLEMS) {
    return TEST_PROBLEMS[status];
  }
  return 'problem.failed';
}

function describeDetail(detail: string | null) {
  switch (detail) {
    case null:
      return t('notifications.detail.unknown');
    case 'timeout':
      return t('notifications.detail.timeout');
    case 'connection failed':
      return t('notifications.detail.connection');
    default:
      return detail;
  }
}

function describeEvents({ events }: NotificationChannel) {
  const labels = EVENT_KEYS.filter((key) => events[key]).map((key) => t(EVENT_LABELS[key]));
  if (labels.length === 0) {
    return t('notifications.noEvents');
  }
  return labels.join(', ');
}

function PublicUrlForm({ initialUrl }: { initialUrl: string }) {
  const [value, setValue] = useState(initialUrl);
  const [message, setMessage] = useState<Problem>('');
  const [saving, setSaving] = useState(false);
  const saveSettings = useSaveSettings();

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const publicUrl = cleanPublicUrl(value);
    setSaving(true);
    const problem = await findProblem(saveSettings({ publicUrl }), {
      400: 'problem.invalid',
    });
    setSaving(false);
    if (problem) {
      setMessage(problem);
      return;
    }
    setValue(publicUrl);
    setMessage('notifications.publicUrlSaved');
  }

  return (
    <FormLayout width="wide" onSubmit={save}>
      <TextField
        label={t('notifications.publicUrl')}
        placeholder={window.location.origin}
        maxLength={MAX_URL_LENGTH}
        value={value}
        problem={findPublicUrlProblem(value)}
        onChange={(changed) => {
          setValue(changed);
          setMessage('');
        }}
      >
        <FieldMessage tone="hint">{t('notifications.publicUrlHint')}</FieldMessage>
      </TextField>
      <Actions>
        <Button type="submit" disabled={saving}>
          {t('common.save')}
        </Button>
        <span role="status">{tOrEmpty(message)}</span>
      </Actions>
    </FormLayout>
  );
}
