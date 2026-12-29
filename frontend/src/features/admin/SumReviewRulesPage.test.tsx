/**
 * Tests of the page „Überprüfung der Summen“ (040 US4, FR-010; contracts/ui.md).
 */
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { SumReviewRulesPage } from './SumReviewRulesPage';

/** The address of the rules. */
const RULES = '/api/admin/organisation/review-rules';

/** The heading of the page. */
const HEADING = 'Überprüfung der Summen';

/** Label of the years after a review without a change. */
const AFTER_REVIEW = 'Nach „Überprüft, keine Änderung“ wieder erinnern nach Jahren';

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
      body: {
        periods: [
          { validFrom: '1900-01-01', years: 5, yearsAfterReview: 1, harvestDeviationPercent: 20 },
        ],
        version: 0,
      },
    },
  };
}

/** Presses the button for saving. */
async function save(): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name: 'Regeln speichern' }));
}

describe('SumReviewRulesPage (040 US4)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('meldet, wenn die Regeln nicht geladen werden konnten', async () => {
    stubServer({ ...server(), [`GET ${RULES}`]: { status: 500 } });
    await renderPage(<SumReviewRulesPage />, HEADING);

    expect(
      await screen.findByText('Die Aktion war nicht möglich. Bitte erneut versuchen.'),
    ).toHaveClass('failure');
  });

  it('zeigt die Voreinstellung; der erste Eintrag beginnt fest am 01.01.1900', async () => {
    stubServer(server());
    await renderPage(<SumReviewRulesPage />, HEADING);

    const first = await screen.findByRole('group', { name: 'Eintrag 1' });
    expect(within(first).getByLabelText('Gültig ab')).toHaveValue('1900-01-01');
    expect(within(first).getByLabelText('Gültig ab')).toHaveAttribute('readonly');
    expect(within(first).getByLabelText('Erinnern nach Jahren')).toHaveValue('5');
    expect(within(first).getByLabelText(AFTER_REVIEW)).toHaveValue('1');
    expect(within(first).getByLabelText('Abweichung des Erntewerts in Prozent')).toHaveValue('20');
    expect(screen.queryByRole('button', { name: 'Eintrag 1 entfernen' })).toBeNull();
    expect(
      screen.getByText(
        /Es gilt die Voreinstellung: 5 Jahre, nach „Überprüft, keine Änderung“ 1 Jahr, und 20 %/,
      ),
    ).toBeVisible();
  });

  it('verlangt vor dem Speichern die erneute Anmeldung', async () => {
    stubServer(server(null));
    await renderPage(<SumReviewRulesPage />, HEADING);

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
            { validFrom: '1900-01-01', years: 5, yearsAfterReview: 1, harvestDeviationPercent: 20 },
            { validFrom: '2027-07-01', years: 2, yearsAfterReview: 3, harvestDeviationPercent: 15 },
          ],
          version: 1,
          lastChangedAt: '2030-01-02T10:00:00Z',
          lastChangedBy: 'admin.a',
        },
      },
    });
    await renderPage(<SumReviewRulesPage />, HEADING);
    await screen.findByRole('group', { name: 'Eintrag 1' });

    await userEvent.click(screen.getByRole('button', { name: 'Eintrag hinzufügen' }));
    const second = screen.getByRole('group', { name: 'Eintrag 2' });
    await userEvent.type(within(second).getByLabelText('Gültig ab'), '2027-07-01');
    await userEvent.type(within(second).getByLabelText('Erinnern nach Jahren'), '2');
    await userEvent.type(within(second).getByLabelText(AFTER_REVIEW), '3');
    await userEvent.type(
      within(second).getByLabelText('Abweichung des Erntewerts in Prozent'),
      '15',
    );
    await save();

    expect(await screen.findByRole('status')).toHaveTextContent('Die Regeln wurden gespeichert.');
    expect(screen.getByText(/Zuletzt geändert am/)).toHaveTextContent('von admin.a');
    expect(requests.find((r) => r.call === `PUT ${RULES}`)?.body).toEqual({
      version: 0,
      periods: [
        { validFrom: '1900-01-01', years: 5, yearsAfterReview: 1, harvestDeviationPercent: 20 },
        { validFrom: '2027-07-01', years: 2, yearsAfterReview: 3, harvestDeviationPercent: 15 },
      ],
    });
  });

  it('entfernt einen Eintrag', async () => {
    stubServer(server());
    await renderPage(<SumReviewRulesPage />, HEADING);
    await screen.findByRole('group', { name: 'Eintrag 1' });

    await userEvent.click(screen.getByRole('button', { name: 'Eintrag hinzufügen' }));
    await userEvent.click(screen.getByRole('button', { name: 'Eintrag 2 entfernen' }));

    expect(screen.queryByRole('group', { name: 'Eintrag 2' })).toBeNull();
  });

  it('sendet nichts, wenn ein Wert keine ganze Zahl ist', async () => {
    const requests = stubServer(server());
    await renderPage(<SumReviewRulesPage />, HEADING);
    const first = await screen.findByRole('group', { name: 'Eintrag 1' });
    const percent = within(first).getByLabelText('Abweichung des Erntewerts in Prozent');

    await userEvent.clear(percent);
    await userEvent.type(percent, '2,5');
    await save();

    expect(within(first).getByText('Bitte eine ganze Zahl eintragen.')).toBeVisible();
    expect(percent).toHaveAttribute('aria-invalid', 'true');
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
          errors: [{ field: 'periods[0].years', code: 'OUT_OF_RANGE' }],
        },
      },
    });
    await renderPage(<SumReviewRulesPage />, HEADING);
    const first = await screen.findByRole('group', { name: 'Eintrag 1' });
    await save();

    expect(
      await within(first).findByText('Der Wert liegt außerhalb des erlaubten Bereichs.'),
    ).toBeVisible();
  });

  it('lädt nach einem Versionskonflikt den aktuellen Stand', async () => {
    const requests = stubServer({
      ...server(),
      [`PUT ${RULES}`]: { status: 409, body: { status: 409, code: 'STALE_VERSION' } },
    });
    await renderPage(<SumReviewRulesPage />, HEADING);
    await screen.findByRole('group', { name: 'Eintrag 1' });
    await save();

    expect(await screen.findByRole('status')).toHaveTextContent(/inzwischen geändert/);
    expect(requests.filter((r) => r.call === `GET ${RULES}`)).toHaveLength(2);
  });
});
