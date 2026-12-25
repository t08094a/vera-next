/**
 * End-to-end tests of 026 „Suche nach Versicherungspositionen“ (tasks.md T033, quickstart.md). The
 * trusted person `e2e.99` finds positions in two mandates, goes from hit to hit, searches a draft
 * and earlier versions; `e2e.100` has the same words in no mandate and finds nothing. All data is
 * invented.
 */
import { expect, test, type Page } from '@playwright/test';
import { closeVersion, createMandate, loggedInAs, personPage } from './support/session';

/** Label of the field on the list of mandates. */
const ALL = 'Positionen in allen Ihren Mandaten suchen';

/**
 * Sends a change of a mandate over the API of the logged in page.
 *
 * @param page the logged in page
 * @param id the mandate
 * @param method the method
 * @param path the path below the mandate
 * @param body the body without version
 * @returns the changed mandate
 */
async function change(
  page: Page,
  id: string,
  method: 'POST' | 'DELETE',
  path: string,
  body: object = {},
): Promise<{ positions: { id: string; title: string }[] }> {
  return page.evaluate(
    async ([mandateId, method, path, body]) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
      const mandate = `/api/mandates/${mandateId}`;
      const { version } = (await (await fetch(mandate)).json()) as { version: number };
      const query = method === 'DELETE' ? `?version=${String(version)}` : '';
      const response = await fetch(`${mandate}${path}${query}`, {
        method,
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
        ...(method === 'POST' ? { body: JSON.stringify({ version, ...body }) } : {}),
      });
      if (!response.ok) {
        throw new Error(`${method} ${path} failed: ${String(response.status)}`);
      }
      return (await response.json()) as { positions: { id: string; title: string }[] };
    },
    [id, method, path, body] as const,
  );
}

/**
 * Adds a general position.
 *
 * @param page the logged in page
 * @param id the mandate
 * @param title the title
 * @param more further fields
 * @returns the ID of the position
 */
async function addPosition(
  page: Page,
  id: string,
  title: string,
  more: object = {},
): Promise<string> {
  const position = {
    kind: 'GENERAL',
    insuredSum: 'deadStock',
    title,
    amount: '1000.00',
    quantity: '1',
    ...more,
  };
  const changed = await change(page, id, 'POST', '/positions', { position });
  return changed.positions.find((entry) => entry.title === title)?.id ?? '';
}

/**
 * Searches with the keyboard only.
 *
 * @param page the page
 * @param label the label of the field
 * @param term the term
 */
async function search(page: Page, label: string, term: string): Promise<void> {
  await page.getByLabel(label).fill(term);
  await page.getByLabel(label).press('Enter');
}

