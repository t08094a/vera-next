/**
 * Tests of the warning before the end of the session (025 FR-013, US3).
 */
import { act, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { navigation } from '../shared/api/client';
import { stubServer } from '../test/session';
import { FLUSH_EVENT } from '../features/drafts/useDraft';
import { CHECK_MS, INACTIVITY_MS, sessionActivity } from './SessionContext';
import { remainingText, SessionExpiryWarning } from './SessionExpiryWarning';

/** Fixed start time of the tests. */
const NOW = new Date('2026-12-23T12:00:00Z').getTime();

beforeEach(() => {
  vi.useFakeTimers({
    toFake: ['setInterval', 'clearInterval', 'setTimeout', 'clearTimeout', 'Date'],
  });
  vi.setSystemTime(NOW);
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe('SessionExpiryWarning', () => {
  it('zeigt nichts, solange mehr als zwei Minuten bleiben', () => {
    sessionActivity.lastRequest = NOW;
    render(<SessionExpiryWarning sessionEndsAt="2026-12-23T20:00:00Z" />);

    expect(screen.queryByRole('alertdialog')).toBeNull();
  });

  it('warnt zwei Minuten vor dem Ende wegen Inaktivität und verlängert die Sitzung', async () => {
    const requests = stubServer({
      'GET /api/auth/session': { status: 200, body: { step: 'AUTHENTICATED' } },
    });
    sessionActivity.lastRequest = NOW - (INACTIVITY_MS - CHECK_MS) + 119_000;
    render(<SessionExpiryWarning sessionEndsAt="2026-12-23T20:00:00Z" />);

    const dialog = screen.getByRole('alertdialog', { name: 'Sitzung endet bald' });
    expect(dialog).toHaveTextContent('Ihre Sitzung endet in 1:59 Minuten.');
    expect(screen.getByRole('button', { name: 'Sitzung verlängern' })).toHaveFocus();
    await act(async () => {
      await vi.advanceTimersByTimeAsync(1000);
    });
    expect(dialog).toHaveTextContent('1:58');

    await act(async () => {
      screen.getByRole('button', { name: 'Sitzung verlängern' }).click();
      await vi.advanceTimersByTimeAsync(0);
    });

    expect(requests.map((r) => r.call)).toContain('GET /api/auth/session');
    expect(screen.queryByRole('alertdialog')).toBeNull();
  });

  it('warnt vor der harten Grenze ohne Verlängerung und sichert die Entwürfe sofort', async () => {
    const flush = vi.fn();
    window.addEventListener(FLUSH_EVENT, flush);
    const toLogin = vi.spyOn(navigation, 'toLogin').mockImplementation(() => undefined);
    sessionActivity.lastRequest = NOW;
    render(
      <SessionExpiryWarning sessionEndsAt={new Date(NOW + CHECK_MS + 90_000).toISOString()} />,
    );

    expect(screen.getByRole('alertdialog')).toHaveTextContent(
      'Ihre Sitzung endet in 1:30 Minuten und kann nicht verlängert werden.',
    );
    expect(screen.queryByRole('button', { name: 'Sitzung verlängern' })).toBeNull();
    expect(flush).toHaveBeenCalledOnce();

    await act(async () => {
      screen.getByRole('button', { name: 'Verstanden' }).click();
      await vi.advanceTimersByTimeAsync(0);
    });
    expect(screen.queryByRole('alertdialog')).toBeNull();

    await act(async () => {
      await vi.advanceTimersByTimeAsync(91_000);
    });
    expect(toLogin).toHaveBeenCalledWith(true);
    window.removeEventListener(FLUSH_EVENT, flush);
  });

  it('kündigt die Restzeit nur zu Beginn, bei 60 und bei 10 Sekunden an', async () => {
    sessionActivity.lastRequest = NOW - (INACTIVITY_MS - CHECK_MS) + 62_000;
    const { container } = render(<SessionExpiryWarning sessionEndsAt={null} />);
    /**
     * The text of the live region.
     *
     * @returns the announced text
     */
    const live = (): string =>
      container.ownerDocument.querySelector('[aria-live]')?.textContent ?? '';

    expect(live()).toContain('1:02');
    await act(async () => {
      await vi.advanceTimersByTimeAsync(1000);
    });
    expect(live()).toContain('1:02');
    await act(async () => {
      await vi.advanceTimersByTimeAsync(1000);
    });
    expect(live()).toContain('1:00');
  });

  it('formatiert die Restzeit', () => {
    expect(remainingText(119)).toBe('1:59');
    expect(remainingText(9)).toBe('0:09');
  });
});
