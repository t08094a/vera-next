/**
 * End-to-end test of 009 "SEPA-Lastschriftdatei für den Jahresbeitrag": an administrator enters
 * the creditor details and the premium rate and gives the role „Lastschrift“; another person
 * confirms the check of the creditor details (four eyes), looks at the preview and downloads the
 * file. Uses the seeded administrator `e2eadmin.17` and the trusted person `e2e.85`. All data is
 * invented.
 *
 * 027 "Beitragsregel mit Stichtag" is checked in the same test, because the settings of the
 * collection apply to all tests: hint when closing a late reduction, list of raised mandates,
 * printing, amount in the file and a reference day in the previous year. What depends on the real
 * date is computed from today, so the test also holds in January and February (027 research R9).
 */
import { readFile } from 'node:fs/promises';
import { expect, test, type Page } from '@playwright/test';
import {
  closeVersion,
  createMandate,
  loggedInAs,
  personPage,
  renewOnPage,
} from './support/session';
import { field } from './support/mandates';

/** Today in Europe/Berlin as ISO date. */
const TODAY = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' }).format(new Date());

/** The running fiscal year; it starts on 1 January by default. */
const YEAR = Number(TODAY.slice(0, 4));

/** The day after today. */
const TOMORROW = new Date(Date.parse(TODAY) + 86_400_000).toISOString().slice(0, 10);

/** The cutoff of the running year as shipped: the last day of February. */
const CUTOFF = new Date(Date.UTC(YEAR, 2, 0)).toISOString().slice(0, 10);

/** Whether a reduction from today comes too late for the running year. */
const LATE = TODAY > CUTOFF;

/** Policyholder of the mandate that is reduced from 150,000 € to 120,000 €. */
const REDUCED = 'Reduzierung Testhof';

/** Policyholder of the mandate without direct debit. */
const CASH = 'Barzahler Testhof';

/** Name of both print buttons. */
const PRINT = 'Liste drucken / als PDF sichern';

/**
 * Formats an ISO date like the pages do.
 *
 * @param iso the date
 * @returns for example `28.02.2026`
 */
function german(iso: string): string {
  return iso.split('-').reverse().join('.');
}

/**
 * Creates a mandate of 150,000 €, reduces it in version 2 to 120,000 € and closes that from today.
 * The hint appears for a day after the cutoff and disappears for January of the next year.
 *
 * @param person the page of the trusted person
 */
async function reduceLate(person: Page): Promise<void> {
  const id = await createMandate(person, REDUCED, '149200', {
    validFrom: `${String(YEAR - 1)}-01-01`,
  });
  await closeVersion(person, id);
  await person.goto(`/mandate/${id}`);
  const bar = person.getByRole('region', { name: 'Version des Versicherungsscheins' });
  await bar.getByRole('button', { name: 'Versicherungsschein aktualisieren' }).click();
  await expect(bar).toContainText('Version 2 in Bearbeitung (Entwurf)');
  await person.getByRole('link', { name: 'Bearbeiten' }).click();
  await field(person, 'Vorsorgeversicherung').fill('119.200,00');
  await person.getByRole('button', { name: 'Änderungen speichern' }).click();
  await bar.getByRole('button', { name: 'Version abschließen …' }).click();

  const dialog = person.getByRole('dialog', { name: 'Version 2 abschließen' });
  const from = dialog.getByLabel('Gültig ab');
  const hint = dialog.getByRole('note').filter({ hasText: 'sinkt durch diese Reduzierung nicht' });
  await expect(from).toHaveValue(TODAY);
  await from.fill(LATE ? TODAY : `${String(YEAR)}-03-01`);
  await expect(hint).toContainText(`Der Beitrag für ${String(YEAR)}`);
  await expect(hint).toContainText(`vom ${german(CUTOFF)}`);
  await expect(hint).toContainText('mindestens 150.000,00 €');
  await from.fill(`${String(YEAR + 1)}-01-01`);
  await expect(hint).toHaveCount(0);
  await from.fill(TODAY);
  await dialog.getByRole('button', { name: 'Abschließen' }).click();
  await expect(bar).toContainText('Version 2 (Reduzierung)');
}

