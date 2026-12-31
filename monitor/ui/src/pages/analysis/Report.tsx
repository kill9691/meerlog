import type { ReactNode } from 'react';
import { classes } from '../../components/classes';
import styles from './Report.module.scss';
import { INLINE, parseReport, type ReportBlock } from './reportBlocks';

const ISSUE = /^\[#(\d+)\]$/;

function inline(text: string): ReactNode[] {
  return text.split(INLINE).map((part, index) => {
    const issue = ISSUE.exec(part);
    if (issue) {
      return (
        <a key={index} href={`/issues/${issue[1]}`}>
          #{issue[1]}
        </a>
      );
    }
    if (index % 2 === 1 && part.startsWith('`')) {
      return <code key={index}>{part.slice(1, -1)}</code>;
    }
    if (index % 2 === 1) {
      return <strong key={index}>{part.slice(2, -2)}</strong>;
    }
    return part;
  });
}

function nestedClass(nested: boolean) {
  if (nested) {
    return styles.nested;
  }
  return undefined;
}

function Block({ block }: { block: ReportBlock }) {
  switch (block.type) {
    case 'heading':
      return <h2>{inline(block.text)}</h2>;
    case 'code':
      return (
        <pre className={styles.code}>
          <code>{block.text}</code>
        </pre>
      );
    case 'paragraph':
      return <p>{inline(block.text)}</p>;
    case 'list': {
      const items = block.items.map((item, index) => (
        <li key={index} className={classes(nestedClass(item.nested))}>
          {inline(item.text)}
        </li>
      ));
      if (block.ordered) {
        return <ol start={block.start}>{items}</ol>;
      }
      return <ul>{items}</ul>;
    }
  }
}

export function Report({ text }: { text: string }) {
  return (
    <div className={styles.report}>
      {parseReport(text).map((block, index) => (
        <Block key={index} block={block} />
      ))}
    </div>
  );
}
