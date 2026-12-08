import { t } from '../../i18n';
import styles from './Brand.module.scss';

export function Brand({ href }: { href?: string }) {
  if (href) {
    return (
      <a className={styles.brand} href={href}>
        {t('app.name')}
      </a>
    );
  }
  return <p className={styles.brand}>{t('app.name')}</p>;
}
