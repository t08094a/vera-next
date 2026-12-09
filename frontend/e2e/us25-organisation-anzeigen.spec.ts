/**
 * End-to-end test of 006 US2 "Organisation anzeigen" (006 tasks.md T028).
 *
 * Uses the local test organisation of `LocalOrganisationSeeder`. That names with special
 * characters appear literally is checked after the change in `us26-organisation-aendern.spec.ts`.
 */
import { expect, test } from '@playwright/test';

/** Pages without login that show the organisation (006 contracts/ui.md). */
const PUBLIC_PAGES = ['/anmelden', '/konto-anlegen', '/zugang-zuruecksetzen'] as const;

for (const path of PUBLIC_PAGES) {
  test(`US2: ${path} zeigt Name und Kontakt der Organisation ohne Anmeldung`, async ({ page }) => {
    await page.goto(path);

    const contact = page.getByRole('complementary', { name: 'Fragen zum Zugang' });
    await expect(contact).toBeVisible();
    await expect(contact).toContainText('Geschäftsstelle');
    await expect(contact.getByRole('link', { name: 'zugang@example.org' })).toHaveAttribute(
      'href',
      'mailto:zugang@example.org',
    );
    await expect(page.locator('.organisation-name')).not.toBeEmpty();
    await expect(page.locator('.app-title')).toHaveText(/^VERA next – .+/);
    await expect(page).toHaveTitle(/^VERA next – .+/);
  });
}

test('US2: die öffentliche Schnittstelle liefert nur die öffentlichen Angaben', async ({
  request,
}) => {
  const answer = await request.get('/api/organisation');

  expect(answer.status()).toBe(200);
  expect(answer.headers()['cache-control']).toContain('no-cache');
  expect(Object.keys((await answer.json()) as object).sort()).toEqual([
    'accessContact',
    'name',
    'shortName',
  ]);
});
