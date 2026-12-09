/**
 * End-to-end test of 005 US1 "Export für die Finanzbehörde" (tasks.md T037; quickstart.md, step
 * 3): a trusted person with the role „Export“ creates an export of all mandates, sees the password
 * once and downloads the encrypted file. Uses the seeded account `e2eexport.01`.
 */
import { stat } from 'node:fs/promises';
import { expect, test } from '@playwright/test';
import { loggedInAs, renewOnPage } from './support/session';

test('US1-1: Export erzeugen, Passwort einmal sehen, Datei herunterladen', async ({ page }) => {
  await loggedInAs(page, 'e2eexport.01');
  await page.getByRole('link', { name: 'Export' }).click();
  await expect(page.getByRole('heading', { name: 'Export', level: 1 })).toBeVisible();
  await renewOnPage(page);

  await page.getByRole('button', { name: 'Export erzeugen' }).click();

  const notice = page.getByRole('alert');
  await expect(notice).toContainText('Es wird nur jetzt angezeigt.');
  await expect(notice).toContainText(/(?:[2-9A-HJ-NP-Z]{4} ){5}[2-9A-HJ-NP-Z]{4}/);
  await page.getByRole('button', { name: 'Passwort notiert' }).click();
  await expect(page.getByRole('alert')).toHaveCount(0);

  const download = page.getByRole('button', { name: 'Herunterladen' }).first();
  await expect(download).toBeVisible({ timeout: 60_000 });
  const [file] = await Promise.all([page.waitForEvent('download'), download.click()]);
  expect(file.suggestedFilename()).toMatch(/^vera-export-\d{4}-\d{2}-\d{2}-finanzbehoerde\.zip$/);
  expect((await stat(await file.path())).size).toBeGreaterThan(0);
});
