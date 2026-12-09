/**
 * End-to-end test of 005 US6 "Vollexport für einen Systemwechsel" (tasks.md T061; quickstart.md,
 * step 6): with the switch of the operator on (`VERA_EXPORT_FULL_ENABLED=true` in the test stack)
 * the full export is offered, needs the confirmation of the purpose and is downloadable. Uses the
 * seeded account `e2eexport.02`.
 */
import { expect, test } from '@playwright/test';
import { createExport } from './support/exports';
import { loggedInAs, renewOnPage } from './support/session';

test('US6-1: Vollexport nur mit bestätigtem Zweck', async ({ page }) => {
  await loggedInAs(page, 'e2eexport.02');
  await page.getByRole('link', { name: 'Export' }).click();
  await renewOnPage(page);

  await page.getByRole('radio', { name: 'Vollexport für einen Systemwechsel' }).check();
  await expect(page.getByRole('radio', { name: 'Alle Mandate' })).toHaveCount(0);
  await page.getByRole('button', { name: 'Export erzeugen' }).click();
  await expect(page.getByText('Bitte bestätigen Sie den Zweck des Vollexports.')).toBeVisible();

  await page
    .getByRole('checkbox', { name: 'Ich verwende den Vollexport nur für den Systemwechsel.' })
    .check();
  await createExport(page);
  await page.getByRole('button', { name: 'Passwort notiert' }).click();

  const row = page.getByRole('row', { name: /Vollexport/ }).first();
  const download = row.getByRole('button', { name: 'Herunterladen' });
  await expect(download).toBeVisible({ timeout: 60_000 });
  const [file] = await Promise.all([page.waitForEvent('download'), download.click()]);
  expect(file.suggestedFilename()).toMatch(/^vera-export-\d{4}-\d{2}-\d{2}-vollexport\.zip$/);
});
