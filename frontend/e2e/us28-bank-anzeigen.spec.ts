/**
 * End-to-end tests of 007 US2 "Bank zur IBAN anzeigen" (tasks.md T034, SC-004).
 *
 * Uses the fresh test accounts `e2e.50` and `e2e.51`. All data is invented; the directory is the
 * shipped version of the Bundesbank file.
 */
import { expect, test } from '@playwright/test';
import { createMandateWithIban, field } from './support/mandates';
import { loggedInAs } from './support/session';

test('Formular: Bank aus dem Verzeichnis, Hinweis bei unbekannter Bankleitzahl, nur ein Abruf', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.50');
  const requests: string[] = [];
  page.on('request', (request) => {
    requests.push(`${request.method()} ${request.url()}`);
  });
  const origin = new URL(page.url()).origin;
  await page.getByRole('link', { name: 'Neues Mandat' }).click();
  await expect(page.getByRole('heading', { name: 'Neues Mandat' })).toBeVisible();

  await field(page, 'IBAN').fill('DE89 3704 0044 0532 0130 00');
  await expect(page.getByText(/Commerzbank Köln, Köln · COBADEFFXXX/)).toBeVisible();
  await expect(page.getByText(/Quelle: Deutsche Bundesbank/)).toBeVisible();

  await field(page, 'IBAN').fill('DE97 9900 0000 0123 4567 89');
  await expect(
    page.getByText('Bank unbekannt, bitte IBAN mit dem Mitglied abgleichen'),
  ).toBeVisible();

  await field(page, 'IBAN').fill('AT61 1904 3002 3457 3201');
  await expect(page.getByText(/Quelle: Deutsche Bundesbank/)).toHaveCount(0);

  const api = requests.filter((r) => r.includes('/api/') && !r.includes('/api/auth/session'));
  expect(api.filter((r) => r.includes('bank-directory'))).toEqual([
    `GET ${origin}/api/bank-directory`,
  ]);
  expect(requests.join('\n')).not.toMatch(/37040044|99000000|DE89|DE97/);
  expect(requests.every((r) => r.split(' ')[1]?.startsWith(origin) === true)).toBe(true);
});

test('Detailansicht: Bank neben der IBAN, nicht gespeichert', async ({ page }) => {
  await loggedInAs(page, 'e2e.51');

  const answer = await createMandateWithIban(page, 'DE02120300000000202051');
  expect(answer.status).toBe(201);
  const created = JSON.parse(answer.body) as { id: string; bank: { name: string } | null };
  expect(created.bank?.name).toBe('Deutsche Kreditbank Berlin');

  await page.goto(`/mandate/${created.id}`);
  await expect(page.getByText('DE02 1203 0000 0000 2020 51')).toBeVisible();
  await expect(page.getByText(/BYLADEM1001/)).toBeVisible();
});
