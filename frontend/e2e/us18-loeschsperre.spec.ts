/**
 * End-to-end tests of 004 US2 "Löschsperre", acceptance scenarios 5, 7, 8 and 9 (004 tasks.md
 * T045). Scenario 4 (records) is checked by `DeletionHoldIT` and `HoldLiftIT`, scenarios 1 to 3
 * need the retention run and days in between and are checked by `RetentionRunIT`, `HoldLiftRunIT`
 * and `HoldRaceIT`, scenario 6 by `AuthorizationMatrixIT` and `MaintenanceCommandTest`.
 *
 * Holds are set only for numbers the archived test mandates of US1 never get (they are created
 * first and get the lowest numbers), so `us19-freigabe.spec.ts` is not held. Uses the seeded
 * administrators `e2eadmin.05`, `e2eadmin.13` and `e2eadmin.14` and the trusted person `e2e.79`.
 */
import { expect, test, type Page } from '@playwright/test';
import { createMandate, loggedInAs, personPage, renewOnPage } from './support/session';

/** A number that is never assigned in the end-to-end tests. */
const NEVER_ASSIGNED = 99997;

/** The number of the hold whose lifting is requested and revoked. */
const LIFTED = 99998;

/**
 * Opens the page „Aufbewahrung“ from the start page of an administrator.
 *
 * @param page the logged in page
 */
async function openRetention(page: Page): Promise<void> {
  await page.getByRole('link', { name: /Aufbewahrung/ }).click();
  await expect(page.getByRole('heading', { name: 'Aufbewahrung', level: 1 })).toBeVisible();
}

/**
 * Sets a hold for a mandate number with the form.
 *
 * @param page the page „Aufbewahrung“ after a renewed login
 * @param number the number
 * @param note the note
 */
async function setHold(page: Page, number: number, note: string): Promise<void> {
  await page.getByRole('radio', { name: 'Einzelnes Mandat' }).check();
  await page.getByLabel('Mandatsnummer').fill(String(number));
  await page.getByLabel('Grund').selectOption({ label: 'Außenprüfung' });
  await page.getByLabel('Vermerk').fill(note);
  await page.getByRole('button', { name: 'Löschsperre setzen' }).click();
}

/**
 * Sends a request of the administration with the CSRF token of the page.
 *
 * @param page the logged in page
 * @param method the method
 * @param path the path
 * @param body the JSON body, if any
 * @returns status and problem code
 */
async function call(
  page: Page,
  method: string,
  path: string,
  body?: unknown,
): Promise<{ status: number; code: string | undefined }> {
  return page.evaluate(
    async ([requestMethod, requestPath, requestBody]) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
      const response = await fetch(requestPath, {
        method: requestMethod,
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
        body: requestBody === undefined ? null : JSON.stringify(requestBody),
      });
      const text = await response.text();
      const code =
        text.length > 0 ? ((JSON.parse(text) as { code?: string }).code ?? undefined) : undefined;
      return { status: response.status, code };
    },
    [method, path, body] as const,
  );
}

