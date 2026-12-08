import { createAccount, logIn } from '../../api/mutations';
import type { Problem } from '../../api/problems';
import { Hint } from '../../components/feedback/Hint';
import { AccountForm, type FieldProps, USERNAME_FIELD } from '../../components/forms/AccountForm';
import { LanguageSelect } from '../../components/inputs/LanguageSelect';
import { Brand } from '../../components/layout/Brand';
import { Main } from '../../components/layout/Main';
import { t } from '../../i18n';
import styles from './LoginPage.module.scss';

const LOGIN_FIELDS: FieldProps[] = [
  USERNAME_FIELD,
  { name: 'password', label: 'account.password', autoComplete: 'current-password' },
];
const CREATE_FIELDS: FieldProps[] = [
  USERNAME_FIELD,
  { name: 'newPassword', label: 'account.password', autoComplete: 'new-password' },
  { name: 'confirmation', label: 'account.passwordConfirmation', autoComplete: 'new-password' },
];
const LOGIN_PROBLEMS: Record<number, Problem> = { 401: 'login.wrongCredentials' };
const CREATE_PROBLEMS: Record<number, Problem> = {
  400: 'problem.invalid',
  409: 'login.accountExists',
};

type Props = { accountExists: boolean; continues: boolean };

export function LoginPage({ accountExists, continues }: Props) {
  return (
    <Main width="narrow">
      <div className={styles.head}>
        <Brand />
        <LanguageSelect />
      </div>
      {accountExists && (
        <>
          <h1>{t('login.title')}</h1>
          {continues && <Hint>{t('login.expired')}</Hint>}
          <AccountForm
            fields={LOGIN_FIELDS}
            submitLabel="login.submit"
            problems={LOGIN_PROBLEMS}
            onSubmit={({ username, password }) => logIn({ username, password })}
          />
        </>
      )}
      {!accountExists && (
        <>
          <h1>{t('login.createTitle')}</h1>
          <Hint>{t('login.createHint')}</Hint>
          <AccountForm
            fields={CREATE_FIELDS}
            submitLabel="login.createSubmit"
            problems={CREATE_PROBLEMS}
            onSubmit={({ username, newPassword }) =>
              createAccount({ username, password: newPassword })
            }
          />
        </>
      )}
    </Main>
  );
}
