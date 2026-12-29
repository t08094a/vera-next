/**
 * End-to-end tests of 040 „Erinnerung an die Überprüfung der Versicherungssummen“: list and hint of a
 * due mandate with a new version (US1), „Überprüft, keine Änderung“ with a note (US2), the harvest
 * value after changed prices (US3) and the settings of the administration (US4).
 *
 * Uses the fresh test accounts `e2e.133`, `e2e.134` and `e2eadmin.29`. All data is invented. The day a
 * version was closed is changed in the local database, because no test can wait for years. The
 * changed rule and the prices are removed at the end, so that other tests see the default.
 */
import { expect, test, type Page } from '@playwright/test';
import { appearanceProblems } from './support/appearance';
import { moveClosing, removePrices, storePrices } from './support/database';
import { createFarmMandate } from './support/mandates';
import { closeVersion, loggedInAs, renewOnPage } from './support/session';

/** Today in Berlin as ISO date. */
const TODAY = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' }).format(new Date());

/** Name of the hint at a mandate. */
const HINT = 'Versicherungssummen überprüfen';

/** Address of the list. */
const LIST = '/mandate/ueberpruefung';

/**
 * A day relative to today.
 *
 * @param years the years to go back
 * @param days the days to go back additionally
 * @returns the ISO date
 */
function ago(years: number, days = 0): string {
  const date = new Date(`${TODAY}T12:00:00Z`);
  date.setUTCFullYear(date.getUTCFullYear() - years);
  date.setUTCDate(date.getUTCDate() - days);
  return date.toISOString().slice(0, 10);
}

/**
 * An ISO date as the page shows it.
 *
 * @param iso the date
 * @returns `TT.MM.JJJJ`
 */
function shown(iso: string): string {
  return iso.split('-').reverse().join('.');
}

/**
 * Creates a mandate whose version 1 was closed some time ago.
 *
 * @param page the logged in page
 * @param name the policyholder
 * @param closedOn the day of the closing
 * @returns the public ID
 */
async function closedMandate(page: Page, name: string, closedOn: string): Promise<string> {
  const id = await createFarmMandate(page, name);
  await closeVersion(page, id);
  moveClosing(id, `${closedOn}T11:00:00Z`);
  return id;
}

test('US1 und US2: fällige Mandate finden, neu fassen oder mit Vermerk bestätigen', async ({
  page,
}) => {
  test.setTimeout(120_000);
  await loggedInAs(page, 'e2e.133');
  const reviewed = await closedMandate(page, 'Hof Besprochen', ago(6));
  const renewed = await closedMandate(page, 'Hof Neufassung', ago(5));
  await closedMandate(page, 'Hof Aktuell', ago(5, -2));

  await test.step('US1: Zahl, Liste und Hinweis nennen genau die fälligen Mandate', async () => {
    await page.goto('/mandate');
    await expect(
      page.getByText('2 Mandate sind zur Überprüfung der Versicherungssummen fällig.'),
    ).toBeVisible();
    await page.getByRole('link', { name: 'Fällige Mandate ansehen' }).click();
    await expect(page).toHaveURL(LIST);
    const rows = page.getByRole('table').getByRole('row');
    await expect(rows).toHaveCount(3);
    await expect(rows.nth(1)).toContainText('Hof Besprochen');
    await expect(rows.nth(1)).toContainText(shown(ago(6)));
    await expect(rows.nth(1)).toContainText('Letzte Überprüfung vor mindestens 5 Jahren');
    await expect(rows.nth(2)).toContainText('Hof Neufassung');
    expect.soft(await appearanceProblems(page, 'Zur Überprüfung fällig')).toEqual([]);
  });

  await test.step('US1: neue Version anlegen; das Mandat bleibt bis zum Abschluss fällig', async () => {
    await page.getByRole('link', { name: 'Hof Neufassung' }).click();
    const hint = page.getByRole('region', { name: HINT });
    await expect(hint).toContainText(`Zuletzt überprüft am ${shown(ago(5))}.`);
    expect.soft(await appearanceProblems(page, 'Hinweis am Mandat')).toEqual([]);
    await hint.getByRole('button', { name: 'Neue Version anlegen' }).click();
    await expect(hint).toContainText('Version 2 ist in Bearbeitung.');
    await expect(hint.getByRole('button')).toHaveCount(0);
    await page.goto(LIST);
    await expect(page.getByRole('row', { name: /Hof Neufassung/ })).toContainText('Version 2');
    expect(new URL(page.url()).search).toBe('');
  });

  await test.step('US2: ohne Vermerk geht es nicht, mit Vermerk ruht der Hinweis', async () => {
    await page.goto(`/mandate/${reviewed}`);
    const hint = page.getByRole('region', { name: HINT });
    await hint.getByRole('button', { name: 'Überprüft, keine Änderung' }).click();
    const dialog = page.getByRole('dialog', { name: 'Überprüft, keine Änderung' });
    await expect(dialog).toContainText('Hof Besprochen');
    await expect(dialog).toContainText('Der Hinweis erscheint nach 1 Jahr wieder');
    await dialog.getByRole('button', { name: 'Überprüfung bestätigen' }).click();
    await expect(dialog.getByText('Bitte einen Vermerk eintragen.')).toBeVisible();
    await expect(dialog.getByLabel('Vermerk')).toBeFocused();
    expect.soft(await appearanceProblems(page, 'Überprüft, keine Änderung')).toEqual([]);
    await dialog.getByLabel('Vermerk').fill('Mit dem Mitglied besprochen');
    await dialog.getByRole('button', { name: 'Überprüfung bestätigen' }).click();

    await expect(page.getByText('Die Überprüfung ist festgehalten.')).toBeVisible();
    await expect(
      page.getByText(`Versicherungssummen zuletzt überprüft am ${shown(TODAY)}, keine Änderung.`),
    ).toBeVisible();
    await expect(hint).toHaveCount(0);
    expect(
      await page.evaluate(() =>
        JSON.stringify([Object.entries(sessionStorage), Object.entries(localStorage)]),
      ),
    ).not.toContain('besprochen');
    await page.goto('/mandate');
    await expect(page.getByText('1 Mandat ist zur Überprüfung')).toBeVisible();
  });

  await page.goto(`/mandate/${renewed}`);
  await expect(page.getByRole('region', { name: HINT })).toBeVisible();
});

