import React from 'react';
import { parseMarkdownBlocks, type InlineToken } from '../advisor';

interface MarkdownTextProps {
  content: string;
}

function renderInlineTokens(tokens: InlineToken[], keyPrefix: string) {
  return tokens.map((token, idx) => {
    const key = `${keyPrefix}-${idx}`;
    switch (token.type) {
      case 'bold':
        return (
          <strong key={key} className="font-bold text-[var(--text-primary)]">
            {token.value}
          </strong>
        );
      case 'code':
        return (
          <code
            key={key}
            className="rounded bg-[var(--bg)] px-1 py-0.5 font-mono text-[12px] text-[var(--accent)]"
          >
            {token.value}
          </code>
        );
      case 'link':
        return (
          <a
            key={key}
            href={token.href}
            target="_blank"
            rel="noopener noreferrer"
            className="underline decoration-[var(--accent)]/60 underline-offset-2 text-[var(--accent)] hover:brightness-110"
          >
            {token.label}
          </a>
        );
      default:
        return <React.Fragment key={key}>{token.value}</React.Fragment>;
    }
  });
}

export const MarkdownText: React.FC<MarkdownTextProps> = ({ content }) => {
  const blocks = parseMarkdownBlocks(content);

  return (
    <div className="flex flex-col gap-2 text-[13.5px] leading-relaxed text-[var(--text-primary)]">
      {blocks.map((block, bIdx) => {
        const key = `block-${bIdx}`;
        if (block.type === 'heading') {
          return (
            <h4
              key={key}
              className="mt-1 text-[14px] font-bold text-[var(--accent)]"
            >
              {renderInlineTokens(block.tokens, key)}
            </h4>
          );
        }
        if (block.type === 'ul') {
          return (
            <ul key={key} className="list-disc space-y-1 pl-5">
              {block.items.map((item, iIdx) => (
                <li key={`${key}-li-${iIdx}`}>
                  {renderInlineTokens(item, `${key}-li-${iIdx}`)}
                </li>
              ))}
            </ul>
          );
        }
        if (block.type === 'ol') {
          return (
            <ol key={key} className="list-decimal space-y-1 pl-5">
              {block.items.map((item, iIdx) => (
                <li key={`${key}-ol-${iIdx}`}>
                  {renderInlineTokens(item, `${key}-ol-${iIdx}`)}
                </li>
              ))}
            </ol>
          );
        }
        return (
          <p key={key}>{renderInlineTokens(block.tokens, key)}</p>
        );
      })}
    </div>
  );
};
