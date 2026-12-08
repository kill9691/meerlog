import { range, sum } from 'lodash-es';
import { type ReactNode, useState } from 'react';
import { useLogApps, useLogCounts } from '../../api/queries';
import type { LogCounts, Params } from '../../api/types';
import { Notice } from '../../components/feedback/Notice';
import { Status } from '../../components/feedback/Status';
import { IconButton } from '../../components/inputs/IconButton';
import { Select } from '../../components/inputs/Select';
import { t } from '../../i18n';
import styles from './DashboardPage.module.scss';
import { type Line, LogChart } from './LogChart';
import { Topology } from './Topology';

const MIN_SECONDS = 60;
const MAX_SECONDS = 3600;
const SHORT_SECONDS = 300;
const COLLECT_DELAY_MILLIS = 3000;
const SHORT_REFRESH_MILLIS = 2000;
const LONG_REFRESH_MILLIS = 5000;
const FIXED_REFRESH_MILLIS = 60 * 1000;
const LEVELS = [['ERROR'], ['WARN'], ['INFO'], ['DEBUG', 'TRACE']];
const ZOOM_OUT_PATH = 'M4 10.5a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0-13 0M15.1 15.1 20 20M7.5 10.5h6';
const ZOOM_IN_PATH = `${ZOOM_OUT_PATH}M10.5 7.5v6`;
const RESET_PATH = 'M4.6 4v5h5M4.6 9a8 8 0 1 1 .5 7';

type Zoom = { seconds: number; endMillis?: number };
type SectionProps = {
  title: string;
  data: LogCounts;
  app?: string;
  onSelect: (from: string, to: string) => void;
  children?: ReactNode;
};

function toTimes({ slotSeconds, firstSlot, lastSlot }: LogCounts) {
  return range(firstSlot, lastSlot + 1).map((slot) =>
    new Date(slot * slotSeconds * 1000).toISOString(),
  );
}

function toLines({ firstSlot, lastSlot, countsByAppAndLevel }: LogCounts, app?: string): Line[] {
  const apps = Object.keys(countsByAppAndLevel).filter((name) => app === undefined || name === app);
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
  return LONG_REFRESH_MILLIS;
}

function resize({ seconds, endMillis }: Zoom, ratio: number): Zoom {
  const resized = Math.round(Math.max(MIN_SECONDS, seconds * ratio));
  if (resized >= MAX_SECONDS) {
    return { seconds: MAX_SECONDS };
  }
  if (endMillis === undefined) {
    return { seconds: resized };
  }
  const resizedEnd = endMillis + (resized - seconds) * 500;
  const collectedUntil = Date.now() - COLLECT_DELAY_MILLIS;
  return { seconds: resized, endMillis: Math.min(resizedEnd, collectedUntil) };
}

function ChartSection({ title, data, app, onSelect, children }: SectionProps) {
  const lines = toLines(data, app);
  return (
    <section className={styles.chart}>
      <div className={styles.head}>
        <h2>{title}</h2>
        {children}
        <Notice element="span">
          {t('dashboard.summary', {
            count: sum(lines.flatMap(({ counts }) => counts)),
            seconds: data.slotSeconds,
          })}
        </Notice>
      </div>
      <LogChart
        times={toTimes(data)}
        lines={lines}
        slotSeconds={data.slotSeconds}
        onSelect={onSelect}
      />
    </section>
  );
}

export function DashboardPage() {
  const [zoom, setZoom] = useState<Zoom>({ seconds: MAX_SECONDS });
  const latest = useLogCounts(toParams(zoom), refreshMillis(zoom));
  const [shown, setShown] = useState<LogCounts>();
  const { data: apps = [] } = useLogApps();
  const [selected, setSelected] = useState<string>();
  const app = selected ?? apps[0];
  const isZoomed = zoom.seconds < MAX_SECONDS;
  const isFixed = zoom.endMillis !== undefined;

  if (latest.data && latest.data !== shown) {
    setShown(latest.data);
  }

  function select({ slotSeconds, lastSlot }: LogCounts, from: string, to: string) {
    const slotMillis = slotSeconds * 1000;
    const dataEnd = (lastSlot + 1) * slotMillis;
    const start = Date.parse(from);
    const end = Date.parse(to) + slotMillis;
    const seconds = Math.max(MIN_SECONDS, (end - start) / 1000);
    if (seconds < MAX_SECONDS) {
      setZoom({ seconds, endMillis: Math.min((start + end) / 2 + seconds * 500, dataEnd) });
    }
  }

  return (
    <>
      <h1>{t('nav.dashboard')}</h1>
      <Topology />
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
              onClick={() => setZoom(resize(zoom, 0.5))}
            />
            <IconButton
              label={t('dashboard.zoomOut')}
              path={ZOOM_OUT_PATH}
              disabled={!isZoomed}
              onClick={() => setZoom(resize(zoom, 2))}
            />
            <IconButton
              label={t('dashboard.reset')}
              path={RESET_PATH}
              disabled={!isZoomed}
              onClick={() => setZoom({ seconds: MAX_SECONDS })}
            />
            <Notice element="span">
              {isFixed && t('dashboard.fixed')}
              {!isFixed && t('dashboard.dragHint')}
            </Notice>
          </div>
          <ChartSection
            title={t('dashboard.allLogs')}
            data={shown}
            onSelect={(from, to) => select(shown, from, to)}
          />
          {app && (
            <ChartSection
              title={t('dashboard.logsByApp')}
              data={shown}
              app={app}
              onSelect={(from, to) => select(shown, from, to)}
            >
              <Select
                value={app}
                onChange={(event) => setSelected(event.target.value)}
                aria-label={t('dashboard.selectApp')}
              >
                {apps.map((name) => (
                  <option key={name}>{name}</option>
                ))}
              </Select>
            </ChartSection>
          )}
        </>
      )}
    </>
  );
}
