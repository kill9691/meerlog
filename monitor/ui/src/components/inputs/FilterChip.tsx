import { t } from '../../i18n';
import styles from './FilterChip.module.scss';

type Props = { label: string; clearHref: string };

export function FilterChip({ label, clearHref }: Props) {
  return (
    <a className={styles.chip} href={clearHref}>
      {label} <span aria-label={t('filter.clear')}>×</span>
    </a>
  );
}
