/** Tests of the shared setup of the unit tests. */
import { afterEach, expect, it, vi } from 'vitest';
import { stubLayout } from './preview';

afterEach(() => {
  vi.unstubAllGlobals();
});

it('kennt ResizeObserver auch nach einem Test mit nachgebildetem Layout', () => {
  // React may still run an effect while the page is removed, after the test took its layout back.
  stubLayout({ width: 500, wide: true });
  vi.unstubAllGlobals();

  const listener = vi.fn();
  const observer = new ResizeObserver(listener);
  observer.observe(document.body);
  observer.unobserve(document.body);
  observer.disconnect();

  expect(listener).not.toHaveBeenCalled();
});
