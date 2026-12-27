/**
 * Tests of the only place that knows pdf.js (032 FR-020 to FR-023, FR-026, FR-027, FR-030, FR-033,
 * FR-034; research R1, R4, R5; data-model.md „PreviewDocument“). pdf.js is replaced by a fake; the E2E
 * tests check the real one.
 */
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { WORKER_READY, WORKER_WARNING } from './pdfWorkerMessages';
import { PreviewError, openPreviewDocument, type PreviewDocument } from './previewDocument';

/** What a page of the fake does while it is drawn. */
type Drawing = () => Promise<void> | void;

/** The fake pdf.js; every test sets what it needs. */
const fake = vi.hoisted(() => ({
  version: '1.2.3',
  sizes: [] as [number, number][],
  rotate: 0,
  drawing: new Map<number, () => Promise<void> | void>(),
  open: undefined as (() => Promise<void>) | undefined,
  getDocument: vi.fn(),
  createWorker: vi.fn(),
  render: vi.fn(),
  cancel: vi.fn(),
  getTextContent: vi.fn(),
  getOperatorList: vi.fn(),
  cleanupPage: vi.fn(),
  cleanup: vi.fn(),
  destroy: vi.fn(),
  destroyWarmUp: vi.fn(),
}));

vi.mock('pdfjs-dist/legacy/build/pdf.mjs', () => ({
  version: fake.version,
  PDFWorker: { create: fake.createWorker },
  getDocument: fake.getDocument,
}));

/** Stands for the browser's worker; it reports that it is ready as soon as someone listens. */
class FakeWorker extends EventTarget {
  /** All workers of a test. */
  static readonly all: FakeWorker[] = [];

  /** What the worker says after its start. */
  static start: 'READY' | 'BROKEN' | 'SILENT' = 'READY';

  readonly terminate = vi.fn();

  /**
   * Starts the worker.
   *
   * @param url address of the script
   * @param options options of the browser
   */
  constructor(
    readonly url: URL,
    readonly options: WorkerOptions,
  ) {
    super();
    FakeWorker.all.push(this);
    queueMicrotask(() => {
      if (FakeWorker.start === 'READY') {
        this.say(WORKER_READY);
      } else if (FakeWorker.start === 'BROKEN') {
        this.dispatchEvent(new Event('error'));
      }
    });
  }

  /**
   * Sends a message to the page.
   *
   * @param data the message
   */
  say(data: unknown): void {
    this.dispatchEvent(new MessageEvent('message', { data }));
  }
}

/**
 * The page object of the fake.
 *
 * @param number number of the page
 * @returns the parts of a page that the preview uses
 */
function fakePage(number: number): object {
  const [width, height] = fake.sizes[number - 1] ?? [0, 0];
  return {
    rotate: fake.rotate,
    /**
     * Calculates the size after zoom and rotation.
     *
     * @param options zoom and rotation
     * @param options.scale the zoom
     * @param options.rotation the rotation; without it the one stored in the page
     * @returns the size
     */
    getViewport: ({ scale, rotation = fake.rotate }: { scale: number; rotation?: number }) => {
      const turned = rotation % 180 !== 0;
      return {
        width: (turned ? height : width) * scale,
        height: (turned ? width : height) * scale,
        rotation,
      };
    },
    /**
     * Notes the call and does what the test wants.
     *
     * @param parameters the parameters
     * @returns the task
     */
    render: (parameters: object) => {
      fake.render({ number, ...parameters });
      let fail: ((reason: Error) => void) | undefined;
      const cancelled = new Promise<never>((_, reject) => {
        fail = reject;
      });
      return {
        promise: Promise.race([Promise.resolve(fake.drawing.get(number)?.()), cancelled]),
        /** Ends drawing with a failure, as pdf.js does. */
        cancel: () => {
          fake.cancel(number);
          fail?.(new Error('Rendering cancelled'));
        },
      };
    },
    getTextContent: fake.getTextContent,
    getOperatorList: fake.getOperatorList,
    cleanup: fake.cleanupPage,
  };
}

