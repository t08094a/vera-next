/**
 * Defective and healthy files in the preview (032 tasks.md T034, FR-030, SC-009, research R4), in
 * Chromium and in Firefox, whose own decoder showed a cut picture without a warning. Firefox has no
 * virtual passkey, so nobody logs in: the test answers the requests of the interface itself. The page,
 * the library and the content security policy come from the server. All data is invented.
 */
import { expect, test, type Page } from '@playwright/test';
import { MANDATE_ID, testMandate } from '../src/test/mandates';
import { watchProtection } from './support/appearance';
import { press, preview, sheet } from './support/preview';
import { DEFECTIVE_PDFS, HEALTHY_PDFS, photo, scanPdf } from './support/previewFiles';

/** Notice at a page that may be incomplete. */
const INCOMPLETE =
  'Diese Seite ist möglicherweise nicht vollständig dargestellt. Bitte die Datei herunterladen.';

/** Reason why such a document is not printed. */
const NOT_PRINTED =
  'Mindestens eine Seite lässt sich nicht vollständig darstellen. Bitte die Datei herunterladen und dort drucken.';

/** The letter that the interface delivers next. */
interface Served {
  /** Format of the answer. */
  type: string;
  /** The file. */
  body: Buffer;
}

/** The answers of the interface besides the letter. */
const ANSWERS: Readonly<Record<string, unknown>> = {
  '/api/auth/session': {
    step: 'AUTHENTICATED',
    roles: ['TRUSTED_PERSON'],
    username: 'e2e.vorschau',
  },
  '/api/drafts': { drafts: [] },
  '/api/drafts/count': { count: 0, newMandates: 0, open: 0 },
  [`/api/mandates/${MANDATE_ID}`]: testMandate({
    termination: {
      number: 1,
      kind: 'ORDINARY',
      receivedOn: '2026-03-10',
      endsOn: '2026-12-31',
      letter: {
        mediaType: 'application/pdf',
        bytes: 1000,
        storedAt: '2026-03-11T10:00:00Z',
        removableUntil: null,
      },
    },
  }),
};

/**
 * Opens a mandate with a letter, without a login.
 *
 * @param page the page
 * @returns the letter, to be replaced before each opening, and the breaches of the protection
 */
async function openMandate(page: Page): Promise<{ served: Served; breaches: string[] }> {
  const breaches = await watchProtection(page);
  const served: Served = { type: 'application/pdf', body: Buffer.of() };
  await page.route('**/api/**', (route) => {
    const { pathname } = new URL(route.request().url());
    if (pathname.endsWith('/letters/termination')) {
      return route.fulfill({ contentType: served.type, body: served.body });
    }
    return pathname in ANSWERS
      ? route.fulfill({ json: ANSWERS[pathname] })
      : route.fulfill({
          status: 404,
          contentType: 'application/problem+json',
          body: JSON.stringify({ status: 404, code: 'NOT_FOUND' }),
        });
  });
  await page.goto(`/mandate/${MANDATE_ID}`);
  await page.evaluate(() => {
    /** Notes the call in place of the print dialog. */
    window.print = () => {
      document.documentElement.dataset.printed = 'true';
    };
  });
  return { served, breaches };
}

/**
 * Opens the letter.
 *
 * @param page the page
 */
async function openLetter(page: Page): Promise<void> {
  await page.getByRole('button', { name: /^Kündigungsschreiben \(/ }).click();
}

/**
 * Prints the open letter and closes the preview.
 *
 * @param page the page
 */
async function printAndClose(page: Page): Promise<void> {
  const printed = page.locator('html[data-printed]');
  await press(page, 'Drucken');
  await expect(printed).toHaveCount(1, { timeout: 30_000 });
  await page.evaluate(() => {
    delete document.documentElement.dataset.printed;
  });
  await press(page, 'Schließen');
}

test('alle heilen Dateien erscheinen ohne Hinweis und lassen sich drucken', async ({ page }) => {
  test.setTimeout(90_000);
  const { served, breaches } = await openMandate(page);
  for (const [name, file] of [
    ...Object.entries(HEALTHY_PDFS),
    ['Scan', await scanPdf(page, 2)] as const,
  ]) {
    await test.step(name, async () => {
      served.body = file;
      await openLetter(page);
      await expect(sheet(page, 1)).toBeVisible();
      await expect(preview(page).getByRole('alert')).toHaveCount(0);
      await printAndClose(page);
    });
  }
  expect(breaches).toEqual([]);
});

test('alle defekten Dateien tragen den Hinweis und werden nicht gedruckt', async ({ page }) => {
  const { served, breaches } = await openMandate(page);
  for (const [name, file] of Object.entries(DEFECTIVE_PDFS)) {
    await test.step(name, async () => {
      served.body = file;
      await openLetter(page);
      await expect(preview(page).getByText(INCOMPLETE)).toBeVisible();
      await press(page, 'Drucken');
      await expect(preview(page).getByText(NOT_PRINTED)).toBeVisible();
      await expect(page.locator('html[data-printed]')).toHaveCount(0);
      await press(page, 'Schließen');
    });
  }
  expect(breaches).toEqual([]);
});

test('ein Bild erscheint und wird gedruckt, ein defektes oder abgeschnittenes nicht', async ({
  page,
}) => {
  const { served, breaches } = await openMandate(page);
  served.type = 'image/jpeg';
  served.body = photo();
  await openLetter(page);
  await expect(sheet(page, 1)).toBeVisible();
  await expect(preview(page).getByRole('alert')).toHaveCount(0);
  await printAndClose(page);

  // Firefox draws the cut one as if it were complete, so VERA looks at the end of the file.
  for (const defective of [
    Buffer.concat([photo().subarray(0, 2), Buffer.alloc(500, 7)]),
    photo().subarray(0, photo().length / 2),
  ]) {
    served.body = defective;
    await openLetter(page);
    await expect(preview(page).getByRole('alert')).toHaveText(
      'Die Datei lässt sich nicht anzeigen. Bitte herunterladen.',
    );
    await expect(preview(page).getByRole('button', { name: 'Drucken' })).toHaveCount(0);
    await press(page, 'Schließen');
  }
  expect(breaches).toEqual([]);
});
