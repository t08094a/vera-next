/**
 * Shared setup for all unit tests: DOM matchers of Testing Library and removal of rendered
 * components after each test.
 */
import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';

afterEach(() => {
  cleanup();
});
