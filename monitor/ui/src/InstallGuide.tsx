import { useState } from 'react';
import { type Collector, createToken, findProblem } from './api';
import { CodeBlock } from './CodeBlock';
import { INSTALL_METHODS } from './installCode';

export function InstallGuide({ collector }: { collector: Collector }) {
  const [method, setMethod] = useState(INSTALL_METHODS[0]);
  const [serverToken, setServerToken] = useState('');
  const [tokenProblem, setTokenProblem] = useState('');
  const [issuing, setIssuing] = useState(false);
  const problem = method.findProblem(collector.apps);

  async function issueToken() {
    setIssuing(true);
    const request = createToken({ name: collector.name, kind: 'COLLECT' });
    setTokenProblem(await findProblem(request.then(({ token }) => setServerToken(token))));
    setIssuing(false);
  }

  return (
    <section>
      <h2>설치 코드</h2>
      <p className="hint">
        저장한 설정으로 만들어요. 설정을 바꾸면 저장한 뒤 설치 코드를 다시 실행해 주세요. 한 PC에는
        한 가지 방법으로만 설치해 주세요.
      </p>
      {collector.serverUrl !== window.location.origin && (
        <p className="caution">
          이 코드는 <strong>{collector.serverUrl}</strong>에서 파일을 받아 실행해요. 지금 접속한
          주소와 달라요. 맞는 주소인지 확인해 주세요.
        </p>
      )}
      {!serverToken && (
        <div className="actions">
          <button type="button" disabled={issuing} onClick={issueToken}>
            토큰을 발급해 설치 코드에 넣기
          </button>
          <span role="alert">{tokenProblem}</span>
        </div>
      )}
      <p className="hint">
        토큰이 있어야 수집기가 로그를 보낼 수 있어요. 이 페이지를 떠나면 토큰은 사라지고, 다시
        설치하려면 새로 발급해야 해요. 예전 토큰은 설정에서 지울 때까지 계속 쓸 수 있어요.
      </p>
      <div className="tabs" role="group" aria-label="설치 방법">
        {INSTALL_METHODS.map((candidate) => (
          <button
            key={candidate.name}
            type="button"
            aria-pressed={candidate === method}
            onClick={() => setMethod(candidate)}
          >
            {candidate.name}
          </button>
        ))}
      </div>
      {problem && <p className="notice">{problem}</p>}
      {!problem && (
        <>
          <p className="hint">{method.note}</p>
          {!serverToken && <p className="notice">토큰을 발급하면 설치 코드가 나와요.</p>}
          {serverToken &&
            method
              .createSteps({ ...collector, serverToken })
              .map((step) => <CodeBlock key={step.title + step.code} {...step} />)}
        </>
      )}
    </section>
  );
}
