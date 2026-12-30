/** Tests of the check data of an opened link (047 FR-007, FR-019; plan T-P7). */
import { act, renderHook } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { hasPendingCheck, takePendingCheck, usePendingCheck, watchCheckLink } from './checkLink';

/** Invented check data. */
const DATA = '10042.3.8D7B939A1BBE3AAEE08B822D64D4E576';

/** Stops the watcher of a test. */
let stop: (() => void) | undefined;

afterEach(() => {
  stop?.();
  stop = undefined;
  takePendingCheck();
  window.history.replaceState(null, '', '/');
});

describe('watchCheckLink', () => {
  it('übernimmt die Prüfdaten, entfernt sie aus der Adresse und gibt sie einmal heraus', () => {
    window.history.replaceState({ idx: 0 }, '', `/pruefung#${DATA}`);
    const entries = window.history.length;

    stop = watchCheckLink();

    expect(window.location.href).not.toContain('#');
    expect(window.location.pathname).toBe('/pruefung');
    expect(window.history.state).toEqual({ idx: 0 });
    expect(window.history.length).toBe(entries);
    expect(hasPendingCheck()).toBe(true);
    expect(takePendingCheck()).toBe(DATA);
    expect(hasPendingCheck()).toBe(false);
    expect(takePendingCheck()).toBeUndefined();
  });

  it('schreibt nichts in den Speicher des Browsers', () => {
    const write = vi.spyOn(Storage.prototype, 'setItem');
    window.history.replaceState(null, '', `/pruefung#${DATA}`);

    stop = watchCheckLink();

    expect(write).not.toHaveBeenCalled();
    expect(document.cookie).not.toContain(DATA);
  });

  it('übernimmt auch einen Link, der in derselben Seite geöffnet wird, bis zum Ende', () => {
    window.history.replaceState(null, '', '/pruefung');
    stop = watchCheckLink();
    const { result } = renderHook(() => usePendingCheck());
    expect(result.current).toBe(false);

    window.history.replaceState(null, '', `/pruefung#${DATA}`);
    act(() => {
      window.dispatchEvent(new Event('hashchange'));
    });
    expect(result.current).toBe(true);
    act(() => {
      takePendingCheck();
    });
    expect(result.current).toBe(false);

    stop();
    window.history.replaceState(null, '', `/pruefung#${DATA}`);
    window.dispatchEvent(new Event('hashchange'));
    expect(hasPendingCheck()).toBe(false);
  });

  it.each(['/pruefung', '/pruefung#', `/mandate#${DATA}`])('übernimmt nichts aus %s', (address) => {
    window.history.replaceState(null, '', address);

    stop = watchCheckLink();

    expect(hasPendingCheck()).toBe(false);
  });
});
