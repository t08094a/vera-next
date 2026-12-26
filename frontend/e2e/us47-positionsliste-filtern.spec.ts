/**
 * End-to-end tests of 029 „Positionsliste im Mandat filtern“ (tasks.md T019, quickstart.md). The
 * trusted person `e2e.102` narrows the positions of a mandate and of a closed version, `e2e.103`
 * those of a large mandate; `e2e.104` logs out and loses the session with an active filter. All data
 * is invented.
 */
import { expect, test, type Locator, type Page } from '@playwright/test';
import {
  closeVersion,
  createMandate,
  goBackAfterLogout,
  loggedInAs,
  OWN_PASSWORD,
} from './support/session';

/** Label of the field. */
const FILTER = 'Positionsliste filtern';

/** Most positions of a mandate that must follow the filter in time (spec SC-002). */
const MANY = 200;

/** Longest time from the last input until the list follows, in milliseconds (spec SC-002). */
const LIMIT_MS = 1000;

/** What the tests read of a mandate. */
interface MandateAnswer {
  /** The version for changes. */
  readonly version: number;
  /** The buildings. */
  readonly buildings: { readonly id: string }[];
  /** The groups and rooms. */
  readonly positionGroups: { readonly id: string; readonly name: string }[];
}

/**
 * Sends changes of a mandate over the API of the logged in page, one after the other.
 *
 * @param page the logged in page
 * @param id the mandate
 * @param path the path below the mandate
 * @param bodies the bodies without version
 * @returns the changed mandate
 */
async function add(
  page: Page,
  id: string,
  path: string,
  bodies: readonly object[],
): Promise<MandateAnswer> {
  return page.evaluate(
    async ([mandateId, path, bodies]) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
      const mandate = `/api/mandates/${mandateId}`;
      let state = (await (await fetch(mandate)).json()) as MandateAnswer;
      for (const body of bodies) {
        const response = await fetch(`${mandate}${path}`, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'X-XSRF-TOKEN': decodeURIComponent(token),
          },
          body: JSON.stringify({ version: state.version, ...body }),
        });
        if (!response.ok) {
          throw new Error(`POST ${path} failed: ${String(response.status)}`);
        }
        state = (await response.json()) as MandateAnswer;
      }
      return state;
    },
    [id, path, bodies] as const,
  );
}

/**
 * The body of a general position.
 *
 * @param title the title
 * @param more further fields
 * @returns the body
 */
function position(title: string, more: object = {}): object {
  return {
    position: {
      kind: 'GENERAL',
      insuredSum: 'deadStock',
      title,
      amount: '1000.00',
      quantity: '1',
      ...more,
    },
  };
}

/**
 * Creates the mandate of the quickstart: a stove in the kitchen and one in the cellar, a vehicle
 * and a plough.
 *
 * @param page the logged in page
 * @param name the policyholder
 * @returns the ID of the mandate
 */
async function createFarm(page: Page, name: string): Promise<string> {
  const id = await createMandate(page, name);
  const { buildings } = await add(page, id, '/position-groups', []);
  const room = { insuredSum: 'householdContents', buildingId: buildings[0]?.id };
  const { positionGroups } = await add(page, id, '/position-groups', [
    { group: { ...room, kind: 'KITCHEN', name: 'Küche' } },
    { group: { ...room, kind: 'CELLAR', name: 'Keller' } },
  ]);
  /**
   * The place of a stove.
   *
   * @param name the name of the room
   * @returns sum and group
   */
  const stove = (name: string): object => ({
    insuredSum: 'householdContents',
    groupId: positionGroups.find((group) => group.name === name)?.id,
  });
  await add(page, id, '/positions', [
    position('Vario 724', {
      kind: 'VEHICLE',
      vehicle: { registrationPlate: 'NEA-AB 123', manufacturer: 'Fendt', vehicleType: 'TRACTOR' },
      internalNote: 'Rechnung fehlt',
    }),
    position('Pflug'),
    position('Herd', stove('Küche')),
    position('Herd alt', stove('Keller')),
  ]);
  return id;
}

/**
 * The visible positions of the mandate page.
 *
 * @param page the page
 * @returns the positions
 */
function shown(page: Page): Locator {
  return page.getByRole('region', { name: 'Positionen', exact: true }).getByRole('article');
}

