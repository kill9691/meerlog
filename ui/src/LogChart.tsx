import { type CSSProperties, type PointerEvent, useState } from 'react';
import { formatCount, formatTime } from './format';

const NICE_STEPS = [1, 2, 5, 10];

export type Line = { level: string; counts: number[] };

type Props = { times: string[]; lines: Line[] };

function tickStep(max: number) {
  const half = Math.max(1, Math.ceil(max / 2));
  const power = 10 ** Math.floor(Math.log10(half));
  return power * (NICE_STEPS.find((step) => step * power >= half) ?? 10);
}

export function sum(counts: number[]) {
  return counts.reduce((total, count) => total + count, 0);
}

export function LogChart({ times, lines }: Props) {
  const [hidden, setHidden] = useState<string[]>([]);
  const [hovered, setHovered] = useState<number>();
  const visible = lines.filter(({ level }) => !hidden.includes(level));
  const step = tickStep(Math.max(0, ...visible.flatMap(({ counts }) => counts)));
  const top = step * 2;
  const lastIndex = times.length - 1;

  function toggle(level: string) {
    if (hidden.includes(level)) {
      setHidden(hidden.filter((name) => name !== level));
    } else {
      setHidden([...hidden, level]);
    }
  }

  function findNearest(event: PointerEvent<HTMLDivElement>) {
    const { left, width } = event.currentTarget.getBoundingClientRect();
    const index = Math.round(((event.clientX - left) / width) * lastIndex);
    setHovered(Math.min(lastIndex, Math.max(0, index)));
  }

  return (
    <div className="chart-body">
      <div className="legend" role="group" aria-label="표시할 로그 등급">
        {lines.map(({ level, counts }) => (
          <button
            type="button"
            key={level}
            aria-pressed={!hidden.includes(level)}
            onClick={() => toggle(level)}
          >
            <span className={`line-key ${level}`} />
            {level} <strong>{formatCount(sum(counts))}</strong>
          </button>
        ))}
      </div>
      <div className="plot" onPointerMove={findNearest} onPointerLeave={() => setHovered(undefined)}>
        {[0, step, top].map((value) => (
          <div className="grid-line" key={value} style={{ bottom: `${(value / top) * 100}%` }}>
            <span>{formatCount(value)}</span>
          </div>
        ))}
        <svg viewBox={`0 0 ${lastIndex} ${top}`} preserveAspectRatio="none" aria-hidden="true">
          {visible.toReversed().map(({ level, counts }) => (
            <polyline
              key={level}
              className={level}
              points={counts.map((count, index) => `${index},${top - count}`).join(' ')}
            />
          ))}
        </svg>
        {hovered !== undefined && (
          <div
            className="crosshair"
            data-left={hovered > lastIndex / 2}
            style={{ left: `${(hovered / lastIndex) * 100}%` } as CSSProperties}
          >
            {visible.toReversed().map(({ level, counts }) => (
              <span
                key={level}
                className={`dot ${level}`}
                style={{ bottom: `${(counts[hovered] / top) * 100}%` }}
              />
            ))}
            <div className="tooltip">
              {formatTime(times[hovered])}
              {visible.map(({ level, counts }) => (
                <div key={level}>
                  <span className={`line-key ${level}`} />
                  <strong>{formatCount(counts[hovered])}</strong> {level}
                </div>
              ))}
            </div>
          </div>
        )}
      </div>
      <div className="chart-axis" aria-hidden="true">
        <span>10분 전</span>
        <span>5분 전</span>
        <span>지금</span>
      </div>
      <details>
        <summary>숫자로 보기</summary>
        <div>
          <table>
            <thead>
              <tr>
                <th>시각부터 5초</th>
                {lines.map(({ level }) => (
                  <th key={level}>{level}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {times
                .map((time, index) => (
                  <tr key={time}>
                    <td>{formatTime(time)}</td>
                    {lines.map(({ level, counts }) => (
                      <td key={level}>{formatCount(counts[index])}</td>
                    ))}
                  </tr>
                ))
                .toReversed()}
            </tbody>
          </table>
        </div>
      </details>
    </div>
  );
}
