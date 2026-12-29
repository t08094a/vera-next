/**
 * Guard of the settings forms, which have no drafts (025 FR-014, research R11): a form with inputs
 * counts as unsaved until it was submitted and a changing request then succeeded; a refused save
 * (for example 422) keeps it unsaved. Leaving the page inside the application then asks whether to
 * discard the inputs, the logout asks too ({@link hasUnsavedChanges}), and closing the tab lets the
 * browser ask, but not when the application itself opens the login page. Uses the navigation
 * blocker of the data router when there is one.
 */
import { useContext, useEffect, useId, useRef, useState, type ReactNode } from 'react';
import { UNSAFE_DataRouterContext, useBlocker } from 'react-router';
import { isLeavingApp, REQUEST_FAILED_EVENT, REQUEST_SUCCEEDED_EVENT } from './api/client';
import { Modal } from './ui/Modal';

/** Key of inputs outside of a form. */
const PAGE = new EventTarget();

/** Guards that currently hold unsaved inputs. */
const unsaved = new Set<string>();

/**
 * Tells whether a settings form holds unsaved inputs, for the logout.
 *
 * @returns true if any guard is dirty
 */
export function hasUnsavedChanges(): boolean {
  return unsaved.size > 0;
}

/**
 * Reports a change of a form that no input made, such as moving or removing an entry with a button.
 *
 * @param button the button in the form
 */
export function reportFormChange(button: HTMLButtonElement): void {
  button.form?.dispatchEvent(new Event('input', { bubbles: true }));
}

/** Properties of {@link UnsavedChanges}. */
export interface UnsavedChangesProps {
  /** The page with its forms. */
  readonly children: ReactNode;
}

/**
 * Wraps a page with settings forms.
 *
 * @param props the properties
 * @returns the page with the guard
 */
export function UnsavedChanges(props: UnsavedChangesProps): React.JSX.Element {
  const id = useId();
  const [dirty, setDirty] = useState(false);
  const dataRouter = useContext(UNSAFE_DataRouterContext);
  const dirtyForms = useRef(new Set<EventTarget>());
  const submitted = useRef(new Set<EventTarget>());

  useEffect(() => {
    /** Counts the submitted forms as saved once their request succeeded. */
    const onSucceeded = (): void => {
      for (const form of submitted.current) {
        dirtyForms.current.delete(form);
      }
      submitted.current.clear();
      setDirty(dirtyForms.current.size > 0);
    };
    /** A refused save leaves the submitted form unsaved, also after a later success. */
    const onFailed = (): void => {
      submitted.current.clear();
    };
    window.addEventListener(REQUEST_SUCCEEDED_EVENT, onSucceeded);
    window.addEventListener(REQUEST_FAILED_EVENT, onFailed);
    return () => {
      window.removeEventListener(REQUEST_SUCCEEDED_EVENT, onSucceeded);
      window.removeEventListener(REQUEST_FAILED_EVENT, onFailed);
    };
  }, []);

  /**
   * Remembers an input of a form.
   *
   * @param target the element that changed
   */
  function changed(target: EventTarget): void {
    const form = target instanceof Element ? (target.closest('form') ?? PAGE) : PAGE;
    dirtyForms.current.add(form);
    submitted.current.delete(form);
    setDirty(true);
  }

  useEffect(() => {
    if (!dirty) {
      return undefined;
    }
    unsaved.add(id);
    /**
     * Lets the browser ask before the tab is closed.
     *
     * @param event the event
     */
    const onBeforeUnload = (event: BeforeUnloadEvent): void => {
      if (!isLeavingApp()) {
        event.preventDefault();
      }
    };
    window.addEventListener('beforeunload', onBeforeUnload);
    return () => {
      unsaved.delete(id);
      window.removeEventListener('beforeunload', onBeforeUnload);
    };
  }, [dirty, id]);

  return (
    <div
      onInput={(event) => {
        changed(event.target);
      }}
      onChange={(event) => {
        changed(event.target);
      }}
      onSubmit={(event) => {
        // Only the form submitted last waits for the answer of its request (code review 025).
        submitted.current.clear();
        submitted.current.add(event.target);
      }}
      onReset={(event) => {
        // A form that is closed without saving resets itself, so its inputs count as discarded.
        dirtyForms.current.delete(event.target);
        submitted.current.delete(event.target);
        setDirty(dirtyForms.current.size > 0);
      }}
    >
      {props.children}
      {dataRouter !== null && <LeaveBlocker isDirty={() => dirtyForms.current.size > 0} />}
    </div>
  );
}

/**
 * Asks before leaving the page with unsaved inputs. It asks for the state at the moment of leaving,
 * so a page may navigate right after its successful save (042).
 *
 * @param props the properties
 * @param props.isDirty tells whether inputs are unsaved
 * @returns the question, or nothing
 */
function LeaveBlocker({ isDirty }: { readonly isDirty: () => boolean }): React.JSX.Element | null {
  const blocker = useBlocker(
    ({ currentLocation, nextLocation }) =>
      isDirty() && currentLocation.pathname !== nextLocation.pathname,
  );
  if (blocker.state !== 'blocked') {
    return null;
  }
  return <DiscardQuestion onDiscard={blocker.proceed} onBack={blocker.reset} />;
}

/** Properties of {@link DiscardQuestion}. */
export interface DiscardQuestionProps {
  /** Discards the inputs and continues. */
  readonly onDiscard: () => void;
  /** Goes back to the form. */
  readonly onBack: () => void;
}

/**
 * The question whether to discard unsaved inputs; „Zurück zum Formular“ has the focus.
 *
 * @param props the properties
 * @returns the dialog
 */
export function DiscardQuestion(props: DiscardQuestionProps): React.JSX.Element {
  const back = useRef<HTMLButtonElement>(null);

  return (
    <Modal role="alertdialog" title="Änderungen verwerfen?" initialFocus={back}>
      <p>Ihre Änderungen in diesem Formular sind nicht gespeichert und gehen verloren.</p>
      <div className="dialog-actions">
        <button type="button" className="danger" onClick={props.onDiscard}>
          Verwerfen
        </button>{' '}
        <button ref={back} type="button" onClick={props.onBack}>
          Zurück zum Formular
        </button>
      </div>
    </Modal>
  );
}
