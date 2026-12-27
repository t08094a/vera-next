/**
 * End-to-end tests of 032 US1 „Versicherungsschein ansehen“ and US2 „Aus der Vorschau drucken und
 * herunterladen“ (tasks.md T020 to T022 and T026, quickstart.md).
 * `e2e.116` looks at the certificate of a mandate with 200 positions; `e2e.117` checks accesses,
 * storage, foreign documents and the end of the session; `e2eadmin.25` locks an account. The tests build on each other, because each
 * account can be set up only once. All data is invented.
 */
import { readFile } from 'node:fs/promises';
import { expect, test, type Browser, type Locator, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { mixedPdf, partlyDefectivePdf } from './support/previewFiles';
import {
  closeVersion,
  createMandate,
  goBackAfterLogout,
  loggedInAs,
  renewOnPage,
} from './support/session';

/** Positions of the long certificate (SC-002). */
const POSITIONS = 200;

/** Longest time until the first page is shown, without the transfer (SC-002). */
const FIRST_PAGE_MS = 2000;

/** Longest time of a change of the page (SC-002). */
const PAGE_CHANGE_MS = 1000;

/** Points of the largest image of a page (research R5). */
const CANVAS_PIXELS = 16_000_000;

/** Reads of a person within ten minutes (MongoUsageLimiter). */
const READ_LIMIT = 300;

/** Name of the button that opens the preview. */
const VIEW = 'Versicherungsschein ansehen';

/** What the preview says when the reads are used up, as the download does. */
const LIMIT_REACHED = 'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.';

/** A logged in person with what the browser did. */
interface Person {
  /** The page. */
  readonly page: Page;
  /** The mandate with a closed version. */
  readonly mandate: string;
  /** Breaches of the content security policy and requests to other servers. */
  readonly breaches: readonly string[];
  /** Paths of the documents fetched so far. */
  readonly fetched: readonly string[];
  /** Names of the files saved so far. */
  readonly saved: readonly string[];
}

/**
 * Logs in and creates a mandate.
 *
 * @param browser the browser
 * @param username the seeded account
 * @param positions number of positions of the mandate
 * @returns the person with the mandate, whose version 1 is closed
 */
async function personWithDocument(
  browser: Browser,
  username: string,
  positions: number,
): Promise<Person> {
  const page = await (await browser.newContext()).newPage();
  const breaches = await watchProtection(page);
  const [fetched, saved]: [string[], string[]] = [[], []];
  page.on('request', (request) => {
    const { pathname } = new URL(request.url());
    if (pathname.endsWith('/document')) {
      fetched.push(pathname);
    }
  });
  page.on('download', (download) => {
    saved.push(download.suggestedFilename());
  });
  await loggedInAs(page, username);
  const mandate = await createMandate(page, `Hof ${username}`);
  await addPositions(page, mandate, positions);
  await closeVersion(page, mandate);
  return { page, mandate, breaches, fetched, saved };
}

/**
 * Adds positions over the API of the logged in page.
 *
 * @param page the logged in page
 * @param id the mandate
 * @param count how many
 */
async function addPositions(page: Page, id: string, count: number): Promise<void> {
  await page.evaluate(
    async ([path, count]) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
      let { version } = (await (await fetch(path)).json()) as { version: number };
      for (let index = 1; index <= count; index += 1) {
        const title = `Gerät ${String(index)}`;
        const response = await fetch(`${path}/positions`, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'X-XSRF-TOKEN': decodeURIComponent(token),
          },
          body: JSON.stringify({
            version,
            position: {
              kind: 'GENERAL',
              insuredSum: 'livestock',
              title,
              amount: '10.00',
              quantity: '1',
            },
          }),
        });
        if (response.status !== 200) {
          throw new Error(`position failed: ${String(response.status)}`);
        }
        ({ version } = (await response.json()) as { version: number });
      }
    },
    [`/api/mandates/${id}`, count] as const,
  );
}

/**
 * The open preview.
 *
 * @param page the page
 * @returns the dialog
 */
function preview(page: Page): Locator {
  return page.getByRole('dialog', { name: 'Versicherungsschein' });
}

/**
 * A page of the document with its drawn image.
 *
 * @param page the page
 * @param number the number of the page
 * @returns the image
 */
function sheet(page: Page, number: number): Locator {
  return preview(page)
    .getByRole('group', { name: new RegExp(`^Seite ${String(number)} von `) })
    .locator('canvas');
}

