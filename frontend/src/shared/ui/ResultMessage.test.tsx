/**
 * Tests of the message after an action of the administration (031 tasks.md T065, FR-009).
 */
import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { refused, ResultMessage, succeeded } from './ResultMessage';

describe('ResultMessage', () => {
  it.each([
    [succeeded('Der Code wurde widerrufen.'), 'success'],
    [refused('Der Code ist nicht mehr offen.'), 'failure'],
  ])('unterscheidet Erfolg und Fehler: %o', (result, kind) => {
    render(<ResultMessage result={result} />);

    expect(screen.getByRole('status')).toHaveTextContent(result.text);
    expect(screen.getByRole('status')).toHaveClass(kind, { exact: true });
  });

  it('zeigt ohne Meldung nichts', () => {
    render(<ResultMessage result={undefined} />);

    expect(screen.queryByRole('status')).toBeNull();
  });
});
