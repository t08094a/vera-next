/**
 * Opens a file for the preview and draws its pages as images (032 research R1, R4, R5, R8; data-model.md
 * „PreviewDocument“). Pictures are drawn by the browser itself, PDFs by pdf.js. Beside the worker entry
 * this is the only place that knows pdf.js.
 *
 * A letter comes from someone else and is processed on the page of VERA. Therefore nothing in it runs or
 * can be clicked: no scripts, no forms, no links, only the image of the pages (FR-020, FR-021). Fixed
 * limits keep the browser usable (FR-023). No text of pdf.js leaves this file, since it may quote the
 * document (FR-027).
 */
import type {
  PDFDocumentLoadingTask,
  PDFDocumentProxy,
  PDFPageProxy,
  RenderTask,
} from 'pdfjs-dist';
import { warmUpPdf } from './decoderWarmUp';
import { WORKER_READY, WORKER_WARNING } from './pdfWorkerMessages';

/** pdf.js itself, loaded with the first preview. */
type PdfJs = typeof import('pdfjs-dist/legacy/build/pdf.mjs');

/** Largest image inside a PDF in pixels, as in the check of letters (030 FR-010). */
const MAX_IMAGE_PIXELS = 40_000_000;

/** Largest canvas in pixels; Safari on phones draws hardly more (research R5). */
const MAX_CANVAS_PIXELS = 16_000_000;

/** Longest side of a canvas that every browser can draw. */
const MAX_CANVAS_SIDE = 16_384;

/** Longest time for opening a file and for drawing a page. */
const TIME_LIMIT_MS = 15_000;

/** Longest time that pdf.js gets to tidy up after closing, before its worker is ended. */
const CLOSING_MS = 1000;

/** Pause before pdf.js is asked again to forget fonts; it puts a cancelled page away after 100 ms. */
const RETRY_MS = 50;

/** pdf.js reports what it leaves out. */
const VERBOSITY_WARNINGS = 1;

/** pdf.js writes nothing into the console. */
const VERBOSITY_SILENT = 0;

/** Format of the files that pdf.js reads. */
const PDF_TYPE = 'application/pdf';

/**
 * Formats of the pictures that VERA stores, with the last bytes of a complete file. The browser draws
 * them itself, and Firefox shows a cut one as if it were complete (FR-030).
 */
const IMAGE_ENDS: Readonly<Record<string, readonly number[]>> = {
  'image/jpeg': [0xff, 0xd9],
  'image/png': [0x49, 0x45, 0x4e, 0x44, 0xae, 0x42, 0x60, 0x82],
};

/** Ground of a picture, so that a transparent one looks the same on the screen and on paper. */
const PAPER = 'white';

/** Whether VERA made the file, or someone else. */
export type PreviewOrigin = 'VERA' | 'FOREIGN';

/** `LIBRARY`: this browser cannot show previews. `FILE`: this file cannot be shown. */
export type PreviewProblem = 'LIBRARY' | 'FILE';

/** Turn of the pages, clockwise. */
export type Rotation = 0 | 90 | 180 | 270;

/** The preview is not possible; without the reason of pdf.js, which may quote the file (FR-027). */
export class PreviewError extends Error {
  /**
   * Creates the error.
   *
   * @param problem what is not possible
   */
  constructor(readonly problem: PreviewProblem) {
    super(`Preview not possible: ${problem}`);
    this.name = 'PreviewError';
  }
}

/**
 * Width and height of a page in points, a 72nd of an inch; printing keeps this size (FR-011). A picture
 * has no size of its own, so each of its pixels counts as a point.
 */
export interface PageSize {
  /** Width without zoom and rotation. */
  readonly width: number;
  /** Height without zoom and rotation. */
  readonly height: number;
}

/** What is known of a page before it is drawn. */
export interface PreviewPageInfo {
  /** Its size, for the place it takes. */
  readonly size: PageSize;
}

/** A page after drawing. */
export interface DrawnPage {
  /** Its image; the receiver releases it with {@link releaseCanvas}. */
  readonly canvas: HTMLCanvasElement;
  /** Something may be missing in the image (FR-030). */
  readonly incomplete: boolean;
}

