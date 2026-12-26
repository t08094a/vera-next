/**
 * Tests of the explanation of "Optierend" and of the conversion preview in the edit form
 * (008 US1 to US3; FR-002 to FR-011; plan.md T-O3, T-O5, T-O6).
 */
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer, type StubAnswer } from '../../test/session';
import { MandateCreatePage } from './MandateCreatePage';
import { MandateEditPage } from './MandateEditPage';
import type { Mandate } from './mandateFormValues';

/** Path of the mandate. */
const PATH = `/api/mandates/${MANDATE_ID}`;

/** Sums of a farm, stored with VAT. */
const GROSS_SUMS = {
  harvestValue: '10700.00',
  deadStock: '119000.00',
  deadStockCommercial: '0.00',
  deadStockSingleItems: '2380.00',
  livestock: '23800.00',
  householdContents: '50000.00',
  precautionaryCover: '11900.00',
  fireBrigadeCosts: '5950.00',
  clearanceAndSalvageCosts: '1190.00',
};

/**
 * A general position with quantity 1 whose amount makes up a whole sum.
 *
 * @param insuredSum the field name of the sum
 * @param amount the amount
 * @returns the position
 */
function wholeSum(insuredSum: string, amount: string): NonNullable<Mandate['positions']>[number] {
  return {
    id: insuredSum.padEnd(22, 'x').slice(0, 22),
    kind: 'GENERAL',
    insuredSum,
    title: insuredSum,
    amount,
    quantity: '1',
    value: amount,
    hasPhoto: false,
  };
}

/**
 * A stored mandate of a farm; the sums 1 to 4 follow one position each (017 FR-001).
 *
 * @param vatDeductible the stored value of "Optierend"
 * @param name the name of the policyholder
 * @returns the mandate
 */
function farm(vatDeductible: boolean | null, name = 'Hof Mustermann'): Mandate {
  const base = testMandate();
  return {
    ...base,
    // Changing „Optierend“ needs an open version of the insurance certificate (020 FR-003).
    openVersion: { number: 2, startedAt: '2026-11-01T09:00:00Z' },
    content: {
      ...base.content,
      policyholder: { lastName: name, contact: null },
      vatDeductible,
      insuredSums: GROSS_SUMS,
    },
    positions: [
      wholeSum('harvestValue', '10700.00'),
      wholeSum('deadStock', '119000.00'),
      wholeSum('deadStockSingleItems', '2380.00'),
      wholeSum('livestock', '23800.00'),
      wholeSum('householdContents', '50000.00'),
    ],
  };
}

/**
 * The shown amount of a sum 1 to 4, which is never typed (017 FR-005).
 *
 * @param label the label of the sum with its number
 * @returns the shown amount
 */
function shown(label: string): HTMLElement {
  return screen.getByRole('status', { name: label });
}

/** The rates the administrators offer (here the legal defaults with notes). */
const RATES: StubAnswer = {
  status: 200,
  body: {
    rates: [
      {
        rate: '19',
        label: 'Allgemeiner Steuersatz (§ 12 Abs. 1 UStG)',
        preselected: true,
        validFrom: '2021-01-01',
      },
      {
        rate: '7',
        label: 'Ermäßigter Steuersatz (§ 12 Abs. 2 UStG)',
        note: 'Nur für Gegenstände nach Anlage 2 UStG, zum Beispiel bestimmte Tiere.',
        preselected: false,
        validFrom: '2021-01-01',
      },
    ],
  },
};

/**
 * Renders the edit page for a stored mandate.
 *
 * @param mandate the stored mandate
 * @param rates the answer to the request of the VAT rates
 * @returns the recorded requests
 */
async function renderEdit(
  mandate: Mandate,
  rates: StubAnswer = RATES,
): Promise<ReturnType<typeof stubServer>> {
  const requests = stubServer({
    [`GET ${PATH}`]: { status: 200, body: mandate },
    [`PUT ${PATH}`]: { status: 200, body: mandate },
    'GET /api/organisation/vat-rates': rates,
  });
  const router = createMemoryRouter(
    [
      { path: '/mandate/:id/bearbeiten', element: <MandateEditPage /> },
      { path: '/mandate/:id', element: <h1>Ansicht</h1> },
    ],
    { initialEntries: [`/mandate/${MANDATE_ID}/bearbeiten`] },
  );
  render(<RouterProvider router={router} />);
  await screen.findByRole('heading', { name: 'Mandat 10042 bearbeiten' });
  return requests;
}

