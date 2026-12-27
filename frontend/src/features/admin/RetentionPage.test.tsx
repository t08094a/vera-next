/**
 * Tests of the page „Aufbewahrung“ (004 tasks.md T029, T044, T061; contracts/ui.md).
 */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { RetentionPage } from './RetentionPage';

/** An open approval of the first run. */
const APPROVAL = {
  id: 'freigabe-1',
  createdAt: '2041-01-01T01:30:00Z',
  firstRun: true,
  status: 'PENDING',
  counts: { mandates: 120, reduce: 30, restrict: 0, erase: 85, eraseResidue: 5 },
};

/** A hold for one mandate that works. */
const HOLD = {
  id: 'M-12345',
  scope: 'MANDATE',
  mandateNumber: 12345,
  reasonKind: 'TAX_AUDIT',
  note: 'Außenprüfung Az. 4711',
  setBy: 'admin.a',
  setAt: '2041-02-01T09:00:00Z',
};

/** A hold for the instance with a requested lifting. */
const LIFTING = {
  id: 'INSTANCE',
  scope: 'INSTANCE',
  reasonKind: 'CLAIM',
  note: 'Klage',
  setBy: 'admin.b',
  setAt: '2041-01-15T09:00:00Z',
  liftRequestedBy: 'admin.b',
  liftRequestedAt: '2041-02-01T09:00:00Z',
  liftEffectiveAt: '2041-02-08T09:00:00Z',
};

/** A restore without confirmation. */
const RESTORE = { startedAt: '2041-03-01T07:00:00Z' };

/**
 * Answers of the server.
 *
 * @param reauthenticatedUntil end of the renewed login, or null
 * @param overview the overview
 * @returns the answers
 */
function server(
  reauthenticatedUntil: string | null,
  overview: unknown = { holds: [], approval: APPROVAL },
): Record<string, StubAnswer> {
  return {
    'GET /api/auth/session': {
      status: 200,
      body: {
        step: 'AUTHENTICATED',
        username: 'admin.a',
        roles: ['ADMINISTRATOR'],
        reauthenticatedUntil,
      },
    },
    'GET /api/admin/retention': { status: 200, body: overview },
  };
}

