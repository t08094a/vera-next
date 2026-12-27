/**
 * End-to-end tests, one per acceptance scenario (constitution VII, research R13).
 *
 * The tests run against a started instance, by default variant A of the quickstart
 * (`docker compose --profile app up --build`, http://localhost:8080). Passkeys use the virtual
 * WebAuthn authenticator of Chromium; other browsers and real devices are accepted manually. Only the
 * test files of the preview also run in Firefox, which needs no login for them (032 research R4).
 */
import { defineConfig, devices } from '@playwright/test';

/** Address of the instance under test; override with E2E_BASE_URL. */
const BASE_URL = process.env.E2E_BASE_URL ?? 'http://localhost:8080';

export default defineConfig({
  testDir: 'e2e',
  fullyParallel: false,
  forbidOnly: process.env.CI !== undefined,
  retries: 0,
  workers: 1,
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: BASE_URL,
    locale: 'de-DE',
    timezoneId: 'Europe/Berlin',
    trace: 'retain-on-failure',
  },
  projects: [
    {
      name: 'chromium',
      use: { ...devices['Desktop Chrome'] },
    },
    {
      name: 'firefox',
      testMatch: 'us53-vorschau-pruefdateien.spec.ts',
      use: { ...devices['Desktop Firefox'] },
    },
  ],
});
