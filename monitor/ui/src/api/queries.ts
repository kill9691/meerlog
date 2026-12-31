import { type QueryKey, useQuery } from '@tanstack/react-query';
import { omitBy } from 'lodash-es';
import { client, isLoggedOut, statusOf } from './client';
import type {
  AiSettings,
  Analysis,
  AnalysisSummary,
  Collector,
  CollectorDetail,
  CollectorState,
  DashboardSummary,
  Issue,
  Log,
  LogCounts,
  NotificationChannel,
  Params,
  Session,
  Settings,
  Token,
  TrendingIssue,
} from './types';

const REFRESH_MILLIS = 5000;
const CACHE_MILLIS = 5 * 60 * 1000;
const ANALYSIS_REFRESH_MILLIS = 2000;
const SUMMARY_REFRESH_MILLIS = 10 * 1000;
const TRENDING_REFRESH_MILLIS = 30 * 1000;

export const KEYS = {
  session: ['session'],
  issues: ['issues'],
  logs: ['logs'],
  logCounts: ['logCounts'],
  dashboardSummary: ['dashboardSummary'],
  tokens: ['tokens'],
  settings: ['settings'],
  collectors: ['collectors'],
  notificationChannels: ['notificationChannels'],
  aiSettings: ['aiSettings'],
  analyses: ['analyses'],
} as const;

type QueryOptions = {
  key: QueryKey;
  path: string;
  params?: Params;
  enabled?: boolean;
  refreshMillis?: number;
  keepsPrevious?: boolean;
  refreshesUntilLoaded?: boolean;
};

export function withoutEmpty(params: Params): Params {
  return omitBy(params, (value) => value === '');
}

export async function get<T>(path: string, params: Params = {}, signal?: AbortSignal) {
  const response = await client.get<T>(path, { params: withoutEmpty(params), signal });
  return response.data;
}

function cacheMillis(refreshesUntilLoaded: boolean) {
  if (refreshesUntilLoaded) {
    return 0;
  }
  return CACHE_MILLIS;
}

function useApiQuery<T>({
  key,
  path,
  params,
  enabled = true,
  refreshMillis = REFRESH_MILLIS,
  keepsPrevious = false,
  refreshesUntilLoaded = false,
}: QueryOptions) {
  const query = useQuery({
    queryKey: [...key, path, params],
    queryFn: ({ signal }) => get<T>(path, params, signal),
    enabled,
    refetchInterval: (current) => {
      if (refreshesUntilLoaded && current.state.data !== undefined) {
        return false;
      }
      return refreshMillis;
    },
    placeholderData: (previous) => {
      if (keepsPrevious) {
        return previous;
      }
      return undefined;
    },
    gcTime: cacheMillis(refreshesUntilLoaded),
  });
  return {
    data: query.data,
    failed: query.isError && !isLoggedOut(query.error),
    status: statusOf(query.error),
  };
}

export function useSession() {
  return useApiQuery<Session>({ key: KEYS.session, path: '/session' });
}

export function useIssues(limit: number, createdFrom = '') {
  return useApiQuery<Issue[]>({
    key: KEYS.issues,
    path: '/issues',
    params: { limit: String(limit), createdFrom },
  });
}

export function useTrendingIssues(limit: number) {
  return useApiQuery<TrendingIssue[]>({
    key: KEYS.issues,
    path: '/issues/trending',
    params: { limit: String(limit) },
    refreshMillis: TRENDING_REFRESH_MILLIS,
    keepsPrevious: true,
  });
}

export function useDashboardSummary(since: string) {
  return useApiQuery<DashboardSummary>({
    key: KEYS.dashboardSummary,
    path: '/dashboard/summary',
    params: { since },
    refreshMillis: SUMMARY_REFRESH_MILLIS,
    keepsPrevious: true,
  });
}

export function useIssue(id: string) {
  return useApiQuery<Issue>({ key: KEYS.issues, path: `/issues/${id}` });
}

export function useLogs(params: Params, enabled = true) {
  return useApiQuery<Log[]>({ key: KEYS.logs, path: '/logs', params, enabled });
}

export function fetchLogs(params: Params) {
  return get<Log[]>('/logs', params);
}

export function useLogCounts(params: Params, refreshMillis: number) {
  return useApiQuery<LogCounts>({
    key: KEYS.logCounts,
    path: '/logs/counts',
    params,
    refreshMillis,
    keepsPrevious: true,
  });
}

export function useTokens() {
  return useApiQuery<Token[]>({ key: KEYS.tokens, path: '/tokens' });
}

export function useSettings() {
  return useApiQuery<Settings>({ key: KEYS.settings, path: '/settings' });
}

export function useCollectors() {
  return useApiQuery<Collector[]>({ key: KEYS.collectors, path: '/collectors' });
}

export function useCollector(id: string) {
  return useApiQuery<CollectorDetail>({
    key: KEYS.collectors,
    path: `/collectors/${id}`,
    refreshesUntilLoaded: true,
  });
}

export function useCollectorStates() {
  return useApiQuery<CollectorState[]>({ key: KEYS.collectors, path: '/collectors/status' });
}

export function useNotificationChannels() {
  return useApiQuery<NotificationChannel[]>({
    key: KEYS.notificationChannels,
    path: '/notifications/channels',
  });
}

export function useAiSettings() {
  return useApiQuery<AiSettings>({ key: KEYS.aiSettings, path: '/settings/ai' });
}

export function useAnalyses(limit: number, issueId = '') {
  return useApiQuery<AnalysisSummary[]>({
    key: KEYS.analyses,
    path: '/analyses',
    params: { limit: String(limit), issueId },
  });
}

export function useAnalysis(id: string) {
  return useApiQuery<Analysis>({
    key: KEYS.analyses,
    path: `/analyses/${id}`,
    refreshMillis: ANALYSIS_REFRESH_MILLIS,
  });
}
