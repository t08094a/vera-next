/**
 * Warning two minutes before the session ends (025 FR-013, research R6, contracts/ui.md): by
 * inactivity with „Sitzung verlängern“, before the hard end after 8 hours without, and then all open
 * mandate forms save their drafts at once. Screen readers hear the remaining time at the start and
 * at 60 and 10 seconds only.
 */
import { useEffect, useId, useRef, useState } from 'react';
import { navigation } from '../shared/api/client';
import { requestDraftFlush } from '../features/drafts/useDraft';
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
  const titleId = useId();
  const [remaining, setRemaining] = useState<{ seconds: number; hard: boolean } | undefined>();
  const [dismissedHard, setDismissedHard] = useState(false);
  const [announced, setAnnounced] = useState('');
  const flushed = useRef(false);
  const button = useRef<HTMLButtonElement>(null);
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

  useEffect(() => {
    if (shown) {
      button.current?.focus();
    }
  }, [shown, remaining?.hard]);

  if (!shown) {
    return null;
  }
  return (
    <div className="dialog-backdrop">
      <div role="alertdialog" aria-labelledby={titleId} className="dialog session-warning">
        <h2 id={titleId}>Sitzung endet bald</h2>
        <p aria-hidden="true">{text(remaining.seconds, remaining.hard)}</p>
        <p aria-live="assertive" className="visually-hidden">
          {announced}
        </p>
        {remaining.hard ? (
          <button
            ref={button}
            type="button"
            onClick={() => {
              setDismissedHard(true);
            }}
          >
            Verstanden
          </button>
        ) : (
          <button
            ref={button}
            type="button"
            onClick={() => {
              void extendSession().then(() => {
                setRemaining(undefined);
              });
            }}
          >
            Sitzung verlängern
          </button>
        )}
      </div>
    </div>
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
