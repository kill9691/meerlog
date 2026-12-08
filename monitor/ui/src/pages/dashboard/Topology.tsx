import { useEffect, useState } from 'react';
import { useCollectorStates } from '../../api/queries';
import type { AppState, CollectorState } from '../../api/types';
import { classes } from '../../components/classes';
import { Status } from '../../components/feedback/Status';
import { formatAgo, formatFullTime } from '../../format';
import { t } from '../../i18n';
import type { MessageKey } from '../../messages/types';
import styles from './Topology.module.scss';

const NODE_WIDTH = 220;
const NODE_HEIGHT = 72;
const SERVER_WIDTH = 140;
const SERVER_HEIGHT = 56;
const COLUMN_GAP = 96;
const ROW_GAP = 12;
const GROUP_GAP = 24;
const COLLECTOR_X = NODE_WIDTH + COLUMN_GAP;
const SERVER_X = COLLECTOR_X + NODE_WIDTH + COLUMN_GAP;
const WIDTH = SERVER_X + SERVER_WIDTH;
const BREAK_RADIUS = 8;
const BREAK_ARM = 3.5;
const TICK_MILLIS = 30 * 1000;
const LEGEND_LENGTH = 32;

type Link = 'connected' | 'broken' | 'unknown';
type PlacedApp = { app: AppState; top: number };
type Group = { collector: CollectorState; top: number; apps: PlacedApp[] };
type Point = { x: number; y: number };

const LINKS: [Link, MessageKey][] = [
  ['connected', 'topology.connected'],
  ['broken', 'topology.broken'],
  ['unknown', 'topology.unknown'],
];

function layout(collectors: CollectorState[]) {
  let top = 0;
  const groups: Group[] = collectors.map((collector) => {
    const rows = Math.max(1, collector.apps.length);
    const height = rows * NODE_HEIGHT + (rows - 1) * ROW_GAP;
    const group = {
      collector,
      top: top + (height - NODE_HEIGHT) / 2,
      apps: collector.apps.map((app, index) => ({
        app,
        top: top + index * (NODE_HEIGHT + ROW_GAP),
      })),
    };
    top += height + GROUP_GAP;
    return group;
  });
  return { groups, height: Math.max(SERVER_HEIGHT, top - GROUP_GAP) };
}

function collectorLink({ status }: CollectorState): Link {
  if (status === 'ONLINE') {
    return 'connected';
  }
  return 'broken';
}

function appLink({ status }: AppState): Link {
  switch (status) {
    case 'OK':
      return 'connected';
    case 'DOWN':
      return 'broken';
    case 'UNKNOWN':
      return 'unknown';
  }
}

function linkClass(link: Link) {
  switch (link) {
    case 'connected':
      return styles.connected;
    case 'broken':
      return styles.broken;
    case 'unknown':
      return styles.unknown;
  }
}

function linkMark(link: Link) {
  switch (link) {
    case 'connected':
      return '✓';
    case 'broken':
      return '✕';
    case 'unknown':
      return '?';
  }
}

function collectorState({ status }: CollectorState): MessageKey {
  switch (status) {
    case 'ONLINE':
      return 'topology.online';
    case 'OFFLINE':
      return 'topology.offline';
    case 'NEVER':
      return 'topology.never';
  }
}

function lastSignal({ lastHeartbeatAt }: CollectorState) {
  if (lastHeartbeatAt === null) {
    return t('topology.noSignal');
  }
  return t('topology.lastSignal', { ago: formatAgo(lastHeartbeatAt) });
}

function downReasons({ health, logStatus }: AppState) {
  const reasons: string[] = [];
  if (health === 'DOWN') {
    reasons.push(t('topology.reason.health'));
  }
  if (logStatus === 'NO_DIR') {
    reasons.push(t('topology.reason.noDir'));
  }
  if (logStatus === 'NO_FILE') {
    reasons.push(t('topology.reason.noFile'));
  }
  if (logStatus === 'READ_ERROR') {
    reasons.push(t('topology.reason.readError'));
  }
  return reasons;
}

function appState(app: AppState) {
  switch (app.status) {
    case 'OK':
      return t('topology.appOk');
    case 'DOWN':
      return downReasons(app).join(', ') || t('topology.appDown');
    case 'UNKNOWN':
      return t('topology.appUnknown');
  }
}

function lastLog({ lastLogAt }: AppState) {
  if (lastLogAt === null) {
    return t('topology.noLog');
  }
  return t('topology.lastLog', { ago: formatAgo(lastLogAt) });
}

function fullTime(iso: string | null) {
  if (iso === null) {
    return undefined;
  }
  return formatFullTime(iso);
}

function curve(from: Point, to: Point) {
  const middle = (from.x + to.x) / 2;
  return `M${from.x} ${from.y}C${middle} ${from.y} ${middle} ${to.y} ${to.x} ${to.y}`;
}

function nodeStyle(left: number, top: number, width = NODE_WIDTH, height = NODE_HEIGHT) {
  return { left, top, width, height };
}

function useTick() {
  const [, setTick] = useState(0);
  useEffect(() => {
    const timer = window.setInterval(() => setTick((tick) => tick + 1), TICK_MILLIS);
    return () => window.clearInterval(timer);
  }, []);
}

