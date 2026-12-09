/**
 * End-to-end test of 006 US3 "Organisation ändern" (006 tasks.md T037).
 *
 * Uses the seeded administrator `e2eadmin.16` (VERA_SEED_EXTRA_ADMINS). The changed names must
 * not appear in passwords of later tests, because the words of the organisation count as context
 * words of the password rule (006 US4).
 */
import { expect, test } from '@playwright/test';
import { loggedInAs, renewOnPage } from './support/session';

/** Name with characters that must appear literally. */
const NAME = 'Verein „Brand & Rettung“ (Testorganisation)';

test('US3: Änderung mit erneuter Anmeldung, Verlauf und veralteter Stand', async ({
  page,
  browser,
}) => {
  await loggedInAs(page, 'e2eadmin.16', 'Freigaben');
  await page.goto('/verwaltung/organisation');
  await renewOnPage(page);
  await expect(page.getByLabel('Kurzname')).not.toHaveValue('');

  const other = await page.context().newPage();
  await other.goto('/verwaltung/organisation');
  await expect(other.getByLabel('Kurzname')).not.toHaveValue('');

  await page.getByLabel('Name der Organisation').fill(NAME);
  await page.getByLabel('Kurzname').fill('Brand & Rettung');
  await page.getByRole('button', { name: 'Änderungen speichern' }).click();
  await expect(page.getByRole('status')).toContainText('Die Angaben wurden gespeichert.');
  await expect(page.getByText(/Zuletzt geändert am .* von e2eadmin\.16\./)).toBeVisible();
  const row = page.getByRole('row', { name: /Geändert/ }).first();
  await expect(row).toContainText('e2eadmin.16');
  await expect(row).toContainText(`Name: vorher`);
  await expect(row).toContainText(`jetzt „${NAME}“`);
  await expect(page.locator('.app-title')).toHaveText('VERA next – Brand & Rettung');

  await other.getByLabel('Kurzname').fill('Veraltet');
  await other.getByRole('button', { name: 'Änderungen speichern' }).click();
  await expect(other.getByRole('status')).toContainText(
    'Die Organisation wurde inzwischen geändert.',
  );
  await expect(other.getByLabel('Kurzname')).toHaveValue('Brand & Rettung');
  await other.close();

  const anonymous = await browser.newPage();
  await anonymous.goto('/anmelden');
  await expect(anonymous.locator('.organisation-name')).toHaveText(NAME);
  await expect(anonymous).toHaveTitle('VERA next – Brand & Rettung');
  await anonymous.close();
});
