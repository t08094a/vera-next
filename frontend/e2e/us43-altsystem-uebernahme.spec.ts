/**
 * End-to-end test of 024 „Mandate aus dem Altsystem übernehmen“ (tasks.md T028, quickstart.md):
 * the administrator `e2eadmin.21` switches the import on, the trusted person `e2e.96` takes over
 * the artificial package `paket.zip`, enters „gültig ab“ for the file without print, lets VERA give
 * a new number to the file without number and checks one mandate; at the end the import is switched
 * off again, because the switch is visible to every other test. The stack needs the test key of
 * the artificial files (`VERA_LEGACY_IMPORT_KEY=Testschluessel01`). All data is invented.
 */
import { fileURLToPath } from 'node:url';
import { expect, test } from '@playwright/test';
import { loggedInAs, personPage, renewOnPage } from './support/session';

/** The artificial package of backend/src/test/resources/legacy (generate.py). */
const PACKAGE = fileURLToPath(
  new URL('../../backend/src/test/resources/legacy/paket.zip', import.meta.url),
);

/** A single artificial file with company, first and last name (028 FR-024). */
const COMPANY_FILE = fileURLToPath(
  new URL('../../backend/src/test/resources/legacy/firma-konto.vera', import.meta.url),
);

test('024: Administrator schaltet ein, Vertrauensperson übernimmt das Paket und prüft ein Mandat', async ({
  page,
  browser,
}) => {
  await loggedInAs(page, 'e2eadmin.21', 'Freigaben');
  await page.goto('/verwaltung/organisation');
  await renewOnPage(page);
  const section = page.getByRole('region', { name: 'Import aus dem Altsystem' });
  const toggle = section.getByRole('checkbox', { name: 'Import aus dem Altsystem eingeschaltet' });
  // The switch shows the stored state after the answer of the server.
  await toggle.click();
  await expect(toggle).toBeChecked();
  await expect(section.getByRole('status')).toHaveText(
    'Der Import aus dem Altsystem ist eingeschaltet.',
  );

  const person = await personPage(browser, 'e2e.96');
  await person.getByRole('link', { name: 'Aus dem Altsystem übernehmen' }).click();
  await expect(person.getByRole('heading', { name: 'Übernahme aus dem Altsystem' })).toBeVisible();
  await person.getByLabel('Datei (.zip oder .vera)').setInputFiles(PACKAGE);
  await person.getByRole('button', { name: 'Vorschau anzeigen' }).click();
  const preview = person.getByRole('table', { name: 'Vorschau je Datei' });
  await expect(preview.getByRole('row')).toHaveCount(7);
  await expect(preview.getByText('Keine gültige VERA-Datei oder nicht lesbar')).toBeVisible();

  const withoutPrint = person.getByRole('group', {
    name: 'Auswahl für Backup VERA Test/ohne-ausdruck.vera',
  });
  await withoutPrint.getByLabel('gültig ab (Pflicht)').fill('2026-05-01');
  const withoutNumber = person.getByRole('group', {
    name: 'Auswahl für Backup VERA Test/ohne-nummer.vera',
  });
  await withoutNumber.getByRole('radio', { name: 'Nein, neue Nummer vergeben' }).check();
  await person.getByRole('button', { name: 'Ausgewählte übernehmen' }).click();

  await expect(person.getByRole('status')).toContainText('5 Mandate wurden übernommen.');
  await expect(person.getByRole('link', { name: 'Mandat öffnen' })).toHaveCount(5);
  await person.getByRole('link', { name: 'Mandat öffnen' }).first().click();
  await expect(
    person.getByText('Aus dem Altsystem übernommen – bitte prüfen').first(),
  ).toBeVisible();

  // 033 FR-013: a mandate of the old system closes without asking for the handover.
  await person.getByRole('button', { name: 'Version abschließen' }).click();
  const closing = person.getByRole('dialog', { name: 'Version 1 abschließen' });
  await expect(closing.getByRole('button', { name: 'Abschließen' })).toBeEnabled();
  await expect(closing.getByLabel('Unterlagen ausgehändigt am')).toHaveCount(0);
  await closing.getByRole('button', { name: 'Abschließen' }).click();
  await expect(closing).toBeHidden();

  // 028: company, first and last name of the old system together; the company stays the holder.
  await person.goto('/mandate/uebernahme');
  await person.getByLabel('Datei (.zip oder .vera)').setInputFiles(COMPANY_FILE);
  await person.getByRole('button', { name: 'Vorschau anzeigen' }).click();
  await expect(preview.getByText('Agrar Konto GmbH, Max Hof Konto')).toBeVisible();
  await person.getByRole('button', { name: 'Ausgewählte übernehmen' }).click();
  await person.getByRole('link', { name: 'Mandat öffnen' }).click();
  await expect(person.getByText('Agrar Konto GmbH, Max Hof Konto').first()).toBeVisible();
  await expect(person.getByText('Agrar Konto GmbH', { exact: true })).toBeVisible();

  await toggle.click();
  await expect(toggle).not.toBeChecked();
  await expect(section.getByRole('status')).toHaveText(
    'Der Import aus dem Altsystem ist ausgeschaltet.',
  );
  await person.goto('/mandate/uebernahme');
  await expect(
    person.getByText('Die Übernahme aus dem Altsystem ist derzeit nicht verfügbar.'),
  ).toBeVisible();
});
