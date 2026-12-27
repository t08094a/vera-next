/**
 * Prints a document from the preview (032 FR-011, FR-012, FR-030; research R7).
 *
 * Every page is drawn with 300 dpi and put as an image into a print area at the end of the page; the
 * rules in print.css then hide everything else. The content security policy allows `data:` images, but
 * no `blob:` addresses. The area is removed after printing and with closing the preview (FR-026).
 */
import {
  releaseCanvas,
  type PageSize,
  type PreviewDocument,
  type PreviewOrigin,
} from './previewDocument';

/** Resolution of the print (FR-011). */
const DOTS_PER_INCH = 300;

/** Points of a PDF in an inch. */
const POINTS_PER_INCH = 72;

/** Pixels of the page layout in an inch, as CSS defines them. */
const PIXELS_PER_INCH = 96;

/** Millimetres in an inch. */
const MILLIMETRES_PER_INCH = 25.4;

/** The short and the long side of DIN A4 in inches. */
const [SHORT_SIDE, LONG_SIDE] = [210 / MILLIMETRES_PER_INCH, 297 / MILLIMETRES_PER_INCH];

/** Quality of the images of files from someone else; scans would be many times larger as PNG. */
const JPEG_QUALITY = 0.92;

/**
 * Why VERA does not print: something would be missing on the paper, or the browser cannot print. The
 * dialog names the text for it.
 */
export type PrintProblem = 'INCOMPLETE' | 'NO_PRINTING';

/** Printing is not possible. Carries nothing from the file (FR-027). */
export class PrintError extends Error {
  /**
   * Creates the error.
   *
   * @param problem why VERA does not print
   */
  constructor(readonly problem: PrintProblem) {
    super(`Printing not possible: ${problem}`);
    this.name = 'PrintError';
  }
}

/** How a document is printed. */
export interface PrintOptions {
  /** Whether VERA made the document; with its kind it decides about the format of the images. */
  readonly origin: PreviewOrigin;
  /** Receives the number of the page that is prepared next. */
  readonly onProgress: (page: number) => void;
  /** Cancels the preparation, and removes the print area if the browser does not tell the end. */
  readonly signal: AbortSignal;
}

/**
 * Prepares all pages, without the zoom and rotation of the preview, and opens the print dialog.
 *
 * @param file the open document
 * @param options how it is printed
 * @throws {PrintError} if VERA does not print the document
 * @throws {PreviewError} if a page cannot be drawn; the document is closed then
 */
export async function printDocument(file: PreviewDocument, options: PrintOptions): Promise<void> {
  const { onProgress, signal } = options;
  if (typeof (window as Partial<Window>).print !== 'function') {
    throw new PrintError('NO_PRINTING');
  }
  const area = document.createElement('div');
  area.className = 'print-pages';
  area.setAttribute('aria-hidden', 'true');
  for (const [index, { size }] of file.pages.entries()) {
    onProgress(index + 1);
    const sheet = await printPage(file, index + 1, size, options);
    if (sheet === undefined || signal.aborted) {
      return;
    }
    area.append(sheet);
  }
  /** Drops the pages; nothing of the document stays behind (FR-026). */
  function remove(): void {
    area.remove();
    area.replaceChildren();
    window.removeEventListener('afterprint', remove);
    signal.removeEventListener('abort', remove);
  }
  window.addEventListener('afterprint', remove);
  signal.addEventListener('abort', remove);
  document.body.append(area);
  window.print();
}

/**
 * Prepares a page.
 *
 * @param file the open document
 * @param page its number, from 1
 * @param size its size in points
 * @param options how it is printed
 * @returns the sheet, or nothing if printing was cancelled
 */
async function printPage(
  file: PreviewDocument,
  page: number,
  size: PageSize,
  options: PrintOptions,
): Promise<HTMLElement | undefined> {
  const { origin, signal } = options;
  const landscape = size.width > size.height;
  const width = printedWidth(size, landscape);
  const drawn = await file.draw(page, Math.ceil(width * DOTS_PER_INCH), 0, signal);
  if (drawn === undefined) {
    return undefined;
  }
  try {
    if (drawn.incomplete) {
      throw new PrintError('INCOMPLETE');
    }
    const image = new Image();
    image.alt = '';
    // Attributes, since the content security policy of VERA forbids styles on an element.
    image.setAttribute('width', pixels(width));
    image.setAttribute('height', pixels((width * size.height) / size.width));
    image.src = await dataUrlOf(drawn.canvas, imageType(file, origin));
    await image.decode();
    const sheet = document.createElement('div');
    sheet.className = landscape ? 'print-page landscape' : 'print-page portrait';
    sheet.append(image);
    return sheet;
  } catch {
    // Without its image the page would be missing on the paper.
    throw new PrintError('INCOMPLETE');
  } finally {
    releaseCanvas(drawn.canvas);
  }
}

/**
 * Calculates how wide a page is on the paper: as in the PDF, but not larger than a sheet.
 *
 * @param size the page in points
 * @param landscape whether the sheet lies across
 * @returns the width in inches
 */
function printedWidth(size: PageSize, landscape: boolean): number {
  const [sheetWidth, sheetHeight] = landscape ? [LONG_SIDE, SHORT_SIDE] : [SHORT_SIDE, LONG_SIDE];
  return Math.min(
    size.width / POINTS_PER_INCH,
    sheetWidth,
    (sheetHeight * size.width) / size.height,
  );
}

/**
 * Writes a length as an attribute, rounded down so that a page never needs a second sheet.
 *
 * @param inches the length
 * @returns the pixels of the page layout with two decimals
 */
function pixels(inches: number): string {
  return (Math.floor(inches * PIXELS_PER_INCH * 100) / 100).toFixed(2);
}

/**
 * Chooses the format of the images: PNG keeps the text of a document sharp, but needs many times the
 * space for scans and photos (research R7).
 *
 * @param file the open document
 * @param origin whether VERA made it
 * @returns the format
 */
function imageType(file: PreviewDocument, origin: PreviewOrigin): string {
  return file.kind === 'PDF' && origin === 'VERA' ? 'image/png' : 'image/jpeg';
}

/**
 * Converts a page into an address that contains its image.
 *
 * @param canvas the drawn page
 * @param type the format of the image
 * @returns the address
 */
async function dataUrlOf(canvas: HTMLCanvasElement, type: string): Promise<string> {
  const blob = await new Promise<Blob | null>((resolve) => {
    canvas.toBlob(resolve, type, JPEG_QUALITY);
  });
  if (blob === null) {
    throw new Error('The browser cannot convert the page.');
  }
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.addEventListener('load', () => {
      resolve(reader.result as string);
    });
    reader.addEventListener('error', () => {
      reject(new Error('The browser cannot read the image.'));
    });
    reader.readAsDataURL(blob);
  });
}
