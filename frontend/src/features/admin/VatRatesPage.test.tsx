/**
 * Tests of the page of the VAT rates (008 FR-012, FR-013; contracts/ui.md).
 */
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { VatRatesPage } from './VatRatesPage';

/** The legal defaults, never changed. */
const DEFAULTS = {
  rates: [
    { rate: '19', label: 'Allgemeiner Steuersatz (§ 12 Abs. 1 UStG)', preselected: true },
    {
      rate: '7',
      label: 'Ermäßigter Steuersatz (§ 12 Abs. 2 UStG)',
      note: 'Nur für Gegenstände nach Anlage 2 UStG.',
      preselected: false,
    },
  ],
  version: 0,
};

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
    'GET /api/admin/organisation/vat-rates': { status: 200, body: DEFAULTS },
  };
}

describe('VatRatesPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('zeigt die gesetzlichen Sätze, solange niemand sie geändert hat', async () => {
    stubServer(server());

    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');

    expect(await screen.findByText(/Es gelten die gesetzlichen Sätze/)).toBeVisible();
    expect(screen.getByRole('group', { name: 'Satz 1: 19 %' })).toBeVisible();
    const second = screen.getByRole('group', { name: 'Satz 2: 7 %' });
    expect(within(second).getByLabelText(/Erläuterung/)).toHaveValue(
      'Nur für Gegenstände nach Anlage 2 UStG.',
    );
    expect(
      within(screen.getByRole('group', { name: 'Satz 1: 19 %' })).getByLabelText(
        'In der Vorschau vorausgewählt',
      ),
    ).toBeChecked();
  });

  it('verlangt vor dem Speichern die erneute Anmeldung', async () => {
    stubServer(server(null));

    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(
      await screen.findByRole('button', { name: 'Umsatzsteuersätze speichern' }),
    ).toBeDisabled();
  });

  it('fügt einen Satz mit Dezimalkomma hinzu, wählt ihn vor und speichert mit Version', async () => {
    const answers = server();
    answers['PUT /api/admin/organisation/vat-rates'] = {
      status: 200,
      body: {
        rates: [
          { ...DEFAULTS.rates[0], preselected: false },
          DEFAULTS.rates[1],
          { rate: '5.5', label: 'Testsatz für Übergang', preselected: true },
        ],
        version: 1,
        lastChangedAt: '2030-01-02T10:00:00Z',
        lastChangedBy: 'admin.a',
      },
    };
    const requests = stubServer(answers);

    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');
    await userEvent.click(await screen.findByRole('button', { name: 'Satz hinzufügen' }));
    const third = screen.getByRole('group', { name: 'Satz 3' });
    await userEvent.type(within(third).getByLabelText(/Satz in Prozent/), '5,5');
    await userEvent.type(within(third).getByLabelText(/Bezeichnung/), ' Testsatz für Übergang ');
    await userEvent.click(within(third).getByLabelText('In der Vorschau vorausgewählt'));
    await userEvent.click(screen.getByRole('button', { name: 'Umsatzsteuersätze speichern' }));

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Die Umsatzsteuersätze wurden gespeichert.',
    );
    const saved = requests.find((r) => r.call === 'PUT /api/admin/organisation/vat-rates');
    expect(saved?.body).toEqual({
      version: 0,
      rates: [
        { ...DEFAULTS.rates[0], note: null, preselected: false },
        DEFAULTS.rates[1],
        { rate: '5.5', label: 'Testsatz für Übergang', note: null, preselected: true },
      ],
    });
    const changed = screen.getByText(/Zuletzt geändert am 02.01.2030, 11:00 von admin.a/);
    expect(within(changed).getByRole('link', { name: 'Organisation' })).toHaveAttribute(
      'href',
      '/verwaltung/organisation',
    );
  });

  it('entfernt einen Satz; der letzte bleibt', async () => {
    const answers = server();
    stubServer(answers);

    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');
    await userEvent.click(await screen.findByRole('button', { name: 'Satz 2 entfernen' }));

    expect(screen.queryByRole('group', { name: /Satz 2/ })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Satz 1 entfernen' })).toBeNull();
  });

  it('bietet höchstens sechs Sätze an', async () => {
    stubServer(server());

    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');
    const add = await screen.findByRole('button', { name: 'Satz hinzufügen' });
    for (let count = 2; count < 6; count++) {
      await userEvent.click(add);
    }

    expect(add).toBeDisabled();
  });

  it('zeigt Fehler je Satz und für die Liste', async () => {
    const answers = server();
    answers['PUT /api/admin/organisation/vat-rates'] = {
      status: 422,
      body: {
        status: 422,
        code: 'VALIDATION_FAILED',
        errors: [
          { field: 'rates[1].rate', code: 'DUPLICATE' },
          { field: 'rates[1].label', code: 'INVALID_CHARACTERS' },
          { field: 'rates', code: 'ONE_PRESELECTED_REQUIRED' },
        ],
      },
    };
    stubServer(answers);

    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');
    await userEvent.click(
      await screen.findByRole('button', { name: 'Umsatzsteuersätze speichern' }),
    );

    const second = screen.getByRole('group', { name: 'Satz 2: 7 %' });
    expect(await within(second).findByText('Dieser Satz steht schon in der Liste.')).toBeVisible();
    expect(within(second).getByLabelText(/Bezeichnung/)).toHaveAttribute('aria-invalid', 'true');
    expect(within(second).getByText(/Erlaubt sind Buchstaben/)).toBeVisible();
    expect(screen.getByRole('alert')).toHaveTextContent('genau einen Satz als vorausgewählt');
    expect(screen.getByRole('status')).toHaveTextContent('Bitte die markierten Angaben prüfen.');
  });

  it('lädt nach einer zwischenzeitlichen Änderung den aktuellen Stand', async () => {
    const answers = server();
    answers['PUT /api/admin/organisation/vat-rates'] = {
      status: 409,
      body: { status: 409, code: 'STALE_VERSION' },
    };
    const requests = stubServer(answers);

    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');
    await userEvent.click(
      await screen.findByRole('button', { name: 'Umsatzsteuersätze speichern' }),
    );

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Die Umsatzsteuersätze wurden inzwischen geändert.',
    );
    await vi.waitFor(() => {
      expect(
        requests.filter((r) => r.call === 'GET /api/admin/organisation/vat-rates'),
      ).toHaveLength(2);
    });
  });
});
