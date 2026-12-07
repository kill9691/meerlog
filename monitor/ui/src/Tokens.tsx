import { type FormEvent, useState } from 'react';
import {
  createToken,
  deleteToken,
  findProblem,
  type IssuedToken,
  type Problem,
  type Token,
  useApi,
} from './api';
import { CodeBlock } from './CodeBlock';
import { formatAgo, formatFullTime } from './format';
import { t, tOrEmpty } from './i18n';
import { IconButton, TRASH_PATH } from './IconButton';
import { Status } from './Status';

const MAX_NAME_LENGTH = 100;

export function Tokens() {
  const { data, failed } = useApi<Token[]>('/api/tokens');
  const [deletedIds, setDeletedIds] = useState<number[]>([]);
  const [problem, setProblem] = useState<Problem>('');
  const tokens = data?.filter((token) => !deletedIds.includes(token.id));

  async function confirmAndDelete({ id, name }: Token) {
    if (!window.confirm(t('tokens.deleteQuestion', { name }))) {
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
      <h2>{t('tokens.title')}</h2>
      <p className="hint">{t('tokens.hint')}</p>
      <Status failed={failed} loading={!tokens} empty={tokens?.length === 0}>
        {t('tokens.empty')}
      </Status>
      {problem && (
        <p className="notice error" role="alert">
          {tOrEmpty(problem)}
        </p>
      )}
      {tokens && tokens.length > 0 && (
        <ul className="collectors tokens">
          {tokens.map((token) => (
            <li key={token.id}>
              <div>
                <strong>{token.name}</strong>
                <span>
                  {t('tokens.details', {
                    created: formatFullTime(token.createdAt),
                    lastUsed: describeLastUse(token),
                  })}
                </span>
              </div>
              <IconButton
                label={t('common.deleteNamed', { name: token.name })}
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
  const [problem, setProblem] = useState<Problem>('');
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
    setProblem(await findProblem(request, { 400: 'tokens.invalidName' }));
    setSending(false);
  }

  return (
    <>
      <form className="actions token-form" onSubmit={issue}>
        <input
          name="name"
          aria-label={t('tokens.nameLabel')}
          placeholder={t('tokens.namePlaceholder')}
          maxLength={MAX_NAME_LENGTH}
          pattern=".*\S.*"
          title={t('common.nameRequired')}
          autoComplete="off"
          required
        />
        <button type="submit" disabled={sending}>
          {t('tokens.issue')}
        </button>
        <span role="alert">{tOrEmpty(problem)}</span>
      </form>
      {issued && (
        <>
          <CodeBlock
            key={issued.id}
            title={t('tokens.issuedTitle', { name: issued.name })}
            code={issued.token}
          />
          <CodeBlock
            key={`connect-${issued.id}`}
            title={t('tokens.connectClaude')}
            code={createConnectCommand(issued.token)}
          />
          <p className="caution">{t('tokens.showOnce')}</p>
        </>
      )}
    </>
  );
}

function createConnectCommand(token: string) {
  const url = `${window.location.origin}/api/mcp`;
  return `claude mcp add --scope user --transport http meerlog ${url} --header "Authorization: Bearer ${token}"`;
}

function describeLastUse({ lastUsedAt }: Token) {
  if (lastUsedAt) {
    return formatAgo(lastUsedAt);
  }
  return t('tokens.neverUsed');
}