/**
 * Finds a field by its label without the required marker.
 *
 * @param label the label
 * @returns the field
 */
function field(label: string): HTMLElement {
  return screen.getByLabelText(
    new RegExp(`^(\\d[a-c]?[.)] )?${label}( \\(Einzelwert\\))?( \\*)?$`),
  );
}

/**
 * Chooses a value of "Optierend".
 *
 * @param option the visible option
 */
async function chooseVat(option: 'Ja' | 'Nein' | 'keine Angabe'): Promise<void> {
  await userEvent.selectOptions(field('Optierend'), option);
}

/**
 * Chooses „Ja“ on the edit page and waits until the rates are loaded and the preview is shown.
 */
async function chooseYesWithPreview(): Promise<void> {
  await chooseVat('Ja');
  await screen.findByRole('radio', { name: /^19 %/ });
}

/**
 * The preview section.
 *
 * @returns the section
 */
function preview(): HTMLElement {
  return screen.getByRole('region', { name: 'Vorschau: Summen ohne Umsatzsteuer' });
}

/**
 * The print sheet rendered into body.
 *
 * @returns the sheet, or null
 */
function sheet(): HTMLElement | null {
  return document.body.querySelector(':scope > .print-sheet');
}

describe('Erklärung „Optierend“', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('erklärt bei der Anlage Landwirte, Folgen, Häusliches Inventar und Quellen', async () => {
    stubServer({});
    const router = createMemoryRouter([{ path: '/', element: <MandateCreatePage /> }]);
    render(<RouterProvider router={router} />);
    await userEvent.click(screen.getByText('Was bedeutet „optierend“?'));
    const explanation = screen.getByText('Was bedeutet „optierend“?').closest('details');
    expect(explanation).not.toBeNull();
    const text = explanation?.textContent ?? '';
    expect(text).toContain('§ 24 Abs. 4 UStG');
    expect(text).toContain('mindestens fünf Kalenderjahre');
    expect(text).toContain('600.000 Euro');
    expect(text).toContain('Häusliches Inventar bleibt immer mit Umsatzsteuer');
    expect(text).toContain('keine Steuerberatung');
    expect(text).toContain('AFB 2010');
  });

  it('weist bei „Ja“ auf Netto-Summen hin und rechnet bei der Anlage nicht um', async () => {
    stubServer({});
    const router = createMemoryRouter([{ path: '/', element: <MandateCreatePage /> }]);
    render(<RouterProvider router={router} />);
    fireEvent.change(field('Vorsorgeversicherung'), { target: { value: '119' } });
    await chooseVat('Ja');
    expect(
      screen.getByText(
        'Optierend: Alle Beträge außer Häuslichem Inventar netto (ohne Umsatzsteuer) eingeben, auch die Positionen auf der Mandatsseite. Häusliches Inventar immer brutto.',
      ),
    ).toBeVisible();
    expect(screen.queryByRole('region', { name: /Vorschau/ })).toBeNull();
    expect(field('Vorsorgeversicherung')).toHaveValue('119');
  });
});

