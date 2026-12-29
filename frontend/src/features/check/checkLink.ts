/**
 * Check data of an opened link (047 FR-007, FR-019; research R7).
 *
 * The data stands behind `#`, so the browser never sends it. It is taken into memory and removed
 * from the address at once; it waits there during the login and is used exactly once. It is never
 * written to the storage of the browser.
 */
import { useSyncExternalStore } from 'react';

/** The page that checks certificates. */
export const CHECK_PAGE = '/pruefung';

/** Text behind `#` that waits for the check page. */
let pending: string | undefined;

/** Told after every change. */
const listeners = new Set<() => void>();

/**
 * Changes the waiting text.
 *
 * @param text the text, or `undefined`
 */
function setPending(text: string | undefined): void {
  pending = text;
  for (const listener of listeners) {
    listener();
  }
}

/** Takes the check data over from the address and removes it there. */
function capture(): void {
  const { pathname, search, hash } = window.location;
  if (pathname !== CHECK_PAGE || hash.length <= 1) {
    return;
  }
  setPending(hash.slice(1));
  window.history.replaceState(window.history.state, '', pathname + search);
}

/**
 * Takes check data over now and whenever a link is opened in the same tab. Must run before the
 * router reads the address.
 *
 * @returns a function that stops watching
 */
export function watchCheckLink(): () => void {
  capture();
  window.addEventListener('hashchange', capture);
  return () => {
    window.removeEventListener('hashchange', capture);
  };
}

/**
 * Hands the waiting check data out once.
 *
 * @returns the text behind `#`, or `undefined` if nothing waits
 */
export function takePendingCheck(): string | undefined {
  const text = pending;
  if (text !== undefined) {
    setPending(undefined);
  }
  return text;
}

/**
 * Tells whether a check waits, without using it.
 *
 * @returns true until the check page takes it
 */
export function hasPendingCheck(): boolean {
  return pending !== undefined;
}

/**
 * Registers for changes.
 *
 * @param listener called after every change
 * @returns a function that ends the registration
 */
function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

/**
 * Like {@link hasPendingCheck}, for components.
 *
 * @returns whether a check waits
 */
export function usePendingCheck(): boolean {
  return useSyncExternalStore(subscribe, hasPendingCheck);
}
