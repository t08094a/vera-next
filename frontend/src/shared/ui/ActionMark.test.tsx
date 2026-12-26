/**
 * Tests of the mark of open actions (031 FR-007, FR-014, research R10).
 */
import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { ActionMark } from './ActionMark';

describe('ActionMark', () => {
  it('nennt die offene Aktion im Namen des Eintrags, für Screenreader immer', () => {
    render(
      <a href="/verwaltung/aufbewahrung">
        Aufbewahrung
        <ActionMark />
      </a>,
    );

    expect(screen.getByRole('link', { name: 'Aufbewahrung (Aktion erforderlich)' })).toBeVisible();
  });

  it('zeigt das Zeichen „!“, das Screenreader nicht vorlesen', () => {
    render(<ActionMark />);

    const sign = screen.getByText('!');
    expect(sign).toHaveAttribute('aria-hidden', 'true');
    expect(sign).toHaveClass('action-mark');
  });

  it('kennzeichnet den Text, damit ihn Zeiger und Tastaturfokus einblenden', () => {
    render(<ActionMark />);

    expect(screen.getByText('(Aktion erforderlich)')).toHaveClass('action-text');
  });
});
