/**
 * Tests of the objection (tasks.md T100; FR-068, FR-072; contracts/ui.md).
 */
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { expectPageLocked, renderAbovePage } from '../../test/behindDialog';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
import { MandateDetailPage } from './MandateDetailPage';
import { ObjectionDialog } from './ObjectionDialog';

/** Path of the objection. */
const OBJECTION = `POST /api/mandates/${MANDATE_ID}/objection`;

/** A mandate with handover. */
const HANDED_OVER = testMandate({ objectionPossibleUntil: '2026-12-10' });

/** Enters the receipt and goes on to the confirmation. */
async function toConfirmation(): Promise<void> {
  fireEvent.change(screen.getByLabelText('Eingang des Widerspruchs'), {
    target: { value: '2026-11-25' },
  });
  await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
}

describe('ObjectionDialog', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('bietet den Widerspruch nur bei objectionPossibleUntil', async () => {
    stubServer({ [`GET /api/mandates/${MANDATE_ID}`]: { status: 200, body: HANDED_OVER } });
    const router = createMemoryRouter([{ path: '/mandate/:id', element: <MandateDetailPage /> }], {
      initialEntries: [`/mandate/${MANDATE_ID}`],
    });
    render(<RouterProvider router={router} />);

    expect(await screen.findByRole('button', { name: 'Widerspruch erfassen' })).toBeVisible();
  });

  it('fragt mit Mandatsnummer, Versicherungsnehmer, Frist und Folgen nach', async () => {
    const done = vi.fn();
    const requests = stubServer({ [OBJECTION]: { status: 204 } });
    render(<ObjectionDialog mandate={HANDED_OVER} onDone={done} onCancel={vi.fn()} />);
    expect(screen.getByLabelText('Eingang des Widerspruchs')).toHaveAccessibleDescription(
      /frühester Eingang/,
    );

    await toConfirmation();

    const dialog = screen.getByRole('alertdialog');
    expect(dialog).toHaveTextContent('10042');
    expect(dialog).toHaveTextContent('Erika Mustermann');
    expect(dialog).toHaveTextContent('10.12.2026');
    expect(dialog).toHaveTextContent('25.11.2026');
    expect(dialog).toHaveTextContent(/unwiderruflich entfernt/);
    expect(requests).toHaveLength(0);
    await userEvent.click(screen.getByRole('button', { name: 'Widerspruch erfassen und löschen' }));
    await waitFor(() => {
      expect(done).toHaveBeenCalledOnce();
    });
    expect(requests[0]?.body).toEqual({ version: 2, confirmed: true, receivedOn: '2026-11-25' });
  });

  it('sperrt die Seite beim Datum und bei der Rückfrage; erst diese ist endgültig (031)', async () => {
    stubServer({});
    renderAbovePage(<ObjectionDialog mandate={HANDED_OVER} onDone={vi.fn()} onCancel={vi.fn()} />);

    expectPageLocked(screen.getByRole('dialog', { name: 'Widerspruch erfassen' }));
    expect(screen.getByRole('heading', { name: 'Widerspruch erfassen' })).toHaveFocus();
    expect(screen.getByRole('button', { name: 'Weiter' })).toHaveClass('primary', { exact: true });
    await toConfirmation();
    expectPageLocked(screen.getByRole('alertdialog'));
    expect(screen.getByRole('button', { name: 'Widerspruch erfassen und löschen' })).toHaveClass(
      'danger',
    );
  });

  it('ändert beim Abbrechen nichts', async () => {
    const cancel = vi.fn();
    const requests = stubServer({});
    render(<ObjectionDialog mandate={HANDED_OVER} onDone={vi.fn()} onCancel={cancel} />);
    await toConfirmation();

    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));

    expect(cancel).toHaveBeenCalledOnce();
    expect(requests).toHaveLength(0);
  });

  it('zeigt ein abgewiesenes Eingangsdatum an', async () => {
    stubServer({
      [OBJECTION]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'receivedOn', code: 'DATE_RANGE' }],
        },
      },
    });
    render(<ObjectionDialog mandate={HANDED_OVER} onDone={vi.fn()} onCancel={vi.fn()} />);
    await toConfirmation();

    await userEvent.click(screen.getByRole('button', { name: 'Widerspruch erfassen und löschen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/14\. Tag danach/);
  });
});
