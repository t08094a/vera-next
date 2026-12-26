/**
 * Tests of the window for questions and short dialogs (031 FR-011, FR-024, FR-026, research R5).
 */
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useRef, useState } from 'react';
import { describe, expect, it, vi } from 'vitest';
import { Modal } from './Modal';

/** Properties of {@link Page}. */
interface PageProps {
  /** Whether the first dialog is open. */
  readonly first?: boolean;
  /** Whether a second dialog is open, elsewhere on the page. */
  readonly second?: boolean;
  /** Whether the first dialog names the element for the first focus. */
  readonly ownFocus?: boolean;
  /** Whether a notice was added to the page meanwhile. */
  readonly added?: boolean;
}

/**
 * The header of the page with the warning before the end of the session and the second dialog.
 *
 * @param props the properties
 * @param props.second whether the second dialog is open
 * @returns the header
 */
function Header({ second }: { readonly second: boolean }): React.JSX.Element {
  return (
    <header data-testid="kopf">
      <button type="button">Abmelden</button>
      <div data-testid="warnung" data-above-dialogs="">
        <button type="button">Sitzung verlängern</button>
      </div>
      {second && (
        <Modal title="Wirklich abmelden?" role="alertdialog">
          <button type="button">Bleiben</button>
        </Modal>
      )}
    </header>
  );
}

/**
 * A page with a header and a section that holds a dialog.
 *
 * @param props the properties
 * @returns the page
 */
function Page(props: PageProps): React.JSX.Element {
  const cancel = useRef<HTMLButtonElement>(null);
  return (
    <>
      <Header second={props.second === true} />
      <main data-testid="inhalt">
        <h1 data-testid="titel">Mandat</h1>
        <section data-testid="abschnitt">
          <button type="button">Ausschließen</button>
          {props.first === true && (
            <Modal
              title="Ausschluss"
              {...(props.ownFocus === true ? { initialFocus: cancel } : {})}
            >
              <label htmlFor="tag">Tag</label>
              <input id="tag" />
              <button ref={cancel} type="button">
                Abbrechen
              </button>
            </Modal>
          )}
          {props.added === true && <p data-testid="neu">Neue Meldung</p>}
        </section>
      </main>
    </>
  );
}

/**
 * Names the locked elements of the page.
 *
 * @returns the test ids or names, in document order
 */
function locked(): string[] {
  return [...document.querySelectorAll<HTMLElement>('[inert]')].map(
    (element) => element.dataset.testid ?? element.textContent,
  );
}

