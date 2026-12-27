/**
 * A page behind a dialog, to test that the dialog locks it (031 FR-011).
 */
import { render, screen, type RenderResult } from '@testing-library/react';
import { expect } from 'vitest';

/**
 * Renders a dialog with a page behind it.
 *
 * @param dialog the dialog
 * @returns the result of rendering
 */
export function renderAbovePage(dialog: React.JSX.Element): RenderResult {
  return render(
    <>
      <main>
        <button type="button">Schaltfläche der Seite</button>
      </main>
      {dialog}
    </>,
  );
}

/**
 * Expects that neither mouse nor keyboard nor screen reader reaches the page, but the dialog.
 *
 * @param dialog the dialog
 */
export function expectPageLocked(dialog: HTMLElement): void {
  expect(screen.getByText('Schaltfläche der Seite').closest('[inert]')).not.toBeNull();
  expect(dialog.closest('[inert]')).toBeNull();
}
