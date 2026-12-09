import type { Problem } from '../../api/problems';
import type { MessengerType, NotificationChannelValues } from '../../api/types';

export const MAX_NAME_LENGTH = 50;
export const MAX_URL_LENGTH = 500;

const NAME_FORBIDDEN = /[\p{Cc}\p{Zl}\p{Zp}]/u;
const URL_FORBIDDEN = /[ \t\n\v\f\r\p{C}]/u;
const PUBLIC_URL_START = /^https?:\/\/./;
const TRAILING_SLASHES = /\/+$/;
const BOT_TOKEN = /^\d{1,20}:[A-Za-z0-9_-]{20,100}$/;
const CHAT_ID = /^(-?\d{1,20}|@[A-Za-z0-9_]{5,32})$/;
const WEBHOOK_PREFIXES: Record<MessengerType, string[]> = {
  SLACK: ['https://hooks.slack.com/'],
  DISCORD: ['https://discord.com/api/webhooks/', 'https://discordapp.com/api/webhooks/'],
  GOOGLE_CHAT: ['https://chat.googleapis.com/'],
  TELEGRAM: [],
};
const WEBHOOK_PROBLEMS: Record<MessengerType, Problem> = {
  SLACK: 'notifications.rules.webhook.SLACK',
  DISCORD: 'notifications.rules.webhook.DISCORD',
  GOOGLE_CHAT: 'notifications.rules.webhook.GOOGLE_CHAT',
  TELEGRAM: '',
};

export function usesWebhook(type: MessengerType) {
  return type !== 'TELEGRAM';
}

export function webhookPrefix(type: MessengerType) {
  return WEBHOOK_PREFIXES[type][0] ?? '';
}

export function findChannelNameProblem(value: string): Problem {
  if (value.trim() === '') {
    return 'common.nameRequired';
  }
  if (NAME_FORBIDDEN.test(value)) {
    return 'notifications.rules.nameControl';
  }
  return '';
}

export function findWebhookUrlProblem(
  type: MessengerType,
  value: string,
  keepsSecret: boolean,
): Problem {
  const url = value.trim();
  if (url === '' && keepsSecret) {
    return '';
  }
  if (URL_FORBIDDEN.test(url) || url.length > MAX_URL_LENGTH) {
    return 'notifications.rules.urlFormat';
  }
  if (!WEBHOOK_PREFIXES[type].some((prefix) => url.startsWith(prefix))) {
    return WEBHOOK_PROBLEMS[type];
  }
  return '';
}

export function findBotTokenProblem(value: string, keepsSecret: boolean): Problem {
  const token = value.trim();
  if (token === '' && keepsSecret) {
    return '';
  }
  if (!BOT_TOKEN.test(token)) {
    return 'notifications.rules.botToken';
  }
  return '';
}

export function findChatIdProblem(value: string): Problem {
  if (!CHAT_ID.test(value.trim())) {
    return 'notifications.rules.chatId';
  }
  return '';
}

export function findPublicUrlProblem(value: string): Problem {
  const url = value.trim();
  if (url === '') {
    return '';
  }
  if (!PUBLIC_URL_START.test(url) || URL_FORBIDDEN.test(url) || url.length > MAX_URL_LENGTH) {
    return 'notifications.rules.publicUrl';
  }
  return '';
}

export function cleanPublicUrl(value: string) {
  return value.trim().replace(TRAILING_SLASHES, '');
}

export function cleanChannelValues(values: NotificationChannelValues): NotificationChannelValues {
  const telegram = !usesWebhook(values.type);
  return {
    ...values,
    name: values.name.trim(),
    url: cleanSecret(values.url, !telegram),
    botToken: cleanSecret(values.botToken, telegram),
    chatId: cleanSecret(values.chatId, telegram),
  };
}

function cleanSecret(value: string | null, used: boolean) {
  const trimmed = value?.trim() ?? '';
  if (!used || trimmed === '') {
    return null;
  }
  return trimmed;
}
