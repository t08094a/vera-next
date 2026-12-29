/**
 * End-to-end tests of 044 „Unterschriebene Dokumente am Mandat“ (tasks.md T026, quickstart.md).
 * `e2e.141` stores, opens, saves and removes documents, also in a narrow window; `e2e.142` cannot
 * reach them and adds one to an archived mandate. All data and files are invented.
 */
import { expect, test, type Locator, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { drawn, preview, press, savedFile } from './support/preview';
import { closeVersion, createMandate, personPage } from './support/session';

/** Today in Berlin as ISO date. */
const TODAY = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' }).format(new Date());

/** The previous year; a termination received in its March ended with it. */
const LAST_YEAR = Number(TODAY.slice(0, 4)) - 1;

/** The document that the first test leaves behind for the second one, with its mandate. */
let stored = { mandate: '', id: '' };

// Each account can only log in once, so the second test uses the document of the first one.
test.describe.configure({ mode: 'serial' });

/** A PNG of one pixel. */
const PNG = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==',
  'base64',
);

/**
 * A PDF with empty pages.
 *
 * @param pages the number of pages
 * @returns the bytes
 */
function pdf(pages = 1): Buffer {
  const kids = Array.from({ length: pages }, (_, index) => `${String(index + 3)} 0 R`).join(' ');
  const objects = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    `<< /Type /Pages /Kids [${kids}] /Count ${String(pages)} >>`,
    ...Array.from(
      { length: pages },
      () => '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>',
    ),
  ];
  let text = '%PDF-1.7\n';
  const offsets = objects.map((object, index) => {
    const offset = text.length;
    text += `${String(index + 1)} 0 obj\n${object}\nendobj\n`;
    return `${String(offset).padStart(10, '0')} 00000 n \n`;
  });
  const start = text.length;
  const size = String(objects.length + 1);
  text += `xref\n0 ${size}\n0000000000 65535 f \n${offsets.join('')}`;
  text += `trailer\n<< /Size ${size} /Root 1 0 R >>\nstartxref\n${String(start)}\n%%EOF\n`;
  return Buffer.from(text, 'latin1');
}

/**
 * The section with the documents.
 *
 * @param page the page
 * @returns the section
 */
function section(page: Page): Locator {
  return page.getByRole('region', { name: 'Unterschriebene Dokumente' });
}

/**
 * Opens the dialog for storing.
 *
 * @param page the page
 * @returns the dialog
 */
async function openDialog(page: Page): Promise<Locator> {
  await section(page).getByRole('button', { name: 'Dokument ablegen' }).click();
  return page.getByRole('alertdialog', { name: 'Unterschriebenes Dokument ablegen' });
}

/**
 * Chooses a file and waits until it is accepted.
 *
 * @param dialog the dialog
 * @param name the name of the file
 * @param mimeType the declared type
 * @param buffer the bytes
 */
async function choose(
  dialog: Locator,
  name: string,
  mimeType: string,
  buffer: Buffer,
): Promise<void> {
  await dialog.getByLabel('Datei', { exact: true }).setInputFiles({ name, mimeType, buffer });
  await expect(dialog.getByText(`Gewählt: ${name}`)).toBeVisible();
}

/**
 * Sends requests for the documents from the logged in page.
 *
 * @param page the page
 * @param mandate the mandate
 * @param id the document
 * @returns the status codes of listing, storing, opening and removing
 */
async function statuses(page: Page, mandate: string, id: string): Promise<number[]> {
  return page.evaluate(
    async ([path, document_]) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
      const headers = { 'X-XSRF-TOKEN': decodeURIComponent(token) };
      const body = new FormData();
      const details = JSON.stringify({ kind: 'RECEIPT', confirmed: false });
      body.append('details', new Blob([details], { type: 'application/json' }));
      body.append('file', new Blob(['%PDF-1.7'], { type: 'application/pdf' }), 'dokument');
      const answers = [
        await fetch(path),
        await fetch(path, { method: 'POST', headers, body }),
        await fetch(`${path}/${document_}`),
        await fetch(`${path}/${document_}`, { method: 'DELETE', headers }),
      ];
      return answers.map((answer) => answer.status);
    },
    [`/api/mandates/${mandate}/documents`, id] as const,
  );
}

