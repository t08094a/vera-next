/**
 * End-to-end tests of 002 US6 "Rolle Administrator vergeben und entziehen", acceptance scenarios
 * 1, 2 and 4 (002 tasks.md T064). Scenarios 3 and 5 are checked by `RoleManagementIT`.
 *
 * Uses the seeded administrator `e2eadmin.05` and the trusted person `e2e.62`.
 */
import { expect, test } from '@playwright/test';
import { loggedInAs, renewOnPage } from './support/session';

test('US6: Rolle Administrator vergeben und entziehen, eigenes Konto nicht änderbar', async ({
  browser,
  page,
}) => {
  const person = await (await browser.newContext()).newPage();
  await loggedInAs(person, 'e2e.62');
  await loggedInAs(page, 'e2eadmin.05', 'Freigaben');
  await page.getByRole('link', { name: 'Konten und Rollen' }).click();
  await renewOnPage(page);

  const own = page.getByRole('row', { name: /e2eadmin\.05/ });
  await expect(own.getByText('eigenes Konto')).toBeVisible();
  const row = page.getByRole('row', { name: /e2e\.62/ });
  await row.getByRole('checkbox', { name: 'Administrator' }).check();
  await row.getByRole('button', { name: 'Rollen ändern' }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Rollen speichern' }).click();
  await expect(page.getByRole('status')).toContainText('wurden geändert');

  await person.reload();
  await expect(person.getByRole('link', { name: 'Verwaltung' })).toBeVisible();
  await expect(person.getByRole('link', { name: 'Meine Mandate' })).toBeVisible();

  await row.getByRole('checkbox', { name: 'Administrator' }).uncheck();
  await row.getByRole('button', { name: 'Rollen ändern' }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Rollen speichern' }).click();
  await expect(page.getByRole('status')).toContainText('wurden geändert');
  await person.reload();
  await expect(person.getByRole('link', { name: 'Verwaltung' })).toHaveCount(0);
});