/** An open file. */
export interface PreviewDocument {
  /** What the file is. */
  readonly kind: 'PDF' | 'IMAGE';
  /** Number of pages, at least 1. */
  readonly pageCount: number;
  /** The pages in their order. */
  readonly pages: readonly PreviewPageInfo[];
  /**
   * Draws a page. Only one page is drawn at a time, so that a warning belongs to its page.
   *
   * @param page number of the page, from 1
   * @param width wanted width in pixels of the screen
   * @param rotation turn of the page
   * @param signal ends drawing, so that the next page does not wait for one that nobody sees any more
   * @returns the page, or nothing if it is no longer needed
   * @throws {PreviewError} if the file cannot be shown; the document is closed then
   */
  draw(
    page: number,
    width: number,
    rotation: Rotation,
    signal: AbortSignal,
  ): Promise<DrawnPage | undefined>;
  /**
   * Reads the text of a page for screen readers, also of one that was never drawn (FR-033).
   *
   * @param page number of the page, from 1
   * @param signal ends the waiting
   * @returns the text, only of documents of VERA (FR-021)
   * @throws {PreviewError} if the file cannot be shown; the document is closed then
   */
  readText(page: number, signal: AbortSignal): Promise<string | undefined>;
  /** Drops the file and everything made of it (FR-026). */
  close(): void;
}

/**
 * Opens a file.
 *
 * @param blob the file as the server delivered it
 * @param origin whether VERA made it
 * @param signal closes the file while it is being opened
 * @returns the open file
 * @throws {PreviewError} if the file or the browser does not allow a preview, or after closing
 */
export async function openPreviewDocument(
  blob: Blob,
  origin: PreviewOrigin,
  signal: AbortSignal,
): Promise<PreviewDocument> {
  const type = blob.type.split(';')[0] ?? '';
  const end = IMAGE_ENDS[type];
  if (end !== undefined) {
    return new ImagePreview(await openImage(blob, end, signal));
  }
  if (type !== PDF_TYPE) {
    throw new PreviewError('FILE');
  }
  const pdfjs = await loadLibrary();
  if (signal.aborted) {
    throw new PreviewError('FILE');
  }
  const preview = new PdfPreview(origin);
  const close = preview.close.bind(preview);
  signal.addEventListener('abort', close);
  try {
    await preview.open(pdfjs, blob);
    return preview;
  } finally {
    signal.removeEventListener('abort', close);
  }
}

/**
 * Frees the memory of an image at once; browsers keep it for a while otherwise.
 *
 * @param canvas the image
 */
export function releaseCanvas(canvas: HTMLCanvasElement): void {
  canvas.width = 0;
  canvas.height = 0;
}

/**
 * Loads pdf.js; an old browser fails here or when the worker starts (FR-034).
 *
 * @returns pdf.js
 */
async function loadLibrary(): Promise<PdfJs> {
  try {
    return await import('pdfjs-dist/legacy/build/pdf.mjs');
  } catch {
    throw new PreviewError('LIBRARY');
  }
}

/**
 * Lets the browser decode a picture, but not longer than allowed. Decoding cannot be cancelled, so a
 * picture that comes too late is dropped.
 *
 * @param blob the picture
 * @param lastBytes the end of a complete file
 * @param signal ends the waiting
 * @returns the picture
 * @throws {PreviewError} if the browser or the file does not allow it
 */
async function openImage(
  blob: Blob,
  lastBytes: readonly number[],
  signal: AbortSignal,
): Promise<ImageBitmap> {
  if (typeof (window as Partial<typeof globalThis>).createImageBitmap !== 'function') {
    throw new PreviewError('LIBRARY');
  }
  const decoding = decodeImage(blob, lastBytes);
  let stop: (() => void) | undefined;
  const end = new Promise<never>((_, reject) => {
    /** Ends the waiting. */
    function fail(): void {
      reject(new PreviewError('FILE'));
    }
    stop = startLimit(fail, false);
    signal.addEventListener('abort', fail);
  });
  try {
    return await Promise.race([decoding, end]);
  } catch {
    decoding.then(
      (late) => {
        late.close();
      },
      () => undefined,
    );
    throw new PreviewError('FILE');
  } finally {
    stop?.();
  }
}

/**
 * Decodes a picture if its file is complete.
 *
 * @param blob the picture
 * @param lastBytes the end of a complete file
 * @returns the picture
 * @throws {PreviewError} if the end is missing
 */
