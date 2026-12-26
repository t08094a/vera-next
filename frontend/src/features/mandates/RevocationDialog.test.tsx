/**
 * Tests of the revocation dialog (030 tasks.md T016, T031; FR-001 to FR-003, FR-012;
 * contracts/ui.md: Dialoge).
 */
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { expectPageLocked, renderAbovePage } from '../../test/behindDialog';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { holdAnswer, stubServer } from '../../test/session';
import type { Recorded } from './lettersApi';
import { RevocationDialog } from './RevocationDialog';

/** Path of the revocation. */
const REVOKE = `POST /api/mandates/${MANDATE_ID}/termination/revocation`;

/** Path of the letter of the revocation of the second termination. */
const LETTER = `PUT /api/mandates/${MANDATE_ID}/terminations/2/letters/revocation?version=3`;

/** The terminated mandate; its termination is the second one. */
const TERMINATED = testMandate({
  termination: {
    number: 2,
    kind: 'ORDINARY',
    receivedOn: '2026-03-10',
    endsOn: '2026-12-31',
    letter: null,
  },
});

/** Callbacks of a rendered dialog. */
interface Callbacks {
  readonly done: (recorded: Recorded) => void;
  readonly cancel: () => void;
}

/**
 * Renders the dialog.
 *
 * @returns the callbacks
 */
function renderDialog(): Callbacks {
  const callbacks = { done: vi.fn(), cancel: vi.fn() };
  render(
    <RevocationDialog mandate={TERMINATED} onDone={callbacks.done} onCancel={callbacks.cancel} />,
  );
  return callbacks;
}

/**
 * Enters the receipt and confirms.
 *
 * @param date the ISO date
 */
async function revoke(date: string): Promise<void> {
  fireEvent.change(screen.getByLabelText('Eingang der Rücknahme'), { target: { value: date } });
  await userEvent.click(screen.getByRole('button', { name: 'Kündigung zurücknehmen' }));
}

describe('RevocationDialog', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('nennt Mandat, Folgen und Schriftform und beginnt beim Termin', () => {
    stubServer({});
    renderDialog();

    const dialog = screen.getByRole('dialog', { name: 'Kündigung zurücknehmen' });
    expect(dialog).toHaveTextContent('10042');
    expect(dialog).toHaveTextContent('Erika Mustermann');
    expect(dialog).toHaveTextContent('Eine Rücknahme gilt nur schriftlich.');
    expect(dialog).toHaveTextContent('Das Vertragsende entfällt; das Mandat bleibt aktiv.');
    const receipt = screen.getByLabelText('Eingang der Rücknahme');
    expect(receipt).toHaveFocus();
    expect(receipt).toHaveAccessibleDescription(/frühester Eingang bei der Vertrauensperson/);
  });

  it('steht über der gesperrten Seite; die Rücknahme ist umkehrbar (031 FR-011, FR-012)', () => {
    stubServer({});
    renderAbovePage(<RevocationDialog mandate={TERMINATED} onDone={vi.fn()} onCancel={vi.fn()} />);

    expectPageLocked(screen.getByRole('dialog', { name: 'Kündigung zurücknehmen' }));
    expect(screen.getByRole('button', { name: 'Kündigung zurücknehmen' })).toHaveClass('primary', {
      exact: true,
    });
  });

  it('erfasst ohne Termin nichts und verknüpft die Meldung mit dem Feld', async () => {
    const requests = stubServer({});
    const { done } = renderDialog();

    await userEvent.click(screen.getByRole('button', { name: 'Kündigung zurücknehmen' }));

    const receipt = screen.getByLabelText('Eingang der Rücknahme');
    expect(receipt).toHaveAccessibleDescription(/Bitte das Eingangsdatum angeben\./);
    expect(receipt).toBeInvalid();
    expect(receipt).toHaveFocus();
    expect(requests).toEqual([]);
    expect(done).not.toHaveBeenCalled();
  });

  it('zeigt einen abgewiesenen Termin am Feld, andere Gründe nicht', async () => {
    stubServer({
      [REVOKE]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'receivedOn', code: 'BEFORE_TERMINATION' }],
        },
      },
    });
    renderDialog();

    await revoke('2026-03-09');

    const receipt = screen.getByLabelText('Eingang der Rücknahme');
    await waitFor(() => {
      expect(receipt).toBeInvalid();
    });
    expect(receipt).toHaveAccessibleDescription(/nicht vor dem Eingang der Kündigung/);

    vi.unstubAllGlobals();
    stubServer({ [REVOKE]: { status: 409, body: { status: 409, code: 'NOT_TERMINATED' } } });
    await revoke('2026-04-02');

    expect(await screen.findByText('Das Mandat ist nicht gekündigt.')).toBeVisible();
    expect(receipt).toBeValid();
  });

  it('erfasst zuerst die Rücknahme und legt dann das Schreiben mit der neuen Version ab', async () => {
    const stored = testMandate({ version: 4 });
    const requests = stubServer({
      [REVOKE]: { status: 200, body: testMandate({ version: 3 }) },
      [LETTER]: { status: 200, body: stored },
    });
    const { done } = renderDialog();
    await userEvent.upload(
      screen.getByLabelText('Rücknahmeschreiben (freiwillig)'),
      new File(['%PDF-1.7'], 'scan.pdf', { type: 'application/pdf' }),
    );
    await screen.findByText('Gewählt: scan.pdf');

    await revoke('2026-04-02');

    await waitFor(() => {
      expect(done).toHaveBeenCalledWith({ mandate: stored });
    });
    expect(requests.map((request) => request.call)).toEqual([REVOKE, LETTER]);
  });

  it('bricht mit Schaltfläche und Escape ab, ohne etwas zu senden', async () => {
    const requests = stubServer({});
    const { cancel } = renderDialog();

    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));
    await userEvent.keyboard('{Escape}');

    expect(cancel).toHaveBeenCalledTimes(2);
    expect(requests).toEqual([]);
  });

  it('lässt sich während des Sendens nicht abbrechen, nach einer Ablehnung wieder', async () => {
    stubServer({ [REVOKE]: { status: 409, body: { status: 409, code: 'STALE_VERSION' } } });
    const release = holdAnswer(REVOKE);
    const { cancel } = renderDialog();

    await revoke('2026-04-02');
    expect(screen.getByText('Wird gespeichert …')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Abbrechen' })).toBeDisabled();
    fireEvent.keyDown(screen.getByRole('dialog'), { key: 'Escape' });
    expect(cancel).not.toHaveBeenCalled();

    release();
    expect(await screen.findByText(/inzwischen geändert/)).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));
    expect(cancel).toHaveBeenCalledOnce();
  });
});
