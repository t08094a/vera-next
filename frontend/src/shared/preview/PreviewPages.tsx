/**
 * The scrolled area with the pages (032 FR-006 to FR-009, FR-014; research R6). On a wide screen all
 * pages stand below each other, on a narrow one there is only the current page. Only pages in sight and
 * their neighbours hold an image.
 */
import {
  useEffect,
  useEffectEvent,
  useLayoutEffect,
  useRef,
  useState,
  type RefObject,
} from 'react';
import { PreviewPage } from './PreviewPage';
import type { PreviewDocument } from './previewDocument';
import { usePinchZoom } from './usePinchZoom';
import {
  currentPage,
  pagesToDraw,
  type PageBox,
  type PagesToDraw,
  type ViewState,
} from './viewState';

/** Waiting time after the last change of the size before the pages are drawn anew. */
const SETTLE_MS = 150;

/** Properties of {@link PreviewPages}. */
export interface PreviewPagesProps {
  /** The open file. */
  readonly file: PreviewDocument;
  /** Page, zoom, rotation and layout. */
  readonly view: ViewState;
  /** Describes a page for screen readers if its text may not be read. */
  readonly describePage?: (page: number) => string;
  /** Receives the page that a person has scrolled to. */
  readonly onPage: (page: number) => void;
  /** Receives the zoom of two fingers. */
  readonly onZoom: (zoom: number) => void;
  /** Receives that the file cannot be drawn. */
  readonly onProblem: () => void;
  /** Saves the file. */
  readonly onDownload: () => void;
}

/** What the browser says about the area. */
interface Measures {
  /** Visible width without the scroll bar. */
  readonly width: number;
  /** Pixels of the screen for each pixel of the layout. */
  readonly density: number;
}

/**
 * The area with the pages.
 *
 * @param props the properties
 * @returns the area
 */
export function PreviewPages(props: PreviewPagesProps): React.JSX.Element {
  const { file, view, describePage, onZoom, onProblem, onDownload } = props;
  const area = useRef<HTMLDivElement>(null);
  const [measures, setMeasures] = useState<Measures>();
  const [near, setNear] = useState<PagesToDraw>({ visible: [], neighbours: [] });
  const width = Math.floor((measures?.width ?? 0) * view.zoom);
  const drawWidth = useSettled(Math.round(width * (measures?.density ?? 1)));

  /** Notes which pages are in sight. */
  function look(): void {
    const element = area.current;
    if (element !== null) {
      const { scrollTop, clientHeight } = element;
      const next = pagesToDraw(boxesIn(element), scrollTop, scrollTop + clientHeight);
      setNear((before) => (JSON.stringify(before) === JSON.stringify(next) ? before : next));
    }
  }

  const onResize = useEffectEvent(() => {
    const next = area.current?.clientWidth ?? 0;
    const density = window.devicePixelRatio;
    setMeasures((before) =>
      before?.width === next && before.density === density ? before : { width: next, density },
    );
    look();
  });

  useEffect(() => {
    const observer = new ResizeObserver(() => {
      onResize();
    });
    if (area.current !== null) {
      observer.observe(area.current);
      // The content changes its height with the zoom and with a notice.
      [...area.current.children].forEach((child) => {
        observer.observe(child);
      });
    }
    return () => {
      observer.disconnect();
    };
  }, []);

  const texts = useTexts(file, describePage === undefined, onProblem);
  const onScroll = usePosition(area, view, width, props.onPage);
  usePinchZoom(area, view.zoom, onZoom);

  const pages = view.layout === 'SINGLE' ? [view.page] : file.pages.map((_, index) => index + 1);
  return (
    <div
      ref={area}
      role="region"
      aria-label="Seiten"
      // The arrow keys scroll only an area that takes the focus (FR-008).
      tabIndex={0}
      className="preview-area"
      onScroll={() => {
        onScroll();
        look();
      }}
    >
      <div className="preview-content">
        {width > 0 &&
          pages.map((page) => (
            <PreviewPage
              key={page}
              file={file}
              page={page}
              width={width}
              drawWidth={drawWidth}
              rotation={view.rotation}
              visible={view.layout === 'SINGLE' || near.visible.includes(page)}
              neighbour={near.neighbours.includes(page)}
              text={describePage?.(page) ?? texts[page - 1]}
              onProblem={onProblem}
              onDownload={onDownload}
            />
          ))}
      </div>
    </div>
  );
}

/**
 * Reads the text of all pages in the background, since a screen reader also reaches pages that nobody
 * has scrolled to (FR-033).
 *
 * @param file the open file
 * @param readable whether its text may be read
 * @param onProblem receives that the file cannot be read
 * @returns the texts read so far, in the order of the pages
 */
function useTexts(
  file: PreviewDocument,
  readable: boolean,
  onProblem: () => void,
): readonly (string | undefined)[] {
  const [texts, setTexts] = useState<readonly (string | undefined)[]>([]);
  const reportProblem = useEffectEvent(onProblem);
  useEffect(() => {
    const controller = new AbortController();
    if (readable) {
      readTexts(file, controller.signal, setTexts).catch(() => {
        reportProblem();
      });
    }
    return () => {
      controller.abort();
    };
  }, [file, readable]);
  return texts;
}

/**
 * Reads one page after the other, so that drawing gets its turn in between.
 *
 * @param file the open file
 * @param signal ends reading
 * @param onTexts receives all texts so far after each page
 */
