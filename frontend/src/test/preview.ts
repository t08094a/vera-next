/**
 * Invented documents and a simple layout for the tests of the preview (032). jsdom calculates no sizes,
 * so the pages get those that a browser would give them.
 */
import { act } from '@testing-library/react';
import { vi, type Mock } from 'vitest';
import type {
  DrawnPage,
  PreviewDocument,
  PreviewPageInfo,
} from '../shared/preview/previewDocument';

/** Height of the visible part of the pages. */
export const AREA_HEIGHT = 600;

/** Height of everything of a page besides its image: the notice, if there is one. */
const NOTICE_HEIGHT = 50;

/** A document for tests; `draw` and `close` record their calls. */
export interface TestDocument extends PreviewDocument {
  /** Draws at once. */
  readonly draw: Mock<PreviewDocument['draw']>;
  /** Reads at once. */
  readonly readText: Mock<PreviewDocument['readText']>;
  /** Records closing. */
  readonly close: Mock<() => void>;
}

/** Peculiarities of a document for tests. */
interface TestDocumentOptions {
  /** Format, if not a PDF. */
  readonly kind?: PreviewDocument['kind'];
  /** Pages with something missing. */
  readonly incomplete?: readonly number[];
  /** Whether the pages have a text, as in documents of VERA. */
  readonly withText?: boolean;
  /** Width and height of the pages, if not 100 by 100. */
  readonly sizes?: readonly (readonly [number, number])[];
}

/**
 * Creates a document whose pages are square, so that their height is their width.
 *
 * @param pageCount number of pages
 * @param options its peculiarities
 * @returns the document
 */
export function testDocument(pageCount: number, options: TestDocumentOptions = {}): TestDocument {
  const pages = Array.from({ length: pageCount }, (_, index): PreviewPageInfo => {
    const [width, height] = options.sizes?.[index] ?? [100, 100];
    return { size: { width, height } };
  });
  return {
    kind: options.kind ?? 'PDF',
    pageCount,
    pages,
    draw: vi.fn<PreviewDocument['draw']>((page, width, _rotation, signal) => {
      const canvas = document.createElement('canvas');
      canvas.width = width;
      const drawn: DrawnPage = {
        canvas,
        incomplete: options.incomplete?.includes(page) === true,
      };
      return Promise.resolve(signal.aborted ? undefined : drawn);
    }),
    readText: vi.fn<PreviewDocument['readText']>((page) =>
      Promise.resolve(options.withText === true ? `Text der Seite ${String(page)}` : undefined),
    ),
    close: vi.fn<() => void>(),
  };
}

/** The layout of a test. */
export interface TestLayout {
  /**
   * Changes the width of the visible part, as when a phone is turned.
   *
   * @param width the new width
   */
  resize: (width: number) => void;
  /**
   * Switches between a wide and a narrow screen.
   *
   * @param wide whether it is wide
   */
  setWide: (wide: boolean) => void;
}

/**
 * Gives the pages of the preview sizes and places, and lets tests change the width. Undo it with
 * `vi.unstubAllGlobals()`; the spies are restored after every test.
 *
 * @param start width of the visible part and whether the screen is wide
 * @param start.width the width
 * @param start.wide whether the screen is wide
 * @returns the layout
 */
export function stubLayout(start: { width: number; wide: boolean }): TestLayout {
  let { width, wide } = start;
  const observers = new Set<() => void>();
  const queries = new Set<() => void>();
  stubSizes(() => width);
  vi.stubGlobal(
    'ResizeObserver',
    /** Reports once at the start and with every change of the test. */
    class {
      readonly #report: () => void;

      /**
       * Remembers whom to tell.
       *
       * @param callback the listener
       */
      constructor(callback: () => void) {
        /** Tells about the sizes, as the browser does after the layout. */
        this.#report = () => {
          act(callback);
        };
      }

      /** Starts to observe. */
      observe(): void {
        observers.add(this.#report);
        queueMicrotask(() => {
          if (observers.has(this.#report)) {
            this.#report();
          }
        });
      }

      /** Ends it. */
      disconnect(): void {
        observers.delete(this.#report);
      }
    },
  );
  const media = {
    /**
     * The current answer.
     *
     * @returns whether the screen is wide
     */
    get matches() {
      return wide;
    },
    addEventListener: vi.fn((_type: string, listener: () => void) => queries.add(listener)),
    removeEventListener: vi.fn((_type: string, listener: () => void) => queries.delete(listener)),
  };
  vi.stubGlobal(
    'matchMedia',
    vi.fn(() => media),
  );
  return {
    /** @inheritdoc */
    resize(next) {
      width = next;
      observers.forEach((report) => {
        report();
      });
    },
    /** @inheritdoc */
    setWide(next) {
      wide = next;
      act(() => {
        queries.forEach((listener) => {
          listener();
        });
      });
    },
  };
}

/**
 * Calculates the sizes from the attributes that the preview sets.
 *
 * @param areaWidth tells the width of the visible part
 */
function stubSizes(areaWidth: () => number): void {
  vi.spyOn(HTMLElement.prototype, 'clientWidth', 'get').mockImplementation(areaWidth);
  vi.spyOn(HTMLElement.prototype, 'clientHeight', 'get').mockReturnValue(AREA_HEIGHT);
  vi.spyOn(HTMLElement.prototype, 'offsetHeight', 'get').mockImplementation(heightOf);
  vi.spyOn(HTMLElement.prototype, 'offsetTop', 'get').mockImplementation(function top(
    this: HTMLElement,
  ) {
    let sum = 0;
    let before = this.previousElementSibling;
    while (before instanceof HTMLElement) {
      sum += before.offsetHeight;
      before = before.previousElementSibling;
    }
    return sum;
  });
}

/**
 * The height of a page: its image and the notice.
 *
 * @param this the page
 * @returns the height
 */
function heightOf(this: HTMLElement): number {
  const image = Number(this.querySelector('svg')?.getAttribute('height') ?? 0);
  return image + (this.querySelector('[role=alert]') === null ? 0 : NOTICE_HEIGHT);
}
