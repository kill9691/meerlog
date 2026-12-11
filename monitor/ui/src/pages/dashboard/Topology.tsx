import { clamp } from 'lodash-es';
import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import type { CSSProperties, RefObject } from 'react';
import type { AppState, CollectorState } from '../../api/types';
import { classes } from '../../components/classes';
import { Status } from '../../components/feedback/Status';
import { Button } from '../../components/inputs/Button';
import { formatAgo, formatFullTime } from '../../format';
import { t } from '../../i18n';
import { describeFormats, describeLogFormat } from '../../logFormatStatus';
import type { MessageKey } from '../../messages/types';
import styles from './Topology.module.scss';
import { countOnline, findProblems } from './topologyProblems';

const MIN_NODE_WIDTH = 160;
const MAX_NODE_WIDTH = 240;
const NODE_HEIGHT = 72;
const SERVER_WIDTH = 140;
const SERVER_HEIGHT = 56;
const COLUMN_GAP = 48;
const ROW_GAP = 12;
const GROUP_GAP = 24;
const NODE_COLUMNS = 4;
const BREAK_RADIUS = 8;
const BREAK_ARM = 3.5;
const TICK_MILLIS = 30 * 1000;
const LEGEND_LENGTH = 32;
const MIN_DIAGRAM_WIDTH = NODE_COLUMNS * (MIN_NODE_WIDTH + COLUMN_GAP) + SERVER_WIDTH;

type Link = 'connected' | 'broken' | 'unknown';
type Side = 'left' | 'right';
type PlacedApp = { app: AppState; top: number };
type Group = { collector: CollectorState; side: Side; top: number; apps: PlacedApp[] };
type Point = { x: number; y: number };
type Columns = { nodeWidth: number; width: number; server: number };

const LINKS: [Link, MessageKey][] = [
  ['connected', 'topology.connected'],
  ['broken', 'topology.broken'],
  ['unknown', 'topology.unknown'],
];

function groupHeight({ apps }: CollectorState) {
  const rows = Math.max(1, apps.length);
  return rows * NODE_HEIGHT + (rows - 1) * ROW_GAP;
}

function stackHeight(total: number) {
  return Math.max(0, total - GROUP_GAP);
}

function layout(collectors: CollectorState[]) {
  const totals: Record<Side, number> = { left: 0, right: 0 };
  const sides = collectors.map((collector) => {
    let side: Side = 'right';
    if (totals.left <= totals.right) {
      side = 'left';
    }
    totals[side] += groupHeight(collector) + GROUP_GAP;
    return side;
  });
  const height = Math.max(SERVER_HEIGHT, stackHeight(totals.left), stackHeight(totals.right));
  const next: Record<Side, number> = {
    left: (height - stackHeight(totals.left)) / 2,
    right: (height - stackHeight(totals.right)) / 2,
  };
  const groups: Group[] = collectors.map((collector, index) => {
    const side = sides[index];
    const top = next[side];
    next[side] += groupHeight(collector) + GROUP_GAP;
    return {
      collector,
      side,
      top: top + (groupHeight(collector) - NODE_HEIGHT) / 2,
      apps: collector.apps.map((app, row) => ({
        app,
        top: top + row * (NODE_HEIGHT + ROW_GAP),
      })),
    };
  });
  return { groups, height };
}

function columns(available: number): Columns {
  const spare = available - SERVER_WIDTH - NODE_COLUMNS * COLUMN_GAP;
  const nodeWidth = clamp(Math.floor(spare / NODE_COLUMNS), MIN_NODE_WIDTH, MAX_NODE_WIDTH);
  return {
    nodeWidth,
    width: NODE_COLUMNS * (nodeWidth + COLUMN_GAP) + SERVER_WIDTH,
    server: 2 * (nodeWidth + COLUMN_GAP),
  };
}

function collectorX(side: Side, { nodeWidth, server }: Columns) {
  switch (side) {
    case 'left':
      return nodeWidth + COLUMN_GAP;
    case 'right':
      return server + SERVER_WIDTH + COLUMN_GAP;
  }
}

