import { type FormEvent, useState } from 'react';
import { createToken, deleteToken, findProblem, type IssuedToken, type Token, useApi } from './api';
import { CodeBlock } from './CodeBlock';
import { formatAgo, formatFullTime } from './format';
import { IconButton, TRASH_PATH } from './IconButton';
import { Status } from './Status';

const MAX_NAME_LENGTH = 100;

export function Tokens() {
  const { data, failed } = useApi<Token[]>('/api/tokens');
  const [deletedIds, setDeletedIds] = useState<number[]>([]);
  const [problem, setProblem] = useState('');
  const tokens = data?.filter((token) => !deletedIds.includes(token.id));

  async function confirmAndDelete({ id, name }: Token) {
    if (!window.confirm(`${name} 토큰을 지울까요? 이 토큰으로는 더 이상 조회할 수 없어요.`)) {
      return;
    }
    const deleteProblem = await findProblem(deleteToken(id), { 404: '' });
    setProblem(deleteProblem);
    if (!deleteProblem) {
      setDeletedIds((previous) => [...previous, id]);
    }
  }

  return (
    <section>
      <h2>접속 토큰</h2>
      <p className="hint">AI 도구나 다른 프로그램이 로그와 이슈를 읽을 때 써요.</p>
      <Status failed={failed} loading={!tokens} empty={tokens?.length === 0}>
        아직 토큰이 없어요.
      </Status>
      {problem && (
        <p className="notice error" role="alert">
          {problem}
        </p>
      )}
      {tokens && tokens.length > 0 && (
        <ul className="collectors tokens">
          {tokens.map((token) => (
            <li key={token.id}>
              <div>
                <strong>{token.name}</strong>
                <span>
                  만든 때 {formatFullTime(token.createdAt)} · 마지막 사용 {describeLastUse(token)}
                </span>
              </div>
              <IconButton
                label={`${token.name} 삭제`}
                path={TRASH_PATH}
                onClick={() => confirmAndDelete(token)}
              />
            </li>
          ))}
        </ul>
      )}
      <ReadTokenForm />
    </section>
  );
}

function ReadTokenForm() {
  const [issued, setIssued] = useState<IssuedToken>();
  const [problem, setProblem] = useState('');
  const [sending, setSending] = useState(false);

  async function issue(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const name = String(new FormData(form).get('name')).trim();
    setSending(true);
    const request = createToken(name).then((token) => {
      setIssued(token);
      form.reset();
    });
    setProblem(await findProblem(request, { 400: '쓸 수 없는 이름이에요.' }));
    setSending(false);
  }

  return (
    <>
      <form className="actions token-form" onSubmit={issue}>
        <input
          name="name"
          aria-label="조회용 토큰 이름"
          placeholder="토큰 이름"
          maxLength={MAX_NAME_LENGTH}
          pattern=".*\S.*"
          title="이름을 입력해 주세요."
          autoComplete="off"
          required
        />
        <button type="submit" disabled={sending}>
          조회용 토큰 발급
        </button>
        <span role="alert">{problem}</span>
      </form>
      {issued && (
        <>
          <CodeBlock key={issued.id} title={`${issued.name} 토큰`} code={issued.token} />
          <CodeBlock
            key={`connect-${issued.id}`}
            title="Claude Code에 연결"
            code={createConnectCommand(issued.token)}
          />
          <p className="caution">지금만 볼 수 있어요. 다시 볼 수 없으니 복사해 두세요.</p>
        </>
      )}
    </>
  );
}

function createConnectCommand(token: string) {
  const url = `${window.location.origin}/api/mcp`;
  return `claude mcp add --scope user --transport http monitor ${url} --header "Authorization: Bearer ${token}"`;
}

function describeLastUse({ lastUsedAt }: Token) {
  if (lastUsedAt) {
    return formatAgo(lastUsedAt);
  }
  return '없음';
}
