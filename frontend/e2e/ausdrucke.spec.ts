/**
 * Prints of the browser as PDF, to compare them before and after a change of the appearance (031
 * FR-017, SC-005; specs/031-erscheinungsbild/quickstart.md, „Ausdrucke vergleichen“).
 *
 * Runs only with `E2E_PRINTS=<folder>`, alone on a fresh stack, with the test account `e2e.77`.
 * Everything that differs between two runs is fixed: the clock of the browser, mandate number and
 * times of the versions, the bank, and the preview of the collection, whose real content
 * depends on the day and on settings of administrators. So the files of two states must be equal
 * whenever they were created. All data is invented.
 */
import path from 'node:path';
import { expect, test, type Page } from '@playwright/test';
import type { components } from '../src/shared/api/schema';
import { addWholeSumPositions, createFarmMandate, field } from './support/mandates';
import { closeVersion, loggedInAs } from './support/session';

/** The data formats of the server. */
type Schemas = components['schemas'];

/** Folder for the PDFs, outside the repository; without it the file does not run. */
const FOLDER = process.env.E2E_PRINTS ?? '';

/** The fixed time of the browser; before every real run, so that no session looks expired. */
const NOW = new Date('2026-12-01T09:00:00+01:00');

/** One minute before the browser ends the session by inactivity (14:45 minutes, 001 FR-004). */
const ONE_MINUTE_LEFT = new Date(NOW.getTime() + (13 * 60 + 45) * 1000);

/** The bank of every mandate, invented; the real one follows from the directory of the Bundesbank. */
const BANK: Schemas['Bank'] = { name: 'Musterbank', place: 'Musterdorf', bic: 'MUSTDEFFXXX' };

/** The fiscal year of the fixed preview. */
const YEAR: Schemas['FiscalYear'] = { start: '2026-01-01', end: '2026-12-31', label: '2026' };

/** Premium rate of the fixed preview. */
const RATE: Schemas['PremiumRate'] = {
  validFrom: '2020-01-01',
  validUntil: null,
  perMille: '0.6',
  note: null,
};

/** Masked creditor of the fixed preview. */
const CREDITOR: Schemas['MaskedCreditor'] = {
  id: 'DE98ZZZ09999999999',
  name: 'Brandversicherung Musterdorf',
  iban: 'DE** **** **** **** **20 51',
  bic: null,
};

/** Fixed answer of `GET /api/contribution`. */
const OVERVIEW: Schemas['ContributionOverview'] = {
  today: '2026-12-01',
  earliestReferenceDate: '2025-01-01',
  suggestedReferenceDate: '2025-12-31',
  earliestDueDate: '2026-12-03',
  latestDueDate: '2026-12-31',
  creditor: CREDITOR,
  remittanceExample: 'Beitrag 2026, Mandat 4711',
  creditorNotice: null,
  creditorChecked: true,
  fiscalYears: [
    {
      ...YEAR,
      premiumRate: RATE,
      reductionCutoff: '2026-02-28',
      formatVersions: ['pain.008.001.08'],
      runs: [],
    },
  ],
};

/** Fixed answer of `POST /api/contribution/preview`, long enough for a second page. */
const PREVIEW: Schemas['ContributionPreview'] = {
  fiscalYear: YEAR,
  referenceDate: '2026-12-01',
  reductionCutoff: '2026-02-28',
  premiumRate: RATE,
  formatVersion: 'pain.008.001.08',
  dueDate: '2026-12-03',
  creditor: CREDITOR,
  debitCount: 1,
  debitSum: '90.00',
  listCount: 45,
  listSum: '2700.00',
  archivedCount: 0,
  changedNames: 0,
  list: Array.from({ length: 45 }, (_, index) => ({
    mandateNumber: 5001 + index,
    policyholder: `Barzahler Testhof ${String(index + 1)}`,
    street: 'Musterweg',
    houseNumber: String(index + 1),
    postalCode: '80331',
    city: 'München',
    totalInsuredSum: '100000.00',
    contributionBasis: '100000.00',
    contribution: '60.00',
    reason: 'NO_DIRECT_DEBIT' as const,
  })),
  raised: [
    {
      mandateNumber: 4711,
      policyholder: 'Reduzierung Testhof',
      totalInsuredSum: '120000.00',
      contributionBasis: '150000.00',
      contribution: '90.00',
      payment: 'DIRECT_DEBIT',
    },
    {
      mandateNumber: 5001,
      policyholder: 'Barzahler Testhof 1',
      totalInsuredSum: '80000.00',
      contributionBasis: '100000.00',
      contribution: '60.00',
      payment: 'CASH',
    },
  ],
  previousRuns: [],
};