describe('Modal', () => {
  it('ist ein Dialog mit dem Titel als Namen', () => {
    render(<Page first second />);

    expect(screen.getByRole('dialog', { name: 'Ausschluss' })).toHaveAttribute(
      'aria-modal',
      'true',
    );
    expect(screen.getByRole('alertdialog', { name: 'Wirklich abmelden?' })).toBeVisible();
  });

  it('sperrt alles daneben, nur nicht die Warnung vor dem Sitzungsende', () => {
    render(<Page first />);

    expect(locked()).toEqual(['Abmelden', 'titel', 'Ausschließen']);
    expect(screen.getByTestId('warnung').closest('[inert]')).toBeNull();
    expect(screen.getByRole('dialog').closest('[inert]')).toBeNull();
  });

  it('sperrt auch, was während des Dialogs hinzukommt', async () => {
    const { rerender } = render(<Page first />);

    rerender(<Page first added />);

    await waitFor(() => {
      expect(screen.getByTestId('neu')).toHaveAttribute('inert');
    });
  });

  it('gibt die Seite frei, wenn der Dialog ohne Schaltfläche verschwindet (FR-024)', () => {
    const { rerender } = render(<Page first />);
    expect(locked()).not.toEqual([]);

    rerender(<Page />);

    expect(locked()).toEqual([]);
  });

  it('gibt die Seite frei, wenn die ganze Seite verschwindet', () => {
    const outside = document.createElement('div');
    document.body.append(outside);
    const { unmount } = render(<Page first />);
    expect(outside).toHaveAttribute('inert');

    unmount();

    expect(outside).not.toHaveAttribute('inert');
    outside.remove();
  });

  it('lässt eine fremde Sperre bestehen', () => {
    const outside = document.createElement('div');
    outside.setAttribute('inert', '');
    document.body.append(outside);
    const { unmount } = render(<Page first />);

    unmount();

    expect(outside).toHaveAttribute('inert');
    outside.remove();
  });

  it('sperrt bei zwei Dialogen auch den unteren und gibt ihn danach wieder frei', () => {
    const { rerender } = render(<Page first />);

    rerender(<Page first second />);
    expect(screen.getByRole('alertdialog').closest('[inert]')).toBeNull();
    expect(screen.getByTestId('inhalt')).toHaveAttribute('inert');

    rerender(<Page first />);
    expect(screen.getByRole('dialog').closest('[inert]')).toBeNull();
    expect(locked()).toEqual(['Abmelden', 'titel', 'Ausschließen']);
  });

  it('hält die Sperre, wenn der untere Dialog zuerst verschwindet', () => {
    const { rerender } = render(<Page first />);
    rerender(<Page first second />);

    rerender(<Page second />);

    expect(screen.getByTestId('inhalt')).toHaveAttribute('inert');
    expect(screen.getByRole('alertdialog').closest('[inert]')).toBeNull();
  });

  it('setzt den ersten Fokus auf die Überschrift, wenn der Dialog keinen nennt', () => {
    render(<Page first />);

    expect(screen.getByRole('heading', { name: 'Ausschluss' })).toHaveFocus();
  });

  it('setzt den ersten Fokus auf das genannte Element', () => {
    render(<Page first ownFocus />);

    expect(screen.getByRole('button', { name: 'Abbrechen' })).toHaveFocus();
  });

  it('zeigt beim Öffnen den Anfang, auch wenn der Fokus weiter unten steht', () => {
    // A browser scrolls to the element with the focus.
    const focus = vi.spyOn(HTMLElement.prototype, 'focus').mockImplementation(() => {
      screen.getByRole('dialog').scrollTop = 300;
    });

    render(<Page first ownFocus />);

    expect(focus).toHaveBeenCalledWith({ preventScroll: true });
    expect(screen.getByRole('dialog').scrollTop).toBe(0);
  });

  it('holt den Fokus zurück, wenn er auf die Seite dahinter gerät', () => {
    render(<Page first />);
    screen.getByRole('textbox', { name: 'Tag' }).focus();

    screen.getByRole('button', { name: 'Ausschließen' }).focus();

    expect(screen.getByRole('textbox', { name: 'Tag' })).toHaveFocus();
  });

  it('lässt den Fokus auf der Warnung vor dem Sitzungsende', () => {
    render(<Page first />);

    screen.getByRole('button', { name: 'Sitzung verlängern' }).focus();

    expect(screen.getByRole('button', { name: 'Sitzung verlängern' })).toHaveFocus();
  });

  it('lässt den Fokus bei zwei Dialogen im oberen', () => {
    const { rerender } = render(<Page first />);
    rerender(<Page first second />);
    screen.getByRole('button', { name: 'Bleiben' }).focus();

    screen.getByRole('textbox', { name: 'Tag' }).focus();

    expect(screen.getByRole('button', { name: 'Bleiben' })).toHaveFocus();
  });

  it('bleibt bei einem Klick daneben offen und behält den Fokus', async () => {
    const onKeyDown = vi.fn();
    render(
      <Modal title="Ausschluss" onKeyDown={onKeyDown}>
        <button type="button">Abbrechen</button>
      </Modal>,
    );
    const backdrop = screen.getByRole('dialog').parentElement;
    expect(backdrop).not.toBeNull();

    await userEvent.click(backdrop ?? document.body);

    expect(screen.getByRole('heading', { name: 'Ausschluss' })).toHaveFocus();
    fireEvent.keyDown(screen.getByRole('heading', { name: 'Ausschluss' }), { key: 'Escape' });
    expect(onKeyDown).toHaveBeenCalledOnce();
  });

  it('behält den Fokus auch bei einem Klick auf den Text des Dialogs', async () => {
    render(
      <Modal title="Ausschluss">
        <p>Folgen</p>
      </Modal>,
    );

    await userEvent.click(screen.getByText('Folgen'));

    expect(screen.getByRole('dialog').contains(document.activeElement)).toBe(true);
  });

  it('gibt nach dem Schließen die Seite frei und den Fokus dem Auslöser zurück', async () => {
    /**
     * A button with its dialog.
     *
     * @returns both
     */
    function Opening(): React.JSX.Element {
      const [open, setOpen] = useState(false);
      return (
        <section>
          <h2>Kündigung</h2>
          <button
            type="button"
            onClick={() => {
              setOpen(true);
            }}
          >
            Kündigen
          </button>
          {open && (
            <Modal title="Kündigung erfassen">
              <button
                type="button"
                onClick={() => {
                  setOpen(false);
                }}
              >
                Abbrechen
              </button>
            </Modal>
          )}
        </section>
      );
    }
    render(<Opening />);
    const lockedAtFocus: boolean[] = [];
    const trigger = screen.getByRole('button', { name: 'Kündigen' });

    await userEvent.click(trigger);
    trigger.addEventListener('focus', () => {
      lockedAtFocus.push(trigger.closest('[inert]') !== null);
    });
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));

    expect(trigger).toHaveFocus();
    expect(lockedAtFocus).toEqual([false]);
  });

  it.each([
    ['die auslösende Schaltfläche endgültig wirkt', false],
    ['keine Schaltfläche den Fokus hatte (Safari)', true],
  ])('gibt den Fokus dem unteren Dialog zurück, wenn %s', async (_reason, blurred) => {
    /**
     * A dialog whose final action opens a second one elsewhere on the page.
     *
     * @returns both
     */
    function Two(): React.JSX.Element {
      const [second, setSecond] = useState(false);
      return (
        <>
          <section>
            <h2>Beitrag</h2>
            {second && (
              <Modal title="Zweite Frage">
                <button
                  type="button"
                  onClick={() => {
                    setSecond(false);
                  }}
                >
                  Zurück
                </button>
              </Modal>
            )}
          </section>
          <Modal title="Ausschluss">
            <button
              type="button"
              className="danger"
              onClick={(event) => {
                if (blurred) {
                  event.currentTarget.blur();
                }
                setSecond(true);
              }}
            >
              Endgültig ausschließen
            </button>
          </Modal>
        </>
      );
    }
    render(<Two />);

    await userEvent.click(screen.getByRole('button', { name: 'Endgültig ausschließen' }));
    expect(screen.getByRole('heading', { name: 'Zweite Frage' })).toHaveFocus();
    await userEvent.click(screen.getByRole('button', { name: 'Zurück' }));

    expect(screen.getByRole('heading', { name: 'Ausschluss' })).toHaveFocus();
  });

  it('steht an seiner Stelle im Dokument, damit der Ausdruck gleich bleibt (FR-017)', () => {
    render(<Page first />);

    expect(screen.getByTestId('abschnitt').contains(screen.getByRole('dialog'))).toBe(true);
  });

  describe('große Ausführung (032 FR-003)', () => {
    it('nimmt mehr Fläche ein, sperrt aber genauso', () => {
      const { container } = render(
        <>
          <button type="button">Daneben</button>
          <Modal title="Versicherungsschein" size="large">
            <button type="button">Schließen</button>
          </Modal>
        </>,
      );

      expect(screen.getByRole('dialog', { name: 'Versicherungsschein' })).toHaveClass(
        'modal',
        'modal-large',
      );
      expect(container.querySelector('.modal-backdrop')).toHaveClass('modal-backdrop-large');
      expect(locked()).toEqual(['Daneben']);
      expect(screen.getByRole('heading', { name: 'Versicherungsschein' })).toHaveFocus();
    });

    it('bleibt bei einem Klick daneben offen', async () => {
      render(
        <Modal title="Versicherungsschein" size="large">
          <button type="button">Schließen</button>
        </Modal>,
      );

      await userEvent.click(screen.getByRole('dialog').parentElement ?? document.body);

      expect(screen.getByRole('heading', { name: 'Versicherungsschein' })).toHaveFocus();
    });

    it('ist nur auf Wunsch groß', () => {
      const { container } = render(<Page first />);

      expect(container.querySelector('.modal-large, .modal-backdrop-large')).toBeNull();
    });
  });
});
