import { type FormEvent, useId, useState } from 'react';
import { statusOf } from '../../api/client';
import { useCreateNotificationChannel, useUpdateNotificationChannel } from '../../api/mutations';
import { LOGGED_OUT_PROBLEM, type Problem } from '../../api/problems';
import type {
  MessengerType,
  NotificationChannel,
  NotificationChannelValues,
  NotificationEvents,
  NotificationLanguage,
} from '../../api/types';
import { Button } from '../../components/inputs/Button';
import { Checkbox } from '../../components/inputs/Checkbox';
import { Field, FieldMessage, Fieldset } from '../../components/inputs/Field';
import { Select } from '../../components/inputs/Select';
import { TextField } from '../../components/inputs/TextField';
import { Actions } from '../../components/layout/Actions';
import { FormLayout } from '../../components/layout/FormLayout';
import { getLanguage, LANGUAGES, t, tOrEmpty } from '../../i18n';
import type { MessageKey } from '../../messages/types';
import styles from './Notifications.module.scss';
import {
  cleanChannelValues,
  findBotTokenProblem,
  findChannelNameProblem,
  findChatIdProblem,
  findWebhookUrlProblem,
  MAX_NAME_LENGTH,
  MAX_URL_LENGTH,
  usesWebhook,
  webhookPrefix,
} from './notificationRules';

const MAX_BOT_TOKEN_LENGTH = 121;
const MAX_CHAT_ID_LENGTH = 33;
const CHAT_PREFIX = 'chat ';
const NO_CHANNEL_ID = 0;

export const MESSENGER_TYPES: MessengerType[] = ['SLACK', 'DISCORD', 'GOOGLE_CHAT', 'TELEGRAM'];

export const TYPE_LABELS: Record<MessengerType, MessageKey> = {
  SLACK: 'notifications.type.SLACK',
  DISCORD: 'notifications.type.DISCORD',
  GOOGLE_CHAT: 'notifications.type.GOOGLE_CHAT',
  TELEGRAM: 'notifications.type.TELEGRAM',
};

export const EVENT_KEYS: (keyof NotificationEvents)[] = [
  'newIssue',
  'reopenedIssue',
  'collector',
  'app',
];

export const EVENT_LABELS: Record<keyof NotificationEvents, MessageKey> = {
  newIssue: 'notifications.event.newIssue',
  reopenedIssue: 'notifications.event.reopenedIssue',
  collector: 'notifications.event.collector',
  app: 'notifications.event.app',
};

const TYPE_HELP: Record<MessengerType, MessageKey> = {
  SLACK: 'notifications.help.SLACK',
  DISCORD: 'notifications.help.DISCORD',
  GOOGLE_CHAT: 'notifications.help.GOOGLE_CHAT',
  TELEGRAM: 'notifications.help.TELEGRAM',
};

const SAVE_PROBLEMS: Record<number, MessageKey> = {
  400: 'problem.invalid',
  401: LOGGED_OUT_PROBLEM,
  404: 'notifications.alreadyDeleted',
};

type Props = {
  channel?: NotificationChannel;
  onSaved: () => void;
  onCancel: () => void;
};

