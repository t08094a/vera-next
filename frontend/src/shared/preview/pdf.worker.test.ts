/**
 * Tests of the worker entry (032 FR-027, FR-030, research R4): a warning of pdf.js reaches the page as
 * a sign, its text goes nowhere.
 */
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { WORKER_READY, WORKER_WARNING } from './pdfWorkerMessages';

vi.mock('pdfjs-dist/legacy/build/pdf.worker.mjs', () => ({}));

/** Ways in which pdf.js and its decoders write to the console. */
const METHODS = ['log', 'info', 'warn', 'error'] as const;

/** The methods of the console before the test. */
let original: Pick<Console, (typeof METHODS)[number]>;

/** Receives the messages to the page. */
const post = vi.fn();

beforeEach(async () => {
  original = { ...console };
  post.mockReset();
  vi.stubGlobal('postMessage', post);
  vi.resetModules();
  await import('./pdf.worker');
});

afterEach(() => {
  Object.assign(console, original);
  vi.unstubAllGlobals();
});

it('meldet, dass pdf.js geladen ist', () => {
  expect(post.mock.calls).toEqual([[WORKER_READY]]);
});

it.each(METHODS)('meldet console.%s als Zeichen ohne den Text', (method) => {
  post.mockClear();

  // eslint-disable-next-line no-console -- the replaced methods are what is tested
  console[method]('Warning: Bild von Erika Mustermann fehlt');

  expect(post.mock.calls).toEqual([[WORKER_WARNING]]);
});
