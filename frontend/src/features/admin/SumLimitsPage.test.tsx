/**
 * Tests of the page of the check limits (013 US3, FR-010, FR-011; contracts/ui.md).
 */
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { SumLimitsPage } from './SumLimitsPage';

/**
 * Answers of the server.
 *
 * @param reauthenticatedUntil end of the renewed login, or null
 * @returns the answers
 */
function server(
  reauthenticatedUntil: string | null = '2099-01-01T00:00:00Z',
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
    'GET /api/admin/organisation/sum-limits': {
      status: 200,
      body: {
        clearanceMaxPercent: '15',
        harvestClearanceMinPercent: '7.5',
        harvestClearanceMaxPercent: '30',
        version: 0,
      },
    },
  };
}

/**
 * The field of the share.
 *
 * @returns the field
 */
function share(): HTMLElement {
  return screen.getByLabelText(/^Höchstanteil Aufräumungs- und Rettungskosten/);
}

describe('SumLimitsPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt die festen Grenzen und die Vorgabe 15 %', async () => {
    stubServer(server());

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');

    expect(
      await screen.findByText(/Es gelten die Vorgaben von 15 % und 7,5 bis 30 %/),
    ).toBeVisible();
    expect(share()).toHaveValue('15');
    expect(screen.getByText(/höchstens 20 % der Gesamtsumme/)).toBeVisible();
    expect(screen.getByText(/Feuerwehrkosten mindestens 5.000 €/)).toBeVisible();
  });

  it('verlangt vor dem Speichern die erneute Anmeldung', async () => {
    stubServer(server(null));

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(await screen.findByRole('button', { name: 'Prüfgrenzen speichern' })).toBeDisabled();
  });

  it('speichert mit Komma und Version', async () => {
    const answers = server();
    answers['PUT /api/admin/organisation/sum-limits'] = {
      status: 200,
      body: {
        clearanceMaxPercent: '12.5',
        harvestClearanceMinPercent: '10',
        harvestClearanceMaxPercent: '25',
        version: 1,
        lastChangedAt: '2030-01-02T10:00:00Z',
        lastChangedBy: 'admin.a',
      },
    };
    const requests = stubServer(answers);

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');
    await screen.findByText(/Es gelten die Vorgaben/);
    await userEvent.clear(share());
    await userEvent.type(share(), '12,5');
    expect(screen.getByLabelText(/^Aufräumarbeiten im Erntewert: Untergrenze/)).toHaveValue('7,5');
    expect(screen.getByLabelText(/^Aufräumarbeiten im Erntewert: Obergrenze/)).toHaveValue('30');
    await userEvent.click(screen.getByRole('button', { name: 'Prüfgrenzen speichern' }));

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Die Prüfgrenzen wurden gespeichert.',
    );
    const saved = requests.find((r) => r.call === 'PUT /api/admin/organisation/sum-limits');
    expect(saved?.body).toEqual({
      version: 0,
      clearanceMaxPercent: '12.5',
      harvestClearanceMinPercent: '7.5',
      harvestClearanceMaxPercent: '30',
    });
    expect(share()).toHaveValue('12,5');
    expect(screen.getByText(/Zuletzt geändert am .* von admin.a/)).toBeVisible();
  });

  it('zeigt Feldfehler des Servers am Feld', async () => {
    const answers = server();
    answers['PUT /api/admin/organisation/sum-limits'] = {
      status: 422,
      body: {
        status: 422,
        code: 'VALIDATION_FAILED',
        errors: [{ field: 'clearanceMaxPercent', code: 'OUT_OF_RANGE' }],
      },
    };
    stubServer(answers);

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');
    await screen.findByText(/Es gelten die Vorgaben/);
    await userEvent.clear(share());
    await userEvent.type(share(), '51');
    await userEvent.click(screen.getByRole('button', { name: 'Prüfgrenzen speichern' }));

    expect(
      await screen.findByText('Der Höchstanteil muss zwischen 1 und 50 % liegen.'),
    ).toBeVisible();
    expect(share()).toHaveAttribute('aria-invalid', 'true');
  });

  it('lädt nach einem Versionskonflikt den aktuellen Stand', async () => {
    const answers = server();
    answers['PUT /api/admin/organisation/sum-limits'] = {
      status: 409,
      body: { status: 409, code: 'STALE_VERSION' },
    };
    const requests = stubServer(answers);

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');
    await screen.findByText(/Es gelten die Vorgaben/);
    await userEvent.click(screen.getByRole('button', { name: 'Prüfgrenzen speichern' }));

    expect(await screen.findByRole('status')).toHaveTextContent(/inzwischen geändert/);
    expect(
      requests.filter((r) => r.call === 'GET /api/admin/organisation/sum-limits'),
    ).toHaveLength(2);
  });
});