/**
 * The version bar of the mandate page.
 *
 * @param page the page
 * @returns the section
 */
function versionBar(page: Page): Locator {
  return page.getByRole('region', { name: 'Version des Versicherungsscheins' });
}

/**
 * Presses a button of the preview.
 *
 * @param page the page
 * @param name its name
 */
async function press(page: Page, name: string): Promise<void> {
  await preview(page).getByRole('button', { name, exact: true }).click();
}

/**
 * Opens the mandate page and the preview from the version bar.
 *
 * @param person the person
 */
async function openFromBar(person: Person): Promise<void> {
  const { page, mandate } = person;
  await page.goto(`/mandate/${mandate}`);
  await versionBar(page).getByRole('button', { name: VIEW }).click();
  await expect(sheet(page, 1)).toBeVisible();
}

/**
 * Measures how long something takes.
 *
 * @param step what is done
 * @returns the milliseconds
 */
async function duration(step: () => Promise<void>): Promise<number> {
  const start = performance.now();
  await step();
  return performance.now() - start;
}

/**
 * Looks for a document in everything the browser keeps (FR-026).
 *
 * @param page the page
 * @param path path of the document
 * @returns the number of stored entries, databases and caches, and whether the document is cached
 */
async function kept(page: Page, path: string): Promise<{ entries: number; cached: boolean }> {
  return page.evaluate(async (document) => {
    const answer = await fetch(document, { cache: 'only-if-cached', mode: 'same-origin' }).catch(
      () => undefined,
    );
    return {
      entries:
        localStorage.length +
        sessionStorage.length +
        (await indexedDB.databases()).length +
        (await caches.keys()).length,
      cached: answer?.ok === true,
    };
  }, path);
}

/**
 * The number of pages that the preview names.
 *
 * @param page the page
 * @returns the number
 */
async function pageCount(page: Page): Promise<number> {
  const text =
    (await preview(page)
      .getByText(/^von \d+$/)
      .textContent()) ?? '';
  return Number(text.replace('von ', ''));
}

/**
 * Goes to a page of the document.
 *
 * @param page the page
 * @param number the number of the page
 */
async function goToPage(page: Page, number: number): Promise<void> {
  const field = preview(page).getByRole('textbox', { name: 'Seite' });
  await field.fill(String(number));
  await field.press('Enter');
  await expect(sheet(page, number)).toBeInViewport();
}

/**
 * Saves a file as the person would.
 *
 * @param page the page
 * @param step what starts it
 * @returns its name and content
 */
async function savedFile(
  page: Page,
  step: () => Promise<void>,
): Promise<{ name: string; content: Buffer }> {
  const [download] = await Promise.all([page.waitForEvent('download'), step()]);
  return { name: download.suggestedFilename(), content: await readFile(await download.path()) };
}

/**
 * Presses „Drucken“ and returns what the browser would print at that moment. There is no print dialog
 * in the test, so the call is only noted; making the PDF then ends the printing for the page.
 *
 * @param page the page with the open preview
 * @returns the PDF
 */
async function printedFile(page: Page): Promise<Buffer> {
  await page.evaluate(() => {
    /** Notes the call in place of the print dialog. */
    window.print = () => {
      document.documentElement.dataset.printed = 'true';
    };
  });
  await press(page, 'Drucken');
  await expect(page.locator('html[data-printed]')).toHaveCount(1, { timeout: 60_000 });
  const printed = await page.pdf({ preferCSSPageSize: true });
  await page.evaluate(() => {
    delete document.documentElement.dataset.printed;
  });
  return printed;
}

/**
 * Opens the preview with another file in place of the certificate.
 *
 * @param person the person
 * @param file the PDF
 */
async function openInstead(person: Person, file: Buffer): Promise<void> {
  await person.page.route(`**/api/mandates/${person.mandate}/versions/1/document`, (route) =>
    route.fulfill({ contentType: 'application/pdf', body: file }),
  );
  await openFromBar(person);
}

/**
 * Reads the sizes of the pages from a PDF of the browser, whose structure is not compressed.
 *
 * @param file the PDF
 * @returns width and height of each page in points
 */
function pageSizes(file: Buffer): [number, number][] {
  return [...file.toString('latin1').matchAll(/\/MediaBox \[0 0 ([\d.]+) ([\d.]+)\]/g)].map(
    ([, width, height]) => [Number(width), Number(height)],
  );
}

