/**
 * Tests of the page of the VAT rates with kinds and periods (008 FR-012, FR-013; contracts/ui.md).
 */
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { VatRatesPage } from './VatRatesPage';

/** The legal defaults, never changed. */
const DEFAULTS = {
  kinds: [
    {
      label: 'Allgemeiner Steuersatz (§ 12 Abs. 1 UStG)',
      preselected: true,
      periods: [
        { rate: '19', validFrom: '2007-01-01', validUntil: '2020-06-30' },
        { rate: '16', validFrom: '2020-07-01', validUntil: '2020-12-31' },
        { rate: '19', validFrom: '2021-01-01' },
      ],
    },
    {
      label: 'Ermäßigter Steuersatz (§ 12 Abs. 2 UStG)',
      note: 'Nur für Gegenstände nach Anlage 2 UStG.',
      preselected: false,
      periods: [{ rate: '7', validFrom: '2021-01-01' }],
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

/**
 * The group of a kind.
 *
 * @param name the start of the legend, for example „Satzart 1“
 * @returns the group
 */
function kind(name: string): HTMLElement {
  return screen.getByRole('group', { name: new RegExp(`^${name}`) });
}

describe('VatRatesPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('meldet, wenn die Sätze nicht geladen werden konnten', async () => {
    stubServer({ ...server(), 'GET /api/admin/organisation/vat-rates': { status: 500 } });
    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');

    expect(
      await screen.findByText('Die Aktion war nicht möglich. Bitte erneut versuchen.'),
    ).toHaveClass('failure');
  });

  it('zeigt Satzarten mit Zeiträumen; offenes Ende ist leer, heute gültiger markiert', async () => {
    stubServer(server());

    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');

    expect(await screen.findByText(/Es gelten die gesetzlichen Sätze/)).toBeVisible();
    const general = kind('Satzart 1: Allgemeiner Steuersatz');
    expect(within(general).getByLabelText('In der Vorschau vorausgewählt')).toBeChecked();
    const second = within(general).getByRole('group', { name: 'Zeitraum 2: 16 %' });
    expect(within(second).getByLabelText('Gültig ab')).toHaveValue('2020-07-01');
    expect(within(second).getByLabelText(/Gültig bis/)).toHaveValue('2020-12-31');
    const third = within(general).getByRole('group', { name: 'Zeitraum 3: 19 % (gilt heute)' });
    expect(within(third).getByLabelText(/Gültig bis/)).toHaveValue('');
    expect(within(kind('Satzart 2')).getByLabelText(/Erläuterung/)).toHaveValue(
      'Nur für Gegenstände nach Anlage 2 UStG.',
    );
  });

  it('verlangt vor dem Speichern die erneute Anmeldung', async () => {
    stubServer(server(null));

    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(
      await screen.findByRole('button', { name: 'Umsatzsteuersätze speichern' }),
    ).toBeDisabled();
  });

  it('beendet einen Zeitraum, legt einen neuen an und speichert mit Version', async () => {
    const answers = server();
    answers['PUT /api/admin/organisation/vat-rates'] = {
      status: 200,
      body: {
        ...DEFAULTS,
        version: 1,
        lastChangedAt: '2030-01-02T10:00:00Z',
        lastChangedBy: 'admin.a',
      },
    };
    const requests = stubServer(answers);

    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');
    const reduced = await screen.findByRole('group', { name: /^Satzart 2/ });
    const current = within(reduced).getByRole('group', { name: /^Zeitraum 1/ });
    await userEvent.type(within(current).getByLabelText(/Gültig bis/), '2030-12-31');
    await userEvent.click(
      within(reduced).getByRole('button', { name: 'Zeitraum zu Satzart 2 hinzufügen' }),
    );
    const added = within(reduced).getByRole('group', { name: /^Zeitraum 2/ });
    await userEvent.type(within(added).getByLabelText(/Satz in Prozent/), '5,5');
    const from = within(added).getByLabelText('Gültig ab');
    await userEvent.clear(from);
    await userEvent.type(from, '2031-01-01');
    await userEvent.click(screen.getByRole('button', { name: 'Umsatzsteuersätze speichern' }));

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Die Umsatzsteuersätze wurden gespeichert.',
    );
    const saved = requests.find((r) => r.call === 'PUT /api/admin/organisation/vat-rates');
    const body = saved?.body as {
      version: number;
      kinds: { note: string | null; periods: unknown[] }[];
    };
    expect(body.version).toBe(0);
    expect(body.kinds[0]?.note).toBeNull();
    expect(body.kinds[0]?.periods[2]).toEqual({
      rate: '19',
      validFrom: '2021-01-01',
      validUntil: null,
    });
    expect(body.kinds[1]?.periods).toEqual([
      { rate: '7', validFrom: '2021-01-01', validUntil: '2030-12-31' },
      { rate: '5.5', validFrom: '2031-01-01', validUntil: null },
    ]);
    expect(screen.getByRole('status')).toHaveClass('success');
    expect(screen.getByRole('button', { name: 'Umsatzsteuersätze speichern' })).toHaveClass(
      'primary',
    );
    const changed = screen.getByText(/Zuletzt geändert am 02.01.2030, 11:00 von admin.a/);
    expect(within(changed).getByRole('link', { name: 'Organisation' })).toHaveAttribute(
      'href',
      '/verwaltung/organisation',
    );
  });

  it('legt eine Satzart mit offenem Zeitraum an, entfernt Zeiträume und Satzarten', async () => {
    stubServer(server());

    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');
    await userEvent.click(await screen.findByRole('button', { name: 'Satzart hinzufügen' }));
    const third = kind('Satzart 3');
    expect(within(third).getAllByRole('group')).toHaveLength(1);
    expect(within(third).getByLabelText(/Gültig bis/)).toHaveValue('');
    expect(within(third).queryByRole('button', { name: 'Zeitraum 1 entfernen' })).toBeNull();

    await userEvent.click(
      within(kind('Satzart 1')).getByRole('button', { name: 'Zeitraum 2 entfernen' }),
    );
    expect(within(kind('Satzart 1')).getAllByRole('group')).toHaveLength(2);

    await userEvent.click(screen.getByRole('button', { name: 'Satzart 3 entfernen' }));
    expect(screen.queryByRole('group', { name: /^Satzart 3/ })).toBeNull();
  });

  it('bietet höchstens sechs Satzarten an', async () => {
    stubServer(server());

    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');
    const add = await screen.findByRole('button', { name: 'Satzart hinzufügen' });
    for (let count = 2; count < 6; count++) {
      await userEvent.click(add);
    }

    expect(add).toBeDisabled();
  });

  it('zeigt Überschneidung, falsches Ende und Fehler der Liste am richtigen Feld', async () => {
    const answers = server();
    answers['PUT /api/admin/organisation/vat-rates'] = {
      status: 422,
      body: {
        status: 422,
        code: 'VALIDATION_FAILED',
        errors: [
          { field: 'kinds[0].periods[1].validFrom', code: 'OVERLAP' },
          { field: 'kinds[0].periods[0].validUntil', code: 'BEFORE_VALID_FROM' },
          { field: 'kinds[1].label', code: 'DUPLICATE' },
          { field: 'kinds', code: 'ONE_PRESELECTED_REQUIRED' },
        ],
      },
    };
    stubServer(answers);

    await renderPage(<VatRatesPage />, 'Umsatzsteuersätze');
    await userEvent.click(
      await screen.findByRole('button', { name: 'Umsatzsteuersätze speichern' }),
    );

    const general = kind('Satzart 1');
    const second = within(general).getByRole('group', { name: /^Zeitraum 2/ });
    expect(await within(second).findByText(/überschneidet sich/)).toBeVisible();
    expect(within(second).getByLabelText('Gültig ab')).toHaveAttribute('aria-invalid', 'true');
    const first = within(general).getByRole('group', { name: /^Zeitraum 1/ });
    expect(within(first).getByText('Das Ende darf nicht vor dem Beginn liegen.')).toBeVisible();
    expect(within(kind('Satzart 2')).getByText(/hat schon eine andere Satzart/)).toBeVisible();
    expect(screen.getByRole('alert')).toHaveTextContent('genau eine Satzart als vorausgewählt');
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
    expect(screen.getByRole('status')).toHaveClass('failure');
    await vi.waitFor(() => {
      expect(
        requests.filter((r) => r.call === 'GET /api/admin/organisation/vat-rates'),
      ).toHaveLength(2);
    });
  });
});
