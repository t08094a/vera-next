/**
 * Shared setup for all unit tests: DOM matchers of Testing Library, the width of the screen, an
 * observer of sizes and removal of rendered components after each test.
 */
import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';
import { matchMedia, setScreenWidth } from './screenWidth';

/**
 * jsdom knows no ResizeObserver. This one never reports: without a layout no size changes. Tests with
 * a layout replace it (`stubLayout`); it is there again when their page is removed, because React may
 * run an effect only then.
 */
class SilentResizeObserver implements ResizeObserver {
  /** Does nothing. */
  observe(): void {
    // No layout, no sizes.
  }

  /** Does nothing. */
  unobserve(): void {
    // Nothing is observed.
  }

  /** Does nothing. */
  disconnect(): void {
    // Nothing is observed.
  }
}

// Some tests run without a browser.
if ('window' in globalThis) {
  window.matchMedia = matchMedia;
  globalThis.ResizeObserver = SilentResizeObserver;
  /**
   * jsdom has no layout, so nothing lies at any point; a test that needs something there names it.
   *
   * @returns nothing
   */
  document.elementFromPoint = () => null;
}

afterEach(() => {
  cleanup();
  setScreenWidth();
});
