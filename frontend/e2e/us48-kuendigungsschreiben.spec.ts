/**
 * End-to-end tests of 030 „Kündigung und Rücknahme mit Termin und Schreiben“ (tasks.md T041,
 * quickstart.md). `e2e.107` records, revokes and corrects a termination with letters in a narrow
 * window; `e2e.108` works with the keyboard; `e2e.109` cannot reach the letters of `e2e.108` and
 * adds a letter to an archived mandate. All data and files are invented.
 */
import { readFile } from 'node:fs/promises';
import { expect, test, type Locator, type Page } from '@playwright/test';
import { createMandate, personPage } from './support/session';

/** Format of dates in Berlin, as in the interface of the server. */
const ISO_DAY = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' });

/** Today in Berlin as ISO date. */
const TODAY = ISO_DAY.format(new Date());

/** Yesterday in Berlin as ISO date. */
const YESTERDAY = ISO_DAY.format(new Date(Date.now() - 24 * 60 * 60 * 1000));

/** The previous year; a termination received in its March ended with it. */
const LAST_YEAR = Number(TODAY.slice(0, 4)) - 1;

/** A PNG of one pixel. */
const PNG = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==',
  'base64',
);

/**
 * A PDF with one empty page.
 *
 * @param extra further entries of the catalog, for example a start action
 * @returns the bytes
 */
function pdf(extra = ''): Buffer {
  const objects = [
    `<< /Type /Catalog /Pages 2 0 R ${extra} >>`,
    '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>',
  ];
  let text = '%PDF-1.7\n';
  const offsets = objects.map((object, index) => {
    const offset = text.length;
    text += `${String(index + 1)} 0 obj\n${object}\nendobj\n`;
    return `${String(offset).padStart(10, '0')} 00000 n \n`;
  });
  const start = text.length;
  text += `xref\n0 4\n0000000000 65535 f \n${offsets.join('')}`;
  text += `trailer\n<< /Size 4 /Root 1 0 R >>\nstartxref\n${String(start)}\n%%EOF\n`;
  return Buffer.from(text, 'latin1');
}

/**
 * A German date.
 *
 * @param iso the ISO date
 * @returns for example `10.03.2026`
 */
function german(iso: string): string {
  return iso.split('-').reverse().join('.');
}

/**
 * The section with the terminations.
 *
 * @param page the page
 * @returns the section
 */
function section(page: Page): Locator {
  return page.getByRole('region', { name: 'Kündigung' });
}

/**
 * Chooses a file and waits until it is accepted.
 *
 * @param page the page
 * @param label the label of the field
 * @param name the name of the file
 * @param mimeType the declared type
 * @param buffer the bytes
 */
async function choose(
  page: Page,
  label: string,
  name: string,
  mimeType: string,
  buffer: Buffer,
): Promise<void> {
  await page.getByLabel(label, { exact: true }).setInputFiles({ name, mimeType, buffer });
  await expect(page.getByText(`Gewählt: ${name}`)).toBeVisible();
}

/**
 * Opens a mandate and fills in an ordinary termination.
 *
 * @param page the page
 * @param id the mandate
 * @param receivedOn the receipt
 */
async function fillTermination(page: Page, id: string, receivedOn: string): Promise<void> {
  await page.goto(`/mandate/${id}`);
  await page.getByRole('button', { name: 'Kündigen' }).click();
  await page.getByLabel('Eingang der Kündigung').fill(receivedOn);
  await expect(page.getByText(/^Vertragsende:/)).toBeVisible();
}

/**
 * Sends requests for a letter from the logged in page.
 *
 * @param page the page
 * @param path the path of the letter
 * @returns the status codes of opening, storing and removing
 */
async function letterStatuses(page: Page, path: string): Promise<number[]> {
  return page.evaluate(async (letter) => {
    const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
    const headers = {
      'Content-Type': 'application/pdf',
      'X-XSRF-TOKEN': decodeURIComponent(token),
    };
    const change = `${letter}?version=1`;
    const answers = [
      await fetch(letter),
      await fetch(change, { method: 'PUT', headers, body: '%PDF-1.7' }),
      await fetch(change, { method: 'DELETE', headers }),
    ];
    return answers.map((answer) => answer.status);
  }, path);
}

