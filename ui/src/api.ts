import { useEffect, useState } from 'react';

const REFRESH_MILLIS = 5000;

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

export type Settings = { logRetentionDays: number };

type Result<T> = { url: string; data?: T; status?: number; failed: boolean };

export function useApi<T>(url: string, paused = false): Result<T> {
  const [result, setResult] = useState<Result<T>>({ url, failed: false });

  useEffect(() => {
    if (paused) {
      return;
    }
    const controller = new AbortController();
    let timer = 0;

    async function load() {
      try {
        const response = await fetch(url, { signal: controller.signal });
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
        setResult((previous) => ({ ...previous, failed: true }));
      }
      if (!controller.signal.aborted) {
        timer = window.setTimeout(load, REFRESH_MILLIS);
      }
    }

    load();
    return () => {
      controller.abort();
      window.clearTimeout(timer);
    };
  }, [url, paused]);

  if (result.url !== url) {
    return { url, failed: false };
  }
  return result;
}

export async function saveSettings(settings: Settings) {
  const response = await fetch('/api/settings', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(settings),
  });
  if (!response.ok) {
    throw new Error(`HTTP ${response.status}`);
  }
}
