import { type FormEvent, useState } from 'react';
import { saveSettings, type Settings, useApi } from '../api';
import { Status } from '../Status';

const MAX_DAYS = 3650;

export function SettingsPage() {
  const { data: settings, failed } = useApi<Settings>('/api/settings');
  return (
    <>
      <h1>설정</h1>
      <Status failed={failed} loading={!settings} empty={false}>
        {null}
      </Status>
      {settings && <RetentionForm currentDays={settings.logRetentionDays} />}
    </>
  );
}

function RetentionForm({ currentDays }: { currentDays: number }) {
  const [message, setMessage] = useState('');

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const days = Number(new FormData(event.currentTarget).get('days'));
    const deletesLogs = days < currentDays;
    const question = `${days}일보다 오래된 로그가 지워지고 되돌릴 수 없어요. 바꿀까요?`;
    if (deletesLogs && !window.confirm(question)) {
      event.currentTarget.reset();
      return;
    }
    try {
      await saveSettings({ logRetentionDays: days });
      setMessage(`로그를 ${days}일 동안 보관해요.`);
    } catch {
      setMessage('저장하지 못했어요. 잠시 후 다시 시도해 주세요.');
    }
  }

  return (
    <form className="settings" onSubmit={save}>
      <label htmlFor="days">로그 보관 기간</label>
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
        일
        <button type="submit">저장</button>
      </div>
      <p className="hint">기간이 지난 로그는 한 시간마다 확인해서 지워요. 이슈 목록은 남아요.</p>
      <p role="status">{message}</p>
    </form>
  );
}
