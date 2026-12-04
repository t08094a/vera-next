/**
 * End-to-end tests of 002 US3 "Konto freischalten oder ablehnen", acceptance scenarios 1 to 3
 * (002 tasks.md T052). Scenarios 4 and 5 are checked by `ApprovalIT`.
 *
 * Uses the seeded administrator `e2eadmin.03` and the fixed codes `approve` and `reject`.
 */
import { expect, test, type Browser, type Page } from '@playwright/test';
import { INVITATION_CODES } from './support/codes.mjs';
import { addVirtualPasskey } from './support/passkey';
import { loggedInAs, renewOnPage } from './support/session';

/**
 * Creates an account with a code in a new context; it waits for approval.
 *
 * @param browser the browser
 * @param code the code
 * @returns the page and the user name
 */
async function pendingAccount(
  browser: Browser,
  code: string,
): Promise<{ page: Page; username: string }> {
  const page = await (await browser.newContext()).newPage();
  await addVirtualPasskey(page);
  await page.goto('/konto-anlegen');
  await page.getByLabel('Einladungscode').fill(code);
  await page.getByRole('button', { name: 'Code prüfen' }).click();
  const username = (await page.locator('output.username-display').textContent()) ?? '';
  await page.getByLabel('Neues Passwort').fill('ein eigenes langes Passwort der Freigabe');
  await page.getByRole('button', { name: 'Passwort speichern' }).click();
  await page.getByRole('button', { name: 'Passkey registrieren' }).click();
  await page.getByLabel('Ich habe die Ersatzcodes sicher aufbewahrt.').check();
  await page.getByRole('button', { name: 'Weiter' }).click();
  await expect(page).toHaveURL(/\/freigabe-ausstehend$/);
  return { page, username };
}

test('US3-1/2/3: Liste, Freischalten wirkt sofort, Ablehnen beendet die Sitzung', async ({
  browser,
  page,
}) => {
  const approved = await pendingAccount(browser, INVITATION_CODES.approve);
  const rejected = await pendingAccount(browser, INVITATION_CODES.reject);
  await loggedInAs(page, 'e2eadmin.03', 'Freigaben');
  await expect(page.getByRole('cell', { name: approved.username })).toBeVisible();
  await expect(page.getByRole('cell', { name: rejected.username })).toBeVisible();

  await renewOnPage(page);
  await page
    .getByRole('row', { name: new RegExp(approved.username) })
    .getByRole('button', { name: 'Freischalten' })
    .click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Konto freischalten' }).click();
  await expect(page.getByRole('status')).toContainText('ist freigeschaltet');
  await approved.page.reload();
  await expect(approved.page).toHaveURL(/\/mandate$/);

  await page
    .getByRole('row', { name: new RegExp(rejected.username) })
    .getByRole('button', { name: 'Ablehnen' })
    .click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Konto ablehnen' }).click();
  await expect(page.getByRole('status')).toContainText('wurde abgelehnt');
  await rejected.page.reload();
  await expect(rejected.page).toHaveURL(/\/anmelden$/);
});
