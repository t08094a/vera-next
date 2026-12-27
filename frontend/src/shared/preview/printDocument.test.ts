/**
 * Tests of printing from the preview (032 FR-011, FR-012, FR-030; research R7; contracts/ui.md
 * „Drucken“). jsdom draws no images, so the conversion of a page is replaced.
 */
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { testDocument } from '../../test/preview';
import { PreviewError, type PreviewOrigin } from './previewDocument';
import { PrintError, printDocument } from './printDocument';

/** Width and height of DIN A4 in points, as OpenPDF writes them. */
const A4 = [595, 842] as const;

/** Points of a pixel of the page layout. */
const POINTS = 72 / 96;

const print = vi.fn<() => void>();
const onProgress = vi.fn<(page: number) => void>();

/** Whether the browser can convert a page into an image. */
let convertible = true;

/** Ends printing. */
let controller: AbortController;

/**
 * Prints a document of the test.
 *
 * @param document the document
 * @param origin whether VERA made it
 * @returns when the print dialog is over
 */
function start(document: ReturnType<typeof testDocument>, origin: PreviewOrigin = 'VERA') {
  return printDocument(document, { origin, onProgress, signal: controller.signal });
}

/**
 * The print area.
 *
 * @returns the area, if there is one
 */
function area(): Element | null {
  return document.querySelector('body > .print-pages');
}

/**
 * The images in the print area.
 *
 * @returns the images in their order
 */
function images(): HTMLImageElement[] {
  return [...document.querySelectorAll<HTMLImageElement>('.print-pages img')];
}

beforeEach(() => {
  controller = new AbortController();
  [print, onProgress].forEach((mock) => mock.mockReset());
  vi.stubGlobal('print', print);
  vi.spyOn(HTMLCanvasElement.prototype, 'toBlob').mockImplementation((done, type) => {
    done(convertible ? new Blob(['page'], { type: type ?? '' }) : null);
  });
  convertible = true;
  HTMLImageElement.prototype.decode = vi.fn(() => Promise.resolve());
});

afterEach(() => {
  controller.abort();
  vi.unstubAllGlobals();
});

describe('Druckseiten', () => {
  it('druckt alle Seiten ungedreht mit 300 dpi (FR-011)', async () => {
    const file = testDocument(3, { sizes: [A4, A4, A4] });
    print.mockImplementation(() => {
      expect(images()).toHaveLength(3);
    });

    await start(file);

    expect(print).toHaveBeenCalledOnce();
    expect(file.draw.mock.calls.map(([page, , rotation]) => [page, rotation])).toEqual([
      [1, 0],
      [2, 0],
      [3, 0],
    ]);
    const [, width] = file.draw.mock.calls[0] ?? [];
    // 842 points are 297.04 mm, so the page becomes a trace smaller: 209.87 mm or 2478.8 dots.
    expect(width).toBe(2479);
  });

  it.each([
    ['VERA', 'PDF', 'image/png'],
    ['VERA', 'IMAGE', 'image/jpeg'],
    ['FOREIGN', 'PDF', 'image/jpeg'],
  ] as const)('bettet Seiten von %s (%s) als %s ein (research R7)', async (origin, kind, type) => {
    await start(testDocument(1, { kind }), origin);

    expect(images()[0]?.src).toMatch(new RegExp(`^data:${type};base64,`));
  });

  it('wählt für jede Seite Hoch- oder Querformat', async () => {
    await start(testDocument(2, { sizes: [A4, [842, 595]] }));

    expect([...(area()?.children ?? [])].map((sheet) => sheet.className)).toEqual([
      'print-page portrait',
      'print-page landscape',
    ]);
  });

  it.each([
    ['verkleinert eine Seite in DIN A3 auf ein Blatt', [842, 1190], [793.7, 0]],
    ['verkleinert eine breite Seite auf ein Blatt', [2000, 500], [1122.52, 0]],
    ['vergrößert eine kleine Seite nicht', [300, 400], [300 / POINTS, 400 / POINTS]],
  ] as const)('%s (FR-011)', async (_name, size, [width, height]) => {
    await start(testDocument(1, { sizes: [size] }));

    const image = images()[0];
    const [shownWidth, shownHeight] = ['width', 'height'].map((name) =>
      Number(image?.getAttribute(name)),
    ) as [number, number];
    expect(shownWidth / shownHeight).toBeCloseTo(size[0] / size[1], 2);
    if (width > 0) {
      expect(shownWidth).toBeCloseTo(width, 1);
    }
    if (height > 0) {
      expect(shownHeight).toBeCloseTo(height, 1);
    }
  });

  it('rechnet die 300 dpi bei einer verkleinerten Seite für das Blatt', async () => {
    const file = testDocument(1, { sizes: [[1190, 1684]] });

    await start(file);

    expect(file.draw.mock.calls[0]?.[1]).toBeLessThanOrEqual(2481);
    expect(file.draw.mock.calls[0]?.[1]).toBeGreaterThanOrEqual(2478);
  });
});

