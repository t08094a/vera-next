/**
 * End-to-end tests of 043 „Informationsblatt im EU-Layout“ (quickstart.md): an administrator fills the
 * fields of the sheet and publishes it (US1), enters the licence number (US3), and a trusted person
 * outputs the sheet for a mandate (US2); form and setting keep to the appearance from 320 pixels on.
 *
 * Uses the fresh accounts `e2eadmin.32` and `e2e.140`. All data and texts are invented. The tests build
 * on each other. The published sheet stays, because versions are never removed; the licence number is
 * removed at the end.
 */
import { expect, test, type Locator, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { confirmOutput, documentPages, outputDialog } from './support/output';
import { press, preview, savedFile, sheet } from './support/preview';
import {
  closeVersion,
  createMandate,
  loggedInAs,
  personPage,
  renewOnPage,
} from './support/session';

/** Invented texts by label, without the section of the first check. */
const TEXTS: Readonly<Record<string, string>> = {
  'Unternehmen (Name, Sitz und Mitgliedstaat)': 'Musterverein VVaG, Musterstadt, Deutschland',
  'Aufsichtsrechtlicher Status': 'Kleinerer Verein',
  Aufsichtsbehörde: 'Musteraufsicht, Aufsichtsplatz 1, 12345 Musterstadt',
  Produkt: 'Musterversicherung',
  'Hinweis auf die vollständigen Informationen': 'Nur ein Überblick über einen erfundenen Vertrag.',
  'Um welche Art von Versicherung handelt es sich?': 'Eine erfundene Versicherung.',
  'Was ist versichert?': '# Gefahren\n- Sturm\n- Hagel\n\n# Wählbar\n+ Glasbruch',
  'Was ist nicht versichert?': '- Vorsatz',
  'Wo bin ich versichert?': '- Im Musterland',
  'Welche Verpflichtungen habe ich?': '- Schäden sofort melden',
  'Wann und wie zahle ich?': 'Einmal im Jahr.',
  'Wann beginnt und endet die Deckung?': 'Ein Jahr lang.',
  'Wie kann ich den Vertrag kündigen?': 'Schriftlich.',
};

/** The section that is checked first. */
const RESTRICTIONS = 'Gibt es Deckungsbeschränkungen?';

/** The invented licence number. */
const LICENCE = 'MUSTER 4711/63';

/**
 * The section of the sheet.
 *
 * @param page the administration page
 * @returns the section
 */
function section(page: Page): Locator {
  return page.getByRole('region', { name: 'Produktinformationsblatt' });
}

/**
 * Saves the licence number on the page „Organisation“.
 *
 * @param page the page with a renewed login
 * @param number the number, empty to remove it
 * @param result the expected message
 */
async function saveLicence(page: Page, number: string, result: string): Promise<void> {
  const part = page.getByRole('region', { name: 'Zulassung als Versicherer' });
  await part.getByLabel('Zulassungsnummer (freiwillig)').fill(number);
  await part.getByRole('button', { name: 'Zulassungsnummer speichern' }).click();
  await expect(part.getByText(result)).toBeVisible();
}

test.describe.configure({ mode: 'serial' });

test.describe('043: Informationsblatt im EU-Layout', () => {
  /** The administrator. */
  let page: Page;
  /** Breaches of the content security policy and requests to other servers. */
  let breaches: readonly string[];

  test.beforeAll(async ({ browser }) => {
    test.setTimeout(60_000);
    page = await (await browser.newContext()).newPage();
    breaches = await watchProtection(page);
    await loggedInAs(page, 'e2eadmin.32', 'Freigaben');
  });

  test.afterAll(async () => {
    await page.context().close();
  });

  test('US1 und US3: Blatt prüfen, ansehen und veröffentlichen, mit Zulassungsnummer', async () => {
    test.setTimeout(180_000);
    await page.goto('/verwaltung/organisation');
    await renewOnPage(page);
    const licence = page.getByRole('region', { name: 'Zulassung als Versicherer' });
    await licence.getByLabel('Zulassungsnummer (freiwillig)').fill('4711 🐄');
    await licence.getByRole('button', { name: 'Zulassungsnummer speichern' }).click();
    await expect(licence.getByText(/^Erlaubt sind Buchstaben/)).toBeVisible();
    expect.soft(await appearanceProblems(page, 'Zulassungsnummer abgewiesen')).toEqual([]);
    await saveLicence(page, LICENCE, 'Die Zulassungsnummer wurde gespeichert.');

    await page.getByRole('link', { name: 'Anlagen zum Antrag' }).click();
    const part = section(page);
    await part.getByRole('button', { name: /(Text eingeben|Bearbeiten)$/ }).click();
    await expect(part.getByLabel('Unternehmen (Name, Sitz und Mitgliedstaat)')).toBeFocused();
    for (const [label, text] of Object.entries(TEXTS)) {
      await part.getByLabel(label, { exact: true }).fill(text);
    }
    const restrictions = part.getByLabel(RESTRICTIONS);
    await restrictions.fill('Ohne Punkt.');
    await part.getByRole('button', { name: 'Veröffentlichen' }).click();
    await expect(restrictions).toBeFocused();
    await expect(part.getByText(/^Hier braucht es mindestens einen Punkt/)).toBeVisible();
    expect.soft(await appearanceProblems(page, 'Informationsblatt abgewiesen')).toEqual([]);

    // Differs from the current version, also when the tests run again.
    await restrictions.fill(`- Selbstbehalt\n- Stand ${String(Date.now())}`);
    await part.getByRole('button', { name: 'Probedokument ansehen' }).click();
    await expect(sheet(page, 1)).toBeVisible();
    await expect(preview(page).getByText(RESTRICTIONS)).toBeAttached();
    await expect(preview(page).getByText(LICENCE)).toBeAttached();
    await expect(preview(page).getByText('Musteraufsicht, Aufsichtsplatz 1')).toBeAttached();
    await press(page, 'Schließen');

    await part.getByRole('button', { name: 'Veröffentlichen' }).click();
    await expect(page.getByRole('status')).toHaveText(
      /^Fassung \d+ ist veröffentlicht und gilt ab sofort\.$/,
    );
    await part.getByText('Fassungen').click();
    await part
      .getByRole('button', { name: /^Ansehen/ })
      .first()
      .click();
    const version = page.getByRole('dialog', { name: /^Produktinformationsblatt, Fassung \d+$/ });
    await expect(version.getByRole('term')).toHaveCount(14);
    await expect(version).toContainText('Schäden sofort melden');
    expect.soft(await appearanceProblems(page, 'Fassung des Informationsblatts')).toEqual([]);
    await page.keyboard.press('Escape');
    expect(breaches).toEqual([]);
  });

  test('US2: Blatt für ein Mandat ansehen und speichern', async ({ browser }) => {
    test.setTimeout(120_000);
    const person = await personPage(browser, 'e2e.140');
    const personBreaches = await watchProtection(person);
    const mandate = await createMandate(person, 'Informationsblatt Testhof');
    await closeVersion(person, mandate);
    await person.goto(`/mandate/${mandate}`);
    await person
      .getByRole('region', { name: 'Version des Versicherungsscheins' })
      .getByRole('button', { name: 'Dokument herunterladen (PDF)' })
      .click();
    await expect(outputDialog(person).getByRole('combobox')).toBeVisible();
    const saved = await savedFile(person, () => confirmOutput(person, 'Produktinformationsblatt'));
    expect(saved.name).toMatch(/^Produktinformationsblatt-\d+-V1\.pdf$/);
    expect(documentPages(saved.content)).toBe(1);
    expect(personBreaches).toEqual([]);
    await person.context().close();
  });

  test('US3: Zulassungsnummer wieder entfernen', async () => {
    await page.goto('/verwaltung/organisation');
    await saveLicence(page, '', 'Die Zulassungsnummer wurde entfernt.');
    await page.reload();
    await expect(page.getByText(/^Zulassungsnummer: vorher .*, jetzt/).first()).toBeVisible();
  });
});
