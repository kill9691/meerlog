import { orderBy, range, sum } from 'lodash-es';
import { useMemo, useState } from 'react';
import { useCollectorStates, useLogCounts } from '../../api/queries';
import type { LogCounts, Params } from '../../api/types';
import { Badge } from '../../components/dataDisplay/Badge';
import { Notice } from '../../components/feedback/Notice';
import { Status } from '../../components/feedback/Status';
import { ButtonLink } from '../../components/inputs/Button';
import { type Chip, ChipGroup } from '../../components/inputs/ChipGroup';
import { IconButton } from '../../components/inputs/IconButton';
import { formatCount } from '../../format';
import { t } from '../../i18n';
import type { MessageKey } from '../../messages/types';
import { type Query, replaceUrl, toSearch } from '../../route';
import styles from './DashboardPage.module.scss';
import { type Line, LogChart } from './LogChart';
import { logsRangeLink, type RangeLink } from './logLinks';
import { slotUnit } from './slotUnit';
import { SummaryCards } from './SummaryCards';
import { TOPOLOGY_ID, Topology } from './Topology';
import { hasProblem } from './topologyProblems';
import { TrendingIssues } from './TrendingIssues';

const MIN_SECONDS = 60;
const HOUR_SECONDS = 3600;
const DAY_SECONDS = 24 * HOUR_SECONDS;
const SHORT_SECONDS = 300;
const COLLECT_DELAY_MILLIS = 3000;
const SHORT_REFRESH_MILLIS = 2000;
const LONG_REFRESH_MILLIS = 5000;
const DAY_REFRESH_MILLIS = 30 * 1000;
const WEEK_REFRESH_MILLIS = 60 * 1000;
const FIXED_REFRESH_MILLIS = 60 * 1000;
const SECOND_MILLIS = 1000;
const ALL_APPS = '';
const LEVELS = [['ERROR'], ['WARN'], ['INFO'], ['DEBUG', 'TRACE']];
const ZOOM_OUT_PATH = 'M4 10.5a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0-13 0M15.1 15.1 20 20M7.5 10.5h6';
const ZOOM_IN_PATH = `${ZOOM_OUT_PATH}M10.5 7.5v6`;
const RESET_PATH = 'M4.6 4v5h5M4.6 9a8 8 0 1 1 .5 7';

type Period = { value: string; seconds: number; label: MessageKey };
type Zoom = { seconds: number; endMillis?: number };
type TrendProps = {
  periods: Period[];
  period: Period;
  app: string;
  onChange: (query: Query) => void;
};

const PERIODS: Period[] = [
  { value: '1h', seconds: HOUR_SECONDS, label: 'dashboard.period.1h' },
  { value: '24h', seconds: DAY_SECONDS, label: 'dashboard.period.24h' },
  { value: '7d', seconds: 7 * DAY_SECONDS, label: 'dashboard.period.7d' },
];
const DEFAULT_PERIOD = PERIODS[0];

function findPeriod(value: string | undefined) {
  return PERIODS.find((period) => period.value === value) ?? DEFAULT_PERIOD;
}

function toTimes({ slotSeconds, firstSlot, lastSlot }: LogCounts) {
  return range(firstSlot, lastSlot + 1).map((slot) =>
    new Date(slot * slotSeconds * SECOND_MILLIS).toISOString(),
  );
}

function toLines({ firstSlot, lastSlot, countsByAppAndLevel }: LogCounts, app: string): Line[] {
  const apps = Object.keys(countsByAppAndLevel).filter((name) => app === ALL_APPS || name === app);
  return LEVELS.map((levels) => {
    const total: number[] = Array(lastSlot - firstSlot + 1).fill(0);
    for (const name of apps) {
      for (const level of levels) {
        countsByAppAndLevel[name][level]?.forEach((count, index) => {
          total[index] += count;
        });
      }
    }
    return { level: levels[0], counts: total };
  });
}

function errorBadge(count: number) {
  if (count > 0) {
    return <Badge tone="error">{formatCount(count)}</Badge>;
  }
  return <Badge>{formatCount(count)}</Badge>;
}

