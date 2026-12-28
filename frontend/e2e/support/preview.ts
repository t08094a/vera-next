/**
 * Steps in the open preview for end-to-end tests (032 quickstart.md), the same for every kind of
 * document.
 */
import { readFile } from 'node:fs/promises';
import { expect, type Locator, type Page } from '@playwright/test';

/**
 * The open preview.
 *
 * @param page the page
 * @returns the dialog
 */
export function preview(page: Page): Locator {
  return page
    .getByRole('dialog')
    .filter({ has: page.getByRole('group', { name: 'Vorschau bedienen' }) });
}

/**
 * A page of the document with its drawn image.
 *
 * @param page the page
 * @param number the number of the page
 * @returns the image
 */
export function sheet(page: Page, number: number): Locator {
  return preview(page)
    .getByRole('group', { name: new RegExp(`^Seite ${String(number)} von `) })
    .locator('canvas');
}

/**
 * Presses a button of the preview.
 *
 * @param page the page
 * @param name its name
 */
export async function press(page: Page, name: string): Promise<void> {
  await preview(page).getByRole('button', { name, exact: true }).click();
}

/**
 * Measures how long something takes.
 *
 * @param step what is done
 * @returns the milliseconds
 */
export async function duration(step: () => Promise<void>): Promise<number> {
  const start = performance.now();
  await step();
  return performance.now() - start;
}

/**
 * Waits until a page of the document is drawn and in sight. The page itself looks at every frame, since
 * `expect` looks again only after up to a second and would round measured times up (SC-002).
 *
 * @param page the page
 * @param number the number of the page
 */
export async function drawn(page: Page, number: number): Promise<void> {
  await page.evaluate(async (wanted) => {
    const start = performance.now();
    /**
     * Looks for the image.
     *
     * @returns whether it is in sight
     */
    const inSight = (): boolean => {
      const image = document.querySelector(`[data-page="${String(wanted)}"] canvas`);
      const box = image?.getBoundingClientRect();
      return box !== undefined && box.bottom > 0 && box.top < window.innerHeight;
    };
    while (!inSight()) {
      if (performance.now() - start > 15_000) {
        throw new Error(`Seite ${String(wanted)} erscheint nicht.`);
      }
      await new Promise(requestAnimationFrame);
    }
  }, number);
}

/**
 * The number of pages that the preview names.
 *
 * @param page the page
 * @returns the number
 */
export async function pageCount(page: Page): Promise<number> {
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
export async function goToPage(page: Page, number: number): Promise<void> {
  const field = preview(page).getByRole('textbox', { name: 'Seite' });
  await field.fill(String(number));
  await field.press('Enter');
  await drawn(page, number);
}

/**
 * Saves a file as the person would.
 *
 * @param page the page
 * @param step what starts it
 * @returns its name and content
 */
export async function savedFile(
  page: Page,
  step: () => Promise<void>,
): Promise<{ name: string; content: Buffer }> {
  const [download] = await Promise.all([page.waitForEvent('download'), step()]);
  return { name: download.suggestedFilename(), content: await readFile(await download.path()) };
}

/**
 * Presses „Drucken“ in the preview and returns what the browser would print at that moment.
 *
 * @param page the page with the open preview
 * @returns the PDF
 */
export function printedFile(page: Page): Promise<Buffer> {
  return printedBy(page, () => press(page, 'Drucken'));
}

/**
 * Starts printing and returns what the browser would print at that moment. There is no print dialog
 * in the test, so the call is only noted; making the PDF then ends the printing for the page.
 *
 * @param page the page
 * @param step what starts it
 * @returns the PDF
 */
export async function printedBy(page: Page, step: () => Promise<void>): Promise<Buffer> {
  await page.evaluate(() => {
    /** Notes the call in place of the print dialog. */
    window.print = () => {
      document.documentElement.dataset.printed = 'true';
    };
  });
  await step();
  await expect(page.locator('html[data-printed]')).toHaveCount(1, { timeout: 60_000 });
  const printed = await page.pdf({ preferCSSPageSize: true });
  await page.evaluate(() => {
    delete document.documentElement.dataset.printed;
  });
  return printed;
}

/**
 * Reads the sizes of the pages from a PDF of the browser, whose structure is not compressed.
 *
 * @param file the PDF
 * @returns width and height of each page in points
 */
export function pageSizes(file: Buffer): [number, number][] {
  return [...file.toString('latin1').matchAll(/\/MediaBox \[0 0 ([\d.]+) ([\d.]+)\]/g)].map(
    ([, width, height]) => [Number(width), Number(height)],
  );
}
