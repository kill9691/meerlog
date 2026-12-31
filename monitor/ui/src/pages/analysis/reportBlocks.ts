export type ReportBlock =
  | { type: 'heading'; text: string }
  | { type: 'paragraph'; text: string }
  | { type: 'code'; text: string }
  | { type: 'list'; ordered: boolean; start: number; items: ReportItem[] };

export type ReportItem = { text: string; nested: boolean };

const HEADING = /^#{1,6}\s+(.*)$/;
const FENCE = /^\s*(```|~~~)/;
const ITEM = /^(\s*)(?:[-*+]|(\d+)[.)])\s+(.*)$/;
const NESTED_INDENT = 2;

// AI가 쓰기로 약속한 마크다운만 읽는다. HTML, 링크, 이미지는 글자 그대로 둔다
export function parseReport(report: string): ReportBlock[] {
  const blocks: ReportBlock[] = [];
  let code: string[] | undefined;
  let open: ReportBlock | undefined;

  function add(block: ReportBlock) {
    blocks.push(block);
    open = block;
  }

  for (const line of report.split(/\r?\n/)) {
    if (FENCE.test(line)) {
      if (code) {
        blocks.push({ type: 'code', text: code.join('\n') });
        code = undefined;
      } else {
        code = [];
      }
      open = undefined;
      continue;
    }
    if (code) {
      code.push(line);
      continue;
    }
    const heading = HEADING.exec(line);
    const item = ITEM.exec(line);
    if (line.trim() === '') {
      if (open?.type !== 'list') {
        open = undefined;
      }
    } else if (heading) {
      blocks.push({ type: 'heading', text: heading[1] });
      open = undefined;
    } else if (item) {
      const [, indent, number, text] = item;
      const nested = indent.length >= NESTED_INDENT;
      const ordered = number !== undefined;
      if (open?.type === 'list' && (nested || open.ordered === ordered)) {
        open.items.push({ text, nested });
      } else {
        add({
          type: 'list',
          ordered,
          start: Number(number ?? 1),
          items: [{ text, nested: false }],
        });
      }
    } else if (open?.type === 'paragraph') {
      open.text += `\n${line}`;
    } else if (open?.type === 'list' && /^\s/.test(line)) {
      open.items[open.items.length - 1].text += `\n${line.trim()}`;
    } else {
      add({ type: 'paragraph', text: line });
    }
  }
  if (code) {
    blocks.push({ type: 'code', text: code.join('\n') });
  }
  return blocks;
}

export const INLINE = /(`[^`\n]+`|\*\*[^*\n]+\*\*|\[#\d+\])/;
