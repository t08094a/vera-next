/**
 * Form beside the mandate (031 FR-020, research R6): on wide screens at the right edge, and the page
 * makes room; on narrow ones it fills the screen. Meanwhile the page is locked, see {@link PageLock}.
 *
 * It stays at its place in the document, so the print is unchanged (FR-017), and must not lie inside
 * a locked area. Changing the width changes only the arrangement: inputs and focus stay.
 */
import { useEffect, useId, useLayoutEffect, useRef, type ReactNode } from 'react';
import { usePageLock } from './PageLock';
import { useReadingPosition } from './useReadingPosition';
import { useReturnFocus } from './useReturnFocus';
import { useWideScreen } from './useWideScreen';

/** What may have the focus while a form fills the screen: it, a window above it and the warning. */
const USABLE = '.side-panel, .modal-backdrop, [data-above-dialogs]';

/** Properties of {@link SidePanel}. */
export interface SidePanelProps {
  /** Title, shown as the heading; also the name for screen readers. */
  readonly title: string;
  /** Content below the title. It may take the first focus itself, as the offer of a draft does. */
  readonly children: ReactNode;
}

/**
 * The form; it is open as long as it is rendered.
 *
 * @param props the properties
 * @param props.title the title
 * @param props.children the content
 * @returns the form
 */
export function SidePanel({ title, children }: SidePanelProps): React.JSX.Element {
  const titleId = useId();
  const panel = useRef<HTMLDivElement>(null);
  const heading = useRef<HTMLHeadingElement>(null);
  const wide = useWideScreen();
  const { lock } = usePageLock();

  useLayoutEffect(() => lock(), [lock]);
  // Before the focus returns, which must not scroll the page away from what was read.
  useReadingPosition();
  useReturnFocus(panel, { preventScroll: true });

  useEffect(() => {
    if (panel.current?.contains(document.activeElement) === false) {
      heading.current?.focus({ preventScroll: true });
    }
  }, []);

  useEffect(() => {
    if (wide) {
      return undefined;
    }
    /** Brings the focus into the form if it is on the hidden page (FR-013). */
    function keepFocus(): void {
      const active = document.activeElement;
      if (active !== null && active !== document.body && active.closest(USABLE) === null) {
        heading.current?.focus({ preventScroll: true });
      }
    }
    keepFocus();
    document.addEventListener('focusin', keepFocus);
    return () => {
      document.removeEventListener('focusin', keepFocus);
    };
  }, [wide]);

  return (
    <div
      ref={panel}
      role="dialog"
      aria-modal={wide ? undefined : true}
      aria-labelledby={titleId}
      className="dialog side-panel"
    >
      <h2 ref={heading} id={titleId} tabIndex={-1}>
        {title}
      </h2>
      {children}
    </div>
  );
}
