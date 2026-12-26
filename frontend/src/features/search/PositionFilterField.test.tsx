/** The field of the filter with its messages (029 FR-003, FR-006, FR-017; contracts/ui.md; T009). */
import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { PositionFilterField } from './PositionFilterField';
import { FILTER_DELAY_MS } from './filterTerm';
import { usePositionFilter, type FilteredState } from './usePositionFilter';

/** Two positions, one of them a plough. */
const STATE: FilteredState = {
  positions: ['Pflug', 'Egge'].map((title, index) => ({
    id: String(index).repeat(22),
    kind: 'GENERAL',
    insuredSum: 'deadStock',
    title,
    amount: '1.00',
    quantity: '1',
    value: '1.00',
    hasPhoto: false,
  })),
  positionGroups: [],
  buildings: [],
};

/**
 * The field with its state.
 *
 * @returns the field
 */
function Field(): React.JSX.Element {
  return <PositionFilterField filter={usePositionFilter(STATE)} sumsNote />;
}

/**
 * Types a term and waits.
 *
 * @param text the term
 */
function type(text: string): void {
  fireEvent.change(screen.getByLabelText('Positionsliste filtern'), { target: { value: text } });
  act(() => {
    vi.advanceTimersByTime(FILTER_DELAY_MS);
  });
}

beforeEach(() => {
  vi.useFakeTimers();
});

afterEach(() => {
  vi.useRealTimers();
});

describe('PositionFilterField', () => {
  it('schlägt keine frühere Eingabe vor und erklärt sich am Feld', () => {
    render(<Field />);
    const field = screen.getByLabelText('Positionsliste filtern');
    expect(field).toHaveAttribute('autocomplete', 'off');
    expect(field).toHaveAccessibleDescription(/nur passende Positionen dieser Liste/);
    expect(screen.queryByRole('button', { name: 'Filter zurücksetzen' })).toBeNull();
  });

  it('sagt die Anzahl erst nach der Eingabe an, in einer immer vorhandenen Statuszeile', () => {
    render(<Field />);
    const status = screen.getByRole('status');
    expect(status).toBeEmptyDOMElement();
    fireEvent.change(screen.getByLabelText('Positionsliste filtern'), {
      target: { value: 'pflug' },
    });
    expect(status).toBeEmptyDOMElement();
    act(() => {
      vi.advanceTimersByTime(FILTER_DELAY_MS);
    });
    expect(screen.getByRole('status')).toBe(status);
    expect(status).toHaveTextContent('1 von 2 Positionen. Die Summen gelten für alle Positionen.');
  });

  it('nennt den Grund am Feld', () => {
    render(<Field />);
    type('p');
    const field = screen.getByLabelText('Positionsliste filtern');
    expect(field).toHaveAttribute('aria-invalid', 'true');
    expect(field).toHaveAccessibleDescription(/Bitte mindestens 2 Zeichen eingeben/);
  });

  it('sagt, dass nichts passt, und setzt mit Fokus im Feld zurück', () => {
    render(<Field />);
    type('mähdrescher');
    expect(screen.getByRole('status')).toHaveTextContent(
      'Keine Position passt zum Filter (0 von 2 Positionen).',
    );
    fireEvent.click(screen.getByRole('button', { name: 'Filter zurücksetzen' }));
    const field = screen.getByLabelText('Positionsliste filtern');
    expect(field).toHaveValue('');
    expect(field).toHaveFocus();
    expect(screen.getByRole('status')).toBeEmptyDOMElement();
  });
});