describe('RetentionPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('zeigt die Freigabe des ersten Laufs nur mit Zahlen', async () => {
    stubServer(server(null));

    await renderPage(<RetentionPage />, 'Aufbewahrung');

    expect(
      await screen.findByText(/Der erste Löschlauf hat 120 fällige Mandate gefunden/),
    ).toBeVisible();
    expect(screen.getByText(/Mandate vollständig löschen: 85/)).toBeVisible();
    expect(screen.getByText(/nicht pflichtige Angaben löschen: 30/)).toBeVisible();
    expect(screen.queryByText(/Einschränkung/)).toBeNull();
    expect(screen.getByRole('button', { name: 'Löschung freigeben' })).toBeDisabled();
    expect(screen.getByRole('link', { name: /Aufbewahrung.*Aktion erforderlich/ })).toBeVisible();
  });

  it('nennt über 100 Mandate und zeigt die Einschränkung nur, wenn sie fällig ist', async () => {
    stubServer(
      server(null, {
        holds: [],
        approval: { ...APPROVAL, firstRun: false, counts: { ...APPROVAL.counts, restrict: 7 } },
      }),
    );

    await renderPage(<RetentionPage />, 'Aufbewahrung');

    expect(await screen.findByText(/Weil es mehr als 100 sind/)).toBeVisible();
    expect(screen.getByText(/Einschränkung\): 7/)).toBeVisible();
  });

  it('gibt nach erneuter Anmeldung und Rückfrage frei', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z'),
      [`POST /api/admin/retention/approvals/${APPROVAL.id}`]: {
        status: 200,
        body: {
          ...APPROVAL,
          status: 'APPROVED',
          approvedBy: 'admin.a',
          approvedAt: '2041-01-02T08:00:00Z',
        },
      },
    });

    await renderPage(<RetentionPage />, 'Aufbewahrung');
    await userEvent.click(await screen.findByRole('button', { name: 'Löschung freigeben' }));
    const dialog = screen.getByRole('alertdialog');
    expect(
      within(dialog).getByText(/120 Mandate werden beim nächsten Löschlauf endgültig gelöscht/),
    ).toBeVisible();
    expect(within(dialog).getByRole('button', { name: 'Löschung freigeben' })).toHaveClass(
      'danger',
    );
    await userEvent.click(within(dialog).getByRole('button', { name: 'Löschung freigeben' }));

    await waitFor(() => {
      expect(requests.map((r) => r.call)).toContain(
        `POST /api/admin/retention/approvals/${APPROVAL.id}`,
      );
    });
    expect(await screen.findByRole('status')).toHaveTextContent(/von admin.a/);
  });

  it('meldet eine nicht mehr offene Freigabe', async () => {
    stubServer({
      ...server('2099-01-01T09:05:00Z'),
      [`POST /api/admin/retention/approvals/${APPROVAL.id}`]: {
        status: 409,
        body: { status: 409, code: 'APPROVAL_NOT_PENDING' },
      },
    });

    await renderPage(<RetentionPage />, 'Aufbewahrung');
    await userEvent.click(await screen.findByRole('button', { name: 'Löschung freigeben' }));
    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Löschung freigeben' }),
    );

    expect(await screen.findByRole('status')).toHaveTextContent(/nicht mehr offen/);
  });

  it('zeigt ohne Sperren den Hinweis', async () => {
    stubServer(server(null, { holds: [] }));

    await renderPage(<RetentionPage />, 'Aufbewahrung');

    expect(await screen.findByText('Es bestehen keine Löschsperren.')).toBeVisible();
    expect(screen.getByRole('link', { name: 'Aufbewahrung' })).toBeVisible();
  });

  it('listet Sperren mit Umfang, Grund, Vermerk, Setzendem und Zustand', async () => {
    stubServer(server(null, { holds: [HOLD, LIFTING] }));

    await renderPage(<RetentionPage />, 'Aufbewahrung');

    const mandate = await screen.findByRole('row', { name: /Mandat 12345/ });
    expect(within(mandate).getByText('Außenprüfung')).toBeVisible();
    expect(within(mandate).getByText('Außenprüfung Az. 4711')).toBeVisible();
    expect(within(mandate).getByText(/gesetzt am .* von admin\.a/)).toBeVisible();
    expect(within(mandate).getByText('wirkt')).toBeVisible();
    expect(within(mandate).getByRole('button', { name: 'Aufheben' })).toBeDisabled();
    const instance = screen.getByRole('row', { name: /Ganze Instanz/ });
    expect(within(instance).getByText('Anspruch')).toBeVisible();
    expect(
      within(instance).getByText(/Aufhebung angesetzt von admin\.b, frühestens wirksam am/),
    ).toBeVisible();
    expect(within(instance).getByRole('button', { name: 'Aufhebung zurücknehmen' })).toBeVisible();
    expect(
      screen.getByText(/Für 1 Löschsperren ist eine Aufhebung angesetzt\. Prüfen Sie/),
    ).toBeVisible();
    expect(screen.queryByText('Es bestehen keine Löschsperren.')).toBeNull();
    expect(screen.getByRole('link', { name: /Aufbewahrung.*Aktion erforderlich/ })).toBeVisible();
  });

  it('bietet das Formular mit Ziffernfeld, Zähler und Hinweis', async () => {
    stubServer(server(null, { holds: [] }));

    await renderPage(<RetentionPage />, 'Aufbewahrung');
    const number = await screen.findByLabelText('Mandatsnummer');
    expect(number).toHaveAttribute('inputmode', 'numeric');
    expect(number).toHaveAttribute('maxlength', '5');
    await userEvent.type(number, '12a345');
    expect(number).toHaveValue('12345');
    const note = screen.getByLabelText('Vermerk');
    expect(note).toHaveAttribute('maxlength', '200');
    expect(note).toHaveAccessibleDescription(/Keine Namen oder Inhalte von Mandaten eintragen/);
    await userEvent.type(note, 'Prüfung');
    expect(screen.getByText('7 von 200 Zeichen')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Löschsperre setzen' })).toBeDisabled();

    await userEvent.click(screen.getByRole('radio', { name: 'Ganze Instanz' }));
    expect(screen.queryByLabelText('Mandatsnummer')).toBeNull();
  });

  it('setzt eine Sperre und meldet für jede Nummer dasselbe', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z', { holds: [] }),
      'POST /api/admin/retention/holds': { status: 201, body: HOLD },
    });

    await renderPage(<RetentionPage />, 'Aufbewahrung');
    await userEvent.type(await screen.findByLabelText('Mandatsnummer'), '12345');
    await userEvent.selectOptions(screen.getByLabelText('Grund'), 'CLAIM');
    await userEvent.type(screen.getByLabelText('Vermerk'), 'Anspruch Az. 1');
    await userEvent.click(screen.getByRole('button', { name: 'Löschsperre setzen' }));

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Löschsperre für Mandat 12345 gesetzt.',
    );
    expect(screen.getByRole('status')).toHaveClass('success');
    expect(requests.find((r) => r.call === 'POST /api/admin/retention/holds')?.body).toEqual({
      scope: 'MANDATE',
      mandateNumber: 12345,
      reasonKind: 'CLAIM',
      note: 'Anspruch Az. 1',
    });
    expect(screen.getByLabelText('Mandatsnummer')).toHaveValue('');
  });

  it('meldet eine bestehende Sperre desselben Umfangs', async () => {
    stubServer({
      ...server('2099-01-01T09:05:00Z', { holds: [] }),
      'POST /api/admin/retention/holds': {
        status: 409,
        body: { status: 409, code: 'HOLD_EXISTS' },
      },
    });

    await renderPage(<RetentionPage />, 'Aufbewahrung');
    await userEvent.click(await screen.findByRole('radio', { name: 'Ganze Instanz' }));
    await userEvent.type(screen.getByLabelText('Vermerk'), 'Pflicht');
    await userEvent.click(screen.getByRole('button', { name: 'Löschsperre setzen' }));

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Für diesen Umfang besteht bereits eine Löschsperre.',
    );
    expect(screen.getByRole('status')).toHaveClass('failure');
  });

  it('fragt vor dem Aufheben nach und setzt die Aufhebung an', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z', { holds: [HOLD] }),
      'POST /api/admin/retention/holds/M-12345/lift': {
        status: 200,
        body: {
          ...HOLD,
          ...{ liftRequestedBy: 'admin.a', liftEffectiveAt: '2041-02-08T09:00:00Z' },
        },
      },
    });

    await renderPage(<RetentionPage />, 'Aufbewahrung');
    await userEvent.click(await screen.findByRole('button', { name: 'Aufheben' }));
    const dialog = screen.getByRole('alertdialog');
    expect(
      within(dialog).getByText(
        'Die Sperre wirkt noch 7 Tage weiter. Danach werden fällige Löschungen ausgeführt. Aufheben?',
      ),
    ).toBeVisible();
    expect(within(dialog).getByRole('button', { name: 'Aufheben' })).toHaveClass('primary');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Aufheben' }));

    expect(await screen.findByRole('status')).toHaveTextContent(/frühestens wirksam am/);
    expect(requests.map((r) => r.call)).toContain('POST /api/admin/retention/holds/M-12345/lift');
  });

  it('fragt vor der Rücknahme nach und nimmt die Aufhebung zurück', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z', { holds: [LIFTING] }),
      'DELETE /api/admin/retention/holds/INSTANCE/lift': {
        status: 200,
        body: { ...LIFTING, liftRequestedBy: undefined, liftEffectiveAt: undefined },
      },
    });

    await renderPage(<RetentionPage />, 'Aufbewahrung');
    await userEvent.click(await screen.findByRole('button', { name: 'Aufhebung zurücknehmen' }));
    const dialog = screen.getByRole('alertdialog');
    expect(within(dialog).getByRole('button', { name: 'Aufhebung zurücknehmen' })).toHaveClass(
      'primary',
    );
    await userEvent.click(within(dialog).getByRole('button', { name: 'Aufhebung zurücknehmen' }));

    expect(await screen.findByRole('status')).toHaveTextContent(/wirkt weiter/);
    expect(requests.map((r) => r.call)).toContain(
      'DELETE /api/admin/retention/holds/INSTANCE/lift',
    );
  });

  it('zeigt die Wiederherstellung und bestätigt die Löschsperren nach erneuter Anmeldung', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z', { holds: [], restore: RESTORE }),
      'POST /api/admin/retention/restore/confirmation': {
        status: 200,
        body: { ...RESTORE, holdsConfirmedAt: '2041-03-02T08:00:00Z', holdsConfirmedBy: 'admin.a' },
      },
    });

    await renderPage(<RetentionPage />, 'Aufbewahrung');

    expect(
      await screen.findByText(/Die Datenbank wurde aus einer Sicherung wiederhergestellt/),
    ).toBeVisible();
    expect(screen.getByRole('link', { name: /Aufbewahrung.*Aktion erforderlich/ })).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Löschsperren sind aktuell' }));

    expect(await screen.findByRole('status')).toHaveTextContent(
      /Bestätigt am .* von admin\.a\. Der nächste Löschlauf führt die fälligen Löschungen aus\./,
    );
    expect(requests.map((r) => r.call)).toContain('POST /api/admin/retention/restore/confirmation');
  });

  it('verlangt vor der Bestätigung die erneute Anmeldung', async () => {
    stubServer(server(null, { holds: [], restore: RESTORE }));

    await renderPage(<RetentionPage />, 'Aufbewahrung');

    expect(await screen.findByRole('button', { name: 'Löschsperren sind aktuell' })).toBeDisabled();
  });

  it('zeigt eine erteilte Bestätigung ohne Schaltfläche', async () => {
    stubServer(
      server(null, {
        holds: [],
        restore: {
          ...RESTORE,
          holdsConfirmedAt: '2041-03-02T08:00:00Z',
          holdsConfirmedBy: 'admin.b',
        },
      }),
    );

    await renderPage(<RetentionPage />, 'Aufbewahrung');

    expect(await screen.findByText(/Bestätigt am .* von admin\.b\./)).toBeVisible();
    expect(screen.queryByRole('button', { name: 'Löschsperren sind aktuell' })).toBeNull();
    expect(screen.queryByText(/Aktion erforderlich/)).toBeNull();
  });

  it('meldet eine schon erteilte Bestätigung', async () => {
    stubServer({
      ...server('2099-01-01T09:05:00Z', { holds: [], restore: RESTORE }),
      'POST /api/admin/retention/restore/confirmation': {
        status: 409,
        body: { status: 409, code: 'ALREADY_CONFIRMED' },
      },
    });

    await renderPage(<RetentionPage />, 'Aufbewahrung');
    await userEvent.click(await screen.findByRole('button', { name: 'Löschsperren sind aktuell' }));

    expect(await screen.findByRole('status')).toHaveTextContent(/bereits bestätigt/);
  });

  it('nimmt den Hinweispunkt nach der Freigabe sofort zurück', async () => {
    const answers: Record<string, StubAnswer> = {
      ...server('2099-01-01T09:05:00Z'),
      [`POST /api/admin/retention/approvals/${APPROVAL.id}`]: {
        status: 200,
        body: {
          ...APPROVAL,
          status: 'APPROVED',
          approvedBy: 'admin.a',
          approvedAt: '2041-01-02T08:00:00Z',
        },
      },
    };
    stubServer(answers);

    await renderPage(<RetentionPage />, 'Aufbewahrung');
    expect(
      await screen.findByRole('link', { name: /Aufbewahrung.*Aktion erforderlich/ }),
    ).toBeVisible();
    answers['GET /api/admin/retention'] = {
      status: 200,
      body: {
        holds: [],
        approval: {
          ...APPROVAL,
          status: 'APPROVED',
          approvedBy: 'admin.a',
          approvedAt: '2041-01-02T08:00:00Z',
        },
      },
    };
    await userEvent.click(screen.getByRole('button', { name: 'Löschung freigeben' }));
    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Löschung freigeben' }),
    );

    await waitFor(() => {
      expect(screen.queryByText(/Aktion erforderlich/)).toBeNull();
    });
  });
});
