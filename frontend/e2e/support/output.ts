/** Steps in the choice of a profile for printing and saving, for end-to-end tests (036). */
import type { Locator, Page } from '@playwright/test';

/**
 * The open choice of a profile.
 *
 * @param page the page
 * @returns the dialog
 */
export function outputDialog(page: Page): Locator {
  return page.getByRole('dialog', { name: /^Versicherungsschein (drucken|als PDF)$/ });
}

/**
 * Presses „Drucken“ or „Herunterladen“ in the open choice.
 *
 * @param page the page
 * @param profile the name of the profile; without it the preselected one
 */
export async function confirmOutput(page: Page, profile?: string): Promise<void> {
  const dialog = outputDialog(page);
  if (profile !== undefined) {
    const option = dialog.getByRole('option', { name: profile });
    await dialog.getByRole('combobox').selectOption({ label: (await option.textContent()) ?? '' });
  }
  await dialog.getByRole('button', { name: /^(Drucken|Herunterladen)$/ }).click();
}

/**
 * Counts the pages of a PDF of VERA, whose structure is not compressed.
 *
 * @param file the PDF
 * @returns the number of pages
 */
export function documentPages(file: Buffer): number {
  return [...file.toString('latin1').matchAll(/\/Type\s*\/Page\b(?!s)/g)].length;
}