/**
 * Reads the widths of the images from a PDF of the browser.
 *
 * @param file the PDF
 * @returns the widths in dots
 */
function imageWidths(file: Buffer): number[] {
  return [...file.toString('latin1').matchAll(/\/Subtype \/Image\s+\/Width (\d+)/g)].map(
    ([, width]) => Number(width),
  );
}

/** The dark points of a page. */
interface Ink {
  /** Width of the image in points. */
  readonly width: number;
  /** Places of the dark points, counted line by line. */
  readonly points: readonly number[];
}

/**
 * Reads the dark points of some pages from the preview.
 *
 * @param page the page with the open preview
 * @param numbers the numbers of the pages
 * @returns the points of each page
 */
async function inkOf(page: Page, numbers: readonly number[]): Promise<Ink[]> {
  const ink: Ink[] = [];
  for (const number of numbers) {
    await goToPage(page, number);
    ink.push(
      await sheet(page, number).evaluate((canvas: HTMLCanvasElement) => {
        const { width, height } = canvas;
        const data = canvas.getContext('2d')?.getImageData(0, 0, width, height).data ?? [];
        const points: number[] = [];
        for (let place = 0; place < width * height; place += 1) {
          if ((data[place * 4] ?? 255) < 128) {
            points.push(place);
          }
        }
        return { width, points };
      }),
    );
  }
  return ink;
}

/**
 * Compares a printed page with that of the PDF. A dark point counts as found if there is one at most
 * half a millimetre beside it.
 *
 * @param expected the page of the PDF
 * @param actual the printed page
 * @returns the share of points without a counterpart, in both directions
 */
function difference(expected: Ink, actual: Ink | undefined): number {
  if (actual?.width !== expected.width) {
    return 1;
  }
  const reach = Math.floor((expected.width / 210) * 0.5);
  return Math.max(missing(expected, actual, reach), missing(actual, expected, reach));
}

/**
 * Counts the points of a page without a counterpart in another one.
 *
 * @param from the page with the points
 * @param to the other page
 * @param reach the largest distance across and down
 * @returns their share
 */
function missing(from: Ink, to: Ink, reach: number): number {
  const there = new Set(to.points);
  const offsets = Array.from({ length: 2 * reach + 1 }, (_, index) => index - reach);
  const lost = from.points.filter(
    (place) =>
      !offsets.some((down) =>
        offsets.some((across) => there.has(place + down * from.width + across)),
      ),
  );
  return lost.length / from.points.length;
}

test.describe.configure({ mode: 'serial' });

