/**
 * Controls for page, zoom and rotation of the preview (032 FR-006, FR-007, FR-014; contracts/ui.md
 * „Dialog“). A control without effect stays focusable: a disabled one would swallow the Escape key.
 */
import { useId, useState } from 'react';
import {
  ZOOM_STEPS,
  goTo,
  pageFromInput,
  rotated,
  zoomText,
  zoomTo,
  zoomedIn,
  zoomedOut,
  type ViewState,
} from './viewState';

/** Properties of {@link PreviewToolbar}. */
export interface PreviewToolbarProps {
  /** The current view. */
  readonly view: ViewState;
  /** Number of pages. */
  readonly pageCount: number;
  /** Receives the changed view. */
  readonly onView: (view: ViewState) => void;
}

/**
 * The controls of an open document.
 *
 * @param props the properties
 * @returns the controls, to be placed inside the toolbar
 */
export function PreviewToolbar(props: PreviewToolbarProps): React.JSX.Element {
  const { view, pageCount, onView } = props;
  return (
    <>
      {pageCount > 1 && <PageControls {...props} />}
      <div className="preview-controls">
        <SignButton
          sign="−"
          name="Verkleinern"
          idle={view.zoom <= ZOOM_STEPS[0]}
          onClick={() => {
            onView(zoomedOut(view));
          }}
        />
        <span className="preview-zoom">{zoomText(view.zoom)}</span>
        <SignButton
          sign="+"
          name="Vergrößern"
          idle={view.zoom >= (ZOOM_STEPS.at(-1) ?? 1)}
          onClick={() => {
            onView(zoomedIn(view));
          }}
        />
        <button
          type="button"
          onClick={() => {
            onView(zoomTo(view, 1));
          }}
        >
          Seitenbreite
        </button>
        <button
          type="button"
          onClick={() => {
            onView(rotated(view));
          }}
        >
          Drehen
        </button>
      </div>
    </>
  );
}

/**
 * The controls for the page.
 *
 * @param props the properties
 * @returns the buttons and the field
 */
function PageControls(props: PreviewToolbarProps): React.JSX.Element {
  const { view, pageCount, onView } = props;
  const id = useId();
  /** Input that has not led to a page yet; it belongs to the page at that time. */
  const [draft, setDraft] = useState<{ text: string; page: number; wrong: boolean }>();
  const current = draft?.page === view.page ? draft : undefined;
  const wrong = current?.wrong === true;

  /** Goes to the entered page, or says which ones there are. */
  function submit(): void {
    if (current === undefined) {
      return;
    }
    const page = pageFromInput(current.text, pageCount);
    if (page === undefined) {
      setDraft({ ...current, wrong: true });
    } else {
      setDraft(undefined);
      onView(goTo(view, page, pageCount));
    }
  }

  return (
    <div className="preview-controls">
      <SignButton
        sign="‹"
        name="Vorherige Seite"
        idle={view.page <= 1}
        onClick={() => {
          onView(goTo(view, view.page - 1, pageCount));
        }}
      />
      <label htmlFor={id}>Seite</label>
      <input
        id={id}
        className="preview-page-field"
        inputMode="numeric"
        autoComplete="off"
        value={current?.text ?? String(view.page)}
        aria-invalid={wrong}
        aria-describedby={wrong ? `${id}-error` : undefined}
        onChange={(event) => {
          setDraft({ text: event.target.value, page: view.page, wrong: false });
        }}
        onKeyDown={(event) => {
          if (event.key === 'Enter') {
            // The preview may stand inside a form of the page, which must not be sent.
            event.preventDefault();
            submit();
          }
        }}
      />
      <span>von {pageCount}</span>
      <SignButton
        sign="›"
        name="Nächste Seite"
        idle={view.page >= pageCount}
        onClick={() => {
          onView(goTo(view, view.page + 1, pageCount));
        }}
      />
      {wrong && (
        <span id={`${id}-error`} role="alert" className="field-error">
          Bitte eine Zahl von 1 bis {pageCount} eingeben.
        </span>
      )}
    </div>
  );
}

/** Properties of {@link SignButton}. */
interface SignButtonProps {
  /** The visible sign. */
  readonly sign: string;
  /** The name, also shown under the pointer. */
  readonly name: string;
  /** Whether it has no effect at the moment. */
  readonly idle: boolean;
  /** Its action. */
  readonly onClick: () => void;
}

/**
 * A button with a sign, so that the toolbar fits on a phone.
 *
 * @param props the properties
 * @returns the button
 */
function SignButton(props: SignButtonProps): React.JSX.Element {
  const { sign, name, idle, onClick } = props;
  return (
    <button
      type="button"
      title={name}
      aria-label={name}
      aria-disabled={idle}
      onClick={() => {
        if (!idle) {
          onClick();
        }
      }}
    >
      <span aria-hidden="true">{sign}</span>
    </button>
  );
}
