import { useState } from 'react';
import { type Collector, useApi } from '../api';
import { t, tOrEmpty } from '../i18n';
import { IconButton, TRASH_PATH } from '../IconButton';
import { Status } from '../Status';
import { useCollectorDeletion } from '../useCollectorDeletion';

export function CollectorsPage() {
  const { data, failed } = useApi<Collector[]>('/api/collectors');
  const [deletedIds, setDeletedIds] = useState<number[]>([]);
  const { problem, confirmAndDelete } = useCollectorDeletion((id) =>
    setDeletedIds((previous) => [...previous, id]),
  );
  const collectors = data?.filter((collector) => !deletedIds.includes(collector.id));
  return (
    <>
      <div className="page-head">
        <h1>{t('nav.collectors')}</h1>
        <a className="button" href="/collectors/new">
          {t('collectors.add')}
        </a>
      </div>
      <Status failed={failed} loading={!collectors} empty={collectors?.length === 0}>
        {t('collectors.empty')}
      </Status>
      {problem && (
        <p className="notice error" role="alert">
          {tOrEmpty(problem)}
        </p>
      )}
      {collectors && collectors.length > 0 && (
        <ul className="collectors">
          {collectors.map((collector) => (
            <li key={collector.id}>
              <a href={`/collectors/${collector.id}`}>
                <strong>{collector.name}</strong>
                <span>{collector.apps.map((app) => app.name).join(', ')}</span>
              </a>
              <IconButton
                label={t('common.deleteNamed', { name: collector.name })}
                path={TRASH_PATH}
                onClick={() => confirmAndDelete(collector)}
              />
            </li>
          ))}
        </ul>
      )}
    </>
  );
}
