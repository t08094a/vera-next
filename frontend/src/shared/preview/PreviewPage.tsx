/**
 * One page of the preview (032 FR-007, FR-030, FR-033): its place, its image as long as it is needed, a
 * notice if something is missing, and a text for screen readers.
 */
import { useEffect, useEffectEvent, useRef, useState } from 'react';
import {
  releaseCanvas,
  type DrawnPage,
  type PreviewDocument,
  type Rotation,
} from './previewDocument';

/** Properties of {@link PreviewPage}. */
export interface PreviewPageProps {
  /** The open file. */
  readonly file: PreviewDocument;
  /** Number of the page, from 1. */
  readonly page: number;
  /** Width on the screen, in pixels of the page layout. */
  readonly width: number;
  /** Width of the image, in pixels of the screen. */
  readonly drawWidth: number;
  /** Turn of the page. */
  readonly rotation: Rotation;
  /** Whether the page is in sight. */
  readonly visible: boolean;
  /** Whether the page is next to one in sight; it is drawn after those. */
  readonly neighbour: boolean;
  /** Text for screen readers: that of the page, or a description if it may not be read. */
  readonly text: string | undefined;
  /** Receives that the file cannot be drawn. */
  readonly onProblem: () => void;
  /** Saves the file. */
  readonly onDownload: () => void;
}

/**
 * A page with its image.
 *
 * @param props the properties
 * @returns the page
 */
export function PreviewPage(props: PreviewPageProps): React.JSX.Element {
  const { file, page, width, drawWidth, rotation, visible, neighbour, text, onDownload } = props;
  const needed = visible || neighbour;
  const image = useRef<HTMLDivElement>(null);
  const [incomplete, setIncomplete] = useState(false);
  const reportProblem = useEffectEvent(props.onProblem);
  const isVisible = useEffectEvent(() => visible);

  // An image that nobody sees, or one with the old rotation, is dropped at once.
  useEffect(() => {
    const element = image.current;
    return () => {
      if (element !== null) {
        showImage(element);
      }
    };
  }, [needed, rotation]);

  useEffect(() => {
    if (!needed) {
      return undefined;
    }
    const controller = new AbortController();
    /**
     * Asks for the image; one page is drawn after the other.
     *
     * @returns the image
     */
    const draw = (): Promise<DrawnPage | undefined> =>
      file.draw(page, drawWidth, rotation, controller.signal);
    // The pages in sight ask at once, their neighbours after them, so that a jump is quick (SC-002).
    (isVisible() ? draw() : Promise.resolve().then(draw)).then(
      (result) => {
        if (result === undefined) {
          return;
        }
        if (controller.signal.aborted || image.current === null) {
          releaseCanvas(result.canvas);
          return;
        }
        showImage(image.current, result.canvas);
        setIncomplete(result.incomplete);
      },
      () => {
        // The whole file is closed then, so this counts even if this image is no longer needed.
        reportProblem();
      },
    );
    return () => {
      controller.abort();
    };
  }, [file, page, drawWidth, rotation, needed]);

  return (
    <div
      role="group"
      aria-label={`Seite ${String(page)} von ${String(file.pageCount)}`}
      data-page={page}
      className="preview-page"
    >
      {/* Above the image, so that nobody takes the beginning of the page for complete (FR-030). */}
      {incomplete && (
        <div role="alert" className="warning">
          <p>
            Diese Seite ist möglicherweise nicht vollständig dargestellt. Bitte die Datei
            herunterladen.
          </p>
          <button type="button" onClick={onDownload}>
            Herunterladen
          </button>
        </div>
      )}
      <div className="preview-sheet">
        {/* Keeps the place of the page; the image is stretched over it until it is drawn anew. */}
        <svg aria-hidden="true" width={width} height={heightOf(props)} />
        <div ref={image} />
        {text !== undefined && <p className="visually-hidden">{text}</p>}
      </div>
    </div>
  );
}

/**
 * Calculates the height of a page on the screen.
 *
 * @param props the page
 * @returns the height in whole pixels
 */
function heightOf(props: PreviewPageProps): number {
  const size = props.file.pages[props.page - 1]?.size ?? { width: 1, height: 1 };
  const ratio = size.height / size.width;
  return Math.max(1, Math.round(props.width * (props.rotation % 180 === 0 ? ratio : 1 / ratio)));
}

/**
 * Replaces the image of a page and frees the old one.
 *
 * @param place the place of the image
 * @param canvas the new image; without it the place stays empty
 */
function showImage(place: HTMLElement, canvas?: HTMLCanvasElement): void {
  const old = [...place.querySelectorAll('canvas')];
  canvas?.setAttribute('aria-hidden', 'true');
  place.replaceChildren(...(canvas === undefined ? [] : [canvas]));
  old.forEach(releaseCanvas);
}
