/**
 * Tests of the page „Sonderkündigung“ (042 US5, FR-018; contracts/ui.md).
 */
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { AcquirerTerminationRulesPage } from './AcquirerTerminationRulesPage';

/** The address of the rules. */
const RULES = '/api/admin/organisation/acquirer-termination-rules';

/** The heading of the page. */
const HEADING = 'Sonderkündigung';

/**
 * Answers of the server with the default rule.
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
      body: { periods: [{ validFrom: '1900-01-01', months: 1 }], version: 0 },
    },
  };
}

/** Presses the button for saving. */
async function save(): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name: 'Regeln speichern' }));
}

describe('AcquirerTerminationRulesPage (042 US5)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('meldet, wenn die Regeln nicht geladen werden konnten', async () => {
    stubServer({ ...server(), [`GET ${RULES}`]: { status: 500 } });
    await renderPage(<AcquirerTerminationRulesPage />, HEADING);

    expect(
      await screen.findByText('Die Aktion war nicht möglich. Bitte erneut versuchen.'),
    ).toHaveClass('failure');
  });

  it('zeigt die Voreinstellung; der erste Eintrag beginnt fest am 01.01.1900', async () => {
    stubServer(server());
    await renderPage(<AcquirerTerminationRulesPage />, HEADING);

    const first = await screen.findByRole('group', { name: 'Eintrag 1' });
    expect(within(first).getByLabelText('Gültig ab')).toHaveValue('1900-01-01');
    expect(within(first).getByLabelText('Gültig ab')).toHaveAttribute('readonly');
    expect(within(first).getByLabelText('Frist in Monaten')).toHaveValue('1');
    expect(screen.queryByRole('button', { name: 'Eintrag 1 entfernen' })).toBeNull();
    expect(screen.getByText(/Es gilt die Voreinstellung: 1 Monat/)).toBeVisible();
  });

  it('verlangt vor dem Speichern die erneute Anmeldung', async () => {
    stubServer(server(null));
    await renderPage(<AcquirerTerminationRulesPage />, HEADING);

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(await screen.findByRole('button', { name: 'Regeln speichern' })).toBeDisabled();
  });

  it('fügt einen Eintrag hinzu und speichert mit Version', async () => {
    const requests = stubServer({
      ...server(),
      [`PUT ${RULES}`]: {
        status: 200,
        body: {
          periods: [
            { validFrom: '1900-01-01', months: 1 },
            { validFrom: '2027-07-01', months: 3 },
          ],
          version: 1,
          lastChangedAt: '2030-01-02T10:00:00Z',
          lastChangedBy: 'admin.a',
        },
      },
    });
    await renderPage(<AcquirerTerminationRulesPage />, HEADING);
    await screen.findByRole('group', { name: 'Eintrag 1' });

    await userEvent.click(screen.getByRole('button', { name: 'Eintrag hinzufügen' }));
    const second = screen.getByRole('group', { name: 'Eintrag 2' });
    await userEvent.type(within(second).getByLabelText('Gültig ab'), '2027-07-01');
    await userEvent.type(within(second).getByLabelText('Frist in Monaten'), '3');
    await save();

    expect(await screen.findByRole('status')).toHaveTextContent('Die Regeln wurden gespeichert.');
    expect(screen.getByText(/Zuletzt geändert am/)).toHaveTextContent('von admin.a');
    expect(requests.find((r) => r.call === `PUT ${RULES}`)?.body).toEqual({
      version: 0,
      periods: [
        { validFrom: '1900-01-01', months: 1 },
        { validFrom: '2027-07-01', months: 3 },
      ],
    });
  });

  it('entfernt einen Eintrag', async () => {
    stubServer(server());
    await renderPage(<AcquirerTerminationRulesPage />, HEADING);
    await screen.findByRole('group', { name: 'Eintrag 1' });

    await userEvent.click(screen.getByRole('button', { name: 'Eintrag hinzufügen' }));
    await userEvent.click(screen.getByRole('button', { name: 'Eintrag 2 entfernen' }));

    expect(screen.queryByRole('group', { name: 'Eintrag 2' })).toBeNull();
  });

  it('sendet nichts, wenn die Monate keine ganze Zahl sind', async () => {
    const requests = stubServer(server());
    await renderPage(<AcquirerTerminationRulesPage />, HEADING);
    const first = await screen.findByRole('group', { name: 'Eintrag 1' });
    const months = within(first).getByLabelText('Frist in Monaten');

    await userEvent.clear(months);
    await userEvent.type(months, '2,5');
    await save();

    expect(within(first).getByText('Bitte eine ganze Zahl eintragen.')).toBeVisible();
    expect(months).toHaveAttribute('aria-invalid', 'true');
    expect(requests.some((r) => r.call === `PUT ${RULES}`)).toBe(false);
  });

  it('zeigt Fehler des Servers am Feld', async () => {
    stubServer({
      ...server(),
      [`PUT ${RULES}`]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'periods[0].months', code: 'OUT_OF_RANGE' }],
        },
      },
    });
    await renderPage(<AcquirerTerminationRulesPage />, HEADING);
    const first = await screen.findByRole('group', { name: 'Eintrag 1' });
    await save();

    expect(await within(first).findByText('Erlaubt sind 1 bis 12 Monate.')).toBeVisible();
  });

  it('lädt nach einem Versionskonflikt den aktuellen Stand', async () => {
    const requests = stubServer({
      ...server(),
      [`PUT ${RULES}`]: { status: 409, body: { status: 409, code: 'STALE_VERSION' } },
    });
    await renderPage(<AcquirerTerminationRulesPage />, HEADING);
    await screen.findByRole('group', { name: 'Eintrag 1' });
    await save();

    expect(await screen.findByRole('status')).toHaveTextContent(/inzwischen geändert/);
    expect(requests.filter((r) => r.call === `GET ${RULES}`)).toHaveLength(2);
  });
});