test('029: Filtern, weiterarbeiten, Sprung, Druck und frühere Version ohne Spuren', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.102');
  const id = await createFarm(page, 'Huber Filterhof');
  await page.goto(`/mandate/${id}`);
  const field = page.getByLabel(FILTER);
  await expect(shown(page)).toHaveCount(4);
  const requests: string[] = [];
  page.on('request', (request) => {
    requests.push(`${request.url()} ${request.postData() ?? ''}`);
  });

  await field.fill('neaab123');
  await expect(shown(page)).toHaveCount(1);
  await expect(page.getByText('1 von 4 Positionen. Die Summen gelten')).toBeVisible();
  await field.fill('küche');
  await expect(page.getByText('Keine Position passt zum Filter')).toBeVisible();
  await field.fill('küche herd');
  await expect(shown(page)).toHaveCount(1);
  await expect(page.getByRole('button', { name: 'Raum „Küche“ nach unten' })).toBeDisabled();
  // Headings without a matching position are gone, those of the match keep the sums of all.
  await expect(page.getByRole('region', { name: 'Keller' })).toBeHidden();
  await expect(page.getByRole('region', { name: '2a) Totes Inventar' })).toBeHidden();
  await expect(page.locator('.group-subtotal')).toBeHidden();
  await expect(
    page.getByRole('heading', { name: /^4\. Häusliches Inventar: 2\.000,00 €/ }),
  ).toBeVisible();
  expect(requests).toEqual([]);

  // Printed are all positions and nothing of the filter.
  await page.emulateMedia({ media: 'print' });
  await expect(shown(page)).toHaveCount(4);
  await expect(page.getByRole('region', { name: 'Keller' })).toBeVisible();
  await expect(page.locator('.group-subtotal')).toBeVisible();
  await expect(field).toBeHidden();
  await expect(page.getByText(/von 4 Positionen/)).toBeHidden();
  await expect(page.getByText('Räume und Gebäude lassen sich nur ohne Filter')).toBeHidden();
  await page.emulateMedia({ media: 'screen' });

  // With the keyboard: tab to the reset, the focus returns to the empty field.
  await field.press('Tab');
  await expect(page.getByRole('button', { name: 'Filter zurücksetzen' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(field).toBeFocused();
  await expect(field).toHaveValue('');
  await expect(shown(page)).toHaveCount(4);

  await field.fill('herd');
  await expect(shown(page)).toHaveCount(2);
  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByLabel('Versicherungssumme').selectOption('deadStock');
  await dialog.getByLabel('Titel').fill('Egge');
  await dialog.getByLabel('Betrag').fill('500');
  await dialog.getByRole('button', { name: 'Speichern' }).click();
  await expect(
    page.getByText('Gespeichert. Die Position ist wegen des Filters ausgeblendet.'),
  ).toBeVisible();
  await expect(field).toHaveValue('herd');
  await expect(page.getByText(/^2 von 5 Positionen/)).toBeVisible();

  const search = page.getByLabel('Positionen im Entwurf dieses Mandats suchen');
  await search.fill('pflug');
  await search.press('Enter');
  await page
    .getByRole('region', { name: 'Gefundene Positionen' })
    .getByRole('link', { name: 'Pflug' })
    .click();
  await expect(page.locator('.target-position')).toBeFocused();
  await expect(field).toHaveValue('');
  await expect(shown(page)).toHaveCount(5);

  await field.fill('markerwert');
  await expect(page.getByText('Keine Position passt zum Filter')).toBeVisible();
  const traces = await page.evaluate(async () => ({
    address: location.href,
    state: JSON.stringify(history.state),
    stored: localStorage.length + sessionStorage.length + (await indexedDB.databases()).length,
  }));
  expect(`${traces.address} ${traces.state} ${requests.join(' ')}`).not.toContain('markerwert');
  expect(traces.stored).toBe(0);
  await page.reload();
  await expect(shown(page)).toHaveCount(5);
  await expect(field).toHaveValue('');

  await closeVersion(page, id);
  await page.goto(`/mandate/${id}/version/1`);
  const rows = page.getByRole('table').first().getByRole('row');
  await expect(rows).toHaveCount(6);
  await field.fill('rechnung');
  await expect(rows).toHaveCount(2);
  await expect(rows.nth(1)).toContainText('gefunden in: Bemerkung intern');
  await expect(page.getByText('Rechnung fehlt')).toHaveCount(0);
  await page.emulateMedia({ media: 'print' });
  await expect(rows).toHaveCount(6);
  await expect(field).toBeHidden();
  await expect(page.getByText('gefunden in: Bemerkung intern')).toBeHidden();
});

/**
 * Logs in again with password and the passkey of the page, and opens a mandate.
 *
 * @param page the page with its virtual authenticator
 * @param username the account
 * @param id the mandate
 */
async function returnTo(page: Page, username: string, id: string): Promise<void> {
  await page.getByLabel('Benutzerkennung').fill(username);
  await page.getByLabel('Passwort', { exact: true }).fill(OWN_PASSWORD);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await page.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();
  // The menu appears only after both factors, „Abmelden“ already before the second.
  await expect(page.getByRole('link', { name: /^Meine Entwürfe/ })).toBeVisible();
  await page.goto(`/mandate/${id}`);
}

test('029: Abmelden und Sitzungsende leeren den Filter', async ({ page }) => {
  await loggedInAs(page, 'e2e.104');
  const id = await createFarm(page, 'Maier Filterhof');
  await page.goto(`/mandate/${id}`);
  const field = page.getByLabel(FILTER);
  await field.fill('markerwert');
  await expect(page.getByText('Keine Position passt zum Filter')).toBeVisible();

  await page.getByRole('button', { name: 'Abmelden' }).click();
  await expect(page).toHaveURL(/\/anmelden/);
  expect(page.url()).not.toContain('markerwert');
  await goBackAfterLogout(page);
  await expect(page).toHaveURL(/\/anmelden/);
  await expect(field).toHaveCount(0);
  await returnTo(page, 'e2e.104', id);
  await expect(shown(page)).toHaveCount(4);
  await expect(field).toHaveValue('');

  // The session ends by itself; the next request to the server leads to the login.
  await field.fill('markerwert');
  await expect(page.getByText('Keine Position passt zum Filter')).toBeVisible();
  // The XSRF cookie outlives the session, so only the others go.
  await page.context().clearCookies({ name: /^(?!XSRF-TOKEN$)/ });
  const search = page.getByLabel('Positionen im Entwurf dieses Mandats suchen');
  await search.fill('pflug');
  await search.press('Enter');
  await expect(page).toHaveURL(/\/anmelden/);
  expect(page.url()).not.toContain('markerwert');
  await expect(field).toHaveCount(0);
  await returnTo(page, 'e2e.104', id);
  await expect(shown(page)).toHaveCount(4);
  await expect(field).toHaveValue('');
});

test('029: 200 Positionen folgen dem Filter in höchstens einer Sekunde', async ({ page }) => {
  test.setTimeout(120_000);
  await loggedInAs(page, 'e2e.103');
  const id = await createMandate(page, 'Großer Filterhof');
  await add(
    page,
    id,
    '/positions',
    Array.from({ length: MANY }, (_, index) =>
      position(`Gerät ${String(index)}`, {
        description: 'Zubehör und Ersatzteile für die Ernte. '.repeat(20),
        ...(index % 20 === 0 ? { internalNote: 'Sonderfall' } : {}),
      }),
    ),
  );
  await page.goto(`/mandate/${id}`);
  await expect(shown(page)).toHaveCount(MANY);

  // Measured in the page from the input until the browser has drawn the shorter list.
  const elapsed = await page.getByLabel(FILTER).evaluate(async (element) => {
    const input = element as HTMLInputElement;
    /**
     * Counts the visible positions.
     *
     * @returns their number
     */
    const visible = (): number =>
      [...document.querySelectorAll('.position')].filter((entry) => entry.checkVisibility()).length;
    Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')?.set?.call(
      input,
      'sonderfall',
    );
    const start = performance.now();
    input.dispatchEvent(new Event('input', { bubbles: true }));
    while (visible() !== 10 && performance.now() - start < 10_000) {
      await new Promise(requestAnimationFrame);
    }
    return performance.now() - start;
  });
  test.info().annotations.push({ type: 'duration', description: `${elapsed.toFixed(0)} ms` });
  expect(elapsed).toBeLessThanOrEqual(LIMIT_MS);
});
