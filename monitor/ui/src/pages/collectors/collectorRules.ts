import type { Problem } from '../../api/problems';
import type { CollectorApp, CollectorValues, LogFormatProblem } from '../../api/types';
import type { MessageKey } from '../../messages/types';

const NAME = /^[\p{L}\p{Nd}][\p{L}\p{Nd}._-]*$/u;
const WINDOWS_RESERVED_NAME = /^(con|prn|aux|nul|com[1-9]|lpt[1-9])(\..*)?$/i;
const SERVER_URL = /^https?:\/\/([\w.-]+|\[[\da-f:]+\])(:\d+)?(\/[\w.~/-]*)?$/i;
const LOG_DIR_START = /^(\/|[A-Za-z]:[\\/])/;
const LOG_DIR_FORBIDDEN = /[\p{C}\p{Zl}\p{Zp}'"\u2018-\u201F`$%,;&|<>!]/u;
const TRAILING_SEPARATORS = /(?<!^|^[A-Za-z]:)[\\/]+$/;
const THIS_PC_URL = /^https?:\/\/(localhost|127\.|\[::1\])/i;
const CONTROL_CHAR = /\p{Cc}/u;
const REGEX_PREFIX = 'regex:';
const TIME_WITH_PATTERN = 'time:';
const MESSAGE_PLACEHOLDER = 'message';
const ANY_PLACEHOLDER = '*';
const PLACEHOLDERS = new Set(['time', 'level', 'logger', MESSAGE_PLACEHOLDER, ANY_PLACEHOLDER]);

export const MAX_LOG_FORMAT_LENGTH = 1000;

export const LOG_FORMAT_PROBLEMS: Record<LogFormatProblem, MessageKey> = {
  TOO_LONG: 'logFormat.problem.TOO_LONG',
  CONTROL_CHAR: 'logFormat.problem.CONTROL_CHAR',
  MESSAGE_MISSING: 'logFormat.problem.MESSAGE_MISSING',
  MESSAGE_DUPLICATE: 'logFormat.problem.MESSAGE_DUPLICATE',
  UNKNOWN_PLACEHOLDER: 'logFormat.problem.UNKNOWN_PLACEHOLDER',
  DUPLICATE_PLACEHOLDER: 'logFormat.problem.DUPLICATE_PLACEHOLDER',
  UNCLOSED_BRACE: 'logFormat.problem.UNCLOSED_BRACE',
  TIME_PATTERN_INVALID: 'logFormat.problem.TIME_PATTERN_INVALID',
  REGEX_INVALID: 'logFormat.problem.REGEX_INVALID',
  REGEX_MESSAGE_GROUP_MISSING: 'logFormat.problem.REGEX_MESSAGE_GROUP_MISSING',
};

export function findNameProblem(value: string): Problem {
  if (value.trim() === '') {
    return 'common.nameRequired';
  }
  if (!NAME.test(value.trim())) {
    return 'rules.nameFormat';
  }
  if (value.trim().endsWith('.')) {
    return 'rules.nameTrailingDot';
  }
  return '';
}

export function findAppNameProblem(apps: CollectorApp[], index: number): Problem {
  const names = apps.map((app) => app.name.trim().toLowerCase());
  if (names[index] !== '' && names.indexOf(names[index]) < index) {
    return 'rules.duplicateApp';
  }
  if (WINDOWS_RESERVED_NAME.test(names[index])) {
    return 'rules.windowsReserved';
  }
  return findNameProblem(apps[index].name);
}

export function findServerUrlProblem(value: string): Problem {
  if (!SERVER_URL.test(value.trim())) {
    return 'rules.serverUrlFormat';
  }
  return '';
}

export function findHealthUrlProblem(value: string): Problem {
  if (value.trim() !== '' && !SERVER_URL.test(value.trim())) {
    return 'rules.healthUrlFormat';
  }
  return '';
}

export function findLogDirProblem(value: string): Problem {
  if (!LOG_DIR_START.test(value.trim())) {
    return 'rules.logDirFormat';
  }
  if (LOG_DIR_FORBIDDEN.test(value.trim())) {
    return 'rules.logDirForbidden';
  }
  return '';
}

export function findLogFormatProblem(value: string): Problem {
  const code = findLogFormatProblemCode(value);
  if (code === null) {
    return '';
  }
  return LOG_FORMAT_PROBLEMS[code];
}

function findLogFormatProblemCode(raw: string): LogFormatProblem | null {
  const value = raw.trim();
  if (value === '') {
    return null;
  }
  if (value.length > MAX_LOG_FORMAT_LENGTH) {
    return 'TOO_LONG';
  }
  if (CONTROL_CHAR.test(value)) {
    return 'CONTROL_CHAR';
  }
  if (value.startsWith(REGEX_PREFIX)) {
    return null;
  }
  return findPlaceholderProblem(value);
}

function findPlaceholderProblem(value: string): LogFormatProblem | null {
  const seen = new Set<string>();
  let index = 0;
  while (index < value.length) {
    if (value.startsWith('{{', index) || value.startsWith('}}', index)) {
      index += 2;
      continue;
    }
    if (value[index] !== '{') {
      index += 1;
      continue;
    }
    const end = value.indexOf('}', index);
    if (end < 0) {
      return 'UNCLOSED_BRACE';
    }
    const name = placeholderName(value.slice(index + 1, end));
    if (!PLACEHOLDERS.has(name)) {
      return 'UNKNOWN_PLACEHOLDER';
    }
    if (seen.has(name) && name === MESSAGE_PLACEHOLDER) {
      return 'MESSAGE_DUPLICATE';
    }
    if (seen.has(name) && name !== ANY_PLACEHOLDER) {
      return 'DUPLICATE_PLACEHOLDER';
    }
    seen.add(name);
    index = end + 1;
  }
  if (!seen.has(MESSAGE_PLACEHOLDER)) {
    return 'MESSAGE_MISSING';
  }
  return null;
}

function placeholderName(inside: string) {
  if (inside.startsWith(TIME_WITH_PATTERN)) {
    return 'time';
  }
  return inside;
}

export function isThisPcUrl(value: string) {
  return THIS_PC_URL.test(value.trim());
}

export function cleanValues(values: CollectorValues): CollectorValues {
  return {
    name: values.name.trim(),
    serverUrl: values.serverUrl.trim().replace(/\/+$/, ''),
    logCharset: values.logCharset,
    timeZone: values.timeZone,
    apps: values.apps.map(({ name, logDir, healthUrl, logFormat }) => ({
      name: name.trim(),
      logDir: logDir.trim().replace(TRAILING_SEPARATORS, ''),
      healthUrl: cleanHealthUrl(healthUrl),
      logFormat: cleanLogFormat(logFormat),
    })),
  };
}

function cleanHealthUrl(value: string | null | undefined) {
  const trimmed = value?.trim() ?? '';
  if (trimmed === '') {
    return null;
  }
  return trimmed;
}

function cleanLogFormat(value: string | null | undefined) {
  const trimmed = value?.trim() ?? '';
  if (trimmed === '') {
    return null;
  }
  return trimmed;
}
