/**
 * End-to-end tests of 003 US3 "Konto entsperren", acceptance scenarios 1, 2 and 4, and SC-004
 * (003 tasks.md T057). Scenario 3 (return to "Zurücksetzen ausstehend") is checked by
 * `AccountUnlockIT`.
 *
 * Uses the seeded administrator `e2eadmin.11` and the trusted person `e2e.69`.
 */
import { expect, test } from '@playwright/test';
import { createMandate, loggedInAs, OWN_PASSWORD, renewOnPage } from './support/session';

test('US3: Entsperren, Anmeldung mit bisherigen Faktoren, Hinweis einmal, Verlauf', async ({
  browser,
  page,
}) => {
  const person = await (await browser.newContext()).newPage();
  await loggedInAs(person, 'e2e.69');
  await createMandate(person, 'Ulla Entsperrhof');
  await loggedInAs(page, 'e2eadmin.11', 'Freigaben');
  await page.getByRole('link', { name: 'Konten und Rollen' }).click();
  await expect(page.getByRole('heading', { name: 'Konten und Rollen', level: 1 })).toBeVisible();
  await renewOnPage(page);
  const row = page.getByRole('row', { name: /e2e\.69/ });

  // Scenario 4: an account that is not locked offers no unlock.
  await expect(row.getByRole('button', { name: 'Entsperren' })).toHaveCount(0);

  await row.getByRole('button', { name: 'Sperren' }).click();
  await page.getByLabel('Grund').fill('Geraet verloren');
  await page.getByRole('button', { name: 'Weiter' }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Konto sperren' }).click();
  await expect(row).toContainText('gesperrt seit');

  // Scenario 1: unlock after confirmation; the reason is gone.
  await row.getByRole('button', { name: 'Entsperren' }).click();
  const dialog = page.getByRole('alertdialog');
  await expect(dialog).toContainText('e2e.69');
  await dialog.getByRole('button', { name: 'Konto entsperren' }).click();
  await expect(page.getByRole('status')).toContainText('Das Konto e2e.69 wurde entsperrt.');
  await expect(row).not.toContainText('gesperrt seit');
  await expect(row).not.toContainText('Geraet verloren');
  await expect(row.getByRole('button', { name: 'Sperren' })).toBeVisible();

  // Scenario 2: the old factors work again, the notice appears once.
  await person.reload();
  await person.getByLabel('Benutzerkennung').fill('e2e.69');
  await person.getByLabel('Passwort', { exact: true }).fill(OWN_PASSWORD);
  await person.getByRole('button', { name: 'Weiter' }).click();
  await person.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();
  await expect(person.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
  // SC-004: the mandate is unchanged and readable after the unlock.
  await expect(person.getByRole('cell', { name: 'Ulla Entsperrhof' })).toBeVisible();
  const notice = person.getByRole('region', { name: 'Hinweis zu Ihrem Konto' });
  await expect(notice).toHaveText(/Ihr Konto war vom .+ bis .+ gesperrt\./);
  await expect(notice).not.toContainText('Geraet verloren');
  await expect(notice).not.toContainText('e2eadmin');
  await notice.getByRole('button', { name: 'Verstanden' }).click();
  await expect(notice).toHaveCount(0);
  await person.reload();
  await expect(person.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
  await expect(notice).toHaveCount(0);

  await person.getByRole('link', { name: 'Zugang verwalten' }).click();
  const history = person.getByRole('region', { name: 'Verlauf Ihres Zugangs' });
  await expect(history).toContainText(/Letzter Sperrzeitraum: .+ bis .+/);
  await expect(history).not.toContainText('Geraet verloren');
});
