import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { SingleItemRulesPage } from './SingleItemRulesPage';

/** The address of the rules. */
const RULES = '/api/admin/organisation/single-item-rules';

/**
 * Answers of the server with the default rules.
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
    [`GET ${RULES}`]: {
      status: 200,
      body: {
        periods: [
          {
            validFrom: '1900-01-01',
            valueLimit: '50000.00',
            outsideSharePercent: '50',
            depreciationPercent: '10',
            floor: '50000.00',
          },
        ],
        version: 0,
      },
    },
  };
}

describe('SingleItemRulesPage (019 US3)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('meldet, wenn die Regeln nicht geladen werden konnten', async () => {
    stubServer({ ...server(), [`GET ${RULES}`]: { status: 500 } });
    await renderPage(<SingleItemRulesPage />, 'Einzelstücke');

    expect(
      await screen.findByText('Die Aktion war nicht möglich. Bitte erneut versuchen.'),
    ).toHaveClass('failure');
  });

  it('zeigt die Voreinstellung ab 01.01.1900 in deutschem Format', async () => {
    stubServer(server());
    await renderPage(<SingleItemRulesPage />, 'Einzelstücke');

    const row = await screen.findByRole('group', { name: 'Zeitraum 1' });
    expect(within(row).getByLabelText(/^Gültig ab/)).toHaveValue('1900-01-01');
    expect(within(row).getByLabelText(/^Gültig bis/)).toHaveValue('');
    expect(within(row).getByLabelText(/^Wertgrenze/)).toHaveValue('50.000,00');
    expect(within(row).getByLabelText(/^Anteil außerhalb/)).toHaveValue('50');
    expect(within(row).getByLabelText(/^Abschreibung je Kalenderjahr/)).toHaveValue('10');
    expect(within(row).getByLabelText(/^Untergrenze/)).toHaveValue('50.000,00');
    expect(screen.getByText(/Es gilt die Voreinstellung/)).toBeVisible();
  });

  it('verlangt vor dem Speichern die erneute Anmeldung', async () => {
    stubServer(server(null));
    await renderPage(<SingleItemRulesPage />, 'Einzelstücke');

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(await screen.findByRole('button', { name: 'Regeln speichern' })).toBeDisabled();
  });

  it('fügt einen Zeitraum hinzu und speichert mit Version im API-Format', async () => {
    const answers = server();
    answers[`PUT ${RULES}`] = {
      status: 200,
      body: {
        periods: [],
        version: 1,
        lastChangedAt: '2030-01-02T10:00:00Z',
        lastChangedBy: 'admin.a',
      },
    };
    const requests = stubServer(answers);
    await renderPage(<SingleItemRulesPage />, 'Einzelstücke');
    const first = await screen.findByRole('group', { name: 'Zeitraum 1' });

    await userEvent.type(within(first).getByLabelText(/^Gültig bis/), '2099-12-31');
    await userEvent.click(screen.getByRole('button', { name: 'Zeitraum hinzufügen' }));
    const second = screen.getByRole('group', { name: 'Zeitraum 2' });
    expect(within(second).getByLabelText(/^Gültig ab/)).toHaveValue('2100-01-01');
    await userEvent.clear(within(second).getByLabelText(/^Abschreibung je Kalenderjahr/));
    await userEvent.type(within(second).getByLabelText(/^Abschreibung je Kalenderjahr/), '7,5');
    await userEvent.click(screen.getByRole('button', { name: 'Regeln speichern' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Die Regeln wurden gespeichert.');
    expect(screen.getByRole('status')).toHaveClass('success');
    expect(screen.getByRole('button', { name: 'Regeln speichern' })).toHaveClass('primary');
    const saved = requests.find((r) => r.call === `PUT ${RULES}`);
    expect(saved?.body).toEqual({
      version: 0,
      periods: [
        {
          validFrom: '1900-01-01',
          validUntil: '2099-12-31',
          valueLimit: '50000.00',
          outsideSharePercent: '50',
          depreciationPercent: '10',
          floor: '50000.00',
        },
        {
          validFrom: '2100-01-01',
          validUntil: null,
          valueLimit: '50000.00',
          outsideSharePercent: '50',
          depreciationPercent: '7.5',
          floor: '50000.00',
        },
      ],
    });
  });

  it('entfernt einen Zeitraum', async () => {
    stubServer(server());
    await renderPage(<SingleItemRulesPage />, 'Einzelstücke');
    await screen.findByRole('group', { name: 'Zeitraum 1' });
    expect(screen.queryByRole('button', { name: 'Zeitraum 1 entfernen' })).toBeNull();

    await userEvent.click(screen.getByRole('button', { name: 'Zeitraum hinzufügen' }));
    await userEvent.click(screen.getByRole('button', { name: 'Zeitraum 2 entfernen' }));

    expect(screen.queryByRole('group', { name: 'Zeitraum 2' })).toBeNull();
  });

  it('zeigt Feldfehler des Servers am Feld der Zeile', async () => {
    const answers = server();
    answers[`PUT ${RULES}`] = {
      status: 422,
      body: {
        status: 422,
        code: 'VALIDATION_FAILED',
        errors: [{ field: 'periods[0].floor', code: 'FLOOR_ABOVE_LIMIT' }],
      },
    };
    stubServer(answers);
    await renderPage(<SingleItemRulesPage />, 'Einzelstücke');
    const first = await screen.findByRole('group', { name: 'Zeitraum 1' });
    await userEvent.click(screen.getByRole('button', { name: 'Regeln speichern' }));

    expect(
      await within(first).findByText('Die Untergrenze darf nicht über der Wertgrenze liegen.'),
    ).toBeVisible();
    expect(within(first).getByLabelText(/^Untergrenze/)).toHaveAttribute('aria-invalid', 'true');
  });

  it('lädt nach einem Versionskonflikt den aktuellen Stand', async () => {
    const answers = server();
    answers[`PUT ${RULES}`] = { status: 409, body: { status: 409, code: 'STALE_VERSION' } };
    const requests = stubServer(answers);
    await renderPage(<SingleItemRulesPage />, 'Einzelstücke');
    await screen.findByRole('group', { name: 'Zeitraum 1' });
    await userEvent.click(screen.getByRole('button', { name: 'Regeln speichern' }));

    expect(await screen.findByRole('status')).toHaveTextContent(/inzwischen geändert/);
    expect(screen.getByRole('status')).toHaveClass('failure');
    expect(requests.filter((r) => r.call === `GET ${RULES}`)).toHaveLength(2);
  });
});
