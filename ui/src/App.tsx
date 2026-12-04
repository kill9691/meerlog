import { DashboardPage } from './pages/DashboardPage';
import { IssuePage } from './pages/IssuePage';
import { IssuesPage } from './pages/IssuesPage';
import { LogsPage } from './pages/LogsPage';
import { SettingsPage } from './pages/SettingsPage';
import { useRoute } from './route';

const MENU = [
  ['dashboard', '현황'],
  ['issues', '이슈'],
  ['logs', '로그'],
  ['settings', '설정'],
];

export function App() {
  const { page } = useRoute();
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
  if (id) {
    return <IssuePage id={id} key={id} />;
  }
  return <IssuesPage />;
}
