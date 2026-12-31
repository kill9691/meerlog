import { useQueryClient } from '@tanstack/react-query';
import { Activity, useEffect, useState } from 'react';
import { SESSION_CHANGE } from './api/client';
import { logOut } from './api/mutations';
import { findProblem } from './api/problems';
import { KEYS, useSession } from './api/queries';
import type { Session } from './api/types';
import styles from './App.module.scss';
import { Status } from './components/feedback/Status';
import { Button } from './components/inputs/Button';
import { LanguageSelect } from './components/inputs/LanguageSelect';
import { Brand } from './components/layout/Brand';
import { Main } from './components/layout/Main';
import { TabLink } from './components/navigation/Tab';
import { t, useLanguage } from './i18n';
import type { MessageKey } from './messages/types';
import { AnalysesPage } from './pages/analysis/AnalysesPage';
import { AnalysisPage } from './pages/analysis/AnalysisPage';
import { CollectorPage } from './pages/collectors/CollectorPage';
import { CollectorsPage } from './pages/collectors/CollectorsPage';
import { DashboardPage } from './pages/dashboard/DashboardPage';
import { IssuePage } from './pages/issues/IssuePage';
import { IssuesPage } from './pages/issues/IssuesPage';
import { LoginPage } from './pages/login/LoginPage';
import { LogsPage } from './pages/logs/LogsPage';
import { PasswordExpiredPage } from './pages/password/PasswordExpiredPage';
import { SettingsPage } from './pages/settings/SettingsPage';
import { useRoute } from './route';

const MENU: [string, MessageKey][] = [
  ['dashboard', 'nav.dashboard'],
  ['issues', 'nav.issues'],
  ['logs', 'nav.logs'],
  ['analysis', 'nav.analysis'],
  ['collectors', 'nav.collectors'],
  ['settings', 'nav.settings'],
];

export function App() {
  useLanguage();
  const [session, setSession] = useState<Session>();
  const [opened, setOpened] = useState(false);
  const queryClient = useQueryClient();
  let pagesMode: 'visible' | 'hidden' = 'hidden';
  if (session?.loggedIn && !session.passwordExpired) {
    pagesMode = 'visible';
  }

  useEffect(() => {
    const checkAgain = () => {
      queryClient.removeQueries({ queryKey: KEYS.session });
      setSession(undefined);
    };
    window.addEventListener(SESSION_CHANGE, checkAgain);
    return () => window.removeEventListener(SESSION_CHANGE, checkAgain);
  }, [queryClient]);

  function applySession(checked: Session) {
    setSession(checked);
    if (checked.loggedIn) {
      setOpened(true);
    }
  }

  return (
    <>
      {opened && (
        <Activity mode={pagesMode}>
          <Pages onLogOut={() => setOpened(false)} />
        </Activity>
      )}
      {!session && <SessionCheck onCheck={applySession} />}
      {session && !session.loggedIn && (
        <LoginPage accountExists={session.accountExists} continues={opened} />
      )}
      {session?.loggedIn && session.passwordExpired && <PasswordExpiredPage />}
    </>
  );
}

function SessionCheck({ onCheck }: { onCheck: (session: Session) => void }) {
  const { data: session, failed } = useSession();

  useEffect(() => {
    if (session) {
      onCheck(session);
    }
  }, [session, onCheck]);

  return (
    <Main>
      <Status failed={failed} loading empty={false}>
        {null}
      </Status>
    </Main>
  );
}

function Pages({ onLogOut }: { onLogOut: () => void }) {
  const { page } = useRoute();

  async function logOutAndClose() {
    const problem = await findProblem(logOut());
    if (problem) {
      window.alert(t(problem));
    } else {
      onLogOut();
    }
  }

  return (
    <>
      <header className={styles.header}>
        <Brand href="/" />
        <nav className={styles.nav} aria-label={t('nav.label')}>
          {MENU.map(([name, label]) => (
            <TabLink key={name} href={`/${name}`} current={page === name} size="large">
              {t(label)}
            </TabLink>
          ))}
        </nav>
        <div className={styles.tools}>
          <LanguageSelect />
          <Button variant="ghost" onClick={logOutAndClose}>
            {t('auth.logOut')}
          </Button>
        </div>
      </header>
      <Main>
        <CurrentPage />
      </Main>
    </>
  );
}

function CurrentPage() {
  const { page, id, query } = useRoute();
  if (page === 'dashboard') {
    return <DashboardPage query={query} />;
  }
  if (page === 'logs') {
    return <LogsPage query={query} />;
  }
  if (page === 'settings') {
    return <SettingsPage />;
  }
  if (page === 'analysis' && id) {
    return <AnalysisPage id={id} key={id} />;
  }
  if (page === 'analysis') {
    return <AnalysesPage />;
  }
  if (page === 'collectors' && id) {
    return <CollectorPage id={id} key={id} />;
  }
  if (page === 'collectors') {
    return <CollectorsPage />;
  }
  if (id) {
    return <IssuePage id={id} key={id} />;
  }
  return <IssuesPage query={query} />;
}
