/**
 * End-to-end test of 020 „Versionierung des Versicherungsscheins“: version 1 at creation and its
 * closing (US1), master data without version and the read only certificate (US2), the changes of
 * version 2 with reset and preview (US4, US5), the list of versions with history and the state of
 * a version (US3), and discarding version 3 (FR-017).
 *
 * Uses the fresh test account `e2e.93`. All data is invented.
 */
import { expect, test } from '@playwright/test';
import { addWholeSumPositions, confirmFirstVersion, createFarmMandate } from './support/mandates';
import { loggedInAs } from './support/session';

test('020: Version 1 abschließen, Stammdaten, Version 2 mit Zurücksetzen, Historie, Verwerfen', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.93');
  const id = await createFarmMandate(page, 'Hof Versionen');
  await addWholeSumPositions(page, id, { livestock: '1000.00' });
  await page.goto(`/mandate/${id}`);

  // US1: the new mandate is version 1 in progress; closing it fixes the certificate.
  const bar = page.getByRole('region', { name: 'Version des Versicherungsscheins' });
  await expect(bar).toContainText('Version 1 in Bearbeitung (Entwurf)');
  await expect(bar).toContainText('erst nach dem Abschluss von Version 1');
  await bar.getByRole('button', { name: 'Version abschließen …' }).click();
  const closing = page.getByRole('dialog', { name: 'Version 1 abschließen' });
  await expect(closing).toContainText('Neuaufnahme');
  await expect(closing).toContainText('neu: Bestand');
  await confirmFirstVersion(closing);
  await expect(bar).toContainText('Version 1 (Neuaufnahme), gültig ab 01.01.2026');
  await expect(page.getByRole('button', { name: 'Position hinzufügen' })).toHaveCount(0);
  await expect(bar).toContainText('sind nur lesbar');

  // US2: master data change without version; the certificate fields are read only.
  await page.getByRole('link', { name: 'Bearbeiten' }).click();
  for (const label of ['Firma', 'Vorname', 'Nachname']) {
    await expect(page.getByLabel(label, { exact: true })).toHaveAttribute('readonly', '');
  }
  await page.getByLabel(/^Straße/).fill('Neuer Hofweg');
  await page.getByRole('button', { name: 'Änderungen speichern' }).click();
  await expect(page.getByText('Neuer Hofweg 3')).toBeVisible();
  await expect(bar).toContainText('Version 1 (Neuaufnahme)');

  // US4/US5: version 2 with a new position, reset, added again and closed as increase.
  await bar.getByRole('button', { name: 'Versicherungsschein aktualisieren' }).click();
  await expect(bar).toContainText('Version 2 in Bearbeitung (Entwurf)');
  await addWholeSumPositions(page, id, { deadStock: '500.00' });
  await page.reload();
  await expect(bar).toContainText('neu: Bestand');
  await bar.getByRole('button', { name: 'Bestand zurücksetzen' }).click();
  await expect(bar).toContainText('Keine Änderungen gegenüber dem Stand zu Beginn der Version.');
  await addWholeSumPositions(page, id, { deadStock: '500.00' });
  await page.reload();
  await bar.getByRole('button', { name: 'Version abschließen …' }).click();
  const second = page.getByRole('dialog', { name: 'Version 2 abschließen' });
  await expect(second).toContainText('Erhöhung');
  await expect(second.getByLabel('Gültig ab')).not.toHaveValue('');
  await expect(second.getByLabel('Unterlagen ausgehändigt am')).toHaveCount(0);
  await second.getByRole('button', { name: 'Abschließen' }).click();
  await expect(bar).toContainText('Version 2 (Erhöhung)');

  // US3: the list of versions with history, and the state of version 1 with the old address.
  const versions = page.getByRole('region', { name: 'Versionen' });
  await expect(versions).toContainText('Version 1: Neuaufnahme');
  await expect(versions).toContainText('Version 2: Erhöhung');
  await expect(versions.getByRole('row', { name: /hinzugekommen V2/ })).toBeVisible();
  await versions.getByRole('link', { name: 'Version 1 ansehen' }).click();
  await expect(
    page.getByRole('heading', { name: 'Version 1 des Versicherungsscheins' }),
  ).toBeVisible();
  await expect(page.getByText(/^Hofweg 3/)).toBeVisible();
  await page.getByRole('link', { name: 'Zum Mandat' }).click();

  // FR-017: version 3 is discarded; version 2 stays in force.
  await bar.getByRole('button', { name: 'Versicherungsschein aktualisieren' }).click();
  await bar.getByRole('button', { name: 'Version verwerfen …' }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Version verwerfen' }).click();
  await expect(bar).toContainText('Version 2 (Erhöhung)');
  await expect(
    bar.getByRole('button', { name: 'Versicherungsschein aktualisieren' }),
  ).toBeVisible();
});