async function decodeImage(blob: Blob, lastBytes: readonly number[]): Promise<ImageBitmap> {
  const end = new Uint8Array(await blob.slice(-lastBytes.length).arrayBuffer());
  if (!lastBytes.every((byte, index) => byte === end[index])) {
    throw new PreviewError('FILE');
  }
  return createImageBitmap(blob);
}

/** A picture as a document with one page. */
class ImagePreview implements PreviewDocument {
  readonly kind = 'IMAGE';

  readonly pageCount = 1;

  readonly pages: readonly [PreviewPageInfo];

  /** The decoded picture until closing. */
  #image: ImageBitmap | undefined;

  /**
   * Creates the document.
   *
   * @param image the picture; belongs to the document from now on
   */
  constructor(image: ImageBitmap) {
    this.#image = image;
    this.pages = [{ size: { width: image.width, height: image.height } }];
  }

  /** @inheritdoc */
  draw(
    _page: number,
    width: number,
    rotation: Rotation,
    signal: AbortSignal,
  ): Promise<DrawnPage | undefined> {
    const image = this.#image;
    if (image === undefined || signal.aborted) {
      return Promise.resolve(undefined);
    }
    const [{ size }] = this.pages;
    const across = rotation % 180 !== 0;
    const turned = across ? { width: size.height, height: size.width } : size;
    const scale = scaleFor(turned, width);
    const canvas = document.createElement('canvas');
    canvas.width = wholePixels(turned.width * scale);
    canvas.height = wholePixels(turned.height * scale);
    const context = canvas.getContext('2d');
    if (context === null) {
      this.close();
      return Promise.reject(new PreviewError('FILE'));
    }
    context.fillStyle = PAPER;
    context.fillRect(0, 0, canvas.width, canvas.height);
    context.imageSmoothingQuality = 'high';
    context.translate(canvas.width / 2, canvas.height / 2);
    context.rotate((rotation * Math.PI) / 180);
    const [drawnWidth, drawnHeight] = across
      ? [canvas.height, canvas.width]
      : [canvas.width, canvas.height];
    context.drawImage(image, -drawnWidth / 2, -drawnHeight / 2, drawnWidth, drawnHeight);
    return Promise.resolve({ canvas, incomplete: false });
  }

  /** @inheritdoc */
  readText(): Promise<undefined> {
    return Promise.resolve(undefined);
  }

  /** @inheritdoc */
  close(): void {
    this.#image?.close();
    this.#image = undefined;
  }
}

/**
 * Lets pdf.js decode the pictures of a document and drops it again. That only saves time later, so a
 * failure does not matter.
 *
 * @param task the document
 */
async function warmUp(task: PDFDocumentLoadingTask): Promise<void> {
  try {
    const pdf = await task.promise;
    await (await pdf.getPage(1)).getOperatorList();
  } catch {
    // The letter itself may still be shown.
  } finally {
    await task.destroy().catch(() => undefined);
  }
}

/** A PDF, drawn by pdf.js. */
class PdfPreview implements PreviewDocument {
  readonly kind = 'PDF';

  /** The pages; filled by {@link open}. */
  pages: readonly PreviewPageInfo[] = [];

  /** Whether VERA made the file. */
  readonly #origin: PreviewOrigin;

  /** Ends everything that is still waiting. */
  readonly #closing = new AbortController();

  /** Fails with closing. */
  readonly #closed: Promise<never>;

  /** Pages with something missing. */
  readonly #incomplete = new Set<number>();

  #worker: Worker | undefined;
  #task: PDFDocumentLoadingTask | undefined;
  #pdf: PDFDocumentProxy | undefined;

  /** pdf.js has left something out since it last forgot its fonts and images. */
  #warned = false;

  /**
   * Pages that the worker may still be working on: the one being drawn and cancelled ones, which it
   * finishes nevertheless. A warning may belong to any of them.
   */
  readonly #suspects = new Set<number>();

  /** The time was over, so the worker is ended without waiting for it. */
  #overtime = false;

  /** The last page in the row of those to draw. */
  #last: Promise<unknown> = Promise.resolve();