function appChips({ countsByAppAndLevel }: LogCounts, selected: string): Chip[] {
  const errors = Object.entries(countsByAppAndLevel).map(([name, levels]) => ({
    name,
    count: sum(levels.ERROR ?? []),
  }));
  if (selected !== ALL_APPS && !Object.hasOwn(countsByAppAndLevel, selected)) {
    errors.push({ name: selected, count: 0 });
  }
  const sorted = orderBy(errors, ['count', 'name'], ['desc', 'asc']);
  return [
    {
      value: ALL_APPS,
      label: t('dashboard.allApps'),
      extra: errorBadge(sum(errors.map(({ count }) => count))),
    },
    ...sorted.map(({ name, count }) => ({ value: name, label: name, extra: errorBadge(count) })),
  ];
}

function toParams({ seconds, endMillis }: Zoom): Params {
  if (endMillis === undefined) {
    return { seconds: String(seconds) };
  }
  return { seconds: String(seconds), to: new Date(endMillis).toISOString() };
}

function refreshMillis({ seconds, endMillis }: Zoom) {
  if (endMillis !== undefined) {
    return FIXED_REFRESH_MILLIS;
  }
  if (seconds <= SHORT_SECONDS) {
    return SHORT_REFRESH_MILLIS;
  }
  if (seconds <= HOUR_SECONDS) {
    return LONG_REFRESH_MILLIS;
  }
  if (seconds <= DAY_SECONDS) {
    return DAY_REFRESH_MILLIS;
  }
  return WEEK_REFRESH_MILLIS;
}

function resize({ seconds, endMillis }: Zoom, ratio: number, maxSeconds: number): Zoom {
  const resized = Math.round(Math.max(MIN_SECONDS, seconds * ratio));
  if (resized >= maxSeconds) {
    return { seconds: maxSeconds };
  }
  if (endMillis === undefined) {
    return { seconds: resized };
  }
  const resizedEnd = endMillis + (resized - seconds) * 500;
  const collectedUntil = Date.now() - COLLECT_DELAY_MILLIS;
  return { seconds: resized, endMillis: Math.min(resizedEnd, collectedUntil) };
}

function shownRange({ slotSeconds, firstSlot, lastSlot }: LogCounts) {
  const slotMillis = slotSeconds * SECOND_MILLIS;
  return { from: firstSlot * slotMillis, to: (lastSlot + 1) * slotMillis };
}

function useTopologyOpen(problem: boolean) {
  const [choice, setChoice] = useState<boolean>();
  const [hadProblem, setHadProblem] = useState(problem);
  if (problem !== hadProblem) {
    setHadProblem(problem);
    if (problem) {
      setChoice(undefined);
    }
  }
  return { open: choice ?? problem, setOpen: setChoice };
}

export function DashboardPage({ query }: { query: Query }) {
  const { data: collectors, failed } = useCollectorStates();
  const { open, setOpen } = useTopologyOpen(collectors !== undefined && hasProblem(collectors));
  const period = findPeriod(query.period);
  const app = query.app ?? ALL_APPS;

  function showProblems() {
    setOpen(true);
    document.getElementById(TOPOLOGY_ID)?.scrollIntoView({ block: 'start' });
  }

  function changeQuery(next: Query) {
    const merged = { period: period.value, app, ...next };
    if (merged.period === DEFAULT_PERIOD.value) {
      merged.period = '';
    }
    const search = toSearch(merged);
    replaceUrl(['/dashboard', search].filter(Boolean).join('?'));
  }

  return (
    <>
      <h1>{t('nav.dashboard')}</h1>
      <SummaryCards collectors={collectors} onShowProblems={showProblems} />
      <Topology collectors={collectors} failed={failed} open={open} onToggle={setOpen} />
      <TrendingIssues />
      <LogTrend
        key={period.value}
        periods={PERIODS}
        period={period}
        app={app}
        onChange={changeQuery}
      />
    </>
  );
}

