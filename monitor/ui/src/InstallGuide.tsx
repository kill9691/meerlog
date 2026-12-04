import { useState } from 'react';
import type { CollectorDetail } from './api';
import { CodeBlock } from './CodeBlock';
import { INSTALL_METHODS } from './installCode';

export function InstallGuide({ collector }: { collector: CollectorDetail }) {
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
      <p className="hint">
        설치 코드에 이 수집기의 토큰이 들어 있어요. 다른 사람에게 보이지 않게 해 주세요.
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
          {method.createSteps(collector).map((step) => (
            <CodeBlock key={step.title + step.code} {...step} />
          ))}
        </>
      )}
    </section>
  );
}