  /**
   * Creates the preview without opening anything.
   *
   * @param origin whether VERA made the file
   */
  constructor(origin: PreviewOrigin) {
    this.#origin = origin;
    this.#closed = new Promise<never>((_, reject) => {
      this.#closing.signal.addEventListener('abort', () => {
        reject(new PreviewError('FILE'));
      });
    });
    // Closing is no failure if nobody waits.
    this.#closed.catch(() => undefined);
  }

  /**
   * The number of pages.
   *
   * @returns the number
   */
  get pageCount(): number {
    return this.pages.length;
  }

  /**
   * Starts the worker and reads the pages.
   *
   * @param pdfjs pdf.js
   * @param blob the PDF
   */
  async open(pdfjs: PdfJs, blob: Blob): Promise<void> {
    try {
      const port = await this.#startWorker();
      const data = new Uint8Array(await blob.arrayBuffer());
      this.pages = await this.#limited(() => this.#readPages(pdfjs, port, data));
    } catch (error: unknown) {
      this.close();
      throw error instanceof PreviewError ? error : new PreviewError('FILE');
    }
    if (this.#warned) {
      // It is unknown which pages are affected, so none may look complete.
      this.pages.forEach((_, index) => this.#incomplete.add(index + 1));
      this.#warned = false;
    }
  }

  /** @inheritdoc */
  async draw(
    page: number,
    width: number,
    rotation: Rotation,
    signal: AbortSignal,
  ): Promise<DrawnPage | undefined> {
    const canvas = document.createElement('canvas');
    try {
      const drawn = await this.#inTurn(signal, () =>
        // A browser draws nothing in a hidden tab, so that time does not count.
        this.#limited(() => this.#render(canvas, page, width, rotation, signal), true),
      );
      if (drawn === true) {
        return { canvas, incomplete: this.#incomplete.has(page) };
      }
    } catch (error: unknown) {
      releaseCanvas(canvas);
      throw error;
    }
    releaseCanvas(canvas);
    return undefined;
  }

  /** @inheritdoc */
  async readText(page: number, signal: AbortSignal): Promise<string | undefined> {
    return this.#origin === 'VERA'
      ? this.#inTurn(signal, () =>
          this.#limited(async () => {
            const pdf = this.#openPdf();
            const text = await textOf(await pdf.getPage(page));
            // Otherwise pdf.js would not warn again about a font when the page is drawn.
            await this.#forgetAfterWarning(pdf);
            return text;
          }),
        )
      : undefined;
  }

  /** @inheritdoc */
  close(): void {
    if (this.#closing.signal.aborted) {
      return;
    }
    this.#closing.abort();
    this.#pdf = undefined;
    const [worker, task] = [this.#worker, this.#task];
    /** Ends the worker and removes what pdf.js could not. */
    function end(): void {
      worker?.terminate();
      if (task !== undefined) {
        removeFonts(task.docId);
      }
    }
    const tidied = task?.destroy().catch(() => undefined);
    if (tidied === undefined || this.#overtime) {
      end();
    } else {
      // pdf.js removes its fonts from the page only after an answer of its worker.
      void Promise.race([tidied, pause(CLOSING_MS)]).then(end);
    }
  }

  /**
   * Does something when everything before it is done, and closes the document if it fails.
   *
   * @param signal whether it is still needed
   * @param work what to do
   * @returns its result, or nothing if it is no longer needed
   */
  #inTurn<T>(signal: AbortSignal, work: () => Promise<T>): Promise<T | undefined> {
    const turn = this.#last.then(async () => {
      if (signal.aborted || this.#closing.signal.aborted) {
        return undefined;
      }
      try {
        return await work();
      } catch {
        if (this.#isClosed()) {
          return undefined;
        }
        this.close();
        throw new PreviewError('FILE');
      }
    });
    this.#last = turn.catch(() => undefined);
    return turn;
  }

  /**
   * Reads the signal again after waiting.
   *
   * @returns whether the document is closed
   */
  #isClosed(): boolean {
    return this.#closing.signal.aborted;
  }

  /**
   * The document of pdf.js.
   *
   * @returns the document
   */
  #openPdf(): PDFDocumentProxy {
    if (this.#pdf === undefined) {
      throw new PreviewError('FILE');
    }
    return this.#pdf;
  }

  /**
   * Starts the worker. Loading it is not limited, since a slow connection is no fault of the file.
   *
   * @returns the worker as soon as pdf.js runs in it
   */
  async #startWorker(): Promise<Worker> {
    let worker: Worker;
    try {
      worker = new Worker(new URL('./pdf.worker.ts', import.meta.url), { type: 'module' });
    } catch {
      throw new PreviewError('LIBRARY');
    }
    this.#worker = worker;
    await this.#untilClosed(
      new Promise<void>((resolve, reject) => {
        worker.addEventListener('message', ({ data }: MessageEvent<unknown>) => {
          if (data === WORKER_READY) {
            resolve();
          } else if (data === WORKER_WARNING) {
            this.#warned = true;
            this.#suspects.forEach((page) => this.#incomplete.add(page));
          }
        });
        worker.addEventListener('error', () => {
          reject(new PreviewError('LIBRARY'));
        });
      }),
    );
    return worker;
  }

  /**
   * Opens the PDF and reads the sizes of its pages.
   *
   * @param pdfjs pdf.js
   * @param port the worker
   * @param data the PDF
   * @returns the pages
   */
  async #readPages(
    pdfjs: PdfJs,
    port: Worker,
    data: Uint8Array<ArrayBuffer>,
  ): Promise<PreviewPageInfo[]> {
    const folder = `/assets/pdfjs-${pdfjs.version}/`;
    const options = {
      // The worker warns, and its entry turns that into a sign. The page itself stays silent; what is
      // missing there was reported by the worker before.
      worker: pdfjs.PDFWorker.create({ port, verbosity: VERBOSITY_WARNINGS }),
      verbosity: VERBOSITY_SILENT,
      stopAtErrors: false,
      maxImageSize: MAX_IMAGE_PIXELS,
      enableXfa: false,
      // The policy of VERA forbids WebAssembly; fonts of the device would change the document.
      useWasm: false,
      useSystemFonts: false,
      // Firefox shows a cut image without a warning when it decodes it itself.
      isImageDecoderSupported: false,
      standardFontDataUrl: folder,
      wasmUrl: folder,
    };
    this.#task = pdfjs.getDocument({ ...options, data });
    const pdf = await this.#task.promise;
    this.#pdf = pdf;
    const pages: PreviewPageInfo[] = [];
    for (let number = 1; number <= pdf.numPages; number += 1) {
      const { width, height } = (await pdf.getPage(number)).getViewport({ scale: 1 });
      pages.push({ size: { width, height } });
    }
    if (this.#origin === 'FOREIGN') {
      // Only letters are scans.
      await warmUp(pdfjs.getDocument({ ...options, data: warmUpPdf() }));
    }
    return pages;
  }

  /**
   * Lets pdf.js draw a page and notes whether something is missing.
   *
   * @param canvas the image to draw on
   * @param number number of the page
   * @param width wanted width
   * @param rotation turn of the page
   * @param signal ends drawing
   * @returns whether the page is finished and still needed
   */
  async #render(
    canvas: HTMLCanvasElement,
    number: number,
    width: number,
    rotation: Rotation,
    signal: AbortSignal,
  ): Promise<boolean> {
    const pdf = this.#openPdf();
    // A cancelled page may have warned after its turn.
    await this.#forgetAfterWarning(pdf);
    const page = await pdf.getPage(number);
    if (signal.aborted) {
      return false;
    }
    const turn = (page.rotate + rotation) % 360;
    const viewport = page.getViewport({
      scale: scaleFor(page.getViewport({ scale: 1, rotation: turn }), width),
      rotation: turn,
    });
    canvas.width = wholePixels(viewport.width);
    canvas.height = wholePixels(viewport.height);
    this.#suspects.add(number);
    if (await finished(page.render({ canvas, viewport }), signal)) {
      this.#suspects.delete(number);
    }
    page.cleanup();
    await this.#forgetAfterWarning(pdf);
    return !signal.aborted;
  }

  /**
   * Lets pdf.js forget fonts and images after a warning. It warns only once about a font that several
   * pages use, so the next page would look complete.
   *
   * @param pdf the document
   */
  async #forgetAfterWarning(pdf: PDFDocumentProxy): Promise<void> {
    while (this.#warned && !this.#isClosed()) {
      this.#warned = false;
      try {
        await pdf.cleanup();
      } catch {
        // pdf.js has not put a cancelled page away yet.
        this.#warned = true;
        await pause(RETRY_MS);
      }
    }
  }

  /**
   * Waits for work of pdf.js, but not longer than allowed.
   *
   * @param work starts the work
   * @param onlyVisible whether time in a hidden tab does not count
   * @returns its result
   */
  async #limited<T>(work: () => Promise<T>, onlyVisible = false): Promise<T> {
    let stop: (() => void) | undefined;
    const limit = new Promise<never>((_, reject) => {
      stop = startLimit(() => {
        this.#overtime = true;
        reject(new PreviewError('FILE'));
      }, onlyVisible);
    });
    try {
      return await this.#untilClosed(Promise.race([work(), limit]));
    } finally {
      stop?.();
    }
  }

  /**
   * Waits for something, but not beyond closing: an ended worker never answers.
   *
   * @param work what to wait for
   * @returns its result
   */
  #untilClosed<T>(work: Promise<T>): Promise<T> {
    return Promise.race([work, this.#closed]);
  }
}

