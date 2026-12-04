import type { CollectorApp, CollectorValues } from './api';

const NAME = /^[\p{L}\p{Nd}][\p{L}\p{Nd}._-]*$/u;
const WINDOWS_RESERVED_NAME = /^(con|prn|aux|nul|com[1-9]|lpt[1-9])(\..*)?$/i;
const SERVER_URL = /^https?:\/\/([\w.-]+|\[[\da-f:]+\])(:\d+)?(\/[\w.~/-]*)?$/i;
const LOG_DIR_START = /^(\/|[A-Za-z]:[\\/])/;
const LOG_DIR_FORBIDDEN = /[\p{C}\p{Zl}\p{Zp}'"\u2018-\u201F`$%,;&|<>!]/u;
const TRAILING_SEPARATORS = /(?<!^|^[A-Za-z]:)[\\/]+$/;
const THIS_PC_URL = /^https?:\/\/(localhost|127\.|\[::1\])/i;

export function findNameProblem(value: string) {
  if (value.trim() === '') {
    return '이름을 입력해 주세요.';
  }
  if (!NAME.test(value.trim())) {
    return '글자, 숫자, 점(.), 밑줄(_), 하이픈(-)만 쓰고 글자나 숫자로 시작해 주세요.';
  }
  if (value.trim().endsWith('.')) {
    return '이름 끝에는 점(.)을 쓸 수 없어요.';
  }
  return '';
}

export function findAppNameProblem(apps: CollectorApp[], index: number) {
  const names = apps.map((app) => app.name.trim().toLowerCase());
  if (names[index] !== '' && names.indexOf(names[index]) < index) {
    return '앱 이름이 겹쳐요.';
  }
  if (WINDOWS_RESERVED_NAME.test(names[index])) {
    return 'Windows에서 폴더 이름으로 쓸 수 없는 이름이에요.';
  }
  return findNameProblem(apps[index].name);
}

export function findServerUrlProblem(value: string) {
  if (!SERVER_URL.test(value.trim())) {
    return 'http://10.0.0.5:8081 같은 형식으로 입력해 주세요.';
  }
  return '';
}

export function findLogDirProblem(value: string) {
  if (!LOG_DIR_START.test(value.trim())) {
    return '/var/log/order 또는 C:\\order\\logs 같은 전체 경로를 입력해 주세요.';
  }
  if (LOG_DIR_FORBIDDEN.test(value.trim())) {
    return '따옴표와 ` $ % , ; & | < > ! 는 쓸 수 없어요.';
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
    apps: values.apps.map(({ name, logDir }) => ({
      name: name.trim(),
      logDir: logDir.trim().replace(TRAILING_SEPARATORS, ''),
    })),
  };
}
