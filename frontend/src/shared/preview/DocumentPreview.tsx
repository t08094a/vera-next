/**
 * The dialog with the preview of a document (032 FR-003, FR-004, FR-010 to FR-012, FR-030 to FR-034;
 * contracts/ui.md). It only shows; fetching and closing are up to `useDocumentPreview`.
 */
import { useEffect, useRef, useState, useSyncExternalStore } from 'react';
import { Modal } from '../ui/Modal';
import { saveFile } from '../ui/saveFile';
import type { PreviewDocument } from './previewDocument';
import { PreviewPages } from './PreviewPages';
import type { PreviewRequest, PreviewState } from './previewRequest';
import { PreviewToolbar } from './PreviewToolbar';
import { PrintControl } from './PrintControl';
import { PREVIEW_PROBLEMS } from './problemTexts';
import { goTo, initialView, withLayout, zoomText, zoomTo, type ViewState } from './viewState';

/** From here on all pages stand below each other; the same limit as `wide` in app.css (FR-009). */
const WIDE = '(min-width: 64rem)';

/** Properties of {@link DocumentPreview}. */
export interface DocumentPreviewProps {
  /** What is shown. */
  readonly request: PreviewRequest;
  /** How far it is. */
  readonly state: PreviewState;
  /** Fetches the file again after a failure. */
  readonly onRetry: () => void;
  /** Closes the preview. */
  readonly onClose: () => void;
  /** Receives that a page cannot be drawn. */
  readonly onProblem: () => void;
}

/**
 * The preview above the page.
 *
 * @param props the properties
 * @returns the dialog
 */
export function DocumentPreview(props: DocumentPreviewProps): React.JSX.Element {
  const { request, state, onRetry, onClose, onProblem } = props;
  const wide = useSyncExternalStore(onWideChange, isWide);
  const [chosen, setView] = useState<ViewState>(() => initialView('SCROLL'));
  const view = withLayout(chosen, wide ? 'SCROLL' : 'SINGLE');
  const [news, setNews] = useState<string>();
  const closeButton = useFocusAfterChange(state.status);
  const file = state.status === 'READY' || state.status === 'UNSUPPORTED' ? state.file : undefined;

  /** Saves the loaded file without fetching it again (FR-013), or as the place wants it (036). */
  function download(): void {
    if (request.own !== undefined) {
      request.own.onDownload();
    } else if (file !== undefined) {
      saveFile(file.blob, file.fileName);
    }
  }

  /**
   * Shows another page or size and has it read out (FR-032).
   *
   * @param next the new view
   * @param pageCount number of pages
   */
  function show(next: ViewState, pageCount: number): void {
    setView(next);
    if (next.page !== view.page) {
      setNews(pageText(next.page, pageCount));
    } else if (next.zoom !== view.zoom) {
      setNews(zoomText(next.zoom));
    }
  }

  return (
    <Modal
      title={request.title}
      size="large"
      onKeyDown={(event) => {
        if (event.key === 'Escape') {
          event.preventDefault();
          event.stopPropagation();
          onClose();
        }
      }}
    >
      {request.details.length > 0 && (
        <p className="preview-details">{request.details.join(', ')}</p>
      )}
      <div role="group" aria-label="Vorschau bedienen" className="preview-toolbar">
        {state.status === 'READY' && (
          <PreviewToolbar
            view={view}
            pageCount={state.document.pageCount}
            onView={(next) => {
              show(next, state.document.pageCount);
            }}
          />
        )}
        {state.status === 'READY' && request.own === undefined && (
          <PrintControl file={state.document} origin={request.origin} onProblem={onProblem} />
        )}
        <div className="preview-controls">
          {state.status === 'READY' && request.own !== undefined && (
            <button type="button" onClick={request.own.onPrint}>
              Drucken …
            </button>
          )}
          {file !== undefined && (
            <button type="button" onClick={download}>
              {request.own === undefined ? 'Herunterladen' : 'Herunterladen …'}
            </button>
          )}
          <button ref={closeButton} type="button" onClick={onClose}>
            Schließen
          </button>
        </div>
      </div>
      <p role="status" className={state.status === 'LOADING' ? undefined : 'visually-hidden'}>
        {statusText(state, news)}
      </p>
      {state.status === 'FAILED' && (
        <div role="alert">
          <p>{state.message}</p>
          <button type="button" onClick={onRetry}>
            Erneut versuchen
          </button>
        </div>
      )}
      {state.status === 'UNSUPPORTED' && <p role="alert">{PREVIEW_PROBLEMS[state.problem]}</p>}
      {state.status === 'READY' && (
        <PreviewPages
          file={state.document}
          view={view}
          {...describing(request, state.document)}
          onPage={(page) => {
            show(goTo(view, page, state.document.pageCount), state.document.pageCount);
          }}
          onZoom={(zoom) => {
            show(zoomTo(view, zoom), state.document.pageCount);
          }}
          onProblem={onProblem}
          onDownload={download}
        />
      )}
    </Modal>
  );
}

/**
 * Keeps the keyboard inside the dialog when the focused element disappears with a state, for example
 * „Erneut versuchen“.
 *
 * @param status the state
 * @returns the reference for the element that then gets the focus
 */
function useFocusAfterChange(status: string): React.RefObject<HTMLButtonElement | null> {
  const target = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    if (document.activeElement === null || document.activeElement === document.body) {
      target.current?.focus();
    }
  }, [status]);
  return target;
}

/**
 * Names what is read out.
 *
 * @param state the state
 * @param news the last change of page or zoom
 * @returns the text
 */
function statusText(state: PreviewState, news: string | undefined): string {
  switch (state.status) {
    case 'LOADING':
      return 'Wird geladen …';
    case 'READY':
      return news ?? pageText(1, state.document.pageCount);
    default:
      return '';
  }
}

/**
 * Names a page.
 *
 * @param page its number
 * @param pageCount number of pages
 * @returns for example `Seite 3 von 12`
 */
function pageText(page: number, pageCount: number): string {
  return `Seite ${String(page)} von ${String(pageCount)}`;
}

/**
 * Describes the pages from what VERA knows, if the file has no text or it may not be read (FR-021,
 * FR-033).
 *
 * @param request what is shown
 * @param file the open file
 * @returns the description, for pictures with an own one and for files from someone else only
 */
function describing(
  request: PreviewRequest,
  file: PreviewDocument,
): { describePage?: (page: number) => string } {
  const { description } = request;
  if (description !== undefined) {
    return {
      /** @inheritdoc */
      describePage: () => description,
    };
  }
  if (request.origin === 'VERA') {
    return {};
  }
  const name = [request.title, ...request.details].join(', ');
  return {
    /** @inheritdoc */
    describePage: (page) =>
      `${name}, ${pageText(page, file.pageCount)}. ` +
      'Der Text eingescannter Schreiben kann nicht vorgelesen werden.',
  };
}

/**
 * Tells whether the screen is wide.
 *
 * @returns true from 64rem
 */
function isWide(): boolean {
  return window.matchMedia(WIDE).matches;
}

/**
 * Listens for a change between wide and narrow, for example when a phone is turned.
 *
 * @param listener the listener
 * @returns the function that ends it
 */
function onWideChange(listener: () => void): () => void {
  const query = window.matchMedia(WIDE);
  query.addEventListener('change', listener);
  return () => {
    query.removeEventListener('change', listener);
  };
}
