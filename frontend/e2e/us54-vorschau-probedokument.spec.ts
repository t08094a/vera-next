/**
 * End-to-end tests of 032 US5 „Probedokument zum Briefkopf ansehen“ (tasks.md T044, quickstart.md). The
 * seeded administrator `e2eadmin.24` looks at the sample with a changed letterhead and with a selected
 * logo; nothing is stored, so no other test notices it. `e2e.10` has no administrator role. All data is
 * invented.
 */
import { expect, test, type Locator, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { preview, press, savedFile, sheet } from './support/preview';
import { loggedInAs, personPage } from './support/session';

/** Address of the sample in the interface. */
const SAMPLE = '/api/admin/organisation/letterhead/sample';

/** Heading of the preview; it tells that the data is invented (FR-004). */
const TITLE = 'Probedokument (erfundene Daten)';

/** An invented name that is stored nowhere. */
const CHAIRMAN = 'Vera Probevorsitz';

/** A valid logo without text, scripts or external references. */
const LOGO = `<svg xmlns="http://www.w3.org/2000/svg" width="300" height="120" viewBox="0 0 300 120">
  <rect width="300" height="120" fill="#446688"/>
</svg>`;

test.describe.configure({ mode: 'serial' });

/** The administrator. */
let page: Page;

/** Breaches of the content security policy and requests to other servers. */
let breaches: readonly string[];

/** Fetches of the sample so far. */
const fetched: string[] = [];

/** Changes sent to the server so far, without the checks and samples that store nothing. */
const changes: string[] = [];

/**
 * The section „Briefkopf“.
 *
 * @returns the section
 */
function letterhead(): Locator {
  return page.getByRole('region', { name: 'Briefkopf und Texte des Versicherungsscheins' });
}

/**
 * The field for the chairman, whose name stands on the sample.
 *
 * @returns the field
 */
function chairman(): Locator {
  return letterhead().getByLabel(/^1\. Vorsitzender/);
}

/**
 * Asks for a sample without any values.
 *
 * @param person the logged in page
 * @returns the status of the answer
 */
function sampleStatus(person: Page): Promise<number> {
  return person.evaluate(async (path) => {
    const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
    const answer = await fetch(path, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
      body: '{}',
    });
    return answer.status;
  }, SAMPLE);
}

test.beforeAll(async ({ browser }) => {
  page = await (await browser.newContext()).newPage();
  breaches = await watchProtection(page);
  await loggedInAs(page, 'e2eadmin.24', 'Freigaben');
  page.on('request', (request) => {
    const { pathname } = new URL(request.url());
    if (pathname === SAMPLE) {
      fetched.push(request.method());
    } else if (pathname.startsWith('/api/admin/') && ['PUT', 'DELETE'].includes(request.method())) {
      changes.push(`${request.method()} ${pathname}`);
    }
  });
});

test.beforeEach(async () => {
  fetched.length = 0;
  await page.goto('/verwaltung/organisation');
  await expect(chairman()).toBeVisible();
});

test.afterAll(async () => {
  await page.context().close();
});

test('Szenario 1: Probedokument mit geändertem Briefkopf ansehen, nichts gespeichert', async () => {
  const stored = await chairman().inputValue();
  await chairman().fill(CHAIRMAN);
  const view = letterhead().getByRole('button', { name: 'Probedokument ansehen' });
  await view.dblclick();

  await expect(sheet(page, 1)).toBeVisible();
  await expect(preview(page)).toHaveAccessibleName(TITLE);
  await expect(preview(page).getByText(CHAIRMAN).first()).toBeAttached();
  expect(await appearanceProblems(page, 'Vorschau Probedokument')).toEqual([]);
  const saved = await savedFile(page, () => press(page, 'Herunterladen'));
  expect(saved.name).toBe('Probedokument-Versicherungsschein.pdf');
  expect(saved.content.subarray(0, 5).toString('latin1')).toBe('%PDF-');
  expect(fetched).toEqual(['POST']);

  await page.keyboard.press('Escape');
  await expect(preview(page)).toHaveCount(0);
  await expect(view).toBeFocused();
  await expect(chairman()).toHaveValue(CHAIRMAN);

  // Changed again, the next preview shows the new value.
  await chairman().fill(`${CHAIRMAN}-Neu`);
  await view.click();
  await expect(preview(page).getByText(`${CHAIRMAN}-Neu`).first()).toBeAttached();
  await press(page, 'Schließen');

  await page.reload();
  await expect(chairman()).toHaveValue(stored);
  expect(changes).toEqual([]);
  expect(breaches).toEqual([]);
});

test('Szenario 2: ungültige Angaben zeigen Fehler am Feld und keine Vorschau', async () => {
  const iban = letterhead().getByLabel(/^Bankverbindung: IBAN/);
  await iban.fill('DE00');
  await letterhead().getByRole('button', { name: 'Probedokument ansehen' }).click();

  await expect(iban).toHaveAttribute('aria-invalid', 'true');
  await expect(letterhead().getByText('Die IBAN entspricht nicht den Regeln.')).toBeVisible();
  await expect(preview(page)).toHaveCount(0);
  expect(fetched).toEqual(['POST']);
});

test('Szenarien 1 und 2: Probedokument mit einem ausgewählten Logo, nichts gespeichert', async () => {
  const logo = page.getByRole('group', { name: 'Logo für den Versicherungsschein' });
  const view = logo.getByRole('button', { name: 'Probedokument mit diesem Logo ansehen' });
  await expect(view).toBeDisabled();
  await logo
    .getByLabel(/^Datei auswählen/)
    .setInputFiles({ name: 'logo.svg', mimeType: 'image/svg+xml', buffer: Buffer.from(LOGO) });
  await expect(logo.getByRole('img', { name: /^Vorschau/ })).toBeVisible();
  await view.click();

  await expect(sheet(page, 1)).toBeVisible();
  await expect(preview(page)).toHaveAccessibleName(TITLE);
  await press(page, 'Schließen');
  await expect(view).toBeFocused();
  await expect(logo.getByText('noch nicht gespeichert')).toBeVisible();

  // The server refuses the logo only for the sample; the reason stands at the field.
  await page.route(`**${SAMPLE}`, (route) =>
    route.fulfill({
      status: 422,
      contentType: 'application/problem+json',
      body: JSON.stringify({
        status: 422,
        code: 'VALIDATION_FAILED',
        errors: [{ field: 'certificateLogo', code: 'UNREADABLE' }],
      }),
    }),
  );
  await view.click();
  await expect(logo.getByLabel(/^Datei auswählen/)).toHaveAttribute('aria-invalid', 'true');
  await expect(preview(page)).toHaveCount(0);
  await page.unrouteAll();
  expect(changes).toEqual([]);
  expect(breaches).toEqual([]);
});

test('ohne Administratorrolle wird das Probedokument abgewiesen (FR-024, SC-008)', async ({
  browser,
}) => {
  const other = await personPage(browser, 'e2e.10');

  // The same request passes the rights of the administrator and fails only at its empty content.
  expect(await sampleStatus(page)).toBe(422);
  expect(await sampleStatus(other)).toBe(403);
  await other.context().close();
});