test('Ablegen, Ansehen, Herunterladen und Entfernen, auch bei 320 Bildpunkten', async ({
  browser,
}) => {
  const page = await personPage(browser, 'e2e.141');
  const violations = await watchProtection(page);
  const id = await createMandate(page, 'Doris Unterschrift');
  await closeVersion(page, id);
  await page.goto(`/mandate/${id}`);
  await expect(section(page)).toContainText('Noch kein unterschriebenes Dokument abgelegt.');

  // The certificate of the last closed version is chosen in advance (SC-001).
  const scan = pdf(2);
  let dialog = await openDialog(page);
  await expect(dialog.getByLabel('Art')).toHaveValue('CERTIFICATE');
  await expect(dialog.getByLabel('Version')).toHaveValue('1');
  expect(await appearanceProblems(page, 'Dokument ablegen')).toEqual([]);
  await choose(dialog, 'Schein Doris.pdf', 'application/pdf', scan);
  const answer = page.waitForResponse((response) => response.request().method() === 'POST');
  await dialog.getByRole('button', { name: 'Dokument speichern' }).click();
  await expect(page.getByText('Das Dokument ist abgelegt.')).toBeFocused();
  stored = { mandate: id, id: ((await (await answer).json()) as { id: string }).id };
  const name = 'Versicherungsschein, Version 1';
  await expect(section(page).getByRole('button', { name: `${name} (PDF` })).toBeVisible();

  await section(page)
    .getByRole('button', { name: `${name} (PDF` })
    .click();
  await drawn(page, 1);
  await expect(preview(page)).toContainText('Version 1');
  await press(page, 'Schließen');

  // The file is unchanged, its name comes from VERA.
  const saved = await savedFile(page, () =>
    section(page)
      .getByRole('button', { name: `${name} herunterladen` })
      .click(),
  );
  expect(saved.name).toMatch(/^Versicherungsschein-\d+-V1\.pdf$/);
  expect(saved.content.equals(scan)).toBe(true);

  // A refused file keeps what was entered; a photo is accepted afterwards.
  await page.setViewportSize({ width: 320, height: 800 });
  dialog = await openDialog(page);
  await dialog.getByLabel('Art').selectOption('Sonstiges');
  await dialog.getByLabel('Bezeichnung').fill('Vollmacht');
  await choose(dialog, 'lang.pdf', 'application/pdf', pdf(21));
  await dialog.getByRole('button', { name: 'Dokument speichern' }).click();
  await expect(dialog.getByRole('alert')).toContainText('mehr als 20 Seiten');
  await expect(dialog.getByLabel('Bezeichnung')).toHaveValue('Vollmacht');
  await choose(dialog, 'foto.png', 'image/png', PNG);
  await dialog.getByRole('button', { name: 'Dokument speichern' }).click();
  await expect(section(page).getByRole('button', { name: /^Vollmacht \(Bild/ })).toBeVisible();
  expect(await appearanceProblems(page, 'Unterschriebene Dokumente')).toEqual([]);

  // Documents do not change the version of the mandate, so the page shows them after loading again.
  await page.reload();
  await section(page).getByRole('button', { name: 'Vollmacht entfernen' }).click();
  const question = page.getByRole('alertdialog', { name: 'Dokument entfernen' });
  await expect(question).toContainText('Vollmacht');
  await question.getByRole('button', { name: 'Dokument entfernen' }).click();
  await expect(page.getByText('Das Dokument ist entfernt.')).toBeFocused();
  await expect(section(page).getByText('Vollmacht')).toHaveCount(0);
  await expect(section(page).getByRole('button', { name: `${name} (PDF` })).toBeVisible();
  expect(violations).toEqual([]);
});

test('Fremdes Konto und Nachreichen am archivierten Mandat', async ({ browser }) => {
  // Another account gets the same answer as for a mandate that does not exist.
  const other = await personPage(browser, 'e2e.142');
  expect(await statuses(other, stored.mandate, stored.id)).toEqual([404, 404, 404, 404]);
  expect(await statuses(other, crypto.randomUUID(), stored.id)).toEqual([404, 404, 404, 404]);

  const archived = await createMandate(other, 'Frieda Archiv', '1000.00', {
    validFrom: `${String(LAST_YEAR)}-01-01`,
  });
  // The document of the other mandate is not reachable through the own one.
  expect((await statuses(other, archived, stored.id)).slice(2)).toEqual([404, 404]);
  await other.goto(`/mandate/${archived}`);
  await other.getByRole('button', { name: 'Kündigen' }).click();
  await other.getByLabel('Eingang der Kündigung').fill(`${String(LAST_YEAR)}-03-01`);
  await expect(other.getByText(/sofort\s+und endgültig archiviert/)).toBeVisible();
  await other.getByRole('button', { name: 'Kündigung erfassen' }).click();
  await expect(other.getByText(/Dieses Mandat ist archiviert/)).toBeVisible();

  const late = await openDialog(other);
  await expect(late).toContainText(/nur 24 Stunden lang entfernen/);
  await late.getByLabel('Art').selectOption('Beratungsprotokoll');
  await choose(late, 'spaet.pdf', 'application/pdf', pdf());
  await late.getByRole('button', { name: 'Dokument speichern' }).click();
  await expect(section(other)).toContainText(/möglich bis/);
  await section(other).getByRole('button', { name: 'Beratungsprotokoll entfernen' }).click();
  await other.getByRole('alertdialog').getByRole('button', { name: 'Dokument entfernen' }).click();
  await expect(section(other)).toContainText('Noch kein unterschriebenes Dokument abgelegt.');
});
