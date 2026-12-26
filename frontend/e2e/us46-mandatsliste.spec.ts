/**
 * End-to-end tests of 028 „Mandatsliste filtern und sortieren“ (tasks.md T045, quickstart.md). The
 * trusted person `e2e.105` filters, sorts and returns; `e2e.106` has a mandate with the same name and
 * never sees those of `e2e.105`. All data is invented.
 */
import { expect, test, type Locator, type Page } from '@playwright/test';
import {
  closeVersion,
  createMandate,
  goBackAfterLogout,
  loggedInAs,
  OWN_PASSWORD,
  personPage,
} from './support/session';

/** Term that exists nowhere else. */
const MARKER = 'markerwert';

/** Today in Berlin as ISO date: a receipt of today never archives at once, whatever the year. */
const TODAY = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' }).format(new Date());

/**
 * Ends a mandate over the API of the logged in page.
 *
 * @param page the logged in page
 * @param id the mandate
 * @param end kind and date of the termination and whether it archives at once
 */
async function terminate(page: Page, id: string, end: object): Promise<void> {
  const status = await page.evaluate(
    async ([mandateId, end]) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
      const path = `/api/mandates/${mandateId}`;
      const { version } = (await (await fetch(path)).json()) as { version: number };
      const response = await fetch(`${path}/termination`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
        body: JSON.stringify({ version, confirmed: true, ...end }),
      });
      return response.status;
    },
    [id, end] as const,
  );
  expect(status).toBe(200);
}

/**
 * The names in the list from top to bottom.
 *
 * @param page the page
 * @returns the cells
 */
function names(page: Page): Locator {
  return page.locator('.mandate-list tbody td:nth-child(2)');
}

/**
 * What the browser keeps of the page.
 *
 * @param page the page
 * @returns address, state of the history and number of stored entries
 */
async function traces(page: Page): Promise<{ readonly text: string; readonly stored: number }> {
  return page.evaluate(async () => ({
    text: `${location.href} ${JSON.stringify(history.state)}`,
    stored: localStorage.length + sessionStorage.length + (await indexedDB.databases()).length,
  }));
}

