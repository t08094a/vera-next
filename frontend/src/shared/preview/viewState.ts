/**
 * What the preview shows at the moment: page, zoom, rotation and layout (032 FR-006, FR-007, FR-009,
 * FR-014; data-model.md „ViewState“). Pure functions without the browser.
 */
import type { Rotation } from './previewDocument';

/** Steps of the zoom as a multiple of the full width (research R6). */
export const ZOOM_STEPS = [1, 1.25, 1.5, 2, 3, 4] as const;

/** Full width. */
const MIN_ZOOM = 1;

/** Four times the full width. */
const MAX_ZOOM = 4;

/** The next turn, clockwise. */
const NEXT_ROTATION = { 0: 90, 90: 180, 180: 270, 270: 0 } as const;

/** `SCROLL`: all pages below each other, on a wide screen. `SINGLE`: one page, on a narrow one. */
export type Layout = 'SCROLL' | 'SINGLE';

/** The view of a document. */
export interface ViewState {
  /** The current page, from 1. */
  readonly page: number;
  /** Multiple of the full width, from 1 to 4. */
  readonly zoom: number;
  /** Turn of all pages. */
  readonly rotation: Rotation;
  /** Arrangement of the pages. */
  readonly layout: Layout;
}

/** Place of a page inside the scrolled content. */
export interface PageBox {
  /** Number of the page. */
  readonly page: number;
  /** Its upper edge. */
  readonly top: number;
  /** Its lower edge. */
  readonly bottom: number;
}

/**
 * The view after opening.
 *
 * @param layout arrangement of the pages
 * @returns the first page in full width
 */
export function initialView(layout: Layout): ViewState {
  return { page: 1, zoom: MIN_ZOOM, rotation: 0, layout };
}

/**
 * Goes to a page.
 *
 * @param view the view
 * @param page the wanted page
 * @param pageCount number of pages
 * @returns the new view, or the same one if there is no such page
 */
export function goTo(view: ViewState, page: number, pageCount: number): ViewState {
  return Number.isInteger(page) && page >= 1 && page <= pageCount && page !== view.page
    ? { ...view, page }
    : view;
}

/**
 * Reads the number of a page from the field.
 *
 * @param text the input
 * @param pageCount number of pages
 * @returns the page, or nothing if there is no such page
 */
export function pageFromInput(text: string, pageCount: number): number | undefined {
  const digits = text.trim();
  const page = /^\d+$/.test(digits) ? Number(digits) : 0;
  return page >= 1 && page <= pageCount ? page : undefined;
}

/**
 * Sets the zoom, for example with two fingers.
 *
 * @param view the view
 * @param zoom the wanted zoom
 * @returns the view with the nearest allowed zoom
 */
export function zoomTo(view: ViewState, zoom: number): ViewState {
  const wanted = Number.isNaN(zoom) ? MIN_ZOOM : zoom;
  return { ...view, zoom: Math.min(MAX_ZOOM, Math.max(MIN_ZOOM, wanted)) };
}

/**
 * Enlarges by one step.
 *
 * @param view the view
 * @returns the view with the next larger step
 */
export function zoomedIn(view: ViewState): ViewState {
  return zoomTo(view, ZOOM_STEPS.find((step) => step > view.zoom) ?? MAX_ZOOM);
}

/**
 * Reduces by one step.
 *
 * @param view the view
 * @returns the view with the next smaller step
 */
export function zoomedOut(view: ViewState): ViewState {
  return zoomTo(view, ZOOM_STEPS.findLast((step) => step < view.zoom) ?? MIN_ZOOM);
}

/**
 * Names the zoom.
 *
 * @param zoom the zoom
 * @returns for example `150 %`
 */
export function zoomText(zoom: number): string {
  return `${String(Math.round(zoom * 100))} %`;
}

/**
 * Turns all pages by 90 degrees; they fit into the width again (FR-014).
 *
 * @param view the view
 * @returns the turned view on the same page
 */
export function rotated(view: ViewState): ViewState {
  return { ...view, rotation: NEXT_ROTATION[view.rotation], zoom: MIN_ZOOM };
}

/**
 * Changes the arrangement, for example when a phone is turned; the page stays (FR-009).
 *
 * @param view the view
 * @param layout the arrangement
 * @returns the view with this arrangement
 */
export function withLayout(view: ViewState, layout: Layout): ViewState {
  return view.layout === layout ? view : { ...view, layout };
}

/**
 * Finds the page that takes the largest part of the visible area (FR-006).
 *
 * @param boxes places of the pages
 * @param top upper edge of the visible part
 * @param bottom lower edge of the visible part
 * @returns the page, or nothing if none is visible
 */
export function currentPage(
  boxes: readonly PageBox[],
  top: number,
  bottom: number,
): number | undefined {
  let best: number | undefined;
  let most = 0;
  for (const box of boxes) {
    const visible = Math.min(bottom, box.bottom) - Math.max(top, box.top);
    if (visible > most) {
      most = visible;
      best = box.page;
    }
  }
  return best;
}

/** The pages worth drawing, by their numbers. */
export interface PagesToDraw {
  /** Those in sight. */
  readonly visible: readonly number[];
  /** The one before and the one after them. */
  readonly neighbours: readonly number[];
}

/**
 * Lists the pages worth drawing: the visible ones and their neighbours. All others hold no image, so
 * the memory stays small (research R6).
 *
 * @param boxes places of the pages in their order
 * @param top upper edge of the visible part
 * @param bottom lower edge of the visible part
 * @returns the pages
 */
export function pagesToDraw(boxes: readonly PageBox[], top: number, bottom: number): PagesToDraw {
  const first = boxes.findIndex((box) => box.bottom > top && box.top < bottom);
  if (first === -1) {
    return { visible: [], neighbours: [] };
  }
  const last = boxes.findLastIndex((box) => box.bottom > top && box.top < bottom);
  return {
    visible: boxes.slice(first, last + 1).map(({ page }) => page),
    neighbours: [boxes[first - 1], boxes[last + 1]].flatMap((box) => box?.page ?? []),
  };
}
