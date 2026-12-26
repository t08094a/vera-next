/**
 * Warning two minutes before the session ends (025 FR-013, research R6, contracts/ui.md): by
 * inactivity with „Sitzung verlängern“, before the hard end after 8 hours without, and then all open
 * mandate forms save their drafts at once. Screen readers hear the remaining time at the start and
 * at 60 and 10 seconds only.
 */
import { useEffect, useId, useRef, useState } from 'react';
import { navigation } from '../shared/api/client';
import { requestDraftFlush } from '../features/drafts/useDraft';
import { useReturnFocus } from '../shared/ui/useReturnFocus';
import { extendSession, sessionEnd } from './SessionContext';

/** Lead time of the warning. */
export const WARNING_MS = 2 * 60 * 1000;

/** Remaining seconds at which screen readers hear the time again. */
const ANNOUNCED = new Set([60, 10]);

/** Properties of {@link SessionExpiryWarning}. */
export interface SessionExpiryWarningProps {
  /** Hard end of the session from the AuthState. */
  readonly sessionEndsAt: string | null | undefined;
}

/**
 * Formats remaining seconds as minutes and seconds.
 *
 * @param seconds the remaining seconds
 * @returns for example `1:59`
 */
export function remainingText(seconds: number): string {
  const minutes = Math.floor(seconds / 60);
  return `${String(minutes)}:${String(seconds % 60).padStart(2, '0')}`;
}

/**
 * The warning; nothing while more than two minutes remain.
 *
 * @param props the properties
 * @returns the dialog, or nothing
 */
export function SessionExpiryWarning(props: SessionExpiryWarningProps): React.JSX.Element | null {
  const { sessionEndsAt } = props;
  const [remaining, setRemaining] = useState<{ seconds: number; hard: boolean } | undefined>();
  const [dismissedHard, setDismissedHard] = useState(false);
  const [announced, setAnnounced] = useState('');
  const flushed = useRef(false);
  const shown = remaining !== undefined && !(remaining.hard && dismissedHard);

  useEffect(() => {
    /** Updates the remaining time once a second. */
    function tick(): void {
      const end = sessionEnd(sessionEndsAt);
      const left = end.at - Date.now();
      if (left > WARNING_MS) {
        setRemaining(undefined);
        return;
      }
      if (end.hard && left <= 0) {
        navigation.toLogin(true);
        return;
      }
      const seconds = Math.max(0, Math.ceil(left / 1000));
      setRemaining((current) => {
        if (current?.hard !== end.hard) {
          setAnnounced(text(seconds, end.hard));
        } else if (ANNOUNCED.has(seconds)) {
          setAnnounced(text(seconds, end.hard));
        }
        return { seconds, hard: end.hard };
      });
      if (end.hard && !flushed.current) {
        flushed.current = true;
        void requestDraftFlush();
      }
    }
    tick();
    const timer = window.setInterval(tick, 1000);
    return () => {
      window.clearInterval(timer);
    };
  }, [sessionEndsAt]);

  if (!shown) {
    return null;
  }
  return (
    <WarningBox
      seconds={remaining.seconds}
      hard={remaining.hard}
      announced={announced}
      onDismiss={() => {
        setDismissedHard(true);
      }}
      onExtend={() => {
        void extendSession().then(() => {
          setRemaining(undefined);
        });
      }}
    />
  );
}

/** Properties of {@link WarningBox}. */
interface WarningBoxProps {
  /** The remaining seconds. */
  readonly seconds: number;
  /** Whether the hard end comes. */
  readonly hard: boolean;
  /** Text for screen readers. */
  readonly announced: string;
  /** Closes the warning before the hard end. */
  readonly onDismiss: () => void;
  /** Extends the session. */
  readonly onExtend: () => void;
}

/**
 * The visible warning, above everything and usable above an open dialog. It neither darkens nor locks
 * the page (031 FR-011); afterwards the focus is where it was, and the page has not moved. If it
 * would hide the element with the focus, it makes room (031 FR-013).
 *
 * @param props the properties
 * @returns the dialog
 */
function WarningBox(props: WarningBoxProps): React.JSX.Element {
  const { seconds, hard, announced, onDismiss, onExtend } = props;
  const titleId = useId();
  const area = useRef<HTMLDivElement>(null);
  const box = useRef<HTMLDivElement>(null);
  const button = useRef<HTMLButtonElement>(null);

  useReturnFocus(area, { keepPosition: true });

  useEffect(() => {
    button.current?.focus();
  }, [hard]);

  useEffect(() => {
    /** Looks where the focus is, after the browser has scrolled to it. */
    function onFocusIn(): void {
      requestAnimationFrame(() => {
        if (area.current !== null && box.current !== null) {
          makeRoom(area.current, box.current);
        }
      });
    }
    document.addEventListener('focusin', onFocusIn);
    return () => {
      document.removeEventListener('focusin', onFocusIn);
    };
  }, []);

  return (
    <div ref={area} data-above-dialogs="" className="session-warning">
      <div ref={box} role="alertdialog" aria-labelledby={titleId} className="dialog">
        <h2 id={titleId}>Sitzung endet bald</h2>
        <p aria-hidden="true">{text(seconds, hard)}</p>
        <p aria-live="assertive" className="visually-hidden">
          {announced}
        </p>
        <button
          ref={button}
          type="button"
          className="primary"
          onClick={hard ? onDismiss : onExtend}
        >
          {hard ? 'Verstanden' : 'Sitzung verlängern'}
        </button>
      </div>
    </div>
  );
}

/**
 * Moves the warning to the other edge of the window if it hides the whole element with the focus.
 * Scrolling alone would not do, because nothing scrolls above the start of the page. It only scrolls
 * if the warning is so high that it hides the element at both edges.
 *
 * @param area the area of the warning, which the attribute `data-at-bottom` moves
 * @param box the visible warning
 */
function makeRoom(area: HTMLElement, box: HTMLElement): void {
  const focused = document.activeElement;
  if (focused === null || box.contains(focused) || !hides(box, focused)) {
    return;
  }
  const atBottom = area.toggleAttribute('data-at-bottom');
  if (hides(box, focused)) {
    focused.scrollIntoView({ block: atBottom ? 'start' : 'end' });
  }
}

/**
 * Tells whether a box lies over a whole element.
 *
 * @param box the box
 * @param element the element below
 * @returns true if nothing of the element can be seen; false for an element without a size
 */
function hides(box: Element, element: Element): boolean {
  const cover = box.getBoundingClientRect();
  const { left, top, right, bottom, width, height } = element.getBoundingClientRect();
  return (
    width > 0 &&
    height > 0 &&
    left >= cover.left &&
    right <= cover.right &&
    top >= cover.top &&
    bottom <= cover.bottom
  );
}

/**
 * The text of the warning.
 *
 * @param seconds the remaining seconds
 * @param hard whether the hard end comes
 * @returns the sentence
 */
function text(seconds: number, hard: boolean): string {
  const time = `Ihre Sitzung endet in ${remainingText(seconds)} Minuten`;
  return hard
    ? `${time} und kann nicht verlängert werden. Ihre Eingaben werden jetzt als Entwurf gesichert. Melden Sie sich danach erneut an.`
    : `${time}. Eingaben in Mandatsformularen sind als Entwurf gesichert.`;
}