/**
 * Fixes the clock of the browser and everything in the answers of the server that depends on the
 * run: mandate number, bank, times of the versions and the day of the depreciation.
 *
 * @param page the page
 */
async function fixVariableData(page: Page): Promise<void> {
  await page.clock.setFixedTime(NOW);
  await page.route('**/api/mandates/**', async (route) => {
    const response = await route.fetch();
    if (response.headers()['content-type']?.includes('json') !== true) {
      await route.fulfill({ response });
      return;
    }
    const body = (await response.text())
      .replaceAll(/"mandateNumber":\d+/g, '"mandateNumber":4711')
      .replaceAll(/"bank":\{[^}]*\}/g, `"bank":${JSON.stringify(BANK)}`)
      .replaceAll(/"(startedAt|closedAt)":"[^"]+"/g, '"$1":"2026-12-01T08:00:00Z"')
      .replaceAll(/"today":\{"date":"[^"]+"/g, '"today":{"date":"2026-12-01"');
    await route.fulfill({ response, body });
  });
}

/**
 * Answers the collection with fixed data and gives the role „Lastschrift“ in the browser only.
 *
 * @param page the page
 */
async function fixContribution(page: Page): Promise<void> {
  await page.route('**/api/auth/session', async (route) => {
    const response = await route.fetch();
    const state = (await response.json()) as Schemas['AuthState'];
    await route.fulfill({
      response,
      json: { ...state, roles: [...(state.roles ?? []), 'DIRECT_DEBIT'] },
    });
  });
  await page.route('**/api/contribution', (route) => route.fulfill({ json: OVERVIEW }));
  await page.route('**/api/contribution/preview', (route) => route.fulfill({ json: PREVIEW }));
}

/**
 * Prints the page as the browser would, with background colours, so that new surfaces show up too.
 *
 * @param page the page
 * @param name file name without ending
 */
async function print(page: Page, name: string): Promise<void> {
  await page.pdf({
    path: path.join(FOLDER, `${name}.pdf`),
    format: 'A4',
    preferCSSPageSize: true,
    printBackground: true,
  });
}

/**
 * Saves the open position form and waits until it is closed.
 *
 * @param page the page
 */
async function savePosition(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);
}

/**
 * Adds a kitchen with a position, a room that stays empty, and a single item with its plan. The
 * item has long reached its lowest value, so its value of today does not change with the year.
 *
 * @param page the page of the mandate
 */
async function addRoomsAndSingleItem(page: Page): Promise<void> {
  for (const kind of ['KITCHEN', 'LIVING_ROOM']) {
    await page.getByRole('button', { name: 'Raum oder Gruppe hinzufügen' }).click();
    const dialog = page.getByRole('dialog', { name: 'Raum hinzufügen' });
    await dialog.getByLabel(/^Art/).selectOption(kind);
    await dialog.getByRole('button', { name: 'Speichern' }).click();
    await expect(dialog).toHaveCount(0);
  }
  const sum = page.getByRole('combobox', { name: /^Versicherungssumme/ });
  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  await sum.selectOption('householdContents');
  await page.getByRole('combobox', { name: 'Raum', exact: true }).selectOption({ label: 'Küche' });
  await page.getByLabel(/^Titel/).fill('Einbauküche');
  await page.getByLabel(/^Betrag je Stück/).fill('8.000');
  await savePosition(page);

  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  await sum.selectOption('deadStockSingleItems');
  await page.getByLabel(/^Titel/).fill('Mähdrescher');
  await page.getByLabel(/^Betrag je Stück/).fill('140.000');
  const item = page.getByRole('group', { name: /Einzelstück über 50\.000 €/ });
  await item
    .getByRole('group', { name: /außerhalb des Versicherungsbetriebs/ })
    .getByRole('radio', { name: 'Ja' })
    .check();
  await item.getByLabel(/^Erste Abschreibung zum/).fill('2010-01-01');
  await item.getByLabel(/^Preis in Euro/).fill('119.000');
  await savePosition(page);
}

