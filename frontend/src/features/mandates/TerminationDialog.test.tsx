/**
 * Tests of the termination dialog (tasks.md T086; FR-027, FR-063, FR-065; contracts/ui.md).
 */
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { expectPageLocked, renderAbovePage } from '../../test/behindDialog';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { holdAnswer, stubServer, type StubAnswer } from '../../test/session';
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

  it('steht über der gesperrten Seite und beginnt bei der Überschrift (031 FR-011)', async () => {
    const cancel = vi.fn();
    stubServer({});
    renderAbovePage(
      <TerminationDialog mandate={testMandate()} onDone={vi.fn()} onCancel={cancel} />,
    );

    expectPageLocked(screen.getByRole('dialog', { name: 'Kündigung erfassen' }));
    expect(screen.getByRole('heading', { name: 'Kündigung erfassen' })).toHaveFocus();
    await userEvent.keyboard('{Escape}{Enter}');
    expect(cancel).not.toHaveBeenCalled();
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
      archivesImmediately: false,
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

    const confirm = screen.getByRole('button', { name: 'Kündigung erfassen' });
    expect(confirm).toHaveClass('primary', { exact: true });
    expect(await screen.findByText(/sofort\s+und endgültig archiviert/)).toBeVisible();
    expect(confirm).toHaveClass('danger', { exact: true });
  });

  it('legt das Schreiben nach dem Erfassen ab; ohne Schreiben fehlt nur dieses (030)', async () => {
    const terminated = testMandate({
      version: 3,
      status: 'ARCHIVED',
      termination: {
        number: 2,
        kind: 'ORDINARY',
        receivedOn: '2025-03-01',
        endsOn: '2025-12-31',
        letter: null,
      },
    });
    const letter = `PUT /api/mandates/${MANDATE_ID}/terminations/2/letters/termination?version=3&confirmed=true`;
    const requests = stubServer({
      [PREVIEW]: { status: 200, body: { endsOn: '2025-12-31', archivesImmediately: true } },
      [TERMINATE]: { status: 200, body: terminated },
      [letter]: { status: 413, body: { status: 413, code: 'PAYLOAD_TOO_LARGE' } },
    });
    const done = vi.fn();
    render(<TerminationDialog mandate={testMandate()} onDone={done} onCancel={vi.fn()} />);
    receipt('2025-03-01');
    await userEvent.upload(
      screen.getByLabelText('Kündigungsschreiben (freiwillig)'),
      new File(['%PDF'], 'scan.pdf', { type: 'application/pdf' }),
    );

    // One question names both, the final archiving and the file.
    expect(
      await screen.findByText(
        /endgültig archiviert.*„scan\.pdf“ lässt sich danach nicht ersetzen und nur 24 Stunden/s,
      ),
    ).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Kündigung erfassen' }));

    await waitFor(() => {
      expect(done).toHaveBeenCalledWith({
        mandate: terminated,
        problem:
          'Die Kündigung ist erfasst. Nur das Schreiben fehlt noch: Die Datei ist größer als 10 MB. Es lässt sich nachreichen.',
      });
    });
    expect(requests.map((r) => r.call).slice(-2)).toEqual([TERMINATE, letter]);
    expect(requests.at(-2)?.body).toHaveProperty('archivesImmediately', true);
  });

  it('holt nach einem Jahreswechsel die Vorschau neu und warnt vor dem Archivieren (#139)', async () => {
    const answers: Record<string, StubAnswer> = {
      [PREVIEW]: { status: 200, body: { endsOn: '2026-12-31', archivesImmediately: false } },
      [TERMINATE]: { status: 409, body: { status: 409, code: 'WOULD_ARCHIVE' } },
    };
    const requests = stubServer(answers);
    const done = vi.fn();
    render(<TerminationDialog mandate={testMandate()} onDone={done} onCancel={vi.fn()} />);
    receipt('2026-03-01');
    await userEvent.upload(
      screen.getByLabelText('Kündigungsschreiben (freiwillig)'),
      new File(['%PDF'], 'scan.pdf', { type: 'application/pdf' }),
    );
    await screen.findByText('31.12.2026');
    await screen.findByText('Gewählt: scan.pdf');
    answers[PREVIEW] = { status: 200, body: { endsOn: '2026-12-31', archivesImmediately: true } };

    await userEvent.click(screen.getByRole('button', { name: 'Kündigung erfassen' }));

    // The input stays; the person reads the warning before the second confirmation.
    expect(await screen.findByText(/sofort\s+und endgültig archiviert/)).toBeVisible();
    expect(screen.getByText(/Es wurde nichts geändert/)).toHaveTextContent(
      'Das Vertragsende liegt inzwischen in einem früheren Jahr. Es wurde nichts geändert. Bitte die Warnung lesen und erneut bestätigen.',
    );
    expect(screen.getByLabelText('Eingang der Kündigung')).toHaveValue('2026-03-01');
    expect(screen.getByText('Gewählt: scan.pdf')).toBeVisible();
    expect(done).not.toHaveBeenCalled();

    answers[TERMINATE] = { status: 200, body: testMandate({ version: 3, status: 'ARCHIVED' }) };
    await userEvent.click(screen.getByRole('button', { name: 'Kündigung erfassen' }));

    await waitFor(() => {
      expect(done).toHaveBeenCalledOnce();
    });
    expect(
      requests
        .filter((r) => r.call === TERMINATE)
        .map((r) => (r.body as { archivesImmediately: boolean }).archivesImmediately),
    ).toEqual([false, true]);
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

  it('lässt sich während des Sendens nicht abbrechen', async () => {
    stubServer({
      [PREVIEW]: { status: 200, body: { endsOn: '2026-12-31', archivesImmediately: false } },
      [TERMINATE]: { status: 200, body: testMandate({ version: 3 }) },
    });
    const release = holdAnswer(TERMINATE);
    const done = vi.fn();
    render(<TerminationDialog mandate={testMandate()} onDone={done} onCancel={vi.fn()} />);
    receipt('2026-03-01');
    await screen.findByText('31.12.2026');

    await userEvent.click(screen.getByRole('button', { name: 'Kündigung erfassen' }));

    expect(screen.getByText('Wird gespeichert …')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Abbrechen' })).toBeDisabled();
    release();
    await waitFor(() => {
      expect(done).toHaveBeenCalledOnce();
    });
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
