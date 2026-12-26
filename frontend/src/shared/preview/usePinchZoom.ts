/**
 * Zoom with two fingers inside the pages (032 FR-007). The browser would enlarge the whole dialog and
 * push the controls out of sight (FR-008), so the gesture is taken over.
 */
import { useEffect, useEffectEvent, type RefObject } from 'react';

/** The gesture at its start. */
interface Pinch {
  /** Distance of the fingers. */
  readonly distance: number;
  /** The zoom. */
  readonly zoom: number;
}

/**
 * Reports the zoom while two fingers move.
 *
 * @param area the area with the pages
 * @param zoom the current zoom
 * @param onZoom receives the wanted zoom, which may lie outside the limits
 */
export function usePinchZoom(
  area: RefObject<HTMLElement | null>,
  zoom: number,
  onZoom: (zoom: number) => void,
): void {
  const begin = useEffectEvent((distance: number): Pinch => ({ distance, zoom }));
  const report = useEffectEvent(onZoom);

  useEffect(() => {
    const element = area.current;
    if (element === null) {
      return undefined;
    }
    let pinch: Pinch | undefined;
    /**
     * Notes the start, or the end when a finger is lifted.
     *
     * @param event the event
     */
    function onFingers(event: TouchEvent): void {
      const distance = distanceOf(event.touches);
      pinch = distance === undefined ? undefined : begin(distance);
    }
    /**
     * Follows the fingers.
     *
     * @param event the event
     */
    function onMove(event: TouchEvent): void {
      const distance = distanceOf(event.touches);
      if (pinch !== undefined && distance !== undefined) {
        event.preventDefault();
        report((pinch.zoom * distance) / pinch.distance);
      }
    }
    element.addEventListener('touchstart', onFingers, { passive: true });
    element.addEventListener('touchend', onFingers);
    element.addEventListener('touchcancel', onFingers);
    // React listens passively, which would not allow to stop the zoom of the browser.
    element.addEventListener('touchmove', onMove, { passive: false });
    return () => {
      element.removeEventListener('touchstart', onFingers);
      element.removeEventListener('touchend', onFingers);
      element.removeEventListener('touchcancel', onFingers);
      element.removeEventListener('touchmove', onMove);
    };
  }, [area]);
}

/**
 * Measures the distance of two fingers.
 *
 * @param touches the fingers on the screen
 * @returns the distance, or nothing unless there are exactly two at different places
 */
function distanceOf(touches: TouchList): number | undefined {
  const [first, second] = [touches[0], touches[1]];
  if (first === undefined || second === undefined || touches.length > 2) {
    return undefined;
  }
  const distance = Math.hypot(second.clientX - first.clientX, second.clientY - first.clientY);
  return distance > 0 ? distance : undefined;
}