export function NotificationChannelForm({ channel, onSaved, onCancel }: Props) {
  const [values, setValues] = useState(() => initialValues(channel));
  const [saving, setSaving] = useState(false);
  const [problem, setProblem] = useState<Problem>('');
  const createChannel = useCreateNotificationChannel();
  const updateChannel = useUpdateNotificationChannel(channel?.id ?? NO_CHANNEL_ID);
  const typeId = useId();
  const languageId = useId();
  const keepsSecret = channel !== undefined && channel.type === values.type;

  function change(changed: Partial<NotificationChannelValues>) {
    setValues({ ...values, ...changed });
    setProblem('');
  }

  function changeEvent(event: keyof NotificationEvents, checked: boolean) {
    change({ events: { ...values.events, [event]: checked } });
  }

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSaving(true);
    try {
      await send(cleanChannelValues(values));
      setSaving(false);
      onSaved();
    } catch (error) {
      setProblem(describeSaveProblem(error));
      setSaving(false);
    }
  }

  async function send(cleaned: NotificationChannelValues) {
    if (channel) {
      await updateChannel(cleaned);
      return;
    }
    await createChannel(cleaned);
  }

  return (
    <FormLayout width="wide" onSubmit={save}>
      <Field label={t('notifications.type')} htmlFor={typeId}>
        <Select
          width="full"
          id={typeId}
          value={values.type}
          onChange={(event) => change({ type: toMessengerType(event.target.value) })}
        >
          {MESSENGER_TYPES.map((type) => (
            <option key={type} value={type}>
              {t(TYPE_LABELS[type])}
            </option>
          ))}
        </Select>
        <FieldMessage tone="hint">{t(TYPE_HELP[values.type])}</FieldMessage>
      </Field>
      {usesWebhook(values.type) && (
        <TextField
          label={t('notifications.webhookUrl')}
          placeholder={`${webhookPrefix(values.type)}…`}
          maxLength={MAX_URL_LENGTH}
          value={values.url ?? ''}
          problem={findWebhookUrlProblem(values.type, values.url ?? '', keepsSecret)}
          onChange={(url) => change({ url })}
        >
          {keepsSecret && <FieldMessage tone="hint">{t('notifications.keepSecret')}</FieldMessage>}
        </TextField>
      )}
      {!usesWebhook(values.type) && (
        <>
          <TextField
            label={t('notifications.botToken')}
            placeholder="123456789:AAH…"
            maxLength={MAX_BOT_TOKEN_LENGTH}
            value={values.botToken ?? ''}
            problem={findBotTokenProblem(values.botToken ?? '', keepsSecret)}
            onChange={(botToken) => change({ botToken })}
          >
            {keepsSecret && (
              <FieldMessage tone="hint">{t('notifications.keepSecret')}</FieldMessage>
            )}
          </TextField>
          <TextField
            label={t('notifications.chatId')}
            placeholder="-1001234567890"
            maxLength={MAX_CHAT_ID_LENGTH}
            value={values.chatId ?? ''}
            problem={findChatIdProblem(values.chatId ?? '')}
            onChange={(chatId) => change({ chatId })}
          />
        </>
      )}
      <TextField
        label={t('notifications.name')}
        placeholder="dev-alerts"
        maxLength={MAX_NAME_LENGTH}
        value={values.name}
        problem={findChannelNameProblem(values.name)}
        onChange={(name) => change({ name })}
      />
      <Field label={t('notifications.language')} htmlFor={languageId}>
        <Select
          width="full"
          id={languageId}
          value={values.language}
          onChange={(event) => change({ language: toNotificationLanguage(event.target.value) })}
        >
          {LANGUAGES.map(({ code, name }) => (
            <option key={code} value={code} lang={code}>
              {name}
            </option>
          ))}
        </Select>
      </Field>
      <Fieldset legend={t('notifications.events')}>
        <div className={styles.checks}>
          {EVENT_KEYS.map((key) => (
            <Checkbox
              key={key}
              label={t(EVENT_LABELS[key])}
              checked={values.events[key]}
              onChange={(event) => changeEvent(key, event.target.checked)}
            />
          ))}
        </div>
      </Fieldset>
      <Checkbox
        label={t('notifications.enabled')}
        checked={values.enabled}
        onChange={(event) => change({ enabled: event.target.checked })}
      />
      <Actions>
        <Button type="submit" disabled={saving}>
          {t('common.save')}
        </Button>
        <Button variant="outlined" onClick={onCancel}>
          {t('notifications.cancel')}
        </Button>
        <span role="alert">{tOrEmpty(problem)}</span>
      </Actions>
    </FormLayout>
  );
}

function initialValues(channel?: NotificationChannel): NotificationChannelValues {
  if (!channel) {
    return {
      type: 'SLACK',
      name: '',
      url: '',
      botToken: '',
      chatId: '',
      language: toNotificationLanguage(getLanguage()),
      enabled: true,
      events: { newIssue: true, reopenedIssue: true, collector: false, app: false },
    };
  }
  return {
    type: channel.type,
    name: channel.name,
    url: '',
    botToken: '',
    chatId: chatIdOf(channel),
    language: channel.language,
    enabled: channel.enabled,
    events: { ...channel.events },
  };
}

function chatIdOf({ type, target }: NotificationChannel) {
  if (type === 'TELEGRAM' && target.startsWith(CHAT_PREFIX)) {
    return target.slice(CHAT_PREFIX.length);
  }
  return '';
}

function toMessengerType(value: string): MessengerType {
  return MESSENGER_TYPES.find((type) => type === value) ?? 'SLACK';
}

function toNotificationLanguage(value: string): NotificationLanguage {
  if (value === 'ko') {
    return 'ko';
  }
  return 'en';
}

function describeSaveProblem(error: unknown): MessageKey {
  const status = statusOf(error);
  if (status !== undefined && status in SAVE_PROBLEMS) {
    return SAVE_PROBLEMS[status];
  }
  return 'problem.saveFailed';
}