test('026: Suche über zwei Mandate, Sprung zwischen Treffern, keine Spuren, schmales Fenster', async ({
  page,
  browser,
}) => {
  await loggedInAs(page, 'e2e.99');
  const huber = await createMandate(page, 'Huber Suchhof');
  await addPosition(page, huber, 'Vario 724', {
    kind: 'VEHICLE',
    vehicle: { registrationPlate: 'NEA-AB 123', manufacturer: 'Fendt', vehicleType: 'TRACTOR' },
    internalNote: 'Rechnung fehlt',
  });
  for (let i = 0; i < 6; i++) {
    await addPosition(page, huber, `Zubehör ${String(i)}`);
  }
  await closeVersion(page, huber);
  const maier = await createMandate(page, 'Maier Suchhof');
  await addPosition(page, maier, 'Traktor alt');
  await page.goto('/mandate');

  await search(page, ALL, 'nea ab123');
  const list = page.getByRole('region', { name: 'Gefundene Positionen' });
  await expect(list.getByRole('listitem')).toHaveCount(1);
  await expect(list).toContainText('Kennzeichen: NEA-AB 123');
  await search(page, ALL, 'huber traktor');
  await expect(list.getByRole('status')).toHaveText('1 Treffer');
  await search(page, ALL, 'rechnung');
  await expect(list).toContainText('gefunden in: Bemerkung intern');
  await expect(list).not.toContainText('Rechnung fehlt');

  await search(page, ALL, 'traktor');
  await expect(list.getByRole('listitem')).toHaveCount(2);
  await expect(list.getByRole('listitem').nth(1)).toContainText(
    'Entwurf – noch nicht abgeschlossen',
  );
  // On a narrow screen the list has its own scroll area above the page.
  await page.setViewportSize({ width: 400, height: 800 });
  const first = list.getByRole('link', { name: 'Vario 724' });
  await first.focus();
  await first.press('Enter');
  await expect(page).toHaveURL(new RegExp(`/mandate/${huber}#position-[A-Za-z0-9_-]{22}$`));
  const target = page.locator('.target-position');
  await expect(target).toBeFocused();
  await expect(target).toContainText('Gesuchte Position');
  const covered = await target.evaluate((element) => {
    const results = document.querySelector('.search-results')?.getBoundingClientRect();
    const { top, bottom } = element.getBoundingClientRect();
    return {
      below: top >= (results?.bottom ?? 0) - 1,
      visible: top < innerHeight && bottom > 0,
      scrolled: scrollY > 0,
      listInView: results !== undefined && results.top >= -1 && results.bottom > 50,
    };
  });
  // The page has scrolled to the position, and the list is still there for the next hit.
  expect(covered).toEqual({ below: true, visible: true, scrolled: true, listInView: true });
  expect(await target.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(
    true,
  );
  await page.setViewportSize({ width: 1280, height: 800 });

  await list.getByRole('link', { name: 'Traktor alt' }).click();
  await expect(page).toHaveURL(new RegExp(`/mandate/${maier}#position-`));
  await expect(page.locator('.target-position')).toContainText('Traktor alt');
  await expect(list.getByRole('listitem')).toHaveCount(2);

  const traces = await page.evaluate(async () => ({
    address: location.href,
    state: JSON.stringify(history.state),
    stored: localStorage.length + sessionStorage.length + (await indexedDB.databases()).length,
  }));
  expect(traces.address).not.toContain('traktor');
  expect(traces.state).not.toContain('traktor');
  expect(traces.stored).toBe(0);
  await page.emulateMedia({ media: 'print' });
  await expect(list).toBeHidden();
  await page.emulateMedia({ media: 'screen' });
  await page.reload();
  await expect(page.getByRole('heading', { name: /^Mandat / })).toBeVisible();
  await expect(list).toBeHidden();

  const other = await personPage(browser, 'e2e.100');
  await other.goto('/mandate');
  await search(other, ALL, 'traktor');
  await expect(other.getByRole('region', { name: 'Gefundene Positionen' })).toContainText(
    'Keine Position gefunden.',
  );
  await other.context().close();
});

test('026: Suche im Entwurf und in früheren Versionen', async ({ page }) => {
  await loggedInAs(page, 'e2e.101');
  const id = await createMandate(page, 'Hof Versionen');
  const trailer = await addPosition(page, id, 'Anhänger');
  await closeVersion(page, id);
  await change(page, id, 'POST', '/versions');
  await change(page, id, 'DELETE', `/positions/${trailer}`);
  await addPosition(page, id, 'Pflug');
  const list = page.getByRole('region', { name: 'Gefundene Positionen' });

  await page.goto('/mandate');
  await search(page, ALL, 'anhänger');
  await expect(list.getByRole('listitem')).toContainText('in der offenen Version entfernt');

  await page.goto(`/mandate/${id}`);
  const draft = 'Positionen im Entwurf dieses Mandats suchen';
  await search(page, draft, 'anhänger');
  await expect(list).toContainText('Keine Position gefunden.');
  await expect(list).toContainText('Mit „auch frühere Versionen“');
  await page.getByLabel('auch frühere Versionen').check();
  await search(page, draft, 'anhänger');
  await list.getByRole('link', { name: 'Anhänger' }).click();
  await expect(page).toHaveURL(new RegExp(`/mandate/${id}/version/1#position-${trailer}$`));
  await expect(page.locator('.target-position')).toContainText('Anhänger');
  await expect(list.getByRole('listitem')).toHaveCount(1);

  await page.getByRole('button', { name: 'Trefferliste schließen' }).click();
  await expect(list).toBeHidden();
  const today = new Date().toLocaleDateString('sv-SE', { timeZone: 'Europe/Berlin' });
  await change(page, id, 'POST', '/versions/open/close', { validFrom: today });
  await page.goto('/mandate');
  await search(page, ALL, 'anhänger');
  await expect(list).toContainText('Keine Position gefunden.');
  await page.getByLabel('auch frühere Versionen').check();
  await search(page, ALL, 'anhänger');
  await expect(list.getByRole('listitem')).toContainText(
    'nicht mehr versichert, zuletzt in Version 1',
  );
});
