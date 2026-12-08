import { clamp, sum, xor } from 'lodash-es';
import { memo, type PointerEvent, useState } from 'react';
import { classes } from '../../components/classes';
import { formatClock, formatCount } from '../../format';
import { t, useLanguage } from '../../i18n';
import styles from './LogChart.module.scss';

const NICE_STEPS = [1, 2, 5, 10];
const MIN_DRAG_PIXELS = 5;

export type Line = { level: string; counts: number[] };

type TableProps = { times: string[]; lines: Line[]; slotSeconds: number };
type Props = TableProps & { onSelect: (from: string, to: string) => void };

function tickStep(max: number) {
  const half = Math.max(1, Math.ceil(max / 2));
  const power = 10 ** Math.floor(Math.log10(half));
  return power * (NICE_STEPS.find((step) => step * power >= half) ?? 10);
}

function levelClass(level: string) {
  switch (level) {
    case 'ERROR':
      return styles.error;
    case 'WARN':
      return styles.warn;
    case 'INFO':
      return styles.info;
    default:
      return styles.debug;
  }
}

function isDragged(startX: number, currentX: number) {
  return Math.abs(currentX - startX) >= MIN_DRAG_PIXELS;
}

export function LogChart({ times, lines, slotSeconds, onSelect }: Props) {
  const [hidden, setHidden] = useState<string[]>([]);
  const [hovered, setHovered] = useState<number>();
  const [dragStart, setDragStart] = useState<{ time: string; x: number }>();
  const [pointerX, setPointerX] = useState(0);
  const visible = lines.filter(({ level }) => !hidden.includes(level));
  const step = tickStep(Math.max(0, ...visible.flatMap(({ counts }) => counts)));
  const top = step * 2;
  const lastIndex = times.length - 1;
  const dragIndex =
    dragStart !== undefined &&
    Math.max(
      0,
      times.findLastIndex((time) => time <= dragStart.time),
    );
  const isSelecting = dragStart !== undefined && isDragged(dragStart.x, pointerX);

  function toggle(level: string) {
    setHidden(xor(hidden, [level]));
  }

  function findNearest(event: PointerEvent<HTMLDivElement>) {
    const { left, width } = event.currentTarget.getBoundingClientRect();
    const index = Math.round(((event.clientX - left) / width) * lastIndex);
    return clamp(index, 0, lastIndex);
  }

  function startDrag(event: PointerEvent<HTMLDivElement>) {
    event.currentTarget.setPointerCapture(event.pointerId);
    setDragStart({ time: times[findNearest(event)], x: event.clientX });
    setPointerX(event.clientX);
  }

  function movePointer(event: PointerEvent<HTMLDivElement>) {
    setHovered(findNearest(event));
    setPointerX(event.clientX);
  }

  function endDrag(event: PointerEvent<HTMLDivElement>) {
    const index = findNearest(event);
    const moved = dragStart !== undefined && isDragged(dragStart.x, event.clientX);
    if (moved && dragIndex !== false && dragIndex !== index) {
      onSelect(times[Math.min(dragIndex, index)], times[Math.max(dragIndex, index)]);
    }
    setDragStart(undefined);
  }

  return (
    <div className={styles.body}>
      <div className={styles.legend} role="group" aria-label={t('chart.levels')}>
        {lines.map(({ level, counts }) => (
          <button
            type="button"
            className={classes(styles.legendItem, levelClass(level))}
            key={level}
            aria-pressed={!hidden.includes(level)}
            onClick={() => toggle(level)}
          >
            <span className={styles.lineKey} />
            {level} <strong>{formatCount(sum(counts))}</strong>
          </button>
        ))}
      </div>
      <div
        className={styles.plot}
        onPointerDown={startDrag}
        onPointerMove={movePointer}
        onPointerUp={endDrag}
        onPointerCancel={() => setDragStart(undefined)}
        onPointerLeave={() => setHovered(undefined)}
      >
        {[0, step, top].map((value) => (
          <div
            className={styles.gridLine}
            key={value}
            style={{ bottom: `${(value / top) * 100}%` }}
          >
            <span>{formatCount(value)}</span>
          </div>
        ))}
        <svg viewBox={`0 0 ${lastIndex} ${top}`} preserveAspectRatio="none" aria-hidden="true">
          {visible.toReversed().map(({ level, counts }) => (
            <polyline
              key={level}
              className={levelClass(level)}
              points={counts.map((count, index) => `${index},${top - count}`).join(' ')}
            />
          ))}
        </svg>
        {isSelecting && dragIndex !== false && hovered !== undefined && (
          <div
            className={styles.selection}
            style={{
              left: `${(Math.min(dragIndex, hovered) / lastIndex) * 100}%`,
              width: `${(Math.abs(dragIndex - hovered) / lastIndex) * 100}%`,
            }}
          />
        )}
        {hovered !== undefined && times[hovered] && (
          <div
            className={styles.crosshair}
            data-left={hovered > lastIndex / 2}
            style={{ left: `${(hovered / lastIndex) * 100}%` }}
          >
            {visible.toReversed().map(({ level, counts }) => (
              <span
                key={level}
                className={classes(styles.dot, levelClass(level))}
                style={{ bottom: `${(counts[hovered] / top) * 100}%` }}
              />
            ))}
            <div className={styles.tooltip}>
              {formatClock(times[hovered])}
              {visible.map(({ level, counts }) => (
                <div key={level} className={levelClass(level)}>
                  <span className={styles.lineKey} />
                  <strong>{formatCount(counts[hovered])}</strong> {level}
                </div>
              ))}
            </div>
          </div>
        )}
      </div>
      <div className={styles.axis} aria-hidden="true">
        <span>{formatClock(times[0])}</span>
        <span>{formatClock(times[Math.round(lastIndex / 2)])}</span>
        <span>{formatClock(times[lastIndex])}</span>
      </div>
      <CountTable times={times} lines={lines} slotSeconds={slotSeconds} />
    </div>
  );
}

const CountTable = memo(function CountTable({ times, lines, slotSeconds }: TableProps) {
  const [open, setOpen] = useState(false);
  useLanguage();
  return (
    <details className={styles.table} onToggle={(event) => setOpen(event.currentTarget.open)}>
      <summary>{t('chart.showTable')}</summary>
      {open && (
        <div className={styles.tableScroll}>
          <table>
            <thead>
              <tr>
                <th>{t('chart.tableTime', { seconds: slotSeconds })}</th>
                {lines.map(({ level }) => (
                  <th key={level}>{level}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {times
                .map((time, index) => (
                  <tr key={time}>
                    <td>{formatClock(time)}</td>
                    {lines.map(({ level, counts }) => (
                      <td key={level}>{formatCount(counts[index])}</td>
                    ))}
                  </tr>
                ))
                .toReversed()}
            </tbody>
          </table>
        </div>
      )}
    </details>
  );
});
