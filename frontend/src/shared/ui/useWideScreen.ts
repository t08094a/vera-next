/**
 * Whether a form fits beside the mandate (031 FR-020): the breakpoint `wide` of styles/app.css.
 */
import { useSyncExternalStore } from 'react';

/** In rem like the breakpoint, so a larger font size of the browser counts in both (FR-023). */
const WIDE = '(min-width: 64rem)';

/**
 * Listens for changes of the width.
 *
 * @param onChange called when the answer may have changed
 * @returns the function that stops listening
 */
function subscribe(onChange: () => void): () => void {
  const query = window.matchMedia(WIDE);
  query.addEventListener('change', onChange);
  return () => {
    query.removeEventListener('change', onChange);
  };
}

/**
 * Reads the width.
 *
 * @returns whether the screen is wide
 */
function isWide(): boolean {
  return window.matchMedia(WIDE).matches;
}

/**
 * Follows the width of the screen.
 *
 * @returns whether a form fits beside the mandate
 */
export function useWideScreen(): boolean {
  return useSyncExternalStore(subscribe, isWide);
}