function appX(side: Side, { nodeWidth, width }: Columns) {
  switch (side) {
    case 'left':
      return 0;
    case 'right':
      return width - nodeWidth;
  }
}

function innerEdge(side: Side, x: number, width: number) {
  switch (side) {
    case 'left':
      return x + width;
    case 'right':
      return x;
  }
}

function outerEdge(side: Side, x: number, width: number) {
  switch (side) {
    case 'left':
      return x;
    case 'right':
      return x + width;
  }
}

function serverEdge(side: Side, { server }: Columns) {
  return outerEdge(side, server, SERVER_WIDTH);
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

function box(left: number, top: number, width: number, height: number) {
  return {
    '--left': `${left}px`,
    '--top': `${top}px`,
    '--width': `${width}px`,
    '--height': `${height}px`,
  } as CSSProperties;
}

function useTick() {
  const [, setTick] = useState(0);
  useEffect(() => {
    const timer = window.setInterval(() => setTick((tick) => tick + 1), TICK_MILLIS);
    return () => window.clearInterval(timer);
  }, []);
}

function useWidth(ref: RefObject<HTMLElement | null>) {
  const [width, setWidth] = useState(0);
  useLayoutEffect(() => {
    const element = ref.current;
    if (!element) {
      return undefined;
    }
    setWidth(element.clientWidth);
    const observer = new ResizeObserver(() => setWidth(element.clientWidth));
    observer.observe(element);
    return () => observer.disconnect();
  }, [ref]);
  return width;
}

type TopologyProps = {
  collectors?: CollectorState[];
  failed: boolean;
  open: boolean;
  onToggle: (open: boolean) => void;
};

function summaryOf(collectors: CollectorState[]) {
  const collectorText = t('topology.collectorSummary', {
    online: countOnline(collectors),
    total: collectors.length,
  });
  const { notConnected, problemApps } = findProblems(collectors);
  if (problemApps > 0) {
    return `${collectorText} · ${t('topology.problemApps', { count: problemApps })}`;
  }
  if (notConnected > 0) {
    return `${collectorText} · ${t('problems.notConnected', { count: notConnected })}`;
  }
  const apps = collectors.flatMap((collector) => collector.apps).length;
  return `${collectorText} · ${t('topology.healthyApps', { count: apps })}`;
}

function toggleLabel(open: boolean) {
  if (open) {
    return t('topology.collapse');
  }
  return t('topology.expand');
}

export const TOPOLOGY_ID = 'topology';
const DIAGRAM_ID = 'topology-diagram';

export function Topology({ collectors, failed, open, onToggle }: TopologyProps) {
  useTick();
  const hasCollectors = collectors !== undefined && collectors.length > 0;
  return (
    <section id={TOPOLOGY_ID} className={styles.topology} aria-labelledby="topology-title">
      <div className={styles.head}>
        <h2 id="topology-title">{t('topology.title')}</h2>
        {hasCollectors && <span className={styles.summary}>{summaryOf(collectors)}</span>}
        {hasCollectors && (
          <Button
            variant="ghost"
            aria-expanded={open}
            aria-controls={DIAGRAM_ID}
            onClick={() => onToggle(!open)}
          >
            {toggleLabel(open)}
          </Button>
        )}
      </div>
      <Status failed={failed} loading={!collectors} empty={collectors?.length === 0}>
        {t('topology.empty')} <a href="/collectors/new">{t('collectors.add')}</a>
      </Status>
      <div id={DIAGRAM_ID}>{hasCollectors && open && <Diagram collectors={collectors} />}</div>
    </section>
  );
}

function Diagram({ collectors }: { collectors: CollectorState[] }) {
  const diagram = useRef<HTMLDivElement>(null);
  const available = useWidth(diagram);
  const cols = columns(available);
  const { groups, height } = layout(collectors);
  const middle = height / 2;
  return (
    <div ref={diagram} className={classes(available < MIN_DIAGRAM_WIDTH && styles.stacked)}>
      <Legend />
      <div className={styles.scroll}>
        <div className={styles.canvas} style={box(0, 0, cols.width, height)}>
          <svg
            className={styles.lines}
            width={cols.width}
            height={height}
            viewBox={`0 0 ${cols.width} ${height}`}
            aria-hidden="true"
          >
            {groups.map((group) => (
              <GroupLines
                key={group.collector.id}
                group={group}
                cols={cols}
                server={{ x: serverEdge(group.side, cols), y: middle }}
              />
            ))}
          </svg>
          <div
            className={styles.server}
            style={box(cols.server, (height - SERVER_HEIGHT) / 2, SERVER_WIDTH, SERVER_HEIGHT)}
          >
            {t('app.name')}
          </div>
          <ul className={classes(styles.list, styles.collectors)}>
            {groups.map((group) => (
              <CollectorNodes key={group.collector.id} group={group} cols={cols} />
            ))}
          </ul>
        </div>
      </div>
    </div>
  );
}

type GroupProps = { group: Group; cols: Columns };

function GroupLines({ group, cols, server }: GroupProps & { server: Point }) {
  const { side, top } = group;
  const x = collectorX(side, cols);
  const y = top + NODE_HEIGHT / 2;
  const collectorInner = { x: innerEdge(side, x, cols.nodeWidth), y };
  const collectorOuter = { x: outerEdge(side, x, cols.nodeWidth), y };
  const appEdge = innerEdge(side, appX(side, cols), cols.nodeWidth);
  return (
    <>
      <LinkLine link={collectorLink(group.collector)} from={collectorInner} to={server} />
      {group.apps.map(({ app, top: appTop }) => (
        <LinkLine
          key={app.name}
          link={appLink(app)}
          from={{ x: appEdge, y: appTop + NODE_HEIGHT / 2 }}
          to={collectorOuter}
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

function CollectorNodes({ group, cols }: GroupProps) {
  const { collector, side } = group;
  const link = collectorLink(collector);
  const left = appX(side, cols);
  return (
    <li>
      <a
        className={classes(styles.node, styles.collector, linkClass(link))}
        href={`/collectors/${collector.id}`}
        style={box(collectorX(side, cols), group.top, cols.nodeWidth, NODE_HEIGHT)}
      >
        <strong title={collector.name}>{collector.name}</strong>
        <NodeState link={link}>{t(collectorState(collector))}</NodeState>
        <span className={styles.detail} title={fullTime(collector.lastHeartbeatAt)}>
          {lastSignal(collector)}
        </span>
      </a>
      {group.apps.length > 0 && (
        <ul
          className={classes(styles.list, styles.apps)}
          aria-label={t('topology.appsOf', { name: collector.name })}
        >
          {group.apps.map(({ app, top }) => (
            <AppNode key={app.name} app={app} style={box(left, top, cols.nodeWidth, NODE_HEIGHT)} />
          ))}
        </ul>
      )}
    </li>
  );
}

function appTitle(app: AppState) {
  const formats = describeFormats(app);
  if (formats === '') {
    return app.name;
  }
  return `${app.name}
${formats}`;
}

function AppNode({ app, style }: { app: AppState; style: CSSProperties }) {
  const link = appLink(app);
  const state = appState(app);
  const format = describeLogFormat(app);
  return (
    <li className={classes(styles.node, linkClass(link))} style={style}>
      <strong title={appTitle(app)}>{app.name}</strong>
      <NodeState link={link} title={state}>
        {state}
      </NodeState>
      {format?.warning && (
        <span
          className={styles.formatWarning}
          title={`${format.text}
${lastLog(app)}`}
        >
          <span className={styles.mark} aria-hidden="true">
            !
          </span>
          {format.text}
        </span>
      )}
      {!format?.warning && (
        <span className={styles.detail} title={fullTime(app.lastLogAt)}>
          {lastLog(app)}
        </span>
      )}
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
