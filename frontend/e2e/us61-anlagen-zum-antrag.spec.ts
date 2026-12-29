/**
 * End-to-end tests of 041 „Anlagen zum Antrag“ (quickstart.md): an administrator publishes the texts
 * (US1), trusted persons output single annexes and annexes in a profile (US2) and the SEPA direct
 * debit mandate only with direct debit (US3); the pages keep to the appearance from 320 pixels on.
 *
 * Uses the fresh accounts `e2eadmin.30`, `e2e.135` and `e2e.136`. All data and texts are invented. The
 * tests build on each other. Published texts stay, because versions are never removed (FR-011).
 */
import { expect, test, type Locator, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { confirmOutput, outputDialog } from './support/output';
import { pageSizes, press, preview, printedBy, savedFile, sheet } from './support/preview';
import {
  closeVersion,
  createMandate,
  loggedInAs,
  personPage,
  renewOnPage,
} from './support/session';

/** Button for the download in the version bar. */
const DOWNLOAD = 'Dokument herunterladen (PDF)';

/** Name of the own profile with annexes. */
const COMPLETE = 'Komplett mit Anlagen';

/**
 * The section of an annex.
 *
 * @param page the administration page
 * @param name the annex
 * @returns the section
 */
function section(page: Page, name: string): Locator {
  return page.getByRole('region', { name });
}

/**
 * Publishes a text that differs from the current one, also when the tests run again.
 *
 * @param page the administration page with a renewed login
 * @param name the annex
 * @param text the text
 */
async function publish(page: Page, name: string, text: string): Promise<void> {
  const part = section(page, name);
  await part.getByRole('button', { name: /(Text eingeben|Bearbeiten)$/ }).click();
  await part.getByLabel('Text', { exact: true }).fill(`${text}\nStand ${String(Date.now())}`);
  await part.getByRole('button', { name: 'Veröffentlichen' }).click();
  await expect(page.getByRole('status')).toHaveText(
    /^Fassung \d+ ist veröffentlicht und gilt ab sofort\.$/,
  );
  await expect(part.getByLabel('Text', { exact: true })).toHaveCount(0);
  await expect(part).toContainText(/Fassung \d+, gültig seit/);
}

/**
 * Enters the payee, unless an earlier test did.
 *
 * @param page the administration page with a renewed login
 */
async function ensurePayee(page: Page): Promise<void> {
  await page.goto('/verwaltung/beitragseinzug');
  const id = page.getByLabel('Gläubiger-Identifikationsnummer');
  await expect(id).toBeVisible();
  if ((await id.inputValue()) !== '') {
    return;
  }
  await id.fill('DE98ZZZ09999999999');
  await page.getByLabel('Name', { exact: true }).fill('Brandversicherung Musterdorf');
  await page.getByLabel('IBAN des Vereinskontos').fill('DE02120300000000202051');
  await page.getByRole('button', { name: 'Prämiensatz hinzufügen' }).click();
  const rate = page.getByRole('group', { name: 'Prämiensatz 1' });
  await rate.getByLabel('Satz in ‰').fill('0,6');
  await rate.getByLabel('Gültig ab').fill('2020-01-01');
  await page.getByRole('button', { name: 'Einstellungen speichern' }).click();
  await expect(page.getByRole('status')).toContainText('Die Einstellungen wurden gespeichert.');
}

/**
 * Opens the choice for printing or saving on the page of a mandate.
 *
 * @param page the page
 * @param mandate the mandate
 * @param button the button
 */
async function choose(page: Page, mandate: string, button: string): Promise<void> {
  await page.goto(`/mandate/${mandate}`);
  await page
    .getByRole('region', { name: 'Version des Versicherungsscheins' })
    .getByRole('button', { name: button })
    .click();
  await expect(outputDialog(page).getByRole('combobox')).toBeVisible();
}

/**
 * Counts the pages of a PDF of VERA, whose structure is not compressed.
 *
 * @param file the PDF
 * @returns the number of pages
 */
function pageCount(file: Buffer): number {
  return [...file.toString('latin1').matchAll(/\/Type\s*\/Page\b(?!s)/g)].length;
}

test.describe.configure({ mode: 'serial' });

test.describe('041: Anlagen zum Antrag', () => {
  /** The trusted person. */
  let person: Page;
  /** A mandate with direct debit. */
  let withDebit: string;
  /** A mandate without direct debit. */
  let withoutDebit: string;
  /** Breaches of the content security policy and requests to other servers. */
  let breaches: readonly string[];

  test.beforeAll(async ({ browser }) => {
    test.setTimeout(120_000);
    person = await personPage(browser, 'e2e.135');
    breaches = await watchProtection(person);
    withDebit = await createMandate(person, 'Anlagen Testhof');
    await closeVersion(person, withDebit);
    withoutDebit = await createMandate(person, 'Rechnung Testhof', '99200', {
      directDebit: false,
    });
    await closeVersion(person, withoutDebit);
  });

  test.afterAll(async () => {
    await person.context().close();
  });

  test('US1: Texte prüfen, ansehen, veröffentlichen und frühere Fassungen lesen', async ({
    page,
  }) => {
    test.setTimeout(180_000);
    const adminBreaches = await watchProtection(page);
    await loggedInAs(page, 'e2eadmin.30', 'Freigaben');
    await page.getByRole('link', { name: 'Anlagen zum Antrag' }).click();
    await expect(page.getByRole('heading', { level: 1, name: 'Anlagen zum Antrag' })).toBeVisible();
    await expect(
      page.getByRole('heading', { level: 2 }).filter({ hasNotText: 'anmelden' }),
    ).toHaveText([
      'Produktinformationsblatt',
      'Beratungsprotokoll',
      'Empfangsbestätigung',
      'Datenschutzinformation',
      'SEPA-Lastschriftmandat',
    ]);
    await renewOnPage(page);

    const notice = section(page, 'Datenschutzinformation');
    await notice.getByRole('button', { name: /(Text eingeben|Bearbeiten)$/ }).click();
    const field = notice.getByLabel('Text', { exact: true });
    await expect(field).toBeFocused();
    await field.fill('Mit Emoji 🐄');
    await notice.getByRole('button', { name: 'Veröffentlichen' }).click();
    await expect(notice.getByText(/Zeichen, die sich nicht drucken lassen/)).toBeVisible();
    expect.soft(await appearanceProblems(page, 'Anlage abgewiesen')).toEqual([]);

    await field.fill('# Verantwortlicher\nErfundener Verein.\n\n- Erster Punkt\n- Zweiter Punkt');
    await notice.getByRole('button', { name: 'Probedokument ansehen' }).click();
    await expect(sheet(page, 1)).toBeVisible();
    await expect(preview(page).getByText('Verantwortlicher')).toBeAttached();
    await press(page, 'Schließen');
    await notice.getByRole('button', { name: 'Abbrechen' }).click();
    await page
      .getByRole('alertdialog')
      .getByRole('button', { name: /verwerfen/i })
      .click();
    await expect(field).toHaveCount(0);

    await publish(page, 'Datenschutzinformation', '# Verantwortlicher\nErster Stand.');
    await publish(page, 'Datenschutzinformation', '# Verantwortlicher\nZweiter Stand.');
    await publish(page, 'Empfangsbestätigung', 'Ich habe die Unterlagen erhalten.');
    await notice.getByText('Fassungen').click();
    await notice
      .getByRole('button', { name: /^Ansehen/ })
      .nth(1)
      .click();
    const earlier = page.getByRole('dialog', { name: /^Datenschutzinformation, Fassung \d+$/ });
    await expect(earlier).toContainText('Erster Stand.');
    expect.soft(await appearanceProblems(page, 'Frühere Fassung')).toEqual([]);
    await page.keyboard.press('Escape');
    await expect(earlier).toHaveCount(0);

    await publish(page, 'SEPA-Lastschriftmandat', 'Ich ermächtige den Verein zum Einzug.');
    await ensurePayee(page);
    expect(adminBreaches).toEqual([]);
  });

  test('US2: einzelne Anlage speichern und drucken, fehlender Text wird genannt', async () => {
    await choose(person, withDebit, DOWNLOAD);
    const dialog = outputDialog(person);
    const saved = await savedFile(person, () => confirmOutput(person, 'Datenschutzinformation'));
    expect(saved.name).toMatch(/^Datenschutzinformation-\d+-V1\.pdf$/);
    expect(saved.content.subarray(0, 5).toString()).toBe('%PDF-');
    expect(pageCount(saved.content)).toBe(1);

    await choose(person, withDebit, 'Drucken …');
    const printed = await printedBy(person, () => confirmOutput(person, 'Empfangsbestätigung'));
    expect(pageSizes(printed)).toHaveLength(1);

    // No test publishes this text, so its absence can be checked.
    await choose(person, withDebit, DOWNLOAD);
    await confirmOutput(person, 'Beratungsprotokoll');
    await expect(dialog.getByRole('alert')).toContainText('ist noch kein Text hinterlegt');
    expect.soft(await appearanceProblems(person, 'Anlage ohne Text')).toEqual([]);
  });

  test('US2 und US3: Profil mit Anlagen, SEPA nur bei Einzugsermächtigung', async () => {
    await person.goto('/einstellungen');
    const settings = person.getByRole('region', { name: 'Druck- und PDF-Profile' });
    await settings.getByRole('button', { name: 'Neues PDF-Profil' }).click();
    const form = person.getByRole('dialog', { name: 'Neues PDF-Profil' });
    await form.getByLabel('Name').fill(COMPLETE);
    await form.getByLabel('Dokument 1', { exact: true }).selectOption('PRIVACY_NOTICE');
    await form.getByRole('button', { name: 'Dokument hinzufügen' }).click();
    await form.getByLabel('Dokument 2', { exact: true }).selectOption('SEPA_MANDATE');
    await expect(form.getByText(/nur bei Einzugsermächtigung/)).toBeVisible();
    expect.soft(await appearanceProblems(person, 'Profil mit Anlagen')).toEqual([]);
    await form.getByRole('button', { name: 'Speichern' }).click();
    await expect(form).toHaveCount(0);

    await choose(person, withDebit, DOWNLOAD);
    const two = await savedFile(person, () => confirmOutput(person, COMPLETE));
    expect(pageCount(two.content)).toBe(2);
    await choose(person, withoutDebit, DOWNLOAD);
    const one = await savedFile(person, () => confirmOutput(person, COMPLETE));
    expect(pageCount(one.content)).toBe(1);

    await choose(person, withDebit, DOWNLOAD);
    const sepa = await savedFile(person, () => confirmOutput(person, 'SEPA-Lastschriftmandat'));
    expect(sepa.name).toMatch(/^SEPA-Lastschriftmandat-\d+-V1\.pdf$/);
    await choose(person, withoutDebit, DOWNLOAD);
    await confirmOutput(person, 'SEPA-Lastschriftmandat');
    await expect(outputDialog(person).getByRole('alert')).toHaveText(
      'Für dieses Mandat liegt keine Einzugsermächtigung vor.',
    );
    expect.soft(await appearanceProblems(person, 'Ohne Einzugsermächtigung')).toEqual([]);
    expect(breaches).toEqual([]);
  });

  test('Fremde Mandate geben keine Anlage heraus (FR-030)', async ({ browser }) => {
    const other = await personPage(browser, 'e2e.136');
    const status = await other.evaluate(
      async (id) => (await fetch(`/api/mandates/${id}/versions/1/output/PRIVACY_NOTICE`)).status,
      withDebit,
    );
    expect(status).toBe(404);
    expect(await other.evaluate(async () => (await fetch('/api/admin/annexes')).status)).toBe(403);
    await other.context().close();
  });
});