test('US2-5, US2-7: vorhandene und nie vergebene Nummer gleich; Liste ohne Mandatsinhalte', async ({
  browser,
  page,
}) => {
  const person = await personPage(browser, 'e2e.79');
  const id = await createMandate(person, 'Sperre Testhof');
  const existing = await person.evaluate(async (mandateId) => {
    const response = await fetch(`/api/mandates/${mandateId}`);
    return ((await response.json()) as { mandateNumber: number }).mandateNumber;
  }, id);

  await loggedInAs(page, 'e2eadmin.05', 'Freigaben');
  await openRetention(page);
  await renewOnPage(page);
  await setHold(page, existing, 'Außenprüfung Az. 1');
  await expect(page.getByRole('status')).toHaveText(
    `Löschsperre für Mandat ${String(existing)} gesetzt.`,
  );
  await setHold(page, NEVER_ASSIGNED, 'Außenprüfung Az. 1');
  await expect(page.getByRole('status')).toHaveText(
    `Löschsperre für Mandat ${String(NEVER_ASSIGNED)} gesetzt.`,
  );

  for (const number of [existing, NEVER_ASSIGNED]) {
    const row = page.getByRole('row', { name: new RegExp(`Mandat ${String(number)}`) });
    await expect(row).toContainText('Außenprüfung Az. 1');
    await expect(row).toContainText(/gesetzt am .* von e2eadmin\.05/);
    await expect(row).toContainText('wirkt');
    await expect(row).not.toContainText('Sperre Testhof');
  }
  await expect(page.getByRole('main')).not.toContainText('Sperre Testhof');

  await setHold(page, NEVER_ASSIGNED, 'zweite Sperre');
  await expect(page.getByRole('status')).toHaveText(
    'Für diesen Umfang besteht bereits eine Löschsperre.',
  );
  const invalid = await call(page, 'POST', '/api/admin/retention/holds', {
    scope: 'MANDATE',
    mandateNumber: 9999,
    reasonKind: 'TAX_AUDIT',
    note: 'ungültig',
  });
  expect(invalid.status).toBe(422);
});

test('US2-8, US2-9: Aufheben wirkt erst nach 7 Tagen; ein anderer Administrator nimmt zurück', async ({
  browser,
  page,
}) => {
  await loggedInAs(page, 'e2eadmin.13', 'Freigaben');
  await openRetention(page);
  await expect(page.getByRole('button', { name: 'Löschsperre setzen' })).toBeDisabled();
  const withoutRenewal = await call(page, 'POST', '/api/admin/retention/holds', {
    scope: 'MANDATE',
    mandateNumber: LIFTED,
    reasonKind: 'CLAIM',
    note: 'ohne erneute Anmeldung',
  });
  expect(withoutRenewal).toEqual({ status: 403, code: 'REAUTHENTICATION_REQUIRED' });

  await renewOnPage(page);
  await setHold(page, LIFTED, 'Anspruch Az. 2');
  const row = page.getByRole('row', { name: new RegExp(`Mandat ${String(LIFTED)}`) });
  await row.getByRole('button', { name: 'Aufheben' }).click();
  const dialog = page.getByRole('alertdialog');
  await expect(dialog).toContainText('Die Sperre wirkt noch 7 Tage weiter.');
  await dialog.getByRole('button', { name: 'Aufheben' }).click();
  await expect(page.getByRole('status')).toContainText('frühestens wirksam am');
  await expect(row).toContainText(/Aufhebung angesetzt von e2eadmin\.13, frühestens wirksam am/);
  await expect(page.getByText(/Für \d+ Löschsperren ist eine Aufhebung angesetzt/)).toBeVisible();

  const other = await (await browser.newContext()).newPage();
  await loggedInAs(other, 'e2eadmin.14', 'Freigaben');
  await expect(other.getByRole('link', { name: /Aufbewahrung/ })).toContainText(
    'Aktion erforderlich',
  );
  await openRetention(other);
  const otherRow = other.getByRole('row', { name: new RegExp(`Mandat ${String(LIFTED)}`) });
  await expect(otherRow.getByRole('button', { name: 'Aufhebung zurücknehmen' })).toBeDisabled();
  expect(
    await call(other, 'DELETE', `/api/admin/retention/holds/M-${String(LIFTED)}/lift`),
  ).toEqual({ status: 403, code: 'REAUTHENTICATION_REQUIRED' });

  await renewOnPage(other);
  await otherRow.getByRole('button', { name: 'Aufhebung zurücknehmen' }).click();
  await other
    .getByRole('alertdialog')
    .getByRole('button', { name: 'Aufhebung zurücknehmen' })
    .click();
  await expect(other.getByRole('status')).toContainText('wirkt weiter');
  await expect(otherRow).toContainText('wirkt');
  await expect(otherRow).toContainText(/von e2eadmin\.13/);
  await expect(otherRow.getByRole('button', { name: 'Aufheben' })).toBeVisible();
});