test.describe('032 US1: Versicherungsschein ansehen', () => {
  /** Has the long certificate. */
  let owner: Person;
  /** Has a short certificate. */
  let other: Person;

  test.beforeAll(async ({ browser }) => {
    test.setTimeout(120_000);
    [owner, other] = await Promise.all([
      personWithDocument(browser, 'e2e.116', POSITIONS),
      personWithDocument(browser, 'e2e.117', 1),
    ]);
  });

  test.afterAll(async () => {
    await Promise.all([owner.page.context().close(), other.page.context().close()]);
  });

  test('Szenarien 1 bis 3: öffnen, blättern, vergrößern, ohne Datei auf dem Gerät', async () => {
    const { page, mandate, saved } = owner;
    const library: string[] = [];
    page.on('request', (request) => {
      if (request.url().includes('/assets/pdf')) {
        library.push(new URL(request.url()).pathname);
      }
    });
    await page.goto(`/mandate/${mandate}`);
    const heading = await page.getByRole('heading', { name: /^Mandat \d{5}$/ }).textContent();
    const trigger = versionBar(page).getByRole('button', { name: VIEW });
    // The library comes from VERA, in files of its own, and only when it is needed (FR-022).
    expect(library).toEqual([]);

    const transferred = page.waitForEvent('requestfinished', (request) =>
      request.url().endsWith('/document'),
    );
    await trigger.click();
    await transferred;
    const first = await duration(() => expect(sheet(page, 1)).toBeVisible());
    expect(first).toBeLessThan(FIRST_PAGE_MS);
    await expect(preview(page)).toContainText(`${heading ?? ''}, Version 1`);
    expect(library.filter((path) => path.endsWith('.js'))).toHaveLength(2);

    const field = preview(page).getByRole('textbox', { name: 'Seite' });
    const count = await pageCount(page);
    expect(count).toBeGreaterThan(3);
    // A certificate of VERA is always complete (research R4).
    await expect(preview(page).getByText(/möglicherweise nicht vollständig/)).toHaveCount(0);

    // Neither before the first nor after the last page.
    const [back, next] = ['Vorherige Seite', 'Nächste Seite'].map((name) =>
      preview(page).getByRole('button', { name }),
    ) as [Locator, Locator];
    await expect(back).toHaveAttribute('aria-disabled', 'true');
    await next.click();
    await expect(field).toHaveValue('2');
    expect(await duration(() => expect(sheet(page, 2)).toBeInViewport())).toBeLessThan(
      PAGE_CHANGE_MS,
    );
    await back.click();
    await expect(field).toHaveValue('1');

    await field.fill(String(count));
    const jump = await duration(async () => {
      await field.press('Enter');
      await expect(sheet(page, count)).toBeInViewport();
    });
    expect(jump).toBeLessThan(PAGE_CHANGE_MS);
    await expect(next).toHaveAttribute('aria-disabled', 'true');
    for (const wrong of ['0', '999']) {
      await field.fill(wrong);
      await field.press('Enter');
      await expect(
        preview(page).getByText(`Bitte eine Zahl von 1 bis ${String(count)} eingeben.`),
      ).toBeVisible();
      await expect(sheet(page, count)).toBeInViewport();
    }

    // On a wide screen the number follows the scrolling.
    const area = preview(page).getByRole('region', { name: 'Seiten' });
    await area.evaluate((element) => {
      element.scrollTop = 0;
    });
    await expect(field).toHaveValue('1');
    await expect(sheet(page, 1)).toBeInViewport();

    // At 400 % the image has a point for each point of the screen, or as many as the protective limit
    // allows (research R5, R6: about 400 dpi), so the text is sharp.
    const zoom = preview(page).getByRole('button', { name: 'Vergrößern' });
    while ((await zoom.getAttribute('aria-disabled')) !== 'true') {
      await zoom.click();
    }
    await expect(preview(page).getByText('400 %').first()).toBeVisible();
    await expect
      .poll(() =>
        sheet(page, 1).evaluate((canvas: HTMLCanvasElement, limit) => {
          const wanted = canvas.getBoundingClientRect().width * devicePixelRatio;
          return Math.max(canvas.width / wanted, (canvas.width * canvas.height) / limit);
        }, CANVAS_PIXELS),
      )
      .toBeGreaterThanOrEqual(0.99);
    // Every part can be reached.
    const rest = await area.evaluate((element) => {
      element.scrollTo(element.scrollWidth, 0);
      const canvas = element.querySelector('canvas');
      return (
        (canvas?.getBoundingClientRect().right ?? Infinity) - element.getBoundingClientRect().right
      );
    });
    expect(rest).toBeLessThanOrEqual(1);

    await press(page, 'Schließen');
    await expect(preview(page)).toHaveCount(0);
    await expect(trigger).toBeFocused();
    expect(saved).toEqual([]);
  });

  test('Liste und Seite der Version: gleiche Vorschau', async () => {
    const { page, mandate, saved } = owner;
    await page.goto(`/mandate/${mandate}`);
    const list = page.getByRole('region', { name: 'Versionen' });
    await list.getByRole('button', { name: `${VIEW}, Version 1` }).click();
    await expect(sheet(page, 1)).toBeVisible();
    await expect(preview(page)).toContainText(/Mandat \d{5}, Version 1/);
    await page.keyboard.press('Escape');
    await expect(preview(page)).toHaveCount(0);

    await list.getByRole('link', { name: 'Version 1 ansehen' }).click();
    await page.getByRole('button', { name: VIEW }).click();
    await expect(sheet(page, 1)).toBeVisible();
    await expect(preview(page)).toContainText(/Mandat \d{5}, Version 1/);
    await press(page, 'Schließen');
    expect(saved).toEqual([]);
  });

  test('Ausdruck der Seiten bleibt ohne den neuen Knopf (FR-012)', async () => {
    const { page, mandate } = owner;
    for (const path of [`/mandate/${mandate}`, `/mandate/${mandate}/version/1`]) {
      await page.goto(path);
      const buttons = page.getByRole('button', { name: new RegExp(`^${VIEW}`) });
      await expect(buttons.first()).toBeVisible();
      await page.emulateMedia({ media: 'print' });
      await expect(buttons).toHaveCount(0);
      await expect(
        page.getByRole('button', { name: /erunterladen \(PDF\)/ }).first(),
      ).toBeVisible();
      await page.emulateMedia({ media: null });
    }
  });

  test('Breiten, Barrieren und Bedienung nur mit der Tastatur (SC-007)', async () => {
    const { page, mandate } = owner;
    // Not above the mandate page: its table „Verlauf“ is too wide for 320 pixels without the preview, too.
    await page.goto(`/mandate/${mandate}/version/1`);
    await page.getByRole('button', { name: VIEW }).focus();
    await page.keyboard.press('Enter');
    await expect(sheet(page, 1)).toBeVisible();
    expect(await appearanceProblems(page, 'Vorschau Versicherungsschein')).toEqual([]);

    // The keyboard reaches everything in the preview and nothing behind it.
    const reached = new Set<string>();
    for (let step = 0; step < 14; step += 1) {
      await page.keyboard.press('Tab');
      reached.add(
        await page.evaluate(() => {
          const element = document.activeElement;
          if (element === null || element === document.body) {
            return 'Browser';
          }
          const name = element.getAttribute('aria-label') ?? element.textContent.trim();
          return element.closest('[role=dialog]') === null ? `dahinter: ${name}` : name;
        }),
      );
    }
    expect([...reached].filter((name) => name.startsWith('dahinter'))).toEqual([]);
    for (const name of [
      'Nächste Seite',
      'Vergrößern',
      'Seitenbreite',
      'Drehen',
      'Drucken',
      'Herunterladen',
    ]) {
      expect(reached).toContain(name);
    }

    // Narrow: exactly one page, and all steps still work.
    await page.setViewportSize({ width: 320, height: 640 });
    const pages = preview(page).getByRole('group', { name: /^Seite \d+ von/ });
    await expect(pages).toHaveCount(1);
    await preview(page).getByRole('button', { name: 'Nächste Seite' }).focus();
    await page.keyboard.press('Enter');
    await expect(sheet(page, 2)).toBeVisible();
    await expect(pages).toHaveCount(1);

    // Turning the phone keeps the page (FR-009).
    await page.setViewportSize({ width: 1280, height: 720 });
    await expect(sheet(page, 2)).toBeInViewport();
    await expect(preview(page).getByRole('textbox', { name: 'Seite' })).toHaveValue('2');
    await page.keyboard.press('Escape');
    await expect(preview(page)).toHaveCount(0);
  });

  test('Szenario 5: Störungen nennen den Grund, neuer Versuch und Herunterladen', async () => {
    const { page, mandate, breaches } = owner;
    await page.goto(`/mandate/${mandate}`);
    const document = `**/api/mandates/${mandate}/versions/1/document`;
    await page.route(document, (route) =>
      route.fulfill({
        status: 409,
        contentType: 'application/problem+json',
        body: JSON.stringify({ status: 409, code: 'DOCUMENT_DAMAGED' }),
      }),
    );
    await versionBar(page).getByRole('button', { name: VIEW }).click();
    await expect(preview(page).getByRole('alert')).toContainText(
      'Dokument beschädigt, bitte Administrator informieren.',
    );
    await page.unroute(document);
    await press(page, 'Erneut versuchen');
    await expect(sheet(page, 1)).toBeVisible();

    // Without the library VERA says so and still offers the file (FR-034).
    await page.route(/\/assets\/pdf[^/]*\.m?js$/, (route) => route.abort());
    await openWithoutLibrary(page, mandate);
    await expect(preview(page).getByRole('alert')).toHaveText(
      'Die Vorschau ist in diesem Browser nicht möglich. Bitte die Datei herunterladen.',
    );
    const [download] = await Promise.all([
      page.waitForEvent('download'),
      press(page, 'Herunterladen'),
    ]);
    expect(download.suggestedFilename()).toMatch(/^Versicherungsschein-\d{5}-V1\.pdf$/);
    await page.unrouteAll();
    expect(breaches).toEqual([]);
  });

  test('US2: Herunterladen liefert dieselbe Datei mit demselben Namen (FR-010, SC-003)', async () => {
    const { page, mandate } = owner;
    await openFromBar(owner);
    const fromPreview = await savedFile(page, () => press(page, 'Herunterladen'));
    await press(page, 'Schließen');
    const direct = await savedFile(page, () =>
      versionBar(page).getByRole('button', { name: 'Dokument herunterladen (PDF)' }).click(),
    );
    const stored = await page.request.get(`/api/mandates/${mandate}/versions/1/document`);

    expect(fromPreview.name).toMatch(/^Versicherungsschein-\d{5}-V1\.pdf$/);
    expect(direct.name).toBe(fromPreview.name);
    expect(fromPreview.content.equals(await stored.body())).toBe(true);
    expect(direct.content.equals(fromPreview.content)).toBe(true);
  });

  test('US2: Ausdruck gleicht dem PDF, auch vergrößert und gedreht (FR-011, FR-013, FR-027)', async () => {
    test.setTimeout(90_000);
    const { page, mandate, fetched } = owner;
    await openFromBar(owner);
    const reads = fetched.length;
    const title = await page.title();
    const count = await pageCount(page);
    await goToPage(page, 3);
    await press(page, 'Drehen');
    await press(page, 'Vergrößern');

    const printed = await printedFile(page);

    // The preview stays as it was, and nothing was fetched again.
    await expect(preview(page).getByRole('textbox', { name: 'Seite' })).toHaveValue('3');
    await expect(preview(page).getByText('125 %').first()).toBeVisible();
    expect(await page.title()).toBe(title);
    expect(title).not.toMatch(/Hof|\d{5}/);
    expect(fetched).toHaveLength(reads);
    await expect(page.locator('.print-pages')).toHaveCount(0);

    const sizes = pageSizes(printed);
    expect(sizes).toHaveLength(count);
    for (const [width, height] of sizes) {
      expect(width).toBeCloseTo(595.3, -0.5);
      expect(height).toBeCloseTo(841.9, -0.5);
    }
    // 300 dpi across the 209.87 mm of the page on the sheet.
    const dots = imageWidths(printed);
    expect(dots.length).toBeGreaterThanOrEqual(count);
    expect(Math.min(...dots)).toBeGreaterThanOrEqual(2479);

    const pages = [1, 3, count];
    await press(page, 'Schließen');
    await openFromBar(owner);
    const original = await inkOf(page, pages);
    await press(page, 'Schließen');
    await openInstead(owner, printed);
    expect(await pageCount(page)).toBe(count);
    const paper = await inkOf(page, pages);
    await press(page, 'Schließen');
    await page.unrouteAll();
    for (const [index, ink] of original.entries()) {
      expect(ink.points.length).toBeGreaterThan(1000);
      expect(difference(ink, paper[index])).toBeLessThan(0.001);
    }
    await page.goto(`/mandate/${mandate}`);
  });

  test('US2: Querformat, unvollständige Seiten und Browser ohne Druck (FR-011, FR-012, FR-030)', async () => {
    const { page } = owner;
    await openInstead(owner, mixedPdf());
    const sizes = pageSizes(await printedFile(page));
    expect(sizes.map(([width, height]) => (width > height ? 'quer' : 'hoch'))).toEqual([
      'hoch',
      'quer',
      'hoch',
    ]);
    await press(page, 'Schließen');

    await openInstead(owner, partlyDefectivePdf());
    await page.evaluate(() => {
      /** Notes the call in place of the print dialog. */
      window.print = () => {
        document.body.append('gedruckt');
      };
    });
    await press(page, 'Drucken');
    await expect(
      preview(page).getByText(
        'Mindestens eine Seite lässt sich nicht vollständig darstellen. Bitte die Datei herunterladen und dort drucken.',
      ),
    ).toBeVisible();
    await expect(page.getByText('gedruckt')).toHaveCount(0);
    await press(page, 'Schließen');
    await page.unrouteAll();

    await openFromBar(owner);
    await page.evaluate(() => {
      Object.defineProperty(window, 'print', { value: undefined });
    });
    await press(page, 'Drucken');
    await expect(
      preview(page).getByText(
        'Dieser Browser kann hier nicht drucken. Bitte die Datei herunterladen und dort drucken.',
      ),
    ).toBeVisible();
    await press(page, 'Schließen');
  });

  test('Strg+P bei offener Vorschau druckt die Seite dahinter, ohne den Dialog (FR-012)', async () => {
    const { page, mandate } = owner;
    await page.goto(`/mandate/${mandate}`);
    await expect(page.getByRole('heading', { name: 'Historie' })).toBeVisible();
    await expect(page.getByRole('button', { name: new RegExp(`^${VIEW}`) })).toHaveCount(2);
    const before = pageSizes(await page.pdf({ preferCSSPageSize: true })).length;
    await versionBar(page).getByRole('button', { name: VIEW }).click();
    await expect(sheet(page, 1)).toBeVisible();

    await page.emulateMedia({ media: 'print' });
    await expect(preview(page)).toBeHidden();
    await expect(versionBar(page)).toBeVisible();
    await page.emulateMedia({ media: null });
    expect(pageSizes(await page.pdf({ preferCSSPageSize: true }))).toHaveLength(before);
    await press(page, 'Schließen');
  });

  test('ein Lesezugriff je Öffnen, auch bei doppeltem Antippen (SC-005)', async () => {
    const { page, mandate, fetched, saved } = other;
    await page.goto(`/mandate/${mandate}`);
    expect(fetched).toEqual([]);
    const trigger = versionBar(page).getByRole('button', { name: VIEW });
    await trigger.hover();
    await trigger.focus();
    expect(fetched).toEqual([]);

    await trigger.dblclick();
    await expect(sheet(page, 1)).toBeVisible();
    await press(page, 'Vergrößern');
    await press(page, 'Drehen');
    await Promise.all([page.waitForEvent('download'), press(page, 'Herunterladen')]);
    expect(saved).toHaveLength(1);
    expect(fetched).toHaveLength(1);

    await press(page, 'Schließen');
    await trigger.click();
    await expect(sheet(page, 1)).toBeVisible();
    expect(fetched).toHaveLength(2);
    await press(page, 'Schließen');
  });

  test('Szenario 4: ungespeicherte Eingaben und Leseposition bleiben', async () => {
    const { page, mandate } = other;
    await page.goto(`/mandate/${mandate}`);
    await page.getByRole('button', { name: 'Versicherungsschein aktualisieren' }).click();
    await page.getByRole('button', { name: 'Position hinzufügen' }).click();
    const title = page.getByRole('textbox', { name: /^(Titel|Bezeichnung)/ }).first();
    await title.fill('Noch nicht gespeichert');

    const trigger = page.getByRole('button', { name: `${VIEW}, Version 1` });
    await trigger.scrollIntoViewIfNeeded();
    const before = await page.evaluate(() => window.scrollY);
    await trigger.click();
    await expect(sheet(page, 1)).toBeVisible();
    await page.keyboard.press('Escape');

    await expect(trigger).toBeFocused();
    expect(await page.evaluate(() => window.scrollY)).toBe(before);
    await expect(title).toHaveValue('Noch nicht gespeichert');
  });

  test('fremde und geratene Dokumente werden gleich abgewiesen (SC-008)', async () => {
    const answers = await other.page.evaluate(
      (paths) =>
        Promise.all(
          paths.map(async (path) => {
            const answer = await fetch(path);
            const body = await answer.text();
            return `${String(answer.status)} ${body.replace(/"(correlationId|instance)":"[^"]*",?/g, '')}`;
          }),
        ),
      [owner.mandate, 'A'.repeat(22)].map((id) => `/api/mandates/${id}/versions/1/document`),
    );
    expect(answers[0]).toMatch(/^404 /);
    expect(answers[1]).toBe(answers[0]);
  });

  test('Browser behält nichts, Sitzungswarnung über der Vorschau, Ende der Sitzung (SC-006)', async () => {
    const { page, mandate, breaches } = other;
    const path = `/api/mandates/${mandate}/versions/1/document`;
    await page.clock.install();
    await page.goto(`/mandate/${mandate}/version/1`);
    const trigger = page.getByRole('button', { name: VIEW });
    await trigger.click();
    await expect(sheet(page, 1)).toBeVisible();
    expect(await kept(page, path)).toEqual({ entries: 0, cached: false });

    // Leaving the page with an open preview: „Zurück“ does not bring it back.
    await page.goto('/einstellungen');
    await page.goBack();
    await expect(trigger).toBeVisible();
    await expect(preview(page)).toHaveCount(0);

    await trigger.click();
    await expect(sheet(page, 1)).toBeVisible();
    await page.clock.fastForward('13:05');
    const warning = page.getByRole('alertdialog', { name: 'Sitzung endet bald' });
    const extend = warning.getByRole('button', { name: 'Sitzung verlängern' });
    await expect(extend).toBeFocused();
    // The warning lies above everything, so it may cover the preview, but nothing may cover the warning.
    const problems = await appearanceProblems(page, 'Sitzungswarnung über der Vorschau');
    expect(
      problems.filter((problem) => !problem.includes('verdeckt') || problem.includes('Sitzung')),
    ).toEqual([]);
    await extend.click();
    await expect(warning).toHaveCount(0);
    await expect(sheet(page, 1)).toBeVisible();

    await page.clock.fastForward('13:05');
    await expect(warning).toBeVisible();
    // The clock of the server does not jump; without the cookie its session is over, too.
    await page.context().clearCookies();
    await page.clock.fastForward('03:00');
    await expect(page.getByRole('heading', { name: 'Anmelden' })).toBeVisible();
    await expect(page.locator('canvas')).toHaveCount(0);
    expect(await kept(page, path)).toEqual({ entries: 0, cached: false });
    await goBackAfterLogout(page);
    await expect(page.locator('canvas')).toHaveCount(0);
    expect(breaches).toEqual([]);
  });

  test('Grenze erreicht und Konto gesperrt: Geladenes bleibt, Neues nicht', async ({ browser }) => {
    await openFromBar(owner);
    const { page, mandate, breaches } = owner;
    const second = await page.context().newPage();
    await second.goto(`/mandate/${mandate}`);
    const view = versionBar(second).getByRole('button', { name: VIEW });
    await expect(view).toBeVisible();
    await useUpReads(second, mandate);
    await view.click();
    await expect(preview(second).getByRole('alert')).toContainText(LIMIT_REACHED);
    await press(second, 'Schließen');
    await versionBar(second).getByRole('button', { name: 'Dokument herunterladen (PDF)' }).click();
    await expect(versionBar(second).getByRole('alert')).toHaveText(LIMIT_REACHED);

    await press(page, 'Nächste Seite');
    await expect(sheet(page, 2)).toBeInViewport();
    await lock(browser, 'e2e.116');
    await press(page, 'Nächste Seite');
    await expect(sheet(page, 3)).toBeInViewport();
    await Promise.all([page.waitForEvent('download'), press(page, 'Herunterladen')]);
    await press(page, 'Schließen');

    await versionBar(page).getByRole('button', { name: VIEW }).click();
    await expect(page.getByRole('heading', { name: 'Anmelden' })).toBeVisible();
    await expect(preview(page)).toHaveCount(0);
    expect(breaches).toEqual([]);
  });
});

