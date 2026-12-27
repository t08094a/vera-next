/**
 * Tests of the lock of the page beside an open form (031 FR-020, FR-024, research R6, data-model.md
 * „Zustand der Sperre“).
 */
import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Component, useLayoutEffect, type ReactNode } from 'react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { setScreenWidth } from '../../test/screenWidth';
import {
  LockableLink,
  LockableSummary,
  LockedArea,
  PageLockProvider,
  usePageLock,
} from './PageLock';

/**
 * A form that locks the page as long as it is shown.
 *
 * @param props the properties
 * @param props.broken whether it fails while rendering
 * @returns the form
 */
function Form({ broken = false }: { readonly broken?: boolean }): React.JSX.Element {
  const { lock } = usePageLock();
  useLayoutEffect(() => lock(), [lock]);
  if (broken) {
    throw new Error('defekt');
  }
  return <button type="button">Speichern</button>;
}

/** Shows a message instead of a form that failed. */
class Boundary extends Component<{ readonly children: ReactNode }, { readonly failed: boolean }> {
  /** Whether the form failed. */
  override state = { failed: false };

  /**
   * Remembers the failure.
   *
   * @returns the state
   */
  static getDerivedStateFromError(): { readonly failed: boolean } {
    return { failed: true };
  }

  /**
   * Shows the form or the message.
   *
   * @returns the content
   */
  override render(): ReactNode {
    return this.state.failed ? <p>Fehler</p> : this.props.children;
  }
}

/**
 * Shows whether a form hides the page.
 *
 * @returns the text
 */
function Covered(): React.JSX.Element {
  return <output>{usePageLock().covered ? 'verdeckt' : 'zu sehen'}</output>;
}

/**
 * Renders a page with a form in the middle.
 *
 * @param form the form, or nothing
 * @returns shows another form
 */
function renderPage(form?: ReactNode): (next?: ReactNode) => void {
  /**
   * The page.
   *
   * @param content the form, or nothing
   * @returns the page
   */
  const page = (content?: ReactNode): React.JSX.Element => (
    <PageLockProvider>
      <RouterProvider router={router} />
      <LockedArea>
        <h1>Mandat</h1>
        <p>Text des Mandats</p>
        <button type="button">Kündigen</button>
        <label>
          Filter
          <input />
        </label>
        <details>
          <LockableSummary>Änderungen</LockableSummary>
          <p>Einzelheiten</p>
        </details>
      </LockedArea>
      <Covered />
      {content}
    </PageLockProvider>
  );
  const router = createMemoryRouter([
    { path: '/', element: <LockableLink to="/ziel">Zum Ziel</LockableLink> },
    { path: '/ziel', element: <p>Ziel</p> },
  ]);
  const { rerender } = render(page(form));
  return (next) => {
    rerender(page(next));
  };
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe('Sperre der Seite neben einem Formular', () => {
  it('lässt ohne Formular alles bedienbar', async () => {
    renderPage();

    expect(screen.getByRole('button', { name: 'Kündigen' })).toBeEnabled();
    expect(screen.getByLabelText('Filter')).toBeEnabled();
    await userEvent.click(screen.getByText('Änderungen'));
    expect(screen.getByText('Einzelheiten')).toBeVisible();
    await userEvent.click(screen.getByRole('link', { name: 'Zum Ziel' }));
    expect(screen.getByText('Ziel')).toBeVisible();
  });

  it('ist für Screenreader keine Gruppe', () => {
    renderPage(<Form />);

    const groups = screen.getAllByRole('group').map((group) => group.localName);
    expect(document.querySelector('fieldset')).toBeInTheDocument();
    expect(groups).toEqual(['details']);
  });

  it('sperrt Schaltflächen und Felder, der Text bleibt lesbar', () => {
    renderPage(<Form />);

    expect(screen.getByRole('button', { name: 'Kündigen' })).toBeDisabled();
    expect(screen.getByLabelText('Filter')).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Speichern' })).toBeEnabled();
    expect(screen.getByRole('heading', { name: 'Mandat' })).toBeVisible();
    expect(document.querySelector('[inert]')).toBeNull();
  });

  it('zeigt einen Link ohne Ziel als gesperrt', async () => {
    const show = renderPage(<Form />);

    const link = screen.getByRole('link', { name: 'Zum Ziel' });
    expect(link).not.toHaveAttribute('href');
    expect(link).toHaveAttribute('aria-disabled', 'true');
    await userEvent.click(link);
    expect(screen.queryByText('Ziel')).not.toBeInTheDocument();

    show();
    expect(screen.getByRole('link', { name: 'Zum Ziel' })).toHaveAttribute('href', '/ziel');
  });

  it('klappt nichts auf oder zu und überspringt es mit der Tastatur', async () => {
    const show = renderPage(<Form />);

    const summary = screen.getByText('Änderungen');
    await userEvent.click(summary);
    expect(screen.getByText('Einzelheiten')).not.toBeVisible();
    expect(summary).toHaveAttribute('aria-disabled', 'true');
    expect(summary.tabIndex).toBe(-1);

    show();
    expect(summary).not.toHaveAttribute('aria-disabled');
    expect(summary).not.toHaveAttribute('tabindex');
  });

  it('endet mit dem Formular', () => {
    const show = renderPage(<Form />);
    show();

    expect(screen.getByRole('button', { name: 'Kündigen' })).toBeEnabled();
  });

  it('endet auch, wenn das Formular nach einem Fehler verschwindet (FR-024)', () => {
    vi.spyOn(console, 'error').mockImplementation(() => undefined);
    const show = renderPage(
      <Boundary>
        <Form />
      </Boundary>,
    );
    expect(screen.getByRole('button', { name: 'Kündigen' })).toBeDisabled();

    show(
      <Boundary>
        <Form broken />
      </Boundary>,
    );

    expect(screen.getByText('Fehler')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Kündigen' })).toBeEnabled();
  });

  it('weiß, ob das Formular die Seite verdeckt', () => {
    const show = renderPage(<Form />);
    expect(screen.getByRole('status')).toHaveTextContent('zu sehen');

    act(() => {
      setScreenWidth(40);
    });
    expect(screen.getByRole('status')).toHaveTextContent('verdeckt');

    show();
    expect(screen.getByRole('status')).toHaveTextContent('zu sehen');
  });
});