test.skip(FOLDER === '', 'only with E2E_PRINTS=<folder>');

test('031: Ausdrucke für den Vergleich erzeugen', async ({ page }) => {
  test.slow();
  await fixVariableData(page);
  await loggedInAs(page, 'e2e.77');
  const id = await createFarmMandate(page, 'Hof Ausdruck');
  await addWholeSumPositions(page, id, {
    deadStock: { amount: '29750.00', quantity: '4' },
    livestock: '23800.00',
    householdContents: '50000.00',
  });
  await page.goto(`/mandate/${id}`);
  await addRoomsAndSingleItem(page);
  await closeVersion(page, id);

  await page.goto(`/mandate/${id}/version/1`);
  await expect(
    page.getByRole('heading', { name: 'Version 1 des Versicherungsscheins' }),
  ).toBeVisible();
  await expect(page.getByText('Mähdrescher').first()).toBeVisible();
  await print(page, 'fruehere-version');

  // Version 2 in progress: the page with the most content, including changes and list of versions.
  await page.goto(`/mandate/${id}`);
  const bar = page.getByRole('region', { name: 'Version des Versicherungsscheins' });
  await bar.getByRole('button', { name: 'Versicherungsschein aktualisieren' }).click();
  await expect(bar).toContainText('Version 2 in Bearbeitung (Entwurf)');
  await addWholeSumPositions(page, id, { deadStock: '500.00' });
  await page.reload();
  await expect(bar).toContainText('neu: Bestand');
  await expect(page.getByRole('region', { name: 'Versionen' })).toContainText('Version 1');
  await expect(page.getByText('Musterbank').first()).toBeVisible();
  await print(page, 'mandat');

  await bar.getByRole('button', { name: 'Version verwerfen …' }).click();
  const question = page.getByRole('alertdialog');
  await expect(question).toBeVisible();
  await print(page, 'mandat-rueckfrage');
  await question.getByRole('button', { name: 'Abbrechen' }).click();

  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  const form = page.getByRole('dialog', { name: 'Position hinzufügen' });
  await expect(form).toBeVisible();
  await print(page, 'mandat-formular');
  await form.getByRole('button', { name: 'Abbrechen' }).click();

  await page.clock.setFixedTime(ONE_MINUTE_LEFT);
  const warning = page.getByRole('alertdialog', { name: 'Sitzung endet bald' });
  await expect(warning).toContainText('1:00 Minuten');
  await print(page, 'mandat-sitzungswarnung');
  await page.clock.setFixedTime(NOW);
  await expect(warning).toHaveCount(0);

  await page.goto(`/mandate/${id}/bearbeiten`);
  await field(page, 'Optierend').selectOption('Ja');
  await expect(
    page.getByRole('region', { name: 'Vorschau: Summen ohne Umsatzsteuer' }),
  ).toBeVisible();
  await print(page, 'umstellungsvorschau');

  await fixContribution(page);
  await page.goto('/beitragseinzug');
  await page.getByRole('button', { name: 'Vorschau anzeigen' }).click();
  const buttons = page.getByRole('button', { name: 'Liste drucken / als PDF sichern' });
  const sheet = page.locator('.print-sheet');
  await buttons.first().click();
  await expect(sheet).toContainText('Reduzierung Testhof');
  await print(page, 'beitragseinzug-hoehere-summe');
  await buttons.last().click();
  await expect(sheet).toContainText('Barzahler Testhof 45');
  await print(page, 'beitragseinzug-ohne-lastschrift');
});
