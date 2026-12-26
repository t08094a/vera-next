/**
 * Build, development server and unit test configuration (research R2, R12).
 *
 * The development server forwards API, WebAuthn and login requests to the backend on port
 * 8080, so the browser only ever talks to one origin (no CORS). Tailwind CSS runs only at build time
 * and yields an ordinary CSS file, so the CSP "style-src 'self'" stays as it is (031, research R1).
 * Fonts and decoders of the preview come from VERA itself as well (032, research R3).
 */
import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';
import { pdfjsAssets } from './scripts/pdfjs-assets.mjs';

/** Backend address during development (`./gradlew -p backend bootRunLocal`). */
const BACKEND = 'http://localhost:8080';

/** Minimum share of covered lines, branches, functions and statements (constitution VII). */
const MINIMUM_COVERAGE_PERCENT = 80;

export default defineConfig({
  plugins: [react(), tailwindcss(), pdfjsAssets()],
  server: {
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': BACKEND,
      '/webauthn': BACKEND,
      '/login': BACKEND,
    },
  },
  build: {
    outDir: 'dist',
    sourcemap: false,
  },
  // The worker of pdf.js loads its decoders with import().
  worker: { format: 'es' },
  test: {
    environment: 'jsdom',
    include: ['src/**/*.test.{ts,tsx}'],
    setupFiles: ['src/test/setup.ts'],
    restoreMocks: true,
    passWithNoTests: true,
    coverage: {
      provider: 'v8',
      // Vitest defaults plus lcov for SonarQube, with paths relative to the repository root.
      reporter: ['text', 'html', 'clover', 'json', ['lcovonly', { projectRoot: '..' }]],
      include: ['src/**/*.{ts,tsx}'],
      exclude: [
        'src/**/*.test.{ts,tsx}',
        'src/test/**',
        'src/shared/api/schema.d.ts',
        'src/main.tsx',
      ],
      thresholds: {
        lines: MINIMUM_COVERAGE_PERCENT,
        branches: MINIMUM_COVERAGE_PERCENT,
        functions: MINIMUM_COVERAGE_PERCENT,
        statements: MINIMUM_COVERAGE_PERCENT,
      },
    },
  },
});