test('US3 und US4: Erntewert nach veränderten Preisen, Frist durch den Administrator', async ({
  page,
  browser,
}) => {
  test.setTimeout(120_000);
  await loggedInAs(page, 'e2e.134');
  const months = [ago(1, 60).slice(0, 7), ago(0, 40).slice(0, 7)] as const;

  await test.step('US3: Mandat mit Getreide, danach steigen die Preise um 25 %', async () => {
    const id = await createFarmMandate(page, 'Hof Getreide');
    await page.goto(`/mandate/${id}`);
    await page.getByRole('button', { name: 'Position hinzufügen' }).click();
    await page.getByRole('combobox', { name: /^Versicherungssumme/ }).selectOption('harvestValue');
    await page.getByLabel(/^Fruchtart/).selectOption('GRAIN');
    await page.getByLabel(/^Fläche \(ha\)/).fill('70');
    await page.getByLabel(/^Ertrag \(dt je ha\)/).fill('80');
    await page.getByLabel(/^Preis \(€ je dt\)/).fill('20');
    await page.getByRole('button', { name: 'Speichern' }).click();
    await expect(page.getByText('70 ha × 80 dt/ha × 20,00 €/dt')).toBeVisible();
    await closeVersion(page, id);
    moveClosing(id, `${ago(1)}T11:00:00Z`);
    storePrices([
      { month: months[0], adoptedAt: `${ago(1, 55)}T06:00:00Z`, price: '20.00' },
      { month: months[1], adoptedAt: `${ago(0, 35)}T06:00:00Z`, price: '25.00' },
    ]);
    try {
      await page.goto(LIST);
      const row = page.getByRole('row', { name: /Hof Getreide/ });
      await expect(row).toContainText('gestiegen, der Erntewert wäre rund 25 % höher');
      await expect(row).not.toContainText('Letzte Überprüfung vor');
      await expect(page.getByText(/LfL-Preistelegramm/)).toBeVisible();
      await page.goto(`/mandate/${id}`);
      await expect(page.getByRole('region', { name: HINT })).toContainText('Erntewert');
    } finally {
      removePrices(months);
    }
  });

  await test.step('US4: mit einer Frist von 2 Jahren wird ein älteres Mandat fällig', async () => {
    await closedMandate(page, 'Hof Zweijahresfrist', ago(2));
    await page.goto(LIST);
    await expect(page.getByText('Zurzeit ist kein Mandat zur Überprüfung fällig.')).toBeVisible();

    const admin = await (await browser.newContext()).newPage();
    await loggedInAs(admin, 'e2eadmin.29', 'Freigaben');
    await admin.goto('/verwaltung/ueberpruefung');
    await expect(admin.getByRole('heading', { name: 'Überprüfung der Summen' })).toBeVisible();
    await renewOnPage(admin);
    const years = admin.getByLabel(/^Erinnern nach Jahren/);
    const save = admin.getByRole('button', { name: 'Regeln speichern' });
    await expect(years).toHaveValue('5');
    await years.fill('11');
    await save.click();
    await expect(admin.getByText('Der Wert liegt außerhalb des erlaubten Bereichs.')).toBeVisible();
    await years.fill('2');
    await save.click();
    await expect(admin.getByRole('status')).toContainText('Die Regeln wurden gespeichert.');

    await page.reload();
    await expect(page.getByRole('row', { name: /Hof Zweijahresfrist/ })).toContainText(
      'Letzte Überprüfung vor mindestens 2 Jahren',
    );
    await years.fill('5');
    await save.click();
    await expect(admin.getByRole('status')).toContainText('Die Regeln wurden gespeichert.');
    await admin.goto('/verwaltung/organisation');
    await expect(admin.getByText(/Überprüfung der Summen: vorher/).first()).toBeVisible();
    await admin.context().close();
  });
});