/**
 * Waits until a page is drawn, or cancels it when nobody needs it any more.
 *
 * @param task the drawing
 * @param signal ends it
 * @returns whether the page was finished
 */
async function finished(task: RenderTask, signal: AbortSignal): Promise<boolean> {
  /** Ends drawing. */
  function cancel(): void {
    task.cancel();
  }
  signal.addEventListener('abort', cancel);
  try {
    await task.promise;
    return true;
  } catch (error: unknown) {
    if (signal.aborted) {
      return false;
    }
    throw error;
  } finally {
    signal.removeEventListener('abort', cancel);
  }
}

/**
 * Starts the time limit.
 *
 * @param onEnd what to do when the time is over
 * @param onlyVisible whether time in a hidden tab does not count
 * @returns the function that ends it
 */
function startLimit(onEnd: () => void, onlyVisible: boolean): () => void {
  let left = TIME_LIMIT_MS;
  let since = performance.now();
  let timer: ReturnType<typeof setTimeout> | undefined;

  /** Lets the time run, or pauses it while the tab is hidden. */
  function run(): void {
    if (timer !== undefined) {
      clearTimeout(timer);
      timer = undefined;
      left -= performance.now() - since;
    }
    if (!onlyVisible || !document.hidden) {
      since = performance.now();
      timer = setTimeout(onEnd, left);
    }
  }

  run();
  document.addEventListener('visibilitychange', run);
  return () => {
    document.removeEventListener('visibilitychange', run);
    clearTimeout(timer);
  };
}

