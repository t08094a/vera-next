/**
 * Shared setup for all unit tests: DOM matchers of Testing Library, the width of the screen and
 * removal of rendered components after each test.
 */
import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';
import { matchMedia, setScreenWidth } from './screenWidth';

// Some tests run without a browser.
if ('window' in globalThis) {
  window.matchMedia = matchMedia;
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
