/**
 * Tests of the form beside the mandate (031 FR-020, FR-024, research R6, R7).
 */
import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useEffect, useRef, useState } from 'react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { setScreenWidth } from '../../test/screenWidth';
import { Modal } from './Modal';
import { LockedArea, PageLockProvider } from './PageLock';
import { SidePanel } from './SidePanel';

/**
 * Content that takes the focus itself, like the offer of a draft.
 *
 * @returns the content
 */
function Offer(): React.JSX.Element {
  const button = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    button.current?.focus();
  }, []);
  return (
    <button ref={button} type="button">
      Entwurf fortsetzen
    </button>
  );
}

/**
 * A mandate with a form that a button opens.
 *
 * @param props the properties
 * @param props.offer whether the form begins with an offer
 * @param props.question whether a question stands above the form
 * @returns the page
 */
function Page(props: { readonly offer?: boolean; readonly question?: boolean }): React.JSX.Element {
  const [open, setOpen] = useState(false);
  return (
    <PageLockProvider>
      <main data-testid="seite">
        <LockedArea>
          <h1>Mandat</h1>
          <button
            type="button"
            onClick={() => {
              setOpen(true);
            }}
          >
            Position hinzufügen
          </button>
        </LockedArea>
        {open && (
          <SidePanel title="Neue Position">
            {props.offer === true && <Offer />}
            <label>
              Titel
              <input />
            </label>
            <button
              type="button"
              onClick={() => {
                setOpen(false);
              }}
            >
              Abbrechen
            </button>
          </SidePanel>
        )}
        <p>Ende des Mandats</p>
      </main>
      {props.question === true && (
        <Modal title="Wirklich abmelden?" role="alertdialog">
          <button type="button">Bleiben</button>
        </Modal>
      )}
    </PageLockProvider>
  );
}

/**
 * The button that opens the form.
 *
 * @returns the button
 */
function trigger(): HTMLElement {
  return screen.getByRole('button', { name: 'Position hinzufügen' });
}

/** Opens the form. */
async function openForm(): Promise<void> {
  await userEvent.click(trigger());
}

/**
 * Changes the width of the screen while the page is shown.
 *
 * @param rem the width
 */
function resize(rem: number): void {
  act(() => {
    setScreenWidth(rem);
  });
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe('SidePanel', () => {
  it('steht an seiner Stelle im Dokument und beginnt mit der Überschrift', async () => {
    render(<Page />);
    await openForm();

    const panel = screen.getByRole('dialog', { name: 'Neue Position' });
    expect(panel.closest('main')).not.toBeNull();
    expect(panel.closest('fieldset')).toBeNull();
    expect(screen.getByRole('heading', { name: 'Neue Position' })).toHaveFocus();
  });

  it('lässt einem Angebot im Formular den ersten Fokus', async () => {
    render(<Page offer />);
    await openForm();

    expect(screen.getByRole('button', { name: 'Entwurf fortsetzen' })).toHaveFocus();
  });

  it('ist nur modal, wenn es die ganze Fläche füllt; Eingaben und Fokus bleiben', async () => {
    render(<Page />);
    await openForm();
    const panel = screen.getByRole('dialog');
    expect(panel).not.toHaveAttribute('aria-modal');
    const field = screen.getByLabelText('Titel');
    await userEvent.type(field, 'Traktor');

    resize(63.9);
    expect(panel).toHaveAttribute('aria-modal', 'true');
    expect(screen.getByLabelText('Titel')).toBe(field);
    expect(field).toHaveFocus();

    resize(64);
    expect(panel).not.toHaveAttribute('aria-modal');
    expect(field).toHaveValue('Traktor');
    expect(field).toHaveFocus();
  });

  it('sperrt die Seite und gibt danach den Fokus an den Auslöser zurück, ohne zu scrollen', async () => {
    render(<Page />);
    const opener = trigger();
    await openForm();
    expect(opener).toBeDisabled();
    const focus = vi.spyOn(opener, 'focus');

    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(opener).toBeEnabled();
    expect(opener).toHaveFocus();
    expect(focus).toHaveBeenCalledWith({ preventScroll: true });
  });

  it('hält die Lage des Auslösers beim Öffnen und Schließen', async () => {
    const scroll = vi.spyOn(window, 'scrollBy').mockImplementation(() => undefined);
    render(<Page />);
    const opener = trigger();
    vi.spyOn(opener, 'getBoundingClientRect').mockImplementation(
      () => new DOMRect(0, screen.queryByRole('dialog') === null ? 300 : 420, 100, 40),
    );

    await openForm();
    expect(scroll).toHaveBeenCalledExactlyOnceWith(0, 120);

    scroll.mockClear();
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));
    expect(scroll).toHaveBeenCalledExactlyOnceWith(0, -120);
  });

  it('hält beim Schließen die gelesene Stelle, wenn der Auslöser weit weg ist', async () => {
    const scroll = vi.spyOn(window, 'scrollBy').mockImplementation(() => undefined);
    render(<Page />);
    await openForm();
    const text = screen.getByText('Ende des Mandats');
    vi.spyOn(trigger(), 'getBoundingClientRect').mockReturnValue(new DOMRect(0, -900, 100, 40));
    vi.spyOn(text, 'getBoundingClientRect').mockImplementation(
      () => new DOMRect(0, screen.queryByRole('dialog') === null ? 250 : 400, 500, 24),
    );
    // The text stands in a section with an edge and room around it, 21 pixels in all.
    const section = screen.getByRole('main');
    vi.spyOn(section, 'getBoundingClientRect').mockReturnValue(new DOMRect(0, -500, 500, 2000));
    vi.spyOn(document, 'elementFromPoint').mockImplementation((x) => (x < 21 ? section : text));

    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));

    expect(scroll).toHaveBeenCalledExactlyOnceWith(0, -150);
  });

  it('holt den Fokus zurück, wenn es die Seite verdeckt', async () => {
    render(<Page />);
    await openForm();
    const title = screen.getByRole('heading', { name: 'Mandat' });
    title.tabIndex = -1;
    act(() => {
      title.focus();
    });
    expect(title).toHaveFocus();

    resize(40);
    expect(screen.getByRole('heading', { name: 'Neue Position' })).toHaveFocus();

    act(() => {
      title.focus();
    });
    expect(screen.getByRole('heading', { name: 'Neue Position' })).toHaveFocus();
  });

  it('ist unter einer Rückfrage gesperrt, danach gilt wieder sein Zustand', async () => {
    const { rerender } = render(<Page />);
    await openForm();
    await userEvent.type(screen.getByLabelText('Titel'), 'Traktor');
    const panel = screen.getByRole('dialog', { name: 'Neue Position' });

    rerender(<Page question />);
    expect(panel.closest('[inert]')).not.toBeNull();
    expect(screen.getByRole('alertdialog').closest('[inert]')).toBeNull();

    rerender(<Page />);
    expect(panel.closest('[inert]')).toBeNull();
    expect(screen.getByLabelText('Titel')).toHaveFocus();
    expect(screen.getByLabelText('Titel')).toHaveValue('Traktor');
    expect(trigger()).toBeDisabled();
  });

  it('lässt auch schmal den Fokus auf der Rückfrage darüber', async () => {
    setScreenWidth(40);
    const { rerender } = render(<Page />);
    await openForm();
    rerender(<Page question />);

    const stay = screen.getByRole('button', { name: 'Bleiben' });
    act(() => {
      stay.focus();
    });
    expect(stay).toHaveFocus();
  });
});
