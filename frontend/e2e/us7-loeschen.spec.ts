/**
 * End-to-end tests of US7 "Mandat löschen: Fehlanlage oder Widerspruch", acceptance scenarios 1
 * to 8 (tasks.md T101).
 *
 * Uses the fresh test accounts `e2e.43` to `e2e.46`. The server uses the real clock, so the dates
 * of scenarios 5 and 6 are taken relative to today: handover 14 or 15 days ago, receipt today. A
 * mandate older than 20 days (scenarios 2 and 7) cannot be created here; these cases are checked
 * by `ErroneousDeletionIT.periodExpired` and `MandateHandoverIT`; here scenario 2
 * covers terminated and archived mandates and scenario 7 a stored handover. That the values in the
 * change log become unreadable is checked by `ErroneousDeletionIT` and `ObjectionIT`.
 */
import { expect, test, type Page } from '@playwright/test';
import { closeVersion, createMandate, personPage } from './support/session';

/** Today in Berlin as ISO date. */
const TODAY = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' }).format(new Date());

/**
 * A day relative to today.
 *
 * @param days the days to add, negative for the past
 * @returns the ISO date
 */
function day(days: number): string {
  const date = new Date(`${TODAY}T12:00:00Z`);
  date.setUTCDate(date.getUTCDate() + days);
  return date.toISOString().slice(0, 10);
}

/**
 * Sends a request with the CSRF token of the page.
 *
 * @param page the logged in page
 * @param method the HTTP method
 * @param path the path
 * @param body the JSON body
 * @returns status and body
 */
async function call(
  page: Page,
  method: string,
  path: string,
  body: unknown,
): Promise<{ status: number; text: string }> {
  return page.evaluate(
    async ([m, p, b]) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
      const response = await fetch(p, {
        method: m,
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
        body: JSON.stringify(b),
      });
      return { status: response.status, text: await response.text() };
    },
    [method, path, body] as const,
  );
}

/**
 * The creation body of a mandate.
 *
 * @param creationRequestId the ID of the form
 * @returns the body
 */
function creation(creationRequestId: string): unknown {
  // The sums 1 to 4 of a new mandate are 0.00 (017 FR-002); only the single values carry amounts.
  const sums = {
    harvestValue: '0',
    deadStock: '0',
    deadStockCommercial: '0',
    deadStockSingleItems: '0',
    livestock: '0',
    householdContents: '0',
    precautionaryCover: '100',
    fireBrigadeCosts: '100',
    clearanceAndSalvageCosts: '0',
  };
  return {
    creationRequestId,
    content: {
      policyholder: { lastName: 'Widerspruch Testhof' },
      address: { street: 'Musterweg', houseNumber: '1', postalCode: '80331', city: 'München' },
      directDebit: false,
      validFrom: '2026-01-01',
      insuredSums: sums,
    },
  };
}

test('1, 4 und 8: Fehlanlage mit Nachfrage löschen; nirgends sichtbar; Anlage nicht wiederholbar', async ({
  browser,
}) => {
  const page = await personPage(browser, 'e2e.43');
  const form = '6f1d2c3b-0000-4000-8000-000000000043';
  const created = await call(page, 'POST', '/api/mandates', creation(form));
  const id = (JSON.parse(created.text) as { id: string }).id;
  await page.goto(`/mandate/${id}`);

  await page.getByRole('button', { name: 'Als Fehlanlage löschen' }).click();
  const dialog = page.getByRole('alertdialog');
  await expect(dialog).toContainText('Widerspruch Testhof');
  await expect(dialog).toContainText(
    /unwiderruflich entfernt, auch die Werte im Änderungsprotokoll/,
  );
  await expect(dialog).toContainText(/Mandatsnummer wird nicht neu vergeben/);
  await dialog.getByRole('button', { name: 'Abbrechen' }).click();
  await expect(page.getByRole('heading', { name: /^Mandat \d{5} – / })).toBeVisible();

  await page.getByRole('button', { name: 'Als Fehlanlage löschen' }).click();
  await page.getByRole('button', { name: 'Endgültig löschen' }).click();
  await expect(page.getByText('Das Mandat wurde gelöscht.')).toBeVisible();
  await expect(page.getByText('Widerspruch Testhof')).toHaveCount(0);
  await page.getByLabel('Status', { exact: true }).selectOption('Archivierte');
  await expect(page.getByText('Widerspruch Testhof')).toHaveCount(0);
  await page.goto(`/mandate/${id}`);
  await expect(page.getByRole('alert')).toContainText(/gibt es nicht/);

  const repeated = await call(page, 'POST', '/api/mandates', creation(form));
  expect(repeated.status).toBe(409);
});

