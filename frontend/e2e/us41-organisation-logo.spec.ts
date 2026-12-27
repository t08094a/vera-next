/**
 * End-to-end test of 022 „Logo der Organisation“ (tasks.md T030): the administrator selects a logo
 * for the insurance certificate, checks it in the sample certificate and stores it; the program
 * logo appears in the header and on the login page; an SVG with a script is refused. Uses the
 * seeded administrator `e2eadmin.20`; both logos are removed at the end, because they are visible
 * to every other test. All data is invented.
 */
import { readFile } from 'node:fs/promises';
import { expect, test } from '@playwright/test';
import { loggedInAs, renewOnPage } from './support/session';

/** A valid logo without text, scripts or external references. */
const LOGO = `<svg xmlns="http://www.w3.org/2000/svg" width="300" height="120" viewBox="0 0 300 120">
  <rect width="300" height="120" fill="#ffffff"/>
  <circle cx="60" cy="60" r="50" fill="#1a5f8a"/>
  <path d="M130 100 L170 20 L210 100 Z" fill="#2a6"/>
</svg>`;

/** An SVG with a script, which must be refused. */
const SCRIPT = `<svg xmlns="http://www.w3.org/2000/svg" width="100" height="100"><script>alert(1)</script></svg>`;

/**
 * A file for the file field.
 *
 * @param content the SVG
 * @returns the file
 */
function svg(content: string): { name: string; mimeType: string; buffer: Buffer } {
  return { name: 'logo.svg', mimeType: 'image/svg+xml', buffer: Buffer.from(content, 'utf8') };
}

test('022: Logo prüfen, Probedokument, speichern; Programm-Logo in Kopfzeile und Anmeldung', async ({
  page,
  browser,
}) => {
  await loggedInAs(page, 'e2eadmin.20', 'Freigaben');
  await page.goto('/verwaltung/organisation');
  await renewOnPage(page);

  const certificate = page.getByRole('group', { name: 'Logo für den Versicherungsschein' });
  await certificate.getByLabel(/^Datei auswählen/).setInputFiles(svg(LOGO));
  await expect(certificate.getByRole('img', { name: /^Vorschau/ })).toBeVisible();
  const [download] = await Promise.all([
    page.waitForEvent('download'),
    certificate
      .getByRole('button', { name: 'Probedokument mit diesem Logo herunterladen (PDF)' })
      .click(),
  ]);
  const pdf = await readFile(await download.path());
  expect(pdf.subarray(0, 5).toString('latin1')).toBe('%PDF-');
  await certificate.getByRole('button', { name: 'Logo speichern' }).click();
  await expect(certificate.getByRole('status')).toHaveText('Das Logo wurde gespeichert.');
  await expect(certificate.getByRole('img', { name: /^Gespeichertes/ })).toBeVisible();

  const program = page.getByRole('group', { name: 'Logo für die Programmoberfläche' });
  await program.getByLabel(/^Datei auswählen/).setInputFiles(svg(SCRIPT));
  await expect(program.getByText('Das SVG enthält nicht erlaubte Inhalte.')).toBeVisible();
  await expect(program.getByRole('button', { name: 'Logo speichern' })).toBeDisabled();

  await program.getByLabel(/^Datei auswählen/).setInputFiles(svg(LOGO));
  await expect(program.getByRole('img', { name: /^Vorschau/ })).toBeVisible();
  await program.getByRole('button', { name: 'Logo speichern' }).click();
  await expect(program.getByRole('status')).toHaveText('Das Logo wurde gespeichert.');
  const header = page.locator('header img.app-logo');
  await expect(header).toBeVisible();
  await expect(header).toHaveAttribute('src', /^\/api\/organisation\/logo\?v=[0-9a-f]{64}$/);

  const anonymous = await browser.newPage();
  await anonymous.goto('/anmelden');
  await expect(anonymous.locator('.organisation-name img.organisation-logo')).toBeVisible();
  await anonymous.close();

  await program.getByRole('button', { name: 'Logo entfernen' }).click();
  await expect(program.getByText('Kein Logo.')).toBeVisible();
  await certificate.getByRole('button', { name: 'Logo entfernen' }).click();
  await expect(certificate.getByText('Kein Logo.')).toBeVisible();
  await expect(page.locator('header img.app-logo')).toHaveCount(0);
});
