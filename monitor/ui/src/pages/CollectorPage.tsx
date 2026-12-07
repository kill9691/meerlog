import { useState } from 'react';
import {
  type CollectorDetail,
  type CollectorValues,
  createCollector,
  updateCollector,
  useApi,
} from '../api';
import { CollectorForm, newCollectorValues } from '../CollectorForm';
import { t, tOrEmpty } from '../i18n';
import { InstallGuide } from '../InstallGuide';
import { navigate } from '../route';
import { Status } from '../Status';
import { useCollectorDeletion } from '../useCollectorDeletion';

const NEW_ID = 'new';
const NOT_FOUND = 404;

export function CollectorPage({ id }: { id: string }) {
  return (
    <>
      <p className="back">
        <a href="/collectors">{t('collectors.back')}</a>
      </p>
      {id === NEW_ID && <NewCollector />}
      {id !== NEW_ID && <SavedCollector id={id} />}
    </>
  );
}

function NewCollector() {
  async function create(values: CollectorValues) {
    const created = await createCollector(values);
    navigate(`/collectors/${created.id}`);
  }

  return (
    <>
      <h1>{t('collectors.add')}</h1>
      <p className="hint">{t('collectors.addHint')}</p>
      <CollectorForm initialValues={newCollectorValues()} onSave={create} />
    </>
  );
}

function SavedCollector({ id }: { id: string }) {
  const [loaded, setLoaded] = useState(false);
  const {
    data: collector,
    failed,
    status,
  } = useApi<CollectorDetail>(`/api/collectors/${id}`, loaded);
  if (collector && !loaded) {
    setLoaded(true);
  }
  if (status === NOT_FOUND) {
    return <p className="notice">{t('collectors.notFound')}</p>;
  }
  return (
    <>
      <Status failed={failed} loading={!collector} empty={false}>
        {null}
      </Status>
      {collector && <CollectorEditor collector={collector} />}
    </>
  );
}

function CollectorEditor({ collector }: { collector: CollectorDetail }) {
  const [saved, setSaved] = useState(collector);
  const { problem, confirmAndDelete } = useCollectorDeletion(() => navigate('/collectors'));

  async function update(values: CollectorValues) {
    await updateCollector(collector.id, values);
    setSaved({ ...collector, ...values });
  }

  return (
    <>
      <h1>{saved.name}</h1>
      <CollectorForm initialValues={collector} onSave={update}>
        <button type="button" className="plain danger" onClick={() => confirmAndDelete(saved)}>
          {t('collectors.delete')}
        </button>
        <span role="alert">{tOrEmpty(problem)}</span>
      </CollectorForm>
      <InstallGuide collector={saved} />
    </>
  );
}
