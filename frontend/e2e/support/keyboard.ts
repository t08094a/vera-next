/**
 * Steps with the keyboard for end-to-end tests (031 FR-013, US4 scenario 3).
 */
import type { Page } from '@playwright/test';

/** Name of the stop behind the last element, where the focus leaves the page. */
export const OUTSIDE = '(außerhalb der Seite)';

/**
 * Goes through the page with the keyboard and checks each stop: a visible outline, and not hidden
 * behind something that stays while the page scrolls (WCAG 2.4.7, 2.4.11). Behind the last element
 * the focus leaves the page once; this stop has the name `OUTSIDE`.
 *
 * @param page the page
 * @param key `Tab` or `Shift+Tab`
 * @param stops the number of stops
 * @returns the problems, and the names of the stops
 */
export async function walk(
  page: Page,
  key: string,
  stops: number,
): Promise<{ readonly problems: string[]; readonly names: string[] }> {
  const problems: string[] = [];
  const names: string[] = [];
  for (let stop = 0; stop < stops; stop += 1) {
    await page.keyboard.press(key);
    const { name, outline, shown, outside } = await page.evaluate(async () => {
      // The warning before the end of the session makes room in the next frame.
      await new Promise((resolve) => {
        requestAnimationFrame(() => requestAnimationFrame(resolve));
      });
      const element = document.activeElement ?? document.body;
      const { left, top, width, height } = element.getBoundingClientRect();
      const style = getComputedStyle(element);
      const shown = [0.1, 0.5, 0.9].some((x) =>
        [0.1, 0.5, 0.9].some((y) => {
          const hit = document.elementFromPoint(left + width * x, top + height * y);
          return hit !== null && (element.contains(hit) || hit.contains(element));
        }),
      );
      const label = (element as HTMLInputElement).labels?.[0]?.textContent;
      return {
        name: element.getAttribute('aria-label') ?? label ?? element.textContent,
        outline: `${style.outlineStyle} ${style.outlineWidth}`,
        shown,
        outside: element === document.body,
      };
    });
    if (outside) {
      names.push(OUTSIDE);
      continue;
    }
    names.push(name);
    if (outline !== 'solid 3px') {
      problems.push(`${name}: Fokus nicht sichtbar (${outline})`);
    }
    if (!shown) {
      problems.push(`${name}: Fokus verdeckt`);
    }
  }
  return { problems, names };
}
