import type { Problem } from '../../api/problems';
import type { CollectorApp, CollectorValues } from '../../api/types';

const NAME = /^[\p{L}\p{Nd}][\p{L}\p{Nd}._-]*$/u;
const WINDOWS_RESERVED_NAME = /^(con|prn|aux|nul|com[1-9]|lpt[1-9])(\..*)?$/i;
const SERVER_URL = /^https?:\/\/([\w.-]+|\[[\da-f:]+\])(:\d+)?(\/[\w.~/-]*)?$/i;
const LOG_DIR_START = /^(\/|[A-Za-z]:[\\/])/;
const LOG_DIR_FORBIDDEN = /[\p{C}\p{Zl}\p{Zp}'"\u2018-\u201F`$%,;&|<>!]/u;
const TRAILING_SEPARATORS = /(?<!^|^[A-Za-z]:)[\\/]+$/;
const THIS_PC_URL = /^https?:\/\/(localhost|127\.|\[::1\])/i;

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

export function isThisPcUrl(value: string) {
  return THIS_PC_URL.test(value.trim());
}

export function cleanValues(values: CollectorValues): CollectorValues {
  return {
    name: values.name.trim(),
    serverUrl: values.serverUrl.trim().replace(/\/+$/, ''),
    logCharset: values.logCharset,
    timeZone: values.timeZone,
    apps: values.apps.map(({ name, logDir, healthUrl }) => ({
      name: name.trim(),
      logDir: logDir.trim().replace(TRAILING_SEPARATORS, ''),
      healthUrl: cleanHealthUrl(healthUrl),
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
