/**
 * End-to-end tests of 048 „Sonstige“ Positionen: a trusted person proposes a free position (US1), the
 * office accepts it with a changed title and rejects another (US2), the trusted person is informed,
 * equal and similar free positions are evaluated over all mandates (US3) and assigned to a template
 * without changing the mandate (US4).
 *
 * Uses the fresh test accounts `e2e.150` (trusted person), `e2e.151` (becomes „Geschäftsführer“, then
 * „Schreibkraft“) and `e2eadmin.36` (grants the roles, decides too). All data is invented. The catalog
 * and the evaluation belong to the whole instance, so every run uses its own word in the titles.
 */
import { expect, test, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { createFarmMandate } from './support/mandates';
import { loggedInAs, personPage, renewOnPage } from './support/session';

/** Address of the proposals of all trusted persons. */
const PROPOSALS = '/geschaeftsstelle/vorschlaege';

/** Address of the evaluation. */
const EVALUATION = '/geschaeftsstelle/sonstige-positionen';

/** The reason of the rejection. */
const REASON = 'Gibt es schon unter anderem Namen.';

/**
 * Adds a free position over the form.
 *
 * @param page the page of the trusted person
 * @param mandate the mandate
 * @param title the title
 * @param amount the amount per item
 * @param propose whether to propose it for all
 */
async function addFreePosition(
  page: Page,
  mandate: string,
  title: string,
  amount: string,
  propose: boolean,
): Promise<void> {
  await page.goto(`/mandate/${mandate}`);
  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  const form = page.getByRole('dialog', { name: 'Position hinzufügen' });
  await expect(form.getByText('Auswahlliste wird geladen …')).toHaveCount(0);
  await form.getByLabel(/^Titel/).fill(title);
  await form.getByLabel(/^Betrag je Stück/).fill(amount);
  if (propose) {
    await form.getByLabel('Für alle Vertrauenspersonen vorschlagen').check();
    expect(await appearanceProblems(page, 'Position vorschlagen')).toEqual([]);
  }
  await form.getByRole('button', { name: 'Speichern' }).click();
  await expect(form).toHaveCount(0);
  await expect(page.getByRole('heading', { name: title })).toBeVisible();
}

/**
 * Switches roles of `e2e.151` and saves after the confirmation.
 *
 * @param admin the page „Konten und Rollen“ after a renewed login
 * @param roles the names of the roles to switch
 */
async function switchRoles(admin: Page, roles: readonly string[]): Promise<void> {
  const row = admin.getByRole('row', { name: /e2e\.151/ });
  for (const role of roles) {
    await row.getByRole('checkbox', { name: role }).click();
  }
  await row.getByRole('button', { name: 'Rollen ändern' }).click();
  await admin.getByRole('alertdialog').getByRole('button', { name: 'Rollen speichern' }).click();
  await expect(admin.getByRole('status')).toHaveText('Die Rollen von e2e.151 wurden geändert.');
}

/**
 * The stored mandate as text, to prove that an assignment leaves it as it is.
 *
 * @param page a page of its trusted person
 * @param mandate the mandate
 * @returns the answer of the server
 */
async function stored(page: Page, mandate: string): Promise<string> {
  const response = await page.request.get(`/api/mandates/${mandate}`);
  expect(response.status()).toBe(200);
  return response.text();
}

/**
 * What the browser keeps beside cookies.
 *
 * @param page the page
 * @returns the entries as text
 */
function browserStorage(page: Page): Promise<string> {
  return page.evaluate(async () =>
    JSON.stringify([
      Object.entries(sessionStorage),
      Object.entries(localStorage),
      (await indexedDB.databases()).length,
    ]),
  );
}

test('US1–US4: vorschlagen, entscheiden, auswerten und zuordnen', async ({
  browser,
  page: person,
}) => {
  test.setTimeout(240_000);
  // Letters only: digits would keep similar titles apart.
  const mark = String(Date.now() % 1_000_000).replace(/\d/g, (digit) =>
    'abcdefghik'.charAt(Number(digit)),
  );
  const proposed = `Kugelsilo ${mark}`;
  const accepted = `Rundsilo ${mark}`;
  const refusedTitle = `Zaunrolle ${mark}`;
  const [first, second] = [`Güllefass ${mark}`, `Gülefass ${mark}`];

  const personBreaches = await watchProtection(person);
  await loggedInAs(person, 'e2e.150');
  const mandate = await createFarmMandate(person, 'Hof Vorschlag');
  const other = await createFarmMandate(person, 'Hof Auswertung');
  await addFreePosition(person, mandate, proposed, '40.000', true);
  await addFreePosition(person, mandate, refusedTitle, '500', true);
  await addFreePosition(person, mandate, first, '9.000', false);
  await addFreePosition(person, other, second, '7.000', false);

  const office = await personPage(browser, 'e2e.151');
  const officeBreaches = await watchProtection(office);
  const admin = await (await browser.newContext()).newPage();
  await loggedInAs(admin, 'e2eadmin.36', 'Freigaben');
  await admin.goto('/verwaltung/konten');
  await renewOnPage(admin);
  await switchRoles(admin, ['Vertrauensperson', 'Geschäftsführer']);

  await test.step('US2: annehmen mit geändertem Titel, ablehnen mit Begründung', async () => {
    await office.goto(PROPOSALS);
    await expect(office.getByRole('link', { name: /^Vorschläge \(\d+\)$/ })).toBeVisible();
    await expect(office.getByRole('row', { name: new RegExp(proposed) })).toContainText('e2e.150');
    expect(await appearanceProblems(office, 'Vorschläge')).toEqual([]);

    await office.getByRole('button', { name: `Vorschlag „${proposed}“ annehmen` }).click();
    const dialog = office.getByRole('dialog', { name: 'Vorschlag annehmen' });
    await dialog.getByLabel(/^Titel/).fill(accepted);
    expect(await appearanceProblems(office, 'Vorschlag annehmen')).toEqual([]);
    await dialog.getByRole('button', { name: 'Vorlage anlegen' }).click();
    await expect(
      office.getByText(`Der Vorschlag wurde angenommen. Die Vorlage „${accepted}“ gilt für alle.`),
    ).toBeVisible();
    await expect(office.getByRole('heading', { name: 'Vorschläge', level: 1 })).toBeFocused();

    // An administrator decides as well.
    await admin.goto(PROPOSALS);
    await admin.getByRole('button', { name: `Vorschlag „${refusedTitle}“ ablehnen` }).click();
    const rejection = admin.getByRole('dialog', { name: 'Vorschlag ablehnen' });
    await rejection.getByLabel(/^Begründung/).fill(REASON);
    await rejection.getByRole('button', { name: 'Endgültig ablehnen' }).click();
    await expect(admin.getByText('Der Vorschlag wurde abgelehnt.')).toBeVisible();
  });

  await test.step('US1: die Vertrauensperson erfährt die Entscheidungen', async () => {
    await person.goto('/mandate');
    await expect(person.getByText('Über 2 Vorschläge von Ihnen wurde entschieden.')).toBeVisible();
    await person.getByRole('link', { name: 'Meine Vorschläge ansehen' }).click();
    await expect(person.getByRole('row', { name: new RegExp(proposed) })).toContainText(accepted);
    await expect(person.getByRole('row', { name: new RegExp(refusedTitle) })).toContainText(REASON);
    expect(await appearanceProblems(person, 'Meine Vorschläge')).toEqual([]);
    await person.goto('/mandate');
    await expect(person.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
    await expect(person.getByText(/Vorschläge von Ihnen/)).toHaveCount(0);

    await person.goto(`/mandate/${other}`);
    await person.getByRole('button', { name: 'Position hinzufügen' }).click();
    const form = person.getByRole('dialog', { name: 'Position hinzufügen' });
    await form.getByLabel('Vorlage suchen').fill(accepted);
    await expect(form.getByRole('button', { name: new RegExp(`^${accepted}`) })).toBeVisible();
    await form.getByRole('button', { name: 'Abbrechen' }).click();
  });

  const before = [await stored(person, mandate), await stored(person, other)];
  await test.step('US3: ähnliche freie Positionen stehen beieinander, ohne Mandat', async () => {
    await office.goto(EVALUATION);
    await office.getByLabel('Titel suchen').fill(mark);
    const rows = office.getByRole('row').filter({ hasText: mark });
    // The accepted proposal has a template now; the rejected position stays free.
    await expect(rows).toHaveCount(3);
    await expect(rows.filter({ hasText: 'ähnlich' })).toHaveCount(2);
    await expect(rows.filter({ hasText: first })).toContainText('9.000,00 €');
    await expect(office.getByRole('main')).not.toContainText('Hof Auswertung');
    expect(await appearanceProblems(office, 'Sonstige Positionen')).toEqual([]);
  });

  await test.step('US4: beide einer neuen Vorlage zuordnen, eine wieder lösen', async () => {
    for (const title of [first, second]) {
      await office.getByRole('checkbox', { name: new RegExp(`^„${title}“`) }).check();
    }
    await office.getByRole('button', { name: 'Zuordnen', exact: true }).click();
    const choice = office.getByRole('dialog', { name: 'Vorlage zuordnen' });
    await expect(choice.getByLabel('Vorlage suchen')).toBeVisible();
    expect(await appearanceProblems(office, 'Vorlage zuordnen')).toEqual([]);
    await choice.getByRole('button', { name: 'Neue Vorlage' }).click();
    const created = office.getByRole('dialog', { name: 'Neuer Vorlage zuordnen' });
    await created.getByRole('button', { name: 'Vorlage anlegen und zuordnen' }).click();
    await expect(office.getByText(/^2 Positionen der Vorlage „.+“ zugeordnet\.$/)).toBeVisible();
    await expect(office.getByRole('row').filter({ hasText: mark })).toHaveCount(1);
    expect([await stored(person, mandate), await stored(person, other)]).toEqual(before);

    await person.goto(`/mandate/${other}`);
    await person
      .getByRole('listitem')
      .filter({ hasText: second })
      .getByRole('button', { name: 'Ändern' })
      .click();
    await expect(person.getByText(/^Aus der Vorlage „Gül+efass/)).toBeVisible();

    await office.getByLabel('Anzeige').selectOption('assigned');
    await office.getByRole('button', { name: `Zuordnung von „${second}“ aufheben` }).click();
    await office
      .getByRole('alertdialog')
      .getByRole('button', { name: 'Zuordnung aufheben' })
      .click();
    await expect(office.getByText('Zuordnung aufgehoben: 1 Position.')).toBeVisible();
  });

  await test.step('FR-005: eine Schreibkraft hat keinen Zugang', async () => {
    expect(await browserStorage(office)).toBe('[[],[],0]');
    expect(await browserStorage(person)).toBe('[[],[],0]');
    await admin.goto('/verwaltung/konten');
    await switchRoles(admin, ['Geschäftsführer', 'Schreibkraft']);
    await office.goto(EVALUATION);
    await expect(office).toHaveURL('/geschaeftsstelle');
    await expect(office.getByRole('link', { name: /^Vorschläge/ })).toHaveCount(0);
    for (const path of ['/api/office/position-proposals', '/api/office/other-positions']) {
      expect((await office.request.get(path)).status()).toBe(403);
      expect((await person.request.get(path)).status()).toBe(403);
    }
  });
  expect([...personBreaches, ...officeBreaches]).toEqual([]);
});