/** The document object of the fake. */
const fakeDocument = {
  /**
   * The number of pages.
   *
   * @returns the number
   */
  get numPages() {
    return fake.sizes.length;
  },
  /**
   * Finds a page.
   *
   * @param number its number
   * @returns the page
   */
  getPage: (number: number) => Promise.resolve(fakePage(number)),
  cleanup: fake.cleanup,
};

/** Address of the assets of VERA. */
const FOLDER = '/assets/pdfjs-1.2.3/';

/** A PDF as the server delivers it; its content does not matter to the fake. */
const PDF = new Blob(['%PDF-1.7'], { type: 'application/pdf' });

/** Never cancelled. */
const { signal } = new AbortController();

/**
 * The worker of the test.
 *
 * @returns the last one
 */
function worker(): FakeWorker {
  const last = FakeWorker.all.at(-1);
  if (last === undefined) {
    throw new Error('Es läuft kein Worker.');
  }
  return last;
}

/** Lets the worker of the fake warn. */
function warn(): void {
  worker().say(WORKER_WARNING);
}

/**
 * Sets pages in A4 and what happens while they are drawn.
 *
 * @param drawings one entry for each page
 */
function pages(...drawings: Drawing[]): void {
  fake.sizes = drawings.map(() => [595, 842]);
  drawings.forEach((drawing, index) => fake.drawing.set(index + 1, drawing));
}

/**
 * Reads the kind of failure.
 *
 * @param action what fails
 * @returns the kind, or what else was thrown
 */
async function problemOf(action: Promise<unknown>): Promise<unknown> {
  const error: unknown = await action.then(
    () => 'kein Fehler',
    (reason: unknown) => reason,
  );
  return error instanceof PreviewError ? error.problem : error;
}

/**
 * Does nothing; a page without peculiarities.
 *
 * @returns nothing
 */
const fine: Drawing = () => undefined;

/**
 * Never ends.
 *
 * @returns a promise without an end
 */
const endless = (): Promise<void> => new Promise(() => undefined);

/** The fonts of the page; jsdom has none. */
const fonts = new Set<{ family: string }>();

/**
 * Hides or shows the tab.
 *
 * @param hidden whether another tab is in front
 */
function setHidden(hidden: boolean): void {
  vi.spyOn(document, 'hidden', 'get').mockReturnValue(hidden);
  document.dispatchEvent(new Event('visibilitychange'));
}

beforeEach(() => {
  FakeWorker.all.length = 0;
  FakeWorker.start = 'READY';
  vi.stubGlobal('Worker', FakeWorker);
  fake.drawing.clear();
  fake.open = undefined;
  fake.rotate = 0;
  fake.createWorker.mockReset().mockImplementation((options: object) => options);
  fake.getDocument.mockReset().mockImplementation(() => ({
    docId: 'd1',
    promise: (fake.open?.() ?? Promise.resolve()).then(() => fakeDocument),
    // A letter comes first, then the PDF that prepares the decoder.
    destroy: fake.getDocument.mock.calls.length > 1 ? fake.destroyWarmUp : fake.destroy,
  }));
  fonts.clear();
  Object.defineProperty(document, 'fonts', { configurable: true, value: fonts });
  fake.destroy.mockReset().mockResolvedValue(undefined);
  fake.destroyWarmUp.mockReset().mockResolvedValue(undefined);
  fake.cleanup.mockReset().mockResolvedValue(undefined);
  fake.render.mockReset();
  fake.cancel.mockReset();
  fake.cleanupPage.mockReset();
  fake.getTextContent.mockReset().mockResolvedValue({ items: [] });
  fake.getOperatorList.mockReset().mockResolvedValue({});
  pages(fine);
});

