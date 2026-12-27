/**
 * Window for questions and short dialogs above the darkened page (031 FR-011, research R5).
 *
 * While it is open, everything beside it is `inert`: no mouse, keyboard or screen reader reaches the
 * page behind. Only the warning before the end of the session, marked with `data-above-dialogs`,
 * stays usable. This prevents mistakes only; the server alone checks rights and inputs (FR-024). A
 * browser without `inert` ignores the attribute, and the dialog stays usable (FR-026).
 *
 * The dialog stays at its place in the document, so the print is unchanged (FR-017). The keys belong
 * to the dialogs as before (001 FR-072).
 */
import {
  useEffect,
  useId,
  useLayoutEffect,
  useRef,
  type KeyboardEventHandler,
  type ReactNode,
  type RefObject,
} from 'react';
import { useReturnFocus } from './useReturnFocus';

/** Marks an element that stays usable above every dialog. */
const ABOVE = '[data-above-dialogs]';

/** The open windows in the order of opening; the last one is the upper one. */
const windows: HTMLElement[] = [];

/** Elements locked by the upper window. */
let locked = new Set<Element>();

/** Locks what is added to the page while a window is open; without a browser there is none. */
let additions: MutationObserver | undefined;

/** Properties of {@link Modal}. */
export interface ModalProps {
  /** Title, shown as the heading; also the name for screen readers. */
  readonly title: string;
  /** `alertdialog` for a question that needs an answer; without it a dialog with fields. */
  readonly role?: 'dialog' | 'alertdialog';
  /**
   * `large` for a document: almost the whole screen, on a narrow one all of it (032 FR-003). The document
   * scrolls in an area of its own, so that the controls stay visible.
   */
  readonly size?: 'large';
  /**
   * Element for the first focus; without it the heading gets it, where the Enter key does nothing. An
   * own effect with `focus()` would scroll the title out of sight.
   */
  readonly initialFocus?: RefObject<HTMLElement | null>;
  /** Handles the keys inside the window, for example Escape. */
  readonly onKeyDown?: KeyboardEventHandler<HTMLDivElement>;
  /** Content below the title. */
  readonly children: ReactNode;
}

/**
 * A window above the page; it is open as long as it is rendered.
 *
 * @param props the properties
 * @returns the window with the darkened page behind
 */
export function Modal(props: ModalProps): React.JSX.Element {
  const { title, role = 'dialog', size, initialFocus, onKeyDown, children } = props;
  const titleId = useId();
  const backdrop = useRef<HTMLDivElement>(null);
  const box = useRef<HTMLDivElement>(null);
  const heading = useRef<HTMLHeadingElement>(null);

  // A layout effect, so its cleanup ends the lock before the focus returns to the page.
  useLayoutEffect(() => {
    const element = backdrop.current;
    return element === null ? undefined : openWindow(element);
  }, []);

  useReturnFocus(backdrop);

  useEffect(() => {
    const target = initialFocus?.current ?? heading.current;
    // The beginning with the title and the mandate stays visible, even if the focus is further down.
    target?.focus({ preventScroll: true });
    if (box.current !== null) {
      box.current.scrollTop = 0;
    }
  }, [initialFocus]);

  useEffect(() => {
    let last: HTMLElement | null = null;
    /**
     * Brings the focus back if it gets onto the page behind the upper window.
     *
     * @param event the focus event
     */
    function onFocusIn(event: FocusEvent): void {
      const element = backdrop.current;
      const { target } = event;
      if (element === null || element !== windows.at(-1) || !(target instanceof HTMLElement)) {
        return;
      }
      if (element.contains(target)) {
        last = target;
      } else if (target.closest(ABOVE) === null) {
        last?.focus();
        if (!element.contains(document.activeElement)) {
          heading.current?.focus();
        }
      }
    }
    document.addEventListener('focusin', onFocusIn);
    return () => {
      document.removeEventListener('focusin', onFocusIn);
    };
  }, []);

  return (
    <div
      ref={backdrop}
      role="presentation"
      className={size === 'large' ? 'modal-backdrop modal-backdrop-large' : 'modal-backdrop'}
      onMouseDown={(event) => {
        // A click beside the window does nothing, not even take away the focus.
        if (event.target === event.currentTarget) {
          event.preventDefault();
        }
      }}
    >
      <div
        ref={box}
        role={role}
        aria-modal="true"
        aria-labelledby={titleId}
        // A click on a text keeps the focus inside, so the keys still work.
        tabIndex={-1}
        className={size === 'large' ? 'dialog modal modal-large' : 'dialog modal'}
        onKeyDown={onKeyDown}
      >
        <h2 ref={heading} id={titleId} tabIndex={-1}>
          {title}
        </h2>
        {children}
      </div>
    </div>
  );
}

/**
 * Tells whether a question or dialog is open. A form that opens by itself must wait then: it would
 * lock the page together with the window.
 *
 * @returns whether a window is open
 */
export function isWindowOpen(): boolean {
  return windows.length > 0;
}

/**
 * Registers an open window and locks the page behind it.
 *
 * @param element the window
 * @returns the function that ends its lock
 */
function openWindow(element: HTMLElement): () => void {
  windows.push(element);
  updateLock();
  if (additions === undefined) {
    additions = new MutationObserver(updateLock);
    additions.observe(document.body, { childList: true, subtree: true });
  }
  return () => {
    windows.splice(windows.indexOf(element), 1);
    updateLock();
    if (windows.length === 0) {
      additions?.disconnect();
      additions = undefined;
    }
  };
}

/** Locks exactly what lies beside the upper window; a lock set by someone else stays. */
function updateLock(): void {
  const upper = windows.at(-1);
  const wanted = new Set(upper === undefined ? [] : elementsBeside(upper));
  for (const element of locked) {
    if (!wanted.has(element)) {
      element.removeAttribute('inert');
    }
  }
  const next = new Set<Element>();
  for (const element of wanted) {
    if (locked.has(element) || !element.hasAttribute('inert')) {
      element.setAttribute('inert', '');
      next.add(element);
    }
  }
  locked = next;
}

/**
 * Lists the elements beside a window, up to the body.
 *
 * @param element the window
 * @returns the elements to lock
 */
function elementsBeside(element: Element): Element[] {
  const parent = element.parentElement;
  if (parent === null || element === document.body) {
    return [];
  }
  const siblings = [...parent.children].filter((sibling) => sibling !== element);
  return [...siblings.flatMap(lockable), ...elementsBeside(parent)];
}

/**
 * Leaves out what stays usable above dialogs.
 *
 * @param element an element beside a window
 * @returns the element, or its parts if something in it stays usable
 */
function lockable(element: Element): Element[] {
  if (element.matches(ABOVE)) {
    return [];
  }
  return element.querySelector(ABOVE) === null
    ? [element]
    : [...element.children].flatMap(lockable);
}