test('2 und 3: gekündigt, archiviert und fremd lässt sich nicht löschen', async ({ browser }) => {
  const page = await personPage(browser, 'e2e.44');
  const other = await personPage(browser, 'e2e.45');
  const terminated = await createMandate(page, 'Gekündigt Testhof');
  const archived = await createMandate(page, 'Ausgeschlossen Testhof');
  const foreign = await createMandate(other, 'Fremd Testhof');
  await call(page, 'POST', `/api/mandates/${terminated}/termination`, {
    version: 0,
    confirmed: true,
    kind: 'ORDINARY',
    receivedOn: TODAY,
    archivesImmediately: false,
  });
  await call(page, 'POST', `/api/mandates/${archived}/termination`, {
    version: 0,
    confirmed: true,
    kind: 'NON_PAYMENT',
    endsOn: TODAY,
    archivesImmediately: true,
  });

  await page.goto(`/mandate/${terminated}`);
  await expect(page.getByRole('button', { name: 'Kündigung zurücknehmen' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Als Fehlanlage löschen' })).toHaveCount(0);
  const answers = await Promise.all(
    [terminated, archived, foreign].map((id) =>
      call(page, 'POST', `/api/mandates/${id}/deletion`, { version: 1, confirmed: true }),
    ),
  );

  expect(answers.map((answer) => answer.status)).toEqual([409, 409, 404]);
  expect(answers[0]?.text).toContain('TERMINATED');
  expect(answers[1]?.text).toContain('ARCHIVED');
  await other.goto(`/mandate/${foreign}`);
  await expect(other.getByText('Fremd Testhof').first()).toBeVisible();
});

test('5, 6 und 7: Widerspruch bis 14 Tage nach der Aushändigung; Aushändigung nicht im Mandatsformular', async ({
  browser,
}) => {
  const page = await personPage(browser, 'e2e.46');
  const inTime = JSON.parse(
    (await call(page, 'POST', '/api/mandates', creation(crypto.randomUUID()))).text,
  ) as { id: string };
  // The handover is recorded with the closing of version 1 only (033 FR-006).
  await closeVersion(page, inTime.id, day(-14));
  const late = JSON.parse(
    (await call(page, 'POST', '/api/mandates', creation(crypto.randomUUID()))).text,
  ) as { id: string };
  await closeVersion(page, late.id, day(-15));
  const withoutHandover = JSON.parse(
    (await call(page, 'POST', '/api/mandates', creation(crypto.randomUUID()))).text,
  ) as { id: string };

  await page.goto(`/mandate/${withoutHandover.id}`);
  await expect(page.getByRole('button', { name: 'Als Fehlanlage löschen' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Widerspruch erfassen' })).toHaveCount(0);
  const noHandover = await call(page, 'POST', `/api/mandates/${withoutHandover.id}/objection`, {
    version: 0,
    confirmed: true,
    receivedOn: TODAY,
  });
  expect(noHandover.status).toBe(409);

  await page.goto(`/mandate/${late.id}`);
  await page.getByRole('button', { name: 'Widerspruch erfassen' }).click();
  await page.getByLabel('Eingang des Widerspruchs').fill(TODAY);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await page.getByRole('button', { name: 'Widerspruch erfassen und löschen' }).click();
  await expect(page.getByRole('alert')).toContainText(/14\. Tag danach/);
  await page.goto(`/mandate/${late.id}/bearbeiten`);
  await expect(page.getByRole('heading', { name: /bearbeiten$/ })).toBeVisible();
  await expect(page.getByLabel(/^Unterlagen ausgehändigt am/)).toHaveCount(0);

  await page.goto(`/mandate/${inTime.id}`);
  await page.getByRole('button', { name: 'Widerspruch erfassen' }).click();
  await page.getByLabel('Eingang des Widerspruchs').fill(TODAY);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await expect(page.getByRole('alertdialog')).toContainText(/unwiderruflich entfernt/);
  await page.getByRole('button', { name: 'Widerspruch erfassen und löschen' }).click();
  await expect(
    page.getByText('Der Widerspruch wurde erfasst und das Mandat gelöscht.'),
  ).toBeVisible();
  await page.goto(`/mandate/${inTime.id}`);
  await expect(page.getByRole('alert')).toContainText(/gibt es nicht/);
});
