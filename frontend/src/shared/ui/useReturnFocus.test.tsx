/**
 * Tests of the focus after closing a dialog or form (031 FR-011, research R7).
 */
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { StrictMode, useEffect, useRef, useState } from 'react';
import { describe, expect, it } from 'vitest';
import { useReturnFocus } from './useReturnFocus';

/** Properties of {@link Box}. */
interface BoxProps {
  /** Label of the button that closes the box; it gets the focus. */
  readonly label: string;
  /** Called by the button. */
  readonly onClose: () => void;
}

/**
 * A box that takes the focus like a dialog does.
 *
 * @param props the properties
 * @param props.label label of the button
 * @param props.onClose called by the button
 * @returns the box
 */
function Box({ label, onClose }: BoxProps): React.JSX.Element {
  const box = useRef<HTMLDivElement>(null);
  const button = useRef<HTMLButtonElement>(null);
  useReturnFocus(box);
  useEffect(() => {
    button.current?.focus();
  }, []);
  return (
    <div ref={box}>
      <button ref={button} type="button" onClick={onClose}>
        {label}
      </button>
    </div>
  );
}

/** Properties of {@link Page}. */
interface PageProps {
  /** Whether the opening button disappears when the box closes. */
  readonly removeTrigger?: boolean;
  /** Whether the opening button is locked when the box closes. */
  readonly lockTrigger?: boolean;
  /** Classes of the opening button. */
  readonly triggerClass?: string;
  /** Whether a second box takes the place of the first one, like a question after a date. */
  readonly twoSteps?: boolean;
  /** Whether the section around the box disappears with it. */
  readonly removeSection?: boolean;
}

/**
 * A page with a section whose button opens the box.
 *
 * @param props the properties
 * @returns the page
 */
function Page(props: PageProps): React.JSX.Element {
  const [step, setStep] = useState<'before' | 'first' | 'second' | 'after'>('before');
  const after = step === 'after';
  /** Closes the first box, or replaces it by the second one. */
  function closeFirst(): void {
    setStep(props.twoSteps === true ? 'second' : 'after');
  }
  return (
    <main>
      <h1>Mandat</h1>
      {!(after && props.removeSection === true) && (
        <section>
          <h2>Kündigung</h2>
          {!(after && props.removeTrigger === true) && (
            <button
              type="button"
              className={props.triggerClass}
              disabled={after && props.lockTrigger === true}
              onClick={() => {
                setStep('first');
              }}
            >
              Öffnen
            </button>
          )}
          <div>
            {step === 'first' && <Box key="first" label="Weiter" onClose={closeFirst} />}
            {step === 'second' && (
              <Box
                key="second"
                label="Abbrechen"
                onClose={() => {
                  setStep('after');
                }}
              />
            )}
          </div>
        </section>
      )}
      <section>
        <h2>Beitrag</h2>
        <button type="button">Andere Schaltfläche</button>
      </section>
    </main>
  );
}

/** Opens the box with the button and closes it with its own button. */
async function openAndClose(): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name: 'Öffnen' }));
  await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
}

describe('useReturnFocus', () => {
  it('gibt den Fokus dem auslösenden Element zurück', async () => {
    render(<Page />);

    await openAndClose();

    expect(screen.getByRole('button', { name: 'Öffnen' })).toHaveFocus();
  });

  it('arbeitet auch, wenn React im Entwicklungsmodus Effekte doppelt ausführt', async () => {
    render(
      <StrictMode>
        <Page />
      </StrictMode>,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Öffnen' }));
    expect(screen.getByRole('button', { name: 'Weiter' })).toHaveFocus();
    await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));

    expect(screen.getByRole('button', { name: 'Öffnen' })).toHaveFocus();
  });

  it('geht an die Überschrift des Abschnitts, wenn es das Element nicht mehr gibt', async () => {
    render(<Page removeTrigger />);

    await openAndClose();

    expect(screen.getByRole('heading', { name: 'Kündigung' })).toHaveFocus();
  });

  it('geht an die Überschrift des Abschnitts, wenn das Element gesperrt ist', async () => {
    render(<Page lockTrigger />);

    await openAndClose();

    expect(screen.getByRole('heading', { name: 'Kündigung' })).toHaveFocus();
  });

  it('geht nie an eine endgültige Aktion', async () => {
    render(<Page triggerClass="danger" />);

    await openAndClose();

    expect(screen.getByRole('heading', { name: 'Kündigung' })).toHaveFocus();
  });

  it('geht an die Überschrift, wenn beim Öffnen kein Element den Fokus hatte (Safari)', async () => {
    render(<Page />);
    // Safari does not focus a clicked button.
    screen.getByRole('button', { name: 'Öffnen' }).addEventListener('click', (event) => {
      (event.currentTarget as HTMLElement).blur();
    });

    await openAndClose();

    expect(screen.getByRole('heading', { name: 'Kündigung' })).toHaveFocus();
  });

  it('geht an die nächste bestehende Überschrift, wenn auch der Abschnitt verschwindet', async () => {
    render(<Page removeSection />);

    await openAndClose();

    expect(screen.getByRole('heading', { name: 'Mandat' })).toHaveFocus();
  });

  it('kehrt nach zwei Schritten zum ersten Auslöser zurück', async () => {
    render(<Page twoSteps />);

    await openAndClose();
    expect(screen.getByRole('button', { name: 'Abbrechen' })).toHaveFocus();
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));

    expect(screen.getByRole('button', { name: 'Öffnen' })).toHaveFocus();
  });

  it('nimmt den Fokus nicht weg, wenn er schon woanders steht', () => {
    const { rerender } = render(<Box label="Weiter" onClose={() => undefined} />);
    const other = document.createElement('button');
    document.body.append(other);
    other.focus();

    rerender(<h1>Mandat</h1>);

    expect(other).toHaveFocus();
    other.remove();
  });

  it('nimmt eine fokussierte Überschrift nicht in die Tab-Reihenfolge auf', async () => {
    render(<Page removeTrigger />);

    await openAndClose();

    expect(screen.getByRole('heading', { name: 'Kündigung' })).toHaveAttribute('tabindex', '-1');
  });
});
