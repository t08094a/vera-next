/**
 * Opens the preview of a document (032 FR-005, FR-013, FR-025, FR-026, FR-031; research R11).
 *
 * The fetch starts in the click, not in an effect: every fetch stands in the log as a reading access,
 * and an effect would run twice in development. After closing nothing of the file is left.
 */
import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react';
import { flushSync } from 'react-dom';
import { DocumentPreview } from './DocumentPreview';
import { PreviewError, openPreviewDocument, type PreviewDocument } from './previewDocument';
import type { PreviewFile, PreviewRequest, PreviewState } from './previewRequest';

/** An opening from the click to closing. */
interface Opening {
  /** Ends it, also while it is loading. */
  readonly controller: AbortController;
  /** The open document. */
  document?: PreviewDocument;
}

/** What the dialog shows. */
interface Shown {
  /** What the person wants to see. */
  readonly request: PreviewRequest;
  /** How far it is. */
  readonly state: PreviewState;
}

/** The preview of a place in VERA. */
export interface DocumentPreviewControl {
  /** Opens the preview; call it in the click. Does nothing while it is already open. */
  readonly open: (request: PreviewRequest) => void;
  /**
   * Fetches the file first and opens the preview only with it, for a place that shows a failed fetch
   * itself, for example at its fields (032 US5). Rejects with the reason of a failed fetch; after the
   * page is left nothing opens or rejects any more. Does nothing while a preview is open or fetched.
   */
  readonly openLoaded: (request: PreviewRequest) => Promise<void>;
  /** The dialog; to be rendered beside the button. */
  readonly dialog: ReactNode;
}

/**
 * Offers a preview.
 *
 * @returns the way to open it and its dialog
 */
export function useDocumentPreview(): DocumentPreviewControl {
  const opening = useRef<Opening>(undefined);
  const [shown, setShown] = useState<Shown>();

  const close = useCallback(() => {
    drop(opening.current);
    opening.current = undefined;
    setShown(undefined);
  }, []);

  useEffect(() => {
    /** Removes the dialog before the browser keeps the page for „Zurück“ (FR-026). */
    function onPageHide(): void {
      flushSync(close);
    }
    window.addEventListener('pagehide', onPageHide);
    return () => {
      window.removeEventListener('pagehide', onPageHide);
      drop(opening.current);
      opening.current = undefined;
    };
  }, [close]);

  /**
   * Shows the dialog, then fetches and opens the file.
   *
   * @param request what to show
   * @param own the opening
   */
  function start(request: PreviewRequest, own: Opening): void {
    opening.current = own;
    setShown({ request, state: { status: 'LOADING' } });
    void load(request, own).then((state) => {
      if (state !== undefined) {
        setShown({ request, state });
      }
    });
  }

  /**
   * Fetches the file and only then shows the dialog.
   *
   * @param request what to show
   * @throws {unknown} the reason of a failed fetch, unless the page was left meanwhile
   */
  async function startLoaded(request: PreviewRequest): Promise<void> {
    const own = newOpening();
    const { signal } = own.controller;
    opening.current = own;
    let file: PreviewFile;
    try {
      file = await request.load();
    } catch (error: unknown) {
      if (isClosed(signal)) {
        return;
      }
      opening.current = undefined;
      throw error;
    }
    if (!isClosed(signal)) {
      /**
       * Hands over the fetched file, so that opening does not fetch it again.
       *
       * @returns the file
       */
      const loaded = (): Promise<PreviewFile> => Promise.resolve(file);
      start({ ...request, load: loaded }, own);
    }
  }

  return {
    /** @inheritdoc */
    open: (request) => {
      if (opening.current === undefined) {
        start(request, newOpening());
      }
    },
    /** @inheritdoc */
    openLoaded: async (request) => {
      if (opening.current === undefined) {
        await startLoaded(request);
      }
    },
    dialog: shown !== undefined && (
      <DocumentPreview
        request={shown.request}
        state={shown.state}
        onClose={close}
        onRetry={() => {
          start(shown.request, newOpening());
        }}
        onProblem={() => {
          if (shown.state.status === 'READY') {
            shown.state.document.close();
            setShown({
              request: shown.request,
              state: { status: 'UNSUPPORTED', file: shown.state.file, problem: 'FILE' },
            });
          }
        }}
      />
    ),
  };
}

/**
 * Begins an opening; nothing is fetched yet.
 *
 * @returns the opening
 */
function newOpening(): Opening {
  return { controller: new AbortController() };
}

/**
 * Fetches the file and opens it.
 *
 * @param request what to show
 * @param opening receives the document, so that closing reaches it
 * @returns the next state, or nothing if the preview was closed meanwhile
 */
async function load(request: PreviewRequest, opening: Opening): Promise<PreviewState | undefined> {
  const { signal } = opening.controller;
  let file: PreviewFile;
  try {
    file = await request.load();
  } catch (error: unknown) {
    return signal.aborted
      ? undefined
      : { status: 'FAILED', message: request.describeProblem(error) };
  }
  if (signal.aborted) {
    return undefined;
  }
  try {
    const document = await openPreviewDocument(file.blob, request.origin, signal);
    if (isClosed(signal)) {
      document.close();
      return undefined;
    }
    opening.document = document;
    return { status: 'READY', file, document };
  } catch (error: unknown) {
    const problem = error instanceof PreviewError ? error.problem : 'FILE';
    return isClosed(signal) ? undefined : { status: 'UNSUPPORTED', file, problem };
  }
}

/**
 * Reads the signal again after waiting.
 *
 * @param signal the signal of the opening
 * @returns whether the preview was closed
 */
function isClosed(signal: AbortSignal): boolean {
  return signal.aborted;
}

/**
 * Frees everything of an opening.
 *
 * @param opening the opening, if there is one
 */
function drop(opening: Opening | undefined): void {
  opening?.controller.abort();
  opening?.document?.close();
}
