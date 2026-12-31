import { notifySessionChange } from '../../api/client';
import { changePassword, logOut } from '../../api/mutations';
import { findProblem, type Problem } from '../../api/problems';
import { Hint } from '../../components/feedback/Hint';
import { AccountForm, type FieldProps } from '../../components/forms/AccountForm';
import { Button } from '../../components/inputs/Button';
import { LanguageSelect } from '../../components/inputs/LanguageSelect';
import { Brand } from '../../components/layout/Brand';
import { Main } from '../../components/layout/Main';
import { t } from '../../i18n';
import styles from '../login/LoginPage.module.scss';

const FIELDS: FieldProps[] = [
  { name: 'currentPassword', label: 'account.currentPassword', autoComplete: 'current-password' },
  { name: 'newPassword', label: 'account.newPassword', autoComplete: 'new-password' },
  { name: 'confirmation', label: 'account.newPasswordConfirmation', autoComplete: 'new-password' },
];
const PROBLEMS: Record<number, Problem> = { 400: 'settings.wrongPassword' };

export function PasswordExpiredPage() {
  return (
    <Main width="narrow">
      <div className={styles.head}>
        <Brand />
        <LanguageSelect />
      </div>
      <h1>{t('passwordExpired.title')}</h1>
      <Hint>{t('passwordExpired.hint')}</Hint>
      <AccountForm
        fields={FIELDS}
        submitLabel="passwordExpired.submit"
        problems={PROBLEMS}
        onSubmit={async ({ currentPassword, newPassword }) => {
          await changePassword(currentPassword, newPassword);
          notifySessionChange();
        }}
      />
      <Button variant="ghost" onClick={() => void findProblem(logOut())}>
        {t('auth.logOut')}
      </Button>
    </Main>
  );
}
