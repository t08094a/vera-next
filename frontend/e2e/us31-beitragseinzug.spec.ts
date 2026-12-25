/**
 * End-to-end test of 009 "SEPA-Lastschriftdatei für den Jahresbeitrag": an administrator enters
 * the creditor details and the premium rate and gives the role „Lastschrift“; another person
 * confirms the check of the creditor details (four eyes), looks at the preview and downloads the
 * file. Uses the seeded administrator `e2eadmin.17` and the trusted person `e2e.85`. All data is
 * invented.
 */
import { readFile } from 'node:fs/promises';
import { expect, test } from '@playwright/test';
import {
  closeVersion,
  createMandate,
  loggedInAs,
  personPage,
  renewOnPage,
} from './support/session';

test('009: Einstellungen, Rolle Lastschrift, vier Augen, Vorschau und Datei', async ({
  page,
  browser,
}) => {
  const person = await personPage(browser, 'e2e.85');
  // Only a closed version 1 counts for the contribution (020 FR-018).
  await closeVersion(person, await createMandate(person, 'Beitrag Testhof', '250000'));

  await loggedInAs(page, 'e2eadmin.17', 'Freigaben');
  await page.getByRole('link', { name: 'Beitragseinzug' }).click();
  await expect(page.getByRole('heading', { name: 'Beitragseinzug', level: 1 })).toBeVisible();
  await renewOnPage(page);
  await page.getByLabel('Gläubiger-Identifikationsnummer').fill('DE98ZZZ09999999999');
  await page.getByLabel('Name', { exact: true }).fill('Brandversicherung Musterdorf');
  await page.getByLabel('IBAN des Vereinskontos').fill('DE02120300000000202051');
  await page.getByRole('button', { name: 'Prämiensatz hinzufügen' }).click();
  const rate = page.getByRole('group', { name: 'Prämiensatz 1' });
  await rate.getByLabel('Satz in ‰').fill('0,6');
  await rate.getByLabel('Gültig ab').fill('2020-01-01');
  await page.getByRole('button', { name: 'Einstellungen speichern' }).click();
  await expect(page.getByRole('status')).toContainText('Die Einstellungen wurden gespeichert.');
  await expect(page.getByText(/Gläubigerdaten:/)).toBeVisible();

  await page.getByRole('link', { name: /Konten und Rollen/ }).click();
  const row = page.getByRole('row', { name: /e2e\.85/ });
  await row.getByRole('checkbox', { name: 'Lastschrift' }).click();
  await row.getByRole('button', { name: 'Rollen ändern' }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Rollen speichern' }).click();
  await expect(page.getByRole('status')).toHaveText('Die Rollen von e2e.85 wurden geändert.');

  await person.goto('/beitragseinzug');
  await expect(person.getByRole('heading', { name: 'Beitragseinzug', level: 1 })).toBeVisible();
  const notice = person.getByRole('region', { name: 'Geänderte Gläubigerdaten' });
  await expect(notice).toContainText('e2eadmin.17');
  await expect(person.getByRole('button', { name: 'Vorschau anzeigen' })).toBeDisabled();
  await notice.getByRole('button', { name: 'Geprüft: Die neuen Gläubigerdaten stimmen' }).click();
  await expect(person.getByRole('status')).toContainText(
    'Prüfung der Gläubigerdaten ist bestätigt',
  );

  await person.getByRole('button', { name: 'Vorschau anzeigen' }).click();
  const preview = person.getByRole('region', { name: 'Vorschau' });
  await expect(preview.getByText(/^\d+ Mandate, zusammen/).first()).toBeVisible();
  await renewOnPage(person);
  const download = person.waitForEvent('download');
  await person.getByRole('button', { name: /^Datei für .* erzeugen und herunterladen$/ }).click();
  const file = await download;
  expect(file.suggestedFilename()).toMatch(/\.xml$/);
  const xml = await readFile(await file.path(), 'utf8');
  expect(xml).toContain('urn:iso:std:iso:20022:tech:xsd:pain.008.001.08');
  expect(xml).toContain('DE98ZZZ09999999999');
  // 250,000 + 8 × 100 → 251,000 € rounded up to full thousands × 0.6 ‰ = 150.60 €.
  expect(xml).toContain('<InstdAmt Ccy="EUR">150.60</InstdAmt>');
  await expect(person.getByRole('status')).toContainText('Die Datei wurde erzeugt');
  await expect(person.getByRole('heading', { name: /Erzeugte Dateien/ })).toBeVisible();
});
