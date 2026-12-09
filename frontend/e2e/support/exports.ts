/**
 * Creating exports in end-to-end tests (005): only one export runs in the instance (FR-015), so a
 * test that meets the running export of another test waits and tries again.
 */
import { expect, type Page } from '@playwright/test';

/** Message of the page while another export runs (contracts/ui.md). */
const RUNNING = 'Es wird bereits ein Export erzeugt.';

/**
 * Clicks „Export erzeugen“ until the export is accepted and returns the shown password.
 *
 * @param page the page „Export“ after a renewed login
 * @returns the password without spaces
 */
export async function createExport(page: Page): Promise<string> {
  for (let attempt = 0; attempt < 30; attempt++) {
    await page.getByRole('button', { name: 'Export erzeugen' }).click();
    const notice = page.getByRole('alert');
    const running = page.getByRole('status').filter({ hasText: RUNNING });
    await expect(notice.or(running)).toBeVisible();
    if (await notice.isVisible()) {
      const text = (await page.locator('[role="alert"] code').textContent()) ?? '';
      return text.replaceAll(' ', '');
    }
    await page.waitForTimeout(2000);
  }
  throw new Error('export not accepted');
}
