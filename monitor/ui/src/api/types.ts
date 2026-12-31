export type Session = { accountExists: boolean; loggedIn: boolean; passwordExpired: boolean };

export type Credentials = { username: string; password: string };

export type Token = {
  id: number;
  name: string;
  createdAt: string;
  lastUsedAt: string | null;
};

export type IssuedToken = Token & { token: string };

export type Issue = {
  id: number;
  app: string;
  title: string;
  location: string | null;
  eventCount: number;
  firstSeen: string;
  lastSeen: string;
  hosts: string[];
  createdAt: string;
  reopenedAt: string | null;
};

export type IssueKind = 'SURGING' | 'REOPENED' | 'NEW';

export type TrendingIssue = Issue & {
  kinds: IssueKind[];
  recentCount: number;
  hourlyAverage: number;
};

export type DashboardSummary = {
  errorCount: number;
  previousErrorCount: number;
  errorFrom: string;
  newIssueCount: number;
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

export type Settings = { logRetentionDays: number; publicUrl: string | null };

export type SettingsChange = { logRetentionDays?: number; publicUrl?: string };

export type AiSettings = { baseUrl: string | null; model: string | null; hasApiKey: boolean };

export type AiSettingsValues = { baseUrl: string; model: string; apiKey: string | null };

export type AiTestResult = { success: boolean; detail: string | null };

export type AnalysisStatus = 'QUEUED' | 'RUNNING' | 'DONE' | 'FAILED';

export type AnalysisSummary = {
  id: number;
  issueId: number | null;
  question: string | null;
  hours: number;
  status: AnalysisStatus;
  createdAt: string;
};

export type Analysis = AnalysisSummary & {
  finishedAt: string | null;
  model: string | null;
  steps: string[];
  result: string | null;
  problem: string | null;
};

export type AnalysisValues = {
  issueId: number | null;
  question: string | null;
  hours: number;
  language: string;
  timeZone: string;
};

export type MessengerType = 'SLACK' | 'DISCORD' | 'GOOGLE_CHAT' | 'TELEGRAM';

export type NotificationLanguage = 'en' | 'ko';

export type NotificationEvents = {
  newIssue: boolean;
  reopenedIssue: boolean;
  collector: boolean;
  app: boolean;
};

export type NotificationChannel = {
  id: number;
  type: MessengerType;
  name: string;
  target: string;
  language: NotificationLanguage;
  enabled: boolean;
  events: NotificationEvents;
};

export type NotificationChannelValues = {
  type: MessengerType;
  name: string;
  url: string | null;
  botToken: string | null;
  chatId: string | null;
  language: NotificationLanguage;
  enabled: boolean;
  events: NotificationEvents;
};

export type NotificationTestResult = { success: boolean; detail: string | null };

export type CollectorApp = {
  name: string;
  logDir: string;
  healthUrl?: string | null;
  logFormat?: string | null;
};

export type CollectorValues = {
  name: string;
  serverUrl: string;
  logCharset: string;
  timeZone: string;
  apps: CollectorApp[];
};

export type Collector = CollectorValues & { id: number };

export type CollectorDetail = Collector & { token: string; image: string };

export type CollectorConnection = 'ONLINE' | 'OFFLINE' | 'NEVER';

export type AppCondition = 'OK' | 'DOWN' | 'UNKNOWN';

export type LogStatus = 'OK' | 'NO_DIR' | 'NO_FILE' | 'READ_ERROR';

export type Health = 'UP' | 'DOWN';

export type LogFormatStatus = 'AUTO' | 'APPLIED' | 'INVALID' | 'NO_MATCH' | 'OUTDATED';

export type AppState = {
  name: string;
  status: AppCondition;
  logStatus: LogStatus | null;
  health: Health | null;
  lastLogAt: string | null;
  logFormatStatus: LogFormatStatus | null;
  formats: string[];
};

export type CollectorState = {
  id: number;
  name: string;
  status: CollectorConnection;
  lastHeartbeatAt: string | null;
  apps: AppState[];
};

export type LogFormatProblem =
  | 'TOO_LONG'
  | 'CONTROL_CHAR'
  | 'MESSAGE_MISSING'
  | 'MESSAGE_DUPLICATE'
  | 'UNKNOWN_PLACEHOLDER'
  | 'DUPLICATE_PLACEHOLDER'
  | 'UNCLOSED_BRACE'
  | 'TIME_PATTERN_INVALID'
  | 'REGEX_INVALID'
  | 'REGEX_MESSAGE_GROUP_MISSING';

export type LogFormatTest = { logFormat: string; timeZone: string | null; lines: string[] };

export type LogFormatTestLine = {
  start: boolean;
  time: string | null;
  level: string | null;
  logger: string | null;
  message: string | null;
};

export type LogFormatTestResult = {
  valid: boolean;
  problem: LogFormatProblem | null;
  problemDetail: string | null;
  timedOut: boolean;
  results: LogFormatTestLine[];
};

export type Params = Record<string, string>;
