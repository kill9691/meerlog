import { type QueryKey, useMutation, useQueryClient } from '@tanstack/react-query';
import { client, notifySessionChange } from './client';
import { KEYS } from './queries';
import type {
  AiSettingsValues,
  AiTestResult,
  AnalysisValues,
  Collector,
  CollectorValues,
  Credentials,
  IssuedToken,
  LogFormatTest,
  LogFormatTestResult,
  NotificationChannelValues,
  NotificationTestResult,
  SettingsChange,
} from './types';

const COLLECTOR_LIST_KEY = [...KEYS.collectors, '/collectors'];

export async function createAccount(credentials: Credentials) {
  await client.post('/account', credentials);
  notifySessionChange();
}

export async function logIn(credentials: Credentials) {
  await client.post('/session', credentials);
  notifySessionChange();
}

export async function logOut() {
  await client.delete('/session');
  notifySessionChange();
}

export async function changePassword(currentPassword: string, newPassword: string) {
  await client.put('/account/password', { currentPassword, newPassword });
}

function useInvalidating<Input, Output>(key: QueryKey, send: (input: Input) => Promise<Output>) {
  const queryClient = useQueryClient();
  const mutation = useMutation({
    mutationFn: send,
    onSettled: () => {
      void queryClient.invalidateQueries({ queryKey: key });
    },
  });
  return mutation.mutateAsync;
}

export function useCreateToken() {
  return useInvalidating(KEYS.tokens, async (name: string) => {
    const response = await client.post<IssuedToken>('/tokens', { name });
    return response.data;
  });
}

export function useDeleteToken() {
  return useInvalidating(KEYS.tokens, async (id: number) => {
    await client.delete(`/tokens/${id}`);
  });
}

export function useSaveSettings() {
  return useInvalidating(KEYS.settings, async (settings: SettingsChange) => {
    await client.put('/settings', settings);
  });
}

export function useHideIssue() {
  return useInvalidating(KEYS.issues, async (id: number) => {
    await client.post(`/issues/${id}/hide`);
  });
}

export function useCreateCollector() {
  return useInvalidating(COLLECTOR_LIST_KEY, async (values: CollectorValues) => {
    const response = await client.post<Collector>('/collectors', values);
    return response.data;
  });
}

export function useUpdateCollector(id: number) {
  return useInvalidating(COLLECTOR_LIST_KEY, async (values: CollectorValues) => {
    await client.put(`/collectors/${id}`, values);
  });
}

export function useDeleteCollector() {
  return useInvalidating(COLLECTOR_LIST_KEY, async (id: number) => {
    await client.delete(`/collectors/${id}`);
  });
}

export function useCreateNotificationChannel() {
  return useInvalidating(KEYS.notificationChannels, async (values: NotificationChannelValues) => {
    const response = await client.post<{ id: number }>('/notifications/channels', values);
    return response.data;
  });
}

export function useUpdateNotificationChannel(id: number) {
  return useInvalidating(KEYS.notificationChannels, async (values: NotificationChannelValues) => {
    await client.put(`/notifications/channels/${id}`, values);
  });
}

export function useDeleteNotificationChannel() {
  return useInvalidating(KEYS.notificationChannels, async (id: number) => {
    await client.delete(`/notifications/channels/${id}`);
  });
}

export async function testNotificationChannel(id: number) {
  const response = await client.post<NotificationTestResult>(`/notifications/channels/${id}/test`);
  return response.data;
}

export function useSaveAiSettings() {
  return useInvalidating(KEYS.aiSettings, async (values: AiSettingsValues) => {
    await client.put('/settings/ai', values);
  });
}

export async function testAiSettings() {
  const response = await client.post<AiTestResult>('/settings/ai/test');
  return response.data;
}

export function useCreateAnalysis() {
  return useInvalidating(KEYS.analyses, async (values: AnalysisValues) => {
    const response = await client.post<{ id: number }>('/analyses', values);
    return response.data;
  });
}

export function useDeleteAnalysis() {
  return useInvalidating(KEYS.analyses, async (id: number) => {
    await client.delete(`/analyses/${id}`);
  });
}

export async function testLogFormat(test: LogFormatTest) {
  const response = await client.post<LogFormatTestResult>('/collectors/log-format/test', test);
  return response.data;
}
