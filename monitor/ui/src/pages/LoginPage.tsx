import { AccountForm, USERNAME_FIELD } from '../AccountForm';
import { createAccount, logIn } from '../api';

const LOGIN_FIELDS = [
  USERNAME_FIELD,
  { name: 'password', label: '비밀번호', autoComplete: 'current-password' },
];
const CREATE_FIELDS = [
  USERNAME_FIELD,
  { name: 'newPassword', label: '비밀번호', autoComplete: 'new-password' },
  { name: 'confirmation', label: '비밀번호 확인', autoComplete: 'new-password' },
];
const LOGIN_PROBLEMS = { 401: '아이디나 비밀번호가 맞지 않아요.' };
const CREATE_PROBLEMS = {
  400: '입력한 값이 올바르지 않아요. 다시 확인해 주세요.',
  409: '이미 관리자가 있어요. 새로고침해서 로그인해 주세요.',
};

type Props = { accountExists: boolean; continues: boolean };

export function LoginPage({ accountExists, continues }: Props) {
  return (
    <main className="login">
      <p className="brand">모니터링</p>
      {accountExists && (
        <>
          <h1>로그인</h1>
          {continues && (
            <p className="hint">로그인이 풀렸어요. 다시 로그인하면 쓰던 화면이 그대로 열려요.</p>
          )}
          <AccountForm
            fields={LOGIN_FIELDS}
            submitLabel="로그인"
            problems={LOGIN_PROBLEMS}
            onSubmit={({ username, password }) => logIn({ username, password })}
          />
        </>
      )}
      {!accountExists && (
        <>
          <h1>관리자 만들기</h1>
          <p className="hint">처음 한 번만 만들어요. 이 계정으로 로그인해요.</p>
          <AccountForm
            fields={CREATE_FIELDS}
            submitLabel="만들기"
            problems={CREATE_PROBLEMS}
            onSubmit={({ username, newPassword }) =>
              createAccount({ username, password: newPassword })
            }
          />
        </>
      )}
    </main>
  );
}
