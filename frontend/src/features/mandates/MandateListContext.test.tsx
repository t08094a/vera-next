/**
 * Tests of the choice of the mandate list (028 FR-007, FR-013, FR-017, SC-007; data-model.md:
 * Listenauswahl; tasks.md T032).
 */
import { act, renderHook } from '@testing-library/react';
import type { ReactNode } from 'react';
import { describe, expect, it, vi } from 'vitest';
import {
  MandateListProvider,
  useMandateListSelection,
  type MandateListSelection,
} from './MandateListContext';

/** The choice of a fresh window. */
const DEFAULT = {
  text: '',
  request: { query: '', status: 'RUNNING', sort: 'MANDATE_NUMBER', direction: 'ASC', page: 0 },
};

/** A window of the application. */
interface Opened {
  /** The current choice. */
  readonly now: () => MandateListSelection;
  /** Changes the account. */
  readonly login: (account: string | undefined) => void;
}

/**
 * Uses the choice of an account.
 *
 * @returns the current choice and a way to change the account
 */
function open(): Opened {
  let account: string | undefined = 'vp.a';
  /**
   * The frame of the application.
   *
   * @param props the properties
   * @param props.children the page
   * @returns the frame
   */
  const Frame = ({ children }: { readonly children: ReactNode }): React.JSX.Element => (
    <MandateListProvider account={account}>{children}</MandateListProvider>
  );
  const { result, rerender } = renderHook(() => useMandateListSelection(), { wrapper: Frame });
  /**
   * The current choice.
   *
   * @returns the choice
   */
  const now = (): MandateListSelection => result.current;
  /**
   * Changes the account.
   *
   * @param next the account, or undefined after the logout
   */
  const login = (next: string | undefined): void => {
    account = next;
    rerender();
  };
  return { now, login };
}

/**
 * Changes everything.
 *
 * @param selection the choice
 */
function chooseAll(selection: MandateListSelection): void {
  act(() => {
    selection.setText('huber ');
    selection.select({ query: 'huber', status: 'ALL', sort: 'CITY', direction: 'DESC' });
    selection.select({ page: 2 });
  });
}

describe('MandateListProvider', () => {
  it('beginnt mit laufenden Mandaten nach Mandatsnummer', () => {
    expect(open().now().choice).toEqual(DEFAULT);
  });

  it.each([
    ['Begriff', { query: 'maier' }],
    ['Status', { status: 'ARCHIVED' }],
    ['Sortierung', { sort: 'STATUS', direction: 'ASC' }],
  ] as const)('beginnt nach Änderung von %s auf der ersten Seite', (_name, change) => {
    const { now } = open();
    chooseAll(now());
    expect(now().choice.request.page).toBe(2);

    act(() => {
      now().select(change);
    });

    expect(now().choice.request).toEqual({
      query: 'huber',
      status: 'ALL',
      sort: 'CITY',
      direction: 'DESC',
      page: 0,
      ...change,
    });
  });

  it('setzt Begriff, Status und Seite zurück, nicht die Sortierung', () => {
    const { now } = open();
    chooseAll(now());

    act(() => {
      now().reset();
    });

    expect(now().choice).toEqual({
      text: '',
      request: { ...DEFAULT.request, sort: 'CITY', direction: 'DESC' },
    });
  });

  it.each([['anderem Konto', 'vp.b'] as const, ['Abmelden', undefined] as const])(
    'beginnt nach %s von vorn, auch bei erneuter Anmeldung',
    (_name, next) => {
      const { now, login } = open();
      chooseAll(now());

      login(next);
      expect(now().choice).toEqual(DEFAULT);

      login('vp.a');
      expect(now().choice).toEqual(DEFAULT);
    },
  );

  it('schreibt nichts in Adresse, Verlauf und Speicher des Browsers', () => {
    const before = { address: window.location.href, state: JSON.stringify(window.history.state) };
    const store = vi.spyOn(Storage.prototype, 'setItem');
    const { now } = open();

    chooseAll(now());

    expect(store).not.toHaveBeenCalled();
    expect(window.location.href).toBe(before.address);
    expect(JSON.stringify(window.history.state)).toBe(before.state);
    store.mockRestore();
  });

  it('verlangt den Rahmen der Anwendung', () => {
    const silent = vi.spyOn(console, 'error').mockImplementation(() => undefined);
    expect(() => renderHook(() => useMandateListSelection())).toThrow(/MandateListProvider/);
    silent.mockRestore();
  });
});
