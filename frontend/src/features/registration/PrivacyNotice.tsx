/**
 * The privacy notice of the account creation (002 FR-025, research R16), rendered from the approved
 * text `privacyNotice.md` without changing its words.
 *
 * Only the small Markdown subset of that file is understood: headings, paragraphs, lists, bold and
 * italic text, hard line breaks and a horizontal rule. The text is turned into React elements, never
 * into HTML, so it cannot inject markup. HTML comments of the file are left out.
 */
import { Fragment, type ReactNode } from 'react';
import notice from './privacyNotice.md?raw';

/** A block of the text. */
type Block =
  | { readonly kind: 'heading'; readonly level: number; readonly text: string }
  | { readonly kind: 'paragraph'; readonly lines: readonly string[] }
  | { readonly kind: 'list'; readonly ordered: boolean; readonly items: readonly string[] }
  | { readonly kind: 'rule' };

/**
 * Splits the Markdown text into blocks.
 *
 * @param text the Markdown text
 * @returns the blocks
 */
export function parseNotice(text: string): Block[] {
  const lines = text.replace(/<!--[\s\S]*?-->/g, '').split('\n');
  const blocks: Block[] = [];
  let paragraph: string[] = [];
  let list: { ordered: boolean; items: string[] } | undefined;

  /** Ends the open paragraph or list. */
  function flush(): void {
    if (paragraph.length > 0) {
      blocks.push({ kind: 'paragraph', lines: paragraph });
      paragraph = [];
    }
    if (list !== undefined) {
      blocks.push({ kind: 'list', ordered: list.ordered, items: list.items });
      list = undefined;
    }
  }

  for (const raw of lines) {
    const line = raw.trimEnd();
    const heading = /^(#{1,3}) (.*)$/.exec(line);
    const bullet = /^- (.*)$/.exec(line);
    const numbered = /^\d+\. (.*)$/.exec(line);
    if (line.trim() === '') {
      if (list === undefined) {
        flush();
      }
    } else if (heading !== null) {
      flush();
      blocks.push({ kind: 'heading', level: heading[1]?.length ?? 1, text: heading[2] ?? '' });
    } else if (line === '---') {
      flush();
      blocks.push({ kind: 'rule' });
    } else if (bullet !== null || numbered !== null) {
      const ordered = numbered !== null;
      if (paragraph.length > 0 || (list !== undefined && list.ordered !== ordered)) {
        flush();
      }
      list ??= { ordered, items: [] };
      list.items.push((bullet ?? numbered)?.[1] ?? '');
    } else if (list !== undefined && raw.startsWith('   ')) {
      const last = list.items.length - 1;
      list.items[last] = `${list.items[last] ?? ''}\n\n${line.trim()}`;
    } else {
      if (list !== undefined) {
        flush();
      }
      paragraph.push(line);
    }
  }
  flush();
  return blocks;
}

/**
 * Renders bold and italic parts of a line.
 *
 * @param text the line
 * @returns the inline elements
 */
function inline(text: string): ReactNode[] {
  return text
    .split(/(\*\*[^*]+\*\*|\*[^*]+\*)/g)
    .filter((part) => part !== '')
    .map((part, index) => {
      if (part.startsWith('**') && part.endsWith('**')) {
        return <strong key={index}>{part.slice(2, -2)}</strong>;
      }
      if (part.startsWith('*') && part.endsWith('*')) {
        return <em key={index}>{part.slice(1, -1)}</em>;
      }
      return <Fragment key={index}>{part}</Fragment>;
    });
}

/**
 * Renders lines with hard line breaks (a trailing backslash).
 *
 * @param lines the lines of a paragraph
 * @returns the inline elements
 */
function withBreaks(lines: readonly string[]): ReactNode[] {
  return lines.map((line, index) => {
    const hard = line.endsWith('\\');
    const text = hard ? line.slice(0, -1) : line;
    return (
      <Fragment key={index}>
        {inline(text)}
        {hard ? <br /> : index < lines.length - 1 ? ' ' : null}
      </Fragment>
    );
  });
}

/**
 * Renders one block.
 *
 * @param block the block
 * @param index its position
 * @returns the element
 */
function render(block: Block, index: number): React.JSX.Element {
  switch (block.kind) {
    case 'heading': {
      // The page heading is h1; the notice starts one level below.
      const Heading = block.level === 1 ? 'h2' : block.level === 2 ? 'h3' : 'h4';
      return <Heading key={index}>{inline(block.text)}</Heading>;
    }
    case 'paragraph':
      return <p key={index}>{withBreaks(block.lines)}</p>;
    case 'list': {
      const List = block.ordered ? 'ol' : 'ul';
      return (
        <List key={index}>
          {block.items.map((item, itemIndex) => (
            <li key={itemIndex}>
              {item.split('\n\n').map((part, partIndex) => (
                <p key={partIndex}>{inline(part)}</p>
              ))}
            </li>
          ))}
        </List>
      );
    }
    case 'rule':
      return <hr key={index} />;
  }
}

/**
 * The privacy notice as a section.
 *
 * @param props the properties
 * @param props.text an approved Markdown text in place of the notice of the account creation, for
 *   example the supplement of the reset (003 FR-021)
 * @returns the section
 */
export function PrivacyNotice({ text = notice }: { readonly text?: string }): React.JSX.Element {
  return (
    <section className="privacy-notice">
      {parseNotice(text).map((block, index) => render(block, index))}
    </section>
  );
}
