/**
 * Tests of the termination dialog (tasks.md T086; FR-027, FR-063, FR-065; contracts/ui.md).
 */
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
import { TerminationDialog } from './TerminationDialog';

/** Path of the preview. */
const PREVIEW = `POST /api/mandates/${MANDATE_ID}/termination/preview`;

/** Path of the termination. */
const TERMINATE = `POST /api/mandates/${MANDATE_ID}/termination`;

/**
 * Enters the receipt.
 *
 * @param date the ISO date
 */
function receipt(date: string): void {
  fireEvent.change(screen.getByLabelText('Eingang der Kündigung'), { target: { value: date } });
}

describe('TerminationDialog', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('bietet „außerordentlich wegen Todesfalls“ nur bei Eingang ab dem 1.10.', () => {
    stubServer({
      [PREVIEW]: { status: 200, body: { endsOn: '2026-12-31', archivesImmediately: false } },
    });
    render(<TerminationDialog mandate={testMandate()} onDone={vi.fn()} onCancel={vi.fn()} />);

    receipt('2026-09-30');
    expect(screen.queryByLabelText('außerordentlich wegen Todesfalls')).toBeNull();
    receipt('2026-10-01');

    expect(screen.getByLabelText('außerordentlich wegen Todesfalls')).toBeVisible();
    expect(screen.getByLabelText('Eingang der Kündigung')).toHaveAccessibleDescription(
      /frühester Eingang bei der Vertrauensperson oder bei der Geschäftsstelle/,
    );
  });

  it('zeigt das Vertragsende vom Server vor der Bestätigung und sendet die Bestätigung', async () => {
    const done = vi.fn();
    const requests = stubServer({
      [PREVIEW]: { status: 200, body: { endsOn: '2027-12-31', archivesImmediately: false } },
      [TERMINATE]: { status: 200, body: testMandate({ version: 3 }) },
    });
    render(<TerminationDialog mandate={testMandate()} onDone={done} onCancel={vi.fn()} />);
    expect(screen.getByRole('button', { name: 'Kündigung erfassen' })).toBeDisabled();

    receipt('2026-10-01');

    expect(await screen.findByText('31.12.2027')).toBeVisible();
    expect(requests.find((r) => r.call === PREVIEW)?.body).toEqual({
      kind: 'ORDINARY',
      receivedOn: '2026-10-01',
    });
    await userEvent.click(screen.getByRole('button', { name: 'Kündigung erfassen' }));
    await waitFor(() => {
      expect(done).toHaveBeenCalledOnce();
    });
    expect(requests.find((r) => r.call === TERMINATE)?.body).toEqual({
      version: 2,
      confirmed: true,
      kind: 'ORDINARY',
      receivedOn: '2026-10-01',
    });
  });

  it('fragt beim Todesfall die außerordentliche Kündigung an', async () => {
    const requests = stubServer({
      [PREVIEW]: { status: 200, body: { endsOn: '2026-12-31', archivesImmediately: false } },
    });
    render(<TerminationDialog mandate={testMandate()} onDone={vi.fn()} onCancel={vi.fn()} />);
    receipt('2026-11-15');

    await userEvent.click(screen.getByLabelText('außerordentlich wegen Todesfalls'));

    await waitFor(() => {
      expect(requests.map((r) => r.body)).toContainEqual({
        kind: 'DEATH',
        receivedOn: '2026-11-15',
      });
    });
  });

  it('weist bei sofortiger Archivierung ausdrücklich darauf hin', async () => {
    stubServer({
      [PREVIEW]: { status: 200, body: { endsOn: '2025-12-31', archivesImmediately: true } },
    });
    render(<TerminationDialog mandate={testMandate()} onDone={vi.fn()} onCancel={vi.fn()} />);

    receipt('2025-03-01');

    expect(await screen.findByText(/sofort\s+und endgültig archiviert/)).toBeVisible();
  });

  it('zeigt abgewiesene Eingangsdaten verständlich an', async () => {
    stubServer({
      [PREVIEW]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'receivedOn', code: 'DATE_RANGE' }],
        },
      },
    });
    render(<TerminationDialog mandate={testMandate()} onDone={vi.fn()} onCancel={vi.fn()} />);

    receipt('2024-12-31');

    expect(await screen.findByRole('alert')).toHaveTextContent(
      /nicht vor dem 1\.1\. des Vorjahres/,
    );
    expect(screen.getByRole('button', { name: 'Kündigung erfassen' })).toBeDisabled();
  });

  it('ändert beim Abbrechen nichts', async () => {
    const cancel = vi.fn();
    const requests = stubServer({});
    render(<TerminationDialog mandate={testMandate()} onDone={vi.fn()} onCancel={cancel} />);

    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));

    expect(cancel).toHaveBeenCalledOnce();
    expect(requests).toHaveLength(0);
  });
});
