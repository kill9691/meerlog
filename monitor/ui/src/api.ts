import { useEffect, useState } from 'react';
import type { MessageKey } from './messages/types';

const REFRESH_MILLIS = 5000;
const SESSION_URL = '/api/session';
const UNAUTHORIZED = 401;

export const SESSION_CHANGE = 'sessionchange';

export type Session = { accountExists: boolean; loggedIn: boolean };

export type Credentials = { username: string; password: string };

export type Token = {
  id: number;
  name: string;
  createdAt: string;
  lastUsedAt: string | null;
};

export type IssuedToken = Token & { token: string };

export type Problem = MessageKey | '';

export type Issue = {
  id: number;
  app: string;
  title: string;
  location: string | null;
  eventCount: number;
  firstSeen: string;
  lastSeen: string;
  hosts: string[];
};

export type Log = {
  id: number;
  loggedAt: string;
  host: string;
  app: string;
  level: string;
  logger: string;
  message: string;
  issueId: number | null;
};

export type LogCounts = {
  slotSeconds: number;
  firstSlot: number;
  lastSlot: number;
  countsByAppAndLevel: Record<string, Record<string, number[]>>;
};

export type Settings = { logRetentionDays: number };

export type CollectorApp = { name: string; logDir: string };

export type CollectorValues = {
  name: string;
  serverUrl: string;
  logCharset: string;
  timeZone: string;
  apps: CollectorApp[];
};

export type Collector = CollectorValues & { id: number };

export type CollectorDetail = Collector & { token: string; image: string };

type Result<T> = { url: string; data?: T; status?: number; failed: boolean };

export function useApi<T>(url: string, paused = false, refreshMillis = REFRESH_MILLIS): Result<T> {
  const [result, setResult] = useState<Result<T>>({ url, failed: false });

  useEffect(() => {
    if (paused) {
      return;
    }
    const controller = new AbortController();
    let timer = 0;

    async function load() {
      try {
        const response = await request(url, { signal: controller.signal });
        if (isLoggedOut(url, response)) {
          return;
        }
        if (response.ok) {
          const data: T = await response.json();
          setResult({ url, data, failed: false });
        } else {
          setResult({ url, status: response.status, failed: true });
        }
      } catch {
        if (controller.signal.aborted) {
          return;
        }
        setResult((previous) => {
          if (previous.url !== url) {
            return { url, failed: true };
          }
          return { ...previous, failed: true };
        });
      }
      if (!controller.signal.aborted) {
        timer = window.setTimeout(load, refreshMillis);
      }
    }

    load();
    return () => {
      controller.abort();
      window.clearTimeout(timer);
    };
  }, [url, paused, refreshMillis]);

  if (result.url !== url) {
    return { url, failed: false };
  }
  return result;
}

export async function request(url: string, init?: RequestInit) {
  const response = await fetch(url, init);
  if (isLoggedOut(url, response)) {
    notifySessionChange();
  }
  return response;
}

function isLoggedOut(url: string, response: Response) {
  return response.status === UNAUTHORIZED && url !== SESSION_URL;
}

function notifySessionChange() {
  window.dispatchEvent(new Event(SESSION_CHANGE));
}

function readCsrfToken() {
  return document.cookie.match(/(?:^|; )MONITOR_XSRF=([^;]*)/)?.[1] ?? '';
}

async function send(method: string, url: string, body?: unknown) {
  const response = await request(url, {
    method,
    headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': readCsrfToken() },
    body: JSON.stringify(body),
  });
  if (!response.ok) {
    throw new Error(`HTTP ${response.status}`, { cause: response.status });
  }
  return response;
}

export const LOGGED_OUT_PROBLEM: MessageKey = 'problem.loggedOut';

export async function findProblem(
  action: Promise<unknown>,
  problemsByStatus: Record<number, Problem> = {},
): Promise<Problem> {
  const problems: Record<number, Problem> = { 401: LOGGED_OUT_PROBLEM, ...problemsByStatus };
  try {
    await action;
    return '';
  } catch (error) {
    if (error instanceof Error && Number(error.cause) in problems) {
      return problems[Number(error.cause)];
    }
    return 'problem.failed';
  }
}

export async function createAccount(credentials: Credentials) {
  await send('POST', '/api/account', credentials);
  notifySessionChange();
}

export async function logIn(credentials: Credentials) {
  await send('POST', SESSION_URL, credentials);
  notifySessionChange();
}

export async function logOut() {
  await send('DELETE', SESSION_URL);
  notifySessionChange();
}

export async function changePassword(currentPassword: string, newPassword: string) {
  await send('PUT', '/api/account/password', { currentPassword, newPassword });
}

export async function createToken(name: string): Promise<IssuedToken> {
  const response = await send('POST', '/api/tokens', { name });
  return response.json();
}

export async function deleteToken(id: number) {
  await send('DELETE', `/api/tokens/${id}`);
}

export async function saveSettings(settings: Settings) {
  await send('PUT', '/api/settings', settings);
}

export async function hideIssue(id: number) {
  await send('POST', `/api/issues/${id}/hide`);
}

export async function createCollector(values: CollectorValues): Promise<Collector> {
  const response = await send('POST', '/api/collectors', values);
  return response.json();
}

export async function updateCollector(id: number, values: CollectorValues) {
  await send('PUT', `/api/collectors/${id}`, values);
}

export async function deleteCollector(id: number) {
  await send('DELETE', `/api/collectors/${id}`);
}
