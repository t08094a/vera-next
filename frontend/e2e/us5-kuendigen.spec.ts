/**
 * End-to-end tests of US5 "Mandat kündigen und archivieren", acceptance scenarios 1 to 11
 * (tasks.md T087).
 *
 * Uses the fresh test accounts `e2e.35` to `e2e.37`. The server uses the real clock, so the dates
 * are taken from the current year; before 15 November the receipt of scenario 8 would lie in the
 * future, and the file is skipped. Scenario 4 (archiving at the turn of the year) needs an
 * adjustable clock and is checked by `ArchivingJobIT.archivesAfterTurnOfYear`; scenario 7 (no way
 * to remove or archive a mandate older than 20 days) needs a mandate created 20 days ago and is
 * checked here only for the missing archive button and by the absence of such an endpoint.
 */
import { expect, test, type Page } from '@playwright/test';
import { createMandate, personPage } from './support/session';

/** The current year in Berlin. */
const YEAR = Number(
  new Intl.DateTimeFormat('de-DE', { year: 'numeric', timeZone: 'Europe/Berlin' }).format(
    new Date(),
  ),
);

/** Today in Berlin as ISO date. */
const TODAY = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' }).format(new Date());

test.skip(
  TODAY < `${String(YEAR)}-11-15`,
  'Stichtage des laufenden Jahres liegen noch in der Zukunft',
);

/**
 * A date of the current year.
 *
 * @param monthDay month and day, for example `09-30`
 * @returns the ISO date
 */
function day(monthDay: string): string {
  return `${String(YEAR)}-${monthDay}`;
}

/**
 * Opens a mandate and records an ordinary termination with the given receipt.
 *
 * @param page the page
 * @param id the mandate
 * @param receivedOn the receipt
 * @param death whether it is a termination for death
 */
async function terminate(page: Page, id: string, receivedOn: string, death = false): Promise<void> {
  await page.goto(`/mandate/${id}`);
  await page.getByRole('button', { name: 'Kündigen' }).click();
  await page.getByLabel('Eingang der Kündigung').fill(receivedOn);
  if (death) {
    await page.getByLabel('außerordentlich wegen Todesfalls').check();
  }
  await expect(page.getByText(/^Vertragsende:/)).toBeVisible();
  await page.getByRole('button', { name: 'Kündigung erfassen' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);
}

test('1 und 3: Kündigung zum Jahresende, weiter änderbar, Rücknahme', async ({ browser }) => {
  const page = await personPage(browser, 'e2e.35');
  const id = await createMandate(page, 'Anna Kündigung');

  await terminate(page, id, day('09-30'));
  await expect(page.getByText(`gekündigt zum 31.12.${String(YEAR)}`)).toBeVisible();

  await page.getByRole('link', { name: 'Bearbeiten' }).click();
  await page.getByLabel('Bemerkung (öffentlich)').fill('nach der Kündigung geändert');
  await page.getByRole('button', { name: 'Änderungen speichern' }).click();
  await expect(page.getByText('nach der Kündigung geändert')).toBeVisible();
  await expect(page.getByText(`gekündigt zum 31.12.${String(YEAR)}`)).toBeVisible();

  await page.getByRole('button', { name: 'Kündigung zurücknehmen' }).click();
  await page.getByLabel('Eingang der Rücknahme').fill(TODAY);
  await page.getByRole('dialog').getByRole('button', { name: 'Kündigung zurücknehmen' }).click();
  await expect(page.getByText('aktiv', { exact: true })).toBeVisible();
  await expect(page.getByText('Vertragsende', { exact: true })).toHaveCount(0);
  await expect(page.getByText('Damaliges Vertragsende')).toBeVisible();
});

test('2, 8 und 9: Folgejahr ab 1.10., Todesfall zum Jahresende, Todesfall vor 1.10. unzulässig', async ({
  browser,
}) => {
  const page = await personPage(browser, 'e2e.36');
  const late = await createMandate(page, 'Bruno Spät');
  const death = await createMandate(page, 'Clara Todesfall');
  const early = await createMandate(page, 'Dora Früh');

  await terminate(page, late, day('10-01'));
  await expect(page.getByText(`gekündigt zum 31.12.${String(YEAR + 1)}`)).toBeVisible();
  await terminate(page, death, day('11-15'), true);
  await expect(page.getByText(`gekündigt zum 31.12.${String(YEAR)}`)).toBeVisible();

  await page.goto(`/mandate/${early}`);
  await page.getByRole('button', { name: 'Kündigen' }).click();
  await page.getByLabel('Eingang der Kündigung').fill(day('09-30'));
  await expect(page.getByLabel('außerordentlich wegen Todesfalls')).toHaveCount(0);
  const status = await page.evaluate(
    async ([id, receivedOn]) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
      const response = await fetch(`/api/mandates/${id}/termination`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
        body: JSON.stringify({
          version: 0,
          confirmed: true,
          kind: 'DEATH',
          receivedOn,
          archivesImmediately: false,
        }),
      });
      return response.status;
    },
    [early, day('09-30')] as const,
  );
  expect(status).toBe(422);
});