function LogTrend({ periods, period, app, onChange }: TrendProps) {
  const maxSeconds = period.seconds;
  const [zoom, setZoom] = useState<Zoom>({ seconds: maxSeconds });
  const latest = useLogCounts(toParams(zoom), refreshMillis(zoom));
  const [shown, setShown] = useState<LogCounts>();
  const isZoomed = zoom.seconds < maxSeconds;
  const isFixed = zoom.endMillis !== undefined;
  const linkOf = logsRangeLink(app);

  if (latest.data && latest.data !== shown) {
    setShown(latest.data);
  }

  function select({ slotSeconds, lastSlot }: LogCounts, from: string, to: string) {
    const slotMillis = slotSeconds * SECOND_MILLIS;
    const dataEnd = (lastSlot + 1) * slotMillis;
    const start = Date.parse(from);
    const end = Date.parse(to) + slotMillis;
    const seconds = Math.max(MIN_SECONDS, (end - start) / SECOND_MILLIS);
    if (seconds < maxSeconds) {
      setZoom({ seconds, endMillis: Math.min((start + end) / 2 + seconds * 500, dataEnd) });
    }
  }

  return (
    <section className={styles.chart} aria-labelledby="trend-title">
      <div className={styles.head}>
        <h2 id="trend-title">{t('dashboard.trend')}</h2>
        <ChipGroup
          label={t('dashboard.period')}
          chips={periods.map(({ value, label }) => ({ value, label: t(label) }))}
          value={period.value}
          onChange={(value) => onChange({ period: value })}
        />
      </div>
      <Status failed={latest.failed} loading={!shown} empty={false}>
        {null}
      </Status>
      {shown && (
        <>
          <div className={styles.zoom}>
            <IconButton
              label={t('dashboard.zoomIn')}
              path={ZOOM_IN_PATH}
              disabled={zoom.seconds <= MIN_SECONDS}
              onClick={() => setZoom(resize(zoom, 0.5, maxSeconds))}
            />
            <IconButton
              label={t('dashboard.zoomOut')}
              path={ZOOM_OUT_PATH}
              disabled={!isZoomed}
              onClick={() => setZoom(resize(zoom, 2, maxSeconds))}
            />
            <IconButton
              label={t('dashboard.reset')}
              path={RESET_PATH}
              disabled={!isZoomed}
              onClick={() => setZoom({ seconds: maxSeconds })}
            />
            {isFixed && (
              <ButtonLink
                variant="outlined"
                href={linkOf(shownRange(shown).from, shownRange(shown).to)}
              >
                {t('dashboard.viewRangeLogs')}
              </ButtonLink>
            )}
            <Notice element="span">
              {isFixed && t('dashboard.fixed')}
              {!isFixed && t('dashboard.dragHint')}
            </Notice>
          </div>
          <div className={styles.apps}>
            <ChipGroup
              label={t('dashboard.apps')}
              chips={appChips(shown, app)}
              value={app}
              onChange={(value) => onChange({ app: value })}
            />
          </div>
          <TrendChart
            data={shown}
            app={app}
            rangeKey={`${zoom.seconds}:${zoom.endMillis}`}
            linkOf={linkOf}
            onSelect={select}
          />
        </>
      )}
    </section>
  );
}

type ChartProps = {
  data: LogCounts;
  app: string;
  rangeKey: string;
  linkOf: RangeLink;
  onSelect: (data: LogCounts, from: string, to: string) => void;
};

function TrendChart({ data, app, rangeKey, linkOf, onSelect }: ChartProps) {
  const times = useMemo(() => toTimes(data), [data]);
  const lines = useMemo(() => toLines(data, app), [data, app]);
  return (
    <>
      <div className={styles.summary}>
        <Notice element="span">
          {t('dashboard.summary', {
            count: sum(lines.flatMap(({ counts }) => counts)),
            unit: slotUnit(data.slotSeconds),
          })}
        </Notice>
      </div>
      <LogChart
        times={times}
        lines={lines}
        rangeKey={rangeKey}
        slotSeconds={data.slotSeconds}
        linkOf={linkOf}
        onSelect={(from, to) => onSelect(data, from, to)}
      />
    </>
  );
}
