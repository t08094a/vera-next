/**
 * Tests of the warning before the end of the session (025 FR-013, US3).
 */
import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { navigation } from '../shared/api/client';
import { Modal } from '../shared/ui/Modal';
import { stubServer } from '../test/session';
import { FLUSH_EVENT } from '../features/drafts/useDraft';
import { CHECK_MS, INACTIVITY_MS, sessionActivity } from './SessionContext';
import { remainingText, SessionExpiryWarning, WARNING_MS } from './SessionExpiryWarning';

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

/**
 * Renders a page with the warning beside it, as in the application, five seconds before the warning.
 *
 * @param page the page
 */
function renderWithPage(page: React.JSX.Element): void {
  stubServer({
    'GET /api/auth/session': { status: 200, body: { step: 'AUTHENTICATED' } },
  });
  sessionActivity.lastRequest = NOW - (INACTIVITY_MS - CHECK_MS) + WARNING_MS + 5000;
  render(
    <>
      <main>{page}</main>
      <SessionExpiryWarning sessionEndsAt={null} />
    </>,
  );
}

/** Lets the time pass until the warning appears. */
async function untilWarning(): Promise<void> {
  await act(async () => {
    await vi.advanceTimersByTimeAsync(6000);
  });
  expect(screen.getByRole('alertdialog', { name: 'Sitzung endet bald' })).toBeVisible();
}

/** Extends the session, which closes the warning. */
async function extend(): Promise<void> {
  await act(async () => {
    screen.getByRole('button', { name: 'Sitzung verlängern' }).click();
    await vi.advanceTimersByTimeAsync(0);
  });
  expect(screen.queryByRole('alertdialog', { name: 'Sitzung endet bald' })).toBeNull();
}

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

  describe('über der Seite (031 FR-011)', () => {
    it('bleibt bei offenem Dialog bedienbar; Dialog, Eingabe und Sperre bleiben', async () => {
      renderWithPage(
        <>
          <button type="button">Dahinter</button>
          <Modal title="Kündigung">
            <label>
              Datum
              <input />
            </label>
          </Modal>
        </>,
      );
      const field = screen.getByLabelText('Datum');
      field.focus();
      fireEvent.change(field, { target: { value: '31.12.2026' } });

      await untilWarning();
      const button = screen.getByRole('button', { name: 'Sitzung verlängern' });
      expect(button).toHaveFocus();
      expect(button.closest('[inert]')).toBeNull();
      expect(screen.getByRole('button', { name: 'Dahinter' })).toHaveAttribute('inert');

      await extend();
      expect(screen.getByRole('dialog', { name: 'Kündigung' })).toBeVisible();
      expect(field).toHaveValue('31.12.2026');
      expect(field).toHaveFocus();
      expect(screen.getByRole('button', { name: 'Dahinter' })).toHaveAttribute('inert');
    });

    it('sperrt und verdunkelt die Seite nicht', async () => {
      renderWithPage(<button type="button">Speichern</button>);

      await untilWarning();

      expect(document.querySelector('[inert]')).toBeNull();
      expect(document.querySelector('.modal-backdrop')).toBeNull();
      expect(screen.getByRole('alertdialog')).not.toHaveAttribute('aria-modal');
    });

    it('gibt den Fokus ohne Scrollen zurück', async () => {
      renderWithPage(<button type="button">Speichern</button>);
      const button = screen.getByRole('button', { name: 'Speichern' });
      button.focus();
      await untilWarning();
      const focus = vi.spyOn(button, 'focus');

      await extend();

      expect(button).toHaveFocus();
      expect(focus).toHaveBeenCalledWith({ preventScroll: true });
    });

    it('gibt den Fokus nie an eine endgültige Aktion zurück', async () => {
      renderWithPage(
        <Modal title="Mandat löschen">
          <button type="button" className="danger">
            Endgültig löschen
          </button>
        </Modal>,
      );
      screen.getByRole('button', { name: 'Endgültig löschen' }).focus();
      await untilWarning();

      await extend();

      expect(screen.getByRole('heading', { name: 'Mandat löschen' })).toHaveFocus();
    });

    it('setzt keinen Fokus, wenn vorher keiner gesetzt war, damit nichts springt', async () => {
      renderWithPage(<h1>Mandat</h1>);
      await untilWarning();

      await extend();

      expect(document.body).toHaveFocus();
    });
  });

  it('formatiert die Restzeit', () => {
    expect(remainingText(119)).toBe('1:59');
    expect(remainingText(9)).toBe('0:09');
  });
});
