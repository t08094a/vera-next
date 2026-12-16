/**
 * End-to-end tests of data protection in the browser (tasks.md T111; FR-032; threat T9 of
 * plan.md; contracts/ui.md: Sitzung und Datenschutz).
 *
 * Uses the fresh test account `e2e.47`.
 */
import { expect, test } from '@playwright/test';
import { createMandate, goBackAfterLogout, personPage } from './support/session';

test('keine Mandatsdaten nach Abmelden und „Zurück“, kein Browser-Speicher, Formulare ohne Vervollständigung', async ({
  browser,
}) => {
  const page = await personPage(browser, 'e2e.47');
  const id = await createMandate(page, 'Datenschutz Testhof');
  const answer = page.waitForResponse((response) => response.url().endsWith(`/api/mandates/${id}`));
  await page.goto(`/mandate/${id}`);
  await expect(page.getByText('Datenschutz Testhof').first()).toBeVisible();
  expect((await answer).headers()['cache-control']).toContain('no-store');

  const storage = await page.evaluate(async () => ({
    local: window.localStorage.length,
    session: window.sessionStorage.length,
    databases: (await indexedDB.databases()).length,
    workers: (await navigator.serviceWorker.getRegistrations()).length,
  }));
  expect(storage).toEqual({ local: 0, session: 0, databases: 0, workers: 0 });

  await page.goto('/mandate/neu');
  await expect(page.locator('form')).toHaveAttribute('autocomplete', 'off');
  const completion = await page
    .locator('form input:not([type=radio]):not([type=checkbox]), form textarea, form select')
    .evaluateAll((controls) => controls.map((control) => control.getAttribute('autocomplete')));
  expect(completion.length).toBeGreaterThan(20);
  expect(new Set(completion)).toEqual(new Set(['off']));

  await page.goto(`/mandate/${id}`);
  await expect(page.getByText('Datenschutz Testhof').first()).toBeVisible();
  await page.getByRole('button', { name: 'Abmelden' }).click();
  await expect(page).toHaveURL(/\/anmelden$/);
  await expect(page.getByRole('heading', { name: 'Anmelden', exact: true })).toBeVisible();
  await goBackAfterLogout(page);

  await expect(page).toHaveURL(/\/anmelden$/);
  await expect(page.getByText('Datenschutz Testhof')).toHaveCount(0);
  const direct = await page.evaluate(
    async (mandateId) => (await fetch(`/api/mandates/${mandateId}`)).status,
    id,
  );
  expect(direct).toBe(401);
});
