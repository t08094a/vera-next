/**
 * Opens the choice of a profile for printing or saving (036 FR-020, FR-021).
 *
 * The browser may still read the prepared pages after the dialog has closed. So the work belongs to
 * this place and not to the dialog: it ends with „Abbrechen“, the next opening or leaving the page.
 */
import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react';
import { flushSync } from 'react-dom';
import type { OutputKind } from '../settings/outputProfilesApi';
import { OutputDialog } from './OutputDialog';
import type { OutputTarget } from './produceOutput';

/** The choice of a place in VERA. */
export interface OutputControl {
  /** Opens the choice. */
  readonly open: (kind: OutputKind) => void;
  /** The dialog; to be rendered beside the button. */
  readonly dialog: ReactNode;
}

/**
 * Offers printing and saving by profile.
 *
 * @param target the version
 * @returns the way to open the choice and its dialog
 */
export function useOutput(target: OutputTarget): OutputControl {
  const work = useRef<AbortController>(undefined);
  const [kind, setKind] = useState<OutputKind>();

  const cancel = useCallback(() => {
    work.current?.abort();
    setKind(undefined);
  }, []);

  useEffect(() => {
    /** Removes dialog and pages before the browser keeps the page for „Zurück“ (032 FR-026). */
    function onPageHide(): void {
      flushSync(cancel);
    }
    window.addEventListener('pagehide', onPageHide);
    return () => {
      window.removeEventListener('pagehide', onPageHide);
      work.current?.abort();
    };
  }, [cancel]);

  /**
   * Ends the work before, whose pages may still be there, and begins a new one.
   *
   * @returns the signal of the new work
   */
  function begin(): AbortSignal {
    work.current?.abort();
    work.current = new AbortController();
    return work.current.signal;
  }

  return {
    open: setKind,
    dialog: kind !== undefined && (
      <OutputDialog
        kind={kind}
        target={target}
        begin={begin}
        onCancel={cancel}
        onDone={() => {
          setKind(undefined);
        }}
      />
    ),
  };
}
