/**
 * Tests of shrinking images before the upload (010 FR-020; 030 tasks.md T029).
 */
import { afterEach, describe, expect, it, vi } from 'vitest';
import { LETTER_EDGE, shrinkPhoto } from './photoResize';

/** Sizes of the canvases drawn on. */
let drawn: { readonly width: number; readonly height: number }[] = [];

/** Lets the browser draw an image of 7000 × 3500 px. */
function stubDrawing(): void {
  vi.stubGlobal(
    'createImageBitmap',
    vi.fn(() => Promise.resolve({ width: 7000, height: 3500, close: vi.fn() })),
  );
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockImplementation(function (
    this: HTMLCanvasElement,
  ) {
    drawn.push({ width: this.width, height: this.height });
    return { fillRect: vi.fn(), drawImage: vi.fn() } as unknown as ReturnType<
      HTMLCanvasElement['getContext']
    >;
  });
  vi.spyOn(HTMLCanvasElement.prototype, 'toBlob').mockImplementation((done) => {
    done(new Blob(['x'], { type: 'image/jpeg' }));
  });
}

describe('shrinkPhoto', () => {
  afterEach(() => {
    drawn = [];
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('verkleinert Fotos auf 2.000 und Schreiben auf 3.500 Bildpunkte', async () => {
    stubDrawing();
    const original = new Blob(['ein großes Bild'], { type: 'image/png' });

    expect((await shrinkPhoto(original)).type).toBe('image/jpeg');
    await shrinkPhoto(original, LETTER_EDGE);

    expect(drawn).toEqual([
      { width: 2000, height: 1000 },
      { width: 3500, height: 1750 },
    ]);
  });

  it('sendet das Original, wenn der Browser nicht zeichnen kann', async () => {
    const original = new Blob(['Bild'], { type: 'image/png' });

    expect(await shrinkPhoto(original)).toBe(original);
  });
});
