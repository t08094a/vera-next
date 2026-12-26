/**
 * End-to-end tests of 003 US1 "Konto sperren", acceptance scenarios 1, 2, 4 and 6 (003 tasks.md
 * T028). Scenario 3 is checked by `ArchivingJobIT`, scenario 5 by `MutualLockIT`.
 *
 * Uses the seeded administrator `e2eadmin.08` and the trusted person `e2e.66`.
 */
import { expect, test } from '@playwright/test';
import { loggedInAs, OWN_PASSWORD, renewOnPage } from './support/session';

test('US1: Sperren nach erneuter Anmeldung, Sitzung endet, Anmeldung nennt die Sperre', async ({
  browser,
  page,
}) => {
  const person = await (await browser.newContext()).newPage();
  await loggedInAs(person, 'e2e.66');
  await loggedInAs(page, 'e2eadmin.08', 'Freigaben');
  await page.getByRole('link', { name: 'Konten und Rollen' }).click();
  await expect(page.getByRole('heading', { name: 'Konten und Rollen', level: 1 })).toBeVisible();

  // Scenario 4: the own account offers no lock or reset.
  const own = page.getByRole('row', { name: /e2eadmin\.08/ });
  await expect(own.getByText('eigenes Konto')).toBeVisible();
  // Only the role „Export“ can be switched on the own account (005 FR-018).
  await expect(own.getByRole('button')).toHaveText(['Rollen ändern']);

  // Scenario 6: without a renewed login nothing can be locked.
  const row = page.getByRole('row', { name: /e2e\.66/ });
  await expect(row.getByRole('button', { name: 'Sperren' })).toBeDisabled();

  // Scenario 1: lock with a reason and confirmation.
  await renewOnPage(page);
  await row.getByRole('button', { name: 'Sperren' }).click();
  await page.getByLabel('Grund').fill('Verdacht auf Weitergabe');
  await page.getByRole('button', { name: 'Weiter' }).click();
  const dialog = page.getByRole('alertdialog');
  await expect(dialog).toContainText('e2e.66');
  await dialog.getByRole('button', { name: 'Konto sperren' }).click();
  await expect(page.getByRole('status')).toContainText('wurde gesperrt');
  await expect(row).toContainText('gesperrt seit');
  await expect(row).toContainText('Verdacht auf Weitergabe');
  await expect(row.getByRole('button', { name: 'Entsperren' })).toBeVisible();

  await person.reload();
  await expect(person.getByRole('heading', { name: 'Anmelden' })).toBeVisible();

  // Scenario 2: a wrong password gives the neutral answer, both right factors name the lock.
  await person.getByLabel('Benutzerkennung').fill('e2e.66');
  await person.getByLabel('Passwort', { exact: true }).fill('ein falsches langes Passwort');
  await person.getByRole('button', { name: 'Weiter' }).click();
  await expect(person.getByRole('alert')).toContainText('Die Anmeldung war nicht möglich');
  await expect(person.getByRole('alert')).not.toContainText('gesperrt');

  await person.getByLabel('Benutzerkennung').fill('e2e.66');
  await person.getByLabel('Passwort', { exact: true }).fill(OWN_PASSWORD);
  await person.getByRole('button', { name: 'Weiter' }).click();
  await expect(person.getByRole('heading', { name: 'Zweiter Faktor' })).toBeVisible();
  await person.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();
  await expect(person.getByRole('heading', { name: 'Anmelden' })).toBeVisible();
  await expect(person.getByRole('alert')).toHaveText(
    'Ihr Konto ist gesperrt. Bitte wenden Sie sich an Ihren Administrator.',
  );
  await expect(person.getByRole('alert')).not.toContainText('Verdacht');
  expect((await person.request.get('/api/mandates/AAAAAAAAAAAAAAAAAAAAAA')).status()).toBe(401);
});
