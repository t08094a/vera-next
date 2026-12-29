/**
 * End-to-end tests of 046 „Meldungen an die Geschäftsstelle“: roles (US2), notices of two versions with
 * their certificate (US1), a signed one, a query with its answer (US4) and the end of a mandate (US3).
 *
 * Uses the fresh test accounts `e2e.146` (trusted person), `e2e.147` (becomes „Geschäftsführer“),
 * `e2eadmin.33` (grants the roles) and `e2eadmin.34` (administrator, becomes also „Schreibkraft“). All
 * data is invented. Other tests report their mandates too, so rows are found by the policyholder.
 */
import { expect, test, type Browser, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { addWholeSumPositions } from './support/mandates';
import { preview, sheet } from './support/preview';
import { closeVersion, createMandate, loggedInAs, renewOnPage } from './support/session';

/** Address of the list of notices. */
const LIST = '/geschaeftsstelle';

/** Policyholder of the reported mandate. */
const NAME = 'Hof Meldeweg';

/** The question of the office. */
const QUESTION = 'Stimmt der Bestand an Rindern?';

/** The answer of the trusted person. */
const ANSWER = 'Ja, der Bestand ist gezählt.';

/** A PNG of one pixel. */
const PNG = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==',
  'base64',
);

/**
 * Logs in a seeded account in its own browser context.
 *
 * @param browser the browser
 * @param username the account
 * @param home heading of its start page
 * @returns the page
 */
async function login(browser: Browser, username: string, home?: string): Promise<Page> {
  const page = await (await browser.newContext()).newPage();
  await loggedInAs(page, username, home);
  return page;
}

/**
 * Switches roles of an account and saves after the confirmation.
 *
 * @param page the page „Konten und Rollen“ after a renewed login
 * @param username the account
 * @param roles the names of the roles to switch
 */
