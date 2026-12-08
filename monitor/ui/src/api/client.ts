import axios, { isAxiosError } from 'axios';

const SESSION_PATH = '/session';
const UNAUTHORIZED = 401;

export const SESSION_CHANGE = 'sessionchange';

export const client = axios.create({
  baseURL: '/api',
  xsrfCookieName: 'MONITOR_XSRF',
  xsrfHeaderName: 'X-XSRF-TOKEN',
});

client.interceptors.response.use(undefined, (error: unknown) => {
  if (isLoggedOut(error)) {
    notifySessionChange();
  }
  return Promise.reject(error);
});

export function statusOf(error: unknown) {
  if (isAxiosError(error)) {
    return error.response?.status;
  }
  return undefined;
}

export function isLoggedOut(error: unknown) {
  return (
    statusOf(error) === UNAUTHORIZED && isAxiosError(error) && error.config?.url !== SESSION_PATH
  );
}

export function notifySessionChange() {
  window.dispatchEvent(new Event(SESSION_CHANGE));
}