export function Topology() {
  const { data, failed } = useCollectorStates();
  useTick();
  return (
    <section className={styles.topology} aria-labelledby="topology-title">
      <h2 id="topology-title">{t('topology.title')}</h2>
      <Status failed={failed} loading={!data} empty={data?.length === 0}>
        {t('topology.empty')} <a href="/collectors/new">{t('collectors.add')}</a>
      </Status>
      {data && data.length > 0 && <Diagram collectors={data} />}
    </section>
  );
}

function Diagram({ collectors }: { collectors: CollectorState[] }) {
  const { groups, height } = layout(collectors);
  const server = { x: SERVER_X, y: height / 2 };
  return (
    <>
      <Legend />
      <div className={styles.scroll}>
        <div className={styles.canvas} style={{ width: WIDTH, height }}>
          <svg
            className={styles.lines}
            width={WIDTH}
            height={height}
            viewBox={`0 0 ${WIDTH} ${height}`}
            aria-hidden="true"
          >
            {groups.map((group) => (
              <GroupLines key={group.collector.id} group={group} server={server} />
            ))}
          </svg>
          <div
            className={styles.server}
            style={nodeStyle(SERVER_X, (height - SERVER_HEIGHT) / 2, SERVER_WIDTH, SERVER_HEIGHT)}
          >
            {t('app.name')}
          </div>
          <ul className={styles.list}>
            {groups.map((group) => (
              <CollectorNodes key={group.collector.id} group={group} />
            ))}
          </ul>
        </div>
      </div>
    </>
  );
}

function GroupLines({ group, server }: { group: Group; server: Point }) {
  const collectorLeft = { x: COLLECTOR_X, y: group.top + NODE_HEIGHT / 2 };
  const collectorRight = { x: COLLECTOR_X + NODE_WIDTH, y: collectorLeft.y };
  return (
    <>
      <LinkLine link={collectorLink(group.collector)} from={collectorRight} to={server} />
      {group.apps.map(({ app, top }) => (
        <LinkLine
          key={app.name}
          link={appLink(app)}
          from={{ x: NODE_WIDTH, y: top + NODE_HEIGHT / 2 }}
          to={collectorLeft}
        />
      ))}
    </>
  );
}

function LinkLine({ link, from, to }: { link: Link; from: Point; to: Point }) {
  const middle = { x: (from.x + to.x) / 2, y: (from.y + to.y) / 2 };
  return (
    <g className={linkClass(link)}>
      <path className={styles.path} d={curve(from, to)} />
      {link === 'broken' && <BreakMark at={middle} />}
    </g>
  );
}

function BreakMark({ at }: { at: Point }) {
  return (
    <g className={styles.breakMark}>
      <circle cx={at.x} cy={at.y} r={BREAK_RADIUS} />
      <path
        d={`M${at.x - BREAK_ARM} ${at.y - BREAK_ARM}L${at.x + BREAK_ARM} ${at.y + BREAK_ARM}M${at.x + BREAK_ARM} ${at.y - BREAK_ARM}L${at.x - BREAK_ARM} ${at.y + BREAK_ARM}`}
      />
    </g>
  );
}

function CollectorNodes({ group }: { group: Group }) {
  const { collector } = group;
  const link = collectorLink(collector);
  return (
    <li>
      <a
        className={classes(styles.node, styles.collector, linkClass(link))}
        href={`/collectors/${collector.id}`}
        style={nodeStyle(COLLECTOR_X, group.top)}
      >
        <strong title={collector.name}>{collector.name}</strong>
        <NodeState link={link}>{t(collectorState(collector))}</NodeState>
        <span className={styles.detail} title={fullTime(collector.lastHeartbeatAt)}>
          {lastSignal(collector)}
        </span>
      </a>
      {group.apps.length > 0 && (
        <ul className={styles.list} aria-label={t('topology.appsOf', { name: collector.name })}>
          {group.apps.map(({ app, top }) => (
            <AppNode key={app.name} app={app} top={top} />
          ))}
        </ul>
      )}
    </li>
  );
}

function AppNode({ app, top }: { app: AppState; top: number }) {
  const link = appLink(app);
  const state = appState(app);
  return (
    <li className={classes(styles.node, linkClass(link))} style={nodeStyle(0, top)}>
      <strong title={app.name}>{app.name}</strong>
      <NodeState link={link} title={state}>
        {state}
      </NodeState>
      <span className={styles.detail} title={fullTime(app.lastLogAt)}>
        {lastLog(app)}
      </span>
    </li>
  );
}

type NodeStateProps = { link: Link; title?: string; children: string };

function NodeState({ link, title, children }: NodeStateProps) {
  return (
    <span className={styles.state} title={title}>
      <span className={styles.mark} aria-hidden="true">
        {linkMark(link)}
      </span>
      {children}
    </span>
  );
}

function Legend() {
  return (
    <ul className={styles.legend} aria-hidden="true">
      {LINKS.map(([link, label]) => (
        <li key={link} className={linkClass(link)}>
          <svg width={LEGEND_LENGTH} height={BREAK_RADIUS * 2 + 2}>
            <LinkLine
              link={link}
              from={{ x: 0, y: BREAK_RADIUS + 1 }}
              to={{ x: LEGEND_LENGTH, y: BREAK_RADIUS + 1 }}
            />
          </svg>
          {t(label)}
        </li>
      ))}
    </ul>
  );
}
