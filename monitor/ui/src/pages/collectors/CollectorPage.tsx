import { useState } from 'react';
import { useCreateCollector, useUpdateCollector } from '../../api/mutations';
import { useCollector, useCollectorStates } from '../../api/queries';
import type { CollectorDetail, CollectorValues } from '../../api/types';
import { Hint } from '../../components/feedback/Hint';
import { Notice } from '../../components/feedback/Notice';
import { Status } from '../../components/feedback/Status';
import { Button } from '../../components/inputs/Button';
import { BackLink } from '../../components/navigation/BackLink';
import { t, tOrEmpty } from '../../i18n';
import { navigate } from '../../route';
import { CollectorForm, newCollectorValues } from './CollectorForm';
import { InstallGuide } from './InstallGuide';
import { useCollectorDeletion } from './useCollectorDeletion';

const NEW_ID = 'new';
const NOT_FOUND = 404;

export function CollectorPage({ id }: { id: string }) {
  return (
    <>
      <BackLink href="/collectors">{t('collectors.back')}</BackLink>
      {id === NEW_ID && <NewCollector />}
      {id !== NEW_ID && <SavedCollector id={id} />}
    </>
  );
}

function NewCollector() {
  const createCollector = useCreateCollector();

  async function create(values: CollectorValues) {
    const created = await createCollector(values);
    navigate(`/collectors/${created.id}`);
  }

  return (
    <>
      <h1>{t('collectors.add')}</h1>
      <Hint>{t('collectors.addHint')}</Hint>
      <CollectorForm initialValues={newCollectorValues()} onSave={create} />
    </>
  );
}

function SavedCollector({ id }: { id: string }) {
  const { data: collector, failed, status } = useCollector(id);
  if (status === NOT_FOUND) {
    return <Notice>{t('collectors.notFound')}</Notice>;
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
  const updateCollector = useUpdateCollector(collector.id);
  const { data: states } = useCollectorStates();
  const appStates = states?.find((state) => state.id === collector.id)?.apps;

  async function update(values: CollectorValues) {
    await updateCollector(values);
    setSaved({ ...collector, ...values });
  }

  return (
    <>
      <h1>{saved.name}</h1>
      <CollectorForm initialValues={collector} onSave={update} appStates={appStates}>
        <Button variant="danger" onClick={() => confirmAndDelete(saved)}>
          {t('collectors.delete')}
        </Button>
        <span role="alert">{tOrEmpty(problem)}</span>
      </CollectorForm>
      <InstallGuide collector={saved} />
    </>
  );
}