describe('Vorschau beim Wechsel auf optierend', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt die umgerechneten Summen mit 19 %, Häusliches Inventar unverändert', async () => {
    await renderEdit(farm(null));
    expect(screen.queryByRole('region', { name: /Vorschau/ })).toBeNull();
    expect(sheet()).toBeNull();

    await chooseYesWithPreview();

    const rows = within(preview()).getAllByRole('row');
    const deadStock = rows.find((row) => row.textContent.startsWith('2a) Totes Inventar1'));
    expect(deadStock).toHaveTextContent('119.000,00 €19 %100.000,00 €');
    const household = rows.find((row) => row.textContent.startsWith('4. Häusliches Inventar'));
    expect(household).toHaveTextContent('50.000,00 €unverändert (privat)50.000,00 €');
    expect(within(preview()).getByRole('radio', { name: /^19 %/ })).toBeChecked();
    // 224.920,00 € before; after: 50.000 + positions per piece rounded up to 50 € (9.000 +
    // 100.000 + 2.000 + 20.000) + single values 19.040 / 1,19 = 16.000
    const total = rows.find((row) => row.textContent.startsWith('Gesamte'));
    expect(total).toHaveTextContent('224.920,00 €197.000,00 €');
    // nothing changed in the form yet
    expect(shown('2a) Totes Inventar')).toHaveTextContent('119.000,00 €');
  });

  it('informiert über 7 % und rechnet nach Auswahl damit', async () => {
    await renderEdit(farm(false));
    await chooseYesWithPreview();
    expect(within(preview()).getByText(/bestimmte Tiere/)).toBeVisible();
    await userEvent.click(within(preview()).getByRole('radio', { name: /^7 %/ }));
    const harvest = within(preview())
      .getAllByRole('row')
      .find((row) => row.textContent.startsWith('1. Erntewerte'));
    expect(harvest).toHaveTextContent('10.700,00 €7 %10.000,00 €');
  });

  it('übernimmt die Beträge, macht es rückgängig und rechnet nie doppelt', async () => {
    const requests = await renderEdit(farm(null));
    await chooseYesWithPreview();
    await userEvent.click(screen.getByRole('button', { name: 'Umgerechnete Beträge übernehmen' }));
    expect(shown('2a) Totes Inventar')).toHaveTextContent('100.000,00 €');
    expect(shown('4. Häusliches Inventar')).toHaveTextContent('50.000,00 €');
    // the preview still shows the amounts before the conversion
    expect(within(preview()).getAllByText('119.000,00 €')).toHaveLength(1);

    await userEvent.click(within(preview()).getByRole('radio', { name: /^7 %/ }));
    // 119.000 / 1,07 = 111.214,95, rounded up per piece to full 50 €
    expect(shown('2a) Totes Inventar')).toHaveTextContent('111.250,00 €');

    await userEvent.click(screen.getByRole('button', { name: 'Übernahme rückgängig machen' }));
    expect(shown('2a) Totes Inventar')).toHaveTextContent('119.000,00 €');

    await userEvent.click(within(preview()).getByRole('radio', { name: /^19 %/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Umgerechnete Beträge übernehmen' }));
    await userEvent.click(screen.getByRole('button', { name: 'Änderungen speichern' }));
    await waitFor(() => {
      expect(requests.some((r) => r.call === `PUT ${PATH}`)).toBe(true);
    });
    const sent = requests.find((r) => r.call === `PUT ${PATH}`)?.body as {
      content: { vatDeductible: boolean; insuredSums: Record<string, string> };
    };
    expect(sent.content.vatDeductible).toBe(true);
    expect(sent.content.insuredSums.deadStock).toBe('100000.00');
    expect(sent.content.insuredSums.householdContents).toBe('50000.00');
  });

  it('rechnet bei Übernahme auch die Positionen um und sendet den Satz (010 FR-030)', async () => {
    const stored: Mandate = {
      ...farm(null),
      positions: [
        {
          id: 'p'.repeat(22),
          kind: 'GENERAL',
          insuredSum: 'deadStock',
          title: 'Mähwerk',
          amount: '59501.00',
          quantity: '2',
          value: '119002.00',
          hasPhoto: false,
        },
      ],
    };
    const requests = await renderEdit(stored);
    expect(screen.queryByRole('textbox', { name: /Totes Inventar$/ })).toBeNull();
    await chooseYesWithPreview();
    await userEvent.click(screen.getByRole('button', { name: 'Umgerechnete Beträge übernehmen' }));
    // 59.501,00 / 1,19 = 50.000,84 per piece, rounded up to 50.050,00, × 2
    expect(shown('2a) Totes Inventar')).toHaveTextContent('100.100,00 €');
    await userEvent.click(screen.getByRole('button', { name: 'Änderungen speichern' }));
    await waitFor(() => {
      expect(requests.some((r) => r.call === `PUT ${PATH}`)).toBe(true);
    });
    const sent = requests.find((r) => r.call === `PUT ${PATH}`)?.body as {
      positionsVatRate?: string;
      content: { insuredSums: Record<string, string> };
    };
    expect(sent.positionsVatRate).toBe('19');
    expect(sent.content.insuredSums.deadStock).toBe('100100.00');
  });

  it('speichert ohne Übernahme die Beträge des Formulars', async () => {
    const requests = await renderEdit(farm(null));
    await chooseYesWithPreview();
    await userEvent.click(screen.getByRole('button', { name: 'Änderungen speichern' }));
    await waitFor(() => {
      expect(requests.some((r) => r.call === `PUT ${PATH}`)).toBe(true);
    });
    const sent = requests.find((r) => r.call === `PUT ${PATH}`)?.body as {
      positionsVatRate?: string;
      content: { insuredSums: Record<string, string> };
    };
    expect(sent.content.insuredSums.deadStock).toBe('119000.00');
    expect(sent.positionsVatRate).toBeUndefined();
  });

  it('lässt nach Zurückstellen die Rücknahme der Übernahme zu', async () => {
    await renderEdit(farm(null));
    await chooseYesWithPreview();
    await userEvent.click(screen.getByRole('button', { name: 'Umgerechnete Beträge übernehmen' }));
    await chooseVat('keine Angabe');
    expect(screen.queryByRole('region', { name: /Vorschau/ })).toBeNull();
    expect(sheet()).toBeNull();
    expect(shown('2a) Totes Inventar')).toHaveTextContent('100.000,00 €');
    await userEvent.click(screen.getByRole('button', { name: 'Übernahme rückgängig machen' }));
    expect(shown('2a) Totes Inventar')).toHaveTextContent('119.000,00 €');
  });

  it('zeigt keine Vorschau, wenn das Mandat schon optierend ist, aber den Hinweis beim Widerruf', async () => {
    await renderEdit(farm(true));
    expect(screen.queryByRole('region', { name: /Vorschau/ })).toBeNull();
    await chooseVat('Nein');
    expect(screen.getByText(/Nicht mehr optierend/)).toBeVisible();
    expect(screen.queryByRole('region', { name: /Vorschau/ })).toBeNull();
  });

  it('bietet die heute gültigen gepflegten Sätze mit Zeitraum an und meldet, wenn sie fehlen', async () => {
    await renderEdit(farm(null), {
      status: 200,
      body: {
        rates: [
          {
            rate: '7',
            label: 'Ermäßigter Steuersatz',
            preselected: false,
            validFrom: '2021-01-01',
          },
          {
            rate: '5.5',
            label: 'Übergangssatz',
            note: 'Nur bis Jahresende.',
            preselected: true,
            validFrom: '2026-07-01',
            validUntil: '2026-12-31',
          },
        ],
      },
    });
    await chooseVat('Ja');
    expect(await screen.findByRole('radio', { name: '5,5 %: Übergangssatz' })).toBeChecked();
    expect(within(preview()).queryByRole('radio', { name: /^19 %/ })).toBeNull();
    expect(
      within(preview()).getByText('Gilt vom 01.07.2026 bis 31.12.2026. Nur bis Jahresende.'),
    ).toBeVisible();
    expect(within(preview()).getByText('Gilt seit 01.01.2021.')).toBeVisible();
    cleanup();
    vi.unstubAllGlobals();

    await renderEdit(farm(null), { status: 200, body: { rates: [] } });
    await chooseVat('Ja');
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Für heute ist kein Umsatzsteuersatz hinterlegt.',
    );
    expect(screen.queryByRole('region', { name: /Vorschau/ })).toBeNull();
    cleanup();
    vi.unstubAllGlobals();

    await renderEdit(farm(null), { status: 500, body: { status: 500, code: 'INTERNAL' } });
    await chooseVat('Ja');
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Die Umsatzsteuersätze konnten nicht geladen werden.',
    );
    expect(screen.queryByRole('region', { name: /Vorschau/ })).toBeNull();
  });

  it('markiert nicht lesbare Beträge', async () => {
    await renderEdit(farm(null));
    fireEvent.change(field('Feuerwehrkosten'), { target: { value: '12,3,4' } });
    await chooseYesWithPreview();
    expect(within(preview()).getAllByText('nicht umrechenbar').length).toBeGreaterThan(0);
  });
});

describe('Druckblatt', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('druckt über den Browser ein Blatt nur mit Nummer, Name, Summen und Hinweisen', async () => {
    const print = vi.fn();
    vi.stubGlobal('print', print);
    await renderEdit(farm(null, '<script>alert(1)</script>'));
    await chooseYesWithPreview();
    await userEvent.click(screen.getByRole('button', { name: 'Drucken / als PDF sichern' }));
    expect(print).toHaveBeenCalledOnce();

    const printed = sheet();
    expect(printed).not.toBeNull();
    const text = printed?.textContent ?? '';
    expect(text).toContain('Vorschau – noch nicht gespeichert');
    expect(text).toContain('10042');
    expect(text).toContain('<script>alert(1)</script>');
    expect(printed?.querySelector('script')).toBeNull();
    expect(text).toContain('§ 24 Abs. 4 UStG');
    expect(text).toContain('Häusliches Inventar ist privat');
    expect(text).toContain('Keine Steuerberatung');
    expect(text).toContain('100.000,00 €');
    expect(text).not.toContain('Musterweg');
    expect(text).not.toContain('DE89');
  });
});