async function switchRoles(page: Page, username: string, roles: readonly string[]): Promise<void> {
  const row = page.getByRole('row', { name: new RegExp(username.replaceAll('.', '\\.')) });
  for (const role of roles) {
    await row.getByRole('checkbox', { name: role }).click();
  }
  await row.getByRole('button', { name: 'Rollen ändern' }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Rollen speichern' }).click();
  await expect(page.getByRole('status')).toHaveText(`Die Rollen von ${username} wurden geändert.`);
}

/**
 * Opens a notice of the mandate from the list.
 *
 * @param page the page of the office
 * @param kind the kind of the notice
 */
async function openNotice(page: Page, kind: string): Promise<void> {
  await page.goto(LIST);
  await page
    .getByRole('row', { name: new RegExp(NAME) })
    .getByRole('link', { name: kind, exact: true })
    .click();
  await expect(
    page.getByRole('heading', { level: 1, name: new RegExp(`^${kind}, Mandat`) }),
  ).toBeVisible();
}

test('Rollen, Meldungen, Rückfrage und Löschung der Geschäftsstelle', async ({ page, browser }) => {
  test.setTimeout(240_000);
  const person = page;
  await loggedInAs(person, 'e2e.146');
  const manager = await login(browser, 'e2e.147');
  const breaches = await watchProtection(manager);
  const clerk = await login(browser, 'e2eadmin.34', 'Freigaben');
  const admin = await login(browser, 'e2eadmin.33', 'Freigaben');

  await test.step('US2: ein Administrator vergibt die Rollen, nicht an sich selbst', async () => {
    await manager.goto(LIST);
    await expect(manager.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
    await admin.goto('/verwaltung/konten');
    await expect(admin.getByRole('heading', { name: 'Konten und Rollen', level: 1 })).toBeVisible();
    await renewOnPage(admin);
    const own = admin.getByRole('row', { name: /e2eadmin\.33/ });
    await expect(own.getByRole('checkbox', { name: 'Geschäftsführer' })).toBeDisabled();
    await expect(own.getByRole('checkbox', { name: 'Schreibkraft' })).toBeDisabled();
    await switchRoles(admin, 'e2e.147', ['Vertrauensperson', 'Geschäftsführer']);
    await switchRoles(admin, 'e2eadmin.34', ['Schreibkraft']);

    await manager.goto('/mandate');
    await expect(manager).toHaveURL(LIST);
    await expect(manager.getByRole('heading', { name: 'Meldungen', level: 1 })).toBeVisible();
    await expect(manager.getByRole('link', { name: 'Meine Mandate' })).toHaveCount(0);
  });

  const mandate = await createMandate(person, NAME);
  await test.step('US1: zwei abgeschlossene Versionen ergeben zwei Meldungen', async () => {
    await closeVersion(person, mandate);
    await person.goto(`/mandate/${mandate}`);
    await person.getByRole('button', { name: 'Versicherungsschein aktualisieren' }).click();
    await expect(person.getByText(/Version 2/).first()).toBeVisible();
    await addWholeSumPositions(person, mandate, { livestock: '5000.00' });
    await closeVersion(person, mandate);

    await manager.goto(LIST);
    const rows = manager.getByRole('row', { name: new RegExp(NAME) });
    await expect(rows).toHaveCount(2);
    await expect(rows.nth(0)).toContainText('Erhöhung');
    await expect(rows.nth(0)).toContainText('neu');
    await expect(rows.nth(1)).toContainText('Neues Mandat');
    await expect(manager.getByRole('link', { name: /^Meldungen \([\d.]+\)$/ })).toBeVisible();
    expect.soft(await appearanceProblems(manager, 'Meldungen')).toEqual([]);
  });

  await test.step('US1: Änderungen und genau eine Seite Versicherungsschein', async () => {
    await openNotice(manager, 'Erhöhung');
    const sums = manager.getByRole('region', {
      name: 'Tabelle der geänderten Versicherungssummen',
    });
    await expect(sums.getByRole('row', { name: /Lebendes Inventar/ })).toContainText('5.000,00 €');
    await expect(manager.getByText('1 neu, 0 geändert, 0 entfernt')).toBeVisible();
    await expect(manager.getByText('Bestand')).toHaveCount(0);
    expect.soft(await appearanceProblems(manager, 'Meldung')).toEqual([]);

    await manager.getByRole('button', { name: 'Versicherungsschein ansehen' }).click();
    await expect(sheet(manager, 1)).toBeVisible();
    await expect(preview(manager).getByRole('group', { name: 'Seite 1 von 1' })).toBeVisible();
    await manager.keyboard.press('Escape');
    await expect(preview(manager)).toHaveCount(0);
  });

  await test.step('FR-026: der unterschriebene Versicherungsschein steht an der Meldung', async () => {
    await expect(
      manager.getByText('Noch kein unterschriebener Versicherungsschein abgelegt.'),
    ).toBeVisible();
    await person.goto(`/mandate/${mandate}`);
    await person.getByRole('button', { name: 'Dokument ablegen' }).click();
    const dialog = person.getByRole('alertdialog', { name: 'Unterschriebenes Dokument ablegen' });
    await expect(dialog.getByLabel('Version')).toHaveValue('2');
    await dialog
      .getByLabel('Datei', { exact: true })
      .setInputFiles({ name: 'scan.png', mimeType: 'image/png', buffer: PNG });
    await dialog.getByRole('button', { name: 'Dokument speichern' }).click();
    await expect(person.getByText('Das Dokument ist abgelegt.')).toBeVisible();

    await openNotice(manager, 'Erhöhung');
    await manager.getByRole('button', { name: /^Unterschriebener Versicherungsschein/ }).click();
    await expect(sheet(manager, 1)).toBeVisible();
    await manager.keyboard.press('Escape');
    await expect(preview(manager)).toHaveCount(0);
    expect.soft(await appearanceProblems(manager, 'Meldung mit Unterschrift')).toEqual([]);
  });

  await test.step('US4: Rückfrage stellen, in der Mandatsliste finden und beantworten', async () => {
    await manager.getByLabel('Rückfrage an die Vertrauensperson').fill(QUESTION);
    await manager.getByRole('button', { name: 'Rückfrage senden' }).click();
    await expect(manager.getByText('Die Rückfrage ist gesendet.')).toBeVisible();

    await person.goto('/mandate');
    await expect(
      person.getByText('Die Geschäftsstelle hat eine Rückfrage zu 1 Mandat.'),
    ).toBeVisible();
    expect.soft(await appearanceProblems(person, 'Mandatsliste mit Rückfrage')).toEqual([]);
    await person.getByRole('link', { name: new RegExp(`^\\d+, ${NAME}$`) }).click();
    const section = person.getByRole('region', { name: 'Rückfragen der Geschäftsstelle' });
    await expect(section).toContainText(QUESTION);
    expect.soft(await appearanceProblems(person, 'Mandat mit Rückfrage')).toEqual([]);
    await section.getByLabel('Ihre Antwort').fill(ANSWER);
    await section.getByRole('button', { name: 'Antwort senden' }).click();
    await expect(section.getByText('Die Antwort ist gesendet.')).toBeVisible();
    await expect(section.getByLabel('Ihre Antwort')).toHaveCount(0);
  });

  await test.step('US4: ungelesene Antwort geht vor, danach lässt sich die Meldung erledigen', async () => {
    const complete = manager.getByRole('button', { name: 'Als erledigt markieren' });
    await complete.click();
    await expect(
      manager.getByText('Es gibt eine neue Antwort. Bitte lesen Sie sie zuerst.'),
    ).toBeVisible();
    await expect(manager.getByText(ANSWER)).toBeVisible();
    await complete.click();
    await expect(manager.getByText('Die Meldung ist erledigt.')).toBeVisible();
    await manager.goto(LIST);
    await manager.getByLabel('Status').selectOption('Erledigt');
    await expect(manager.getByRole('row', { name: new RegExp(NAME) })).toContainText('e2e.147');
    expect(
      await manager.evaluate(() =>
        JSON.stringify([Object.entries(sessionStorage), Object.entries(localStorage)]),
      ),
    ).not.toContain('Meldeweg');
  });

  await test.step('FR-001: die Schreibkraft liest nur; Öffnen lässt die Meldung neu', async () => {
    await clerk.goto('/verwaltung/freigaben');
    await clerk.getByRole('link', { name: /^Meldungen/ }).click();
    await openNotice(clerk, 'Neues Mandat');
    await expect(clerk.getByRole('button', { name: 'Versicherungsschein ansehen' })).toBeVisible();
    await expect(clerk.getByRole('button', { name: 'Als erledigt markieren' })).toHaveCount(0);
    await expect(clerk.getByLabel('Rückfrage an die Vertrauensperson')).toHaveCount(0);
    await clerk.goto(LIST);
    await expect(clerk.getByRole('row', { name: new RegExp(NAME) })).toContainText('neu');
  });

  await test.step('US3: nach der Löschung bleibt nur die Meldung mit der Nummer', async () => {
    const number = await manager.evaluate(async () => {
      const answer = await fetch('/api/office/notices?status=OPEN&page=0');
      const { items } = (await answer.json()) as {
        items: { policyholderName: string | null; mandateNumber: number }[];
      };
      return items.find(({ policyholderName }) => policyholderName?.includes('Meldeweg') === true)
        ?.mandateNumber;
    });
    await person.goto(`/mandate/${mandate}`);
    await person.getByRole('button', { name: 'Als Fehlanlage löschen' }).click();
    await person.getByRole('button', { name: 'Endgültig löschen' }).click();
    await expect(person.getByText('Das Mandat wurde gelöscht.')).toBeVisible();

    await manager.goto(LIST);
    await expect(manager.getByRole('row', { name: new RegExp(NAME) })).toHaveCount(0);
    const removed = manager.getByRole('row', {
      name: new RegExp(`Mandat gelöscht ${String(number)}`),
    });
    await removed.getByRole('link').click();
    await expect(
      manager.getByText(/Der Versicherungsschein ist nicht mehr gültig\./),
    ).toBeVisible();
    await expect(manager.getByRole('button', { name: 'Versicherungsschein ansehen' })).toHaveCount(
      0,
    );
  });

  await test.step('US2: ohne die Rolle führt der nächste Aufruf hinaus', async () => {
    await switchRoles(admin, 'e2e.147', ['Vertrauensperson', 'Geschäftsführer']);
    await manager.goto(LIST);
    await expect(manager.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
  });
  expect(breaches).toEqual([]);
});
