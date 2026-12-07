import { type FormEvent, useState } from 'react';
import { AccountForm, type FieldProps } from '../AccountForm';
import { changePassword, type Problem, saveSettings, type Settings, useApi } from '../api';
import { t } from '../i18n';
import { Status } from '../Status';
import { Tokens } from '../Tokens';

const MAX_DAYS = 3650;
const PASSWORD_FIELDS: FieldProps[] = [
  { name: 'currentPassword', label: 'account.currentPassword', autoComplete: 'current-password' },
  { name: 'newPassword', label: 'account.newPassword', autoComplete: 'new-password' },
  {
    name: 'confirmation',
    label: 'account.newPasswordConfirmation',
    autoComplete: 'new-password',
  },
];
const PASSWORD_PROBLEMS: Record<number, Problem> = { 400: 'settings.wrongPassword' };

export function SettingsPage() {
  const { data: settings, failed } = useApi<Settings>('/api/settings');
  return (
    <>
      <h1>{t('nav.settings')}</h1>
      <Status failed={failed} loading={!settings} empty={false}>
        {null}
      </Status>
      {settings && <RetentionForm currentDays={settings.logRetentionDays} />}
      <Tokens />
      <h2>{t('settings.changePassword')}</h2>
      <AccountForm
        fields={PASSWORD_FIELDS}
        submitLabel="settings.changeSubmit"
        successMessage="settings.passwordChanged"
        problems={PASSWORD_PROBLEMS}
        onSubmit={({ currentPassword, newPassword }) =>
          changePassword(currentPassword, newPassword)
        }
      />
    </>
  );
}

function RetentionForm({ currentDays }: { currentDays: number }) {
  const [savedDays, setSavedDays] = useState<number>();
  const [failed, setFailed] = useState(false);

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const days = Number(new FormData(event.currentTarget).get('days'));
    const deletesLogs = days < currentDays;
    const question = t('settings.retentionQuestion', { count: days });
    if (deletesLogs && !window.confirm(question)) {
      event.currentTarget.reset();
      return;
    }
    setSavedDays(undefined);
    setFailed(false);
    try {
      await saveSettings({ logRetentionDays: days });
      setSavedDays(days);
    } catch {
      setFailed(true);
    }
  }

  return (
    <form className="settings" onSubmit={save}>
      <label htmlFor="days">{t('settings.retention')}</label>
      <div className="days">
        <input
          id="days"
          name="days"
          type="number"
          min={1}
          max={MAX_DAYS}
          required
          defaultValue={currentDays}
        />
        {t('settings.daysUnit')}
        <button type="submit">{t('common.save')}</button>
      </div>
      <p className="hint">{t('settings.retentionHint')}</p>
      <p role="status">
        {savedDays !== undefined && t('settings.retentionSaved', { count: savedDays })}
        {failed && t('problem.saveFailed')}
      </p>
    </form>
  );
}
