import { type FormEvent, useState } from 'react';
import { useCreateToken, useDeleteToken } from '../../api/mutations';
import { findProblem, type Problem } from '../../api/problems';
import { useTokens } from '../../api/queries';
import type { IssuedToken, Token } from '../../api/types';
import { CodeBlock } from '../../components/dataDisplay/CodeBlock';
import { Caution } from '../../components/feedback/Caution';
import { Hint } from '../../components/feedback/Hint';
import { Notice } from '../../components/feedback/Notice';
import { Status } from '../../components/feedback/Status';
import { Button } from '../../components/inputs/Button';
import { IconButton, TRASH_PATH } from '../../components/inputs/IconButton';
import { TextInput } from '../../components/inputs/TextInput';
import { Actions } from '../../components/layout/Actions';
import { ActionRow, RowContent, RowList } from '../../components/table/RowList';
import { formatAgo, formatFullTime } from '../../format';
import { t, tOrEmpty } from '../../i18n';
import styles from './Tokens.module.scss';

const MAX_NAME_LENGTH = 100;

export function Tokens() {
  const { data, failed } = useTokens();
  const deleteToken = useDeleteToken();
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
      <Hint>{t('tokens.hint')}</Hint>
      <Status failed={failed} loading={!tokens} empty={tokens?.length === 0}>
        {t('tokens.empty')}
      </Status>
      {problem && <Notice tone="error">{tOrEmpty(problem)}</Notice>}
      {tokens && tokens.length > 0 && (
        <RowList>
          {tokens.map((token) => (
            <ActionRow
              key={token.id}
              action={
                <IconButton
                  label={t('common.deleteNamed', { name: token.name })}
                  path={TRASH_PATH}
                  onClick={() => confirmAndDelete(token)}
                />
              }
            >
              <RowContent>
                <strong>{token.name}</strong>
                <Notice element="span">
                  {t('tokens.details', {
                    created: formatFullTime(token.createdAt),
                    lastUsed: describeLastUse(token),
                  })}
                </Notice>
              </RowContent>
            </ActionRow>
          ))}
        </RowList>
      )}
      <ReadTokenForm />
    </section>
  );
}

function ReadTokenForm() {
  const [issued, setIssued] = useState<IssuedToken>();
  const [problem, setProblem] = useState<Problem>('');
  const [sending, setSending] = useState(false);
  const createToken = useCreateToken();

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
      <form className={styles.tokenForm} onSubmit={issue}>
        <Actions>
          <TextInput
            name="name"
            aria-label={t('tokens.nameLabel')}
            placeholder={t('tokens.namePlaceholder')}
            maxLength={MAX_NAME_LENGTH}
            pattern=".*\S.*"
            title={t('common.nameRequired')}
            autoComplete="off"
            required
          />
          <Button type="submit" disabled={sending}>
            {t('tokens.issue')}
          </Button>
          <span role="alert">{tOrEmpty(problem)}</span>
        </Actions>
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
          <Caution>{t('tokens.showOnce')}</Caution>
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
