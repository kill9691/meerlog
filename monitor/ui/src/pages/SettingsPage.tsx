import { type FormEvent, useState } from 'react';
import { AccountForm } from '../AccountForm';
import { changePassword, saveSettings, type Settings, useApi } from '../api';
import { Status } from '../Status';
import { Tokens } from '../Tokens';

const MAX_DAYS = 3650;
const PASSWORD_FIELDS = [
  { name: 'currentPassword', label: '현재 비밀번호', autoComplete: 'current-password' },
  { name: 'newPassword', label: '새 비밀번호', autoComplete: 'new-password' },
  { name: 'confirmation', label: '새 비밀번호 확인', autoComplete: 'new-password' },
];
const PASSWORD_PROBLEMS = { 400: '현재 비밀번호가 맞지 않아요.' };

export function SettingsPage() {
  const { data: settings, failed } = useApi<Settings>('/api/settings');
  return (
    <>
      <h1>설정</h1>
      <Status failed={failed} loading={!settings} empty={false}>
        {null}
      </Status>
      {settings && <RetentionForm currentDays={settings.logRetentionDays} />}
      <Tokens />
      <h2>비밀번호 바꾸기</h2>
      <AccountForm
        fields={PASSWORD_FIELDS}
        submitLabel="바꾸기"
        successMessage="비밀번호를 바꿨어요."
        problems={PASSWORD_PROBLEMS}
        onSubmit={({ currentPassword, newPassword }) =>
          changePassword(currentPassword, newPassword)
        }
      />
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
