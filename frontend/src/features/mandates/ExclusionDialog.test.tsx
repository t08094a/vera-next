/**
 * Tests of the exclusion dialog (tasks.md T086; FR-069, FR-072; contracts/ui.md).
 */
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { expectPageLocked, renderAbovePage } from '../../test/behindDialog';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
import { ExclusionDialog } from './ExclusionDialog';

/** Path of the preview. */
const PREVIEW = `POST /api/mandates/${MANDATE_ID}/termination/preview`;

/** Path of the termination. */
const TERMINATE = `POST /api/mandates/${MANDATE_ID}/termination`;

/** Server answers of a valid exclusion. */
const SERVER = {
  [PREVIEW]: { status: 200, body: { endsOn: '2026-05-15', archivesImmediately: true } },
  [TERMINATE]: { status: 200, body: testMandate({ status: 'ARCHIVED', version: 3 }) },
};

/** Enters the day and goes on to the confirmation. */
async function toConfirmation(): Promise<void> {
  fireEvent.change(screen.getByLabelText('wirksam zum (laut Bescheid)'), {
    target: { value: '2026-05-15' },
  });
  await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
  await screen.findByRole('alertdialog');
}

describe('ExclusionDialog', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('fragt nach und nennt Mandatsnummer, Versicherungsnehmer und die Folgen', async () => {
    stubServer(SERVER);
    render(<ExclusionDialog mandate={testMandate()} onDone={vi.fn()} onCancel={vi.fn()} />);

    await toConfirmation();

    const dialog = screen.getByRole('alertdialog');
    expect(dialog).toHaveTextContent('10042');
    expect(dialog).toHaveTextContent('Erika Mustermann');
    expect(dialog).toHaveTextContent('15.05.2026');
    expect(dialog).toHaveTextContent(/sofort und endgültig archiviert/);
    expect(dialog).toHaveTextContent(/weder geändert noch .*zurückgenommen/);
    expect(dialog).toHaveTextContent(/Neuanlage mit neuer Mandatsnummer/);
    expect(screen.getByRole('button', { name: 'Abbrechen' })).toHaveFocus();
  });

  it('sperrt die Seite beim Datum und bei der Rückfrage; erst diese ist endgültig (031)', async () => {
    stubServer(SERVER);
    renderAbovePage(
      <ExclusionDialog mandate={testMandate()} onDone={vi.fn()} onCancel={vi.fn()} />,
    );

    expectPageLocked(screen.getByRole('dialog', { name: 'Ausschluss wegen Nichtzahlung' }));
    expect(screen.getByRole('heading', { name: 'Ausschluss wegen Nichtzahlung' })).toHaveFocus();
    expect(screen.getByRole('button', { name: 'Weiter' })).toHaveClass('primary', { exact: true });
    await toConfirmation();
    expectPageLocked(screen.getByRole('alertdialog'));
    expect(screen.getByRole('button', { name: 'Endgültig ausschließen' })).toHaveClass('danger');
  });

  it('schließt erst mit der eigens beschrifteten Schaltfläche aus', async () => {
    const done = vi.fn();
    const requests = stubServer(SERVER);
    render(<ExclusionDialog mandate={testMandate()} onDone={done} onCancel={vi.fn()} />);
    await toConfirmation();
    expect(requests.filter((r) => r.call === TERMINATE)).toHaveLength(0);

    await userEvent.click(screen.getByRole('button', { name: 'Endgültig ausschließen' }));

    await waitFor(() => {
      expect(done).toHaveBeenCalledOnce();
    });
    expect(requests.find((r) => r.call === TERMINATE)?.body).toEqual({
      version: 2,
      confirmed: true,
      kind: 'NON_PAYMENT',
      endsOn: '2026-05-15',
      archivesImmediately: true,
    });
  });

  it('bricht mit der Eingabetaste ab und ändert nichts', async () => {
    const cancel = vi.fn();
    const requests = stubServer(SERVER);
    render(<ExclusionDialog mandate={testMandate()} onDone={vi.fn()} onCancel={cancel} />);
    await toConfirmation();

    await userEvent.keyboard('{Enter}');

    expect(cancel).toHaveBeenCalledOnce();
    expect(requests.filter((r) => r.call === TERMINATE)).toHaveLength(0);
  });

  it('zeigt einen abgewiesenen Tag ohne Nachfrage an', async () => {
    stubServer({
      [PREVIEW]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'endsOn', code: 'DATE_RANGE' }],
        },
      },
    });
    render(<ExclusionDialog mandate={testMandate()} onDone={vi.fn()} onCancel={vi.fn()} />);
    fireEvent.change(screen.getByLabelText('wirksam zum (laut Bescheid)'), {
      target: { value: '2026-12-01' },
    });

    await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/nicht in der Zukunft/);
    expect(screen.queryByRole('alertdialog')).toBeNull();
  });
});
