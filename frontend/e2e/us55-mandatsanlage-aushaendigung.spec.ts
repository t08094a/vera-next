/**
 * End-to-end tests of 033 „Mandatsanlage mit Entwurf und Aushändigung“: creation without insured
 * sums and number and name in the title (US1, US3), the day of the handover when version 1 is closed
 * (US2) and the most days before the closing with a valid-from date (US4).
 *
 * Uses the fresh test accounts `e2e.126` and `e2eadmin.26`. All data is invented. The changed rule
 * applies far in the future and is removed at the end, so that other tests see the default.
 */
import { expect, test } from '@playwright/test';
import { field } from './support/mandates';
import { loggedInAs, renewOnPage } from './support/session';

/** Today in Berlin as ISO date. */
const TODAY = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' }).format(new Date());

/**
 * A day relative to today.
 *
 * @param days the days to add, negative for the past
 * @returns the ISO date
 */
function day(days: number): string {
  const date = new Date(`${TODAY}T12:00:00Z`);
  date.setUTCDate(date.getUTCDate() + days);
  return date.toISOString().slice(0, 10);
}

test('US1 bis US3: Anlage ohne Summen, Name im Titel, Aushändigung beim Abschluss', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.126');
  await page.getByRole('link', { name: 'Neues Mandat' }).click();
  await expect(page.getByRole('heading', { name: 'Neues Mandat' })).toBeVisible();

  await test.step('US1: das Formular hat keine Summen und keine Aushändigung', async () => {
    await expect(page.getByRole('group', { name: /^Versicherungssummen/ })).toHaveCount(0);
    await expect(page.locator('output')).toHaveCount(0);
    await expect(page.getByLabel(/Vorsorgeversicherung/)).toHaveCount(0);
    await expect(page.getByLabel(/^Unterlagen ausgehändigt am/)).toHaveCount(0);
    await field(page, 'Firma').fill('Hof Anlage GbR');
    await field(page, 'Straße').fill('Feldweg');
    await field(page, 'Hausnummer').fill('4');
    await field(page, 'Postleitzahl').fill('84028');
    await field(page, 'Ort').fill('Landshut');
    await page.getByRole('radio', { name: 'Nein' }).check();
    await field(page, 'Gültig ab').fill('2026-01-01');
    await page.getByRole('button', { name: 'Mandat anlegen' }).click();
  });

  await test.step('US3: Nummer und Name stehen sofort im Titel der Seite', async () => {
    await expect(
      page.getByRole('heading', { name: /^Mandat \d{5} – Hof Anlage GbR$/ }),
    ).toBeVisible();
    await expect(page).toHaveURL(/\/mandate\/[A-Za-z0-9_-]{22}$/);
    expect(await page.title()).not.toContain('Hof Anlage');
  });

  const bar = page.getByRole('region', { name: 'Version des Versicherungsscheins' });
  const dialog = page.getByRole('dialog', { name: 'Version 1 abschließen' });
  const handover = dialog.getByLabel('Unterlagen ausgehändigt am');
  const confirm = dialog.getByRole('button', { name: 'Abschließen' });

  await test.step('US1: die Summen 5 bis 7 folgen im Entwurf', async () => {
    await page.getByRole('link', { name: 'Bearbeiten' }).click();
    await expect(field(page, 'Vorsorgeversicherung')).toHaveValue('0,00');
    await expect(page.getByText(/keine Positionen/)).toHaveCount(0);
    await field(page, 'Vorsorgeversicherung').fill('1.000');
    await page.getByRole('button', { name: 'Änderungen speichern' }).click();
    await expect(page.getByText('1.000,00').first()).toBeVisible();
    await expect(page.getByRole('button', { name: 'Widerspruch erfassen' })).toHaveCount(0);
  });

  await test.step('US2: ohne gültiges Datum kein Abschluss', async () => {
    await bar.getByRole('button', { name: 'Version abschließen …' }).click();
    await expect(handover).toHaveValue('');
    await expect(handover).toHaveAccessibleDescription(
      'Nicht in der Zukunft und höchstens 20 Tage zurück. Nach dem Speichern lässt sich das Datum nur noch mit Begründung berichtigen.',
    );
    await confirm.click();
    await expect(dialog.getByRole('alert')).toHaveText(
      'Bitte das Datum der Aushändigung eintragen.',
    );
    for (const wrong of [day(2), day(-22)]) {
      await handover.fill(wrong);
      await confirm.click();
      await expect(dialog.getByRole('alert')).toHaveText(
        'Das Datum darf nicht in der Zukunft und höchstens 20 Tage zurück liegen.',
      );
    }
    await expect(bar).toContainText('Version 1 in Bearbeitung (Entwurf)');
  });

  await test.step('US2: Abschluss und Datum gemeinsam, danach Widerspruch möglich', async () => {
    await handover.fill(day(-3));
    await confirm.click();
    await expect(bar).toContainText('Version 1 (Neuaufnahme)');
    await expect(page.getByText(day(-3).split('-').reverse().join('.')).first()).toBeVisible();
    await expect(page.getByRole('button', { name: 'Widerspruch erfassen' })).toBeVisible();
  });
});

test('US4: Höchstzahl der Tage ab einem Datum ändern', async ({ page }) => {
  await loggedInAs(page, 'e2eadmin.26', 'Freigaben');
  await page.goto('/verwaltung/aushaendigung');
  await expect(page.getByRole('heading', { name: 'Aushändigung der Unterlagen' })).toBeVisible();
  await renewOnPage(page);
  const save = page.getByRole('button', { name: 'Regeln speichern' });
  const first = page.getByRole('group', { name: 'Eintrag 1' });
  const second = page.getByRole('group', { name: 'Eintrag 2' });
  await expect(first.getByLabel('Höchstens Tage vor dem Abschluss')).toHaveValue('20');

  await page.getByRole('button', { name: 'Eintrag hinzufügen' }).click();
  await second.getByLabel('Gültig ab').fill('2150-01-01');
  await second.getByLabel('Höchstens Tage vor dem Abschluss').fill('400');
  await save.click();
  await expect(second.getByText('Erlaubt sind 1 bis 365 Tage.')).toBeVisible();

  await second.getByLabel('Höchstens Tage vor dem Abschluss').fill('30');
  await save.click();
  await expect(page.getByRole('status')).toContainText('Die Regeln wurden gespeichert.');
  await expect(page.getByText(/Zuletzt geändert am .* von e2eadmin\.26\./)).toBeVisible();
  await page.goto('/verwaltung/organisation');
  await expect(
    page.getByText(/Aushändigung der Unterlagen: vorher „ab 01\.01\.1900: 20 Tage“/),
  ).toBeVisible();

  // Back to the default, so that other tests see it.
  await page.goto('/verwaltung/aushaendigung');
  await page.getByRole('button', { name: 'Eintrag 2 entfernen' }).click();
  await save.click();
  await expect(page.getByRole('status')).toContainText('Die Regeln wurden gespeichert.');
});
