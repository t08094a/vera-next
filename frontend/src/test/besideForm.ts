/**
 * Checks of a page with a form beside it (031 FR-020).
 */
import { screen } from '@testing-library/react';

/** A disabled area locks buttons and fields only; everything else needs its own mark. */
const LOCKED =
  'fieldset:disabled :is(button, input, select, textarea), :disabled, [aria-disabled="true"]';

/**
 * Lists what the keyboard or the mouse can still operate outside the open form.
 *
 * @returns the names of the elements, in document order
 */
export function usableOutsideForm(): string[] {
  const form = screen.getByRole('dialog');
  const elements = document.querySelectorAll<HTMLElement>(
    'a[href], button, input, select, textarea, summary, [tabindex="0"]',
  );
  return [...elements]
    .filter((element) => !form.contains(element))
    .filter((element) => !element.matches(LOCKED))
    .map((element) => element.getAttribute('aria-label') ?? element.textContent);
}