describe('Ablauf', () => {
  it('nennt jede Seite, bevor sie gezeichnet wird', async () => {
    const file = testDocument(2);

    await start(file);

    expect(onProgress.mock.calls).toEqual([[1], [2]]);
    expect(onProgress.mock.invocationCallOrder[1]).toBeLessThan(
      file.draw.mock.invocationCallOrder[1] ?? 0,
    );
  });

  it('gibt den Speicher jeder Seite sofort frei', async () => {
    const file = testDocument(2);

    await start(file);

    for (const { value } of file.draw.mock.results) {
      const drawn = await (value as ReturnType<typeof file.draw>);
      expect(drawn?.canvas.width).toBe(0);
    }
  });

  it('räumt nach dem Drucken auf (FR-026)', async () => {
    await start(testDocument(1));
    expect(area()).toHaveAttribute('aria-hidden', 'true');

    window.dispatchEvent(new Event('afterprint'));

    expect(area()).toBeNull();
  });

  it('räumt mit dem Schließen auf, auch wenn der Browser das Ende nicht meldet', async () => {
    await start(testDocument(1));

    controller.abort();

    expect(area()).toBeNull();
  });

  it('druckt nach dem Abbrechen nicht und zeichnet keine weitere Seite', async () => {
    const file = testDocument(3);
    onProgress.mockImplementation((page) => {
      if (page === 2) {
        controller.abort();
      }
    });

    await start(file);

    expect(file.draw).toHaveBeenCalledTimes(2);
    expect(print).not.toHaveBeenCalled();
    expect(area()).toBeNull();
  });

  it('druckt nicht, wenn erst beim Umwandeln der letzten Seite abgebrochen wird', async () => {
    HTMLImageElement.prototype.decode = vi.fn(() => {
      controller.abort();
      return Promise.resolve();
    });

    await start(testDocument(1));

    expect(print).not.toHaveBeenCalled();
    expect(area()).toBeNull();
  });
});

describe('Störungen', () => {
  it('druckt kein Dokument mit einer unvollständigen Seite (FR-030)', async () => {
    const file = testDocument(3, { incomplete: [2] });

    await expect(start(file)).rejects.toEqual(new PrintError('INCOMPLETE'));

    expect(file.draw).toHaveBeenCalledTimes(2);
    expect(print).not.toHaveBeenCalled();
    expect(area()).toBeNull();
  });

  it('druckt nicht, wenn der Browser eine Seite nicht umwandeln kann', async () => {
    convertible = false;

    await expect(start(testDocument(1))).rejects.toEqual(new PrintError('INCOMPLETE'));

    expect(print).not.toHaveBeenCalled();
  });

  it('druckt nicht, wenn der Browser das Bild einer Seite nicht lesen kann', async () => {
    HTMLImageElement.prototype.decode = vi.fn(() => Promise.reject(new Error('decode')));

    await expect(start(testDocument(1))).rejects.toEqual(new PrintError('INCOMPLETE'));

    expect(print).not.toHaveBeenCalled();
  });

  it('meldet einen Browser, der nicht drucken kann, ohne etwas zu zeichnen (FR-012)', async () => {
    vi.stubGlobal('print', undefined);
    const file = testDocument(1);

    await expect(start(file)).rejects.toEqual(new PrintError('NO_PRINTING'));

    expect(file.draw).not.toHaveBeenCalled();
  });

  it('gibt den Fehler weiter, wenn sich die Datei nicht zeichnen lässt', async () => {
    const file = testDocument(1);
    file.draw.mockRejectedValue(new PreviewError('FILE'));

    await expect(start(file)).rejects.toEqual(new PreviewError('FILE'));
  });
});
