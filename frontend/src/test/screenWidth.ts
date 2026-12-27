/**
 * Width of the screen in unit tests, for components that depend on it (031 FR-020). jsdom does not
 * lay out pages, so the tests name the width themselves.
 */

/** Width at the beginning of every test: a form fits beside the mandate. */
const WIDE = 80;

/** The width now, in rem. */
let current = WIDE;

/** Tells the components that the width changed. */
const changes = new EventTarget();

/**
 * Changes the width; components follow at once. Wrap it in `act` while something is rendered.
 *
 * @param rem the width in rem; without it the one at the beginning of every test
 */
export function setScreenWidth(rem = WIDE): void {
  current = rem;
  changes.dispatchEvent(new Event('change'));
}

/**
 * Replaces the media queries of jsdom; only `(min-width: …rem)` matches ever.
 *
 * @param media the query
 * @returns the answer, up to date whenever it is read
 */
export function matchMedia(media: string): MediaQueryList {
  const least = /^\(min-width: ([\d.]+)rem\)$/.exec(media)?.[1];
  return Object.defineProperties(new EventTarget(), {
    media: { value: media },
    matches: {
      /**
       * Compares with the width now.
       *
       * @returns whether the query matches
       */
      get: () => least !== undefined && current >= Number(least),
    },
    addEventListener: { value: changes.addEventListener.bind(changes) },
    removeEventListener: { value: changes.removeEventListener.bind(changes) },
  }) as MediaQueryList;
}
