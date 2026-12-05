/**
 * End-to-end tests of 003 US2 "Konto zurücksetzen", acceptance scenarios 1, 2, 3, 5 and 7 (003
 * tasks.md T042). Scenario 4 is checked by `ResetCodeIT`, scenario 6 by `ResetCodeIT` and `ResetIT`.
 *
 * Uses the seeded administrators `e2eadmin.09` and `e2eadmin.10` and the trusted persons `e2e.67`
 * and `e2e.68`. The reset code is read from the one-time display of the administrator.
 */
import { expect, test, type Page } from '@playwright/test';
import { createMandate, loggedInAs, OWN_PASSWORD, renewOnPage } from './support/session';

/** New password of the reset. */
const NEW_PASSWORD = 'ein neues langes Passwort nach dem Zuruecksetzen';

/**
 * Opens the accounts of the administration with a renewed login.
 *
 * @param page the page of the administrator
 */
async function accountsRenewed(page: Page): Promise<void> {
  await page.getByRole('link', { name: 'Konten und Rollen' }).click();
  await expect(page.getByRole('heading', { name: 'Konten und Rollen', level: 1 })).toBeVisible();
  await renewOnPage(page);
}

/**
 * Creates a reset code in the row of an account and reads it from the one-time display.
 *
 * @param page the page of the administrator
 * @param username the account
 * @param action the label of the action
 * @returns the code
 */
async function createCode(page: Page, username: string, action: string): Promise<string> {
  const row = page.getByRole('row', { name: new RegExp(username.replace('.', '\\.')) });
  await row.getByRole('button', { name: action }).click();
  const dialog = page.getByRole('alertdialog');
  await expect(dialog).toContainText(username);
  await dialog.getByRole('button', { name: 'Rücksetzcode erzeugen' }).click();
  const shown = page.getByRole('region', { name: `Rücksetzcode für ${username}` });
  const code = (await shown.locator('output').textContent()) ?? '';
  expect(code).toMatch(/^[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$/);
  await shown.getByRole('button', { name: 'Code übergeben, schließen' }).click();
  await expect(row).toContainText('Zurücksetzen ausstehend, Code gültig bis');
  return code;
}

test('US2: Zurücksetzen, ersetzter Code abgewiesen, Neueinrichtung mit neuen Faktoren', async ({
  browser,
  page,
}) => {
  const person = await (await browser.newContext()).newPage();
  await loggedInAs(person, 'e2e.67');
  await createMandate(person, 'Ruth Ruecksetzhof');
  await loggedInAs(page, 'e2eadmin.09', 'Freigaben');
  await accountsRenewed(page);

  // Scenario 1: the code is shown once, the sessions of the account end.
  const first = await createCode(page, 'e2e.67', 'Zurücksetzen');
  expect(
    await page.evaluate(() =>
      JSON.stringify([Object.entries(localStorage), Object.entries(sessionStorage)]),
    ),
  ).not.toContain(first);
  expect(page.url()).not.toContain(first);
  await person.reload();
  await expect(person.getByRole('heading', { name: 'Anmelden' })).toBeVisible();

  // Scenario 5: a new code replaces the old one.
  const second = await createCode(page, 'e2e.67', 'Neuen Rücksetzcode erzeugen');

  // Scenario 3: the replaced code is refused neutrally.
  await person
    .getByRole('link', { name: 'Zugang verloren? Mit Rücksetzcode neu einrichten' })
    .click();
  await expect(person.getByRole('heading', { name: 'Zugang zurücksetzen' })).toBeVisible();
  await person.getByLabel('Benutzerkennung').fill('e2e.67');
  await person.getByLabel('Rücksetzcode').fill(first);
  await person.getByRole('button', { name: 'Code prüfen' }).click();
  await expect(person.getByRole('alert')).toHaveText(
    'Benutzerkennung oder Rücksetzcode sind nicht gültig. Bitte prüfen Sie die Eingabe oder wenden Sie sich an Ihren Administrator.',
  );

  // Scenario 2: the valid code, typed in lower case without hyphens, leads to new factors.
  await person.getByLabel('Rücksetzcode').fill(second.replaceAll('-', '').toLowerCase());
  await person.getByRole('button', { name: 'Code prüfen' }).click();
  await expect(person.getByRole('heading', { name: 'Neues Passwort festlegen' })).toBeVisible();
  await expect(person.getByText(/Das Zurücksetzen muss bis/)).toBeVisible();
  await person.getByLabel('Neues Passwort').fill(NEW_PASSWORD);
  await person.getByRole('button', { name: 'Passwort speichern' }).click();
  await person.getByRole('button', { name: 'Passkey registrieren' }).click();
  await expect(person.getByRole('heading', { name: 'Ersatzcodes sichern' })).toBeVisible();
  await person.getByLabel('Ich habe die Ersatzcodes sicher aufbewahrt.').check();
  await person.getByRole('button', { name: 'Weiter' }).click();
  await expect(person.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
  // SC-004: the mandate is unchanged and readable after the reset.
  await expect(person.getByRole('cell', { name: 'Ruth Ruecksetzhof' })).toBeVisible();

  await person.getByRole('button', { name: 'Abmelden' }).click();
  await person.getByLabel('Benutzerkennung').fill('e2e.67');
  await person.getByLabel('Passwort', { exact: true }).fill(OWN_PASSWORD);
  await person.getByRole('button', { name: 'Weiter' }).click();
  await expect(person.getByRole('alert')).toContainText('Die Anmeldung war nicht möglich');
  await person.getByLabel('Benutzerkennung').fill('e2e.67');
  await person.getByLabel('Passwort', { exact: true }).fill(NEW_PASSWORD);
  await person.getByRole('button', { name: 'Weiter' }).click();
  await person.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();
  await expect(person.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
});

test('US2: Widerruf – die bisherigen Faktoren gelten wieder', async ({ browser, page }) => {
  const person = await (await browser.newContext()).newPage();
  await loggedInAs(person, 'e2e.68');
  await loggedInAs(page, 'e2eadmin.10', 'Freigaben');
  await accountsRenewed(page);
  await createCode(page, 'e2e.68', 'Zurücksetzen');

  // Scenario 7: revoking makes the account active with its old factors.
  const row = page.getByRole('row', { name: /e2e\.68/ });
  await row.getByRole('button', { name: 'Rücksetzcode widerrufen' }).click();
  await page
    .getByRole('alertdialog')
    .getByRole('button', { name: 'Rücksetzcode widerrufen' })
    .click();
  await expect(page.getByRole('status')).toContainText('wurde widerrufen');
  await expect(row).toContainText('freigeschaltet');

  await person.reload();
  await person.getByLabel('Benutzerkennung').fill('e2e.68');
  await person.getByLabel('Passwort', { exact: true }).fill(OWN_PASSWORD);
  await person.getByRole('button', { name: 'Weiter' }).click();
  await person.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();
  await expect(person.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
});
