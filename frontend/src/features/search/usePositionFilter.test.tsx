/** State of the filter of a list of positions (029 FR-003, FR-004, FR-013, FR-015; T007). */
import { act, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Position } from '../mandates/positionsApi';
import { FILTER_DELAY_MS } from './filterTerm';
import { usePositionFilter, type FilteredState } from './usePositionFilter';

/**
 * A position.
 *
 * @param id a letter for the ID
 * @param title the title
 * @returns the position
 */
function position(id: string, title: string): Position {
  return {
    id: id.repeat(22),
    kind: 'GENERAL',
    insuredSum: 'deadStock',
    title,
    amount: '1.00',
    quantity: '1',
    value: '1.00',
    hasPhoto: false,
  };
}

/** Two positions without groups. */
const STATE = {
  positions: [position('a', 'Pflug'), position('b', 'Egge')],
  positionGroups: [],
  buildings: [],
} satisfies FilteredState;

/** What the page passes to the hook. */
interface PageProps {
  /** The shown state. */
  readonly state: FilteredState;
  /** The opened position. */
  readonly targetId?: string;
  /** The jump. */
  readonly targetKey?: string;
}

/**
 * Renders the hook.
 *
 * @param state the shown state
 * @returns the hook and a function that types and waits
 */
function filterOf(state: FilteredState = STATE) {
  const initialProps: PageProps = { state };
  const view = renderHook(
    (props: PageProps) =>
      usePositionFilter(props.state, { id: props.targetId, key: props.targetKey }),
    { initialProps },
  );
  /**
   * Types a text and waits.
   *
   * @param text the content of the field
   * @param wait the time to wait
   */
  const type = (text: string, wait = FILTER_DELAY_MS): void => {
    act(() => {
      view.result.current.setText(text);
    });
    act(() => {
      vi.advanceTimersByTime(wait);
    });
  };
  return { ...view, type };
}

beforeEach(() => {
  vi.useFakeTimers();
});

afterEach(() => {
  vi.useRealTimers();
});

describe('usePositionFilter', () => {
  it('wirkt erst nach der letzten Eingabe und höchstens eine halbe Sekunde später', () => {
    const { result, type } = filterOf();
    expect(FILTER_DELAY_MS).toBeLessThanOrEqual(500);
    type('pf', FILTER_DELAY_MS - 1);
    expect(result.current.text).toBe('pf');
    expect(result.current.active).toBe(false);
    type('pflug', FILTER_DELAY_MS - 1);
    expect(result.current.active).toBe(false);
    act(() => {
      vi.advanceTimersByTime(1);
    });
    expect(result.current.active).toBe(true);
    expect(result.current.count).toBe(1);
    expect(result.current.shows('a'.repeat(22))).toBe(true);
    expect(result.current.shows('b'.repeat(22))).toBe(false);
  });

  it.each([
    ['ein Zeichen', 'p', /mindestens 2/],
    ['101 Zeichen', 'p'.repeat(101), /höchstens 100/],
    ['nur Satzzeichen', ' -/. ', /Buchstaben oder Ziffern/],
    ['unsichtbares Leerzeichen', 'pf\u200blug', /Buchstaben oder Ziffern/],
    ['weiches Trennzeichen', 'pf\u00adlug', /Buchstaben oder Ziffern/],
    ['Steuerzeichen', 'pf\u0007lug', /Buchstaben oder Ziffern/],
    ['Zahlzeichen, die der Vergleich nicht zählt', '〇〇', /Buchstaben oder Ziffern/],
  ])('filtert nicht und nennt den Grund: %s', (_name, text, reason) => {
    const { result, type } = filterOf();
    type(text);
    expect(result.current.active).toBe(false);
    expect(result.current.problem).toMatch(reason);
    expect(result.current.shows('b'.repeat(22))).toBe(true);
  });

  it.each(['', '   '])('ein leeres Feld ist kein Fehler: „%s“', (text) => {
    const { result, type } = filterOf();
    type(text);
    expect(result.current.active).toBe(false);
    expect(result.current.problem).toBeUndefined();
  });

  it('nimmt 2 und 100 Zeichen an', () => {
    const { result, type } = filterOf();
    type(' pf ');
    expect(result.current.active).toBe(true);
    type('p'.repeat(100));
    expect(result.current.active).toBe(true);
    expect(result.current.count).toBe(0);
  });

  it('nimmt Zahlzeichen an, aus denen der Vergleich Buchstaben macht', () => {
    const { result, type } = filterOf({ ...STATE, positions: [position('a', 'Typ VIII')] });
    type('Ⅷ');
    // One character is too short, as for the search.
    expect(result.current.problem).toMatch(/mindestens 2/);
    type('ⅧⅧ');
    expect(result.current.problem).toBeUndefined();
    expect(result.current.count).toBe(0);
    type('typ Ⅷ');
    expect(result.current.count).toBe(1);
  });

  it('wertet geänderte Positionen mit demselben Begriff aus', () => {
    const { result, rerender, type } = filterOf();
    type('pflug');
    rerender({ state: { ...STATE, positions: [...STATE.positions, position('c', 'Pflug neu')] } });
    expect(result.current.count).toBe(2);
    expect(result.current.total).toBe(3);
  });

  it('zurücksetzen wirkt sofort, auch gegen eine wartende Eingabe', () => {
    const { result, type } = filterOf();
    type('pflug');
    type('egge', 10);
    act(() => {
      result.current.reset();
    });
    expect(result.current.text).toBe('');
    expect(result.current.active).toBe(false);
    act(() => {
      vi.advanceTimersByTime(FILTER_DELAY_MS * 2);
    });
    expect(result.current.active).toBe(false);
  });

  it('ist leer, wenn der Browser die Seite aus seinem Zwischenspeicher holt', () => {
    const { result, type } = filterOf();
    type('pflug');
    act(() => {
      window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: false }));
    });
    expect(result.current.active).toBe(true);
    act(() => {
      window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true }));
    });
    expect(result.current.text).toBe('');
    expect(result.current.active).toBe(false);
  });

  it('ein Sprung zu einer ausgeblendeten Position setzt zurück, späteres Tippen nicht', () => {
    const { result, rerender, type } = filterOf();
    const hidden = 'b'.repeat(22);
    type('pflug');
    rerender({ state: STATE, targetId: 'a'.repeat(22), targetKey: 'one' });
    expect(result.current.active).toBe(true);
    rerender({ state: STATE, targetId: hidden, targetKey: 'two' });
    expect(result.current.text).toBe('');
    expect(result.current.shows(hidden)).toBe(true);
    type('pflug');
    expect(result.current.shows(hidden)).toBe(false);
    rerender({ state: STATE, targetId: hidden, targetKey: 'three' });
    expect(result.current.shows(hidden)).toBe(true);
  });

  it('ein Sprung bei wartender Eingabe leert nur, was die Position ausblenden würde', () => {
    const { result, rerender, type } = filterOf();
    const target = 'b'.repeat(22);
    type('pflug', 10);
    rerender({ state: STATE, targetId: target, targetKey: 'one' });
    act(() => {
      vi.advanceTimersByTime(FILTER_DELAY_MS * 2);
    });
    expect(result.current.text).toBe('');
    expect(result.current.shows(target)).toBe(true);
    type('egge', 10);
    rerender({ state: STATE, targetId: target, targetKey: 'two' });
    act(() => {
      vi.advanceTimersByTime(FILTER_DELAY_MS);
    });
    expect(result.current.text).toBe('egge');
    expect(result.current.active).toBe(true);
    expect(result.current.shows(target)).toBe(true);
  });
});
