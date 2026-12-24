/**
 * Short hint after leaving a mandate form whose inputs stay as draft (025 FR-014,
 * contracts/ui.md „Verlassen und Abmelden“): five seconds, no question.
 */
import { useEffect, useState } from 'react';
import { KEPT_EVENT } from './useDraft';

/** How long the hint stays. */
export const KEPT_NOTICE_MS = 5000;

/**
 * The hint; nothing most of the time.
 *
 * @returns the hint, or nothing
 */
export function DraftKeptNotice(): React.JSX.Element | null {
  const [shown, setShown] = useState(false);

  useEffect(() => {
    let timer: number | undefined;
    /** Shows the hint for a while. */
    const onKept = (): void => {
      setShown(true);
      window.clearTimeout(timer);
      timer = window.setTimeout(() => {
        setShown(false);
      }, KEPT_NOTICE_MS);
    };
    window.addEventListener(KEPT_EVENT, onKept);
    return () => {
      window.removeEventListener(KEPT_EVENT, onKept);
      window.clearTimeout(timer);
    };
  }, []);

  return shown ? (
    <p role="status" className="notice">
      Eingaben als Entwurf gesichert.
    </p>
  ) : null;
}
