/**
 * End-to-end tests of 032 US3 „Kündigungs- und Rücknahmeschreiben ansehen“ (tasks.md T032 and T033,
 * quickstart.md). `e2e.118` has a scan with 20 pages, `e2e.119` a picture. Files that the server would
 * refuse or that nobody may upload are answered by the test. All data and files are invented.
 */
import { expect, test, type Browser, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import {
  drawn,
  duration,
  goToPage,
  pageCount,
  pageSizes,
  press,
  preview,
  printedFile,
  savedFile,
  sheet,
} from './support/preview';
import {
  curvesPdf,
  HEALTHY_PDFS,
  hugePagePdf,
  partlyDefectivePdf,
  photo,
  scanPdf,
  textPdf,
} from './support/previewFiles';
import { createMandate, loggedInAs } from './support/session';

/** Longest time until the first page of a letter with 10 MB, without the transfer (SC-002). */
const FIRST_PAGE_MS = 3000;

/** Longest time for going to another page (SC-002). */
const PAGE_CHANGE_MS = 1000;

/** Longest pause of the page while it draws an elaborate page; a longer one feels stuck. */
const PAUSE_MS = 500;

/** Today in Berlin as ISO date. */
const TODAY = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' }).format(new Date());

/** Notice at a page that may be incomplete. */
const INCOMPLETE =
  'Diese Seite ist möglicherweise nicht vollständig dargestellt. Bitte die Datei herunterladen.';

/** Name of the button for the download without a preview. */
const DOWNLOAD = 'Kündigungsschreiben herunterladen';

/** A logged in person with a terminated mandate and its letter. */
interface Person {
  /** The page. */
  readonly page: Page;
  /** The mandate. */
  readonly mandate: string;
  /** Path of the letter in the interface. */
  readonly letter: string;
  /** Breaches of the content security policy and requests to other servers. */
  readonly breaches: readonly string[];
  /** Fetches of the letter so far, each of them a reading access. */
  readonly fetched: readonly string[];
  /** Names of the files saved so far. */
  readonly saved: readonly string[];
}

/**
 * Logs in and records a termination with a letter.
 *
 * @param browser the browser
 * @param username the account
 * @param type format of the letter
 * @param file makes the letter
 * @returns the person
 */
async function personWithLetter(
  browser: Browser,
  username: string,
  type: string,
  file: (page: Page) => Promise<Buffer> | Buffer,
): Promise<Person> {
  const page = await (await browser.newContext()).newPage();
  const breaches = await watchProtection(page);
  const [fetched, saved]: [string[], string[]] = [[], []];
  await loggedInAs(page, username);
  const mandate = await createMandate(page, `Hof ${username}`);
  await page.goto(`/mandate/${mandate}`);
  await page.getByRole('button', { name: 'Kündigen' }).click();
  await page.getByLabel('Eingang der Kündigung').fill(TODAY);
  await expect(page.getByText(/^Vertragsende:/)).toBeVisible();
  await choose(page, 'Kündigungsschreiben (freiwillig)', type, await file(page));
  await page.getByRole('button', { name: 'Kündigung erfassen' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await expect(letterButton(page)).toBeVisible();
  const letter = `/api/mandates/${mandate}/terminations/1/letters/termination`;
  page.on('request', (request) => {
    if (request.method() === 'GET' && new URL(request.url()).pathname === letter) {
      fetched.push(letter);
    }
  });
  page.on('download', (download) => {
    saved.push(download.suggestedFilename());
  });
  return { page, mandate, letter, breaches, fetched, saved };
}

/**
 * Chooses a file and waits until it is accepted.
 *
 * @param page the page
 * @param label the label of the field
 * @param mimeType the format
 * @param buffer the file
 */
async function choose(page: Page, label: string, mimeType: string, buffer: Buffer): Promise<void> {
  const name = 'schreiben';
  await page.getByLabel(label, { exact: true }).setInputFiles({ name, mimeType, buffer });
  await expect(page.getByText(`Gewählt: ${name}`)).toBeVisible();
}

/**
 * The button that opens the letter.
 *
 * @param page the page
 * @returns the button
 */
function letterButton(page: Page): ReturnType<Page['getByRole']> {
  return page.getByRole('button', { name: /^Kündigungsschreiben \(/ });
}

/**
 * Opens the letter on the page of the mandate.
 *
 * @param person the person
 */
async function openLetter(person: Person): Promise<void> {
  const { page, mandate } = person;
  await page.goto(`/mandate/${mandate}`);
  await letterButton(page).click();
}

/**
 * Opens the preview with another file in place of the letter.
 *
 * @param person the person
 * @param body the PDF
 */
async function openInstead(person: Person, body: Buffer): Promise<void> {
  await person.page.unrouteAll();
  await person.page.route(`**${person.letter}`, (route) =>
    route.fulfill({ contentType: 'application/pdf', body }),
  );
  await openLetter(person);
}

/**
 * Tells how a page lies.
 *
 * @param page the page of the browser
 * @returns width divided by height of the first page
 */
function proportion(page: Page): Promise<number> {
  return sheet(page, 1).evaluate((canvas: HTMLCanvasElement) => canvas.width / canvas.height);
}

test.describe.configure({ mode: 'serial' });

test.describe('032 US3: Schreiben ansehen', () => {
  /** Has a scan. */
  let owner: Person;

  /** The scan. */
  let scan: Buffer;

  /** Has a picture. */
  let other: Person;

  test.beforeAll(async ({ browser }) => {
    test.setTimeout(120_000);
    [owner, other] = await Promise.all([
      personWithLetter(browser, 'e2e.118', 'application/pdf', async (page) => {
        scan = await scanPdf(page);
        return scan;
      }),
      personWithLetter(browser, 'e2e.119', 'image/jpeg', photo),
    ]);
  });

  test.afterAll(async () => {
    await Promise.all([owner.page.context().close(), other.page.context().close()]);
  });

  test('Szenarien 1 und 6: Scan mit 10 MB ansehen, blättern und drehen (SC-002)', async () => {
    const { page, mandate, letter, fetched, saved, breaches } = owner;
    expect(scan.length).toBeGreaterThan(9 * 1024 * 1024);
    await page.goto(`/mandate/${mandate}`);
    const heading =
      (await page.getByRole('heading', { name: /^Mandat \d{5}$/ }).textContent()) ?? '';
    expect(fetched).toEqual([]);

    const transferred = page.waitForEvent('requestfinished', (request) =>
      request.url().endsWith(letter),
    );
    await letterButton(page).dblclick();
    await transferred;
    expect(await duration(() => drawn(page, 1))).toBeLessThan(FIRST_PAGE_MS);
    await expect(preview(page)).toHaveAccessibleName('Kündigungsschreiben');
    const details = `${heading}, eingegangen am ${TODAY.split('-').reverse().join('.')}`;
    await expect(preview(page).getByText(details, { exact: true })).toBeVisible();
    await expect(
      preview(page).getByText(
        `Kündigungsschreiben, ${details}, Seite 1 von 20. ` +
          'Der Text eingescannter Schreiben kann nicht vorgelesen werden.',
      ),
    ).toBeAttached();
    for (const number of [2, 20]) {
      expect(await duration(() => goToPage(page, number))).toBeLessThan(PAGE_CHANGE_MS);
    }
    await expect(preview(page).getByRole('alert')).toHaveCount(0);

    // Turned for reading only: the file stays as it is, and so does the next opening.
    await goToPage(page, 1);
    const upright = await proportion(page);
    expect(upright).toBeLessThan(1);
    await press(page, 'Drehen');
    await expect.poll(() => proportion(page)).toBeCloseTo(1 / upright, 1);
    const file = await savedFile(page, () => press(page, 'Herunterladen'));
    expect(file.name).toBe(`Kuendigung-${heading.replace('Mandat ', '')}-${TODAY}.pdf`);
    expect(file.content.equals(scan)).toBe(true);
    // One access for viewing and saving, also with a double click (SC-005).
    expect(fetched).toHaveLength(1);
    expect(saved).toHaveLength(1);
    await press(page, 'Schließen');
    await expect(letterButton(page)).toBeFocused();
    await letterButton(page).click();
    await expect(sheet(page, 1)).toBeVisible();
    expect(await proportion(page)).toBeCloseTo(upright, 2);
    expect(fetched).toHaveLength(2);
    await press(page, 'Schließen');
    expect(breaches).toEqual([]);
  });

  test('Szenarien 1 und 7: Bild ansehen, drucken und ohne Vorschau herunterladen', async () => {
    const { page, letter, fetched, breaches } = other;
    await openLetter(other);
    await expect(sheet(page, 1)).toBeVisible();
    await expect(preview(page).getByRole('textbox', { name: 'Seite' })).toHaveCount(0);
    const [size, ...more] = pageSizes(await printedFile(page));
    expect(more).toEqual([]);
    expect(size?.[0]).toBeCloseTo(595.3, -0.5);
    expect(size?.[1]).toBeCloseTo(841.9, -0.5);
    await press(page, 'Schließen');

    const reads = fetched.length;
    const file = await savedFile(page, () => page.getByRole('button', { name: DOWNLOAD }).click());
    await expect(preview(page)).toHaveCount(0);
    expect(fetched).toHaveLength(reads + 1);
    expect(file.name).toMatch(/^Kuendigung-\d{5}-.*\.jpg$/);
    expect(file.content.equals(await (await page.request.get(letter)).body())).toBe(true);
    expect(breaches).toEqual([]);
  });

  test('Breiten und Barrieren (SC-007)', async () => {
    const { page } = other;
    await openLetter(other);
    await expect(sheet(page, 1)).toBeVisible();
    expect(await appearanceProblems(page, 'Vorschau Kündigungsschreiben')).toEqual([]);
    await press(page, 'Schließen');
  });

  test('Szenario 2: Links, Formular und Skript bleiben wirkungslos (FR-020, FR-021, SC-004)', async () => {
    const { page, mandate, breaches } = other;
    const messages: string[] = [];
    page.on('dialog', (dialog) => {
      messages.push(dialog.message());
      void dialog.dismiss();
    });
    await openInstead(other, HEALTHY_PDFS['Links, Formular und Skript'] ?? Buffer.of());
    await expect(sheet(page, 1)).toBeVisible();
    const area = preview(page).getByRole('region', { name: 'Seiten' });
    await expect(area.locator('a, input, textarea, iframe, object, embed')).toHaveCount(0);
    // The words of the file are only in its image.
    await expect(area.getByText('Text unter dem Bild')).toHaveCount(0);
    for (const y of [50, 200, 400]) {
      await area.click({ position: { x: 200, y } });
    }
    await expect(sheet(page, 1)).toBeVisible();
    expect(new URL(page.url()).pathname).toBe(`/mandate/${mandate}`);
    expect(page.context().pages()).toHaveLength(1);
    expect(messages).toEqual([]);
    expect(breaches).toEqual([]);
  });

  test('riesige und aufwendige Seite: VERA bleibt bedienbar (FR-023, SC-004)', async () => {
    const { page, breaches } = other;
    await page.addInitScript(() => {
      new PerformanceObserver((list) => {
        const { dataset } = document.documentElement;
        const pauses = list.getEntries().map((entry) => entry.duration);
        dataset.pause = String(Math.max(Number(dataset.pause ?? 0), ...pauses));
      }).observe({ entryTypes: ['longtask'] });
    });
    for (const file of [hugePagePdf(), curvesPdf()]) {
      await openInstead(other, file);
      const turn = preview(page).getByRole('button', { name: 'Drehen' });
      await expect(turn).toBeVisible({ timeout: 15_000 });
      await turn.click();
      await press(page, 'Schließen');
      await expect(preview(page)).toHaveCount(0);
      await expect(letterButton(page)).toBeFocused();
      const pause = await page.evaluate(() => document.documentElement.dataset.pause);
      expect(Number(pause ?? 0)).toBeLessThan(PAUSE_MS);
    }
    expect(breaches).toEqual([]);
  });

  test('Szenario 3: unvollständige Seite und unlesbare Datei (FR-030)', async () => {
    const { page } = other;
    await openInstead(other, partlyDefectivePdf());
    await expect(sheet(page, 1)).toBeVisible();
    await goToPage(page, 2);
    const affected = preview(page).getByRole('group', { name: 'Seite 2 von 4' });
    await expect(affected.getByText(INCOMPLETE)).toBeVisible();
    await expect(
      preview(page).getByRole('group', { name: 'Seite 1 von 4' }).getByText(INCOMPLETE),
    ).toHaveCount(0);
    await savedFile(page, () => affected.getByRole('button', { name: 'Herunterladen' }).click());

    const unreadable = Buffer.from('%PDF-1.7\nkein Aufbau');
    await openInstead(other, unreadable);
    await expect(preview(page).getByRole('alert')).toHaveText(
      'Die Datei lässt sich nicht anzeigen. Bitte herunterladen.',
    );
    const file = await savedFile(page, () => press(page, 'Herunterladen'));
    expect(file.content.equals(unreadable)).toBe(true);
    await page.unrouteAll();
  });

  test('Szenario 5: ohne Eintrag im Protokoll keine Anzeige, danach neuer Versuch (FR-025)', async () => {
    const { page, letter } = other;
    await page.route(`**${letter}`, (route) =>
      route.fulfill({
        status: 503,
        contentType: 'application/problem+json',
        body: JSON.stringify({ status: 503, code: 'UNAVAILABLE' }),
      }),
    );
    await openLetter(other);
    await expect(preview(page).getByRole('alert')).toContainText(
      'Das Schreiben konnte nicht geladen werden. Bitte später erneut versuchen.',
    );
    await expect(preview(page).locator('canvas')).toHaveCount(0);
    await page.unrouteAll();
    await press(page, 'Erneut versuchen');
    await expect(sheet(page, 1)).toBeVisible();
    await press(page, 'Schließen');
  });

  test('Szenario 4: fremde und geratene Schreiben werden gleich abgewiesen (SC-008)', async () => {
    const answers = await other.page.evaluate(
      (paths) =>
        Promise.all(
          paths.map(async (path) => {
            const answer = await fetch(path);
            const body = await answer.text();
            return `${String(answer.status)} ${body.replace(/"(correlationId|instance)":"[^"]*",?/g, '')}`;
          }),
        ),
      [owner.letter, owner.letter.replace(owner.mandate, 'A'.repeat(22))],
    );
    expect(answers[0]).toMatch(/^404 /);
    expect(answers[1]).toBe(answers[0]);
  });

  test('in einem anderen Fenster ersetzt und entfernt: Geladenes bleibt, danach der neue Stand', async () => {
    const { page, mandate } = owner;
    await openLetter(owner);
    await expect(sheet(page, 1)).toBeVisible();
    const second = await page.context().newPage();
    await second.goto(`/mandate/${mandate}`);
    await second.getByRole('button', { name: 'Kündigungsschreiben ersetzen' }).click();
    await choose(second, 'Kündigungsschreiben', 'application/pdf', textPdf(2));
    await second.getByRole('button', { name: 'Schreiben speichern' }).click();
    await expect(second.getByRole('alertdialog')).toHaveCount(0);

    await goToPage(page, 20);
    await press(page, 'Schließen');
    await letterButton(page).click();
    await expect(sheet(page, 1)).toBeVisible();
    expect(await pageCount(page)).toBe(2);
    await press(page, 'Schließen');

    await second.getByRole('button', { name: 'Kündigungsschreiben entfernen' }).click();
    await second.getByRole('button', { name: 'Schreiben entfernen', exact: true }).click();
    await expect(second.getByText('Schreiben nicht hinterlegt')).toBeVisible();
    await letterButton(page).click();
    await expect(preview(page).getByRole('alert')).toContainText(
      'Dieses Schreiben ist nicht mehr hinterlegt.',
    );
    await second.close();
  });
});