async function readTexts(
  file: PreviewDocument,
  signal: AbortSignal,
  onTexts: (texts: readonly (string | undefined)[]) => void,
): Promise<void> {
  const texts: (string | undefined)[] = [];
  for (let page = 1; page <= file.pageCount; page += 1) {
    texts.push(await file.readText(page, signal));
    if (signal.aborted) {
      return;
    }
    onTexts([...texts]);
  }
}

/** The visible part, relative to the current page and to the whole width. */
interface Anchor {
  /** The current page. */
  readonly page: number;
  /** Upper edge as a share of the height of the page; it stays when the width of the window changes. */
  readonly top: number;
  /** Middle as a share of the height of the page; it stays when the zoom changes. */
  readonly middle: number;
  /** Middle as a share of the width of the content. */
  readonly across: number;
}

/**
 * Keeps the position when page, zoom, rotation, layout or width change, and reports the page that a
 * person scrolls to.
 *
 * @param area the area
 * @param view the view
 * @param width width of the pages
 * @param onPage receives the page
 * @returns what to do after scrolling
 */
function usePosition(
  area: RefObject<HTMLElement | null>,
  view: ViewState,
  width: number,
  onPage: (page: number) => void,
): () => void {
  const { page, zoom, rotation, layout } = view;
  const anchor = useRef<Anchor>({ page, top: 0, middle: 0, across: 0.5 });
  const shown = useRef<Pick<ViewState, 'zoom' | 'rotation' | 'layout'> & { width: number }>(
    undefined,
  );
  /** Where the preview itself has scrolled to; the event for it is no wish of the person. */
  const own = useRef<number>(undefined);

  useLayoutEffect(() => {
    const element = area.current;
    if (element === null || width === 0) {
      return;
    }
    const before = shown.current;
    shown.current = { zoom, rotation, layout, width };
    const turned = before?.rotation !== rotation || before.layout !== layout;
    if (turned || anchor.current.page !== page) {
      scrollToPage(element, page);
    } else if (before.width !== width) {
      restore(element, anchor.current, before.zoom !== zoom);
    } else {
      return;
    }
    own.current = element.scrollTop;
    anchor.current = anchorOf(element, page);
  }, [area, page, zoom, rotation, layout, width]);

  return () => {
    const element = area.current;
    if (element === null) {
      return;
    }
    const { scrollTop, clientHeight } = element;
    let current = page;
    if (scrollTop !== own.current) {
      // From now on every position is a wish of the person, also this one again.
      own.current = undefined;
    }
    if (layout === 'SCROLL' && own.current === undefined) {
      current = currentPage(boxesIn(element), scrollTop, scrollTop + clientHeight) ?? page;
    }
    anchor.current = anchorOf(element, current);
    if (current !== page) {
      onPage(current);
    }
  };
}

/**
 * Follows a value only when it has stopped changing, so that a gesture does not draw every step.
 *
 * @param value the value; 0 as long as it is unknown
 * @returns the value after a short rest
 */
function useSettled(value: number): number {
  const [settled, setSettled] = useState(value);
  if (settled === 0 && value !== 0) {
    // The first size counts at once.
    setSettled(value);
  }
  useEffect(() => {
    if (value === settled) {
      return undefined;
    }
    const timer = setTimeout(() => {
      setSettled(value);
    }, SETTLE_MS);
    return () => {
      clearTimeout(timer);
    };
  }, [value, settled]);
  return settled;
}

/**
 * Reads where the pages are.
 *
 * @param area the area
 * @returns their places inside the scrolled content
 */
function boxesIn(area: HTMLElement): PageBox[] {
  return [...area.querySelectorAll<HTMLElement>('[data-page]')].map((element) => ({
    page: Number(element.dataset.page),
    top: element.offsetTop,
    bottom: element.offsetTop + element.offsetHeight,
  }));
}

/**
 * Reads where a page is.
 *
 * @param area the area
 * @param page number of the page
 * @returns its place, if it is shown
 */
function boxOf(area: HTMLElement, page: number): PageBox | undefined {
  return boxesIn(area).find((box) => box.page === page);
}

/**
 * Scrolls to the beginning of a page.
 *
 * @param area the area
 * @param page number of the page
 */
function scrollToPage(area: HTMLElement, page: number): void {
  area.scrollTop = boxOf(area, page)?.top ?? 0;
}

/**
 * Notes the visible part.
 *
 * @param area the area
 * @param page the current page
 * @returns the visible part
 */
function anchorOf(area: HTMLElement, page: number): Anchor {
  const box = boxOf(area, page);
  const down = area.scrollTop - (box?.top ?? 0);
  const height = Math.max(1, (box?.bottom ?? 0) - (box?.top ?? 0));
  return {
    page,
    top: down / height,
    middle: (down + area.clientHeight / 2) / height,
    across: (area.scrollLeft + area.clientWidth / 2) / Math.max(1, area.scrollWidth),
  };
}

/**
 * Shows the noted part again after a change of the size.
 *
 * @param area the area
 * @param anchor the noted part
 * @param zoomed whether the zoom has changed, and not the width of the window
 */
function restore(area: HTMLElement, anchor: Anchor, zoomed: boolean): void {
  const box = boxOf(area, anchor.page);
  if (box !== undefined) {
    const height = box.bottom - box.top;
    const down = zoomed ? anchor.middle * height - area.clientHeight / 2 : anchor.top * height;
    area.scrollTop = Math.max(0, box.top + down);
  }
  area.scrollLeft = Math.max(0, anchor.across * area.scrollWidth - area.clientWidth / 2);
}
