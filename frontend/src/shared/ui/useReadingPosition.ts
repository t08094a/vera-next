/**
 * Keeps the place that someone reads while a form opens or closes beside it (031 FR-020, research
 * R6): the page becomes narrower or wider, so its lines break elsewhere and everything moves.
 */
import { useEffect, useLayoutEffect, useRef, useState } from 'react';

/** An element of the page and its distance from the upper edge of the screen. */
interface Place {
  readonly element: Element;
  readonly top: number;
}

/** Distance of the points where text is looked for, in pixels. */
const STEP = 16;

/** Distance from the left edge of the title: beyond the edge and the room of a `box`. */
const INDENT = 32;

/** Keeps the position when the form that calls it appears and when it disappears. */
export function useReadingPosition(): void {
  // While rendering for the first time, before the form takes its room and the focus.
  const [trigger] = useState(() => document.activeElement);
  const [opening] = useState(() => findPlace(trigger));
  const closing = useRef<Place>(undefined);

  useLayoutEffect(() => {
    moveBack(opening);
    return () => {
      // The form is still in the document; in the cleanup below it is gone.
      closing.current = findPlace(trigger);
    };
  }, [opening, trigger]);

  useEffect(
    () => () => {
      moveBack(closing.current);
    },
    [],
  );
}

/**
 * Finds what someone reads: the element that opened the form, if it is in sight, else the text in the
 * middle of the screen. Above the middle a list of hits may stay while the page scrolls (026).
 *
 * @param trigger the element that opened the form; the body if nothing had the focus
 * @returns the place, or undefined if the form hides the page
 */
function findPlace(trigger: Element | null): Place | undefined {
  const middle = window.innerHeight / 2;
  if (trigger?.isConnected === true && trigger !== document.body) {
    const { top, bottom } = trigger.getBoundingClientRect();
    if (bottom >= 0 && top < window.innerHeight) {
      return { element: trigger, top };
    }
  }
  // The text begins below the title of the page.
  const left = document.querySelector('h1')?.getBoundingClientRect().left ?? 0;
  for (let y = middle; y < window.innerHeight; y += STEP) {
    const element = document.elementFromPoint(left + INDENT, y);
    // `undefined` outside the window, else the form that hides the page.
    if (element?.closest('[role="dialog"]') !== null) {
      continue;
    }
    const { top, height } = element.getBoundingClientRect();
    // Between two paragraphs there is only a section, whose upper edge says nothing about the text.
    if (height < middle) {
      return { element, top };
    }
  }
  return undefined;
}

/**
 * Scrolls the page so that a place is where it was.
 *
 * @param place the place, if any
 */
function moveBack(place: Place | undefined): void {
  if (place?.element.isConnected !== true) {
    return;
  }
  const distance = place.element.getBoundingClientRect().top - place.top;
  if (distance !== 0) {
    window.scrollBy(0, distance);
  }
}
