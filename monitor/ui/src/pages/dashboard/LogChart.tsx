import { clamp, sum, xor } from 'lodash-es';
import { memo, type PointerEvent, type ReactNode, useEffect, useRef, useState } from 'react';
import { classes } from '../../components/classes';
import { formatClock, formatCount, formatTime } from '../../format';
import { t, useLanguage } from '../../i18n';
import styles from './LogChart.module.scss';
import { readHiddenLevels, storeHiddenLevels } from './levelPreference';
import type { RangeLink } from './logLinks';
import { slotUnit } from './slotUnit';

const NICE_STEPS = [1, 2, 5, 10];
const MIN_DRAG_PIXELS = 5;
const SECOND_MILLIS = 1000;
const DEBUG_LEVEL = 'DEBUG';
const MINUTE_SECONDS = 60;

export type Line = { level: string; counts: number[] };

type TableProps = { times: string[]; lines: Line[]; slotSeconds: number };
type Props = TableProps & {
  rangeKey: string;
  onSelect: (from: string, to: string) => void;
  linkOf: RangeLink;
};
type SlotProps = {
  index: number;
  lastIndex: number;
  top: number;
  lines: Line[];
  children: ReactNode;
};
type PinnedProps = {
  time: string;
  index: number;
  lines: Line[];
  slotSeconds: number;
  linkOf: RangeLink;
};

function formatSlotTime(time: string, slotSeconds: number) {
  if (slotSeconds < MINUTE_SECONDS) {
    return formatClock(time);
  }
  return formatTime(time);
}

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

function stopPointer(event: PointerEvent<HTMLElement>) {
  event.stopPropagation();
}

function usePinned() {
  const plot = useRef<HTMLDivElement>(null);
  const [pinned, setPinned] = useState<string>();
  const isPinned = pinned !== undefined;

  useEffect(() => {
    if (!isPinned) {
      return undefined;
    }
    const unpinOutside = (event: globalThis.PointerEvent) => {
      if (event.target instanceof Node && !plot.current?.contains(event.target)) {
        setPinned(undefined);
      }
    };
    const unpinOnEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setPinned(undefined);
      }
    };
    document.addEventListener('pointerdown', unpinOutside);
    document.addEventListener('keydown', unpinOnEscape);
    return () => {
      document.removeEventListener('pointerdown', unpinOutside);
      document.removeEventListener('keydown', unpinOnEscape);
    };
  }, [isPinned]);

  return { plot, pinned, setPinned };
}

export function LogChart({ times, lines, slotSeconds, rangeKey, onSelect, linkOf }: Props) {
  const [hidden, setHidden] = useState<string[]>(readHiddenLevels);
  const [hovered, setHovered] = useState<number>();
  const [dragStart, setDragStart] = useState<{ time: string; x: number }>();
  const [pointerX, setPointerX] = useState(0);
  const { plot, pinned, setPinned } = usePinned();
  const [pinnedRangeKey, setPinnedRangeKey] = useState(rangeKey);
  const visible = lines.filter(({ level }) => !hidden.includes(level));
  const step = tickStep(Math.max(0, ...visible.flatMap(({ counts }) => counts)));
  const top = step * 2;
  const lastIndex = times.length - 1;
  const pinnedIndex = times.findIndex((time) => time === pinned);
  if (pinnedRangeKey !== rangeKey) {
    setPinnedRangeKey(rangeKey);
    setPinned(undefined);
  } else if (pinned !== undefined && pinnedIndex < 0) {
    setPinned(undefined);
  }
  const dragIndex =
    dragStart !== undefined &&
    Math.max(
      0,
      times.findLastIndex((time) => time <= dragStart.time),
    );
  const isSelecting = dragStart !== undefined && isDragged(dragStart.x, pointerX);

  function toggle(level: string) {
    const next = xor(hidden, [level]);
    setHidden(next);
    storeHiddenLevels(next);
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

  function togglePin(time: string) {
    if (pinned === time) {
      setPinned(undefined);
    } else {
      setPinned(time);
    }
  }

  function endDrag(event: PointerEvent<HTMLDivElement>) {
    if (dragStart === undefined) {
      return;
    }
    const index = findNearest(event);
    if (!isDragged(dragStart.x, event.clientX)) {
      togglePin(times[index]);
    } else if (dragIndex !== false && dragIndex !== index) {
      setPinned(undefined);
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
        ref={plot}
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
        {pinned !== undefined && pinnedIndex >= 0 && (
          <Slot index={pinnedIndex} lastIndex={lastIndex} top={top} lines={visible}>
            <PinnedTooltip
              time={pinned}
              index={pinnedIndex}
              lines={visible}
              slotSeconds={slotSeconds}
              linkOf={linkOf}
            />
          </Slot>
        )}
        {pinnedIndex < 0 && hovered !== undefined && times[hovered] && (
          <Slot index={hovered} lastIndex={lastIndex} top={top} lines={visible}>
            <div className={styles.tooltip}>
              {formatSlotTime(times[hovered], slotSeconds)}
              {visible.map(({ level, counts }) => (
                <div key={level} className={levelClass(level)}>
                  <span className={styles.lineKey} />
                  <strong>{formatCount(counts[hovered])}</strong> {level}
                </div>
              ))}
            </div>
          </Slot>
        )}
      </div>
      <div className={styles.axis} aria-hidden="true">
        <span>{formatSlotTime(times[0], slotSeconds)}</span>
        <span>{formatSlotTime(times[Math.round(lastIndex / 2)], slotSeconds)}</span>
        <span>{formatSlotTime(times[lastIndex], slotSeconds)}</span>
      </div>
      <CountTable times={times} lines={lines} slotSeconds={slotSeconds} />
    </div>
  );
}

function Slot({ index, lastIndex, top, lines, children }: SlotProps) {
  return (
    <div
      className={styles.crosshair}
      data-left={index > lastIndex / 2}
      style={{ left: `${(index / lastIndex) * 100}%` }}
    >
      {lines.toReversed().map(({ level, counts }) => (
        <span
          key={level}
          className={classes(styles.dot, levelClass(level))}
          style={{ bottom: `${(counts[index] / top) * 100}%` }}
        />
      ))}
      {children}
    </div>
  );
}

function PinnedTooltip({ time, index, lines, slotSeconds, linkOf }: PinnedProps) {
  const from = Date.parse(time);
  const to = from + slotSeconds * SECOND_MILLIS;
  const last = new Date(to - SECOND_MILLIS).toISOString();
  return (
    <div
      className={classes(styles.tooltip, styles.pinned)}
      onPointerDown={stopPointer}
      onPointerUp={stopPointer}
    >
      {t('chart.range', {
        from: formatSlotTime(time, slotSeconds),
        to: formatSlotTime(last, slotSeconds),
      })}
      {lines.map(({ level, counts }) => (
        <a key={level} className={levelClass(level)} href={linkOf(from, to, level)}>
          <span className={styles.lineKey} />
          <strong>{formatCount(counts[index])}</strong> {level}
          {level === DEBUG_LEVEL && <span className={styles.note}>{t('chart.traceExcluded')}</span>}
        </a>
      ))}
      <a href={linkOf(from, to)}>{t('chart.allLevels')}</a>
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
                <th>{t('chart.tableTime', { unit: slotUnit(slotSeconds) })}</th>
                {lines.map(({ level }) => (
                  <th key={level}>{level}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {times
                .map((time, index) => (
                  <tr key={time}>
                    <td>{formatSlotTime(time, slotSeconds)}</td>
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
