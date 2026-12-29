/**
 * Tests of the product information sheet on the page „Anlagen zum Antrag“ (043 US1, FR-010 to FR-013,
 * FR-040; contracts/ui.md).
 */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { openPreviewDocument } from '../../shared/preview/previewDocument';
import { hasUnsavedChanges, UnsavedChanges } from '../../shared/UnsavedChanges';
import { stubLayout, testDocument } from '../../test/preview';
import { renderPage, stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { AnnexesPage } from './AnnexesPage';

vi.mock('../../shared/preview/previewDocument', async (original) => ({
  ...(await original<typeof import('../../shared/preview/previewDocument')>()),
  openPreviewDocument: vi.fn(),
}));

/** The address of the sheet. */
const SHEET_PATH = '/api/admin/annexes/PRODUCT_INFORMATION';

/** The request that publishes the sheet. */
const PUBLISH = `POST ${SHEET_PATH}/versions`;

/** An invented sheet. */
const SHEET = {
  company: 'Musterverein VVaG, Sitz Musterstadt, Deutschland',
  status: 'Kleinerer Verein',
  authority: 'Musteraufsicht, Musterstadt',
  product: 'Musterversicherung',
  notice: 'Nur ein Überblick.',
  type: 'Eine erfundene Versicherung.',
  insured: '- Sturm\n+ Glasbruch',
  notInsured: '- Vorsatz',
  restrictions: '- Selbstbehalt',
  area: '- Musterland',
  obligations: '- Schäden melden',
  payment: 'Einmal im Jahr.',
  term: 'Ein Jahr.',
  cancellation: 'Schriftlich.',
};

/** The labels of the form in their order; the last nine are prescribed by the regulation. */
const LABELS = [
  'Unternehmen (Name, Sitz und Mitgliedstaat)',
  'Aufsichtsrechtlicher Status',
  'Aufsichtsbehörde',
  'Produkt',
  'Hinweis auf die vollständigen Informationen',
  'Um welche Art von Versicherung handelt es sich?',
  'Was ist versichert?',
  'Was ist nicht versichert?',
  'Gibt es Deckungsbeschränkungen?',
  'Wo bin ich versichert?',
  'Welche Verpflichtungen habe ich?',
  'Wann und wie zahle ich?',
  'Wann beginnt und endet die Deckung?',
  'Wie kann ich den Vertrag kündigen?',
];

/** A published sheet. */
const PUBLISHED = {
  kind: 'PRODUCT_INFORMATION',
  current: { number: 1, publishedAt: '2026-12-28T10:00:00Z', sheet: SHEET },
  versions: [{ number: 1, publishedAt: '2026-12-28T10:00:00Z' }],
};

/** No version yet. */
const EMPTY = { kind: 'PRODUCT_INFORMATION', current: null, versions: [] };

/**
 * Renders the page with the sheet only.
 *
 * @param annex the state of the sheet
 * @param answers further answers of the server
 * @returns the recorded requests
 */
async function show(
  annex: object,
  answers: Record<string, StubAnswer> = {},
): Promise<StubRequest[]> {
  const requests = stubServer({
    'GET /api/auth/session': {
      status: 200,
      body: {
        step: 'AUTHENTICATED',
        username: 'admin.a',
        roles: ['ADMINISTRATOR'],
        reauthenticatedUntil: '2099-01-01T00:00:00Z',
      },
    },
    'GET /api/admin/annexes': { status: 200, body: { annexes: [annex] } },
    ...answers,
  });
  await renderPage(
    <UnsavedChanges>
      <AnnexesPage />
    </UnsavedChanges>,
    'Anlagen zum Antrag',
  );
  return requests;
}

/**
 * Presses a button.
 *
 * @param name its name
 */
async function press(name: string): Promise<void> {
  await userEvent.click(await screen.findByRole('button', { name }));
}

/**
 * An answer that refuses the sheet.
 *
 * @param errors the field errors
 * @returns the answer
 */
function invalid(...errors: { field: string; code: string }[]): StubAnswer {
  return { status: 422, body: { status: 422, code: 'VALIDATION_FAILED', errors } };
}

describe('ProductSheetForm (043 US1)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt 14 leere Pflichtfelder mit Hinweis und Zähler (US1.1, FR-010)', async () => {
    await show(EMPTY);

    await press('Produktinformationsblatt: Text eingeben');

    const fields = screen.getAllByRole('textbox');
    expect(fields).toHaveLength(14);
    fields.forEach((field, index) => {
      expect(field).toHaveAccessibleName(LABELS[index]);
      expect(field).toHaveValue('');
      expect(field).toHaveAttribute('aria-required', 'true');
      expect(field).toHaveAccessibleDescription(/\S+ 0 von [\d.]+ Zeichen$/);
    });
    expect(fields[0]).toHaveFocus();
    expect(screen.getByRole('group', { name: 'Kopf' })).toHaveTextContent('Zulassungsnummer');
    expect(screen.getByRole('group', { name: 'Abschnitte' })).toHaveTextContent('Zusatzleistung');
    expect(screen.getByText(/Zwei Seiten sind die Regel/)).toBeVisible();
    expect(hasUnsavedChanges()).toBe(false);
  });

  it('veröffentlicht alle Felder über der gelesenen Fassung (US1.3)', async () => {
    const next = { number: 2, publishedAt: '2026-12-29T10:00:00Z' };
    const changed = { ...SHEET, term: 'Zwei Jahre.' };
    const requests = await show(PUBLISHED, {
      [PUBLISH]: {
        status: 200,
        body: {
          ...PUBLISHED,
          current: { ...next, sheet: changed },
          versions: [next, ...PUBLISHED.versions],
        },
      },
    });
    await press('Produktinformationsblatt: Bearbeiten');
    const field = screen.getByLabelText('Wann beginnt und endet die Deckung?');
    expect(field).toHaveValue('Ein Jahr.');
    await userEvent.clear(field);
    await userEvent.type(field, 'Zwei Jahre.');
    expect(field).toHaveAccessibleDescription(/11 von 5\.000 Zeichen$/);
    expect(hasUnsavedChanges()).toBe(true);

    await press('Veröffentlichen');

    expect(
      await screen.findByText('Fassung 2 ist veröffentlicht und gilt ab sofort.'),
    ).toBeVisible();
    expect(requests.find(({ call }) => call === PUBLISH)?.body).toEqual({
      version: 1,
      sheet: changed,
    });
    expect(screen.queryByRole('textbox')).toBeNull();
    expect(hasUnsavedChanges()).toBe(false);
  });

  it('nennt Fehler am Feld und springt zum ersten (US1.4, SC-003)', async () => {
    await show(PUBLISHED, {
      [PUBLISH]: invalid(
        { field: 'sheet.insured', code: 'ITEM_REQUIRED' },
        { field: 'sheet.term', code: 'REQUIRED' },
        { field: 'sheet.company', code: 'TOO_MANY_LINES' },
      ),
    });
    await press('Produktinformationsblatt: Bearbeiten');

    await press('Veröffentlichen');

    const company = screen.getByLabelText('Unternehmen (Name, Sitz und Mitgliedstaat)');
    await waitFor(() => {
      expect(company).toHaveFocus();
    });
    expect(company).toHaveAccessibleDescription(/Der Text hat zu viele Zeilen\.$/);
    const insured = screen.getByLabelText('Was ist versichert?');
    expect(insured).toHaveAttribute('aria-invalid', 'true');
    expect(insured).toHaveAccessibleDescription(/mindestens einen Punkt/);
    expect(
      screen.getByLabelText('Wann beginnt und endet die Deckung?'),
    ).toHaveAccessibleDescription(/Bitte einen Text eingeben\.$/);
    expect(screen.getByLabelText('Produkt')).toHaveAttribute('aria-invalid', 'false');
  });

  it.each([
    ['TOO_MANY_PAGES', 'Das Blatt hat mehr als drei Seiten. Bitte kürzen.'],
    ['TOO_LONG', 'Das Blatt ist zu lang. Zusammen sind 20.000 Zeichen erlaubt.'],
  ])('nennt Fehler des ganzen Blattes: %s (US1.5)', async (code, text) => {
    await show(PUBLISHED, { [PUBLISH]: invalid({ field: 'sheet', code }) });
    await press('Produktinformationsblatt: Bearbeiten');

    await press('Veröffentlichen');

    expect(await screen.findByText(text)).toHaveClass('field-error');
    expect(screen.getByLabelText('Unternehmen (Name, Sitz und Mitgliedstaat)')).not.toHaveFocus();
    expect(screen.getByLabelText('Produkt')).toHaveValue('Musterversicherung');
  });

  it('zeigt das Probedokument mit den eingegebenen Feldern (US1.2)', async () => {
    stubLayout({ width: 500, wide: true });
    vi.mocked(openPreviewDocument).mockResolvedValue(testDocument(1));
    const requests = await show(PUBLISHED, {
      [`POST ${SHEET_PATH}/sample`]: { status: 200, body: {} },
    });
    await press('Produktinformationsblatt: Bearbeiten');

    await press('Probedokument ansehen');

    expect(
      await screen.findByRole('dialog', { name: 'Probedokument (erfundene Daten)' }),
    ).toBeVisible();
    expect(requests.at(-1)).toMatchObject({
      call: `POST ${SHEET_PATH}/sample`,
      body: { sheet: SHEET },
    });
  });

  it('weist auf eine geltende Textfassung hin und beginnt leer (US1.6)', async () => {
    const text = { number: 1, publishedAt: '2026-12-28T10:00:00Z', text: 'Alter Text' };
    await show({ ...PUBLISHED, current: text });

    expect(await screen.findByText(/Diese Fassung ist ein einfacher Text/)).toBeVisible();
    await press('Produktinformationsblatt: Bearbeiten');
    expect(screen.getByLabelText('Produkt')).toHaveValue('');
  });

  it('fragt vor dem Verwerfen nur nach einer Änderung', async () => {
    await show(PUBLISHED);
    await press('Produktinformationsblatt: Bearbeiten');
    await press('Abbrechen');
    expect(screen.queryByRole('textbox')).toBeNull();

    await press('Produktinformationsblatt: Bearbeiten');
    await userEvent.type(screen.getByLabelText('Produkt'), '!');
    await press('Abbrechen');
    const question = screen.getByRole('alertdialog');
    await userEvent.click(within(question).getByRole('button', { name: /[Vv]erwerfen/ }));
    expect(screen.queryByRole('textbox')).toBeNull();
    expect(hasUnsavedChanges()).toBe(false);
  });

  it('zeigt eine Fassung mit allen Bezeichnungen und Texten (FR-014)', async () => {
    await show(PUBLISHED, {
      [`GET ${SHEET_PATH}/versions/1`]: { status: 200, body: PUBLISHED.current },
    });
    await userEvent.click(await screen.findByText('Fassungen'));
    await press('Ansehen, Produktinformationsblatt, Fassung 1');

    const dialog = await screen.findByRole('dialog', {
      name: 'Produktinformationsblatt, Fassung 1',
    });
    expect(
      within(dialog)
        .getAllByRole('term')
        .map((term) => term.textContent),
    ).toEqual(LABELS);
    expect(
      within(dialog)
        .getAllByRole('definition')
        .map((text) => text.textContent),
    ).toEqual(Object.values(SHEET));
  });
});
