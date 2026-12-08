import { useState } from 'react';
import type { CollectorDetail } from '../../api/types';
import { CodeBlock } from '../../components/dataDisplay/CodeBlock';
import { Caution } from '../../components/feedback/Caution';
import { Hint } from '../../components/feedback/Hint';
import { Notice } from '../../components/feedback/Notice';
import { TabButton } from '../../components/navigation/Tab';
import { t, tNodes } from '../../i18n';
import styles from './InstallGuide.module.scss';
import { isThisPcUrl } from './collectorRules';
import { INSTALL_METHODS } from './installCode';

export function InstallGuide({ collector }: { collector: CollectorDetail }) {
  const [method, setMethod] = useState(INSTALL_METHODS[0]);
  const problem = method.findProblem(collector.apps);
  const checksThisPc = collector.apps.some(({ healthUrl }) => isThisPcUrl(healthUrl ?? ''));
  return (
    <section>
      <h2>{t('install.title')}</h2>
      <Hint>{t('install.hint')}</Hint>
      {collector.serverUrl !== window.location.origin && (
        <Caution>
          {tNodes('install.otherServer', { url: <strong>{collector.serverUrl}</strong> })}
        </Caution>
      )}
      <Hint>{t('install.tokenHint')}</Hint>
      <div className={styles.tabs} role="group" aria-label={t('install.methods')}>
        {INSTALL_METHODS.map((candidate) => (
          <TabButton
            key={candidate.name}
            size="medium"
            pressed={candidate === method}
            onClick={() => setMethod(candidate)}
          >
            {candidate.name}
          </TabButton>
        ))}
      </div>
      {problem && <Notice>{problem}</Notice>}
      {!problem && (
        <>
          <Hint>{t(method.note)}</Hint>
          {method.runsInContainer && checksThisPc && (
            <Caution>{t('install.localhostHealth')}</Caution>
          )}
          {method.createSteps(collector).map((step) => (
            <CodeBlock key={step.title + step.code} {...step} />
          ))}
        </>
      )}
    </section>
  );
}
