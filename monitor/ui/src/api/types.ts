export type Session = { accountExists: boolean; loggedIn: boolean };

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

export type CollectorApp = { name: string; logDir: string; healthUrl?: string | null };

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

export type AppState = {
  name: string;
  status: AppCondition;
  logStatus: LogStatus | null;
  health: Health | null;
  lastLogAt: string | null;
};

export type CollectorState = {
  id: number;
  name: string;
  status: CollectorConnection;
  lastHeartbeatAt: string | null;
  apps: AppState[];
};

export type Params = Record<string, string>;
