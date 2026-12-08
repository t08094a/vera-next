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
  id: '6f1c2a52-8d0e-4b8f-9a8e-0c6e1f9b2d11',
  createdAt: '2041-01-01T01:30:00Z',
  firstRun: true,
  status: 'PENDING',
  counts: { mandates: 120, reduce: 30, restrict: 0, erase: 85, eraseResidue: 5 },
};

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
});
