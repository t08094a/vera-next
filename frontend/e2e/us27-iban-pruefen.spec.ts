/**
 * End-to-end tests of 007 US1 "Fehlerhafte IBAN schon bei der Eingabe erkennen" (tasks.md T019).
 *
 * Uses the fresh test accounts `e2e.48` and `e2e.49`. All data is invented.
 */
import { expect, test, type Page } from '@playwright/test';
import { createMandateWithIban, field } from './support/mandates';
import { loggedInAs } from './support/session';

/**
 * Opens the creation form from the mandate list.
 *
 * @param page the logged in page
 */
async function openForm(page: Page): Promise<void> {
  await page.getByRole('link', { name: 'Neues Mandat' }).click();
  await expect(page.getByRole('heading', { name: 'Neues Mandat' })).toBeVisible();
}

/**
 * Types an IBAN and leaves the field.
 *
 * @param page the page with the form
 * @param iban the IBAN as typed
 */
async function typeIban(page: Page, iban: string): Promise<void> {
  await field(page, 'IBAN').fill(iban);
  await field(page, 'Nachname').focus();
}

test('Testwerte: Meldung am Feld vor dem Speichern, Vierergruppen, kein Request', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.48');
  await openForm(page);
  const posts: string[] = [];
  page.on('request', (request) => {
    if (request.method() === 'POST') {
      posts.push(request.url());
    }
  });

  await typeIban(page, 'de89370400440532013000');
  await expect(field(page, 'IBAN')).toHaveValue('DE89 3704 0044 0532 0130 00');
  await expect(field(page, 'IBAN')).toHaveAccessibleDescription(/IBAN gültig/);

  const cases: readonly (readonly [string, RegExp])[] = [
    ['DE89 3704 0044 0532 0130 01', /Prüfziffer der IBAN stimmt nicht/],
    ['DE89 3704 0044 0532 0130 0', /IBANs aus Deutschland haben 22 Zeichen, eingegeben sind 21/],
    ['BR18 0036 0305 0000 1000 9795 493C 1', /nur IBANs aus dem SEPA-Raum/],
    ['DE89-3704-0044-0532-0130-00', /unzulässige Zeichen/],
  ];
  for (const [iban, message] of cases) {
    await typeIban(page, iban);
    await expect(field(page, 'IBAN')).toHaveAttribute('aria-invalid', 'true');
    await expect(field(page, 'IBAN')).toHaveAccessibleDescription(message);
  }

  await typeIban(page, 'AT61 1904 3002 3457 3201');
  await expect(field(page, 'IBAN')).toHaveAccessibleDescription(/IBAN gültig/);
  expect(posts.filter((url) => url.includes('/api/'))).toEqual([]);
});

test('manipulierte Anfrage mit IBAN außerhalb des SEPA-Raums: 422 ohne Wert', async ({ page }) => {
  await loggedInAs(page, 'e2e.49');
  await openForm(page);

  const answer = await createMandateWithIban(page, 'BR1800360305000010009795493C1');

  expect(answer.status).toBe(422);
  expect(answer.body).toContain('COUNTRY_NOT_ALLOWED');
  expect(answer.body).not.toContain('BR18');
});
