import styles from './IconButton.module.scss';

export const TRASH_PATH = 'M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v5M14 11v5';

type Props = { label: string; path: string; disabled?: boolean; onClick: () => void };

export function IconButton({ label, path, disabled, onClick }: Props) {
  return (
    <button
      type="button"
      className={styles.iconButton}
      aria-label={label}
      title={label}
      disabled={disabled}
      onClick={onClick}
    >
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d={path} />
      </svg>
    </button>
  );
}
