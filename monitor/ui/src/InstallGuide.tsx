import { useState } from 'react';
import type { CollectorDetail } from './api';
import { CodeBlock } from './CodeBlock';
import { t, tNodes } from './i18n';
import { INSTALL_METHODS } from './installCode';

export function InstallGuide({ collector }: { collector: CollectorDetail }) {
  const [method, setMethod] = useState(INSTALL_METHODS[0]);
  const problem = method.findProblem(collector.apps);
  return (
    <section>
      <h2>{t('install.title')}</h2>
      <p className="hint">{t('install.hint')}</p>
      {collector.serverUrl !== window.location.origin && (
        <p className="caution">
          {tNodes('install.otherServer', { url: <strong>{collector.serverUrl}</strong> })}
        </p>
      )}
      <p className="hint">{t('install.tokenHint')}</p>
      <div className="tabs" role="group" aria-label={t('install.methods')}>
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
          <p className="hint">{t(method.note)}</p>
          {method.createSteps(collector).map((step) => (
            <CodeBlock key={step.title + step.code} {...step} />
          ))}
        </>
      )}
    </section>
  );
}
