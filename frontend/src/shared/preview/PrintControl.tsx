/**
 * „Drucken“ in the preview with progress, cancelling and the reasons why VERA does not print (032
 * FR-011, FR-012, FR-030, FR-032; contracts/ui.md „Drucken“ and „Meldungen“).
 */
import { useEffect, useRef, useState } from 'react';
import type { PreviewDocument, PreviewOrigin } from './previewDocument';
import { PrintError, printDocument, type PrintProblem } from './printDocument';

/** Reasons why VERA does not print; without anything from the file (FR-027). */
const PROBLEMS: Readonly<Record<PrintProblem, string>> = {
  INCOMPLETE:
    'Mindestens eine Seite lässt sich nicht vollständig darstellen. Bitte die Datei herunterladen und dort drucken.',
  NO_PRINTING:
    'Dieser Browser kann hier nicht drucken. Bitte die Datei herunterladen und dort drucken.',
};

/** Properties of {@link PrintControl}. */
export interface PrintControlProps {
  /** The open document. */
  readonly file: PreviewDocument;
  /** Whether VERA made it. */
  readonly origin: PreviewOrigin;
  /** Receives that a page cannot be drawn. */
  readonly onProblem: () => void;
}

/**
 * The button with its progress; printing ends when it disappears.
 *
 * @param props the properties
 * @returns the controls, to be placed inside the toolbar
 */
export function PrintControl(props: PrintControlProps): React.JSX.Element {
  const { file, origin, onProblem } = props;
  const printing = useRef<AbortController>(undefined);
  const button = useRef<HTMLButtonElement>(null);
  /** The page that is being prepared. */
  const [page, setPage] = useState<number>();
  const [problem, setProblem] = useState<PrintProblem>();
  const busy = page !== undefined;

  useEffect(
    () => () => {
      printing.current?.abort();
    },
    [],
  );

  // „Abbrechen“ disappears with its focus; without one the keys would no longer reach the dialog.
  useEffect(() => {
    if (!busy && printing.current !== undefined && document.activeElement === document.body) {
      button.current?.focus();
    }
  }, [busy]);

  /** Prints the document, or says why not. */
  async function print(): Promise<void> {
    // Removes the pages of the last time, if the browser did not tell its end.
    printing.current?.abort();
    const own = new AbortController();
    printing.current = own;
    setProblem(undefined);
    setPage(1);
    try {
      await printDocument(file, { origin, onProgress: setPage, signal: own.signal });
    } catch (error: unknown) {
      if (own.signal.aborted) {
        return;
      }
      if (error instanceof PrintError) {
        setProblem(error.problem);
      } else {
        onProblem();
      }
    }
    if (!own.signal.aborted) {
      setPage(undefined);
    }
  }

  return (
    <div className="preview-controls">
      <button
        ref={button}
        type="button"
        aria-disabled={busy}
        onClick={() => {
          if (!busy) {
            void print();
          }
        }}
      >
        Drucken
      </button>
      <span aria-live="polite">
        {busy &&
          `Seite ${String(page)} von ${String(file.pageCount)} wird für den Druck vorbereitet …`}
      </span>
      {busy && (
        <button
          type="button"
          onClick={() => {
            printing.current?.abort();
            setPage(undefined);
          }}
        >
          Abbrechen
        </button>
      )}
      {problem !== undefined && (
        <p role="alert" className="field-error">
          {PROBLEMS[problem]}
        </p>
      )}
    </div>
  );
}