test('028: Filtern, Status, Sortieren und Zurückkehren ohne Spuren', async ({ browser, page }) => {
  test.setTimeout(120_000);
  const other = await personPage(browser, 'e2e.106');
  await createMandate(other, 'Huber Fremdhof');
  await loggedInAs(page, 'e2e.105');
  await expect(page.getByText('Sie haben keine laufenden Mandate.')).toBeVisible();
  const huber = await createMandate(page, 'Huber Listenhof', '300');
  await createMandate(page, 'Ähren Listenhof', '200');
  const ended = await createMandate(page, 'Bauer Listenhof', '100');
  const excluded = await createMandate(page, 'Müller Listenhof');
  await closeVersion(page, huber);
  await terminate(page, ended, {
    kind: 'ORDINARY',
    receivedOn: TODAY,
    archivesImmediately: false,
  });
  await terminate(page, excluded, {
    kind: 'NON_PAYMENT',
    endsOn: '2026-05-15',
    archivesImmediately: true,
  });
  const addresses: string[] = [];
  page.on('request', (request) => {
    addresses.push(request.url());
  });
  await page.reload();
  const field = page.getByRole('textbox', { name: 'Mandate filtern' });
  const status = page.getByLabel('Status', { exact: true });
  await expect(page.getByText('3 Mandate', { exact: true })).toBeVisible();

  // Filtering while typing: every word counts, also part of a postal code and „ue“ for „ü“.
  await field.pressSequentially('huber 803');
  await expect(names(page)).toHaveText(['Huber Listenhof']);
  await expect(page.getByText('1 von 3 Mandaten')).toBeVisible();
  await field.fill('h');
  await expect(page.getByText('Bitte mindestens 2 Zeichen eingeben.')).toBeVisible();
  await expect(names(page)).toHaveCount(3);
  await field.fill('mueller');
  await expect(page.getByText('Kein Mandat passt zum Filter.')).toBeVisible();
  await status.selectOption('Archivierte');
  await expect(names(page)).toHaveText(['Müller Listenhof']);
  await expect(page.getByRole('cell', { name: 'ausgeschlossen zum 15.05.2026' })).toBeVisible();

  // With the keyboard: tab to the reset, the focus returns to the empty field.
  await status.press('Tab');
  await expect(page.getByRole('button', { name: 'Filter zurücksetzen' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(field).toBeFocused();
  await expect(field).toHaveValue('');
  await expect(names(page)).toHaveCount(3);
  await status.selectOption('Nur gekündigte');
  await expect(names(page)).toHaveText(['Bauer Listenhof']);
  await status.selectOption('Alle');
  await expect(names(page)).toHaveCount(4);

  // Sorting with the keyboard; „Ä“ stands with „A“.
  const byName = page.getByRole('button', { name: 'Versicherungsnehmer' });
  await byName.press('Enter');
  await expect(names(page)).toHaveText([/^Ähren/, /^Bauer/, /^Huber/, /^Müller/]);
  await byName.press('Enter');
  await expect(names(page)).toHaveText([/^Müller/, /^Huber/, /^Bauer/, /^Ähren/]);
  await page.getByRole('button', { name: 'Gesamtsumme' }).click();
  await expect(names(page)).toHaveText([/^Bauer|^Müller/, /^Bauer|^Müller/, /^Ähren/, /^Huber/]);
  await expect(page.getByRole('row', { name: /Huber/ })).toContainText('1.100,00 €');
  await expect(page.getByRole('row', { name: /Huber/ })).not.toContainText('(Entwurf)');
  await expect(page.getByRole('row', { name: /Ähren/ })).toContainText('1.000,00 € (Entwurf)');

  // The choice stays while another mandate or area is open.
  await field.fill('huber');
  await expect(names(page)).toHaveText(['Huber Listenhof']);
  await page.getByRole('row', { name: /Huber/ }).getByRole('link').click();
  await expect(page).toHaveURL(new RegExp(`/mandate/${huber}$`));
  await page.goBack();
  await expect(names(page)).toHaveText(['Huber Listenhof']);
  await page.getByRole('link', { name: 'Einstellungen' }).first().click();
  await expect(page.getByRole('heading', { level: 1 })).not.toHaveText('Meine Mandate');
  await page.getByRole('link', { name: 'Meine Mandate' }).click();
  await expect(names(page)).toHaveText(['Huber Listenhof']);
  await expect(field).toHaveValue('huber');
  await expect(status).toHaveValue('ALL');
  await expect(page.getByRole('columnheader', { name: 'Gesamtsumme' })).toHaveAttribute(
    'aria-sort',
    'ascending',
  );

  // On a narrow screen the table scrolls in its own area.
  await page.setViewportSize({ width: 400, height: 800 });
  await page.getByRole('button', { name: 'Status', exact: true }).scrollIntoViewIfNeeded();
  await expect(page.getByRole('columnheader', { name: 'Status' })).toBeInViewport();
  const area = page.getByRole('region', { name: 'Tabelle der Mandate' });
  expect(await area.evaluate((element) => element.scrollWidth > element.clientWidth)).toBe(true);
  expect(
    await area.evaluate((element) => element.getBoundingClientRect().right <= window.innerWidth),
  ).toBe(true);
  await page.setViewportSize({ width: 1280, height: 720 });

  // Reloading forgets everything, and nothing of the term is left behind.
  await field.fill(MARKER);
  await expect(page.getByText('0 von 4 Mandaten')).toBeVisible();
  const left = await traces(page);
  expect(left.stored).toBe(0);
  expect(`${left.text} ${addresses.join(' ')}`).not.toContain(MARKER);
  await page.reload();
  await expect(names(page)).toHaveCount(3);
  await expect(field).toHaveValue('');
  await expect(status).toHaveValue('RUNNING');
  await expect(page.getByRole('columnheader', { name: 'Mandatsnummer' })).toHaveAttribute(
    'aria-sort',
    'ascending',
  );

  // The other person finds only the own mandate, also in the numbers.
  const foreignField = other.getByRole('textbox', { name: 'Mandate filtern' });
  await other.reload();
  await foreignField.fill('huber');
  await expect(names(other)).toHaveText(['Huber Fremdhof']);
  await expect(other.getByText('1 von 1 Mandaten')).toBeVisible();

  // The logout forgets the choice too.
  await field.fill(MARKER);
  await expect(page.getByText('Kein Mandat passt zum Filter.')).toBeVisible();
  await page.getByRole('button', { name: 'Abmelden' }).click();
  await expect(page).toHaveURL(/\/anmelden/);
  await goBackAfterLogout(page);
  await expect(page).toHaveURL(/\/anmelden/);
  await expect(page.getByText('Listenhof')).toHaveCount(0);
  await page.getByLabel('Benutzerkennung').fill('e2e.105');
  await page.getByLabel('Passwort', { exact: true }).fill(OWN_PASSWORD);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await page.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();
  await expect(names(page)).toHaveCount(3);
  await expect(field).toHaveValue('');
});
