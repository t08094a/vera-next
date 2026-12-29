/**
 * Tests of the guard of the settings forms (025 FR-014): asks before unsaved inputs are left.
 */
import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, Link, RouterProvider } from 'react-router';
import { describe, expect, it, vi } from 'vitest';
import { navigation, REQUEST_FAILED_EVENT, REQUEST_SUCCEEDED_EVENT } from './api/client';
import { hasUnsavedChanges, UnsavedChanges } from './UnsavedChanges';

/**
 * A settings page with one field.
 *
 * @returns the page
 */
function SettingsPage(): React.JSX.Element {
  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
      }}
    >
      <label>
        Name <input name="name" />
      </label>
      <button type="submit">Speichern</button>
      <button type="reset">Abbrechen</button>
      <Link to="/anderswo">Weg</Link>
    </form>
  );
}

/**
 * Renders the guarded page in a data router.
 *
 * @returns the router
 */
function renderGuarded(): ReturnType<typeof createMemoryRouter> {
  const router = createMemoryRouter(
    [
      {
        path: '/einstellungen',
        element: (
          <UnsavedChanges>
            <SettingsPage />
          </UnsavedChanges>
        ),
      },
      { path: '/anderswo', element: <h1>Anderswo</h1> },
    ],
    { initialEntries: ['/einstellungen'] },
  );
  render(<RouterProvider router={router} />);
  return router;
}

describe('UnsavedChanges', () => {
  it('lässt ohne Eingabe ohne Rückfrage gehen', async () => {
    renderGuarded();

    await userEvent.click(screen.getByRole('link', { name: 'Weg' }));

    expect(await screen.findByRole('heading', { name: 'Anderswo' })).toBeVisible();
  });

  it('fragt nicht mehr nach einem zurückgesetzten Formular (036)', async () => {
    renderGuarded();
    await userEvent.type(screen.getByLabelText('Name'), 'Neu');

    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));

    expect(hasUnsavedChanges()).toBe(false);
  });

  it('fragt bei ungespeicherten Eingaben und bleibt bei „Zurück zum Formular“', async () => {
    const router = renderGuarded();
    await userEvent.type(screen.getByLabelText('Name'), 'Neu');
    expect(hasUnsavedChanges()).toBe(true);

    await userEvent.click(screen.getByRole('link', { name: 'Weg' }));

    const dialog = await screen.findByRole('alertdialog', { name: 'Änderungen verwerfen?' });
    expect(screen.getByRole('button', { name: 'Zurück zum Formular' })).toHaveFocus();
    expect(dialog).toBeVisible();
    // The form behind is locked, and discarding is a final action (031 FR-011, FR-012).
    expect(screen.getByLabelText('Name').closest('[inert]')).not.toBeNull();
    expect(screen.getByRole('button', { name: 'Verwerfen' })).toHaveClass('danger', {
      exact: true,
    });
    await userEvent.click(screen.getByRole('button', { name: 'Zurück zum Formular' }));
    expect(router.state.location.pathname).toBe('/einstellungen');
    expect(screen.getByLabelText('Name')).toHaveValue('Neu');

    await userEvent.click(screen.getByRole('link', { name: 'Weg' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Verwerfen' }));
    expect(await screen.findByRole('heading', { name: 'Anderswo' })).toBeVisible();
    await waitFor(() => {
      expect(hasUnsavedChanges()).toBe(false);
    });
  });

  it('gilt erst nach erfolgreicher Speicher-Antwort als gespeichert', async () => {
    renderGuarded();
    await userEvent.type(screen.getByLabelText('Name'), 'Neu');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    act(() => {
      window.dispatchEvent(new Event(REQUEST_SUCCEEDED_EVENT));
    });

    await userEvent.click(screen.getByRole('link', { name: 'Weg' }));

    expect(await screen.findByRole('heading', { name: 'Anderswo' })).toBeVisible();
  });

  it('lässt die Seite unmittelbar nach der erfolgreichen Antwort weitergehen (042)', async () => {
    const router = renderGuarded();
    await userEvent.type(screen.getByLabelText('Name'), 'Neu');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    await act(async () => {
      window.dispatchEvent(new Event(REQUEST_SUCCEEDED_EVENT));
      await router.navigate('/anderswo');
    });

    expect(await screen.findByRole('heading', { name: 'Anderswo' })).toBeVisible();
    expect(screen.queryByRole('alertdialog')).toBeNull();
  });

  it('fragt nach einem abgewiesenen Speichern weiterhin', async () => {
    renderGuarded();
    await userEvent.type(screen.getByLabelText('Name'), 'Neu');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    await userEvent.click(screen.getByRole('link', { name: 'Weg' }));

    expect(await screen.findByRole('alertdialog', { name: 'Änderungen verwerfen?' })).toBeVisible();
  });

  it('hält den Wechsel der App zur Anmeldung nicht mit der Rückfrage des Browsers auf', async () => {
    const assign = vi.fn();
    vi.stubGlobal('location', { assign, pathname: '/einstellungen' });
    renderGuarded();
    await userEvent.type(screen.getByLabelText('Name'), 'Neu');
    const before = new Event('beforeunload', { cancelable: true });
    window.dispatchEvent(before);
    expect(before.defaultPrevented).toBe(true);

    navigation.toLogin(true);
    const leaving = new Event('beforeunload', { cancelable: true });
    window.dispatchEvent(leaving);

    expect(leaving.defaultPrevented).toBe(false);
    vi.unstubAllGlobals();
  });

  it('lässt ein abgewiesenes Formular ungespeichert, auch wenn ein anderes danach gespeichert wird', async () => {
    const router = createMemoryRouter(
      [
        {
          path: '/einstellungen',
          element: (
            <UnsavedChanges>
              <form
                aria-label="A"
                onSubmit={(event) => {
                  event.preventDefault();
                }}
              >
                <label>
                  Feld A <input />
                </label>
                <button type="submit">A speichern</button>
              </form>
              <form
                aria-label="B"
                onSubmit={(event) => {
                  event.preventDefault();
                }}
              >
                <label>
                  Feld B <input />
                </label>
                <button type="submit">B speichern</button>
              </form>
              <Link to="/anderswo">Weg</Link>
            </UnsavedChanges>
          ),
        },
        { path: '/anderswo', element: <h1>Anderswo</h1> },
      ],
      { initialEntries: ['/einstellungen'] },
    );
    render(<RouterProvider router={router} />);
    await userEvent.type(screen.getByLabelText('Feld A'), 'x');
    await userEvent.click(screen.getByRole('button', { name: 'A speichern' }));
    act(() => {
      window.dispatchEvent(new Event(REQUEST_FAILED_EVENT));
    });
    await userEvent.type(screen.getByLabelText('Feld B'), 'y');
    await userEvent.click(screen.getByRole('button', { name: 'B speichern' }));
    act(() => {
      window.dispatchEvent(new Event(REQUEST_SUCCEEDED_EVENT));
    });

    await userEvent.click(screen.getByRole('link', { name: 'Weg' }));

    expect(await screen.findByRole('alertdialog', { name: 'Änderungen verwerfen?' })).toBeVisible();
  });
});
