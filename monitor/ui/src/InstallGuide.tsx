import { useState } from 'react';
import type { Collector } from './api';
import { copyText } from './clipboard';
import { INSTALL_METHODS, type InstallStep } from './installCode';

export function InstallGuide({ collector }: { collector: Collector }) {
  const [method, setMethod] = useState(INSTALL_METHODS[0]);
  const problem = method.findProblem(collector.apps);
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
          {method.createSteps(collector).map((step) => (
            <CodeBlock key={step.title + step.code} {...step} />
          ))}
        </>
      )}
    </section>
  );
}

function CodeBlock({ title, code }: InstallStep) {
  const [message, setMessage] = useState('');

  async function copy() {
    if (await copyText(code)) {
      setMessage('복사했어요.');
    } else {
      setMessage('복사하지 못했어요. 코드를 직접 선택해 복사해 주세요.');
    }
  }

  return (
    <div className="code-block">
      <div className="code-head">
        <h3>{title}</h3>
        <span role="status">{message}</span>
        <button type="button" aria-label={`${title} 복사`} onClick={copy}>
          복사
        </button>
      </div>
      <pre>{code}</pre>
    </div>
  );
}
