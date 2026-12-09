/**
 * End-to-end test of 005 US5 "Rolle Export vergeben und kontrollieren", acceptance scenarios 1 to
 * 3 (005 tasks.md T022). Scenario 4 (no role management without the role Administrator) is
 * checked by `AuthorizationMatrixIT`. Uses the seeded administrator `e2eadmin.15` and the trusted
 * person `e2e.81`.
 */
import { expect, test, type Page } from '@playwright/test';
import { loggedInAs, personPage, renewOnPage } from './support/session';

/**
 * Switches the role „Export“ of an account and saves after the confirmation.
 *
 * @param page the page „Konten und Rollen“ after a renewed login
 * @param username the account
 */
async function switchExport(page: Page, username: string): Promise<void> {
  const row = page.getByRole('row', { name: new RegExp(username.replaceAll('.', '\\.')) });
  await row.getByRole('checkbox', { name: 'Export' }).click();
  await row.getByRole('button', { name: 'Rollen ändern' }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Rollen speichern' }).click();
  await expect(page.getByRole('status')).toHaveText(`Die Rollen von ${username} wurden geändert.`);
}

test('US5-1 bis US5-3: Rolle Export vergeben, sehen, entziehen; auch am eigenen Konto', async ({
  page,
  browser,
}) => {
  const person = await personPage(browser, 'e2e.81');
  await loggedInAs(page, 'e2eadmin.15', 'Freigaben');
  await page.getByRole('link', { name: /Konten und Rollen/ }).click();
  await expect(page.getByRole('heading', { name: 'Konten und Rollen', level: 1 })).toBeVisible();
  await renewOnPage(page);

  await switchExport(page, 'e2e.81');
  const row = page.getByRole('row', { name: /e2e\.81/ });
  await expect(row.getByRole('checkbox', { name: 'Export' })).toBeChecked();

  await person.goto('/export');
  await expect(person.getByRole('heading', { name: 'Export', level: 1 })).toBeVisible();
  await expect(person.getByRole('link', { name: 'Export' })).toBeVisible();

  await switchExport(page, 'e2eadmin.15');
  await page.goto('/export');
  await expect(page.getByRole('heading', { name: 'Export', level: 1 })).toBeVisible();

  // The renewed login of the first change is still valid (5 minutes).
  await page.goto('/verwaltung/konten');
  await expect(page.getByRole('heading', { name: 'Konten und Rollen', level: 1 })).toBeVisible();
  await switchExport(page, 'e2e.81');
  await person.goto('/export');
  await expect(person.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
});
