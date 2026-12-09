/**
 * End-to-end tests of 003 US4 "Übersicht der Konten", acceptance scenarios 1 and 2 (003 tasks.md
 * T020). Locked accounts and accounts waiting for a reset are created by the end-to-end tests of
 * US1 to US3; their display is checked by `AccountOverviewIT` and `AccountsPage.test.tsx`.
 *
 * Uses the seeded administrator `e2eadmin.07` and the trusted persons `e2e.64` and `e2e.65`.
 */
import { expect, test } from '@playwright/test';
import { loggedInAs, personPage } from './support/session';

test('US4-1: Übersicht zeigt Zustand, Rollen und nur zulässige Aktionen', async ({
  browser,
  page,
}) => {
  await personPage(browser, 'e2e.64');
  await loggedInAs(page, 'e2eadmin.07', 'Freigaben');
  await page.getByRole('link', { name: 'Konten und Rollen' }).click();
  await expect(page.getByRole('heading', { name: 'Konten und Rollen', level: 1 })).toBeVisible();

  const own = page.getByRole('row', { name: /e2eadmin\.07/ });
  await expect(own.getByText('eigenes Konto')).toBeVisible();
  // Only the role „Export“ can be switched on the own account (005 FR-018).
  await expect(own.getByRole('button')).toHaveText(['Rollen ändern']);
  const person = page.getByRole('row', { name: /e2e\.64/ });
  await expect(person.getByText('freigeschaltet')).toBeVisible();
  await expect(person.getByRole('checkbox', { name: 'Vertrauensperson' })).toBeChecked();
  await expect(person.getByRole('button', { name: 'Sperren' })).toBeVisible();
  await expect(person.getByRole('button', { name: 'Zurücksetzen' })).toBeVisible();
  await expect(person.getByRole('button', { name: 'Entsperren' })).toHaveCount(0);
  await expect(page.getByRole('main')).not.toContainText('Mandat');
});

test('US4-2: Vertrauensperson ohne Rolle Administrator erhält keine Übersicht', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.65');

  await page.goto('/verwaltung/konten');
  await expect(page.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
  await expect(page.getByRole('link', { name: 'Verwaltung' })).toHaveCount(0);

  const answer = await page.request.get('/api/admin/accounts');
  expect(answer.status()).toBe(403);
  expect(await answer.text()).not.toContain('e2e.64');
});
