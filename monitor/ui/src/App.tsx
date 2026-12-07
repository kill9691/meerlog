import { Activity, useEffect, useState } from 'react';
import { findProblem, logOut, type Session, SESSION_CHANGE, useApi } from './api';
import { t, useLanguage } from './i18n';
import { LanguageSelect } from './LanguageSelect';
import type { MessageKey } from './messages/types';
import { CollectorPage } from './pages/CollectorPage';
import { CollectorsPage } from './pages/CollectorsPage';
import { DashboardPage } from './pages/DashboardPage';
import { IssuePage } from './pages/IssuePage';
import { IssuesPage } from './pages/IssuesPage';
import { LoginPage } from './pages/LoginPage';
import { LogsPage } from './pages/LogsPage';
import { SettingsPage } from './pages/SettingsPage';
import { useRoute } from './route';
import { Status } from './Status';

const MENU: [string, MessageKey][] = [
  ['dashboard', 'nav.dashboard'],
  ['issues', 'nav.issues'],
  ['logs', 'nav.logs'],
  ['collectors', 'nav.collectors'],
  ['settings', 'nav.settings'],
];

export function App() {
  useLanguage();
  const [session, setSession] = useState<Session>();
  const [opened, setOpened] = useState(false);
  let pagesMode: 'visible' | 'hidden' = 'hidden';
  if (session?.loggedIn) {
    pagesMode = 'visible';
  }

  useEffect(() => {
    const checkAgain = () => setSession(undefined);
    window.addEventListener(SESSION_CHANGE, checkAgain);
    return () => window.removeEventListener(SESSION_CHANGE, checkAgain);
  }, []);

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
    </>
  );
}

function SessionCheck({ onCheck }: { onCheck: (session: Session) => void }) {
  const { data: session, failed } = useApi<Session>('/api/session');

  useEffect(() => {
    if (session) {
      onCheck(session);
    }
  }, [session]);

  return (
    <main>
      <Status failed={failed} loading empty={false}>
        {null}
      </Status>
    </main>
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
      <header>
        <a className="brand" href="/">
          {t('app.name')}
        </a>
        <nav aria-label={t('nav.label')}>
          {MENU.map(([name, label]) => (
            <a key={name} href={`/${name}`} aria-current={page === name && 'page'}>
              {t(label)}
            </a>
          ))}
        </nav>
        <div className="header-tools">
          <LanguageSelect />
          <button type="button" className="log-out" onClick={logOutAndClose}>
            {t('auth.logOut')}
          </button>
        </div>
      </header>
      <main>
        <CurrentPage />
      </main>
    </>
  );
}

function CurrentPage() {
  const { page, id, query } = useRoute();
  if (page === 'dashboard') {
    return <DashboardPage />;
  }
  if (page === 'logs') {
    return <LogsPage query={query} />;
  }
  if (page === 'settings') {
    return <SettingsPage />;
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
  return <IssuesPage />;
}
