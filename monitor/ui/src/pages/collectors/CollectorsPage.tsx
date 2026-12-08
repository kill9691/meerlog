import { useState } from 'react';
import { useCollectors } from '../../api/queries';
import { Notice } from '../../components/feedback/Notice';
import { Status } from '../../components/feedback/Status';
import { ButtonLink } from '../../components/inputs/Button';
import { IconButton, TRASH_PATH } from '../../components/inputs/IconButton';
import { ActionRow, RowLink, RowList } from '../../components/table/RowList';
import { t, tOrEmpty } from '../../i18n';
import styles from './CollectorsPage.module.scss';
import { useCollectorDeletion } from './useCollectorDeletion';

export function CollectorsPage() {
  const { data, failed } = useCollectors();
  const [deletedIds, setDeletedIds] = useState<number[]>([]);
  const { problem, confirmAndDelete } = useCollectorDeletion((id) =>
    setDeletedIds((previous) => [...previous, id]),
  );
  const collectors = data?.filter((collector) => !deletedIds.includes(collector.id));
  return (
    <>
      <div className={styles.head}>
        <h1>{t('nav.collectors')}</h1>
        <ButtonLink href="/collectors/new">{t('collectors.add')}</ButtonLink>
      </div>
      <Status failed={failed} loading={!collectors} empty={collectors?.length === 0}>
        {t('collectors.empty')}
      </Status>
      {problem && <Notice tone="error">{tOrEmpty(problem)}</Notice>}
      {collectors && collectors.length > 0 && (
        <RowList>
          {collectors.map((collector) => (
            <ActionRow
              key={collector.id}
              action={
                <IconButton
                  label={t('common.deleteNamed', { name: collector.name })}
                  path={TRASH_PATH}
                  onClick={() => confirmAndDelete(collector)}
                />
              }
            >
              <RowLink className={styles.row} href={`/collectors/${collector.id}`}>
                <strong>{collector.name}</strong>
                <Notice element="span">{collector.apps.map((app) => app.name).join(', ')}</Notice>
              </RowLink>
            </ActionRow>
          ))}
        </RowList>
      )}
    </>
  );
}
