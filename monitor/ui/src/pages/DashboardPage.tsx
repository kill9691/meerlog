import { type ReactNode, useState } from 'react';
import { type LogCounts, useApi } from '../api';
import { formatCount } from '../format';
import { type Line, LogChart, sum } from '../LogChart';
import { toSearch } from '../route';
import { Status } from '../Status';

const MIN_SECONDS = 60;
const MAX_SECONDS = 3600;
const SHORT_SECONDS = 300;
const COLLECT_DELAY_MILLIS = 3000;
const SHORT_REFRESH_MILLIS = 2000;
const LONG_REFRESH_MILLIS = 5000;
const FIXED_REFRESH_MILLIS = 60 * 1000;
const APPS_REFRESH_MILLIS = 60 * 1000;
const LEVELS = [['ERROR'], ['WARN'], ['INFO'], ['DEBUG', 'TRACE']];
const ZOOM_OUT_PATH = 'M4 10.5a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0-13 0M15.1 15.1 20 20M7.5 10.5h6';
const ZOOM_IN_PATH = `${ZOOM_OUT_PATH}M10.5 7.5v6`;
const RESET_PATH = 'M4.6 4v5h5M4.6 9a8 8 0 1 1 .5 7';

type Zoom = { seconds: number; endMillis?: number };
type IconButtonProps = { label: string; path: string; disabled: boolean; onClick: () => void };
type SectionProps = {
  title: string;
  data: LogCounts;
  app?: string;
  onSelect: (from: string, to: string) => void;
  children?: ReactNode;
};

function toTimes({ slotSeconds, firstSlot, lastSlot }: LogCounts) {
  return Array.from({ length: lastSlot - firstSlot + 1 }, (_, index) =>
    new Date((firstSlot + index) * slotSeconds * 1000).toISOString(),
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

function toUrl({ seconds, endMillis }: Zoom) {
  const to = endMillis && new Date(endMillis).toISOString();
  return `/api/logs/counts?${toSearch({ seconds: String(seconds), to: to || '' })}`;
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

function IconButton({ label, path, disabled, onClick }: IconButtonProps) {
  return (
    <button type="button" aria-label={label} title={label} disabled={disabled} onClick={onClick}>
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d={path} />
      </svg>
    </button>
  );
}

function ChartSection({ title, data, app, onSelect, children }: SectionProps) {
  const lines = toLines(data, app);
  return (
    <section className="chart">
      <div className="chart-head">
        <h2>{title}</h2>
        {children}
        <span className="notice">
          {formatCount(sum(lines.flatMap(({ counts }) => counts)))}건 · {data.slotSeconds}초 단위
        </span>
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
  const latest = useApi<LogCounts>(toUrl(zoom), false, refreshMillis(zoom));
  const [shown, setShown] = useState<LogCounts>();
  const { data: apps = [] } = useApi<string[]>('/api/logs/apps', false, APPS_REFRESH_MILLIS);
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
      <h1>현황</h1>
      <Status failed={latest.failed} loading={!shown} empty={false}>
        {null}
      </Status>
      {shown && (
        <>
          <div className="zoom">
            <IconButton
              label="확대"
              path={ZOOM_IN_PATH}
              disabled={zoom.seconds <= MIN_SECONDS}
              onClick={() => setZoom(resize(zoom, 0.5))}
            />
            <IconButton
              label="축소"
              path={ZOOM_OUT_PATH}
              disabled={!isZoomed}
              onClick={() => setZoom(resize(zoom, 2))}
            />
            <IconButton
              label="리셋"
              path={RESET_PATH}
              disabled={!isZoomed}
              onClick={() => setZoom({ seconds: MAX_SECONDS })}
            />
            <span className="notice">
              {isFixed && '고른 구간을 보고 있어 새 로그는 표시하지 않아요.'}
              {!isFixed && '그래프를 끌어서 구간을 고르면 확대돼요.'}
            </span>
          </div>
          <ChartSection
            title="전체 로그"
            data={shown}
            onSelect={(from, to) => select(shown, from, to)}
          />
          {app && (
            <ChartSection
              title="앱별 로그"
              data={shown}
              app={app}
              onSelect={(from, to) => select(shown, from, to)}
            >
              <select
                value={app}
                onChange={(event) => setSelected(event.target.value)}
                aria-label="앱 선택"
              >
                {apps.map((name) => (
                  <option key={name}>{name}</option>
                ))}
              </select>
            </ChartSection>
          )}
        </>
      )}
    </>
  );
}