test('5, 6, 7, 10 und 11: Ausschluss mit Nachfrage, sofort archiviert, nicht mehr änderbar', async ({
  browser,
}) => {
  const page = await personPage(browser, 'e2e.37');
  const id = await createMandate(page, 'Emil Ausschluss');
  await page.goto(`/mandate/${id}`);
  await expect(page.getByRole('button', { name: /Archivieren/ })).toHaveCount(0);

  await page.getByRole('button', { name: 'Ausschluss wegen Nichtzahlung' }).click();
  await page.getByLabel('wirksam zum (laut Bescheid)').fill(day('05-15'));
  await page.getByRole('button', { name: 'Weiter' }).click();
  const confirmation = page.getByRole('alertdialog');
  await expect(confirmation).toContainText('Emil Ausschluss');
  await expect(confirmation).toContainText(/sofort und endgültig archiviert/);
  await expect(confirmation).toContainText(/Neuanlage mit neuer Mandatsnummer/);
  await confirmation.getByRole('button', { name: 'Abbrechen' }).click();
  await expect(page.getByText('aktiv', { exact: true })).toBeVisible();

  await page.getByRole('button', { name: 'Ausschluss wegen Nichtzahlung' }).click();
  await page.getByLabel('wirksam zum (laut Bescheid)').fill(day('05-15'));
  await page.getByRole('button', { name: 'Weiter' }).click();
  await expect(page.getByRole('alertdialog')).toBeVisible();
  await page.keyboard.press('Enter');
  await expect(page.getByRole('alertdialog')).toHaveCount(0);
  await expect(page.getByText('aktiv', { exact: true })).toBeVisible();

  await page.getByRole('button', { name: 'Ausschluss wegen Nichtzahlung' }).click();
  await page.getByLabel('wirksam zum (laut Bescheid)').fill(day('05-15'));
  await page.getByRole('button', { name: 'Weiter' }).click();
  await page.getByRole('button', { name: 'Endgültig ausschließen' }).click();
  await expect(page.getByText(`ausgeschlossen zum 15.05.${String(YEAR)}`)).toBeVisible();
  await expect(page.getByText(/Dieses Mandat ist archiviert/)).toBeVisible();
  await expect(page.getByRole('link', { name: 'Bearbeiten' })).toHaveCount(0);

  await page.goto('/mandate');
  await page.getByLabel('Status', { exact: true }).selectOption('Archivierte');
  await page
    .getByRole('row', { name: /Emil Ausschluss/ })
    .getByRole('link', { name: /Emil Ausschluss/ })
    .click();
  await expect(page.getByRole('heading', { name: /^Mandat \d{5} – / })).toBeVisible();
  // The list before and the collapsed changes of the version name the member too.
  await expect(
    page
      .getByRole('definition')
      .filter({ hasText: /^Emil Ausschluss$/ })
      .first(),
  ).toBeVisible();
  await expect(page.getByText('DE89 3704 0044 0532 0130 00')).toBeVisible();

  const statuses = await page.evaluate(async (mandateId) => {
    const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
    const headers = {
      'Content-Type': 'application/json',
      'X-XSRF-TOKEN': decodeURIComponent(token),
    };
    const attempts = [
      { path: '', method: 'PUT', body: { version: 1, content: {} } },
      {
        path: '/termination',
        method: 'POST',
        body: {
          version: 1,
          confirmed: true,
          kind: 'ORDINARY',
          receivedOn: '2026-03-01',
          archivesImmediately: false,
        },
      },
      {
        path: '/termination/revocation',
        method: 'POST',
        body: { version: 1, receivedOn: '2026-03-02' },
      },
    ];
    const results: number[] = [];
    for (const attempt of attempts) {
      const response = await fetch(`/api/mandates/${mandateId}${attempt.path}`, {
        method: attempt.method,
        headers,
        body: JSON.stringify(attempt.body),
      });
      results.push(response.status);
    }
    return results;
  }, id);
  expect(statuses).toEqual([409, 409, 409]);
});