/**
 * Reads the mandate until the limit is reached.
 *
 * @param page the page
 * @param mandate the mandate
 */
async function useUpReads(page: Page, mandate: string): Promise<void> {
  const reached = await page.evaluate(
    async ([path, limit]) => {
      for (let sent = 0; sent <= limit; sent += 20) {
        const answers = await Promise.all(Array.from({ length: 20 }, () => fetch(path)));
        if (answers.some(({ status }) => status === 429)) {
          return true;
        }
      }
      return false;
    },
    [`/api/mandates/${mandate}`, READ_LIMIT] as const,
  );
  expect(reached).toBe(true);
}

/**
 * Locks an account as an administrator.
 *
 * @param browser the browser
 * @param username the account
 */
async function lock(browser: Browser, username: string): Promise<void> {
  const page = await (await browser.newContext()).newPage();
  await loggedInAs(page, 'e2eadmin.25', 'Freigaben');
  await page.getByRole('link', { name: 'Konten und Rollen' }).click();
  await expect(page.getByRole('heading', { name: 'Konten und Rollen', level: 1 })).toBeVisible();
  await renewOnPage(page);
  const row = page.getByRole('row', { name: new RegExp(username.replace('.', '\\.')) });
  await row.getByRole('button', { name: 'Sperren' }).click();
  await page.getByLabel('Grund').fill('Test der Vorschau');
  await page.getByRole('button', { name: 'Weiter' }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Konto sperren' }).click();
  await expect(page.getByRole('status')).toContainText('wurde gesperrt');
  await page.context().close();
}

/**
 * Loads the page again, so that the library is not in memory, and opens the preview.
 *
 * @param page the page
 * @param mandate the mandate
 */
async function openWithoutLibrary(page: Page, mandate: string): Promise<void> {
  await page.goto(`/mandate/${mandate}`);
  await versionBar(page).getByRole('button', { name: VIEW }).click();
}
