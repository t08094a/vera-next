/**
 * Login of a fresh seeded test account for end-to-end tests (quickstart.md: E2E).
 *
 * The accounts `e2e.NN` are created by the local seeder with the start password
 * `E2E_START_PASSWORD`; each test uses its own account because the initial setup changes it.
 */
import { expect, type Browser, type Page } from '@playwright/test';
import { addVirtualPasskey, type VirtualPasskey } from './passkey';

/** Start password of the seeded accounts. */
export const START_PASSWORD = process.env.E2E_START_PASSWORD ?? '';

/** Result of the initial setup. */
export interface Setup {
  /** The recovery codes, without grouping. */
  readonly codes: string[];
  /** The virtual authenticator holding the passkey. */
  readonly passkey: VirtualPasskey;
}

/** Own password chosen during the setup. */
export const OWN_PASSWORD = 'ein eigenes langes Passwort für die Tests';

/**
 * Completes the initial setup of a seeded account; the page is then logged in with both factors.
 *
 * @param page the page
 * @param username the seeded account
 * @param home heading of the start page after the login; administrators start at "Freigaben"
 * @returns the recovery codes of the setup and the virtual authenticator
 */
export async function loggedInAs(
  page: Page,
  username: string,
  home = 'Meine Mandate',
): Promise<Setup> {
  expect(START_PASSWORD, 'E2E_START_PASSWORD must be set').not.toBe('');
  const passkey = await addVirtualPasskey(page);
  await page.goto('/anmelden');
  await page.getByLabel('Benutzerkennung').fill(username);
  await page.getByLabel('Passwort', { exact: true }).fill(START_PASSWORD);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await page.getByLabel('Neues Passwort').fill(OWN_PASSWORD);
  await page.getByRole('button', { name: 'Passwort speichern' }).click();
  await page.getByRole('button', { name: 'Passkey registrieren' }).click();
  await expect(page.getByRole('heading', { name: 'Ersatzcodes sichern' })).toBeVisible();
  const codes = (await page.locator('.recovery-codes code').allTextContents()).map((code) =>
    code.replaceAll(' ', ''),
  );
  await page.getByLabel('Ich habe die Ersatzcodes sicher aufbewahrt.').check();
  await page.getByRole('button', { name: 'Weiter' }).click();
  await expect(page.getByRole('heading', { name: home })).toBeVisible();
  return { codes, passkey };
}

/**
 * Opens a new browser context and logs in a seeded account.
 *
 * @param browser the browser
 * @param username the account
 * @returns the logged in page
 */
export async function personPage(browser: Browser, username: string): Promise<Page> {
  const context = await browser.newContext();
  const page = await context.newPage();
  await loggedInAs(page, username);
  return page;
}

/**
 * Creates a mandate over the API of the logged in page; all data is invented. The sums 1 to 4 are
 * 0.00 because a new mandate has no positions (017 FR-002); the total is the precautionary cover
 * plus 800 € fire brigade costs, without clearance costs.
 *
 * @param page the logged in page
 * @param name the name of the policyholder
 * @param precautionaryCover the precautionary cover (sum 5)
 * @param options deviations from a mandate with direct debit from 2026-01-01
 * @param options.validFrom first day of the insurance as ISO date
 * @param options.directDebit whether there is a direct debit authorization
 * @returns the public ID
 */
export async function createMandate(
  page: Page,
  name: string,
  precautionaryCover = '100',
  options: { readonly validFrom?: string; readonly directDebit?: boolean } = {},
): Promise<string> {
  const { validFrom = '2026-01-01', directDebit = true } = options;
  return page.evaluate(
    async ([policyholder, precaution, start, debit]) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
      const sums = {
        harvestValue: '0',
        deadStock: '0',
        deadStockCommercial: '0',
        deadStockSingleItems: '0',
        livestock: '0',
        householdContents: '0',
        precautionaryCover: precaution,
        fireBrigadeCosts: '800',
        clearanceAndSalvageCosts: '0',
      };
      const response = await fetch('/api/mandates', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
        body: JSON.stringify({
          creationRequestId: crypto.randomUUID(),
          content: {
            policyholder: {
              lastName: policyholder,
              contact: { phone: null, mobile: null, email: 'test@example.org' },
            },
            address: {
              street: 'Musterweg',
              houseNumber: '1',
              postalCode: '80331',
              city: 'München',
            },
            directDebit: debit,
            bankAccount: debit
              ? { accountHolder: policyholder, iban: 'DE89370400440532013000' }
              : null,
            validFrom: start,
            publicNote: 'öffentliche Bemerkung',
            vatDeductible: true,
            insuredSums: sums,
          },
        }),
      });
      if (response.status !== 201) {
        throw new Error(`creation failed: ${String(response.status)}`);
      }
      return ((await response.json()) as { id: string }).id;
    },
    [name, precautionaryCover, validFrom, directDebit] as const,
  );
}

/**
 * Closes the open version of the insurance certificate over the API of the logged in page (spec
 * 020): only closed versions count for contribution and export (FR-018). Version 1 takes the
 * valid-from date of the mandate and needs the day the documents were handed over (033 FR-006); every
 * later version applies from this day.
 *
 * @param page the logged in page of the owner
 * @param id the mandate
 * @param handedOver the day of the handover for version 1 or the valid-from date of a later version,
 *     today if missing
 */
export async function closeVersion(
  page: Page,
  id: string,
  handedOver: string = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' }).format(
    new Date(),
  ),
): Promise<void> {
  await page.evaluate(
    async ([mandateId, documentsHandedOverOn]) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
      const path = `/api/mandates/${mandateId}`;
      const { version, openVersion } = (await (await fetch(path)).json()) as {
        version: number;
        openVersion?: { number: number };
      };
      const response = await fetch(`${path}/versions/open/close`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
        body: JSON.stringify(
          openVersion?.number === 1
            ? { version, documentsHandedOverOn }
            : { version, validFrom: documentsHandedOverOn },
        ),
      });
      if (response.status !== 200) {
        throw new Error(`closing failed: ${String(response.status)}`);
      }
    },
    [id, handedOver] as const,
  );
}

/**
 * Logs in again on the current page with password and passkey before a change that creates
 * access (002 FR-001, FR-016, FR-023); the page shows the form "Erneut anmelden".
 *
 * @param page the page
 */
export async function renewOnPage(page: Page): Promise<void> {
  await page.getByLabel('Passwort', { exact: true }).fill(OWN_PASSWORD);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await page.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();
  await expect(page.getByText(/Erneut angemeldet bis/)).toBeVisible();
}

/**
 * Goes back in the history after the logout (001 US1 scenario 5, FR-032).
 *
 * Chromium may restore the previous page from the back-forward cache; the application then
 * reloads it (pageCache.ts, contracts/ui.md), which aborts the history navigation with
 * `net::ERR_ABORTED`. Only where the page ends matters, so the callers check that afterwards.
 *
 * @param page the page
 */
export async function goBackAfterLogout(page: Page): Promise<void> {
  try {
    await page.goBack();
  } catch (error: unknown) {
    if (!(error instanceof Error && error.message.includes('net::ERR_ABORTED'))) {
      throw error;
    }
  }
}