/**
 * Waits.
 *
 * @param milliseconds how long
 * @returns a promise that is fulfilled then
 */
function pause(milliseconds: number): Promise<void> {
  return new Promise((resolve) => {
    setTimeout(resolve, milliseconds);
  });
}

/**
 * Removes the fonts of a PDF from the page if pdf.js did not get to it. They hold data of the file
 * (FR-026).
 *
 * @param docId name that pdf.js gave the document; its fonts begin with it
 */
function removeFonts(docId: string): void {
  [...document.fonts]
    .filter(({ family }) => family.replace(/["']/g, '').startsWith(`g_${docId}_`))
    .forEach((font) => document.fonts.delete(font));
}

/**
 * Calculates how much a page is enlarged, within the limits of a canvas (FR-023).
 *
 * @param size the page
 * @param width wanted width
 * @returns the scale
 */
function scaleFor(size: PageSize, width: number): number {
  return Math.min(
    width / size.width,
    Math.sqrt(MAX_CANVAS_PIXELS / (size.width * size.height)),
    MAX_CANVAS_SIDE / Math.max(size.width, size.height),
  );
}

/**
 * Rounds down to whole pixels, so that the limits hold, but not because of the inaccuracy of a division.
 *
 * @param length calculated length
 * @returns at least one pixel
 */
function wholePixels(length: number): number {
  return Math.max(1, Math.floor(length + 0.001));
}

/**
 * Reads the text of a page in its order.
 *
 * @param page the page
 * @returns the text
 */
async function textOf(page: PDFPageProxy): Promise<string> {
  const { items } = await page.getTextContent();
  return items
    .map((item) => ('str' in item ? item.str + (item.hasEOL ? '\n' : '') : ''))
    .join('')
    .trim();
}