test('Kündigung und Rücknahme mit Schreiben, Berichtigungen, schmales Fenster', async ({
  browser,
}) => {
  const page = await personPage(browser, 'e2e.107');
  const id = await createMandate(page, 'Karla Schriftlich');
  await page.setViewportSize({ width: 400, height: 800 });
  const letter = pdf();

  await fillTermination(page, id, TODAY);
  await choose(page, 'Kündigungsschreiben (freiwillig)', 'Karla.pdf', 'application/pdf', letter);
  await page.getByRole('button', { name: 'Kündigung erfassen' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await expect(section(page)).toContainText(german(TODAY));

  // The download works without the preview (032). The file is unchanged, its name comes from VERA.
  const downloading = page.waitForEvent('download');
  await section(page).getByRole('button', { name: 'Kündigungsschreiben herunterladen' }).click();
  const download = await downloading;
  await expect(page.getByRole('dialog')).toHaveCount(0);
  expect(download.suggestedFilename()).toMatch(new RegExp(`^Kuendigung-\\d+-${TODAY}\\.pdf$`));
  expect((await readFile(await download.path())).equals(letter)).toBe(true);

  await page.getByRole('button', { name: 'Kündigung zurücknehmen' }).click();
  const dialog = page.getByRole('dialog', { name: 'Kündigung zurücknehmen' });
  await dialog.getByRole('button', { name: 'Kündigung zurücknehmen' }).click();
  await expect(dialog.getByText('Bitte das Eingangsdatum angeben.')).toBeVisible();
  await dialog.getByLabel('Eingang der Rücknahme').fill(YESTERDAY);
  await dialog.getByRole('button', { name: 'Kündigung zurücknehmen' }).click();
  await expect(dialog.getByText(/nicht vor dem Eingang der Kündigung/)).toBeVisible();
  await dialog.getByLabel('Eingang der Rücknahme').fill(TODAY);
  await dialog.getByRole('button', { name: 'Kündigung zurücknehmen' }).click();
  await expect(dialog).toHaveCount(0);
  await expect(page.getByText('aktiv', { exact: true })).toBeVisible();
  await expect(section(page)).toContainText('Kündigung, zurückgenommen');
  await expect(section(page).getByText('Schreiben nicht hinterlegt')).toHaveCount(1);

  // A file with a script is refused at the field, an image is accepted afterwards.
  await page.getByRole('button', { name: 'Rücknahmeschreiben hinzufügen' }).click();
  await choose(
    page,
    'Rücknahmeschreiben',
    'skript.pdf',
    'application/pdf',
    pdf('/OpenAction << /S /JavaScript /JS (app.alert\\(1\\)) >>'),
  );
  await page.getByRole('button', { name: 'Schreiben speichern' }).click();
  await expect(page.getByText(/Skripte, Anhänge oder automatische Aktionen/)).toBeVisible();
  await choose(page, 'Rücknahmeschreiben', 'foto.png', 'image/png', PNG);
  await page.getByRole('button', { name: 'Schreiben speichern' }).click();
  await expect(
    section(page).getByRole('button', { name: /^Rücknahmeschreiben \(Bild/ }),
  ).toBeVisible();

  // The page does not scroll sideways in the narrow window.
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= document.documentElement.clientWidth,
    ),
  ).toBe(true);

  await page.getByRole('button', { name: 'Rücknahme irrtümlich erfasst' }).click();
  await page.getByRole('button', { name: 'Rücknahme aufheben' }).click();
  await expect(page.getByText(/^gekündigt zum 31\.12\./)).toBeVisible();
  await expect(
    section(page).getByRole('button', { name: /^Kündigungsschreiben \(PDF/ }),
  ).toBeVisible();
  await expect(section(page)).not.toContainText('Rücknahmeschreiben');

  await page.getByRole('button', { name: 'Kündigung irrtümlich erfasst' }).click();
  await expect(page.getByRole('alertdialog')).toContainText('Karla Schriftlich');
  await page.getByRole('button', { name: 'Kündigung entfernen' }).click();
  await expect(section(page)).toHaveCount(0);
  await expect(page.getByText('aktiv', { exact: true })).toBeVisible();
});

test('Nur Tastatur, fremdes Konto und Nachreichen am archivierten Mandat', async ({ browser }) => {
  const page = await personPage(browser, 'e2e.108');
  const id = await createMandate(page, 'Ludwig Tastatur');
  await fillTermination(page, id, TODAY);
  await choose(page, 'Kündigungsschreiben (freiwillig)', 'brief.pdf', 'application/pdf', pdf());
  await page.getByRole('button', { name: 'Kündigung erfassen' }).press('Enter');
  await expect(page.getByRole('dialog')).toHaveCount(0);

  // Another account gets the same answer as for a letter that does not exist.
  const other = await personPage(browser, 'e2e.109');
  const path = `/api/mandates/${id}/terminations/1/letters/termination`;
  expect(await letterStatuses(other, path)).toEqual([404, 404, 404]);
  expect(await letterStatuses(other, path.replace(id, crypto.randomUUID()))).toEqual([
    404, 404, 404,
  ]);

  await page.getByRole('button', { name: 'Kündigung zurücknehmen' }).press('Enter');
  const receipt = page.getByLabel('Eingang der Rücknahme');
  await expect(receipt).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await page.getByRole('button', { name: 'Kündigung zurücknehmen' }).press('Enter');
  // The order of day and month while typing depends on the browser, so the date is filled in.
  await receipt.fill(TODAY);
  await page
    .getByRole('dialog')
    .getByRole('button', { name: 'Kündigung zurücknehmen' })
    .press('Enter');
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await expect(section(page)).toContainText('Kündigung, zurückgenommen');

  const archived = await createMandate(other, 'Mona Archiv', '1000.00', {
    validFrom: `${String(LAST_YEAR)}-01-01`,
  });
  await fillTermination(other, archived, `${String(LAST_YEAR)}-03-01`);
  await expect(other.getByText(/sofort\s+und endgültig archiviert/)).toBeVisible();
  await other.getByRole('button', { name: 'Kündigung erfassen' }).click();
  await expect(other.getByText(/Dieses Mandat ist archiviert/)).toBeVisible();

  const add = other.getByRole('button', { name: 'Kündigungsschreiben hinzufügen' });
  await add.click();
  const confirmation = other.getByRole('alertdialog');
  await expect(confirmation).toContainText('Mona Archiv');
  await expect(confirmation).toContainText(/nicht ersetzen und nur 24 Stunden lang entfernen/);
  await choose(other, 'Kündigungsschreiben', 'spaet.pdf', 'application/pdf', pdf());
  await other.getByRole('button', { name: 'Schreiben speichern' }).click();
  await expect(confirmation).toHaveCount(0);
  await expect(section(other)).toContainText(/möglich bis/);
  await expect(other.getByRole('button', { name: 'Kündigungsschreiben ersetzen' })).toHaveCount(0);

  await other.getByRole('button', { name: 'Kündigungsschreiben entfernen' }).click();
  await confirmation.getByRole('button', { name: 'Schreiben entfernen' }).click();
  await expect(section(other)).toContainText('Schreiben nicht hinterlegt');
  await expect(add).toBeVisible();
});
