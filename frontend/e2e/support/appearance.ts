/**
 * Checks of the appearance for end-to-end tests (031 research R9): barriers (SC-002), widths (SC-003)
 * and protection (SC-006). Each check returns its problems as texts, so a test shows all of them at
 * once. The screenshots go into the report; use invented data only (FR-005).
 */
import AxeBuilder from '@axe-core/playwright';
import { test, type Page } from '@playwright/test';

/** Widths of the acceptance: phone, tablet and desktop. */
export const WIDTHS = [320, 768, 1280] as const;

/** Height of the window at each width. */
const HEIGHT = 900;

/** Rules of WCAG 2.0 to 2.2, levels A and AA. */
const WCAG = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'];

/**
 * Collects breaches of the content security policy and requests to other servers, from now on and on
 * every page. Call it before the first page is opened, and compare the list with `[]` at the end.
 *
 * @param page the page
 * @returns the breaches; the list grows while the test runs
 */
export async function watchProtection(page: Page): Promise<string[]> {
  const breaches: string[] = [];
  const own = new URL(test.info().project.use.baseURL ?? 'http://localhost').origin;
  page.on('request', (request) => {
    const { protocol, origin } = new URL(request.url());
    if (protocol.startsWith('http') && origin !== own) {
      breaches.push(`Anfrage an fremden Server: ${origin}`);
    }
  });
  await page.exposeFunction('reportBreach', (breach: string) => {
    breaches.push(breach);
  });
  await page.addInitScript(() => {
    document.addEventListener('securitypolicyviolation', (event) => {
      const report = (window as unknown as { reportBreach: (breach: string) => void }).reportBreach;
      report(
        `Verstoß gegen ${event.effectiveDirective}: ${event.blockedURI} in ${location.pathname}`,
      );
    });
  });
  return breaches;
}

/**
 * Checks the page as it is now, at every width, and shows it once in the print view, so that
 * {@link watchProtection} also sees what only the print loads. A screenshot of each width goes into
 * the report. The size of the window is restored.
 *
 * @param page the page
 * @param name name of the page or dialog in the report
 * @returns the problems, each with its width
 */
export async function appearanceProblems(page: Page, name: string): Promise<string[]> {
  const before = page.viewportSize();
  const problems: string[] = [];
  for (const width of WIDTHS) {
    await page.setViewportSize({ width, height: HEIGHT });
    await settled(page);
    const found = [...(await page.evaluate(layoutProblems)), ...(await barriers(page))];
    problems.push(...found.map((problem) => `${String(width)}: ${problem}`));
    await test.info().attach(`${name}, ${String(width)}`, {
      body: await page.screenshot({ fullPage: true }),
      contentType: 'image/png',
    });
  }
  await page.emulateMedia({ media: 'print' });
  await settled(page);
  await page.emulateMedia({ media: null });
  if (before !== null) {
    await page.setViewportSize(before);
  }
  await settled(page);
  return problems;
}

/**
 * A picture of the whole page for the report. The window grows to the height of the page for it,
 * because Chromium draws a full-page picture without the contrast mode of {@link Page.emulateMedia}.
 *
 * @param page the page
 * @returns the picture as PNG
 */
export async function wholePage(page: Page): Promise<Buffer> {
  const before = page.viewportSize();
  if (before === null) {
    return page.screenshot({ fullPage: true });
  }
  const height = await page.evaluate(() => document.documentElement.scrollHeight);
  await page.setViewportSize({ width: before.width, height: Math.max(before.height, height) });
  await settled(page);
  const picture = await page.screenshot();
  await page.setViewportSize(before);
  return picture;
}

/**
 * Waits until the page is drawn and no colour changes any more; a colour on its way would make the
 * contrast a matter of chance. In a folded part (`details`) the browser halts every change until it is
 * unfolded, so those are not waited for.
 *
 * @param page the page
 */
async function settled(page: Page): Promise<void> {
  await page.evaluate(async () => {
    for (let frame = 0; frame < 2; frame += 1) {
      await new Promise((resolve) => {
        requestAnimationFrame(resolve);
      });
    }
    const visible = document.getAnimations().filter(({ effect }) => {
      const target = effect instanceof KeyframeEffect ? effect.target : null;
      return target === null || target.checkVisibility();
    });
    await Promise.allSettled(visible.map((animation) => animation.finished));
  });
}

/**
 * Looks for barriers; this finds only a part of them, the keyboard needs its own steps.
 *
 * @param page the page
 * @returns the violated rules with the first element each
 */
async function barriers(page: Page): Promise<string[]> {
  const { violations } = await new AxeBuilder({ page }).withTags(WCAG).analyze();
  return violations.map(
    ({ id, help, nodes }) =>
      `Barriere ${id} (${help}), ${String(nodes.length)}-mal, zuerst ${String(nodes[0]?.target)}`,
  );
}

/**
 * Runs in the browser: finds sideways scrolling of the page and controls that are covered or cut off.
 * Each control is scrolled into view first, so tables may scroll in their own area. Controls behind
 * an open dialog are `inert`, and a form that fills the screen hides the page; both are left out.
 *
 * @returns the problems
 */
function layoutProblems(): string[] {
  const problems: string[] = [];
  const { scrollWidth, clientWidth } = document.documentElement;
  if (scrollWidth > clientWidth) {
    problems.push(`Seite scrollt waagrecht (${String(scrollWidth)} statt ${String(clientWidth)})`);
  }
  const [left, top] = [window.scrollX, window.scrollY];
  const areas = [...document.querySelectorAll('.table-scroll')].map((area) => ({
    area,
    left: area.scrollLeft,
    top: area.scrollTop,
  }));
  const controls = document.querySelectorAll<HTMLElement>(
    'a[href], button, input, select, textarea, summary',
  );
  const form = document.querySelector('.side-panel[aria-modal="true"]');
  for (const control of controls) {
    const behind = control.closest('[inert]') !== null || form?.contains(control) === false;
    if (behind || !control.checkVisibility()) {
      continue;
    }
    control.scrollIntoView({ block: 'center', inline: 'center' });
    const box = control.getClientRects()[0];
    // Text only for screen readers has no visible size.
    if (box === undefined || box.width < 2 || box.height < 2) {
      continue;
    }
    const middle = box.top + box.height / 2;
    const points = [box.left + 2, box.left + box.width / 2, box.right - 2];
    const reachable = points.every((x) => {
      const hit = document.elementFromPoint(x, middle);
      return hit !== null && control.contains(hit);
    });
    if (!reachable) {
      const text = (control.getAttribute('aria-label') ?? control.textContent).trim();
      problems.push(
        `Bedienelement verdeckt oder abgeschnitten: ${control.localName} „${text || control.id}“`,
      );
    }
  }
  // Back to the start, or a row half below a heading that stays counts as too small.
  for (const { area, left, top } of areas) {
    area.scrollTo(left, top);
  }
  window.scrollTo(left, top);
  return problems;
}