/**
 * Checks the list of mandates with a higher sum and that each list prints alone.
 *
 * @param person the page with the preview of today
 */
async function checkLists(person: Page): Promise<void> {
  const preview = person.getByRole('region', { name: 'Vorschau' });
  const buttons = preview.getByRole('button', { name: PRINT });
  const sheet = person.locator('.print-sheet');
  if (LATE) {
    const row = preview.getByRole('row', { name: new RegExp(REDUCED) });
    await expect(row).toContainText('120.000,00 €');
    await expect(row).toContainText('150.000,00 €');
    await expect(row).toContainText('90,00 €');
    await expect(row).toContainText('Lastschrift');
    await buttons.first().click();
    await expect(sheet).toHaveCount(1);
    await expect(sheet).toContainText('Vertraulich – nur für den Beitragseinzug');
    await expect(sheet).toContainText(REDUCED);
    await expect(sheet).not.toContainText(CASH);
  } else {
    await expect(preview.getByRole('row', { name: new RegExp(REDUCED) })).toHaveCount(0);
  }
  await buttons.last().click();
  await expect(sheet).toHaveCount(1);
  await expect(sheet).toContainText(CASH);
  await expect(sheet).not.toContainText(REDUCED);
  await person.emulateMedia({ media: 'print' });
  await expect(sheet).toBeVisible();
  await expect(preview).toBeHidden();
  expect(await sheet.innerText()).not.toMatch(/DE\d{2}/);
  await person.emulateMedia({ media: 'screen' });
}

/**
 * Creates the file of the shown preview.
 *
 * @param person the page with preview and renewed login
 * @returns the XML
 */
async function createFile(person: Page): Promise<string> {
  const download = person.waitForEvent('download');
  await person.getByRole('button', { name: /^Datei für .* erzeugen und herunterladen$/ }).click();
  const file = await download;
  expect(file.suggestedFilename()).toMatch(/\.xml$/);
  return readFile(await file.path(), 'utf8');
}

/**
 * Finds the amounts of a debtor in a file.
 *
 * @param xml the file
 * @param debtor the account holder
 * @returns the amounts of all debits of this debtor
 */
function amountsOf(xml: string, debtor: string): string[] {
  return xml
    .split('<DrctDbtTxInf>')
    .slice(1)
    .filter((debit) => debit.includes(debtor))
    .map((debit) => /<InstdAmt Ccy="EUR">([\d.]+)</.exec(debit)?.[1] ?? 'missing');
}

/**
 * Collects for the last day of the previous year; tomorrow cannot be chosen.
 *
 * @param person the page of the holder of the role
 */
async function collectPreviousYear(person: Page): Promise<void> {
  const previous = String(YEAR - 1);
  await person.getByRole('radio', { name: 'Bestimmter Tag' }).check();
  const day = person.getByLabel('Stand vom');
  await expect(day).toHaveValue(`${previous}-12-31`);
  await expect(person.getByText(`Wirtschaftsjahr ${previous}`)).toBeVisible();
  await day.fill(TOMORROW);
  await expect(person.getByRole('alert')).toContainText('Bitte einen Tag zwischen');
  await expect(person.getByRole('button', { name: 'Vorschau anzeigen' })).toBeDisabled();
  await day.fill(`${previous}-12-31`);
  await person.getByRole('button', { name: 'Vorschau anzeigen' }).click();
  await expect(
    person.getByRole('heading', {
      name: `Vorschau Wirtschaftsjahr ${previous}, Stand 31.12.${previous}`,
    }),
  ).toBeVisible();
  // On that day version 1 applied; the reduction of this year does not count.
  expect(amountsOf(await createFile(person), REDUCED)).toEqual(['90.00']);
}

