/**
 * End-to-end tests of US3 "Eigene Mandate auflisten und öffnen", acceptance scenarios 1 to 5
 * (tasks.md T073).
 *
 * Uses the fresh test accounts `e2e.26` (A), `e2e.27` (B) and `e2e.28` (without mandates), each in
 * its own browser context. Scenario 5 checks that list and view are delivered; that the reads are
 * recorded with user, time and mandates before delivery is checked by `ReadMandatesIT.recordsReads`
 * and `ReadMandatesIT.noDataWithoutReadEvent`, because the log is not visible in the interface.
 */
import { expect, test } from '@playwright/test';
import { createMandate, personPage } from './support/session';

test('1 bis 3 und 5: jede Person sieht und öffnet nur eigene Mandate', async ({ browser }) => {
  const a = await personPage(browser, 'e2e.26');
  const b = await personPage(browser, 'e2e.27');
  const ownId = await createMandate(a, 'Anna Eigen');
  const foreignId = await createMandate(b, 'Bruno Fremd');

  await a.reload();
  await expect(a.getByRole('cell', { name: 'Anna Eigen' })).toBeVisible();
  await expect(a.getByText('Bruno Fremd')).toHaveCount(0);
  await expect(a.getByRole('cell', { name: 'aktiv' })).toBeVisible();

  await a
    .getByRole('row', { name: /Anna Eigen/ })
    .getByRole('link', { name: /Anna Eigen/ })
    .click();
  await expect(a).toHaveURL(new RegExp(`/mandate/${ownId}$`));
  await expect(a.getByText('DE89 3704 0044 0532 0130 00')).toBeVisible();
  await expect(a.getByText('test@example.org')).toBeVisible();
  await expect(
    a.getByRole('region', { name: 'Bemerkungen und Steuer' }).getByText('öffentliche Bemerkung'),
  ).toBeVisible();
  await expect(
    a.getByRole('region', { name: 'Versicherungssummen in Euro' }).getByText('900,00'),
  ).toBeVisible();

  await a.goto(`/mandate/${foreignId}`);
  const foreign = await a.getByRole('alert').textContent();
  await a.goto('/mandate/AAAAAAAAAAAAAAAAAAAAAA');
  const unknown = await a.getByRole('alert').textContent();
  expect(foreign).toMatch(/gibt es nicht/);
  expect(unknown).toBe(foreign);
  await expect(a.getByText('Bruno Fremd')).toHaveCount(0);
});

test('4: ohne Mandate Hinweis auf leere Liste und „Neues Mandat“', async ({ browser }) => {
  const page = await personPage(browser, 'e2e.28');

  await expect(page.getByText('Sie haben keine laufenden Mandate.')).toBeVisible();
  await page.getByRole('link', { name: 'Neues Mandat' }).click();
  await expect(page.getByRole('heading', { name: 'Neues Mandat' })).toBeVisible();
});
