import { type ReactNode, useState } from 'react';
import { type LogCounts, useApi } from '../api';
import { formatCount } from '../format';
import { type Line, LogChart, sum } from '../LogChart';
import { Status } from '../Status';

const COUNTS_REFRESH_MILLIS = 2000;
const APPS_REFRESH_MILLIS = 60 * 1000;
const LEVELS = [['ERROR'], ['WARN'], ['INFO'], ['DEBUG', 'TRACE']];

type SectionProps = { title: string; data: LogCounts; app?: string; children?: ReactNode };

function toTimes({ slotSeconds, firstSlot, lastSlot }: LogCounts) {
  return Array.from({ length: lastSlot - firstSlot + 1 }, (_, index) =>
    new Date((firstSlot + index) * slotSeconds * 1000).toISOString(),
  );
}

function toLines({ firstSlot, lastSlot, counts }: LogCounts, app?: string): Line[] {
  return LEVELS.map((levels) => {
    const line: number[] = Array(lastSlot - firstSlot + 1).fill(0);
    for (const item of counts) {
      if (levels.includes(item.level) && (app === undefined || item.app === app)) {
        line[item.slot - firstSlot] += item.count;
      }
    }
    return { level: levels[0], counts: line };
  });
}

function ChartSection({ title, data, app, children }: SectionProps) {
  const lines = toLines(data, app);
  return (
    <section className="chart">
      <div className="chart-head">
        <h2>{title}</h2>
        {children}
        <span className="notice">
          최근 10분 {formatCount(sum(lines.flatMap(({ counts }) => counts)))}건 · 5초 단위
        </span>
      </div>
      <LogChart times={toTimes(data)} lines={lines} />
    </section>
  );
}

export function DashboardPage() {
  const { data, failed } = useApi<LogCounts>('/api/logs/counts', false, COUNTS_REFRESH_MILLIS);
  const { data: apps = [] } = useApi<string[]>('/api/logs/apps', false, APPS_REFRESH_MILLIS);
  const [selected, setSelected] = useState<string>();
  const app = selected ?? apps[0];

  return (
    <>
      <h1>현황</h1>
      <Status failed={failed} loading={!data} empty={false}>
        {null}
      </Status>
      {data && <ChartSection title="전체 로그" data={data} />}
      {data && app && (
        <ChartSection title="앱별 로그" data={data} app={app}>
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
  );
}
