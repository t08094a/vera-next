/**
 * Focus after closing a dialog or form (031 FR-011, research R7): back to the element that opened it
 * or, if that is gone, locked or a final action, to the heading of the surrounding section. So the
 * keyboard never starts again at the top of the page, and the Enter key never triggers a final
 * action by accident.
 */
import { useEffect, useState, type RefObject } from 'react';

/** The elements that opened a box, for a second box that takes its place. */
const openedBy = new WeakMap<Element, readonly HTMLElement[]>();

/** Options of {@link useReturnFocus}. */
export interface ReturnFocusOptions {
  /**
   * For a box that appears by itself while someone reads: the page never scrolls, and if nothing had
   * the focus before, nothing gets it.
   */
  readonly keepPosition?: boolean;
  /** Whether only the page keeps its position, for a form beside a page that is read (FR-020). */
  readonly preventScroll?: boolean;
}

/**
 * Returns the focus when the box disappears, for whatever reason. A lock of the page must end
 * before: in a layout effect, or in an effect before this one.
 *
 * @param box the box of the dialog or form
 * @param options the options
 * @param options.keepPosition whether the box appeared by itself
 * @param options.preventScroll whether the page keeps its position
 */
export function useReturnFocus(
  box: RefObject<HTMLElement | null>,
  { keepPosition = false, preventScroll = keepPosition }: ReturnFocusOptions = {},
): void {
  // While rendering for the first time, because the content of the box takes the focus afterwards.
  const [triggers] = useState(openingElements);

  useEffect(() => {
    const element = box.current;
    if (element === null) {
      return undefined;
    }
    openedBy.set(element, triggers);
    const surroundings = ancestors(element);
    return () => {
      // Someone else has set the focus on purpose, or the box is still there (StrictMode).
      if (element.isConnected || !isFocusLost() || (keepPosition && triggers.length === 0)) {
        return;
      }
      const options = { preventScroll };
      const trigger = triggers.find((candidate) => candidate.isConnected);
      if (trigger === undefined || trigger.matches('.danger') || !takesFocus(trigger, options)) {
        const nearby = trigger === undefined ? [] : ancestors(trigger);
        focusHeading([...nearby, ...surroundings], options);
      }
    };
  }, [box, triggers, keepPosition, preventScroll]);
}

/**
 * The element with the focus. If it belongs to another box, for example a date before its question,
 * the elements that opened that box follow, because the first one disappears with its box.
 *
 * @returns the elements, the best one first; none if nothing had the focus (Safari does not focus a
 *     clicked button)
 */
function openingElements(): readonly HTMLElement[] {
  const active = document.activeElement;
  if (!(active instanceof HTMLElement) || isFocusLost()) {
    return [];
  }
  return [active, ...ancestors(active).flatMap((element) => openedBy.get(element) ?? [])];
}

/**
 * Tells whether no element has the focus.
 *
 * @returns true if the focus is nowhere
 */
function isFocusLost(): boolean {
  return document.activeElement === null || document.activeElement === document.body;
}

/**
 * Lists the elements around an element.
 *
 * @param element the element
 * @returns its ancestors, the nearest one first
 */
function ancestors(element: Element): readonly Element[] {
  const parent = element.parentElement;
  return parent === null ? [] : [parent, ...ancestors(parent)];
}

/**
 * Tries to focus an element; a disabled or locked one refuses.
 *
 * @param element the element
 * @param options whether the page scrolls to it
 * @returns whether it has the focus now
 */
function takesFocus(element: HTMLElement, options: FocusOptions): boolean {
  if (element.closest('[inert]') !== null) {
    return false;
  }
  element.focus(options);
  return document.activeElement === element;
}

/**
 * Focuses the first heading of the nearest place that still exists and has one. Headings behind
 * another open dialog are locked, so then the title of that dialog gets the focus.
 *
 * @param places the elements around the trigger and the former box, the best one first
 * @param options whether the page scrolls to it
 */
function focusHeading(places: readonly Element[], options: FocusOptions): void {
  const heading = places
    .filter((place) => place.isConnected)
    .flatMap((place) => [...place.querySelectorAll<HTMLElement>('h1, h2, h3, h4, h5, h6')])
    .find((candidate) => candidate.closest('[inert]') === null);
  if (heading !== undefined) {
    if (!heading.hasAttribute('tabindex')) {
      heading.tabIndex = -1;
    }
    heading.focus(options);
  }
}
