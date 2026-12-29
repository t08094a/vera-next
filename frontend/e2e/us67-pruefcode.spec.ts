/**
 * End-to-end tests of 047 „Prüfcode als QR-Code“: the QR code of a closed version (US1), the check by
 * link and hand scanner (US2), by camera (US3) and of a code of the old system (US4).
 *
 * Uses the fresh test accounts `e2e.148` (trusted person), `e2e.149` (becomes „Schreibkraft“) and
 * `e2eadmin.35` (grants the role). All data is invented. The old code belongs to the invented secret
 * `VERA_LEGACY_CHECK_SECRET=Testgeheimnis` of the test instance.
 */
import { writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { expect, test, type Browser, type Page } from '@playwright/test';
import { decodeQR } from 'qr/decode.js';
import { appearanceProblems, watchProtection } from './support/appearance';
import { goToPage, preview, sheet } from './support/preview';
import {
  closeVersion,
  createMandate,
  loggedInAs,
  OWN_PASSWORD,
  renewOnPage,
} from './support/session';

/** Policyholder of the checked mandate. */
const NAME = 'Hof Echtheim';

/** Address of the check page. */
const CHECK_PAGE = '/pruefung';

/** Heading of the check page. */
const HEADING = 'Versicherungsschein prüfen';

/** The picture that the camera of the test browser shows. */
const CAMERA_PICTURE = path.join(tmpdir(), 'vera-us67-camera.mjpeg');

test.use({
  /**
   * Gives the browser a camera that shows {@link CAMERA_PICTURE}.
   *
   * @param options the options of the configuration
   * @param options.launchOptions how the browser starts otherwise
   * @param provide takes the changed options
   */
  launchOptions: async ({ launchOptions }, provide) => {
    await provide({
      ...launchOptions,
      args: [
        ...(launchOptions.args ?? []),
        // Allows the camera without asking, but only as far as the page itself is allowed to use it.
        '--use-fake-ui-for-media-stream',
        '--use-fake-device-for-media-stream',
        `--use-file-for-fake-video-capture=${CAMERA_PICTURE}`,
      ],
    });
  },
});

/**
 * Logs in a seeded account in its own browser context.
 *
 * @param browser the browser
 * @param username the account
 * @param home heading of its start page
 * @returns the page
 */
async function login(browser: Browser, username: string, home?: string): Promise<Page> {
  const page = await (await browser.newContext()).newPage();
  await loggedInAs(page, username, home);
  return page;
}

/**
 * Turns a trusted person into a „Schreibkraft“.
 *
 * @param admin the logged in administrator
 * @param username the account
 */
async function makeClerk(admin: Page, username: string): Promise<void> {
  await admin.goto('/verwaltung/konten');
  await renewOnPage(admin);
  const row = admin.getByRole('row', { name: new RegExp(username.replaceAll('.', '\\.')) });
  await row.getByRole('checkbox', { name: 'Vertrauensperson' }).click();
  await row.getByRole('checkbox', { name: 'Schreibkraft' }).click();
  await row.getByRole('button', { name: 'Rollen ändern' }).click();
  await admin.getByRole('alertdialog').getByRole('button', { name: 'Rollen speichern' }).click();
  await expect(admin.getByRole('status')).toHaveText(`Die Rollen von ${username} wurden geändert.`);
}

/**
 * Reads the QR code of a page in the open preview, as a scanner does, and keeps a photo of it for the
 * camera.
 *
 * @param page the page with the preview
 * @param number the page of the document
 * @returns the content of the QR code
 */
async function scanned(page: Page, number: number): Promise<string> {
  await goToPage(page, number);
  const { width, height, pixels, photo } = await sheet(page, number).evaluate(
    (element: HTMLCanvasElement) => {
      // The QR code stands in the upper right part of the page.
      const width = Math.round(element.width * 0.4);
      const height = Math.round(element.height * 0.2);
      const part = document.createElement('canvas');
      part.width = width;
      part.height = height;
      const context = part.getContext('2d');
      const picture = document.createElement('canvas');
      picture.width = 1280;
      picture.height = 720;
      const camera = picture.getContext('2d');
      if (context === null || camera === null) {
        throw new Error('Kein Zeichenbereich.');
      }
      context.drawImage(element, width - element.width, 0);
      camera.fillStyle = 'white';
      camera.fillRect(0, 0, picture.width, picture.height);
      const scale = Math.min(picture.width / width, picture.height / height);
      camera.drawImage(part, 0, 0, width * scale, height * scale);
      return {
        width,
        height,
        pixels: [...context.getImageData(0, 0, width, height).data],
        photo: picture.toDataURL('image/jpeg').split(',')[1] ?? '',
      };
    },
  );
  await writeFile(CAMERA_PICTURE, Buffer.from(photo, 'base64'));
  return decodeQR({ width, height, data: Uint8Array.from(pixels) });
}

test('QR-Code auf dem Versicherungsschein und alle Wege der Prüfung', async ({ page, browser }) => {
  test.setTimeout(240_000);
  const person = page;
  await loggedInAs(person, 'e2e.148');
  const admin = await login(browser, 'e2eadmin.35', 'Freigaben');
  const clerk = await (await browser.newContext()).newPage();
  const breaches = await watchProtection(clerk);
  await loggedInAs(clerk, 'e2e.149');
  await makeClerk(admin, 'e2e.149');

  const mandate = await createMandate(person, NAME);
  await closeVersion(person, mandate);
  let link = '';
  await test.step('US1: jede Seite trägt denselben QR-Code mit dem Link zur Prüfseite', async () => {
    await person.goto(`/mandate/${mandate}`);
    await person.getByRole('button', { name: 'Versicherungsschein ansehen' }).first().click();
    link = await scanned(person, 1);
    expect(link).toMatch(/^https?:\/\/[^/]+\/pruefung#\d+\.1\.[0-9A-F]{32}$/);
    expect(await scanned(person, 2)).toBe(link);
    await person.keyboard.press('Escape');
    await expect(preview(person)).toHaveCount(0);
  });
  const code = link.slice(link.indexOf('#') + 1);
  const signature = code.slice(-32);
  const requested: string[] = [];
  clerk.on('request', (request) => requested.push(request.url()));
  const genuine = clerk.getByRole('region', { name: 'Geprüfter Versicherungsschein' });

  await test.step('US2: der Link prüft erst nach der Anmeldung als Geschäftsstelle', async () => {
    await clerk.goto('/geschaeftsstelle');
    await clerk.getByRole('button', { name: 'Abmelden' }).click();
    await expect(clerk.getByRole('heading', { name: 'Anmelden' })).toBeVisible();

    await clerk.goto(`${CHECK_PAGE}#${code}`);

    await expect(
      clerk.getByText(
        'Melden Sie sich als Geschäftsstelle an, um den Versicherungsschein zu prüfen.',
      ),
    ).toBeVisible();
    expect(clerk.url()).not.toContain('#');
    await expect(clerk.getByText(NAME)).toHaveCount(0);
    await clerk.getByLabel('Benutzerkennung').fill('e2e.149');
    await clerk.getByLabel('Passwort', { exact: true }).fill(OWN_PASSWORD);
    await clerk.getByRole('button', { name: 'Weiter' }).click();
    await clerk.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();

    await expect(clerk).toHaveURL(CHECK_PAGE);
    await expect(genuine).toContainText('Echt: VERA hat diesen Versicherungsschein ausgestellt.');
    await expect(genuine).toContainText(NAME);
    expect.soft(await appearanceProblems(clerk, 'Prüfung echt')).toEqual([]);
  });

  await test.step('US2: der Handscanner prüft nacheinander ohne Maus', async () => {
    await clerk.reload();
    await expect(clerk.getByRole('textbox', { name: 'Inhalt des QR-Codes' })).toBeFocused();
    const forged = link.slice(0, -1) + (signature.endsWith('0') ? '1' : '0');
    const englishLayout = link.replace('#', '§').replaceAll('/', '-');
    // SC-007: five prints in a row; SC-003: each result within two seconds.
    for (const text of [englishLayout, forged, link, forged, link, forged]) {
      await clerk.keyboard.type(text);
      const scannedAt = Date.now();
      await clerk.keyboard.press('Enter');
      await expect(
        text === forged ? clerk.getByRole('status').getByText(/^Nicht bestätigt:/) : genuine,
      ).toBeVisible();
      expect(Date.now() - scannedAt).toBeLessThan(2000);
    }
    await expect(clerk.getByText(NAME)).toHaveCount(0);
    expect.soft(await appearanceProblems(clerk, 'Prüfung nicht bestätigt')).toEqual([]);
  });

  await test.step('US3: die Kamera liest den QR-Code und geht aus', async () => {
    await clerk.getByRole('button', { name: 'Mit Kamera scannen' }).click();
    await expect(genuine).toContainText(NAME, { timeout: 20_000 });
    await expect(clerk.locator('video')).toHaveCount(0);
  });

  await test.step('US4: ein alter Prüfcode passt nur zu seinen Angaben', async () => {
    await clerk.getByLabel('Gesamtsumme in Euro').fill('417.000');
    await clerk.getByLabel('Anzahl der Positionen').fill('37');
    await clerk.getByLabel('Prüfcode', { exact: true }).fill('829FE84539F586069D62');
    const check = clerk.getByRole('button', { name: 'Alten Prüfcode prüfen' });
    await check.click();
    await expect(clerk.getByText('Prüfcode passt (altes Verfahren).')).toBeVisible();
    expect.soft(await appearanceProblems(clerk, 'Prüfung Altsystem')).toEqual([]);

    await clerk.getByLabel('Gesamtsumme in Euro').fill('418.000');
    await check.click();
    await expect(clerk.getByText(/^Prüfcode passt nicht/)).toBeVisible();
  });

  await test.step('FR-019: Prüfdaten stehen in keiner Adresse und nicht im Browser-Speicher', async () => {
    expect(requested.filter((url) => url.includes(signature))).toEqual([]);
    expect(
      await clerk.evaluate(() =>
        JSON.stringify([Object.entries(sessionStorage), Object.entries(localStorage)]),
      ),
    ).not.toContain(signature);
    expect(breaches).toEqual([]);
  });

  await test.step('FR-007: eine Vertrauensperson erfährt nur, wer prüft', async () => {
    await person.goto(`${CHECK_PAGE}#${code}`);
    await expect(person.getByRole('heading', { name: HEADING })).toBeVisible();
    await expect(person.getByText('Prüfcodes prüft nur die Geschäftsstelle.')).toBeVisible();
    await expect(person.getByText(NAME)).toHaveCount(0);
    await expect(person.getByRole('textbox')).toHaveCount(0);
    expect(person.url()).not.toContain('#');
  });
});
