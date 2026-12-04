import { type Collector, useApi } from '../api';
import { Status } from '../Status';

export function CollectorsPage() {
  const { data: collectors, failed } = useApi<Collector[]>('/api/collectors');
  return (
    <>
      <div className="page-head">
        <h1>수집기</h1>
        <a className="button" href="/collectors/new">
          수집기 추가
        </a>
      </div>
      <Status failed={failed} loading={!collectors} empty={collectors?.length === 0}>
        아직 수집기가 없어요. 앱이 있는 PC마다 하나씩 추가하고 설치해 주세요.
      </Status>
      {collectors && collectors.length > 0 && (
        <ul className="collectors">
          {collectors.map((collector) => (
            <li key={collector.id}>
              <a href={`/collectors/${collector.id}`}>
                <strong>{collector.name}</strong>
                <span>{collector.apps.map((app) => app.name).join(', ')}</span>
              </a>
            </li>
          ))}
        </ul>
      )}
    </>
  );
}
