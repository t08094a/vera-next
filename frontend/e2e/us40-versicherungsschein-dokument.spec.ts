/**
 * End-to-end test of 021 „Versicherungsschein als DIN-A4-Dokument“: closing version 1 stores the
 * PDF, the version bar and the list of versions offer it for download with a fixed file name
 * (US1, US3). Uses the fresh test account `e2e.94`. All data is invented.
 */
import { readFile } from 'node:fs/promises';
import { expect, test } from '@playwright/test';
import { addWholeSumPositions, createFarmMandate } from './support/mandates';
import { loggedInAs } from './support/session';

test('021: Abschluss erzeugt das Dokument, Download aus Versionsleiste und Versionsliste', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.94');
  const id = await createFarmMandate(page, 'Hof Dokument');
  await addWholeSumPositions(page, id, { livestock: '1000.00' });
  await page.goto(`/mandate/${id}`);

  const bar = page.getByRole('region', { name: 'Version des Versicherungsscheins' });
  await bar.getByRole('button', { name: 'Version abschließen …' }).click();
  await page
    .getByRole('dialog', { name: 'Version 1 abschließen' })
    .getByRole('button', { name: 'Abschließen' })
    .click();
  await expect(bar).toContainText('Bitte ausdrucken und unterschreiben lassen.');

  const [download] = await Promise.all([
    page.waitForEvent('download'),
    bar.getByRole('button', { name: 'Dokument herunterladen (PDF)' }).click(),
  ]);
  expect(download.suggestedFilename()).toMatch(/^Versicherungsschein-\d{5}-V1\.pdf$/);
  const pdf = await readFile(await download.path());
  expect(pdf.subarray(0, 5).toString('latin1')).toBe('%PDF-');

  const versions = page.getByRole('region', { name: 'Versionen' });
  const [again] = await Promise.all([
    page.waitForEvent('download'),
    versions.getByRole('button', { name: 'Herunterladen (PDF), Version 1' }).click(),
  ]);
  const second = await readFile(await again.path());
  expect(second.equals(pdf)).toBe(true);
});