afterEach(() => {
  vi.restoreAllMocks();
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('openPreviewDocument', () => {
  it('nennt Art, Seitenzahl und Maße', async () => {
    fake.sizes = [
      [595, 842],
      [842, 595],
    ];

    const preview = await openPreviewDocument(PDF, 'VERA', signal);

    expect(preview.kind).toBe('PDF');
    expect(preview.pageCount).toBe(2);
    expect(preview.pages).toEqual([
      { size: { width: 595, height: 842 } },
      { size: { width: 842, height: 595 } },
    ]);
  });

  it('öffnet ohne WebAssembly, Systemschriften, Skripte und fremde Adressen (FR-020, FR-022)', async () => {
    await openPreviewDocument(PDF, 'FOREIGN', signal);

    const options = fake.getDocument.mock.calls[0]?.[0] as Record<string, unknown>;
    expect(options).toMatchObject({
      useWasm: false,
      useSystemFonts: false,
      isImageDecoderSupported: false,
      stopAtErrors: false,
      enableXfa: false,
      standardFontDataUrl: FOLDER,
      wasmUrl: FOLDER,
    });
    expect(options).not.toHaveProperty('url');
    expect(options.data).toBeInstanceOf(Uint8Array);
  });

  it('lässt höchstens 40 Megapixel je Bild zu (FR-023)', async () => {
    await openPreviewDocument(PDF, 'FOREIGN', signal);

    expect(fake.getDocument.mock.calls[0]?.[0]).toMatchObject({ maxImageSize: 40_000_000 });
  });

  it('lässt Warnungen nur im Worker entstehen, nie in der Konsole der Seite (FR-027)', async () => {
    await openPreviewDocument(PDF, 'FOREIGN', signal);

    expect(fake.createWorker).toHaveBeenCalledWith({ port: worker(), verbosity: 1 });
    expect(fake.getDocument.mock.calls[0]?.[0]).toMatchObject({ verbosity: 0 });
  });

  it('bereitet den Dekoder vor, bevor eine Seite eines Schreibens erscheint (SC-002)', async () => {
    await openPreviewDocument(PDF, 'FOREIGN', signal);

    expect(fake.getDocument).toHaveBeenCalledTimes(2);
    const [file, warmUp] = fake.getDocument.mock.calls.map(([options]) => options as object);
    expect({ ...warmUp, data: undefined }).toEqual({ ...file, data: undefined });
    expect(fake.getOperatorList).toHaveBeenCalledTimes(1);
    expect(fake.destroyWarmUp).toHaveBeenCalledTimes(1);
    expect(fake.destroy).not.toHaveBeenCalled();
  });

  it('zeigt das Schreiben auch, wenn die Vorbereitung misslingt', async () => {
    fake.getOperatorList.mockRejectedValue(new Error('kaputt'));

    const preview = await openPreviewDocument(PDF, 'FOREIGN', signal);

    expect(preview.pageCount).toBe(1);
    expect(fake.destroyWarmUp).toHaveBeenCalledTimes(1);
  });

  it('bereitet für Dokumente von VERA nichts vor, sie enthalten keine Scans', async () => {
    await openPreviewDocument(PDF, 'VERA', signal);

    expect(fake.getDocument).toHaveBeenCalledTimes(1);
  });

  it.each(['image/tiff', 'text/html', ''])('lehnt das Format „%s“ ab', async (type) => {
    const opening = openPreviewDocument(new Blob(['x'], { type }), 'FOREIGN', signal);

    expect(await problemOf(opening)).toBe('FILE');
    expect(FakeWorker.all).toEqual([]);
  });

  it('meldet einen Worker, der im Browser nicht läuft (FR-034)', async () => {
    FakeWorker.start = 'BROKEN';

    expect(await problemOf(openPreviewDocument(PDF, 'VERA', signal))).toBe('LIBRARY');
    expect(worker().terminate).toHaveBeenCalled();
  });

  it('meldet einen Browser ohne Worker (FR-034)', async () => {
    vi.stubGlobal('Worker', undefined);

    expect(await problemOf(openPreviewDocument(PDF, 'VERA', signal))).toBe('LIBRARY');
  });

  it('meldet eine nicht lesbare Datei ohne den Text von pdf.js (FR-027)', async () => {
    const output = vi.spyOn(console, 'error');
    fake.open = vi.fn().mockRejectedValue(new Error('Invalid PDF: Erika Mustermann'));

    const error: unknown = await openPreviewDocument(PDF, 'FOREIGN', signal).catch(
      (reason: unknown) => reason,
    );

    expect(error).toBeInstanceOf(PreviewError);
    expect((error as PreviewError).problem).toBe('FILE');
    expect(String(error)).not.toContain('Erika');
    expect((error as PreviewError).cause).toBeUndefined();
    expect(output).not.toHaveBeenCalled();
    expect(worker().terminate).toHaveBeenCalled();
  });

  it('bricht nach 15 Sekunden ab und beendet den Worker (FR-023)', async () => {
    vi.useFakeTimers();
    fake.open = endless;
    const problem = problemOf(openPreviewDocument(PDF, 'FOREIGN', signal));

    await vi.advanceTimersByTimeAsync(14_999);
    expect(worker().terminate).not.toHaveBeenCalled();
    await vi.advanceTimersByTimeAsync(1);

    expect(await problem).toBe('FILE');
    expect(worker().terminate).toHaveBeenCalled();
  });

  it('gibt alles frei, wenn die Vorschau während des Ladens geschlossen wird (FR-026)', async () => {
    fake.open = endless;
    const closing = new AbortController();
    const opening = problemOf(openPreviewDocument(PDF, 'VERA', closing.signal));
    await vi.waitFor(() => {
      expect(fake.getDocument).toHaveBeenCalled();
    });

    closing.abort();

    await opening;
    expect(fake.destroy).toHaveBeenCalled();
    await vi.waitFor(() => {
      expect(worker().terminate).toHaveBeenCalled();
    });
  });

  it('startet keinen Worker mehr, wenn schon geschlossen ist', async () => {
    await problemOf(openPreviewDocument(PDF, 'VERA', AbortSignal.abort()));

    expect(FakeWorker.all).toEqual([]);
  });
});

describe('PreviewDocument.draw', () => {
  /**
   * Opens a document.
   *
   * @param origin where it comes from
   * @returns the document
   */
  function open(origin: 'VERA' | 'FOREIGN' = 'FOREIGN'): Promise<PreviewDocument> {
    return openPreviewDocument(PDF, origin, signal);
  }

  it('zeichnet die Seite in der verlangten Breite', async () => {
    const drawn = await (await open()).draw(1, 1190, 0, signal);

    expect(drawn?.canvas.width).toBe(1190);
    expect(drawn?.canvas.height).toBe(1684);
    expect(fake.render).toHaveBeenCalledWith(
      expect.objectContaining({ number: 1, canvas: drawn?.canvas }),
    );
  });

  it('dreht die Seite und passt sie in die Breite ein (FR-014)', async () => {
    const drawn = await (await open()).draw(1, 842, 90, signal);

    expect(drawn?.canvas.width).toBe(842);
    expect(drawn?.canvas.height).toBe(595);
  });

  it('beachtet eine im PDF gespeicherte Drehung und dreht von dort weiter', async () => {
    fake.rotate = 90;
    const preview = await open();
    expect(preview.pages[0]?.size).toEqual({ width: 842, height: 595 });

    await preview.draw(1, 842, 0, signal);
    await preview.draw(1, 595, 90, signal);

    const [first, second] = fake.render.mock.calls.map(
      ([parameters]) => (parameters as { viewport: { rotation: number } }).viewport.rotation,
    );
    expect([first, second]).toEqual([90, 180]);
  });

  it('zeichnet höchstens 16 Megapixel und behält das Seitenverhältnis (FR-023)', async () => {
    const drawn = await (await open()).draw(1, 10_000, 0, signal);

    const { width = 0, height = 0 } = drawn?.canvas ?? {};
    expect(width * height).toBeLessThanOrEqual(16_000_000);
    expect(width * height).toBeGreaterThan(15_900_000);
    expect(height / width).toBeCloseTo(842 / 595, 2);
  });

  it('begrenzt auch die Kanten einer extrem langen Seite', async () => {
    fake.sizes = [[10, 200_000]];

    const drawn = await (await open()).draw(1, 1000, 0, signal);

    expect(drawn?.canvas.height).toBeLessThanOrEqual(16_384);
    expect(drawn?.canvas.width).toBeGreaterThanOrEqual(1);
  });

  it('zeichnet immer nur eine Seite gleichzeitig (research R4)', async () => {
    let finish: (() => void) | undefined;
    const drawing = new Promise<void>((resolve) => {
      finish = resolve;
    });
    pages(() => drawing, fine);
    const preview = await open();

    const first = preview.draw(1, 100, 0, signal);
    const second = preview.draw(2, 100, 0, signal);
    await vi.waitFor(() => {
      expect(fake.render).toHaveBeenCalledTimes(1);
    });
    finish?.();
    await Promise.all([first, second]);

    expect(fake.render).toHaveBeenCalledTimes(2);
  });

  it('kennzeichnet genau die Seite mit der Warnung, auch beim nächsten Zeichnen (FR-030)', async () => {
    let warnings = 1;
    pages(
      fine,
      () => {
        if (warnings > 0) {
          warnings -= 1;
          warn();
        }
      },
      fine,
    );
    const preview = await open();

    const marks: unknown[] = [];
    for (const page of [1, 2, 3, 2]) {
      marks.push((await preview.draw(page, 100, 0, signal))?.incomplete);
    }

    expect(marks).toEqual([false, true, false, true]);
  });

  it('vergisst nach einer Warnung Schriften und Bilder, damit auch die nächste Seite warnt', async () => {
    pages(warn, fine);
    const preview = await open();

    await preview.draw(1, 100, 0, signal);
    expect(fake.cleanup).toHaveBeenCalledTimes(1);
    await preview.draw(2, 100, 0, signal);
    expect(fake.cleanup).toHaveBeenCalledTimes(1);
  });

  it('kennzeichnet alle Seiten, wenn schon beim Öffnen gewarnt wurde (FR-030)', async () => {
    pages(fine, fine);
    fake.open = vi.fn(() => {
      warn();
      return Promise.resolve();
    });
    const preview = await open();

    expect((await preview.draw(1, 100, 0, signal))?.incomplete).toBe(true);
    expect((await preview.draw(2, 100, 0, signal))?.incomplete).toBe(true);
  });

  it('liest den Text nur aus Dokumenten von VERA (FR-021, FR-033)', async () => {
    fake.getTextContent.mockResolvedValue({
      items: [
        { str: 'Versicherungsschein', hasEOL: true },
        { type: 'beginMarkedContent' },
        { str: 'Schlepper', hasEOL: false },
      ],
    });

    const own = await open('VERA');
    expect(await own.readText(1, signal)).toBe('Versicherungsschein\nSchlepper');
    expect(fake.render).not.toHaveBeenCalled();
    fake.getTextContent.mockClear();

    expect(await (await open('FOREIGN')).readText(1, signal)).toBeUndefined();
    expect(fake.getTextContent).not.toHaveBeenCalled();
  });

  it('gibt nach dem Zeichnen die Daten der Seite frei', async () => {
    await (await open()).draw(1, 100, 0, signal);

    expect(fake.cleanupPage).toHaveBeenCalledTimes(1);
  });

  it('überspringt eine Seite, die nicht mehr gebraucht wird', async () => {
    const preview = await open();

    expect(await preview.draw(1, 100, 0, AbortSignal.abort())).toBeUndefined();
    expect(fake.render).not.toHaveBeenCalled();
  });

  it('beendet nach 15 Sekunden den Worker (FR-023)', async () => {
    pages(endless);
    const preview = await open();
    vi.useFakeTimers();
    const problem = problemOf(preview.draw(1, 100, 0, signal));

    await vi.advanceTimersByTimeAsync(15_000);

    expect(await problem).toBe('FILE');
    expect(worker().terminate).toHaveBeenCalled();
  });

  it('meldet einen Fehler beim Zeichnen ohne den Text von pdf.js (FR-027)', async () => {
    pages(() => Promise.reject(new Error('Erika Mustermann')));

    const error: unknown = await (
      await open()
    )
      .draw(1, 100, 0, signal)
      .catch((reason: unknown) => reason);

    expect(error).toBeInstanceOf(PreviewError);
    expect(String(error)).not.toContain('Erika');
  });

  it('beendet beim Schließen den Worker und zeichnet nichts mehr (FR-026)', async () => {
    pages(endless, fine);
    const preview = await open();
    const running = preview.draw(1, 100, 0, signal);
    const waiting = preview.draw(2, 100, 0, signal);
    await vi.waitFor(() => {
      expect(fake.render).toHaveBeenCalledTimes(1);
    });

    preview.close();
    preview.close();

    expect(await running).toBeUndefined();
    expect(await waiting).toBeUndefined();
    expect(fake.render).toHaveBeenCalledTimes(1);
    expect(worker().terminate).toHaveBeenCalledTimes(1);
    expect(fake.destroy).toHaveBeenCalledTimes(1);
  });

  it('lässt pdf.js seine Schriften löschen, bevor der Worker endet (FR-026)', async () => {
    let finish: (() => void) | undefined;
    fake.destroy.mockReturnValue(
      new Promise<void>((resolve) => {
        finish = resolve;
      }),
    );
    const preview = await open();

    preview.close();
    await Promise.resolve();
    expect(worker().terminate).not.toHaveBeenCalled();
    finish?.();

    await vi.waitFor(() => {
      expect(worker().terminate).toHaveBeenCalled();
    });
  });

  it('beendet einen beschäftigten Worker nach einer Sekunde und löscht die Schriften selbst (FR-026)', async () => {
    fake.destroy.mockReturnValue(endless());
    const preview = await open();
    fonts.add({ family: 'g_d1_f1' });
    fonts.add({ family: '"g_d1_f2"' });
    fonts.add({ family: 'g_d10_f1' });
    vi.useFakeTimers();

    preview.close();
    await vi.advanceTimersByTimeAsync(1000);

    expect(worker().terminate).toHaveBeenCalled();
    expect([...fonts]).toEqual([{ family: 'g_d10_f1' }]);
  });

  it('bricht eine Seite ab, die niemand mehr braucht, und zeichnet gleich die nächste', async () => {
    pages(endless, fine);
    const preview = await open();
    const leaving = new AbortController();
    const first = preview.draw(1, 100, 0, leaving.signal);
    const second = preview.draw(2, 100, 0, signal);
    await vi.waitFor(() => {
      expect(fake.render).toHaveBeenCalledTimes(1);
    });

    leaving.abort();

    expect(await first).toBeUndefined();
    expect((await second)?.incomplete).toBe(false);
    expect(fake.cancel).toHaveBeenCalledExactlyOnceWith(1);
    expect(worker().terminate).not.toHaveBeenCalled();
  });

  it('merkt sich die Warnung einer abgebrochenen Seite, auch wenn sie später kommt (FR-030)', async () => {
    let first: Drawing = endless;
    pages(() => first(), warn, fine);
    const preview = await open();
    const leaving = new AbortController();
    const cancelled = preview.draw(1, 100, 0, leaving.signal);
    await vi.waitFor(() => {
      expect(fake.render).toHaveBeenCalledTimes(1);
    });
    leaving.abort();
    await cancelled;

    // The worker still works on page 1 while page 2 is drawn, so the warning may belong to either.
    expect((await preview.draw(2, 100, 0, signal))?.incomplete).toBe(true);
    first = fine;
    expect((await preview.draw(1, 100, 0, signal))?.incomplete).toBe(true);
    expect((await preview.draw(3, 100, 0, signal))?.incomplete).toBe(false);
  });

  it('wartet mit dem Vergessen, bis pdf.js die abgebrochene Seite weggeräumt hat', async () => {
    fake.cleanup.mockRejectedValueOnce(new Error('Page 1 is currently rendering.'));
    pages(warn);

    expect((await (await open()).draw(1, 100, 0, signal))?.incomplete).toBe(true);

    expect(fake.cleanup).toHaveBeenCalledTimes(2);
  });

  it('zählt die Zeit nicht, in der ein anderer Tab vorn ist (FR-023)', async () => {
    pages(endless);
    const preview = await open();
    vi.useFakeTimers();
    const problem = problemOf(preview.draw(1, 100, 0, signal));
    await vi.advanceTimersByTimeAsync(10_000);

    setHidden(true);
    await vi.advanceTimersByTimeAsync(60_000);
    expect(worker().terminate).not.toHaveBeenCalled();

    setHidden(false);
    await vi.advanceTimersByTimeAsync(4999);
    expect(worker().terminate).not.toHaveBeenCalled();
    await vi.advanceTimersByTimeAsync(1);
    expect(await problem).toBe('FILE');
    expect(worker().terminate).toHaveBeenCalled();
  });
});

describe('Bilder (research R8)', () => {
  /** The last bytes of a complete file of each format; the rest does not matter to the fake. */
  const ENDS: Readonly<Record<string, readonly number[]>> = {
    'image/jpeg': [0xff, 0xd9],
    'image/png': [0x49, 0x45, 0x4e, 0x44, 0xae, 0x42, 0x60, 0x82],
  };

  /**
   * A picture as the server delivers it.
   *
   * @param type its format
   * @param end its last bytes, by default those of a complete file
   * @returns the file
   */
  function picture(type: string, end: readonly number[] = ENDS[type] ?? []): Blob {
    return new Blob([new Uint8Array([1, 2, 3, ...end])], { type });
  }

  /** A complete picture. */
  const PICTURE = picture('image/jpeg');

  /** The fake picture, twice as wide as high. */
  const bitmap = { width: 400, height: 200, close: vi.fn() };

  /** What is drawn on the canvas. */
  const context = {
    fillStyle: '',
    fillRect: vi.fn(),
    translate: vi.fn(),
    rotate: vi.fn(),
    drawImage: vi.fn(),
  };

  /** Decodes the picture in place of the browser. */
  const decode = vi.fn<() => Promise<typeof bitmap>>();

  beforeEach(() => {
    [bitmap.close, ...Object.values(context).filter((part) => typeof part !== 'string')].forEach(
      (mock) => mock.mockReset(),
    );
    decode.mockReset().mockResolvedValue(bitmap);
    vi.stubGlobal('createImageBitmap', decode);
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockImplementation(
      (() => context) as unknown as HTMLCanvasElement['getContext'],
    );
  });

  it.each(['image/jpeg', 'image/png'])('öffnet %s als eine Seite, ohne pdf.js', async (type) => {
    const blob = picture(type);

    const preview = await openPreviewDocument(blob, 'FOREIGN', signal);

    expect(decode).toHaveBeenCalledExactlyOnceWith(blob);
    expect(preview.kind).toBe('IMAGE');
    expect(preview.pageCount).toBe(1);
    expect(preview.pages).toEqual([{ size: { width: 400, height: 200 } }]);
    expect(FakeWorker.all).toEqual([]);
    expect(fake.getDocument).not.toHaveBeenCalled();
  });

  it('zeichnet das Bild in der verlangten Breite auf weißem Grund', async () => {
    const preview = await openPreviewDocument(PICTURE, 'FOREIGN', signal);

    const drawn = await preview.draw(1, 800, 0, signal);

    expect([drawn?.canvas.width, drawn?.canvas.height]).toEqual([800, 400]);
    expect(drawn?.incomplete).toBe(false);
    // A transparent PNG would otherwise be black in the JPEG for printing.
    expect(context.fillStyle).toBe('white');
    expect(context.fillRect).toHaveBeenCalledWith(0, 0, 800, 400);
    expect(context.drawImage).toHaveBeenCalledWith(bitmap, -400, -200, 800, 400);
  });

  it('dreht das Bild und passt es in die Breite ein (FR-014)', async () => {
    const preview = await openPreviewDocument(PICTURE, 'FOREIGN', signal);

    const drawn = await preview.draw(1, 100, 90, signal);

    expect([drawn?.canvas.width, drawn?.canvas.height]).toEqual([100, 200]);
    expect(context.translate).toHaveBeenCalledWith(50, 100);
    expect(context.rotate).toHaveBeenCalledWith(Math.PI / 2);
    expect(context.drawImage).toHaveBeenCalledWith(bitmap, -100, -50, 200, 100);
  });

  it('zeichnet höchstens 16 Megapixel (FR-023)', async () => {
    const preview = await openPreviewDocument(PICTURE, 'FOREIGN', signal);

    const drawn = await preview.draw(1, 50_000, 0, signal);

    const { width = 0, height = 0 } = drawn?.canvas ?? {};
    expect(width * height).toBeLessThanOrEqual(16_000_000);
    expect(width / height).toBeCloseTo(2, 2);
  });

  it('liest keinen Text und zeichnet nichts, was nicht mehr gebraucht wird', async () => {
    const preview = await openPreviewDocument(PICTURE, 'VERA', signal);

    expect(await preview.readText(1, signal)).toBeUndefined();
    expect(await preview.draw(1, 100, 0, AbortSignal.abort())).toBeUndefined();
    expect(context.drawImage).not.toHaveBeenCalled();
  });

  it('gibt das Bild beim Schließen genau einmal frei (FR-026)', async () => {
    const preview = await openPreviewDocument(PICTURE, 'FOREIGN', signal);

    preview.close();
    preview.close();

    expect(bitmap.close).toHaveBeenCalledOnce();
    expect(await preview.draw(1, 100, 0, signal)).toBeUndefined();
  });

  it.each(['image/jpeg', 'image/png'])(
    'lehnt %s ab, wenn das Ende fehlt, auch wenn der Browser es zeichnet (FR-030)',
    async (type) => {
      const cut = picture(type, (ENDS[type] ?? []).slice(0, -1));

      expect(await problemOf(openPreviewDocument(cut, 'FOREIGN', signal))).toBe('FILE');
      expect(decode).not.toHaveBeenCalled();
    },
  );

  it('meldet ein defektes Bild ohne den Text des Browsers (FR-027, FR-030)', async () => {
    decode.mockRejectedValue(new Error('The source image could not be decoded.'));

    expect(await problemOf(openPreviewDocument(PICTURE, 'FOREIGN', signal))).toBe('FILE');
  });

  it('meldet einen Browser, der keine Bilder vorbereiten kann (FR-034)', async () => {
    vi.stubGlobal('createImageBitmap', undefined);

    expect(await problemOf(openPreviewDocument(PICTURE, 'FOREIGN', signal))).toBe('LIBRARY');
  });

  it('meldet ein Bild, das der Browser nicht zeichnet, und gibt es frei', async () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);
    const preview = await openPreviewDocument(PICTURE, 'FOREIGN', signal);

    expect(await problemOf(preview.draw(1, 100, 0, signal))).toBe('FILE');
    expect(bitmap.close).toHaveBeenCalledOnce();
  });

  it.each(['Zeitüberschreitung', 'Schließen'])(
    'wartet nach %s nicht weiter und gibt ein spätes Bild frei (FR-023, FR-026)',
    async (reason) => {
      vi.useFakeTimers();
      let finish: ((picture: typeof bitmap) => void) | undefined;
      decode.mockReturnValue(
        new Promise((resolve) => {
          finish = resolve;
        }),
      );
      const controller = new AbortController();
      const problem = problemOf(openPreviewDocument(PICTURE, 'FOREIGN', controller.signal));
      await vi.waitFor(() => {
        expect(decode).toHaveBeenCalled();
      });

      if (reason === 'Schließen') {
        controller.abort();
      } else {
        await vi.advanceTimersByTimeAsync(15_000);
      }
      expect(await problem).toBe('FILE');
      finish?.(bitmap);
      await vi.advanceTimersByTimeAsync(0);

      expect(bitmap.close).toHaveBeenCalledOnce();
    },
  );
});
