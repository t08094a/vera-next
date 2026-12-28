/**
 * End-to-end test of 023 „Angaben der Vertrauensperson“ (tasks.md T033, quickstart.md): the seeded
 * account `e2e.95` has no details yet, sees the notice on every page and cannot create a mandate;
 * after storing name and phone in „Einstellungen“ the notice disappears and a mandate can be created
 * and closed; the bank account needs a renewed login and appears shortened in the history. All data
 * is invented.
 */
import { expect, test } from '@playwright/test';
import { closeVersion, createMandate, loggedInAs, OWN_PASSWORD } from './support/session';

/** Text of the notice while name or phone are missing (contracts/ui.md). */
const NOTICE = /Bitte tragen Sie Ihren Namen und Ihre Telefonnummer in den/;

test('023: ohne Angaben gesperrt; Angaben speichern, Bankverbindung mit erneuter Anmeldung', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.95');
  await expect(page.getByText(NOTICE).first()).toBeVisible();

  await page.goto('/mandate/neu');
  await expect(page.getByText(/bis dahin können Sie keine Mandate anlegen/)).toBeVisible();
  await expect(page.getByRole('button', { name: 'Mandat anlegen' })).toHaveCount(0);

  await page
    .getByRole('navigation', { name: 'Hauptmenü' })
    .getByRole('link', {
      name: 'Einstellungen',
    })
    .click();
  await expect(page.getByRole('heading', { name: 'Einstellungen' })).toBeVisible();
  await page.getByLabel('Name *').fill('Erika Ende-zu-Ende');
  await page.getByLabel('Telefon *').fill('09123 4567');
  await page.getByLabel('Mobil').fill('0171 555');
  await page.getByLabel('E-Mail').fill('erika@example.org');
  await page.getByRole('button', { name: 'Speichern' }).click();
  await expect(
    page.getByRole('status').filter({ hasText: 'Ihre Angaben sind gespeichert.' }),
  ).toBeVisible();
  await expect(page.getByText(NOTICE)).toHaveCount(0);

  await page.getByLabel('Kontoinhaber').fill('Erika Ende-zu-Ende');
  await page.getByLabel('IBAN').fill('DE02 1203 0000 0000 2020 52');
  await page.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByText('Die Prüfziffer der IBAN stimmt nicht.')).toBeVisible();

  await page.getByLabel('IBAN').fill('DE02 1203 0000 0000 2020 51');
  await page.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByText(/Zum Ändern der Bankverbindung bitte erneut/)).toBeVisible();
  // After the renewed login the page saves right away and hides the form of the login.
  await page.getByLabel('Passwort', { exact: true }).fill(OWN_PASSWORD);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await page.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();
  await expect(
    page.getByRole('status').filter({ hasText: 'Ihre Angaben sind gespeichert.' }),
  ).toBeVisible();
  const history = page.getByRole('table');
  await expect(history.getByText('DE…2051')).toBeVisible();
  await expect(history.getByText('09123 4567')).toBeVisible();

  const id = await createMandate(page, 'Hof Angaben');
  await closeVersion(page, id);
  await page.goto(`/mandate/${id}`);
  // Version 1 is closed and its insurance certificate stored (023 FR-003).
  await expect(page.getByRole('heading', { name: /^Mandat \d{5} – / })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Dokument herunterladen (PDF)' })).toBeVisible();
});
