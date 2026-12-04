import { Activity, useEffect, useState } from 'react';
import { findProblem, logOut, type Session, SESSION_CHANGE, useApi } from './api';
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

const MENU = [
  ['dashboard', '현황'],
  ['issues', '이슈'],
  ['logs', '로그'],
  ['collectors', '수집기'],
  ['settings', '설정'],
];

export function App() {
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
      window.alert(problem);
    } else {
      onLogOut();
    }
  }

  return (
    <>
      <header>
        <a className="brand" href="/">
          모니터링
        </a>
        <nav aria-label="주 메뉴">
          {MENU.map(([name, label]) => (
            <a key={name} href={`/${name}`} aria-current={page === name && 'page'}>
              {label}
            </a>
          ))}
        </nav>
        <button type="button" className="log-out" onClick={logOutAndClose}>
          로그아웃
        </button>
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