test('009 und 027: Einstellungen, Rolle Lastschrift, vier Augen, Stichtag, Listen und Dateien', async ({
  page,
  browser,
}) => {
  test.slow();
  const person = await personPage(browser, 'e2e.85');
  // Only a closed version 1 counts for the contribution (020 FR-018).
  await closeVersion(person, await createMandate(person, 'Beitrag Testhof', '250000'));

  await closeVersion(person, await createMandate(person, CASH, '99200', { directDebit: false }));
  await reduceLate(person);

  await loggedInAs(page, 'e2eadmin.17', 'Freigaben');
  await page.getByRole('link', { name: 'Beitragseinzug' }).click();
  await expect(page.getByRole('heading', { name: 'Beitragseinzug', level: 1 })).toBeVisible();
  await renewOnPage(page);
  await page.getByLabel('Gläubiger-Identifikationsnummer').fill('DE98ZZZ09999999999');
  await page.getByLabel('Name', { exact: true }).fill('Brandversicherung Musterdorf');
  await page.getByLabel('IBAN des Vereinskontos').fill('DE02120300000000202051');
  await page.getByRole('button', { name: 'Prämiensatz hinzufügen' }).click();
  const rate = page.getByRole('group', { name: 'Prämiensatz 1' });
  await rate.getByLabel('Satz in ‰').fill('0,6');
  await rate.getByLabel('Gültig ab').fill('2020-01-01');
  // 027: the last day of February applies without any input.
  const cutoff = page.getByRole('group', { name: 'Stichtag 1' });
  await expect(cutoff.getByLabel('Monat')).toHaveValue('2');
  await expect(cutoff.getByLabel('Tag', { exact: true })).toHaveValue('');
  await page.getByRole('button', { name: 'Einstellungen speichern' }).click();
  await expect(page.getByRole('status')).toContainText('Die Einstellungen wurden gespeichert.');
  await expect(page.getByText(/Gläubigerdaten:/)).toBeVisible();

  await page.getByRole('link', { name: /Konten und Rollen/ }).click();
  const row = page.getByRole('row', { name: /e2e\.85/ });
  await row.getByRole('checkbox', { name: 'Lastschrift' }).click();
  await row.getByRole('button', { name: 'Rollen ändern' }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Rollen speichern' }).click();
  await expect(page.getByRole('status')).toHaveText('Die Rollen von e2e.85 wurden geändert.');

  await person.goto('/beitragseinzug');
  await expect(person.getByRole('heading', { name: 'Beitragseinzug', level: 1 })).toBeVisible();
  const notice = person.getByRole('region', { name: 'Geänderte Gläubigerdaten' });
  await expect(notice).toContainText('e2eadmin.17');
  await expect(person.getByRole('button', { name: 'Vorschau anzeigen' })).toBeDisabled();
  await notice.getByRole('button', { name: 'Geprüft: Die neuen Gläubigerdaten stimmen' }).click();
  await expect(person.getByRole('status')).toContainText(
    'Prüfung der Gläubigerdaten ist bestätigt',
  );

  await expect(
    person.getByText(`Stichtag für Reduzierungen: ${german(CUTOFF)}`, { exact: true }),
  ).toBeVisible();
  await person.getByRole('button', { name: 'Vorschau anzeigen' }).click();
  const preview = person.getByRole('region', { name: 'Vorschau' });
  await expect(preview.getByText(/^\d+ Mandate, zusammen/).first()).toBeVisible();
  await checkLists(person);
  await renewOnPage(person);
  const xml = await createFile(person);
  expect(xml).toContain('urn:iso:std:iso:20022:tech:xsd:pain.008.001.08');
  expect(xml).toContain('DE98ZZZ09999999999');
  // 250,000 + 800 → 251,000 € rounded up to full thousands × 0.6 ‰ = 150.60 €.
  expect(amountsOf(xml, 'Beitrag Testhof')).toEqual(['150.60']);
  // 027: after the cutoff the 150,000 € of the cutoff still count, before it the 120,000 €.
  expect(amountsOf(xml, REDUCED)).toEqual([LATE ? '90.00' : '72.00']);
  expect(amountsOf(xml, CASH)).toEqual([]);
  expect(xml).not.toMatch(/1[25]0000/);
  await expect(person.getByRole('status')).toContainText('Die Datei wurde erzeugt');
  await expect(person.getByRole('heading', { name: /Erzeugte Dateien/ })).toBeVisible();

  await collectPreviousYear(person);
});
