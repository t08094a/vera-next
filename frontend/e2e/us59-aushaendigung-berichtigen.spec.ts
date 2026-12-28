/**
 * End-to-end tests of 039 „Datum der Aushändigung berichtigen“: the correction with reason and
 * confirmation (US1) and at an archived mandate (US2).
 *
 * Uses the fresh test account `e2e.132`. All data is invented.
 */
import { expect, test, type Page } from '@playwright/test';
import { createFarmMandate } from './support/mandates';
import { loggedInAs } from './support/session';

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

/**
 * An ISO date as the page shows it.
 *
 * @param iso the date
 * @returns `TT.MM.JJJJ`
 */
function shown(iso: string): string {
  return iso.split('-').reverse().join('.');
}

/**
 * Opens the dialog, fills it in and goes on to the confirmation.
 *
 * @param page the mandate page
 * @param date the correct date
 * @param reason the reason
 */
async function correct(page: Page, date: string, reason: string): Promise<void> {
  await page.getByRole('button', { name: 'Aushändigung berichtigen' }).click();
  const dialog = page.getByRole('dialog', { name: 'Aushändigung berichtigen' });
  await dialog.getByLabel('Unterlagen ausgehändigt am').fill(date);
  await dialog.getByLabel('Begründung').fill(reason);
  await dialog.getByRole('button', { name: 'Weiter' }).click();
}

test('US1 und US2: Aushändigung berichtigen, auch nach der Archivierung', async ({ page }) => {
  await loggedInAs(page, 'e2e.132');
  const id = await createFarmMandate(page, 'Hof Berichtigung');
  await page.goto(`/mandate/${id}`);
  const bar = page.getByRole('region', { name: 'Version des Versicherungsscheins' });
  const correction = page.getByRole('button', { name: 'Aushändigung berichtigen' });

  await test.step('ohne Datum gibt es nichts zu berichtigen', async () => {
    await expect(bar).toContainText('Version 1 in Bearbeitung (Entwurf)');
    await expect(correction).toHaveCount(0);
    await bar.getByRole('button', { name: 'Version abschließen …' }).click();
    const closing = page.getByRole('dialog', { name: 'Version 1 abschließen' });
    await closing.getByLabel('Unterlagen ausgehändigt am').fill(day(-15));
    await closing.getByRole('button', { name: 'Abschließen' }).click();
    await expect(bar).toContainText('Version 1 (Neuaufnahme)');
  });

  await test.step('US1: nur erlaubte Tage und nur mit Begründung', async () => {
    await correct(page, day(2), '');
    const dialog = page.getByRole('dialog', { name: 'Aushändigung berichtigen' });
    await expect(dialog.getByRole('alert')).toHaveCount(2);
    await expect(dialog.getByText('Bitte eine Begründung eintragen.')).toBeVisible();
    await expect(dialog.getByLabel('Unterlagen ausgehändigt am')).toBeFocused();
    await dialog.getByRole('button', { name: 'Abbrechen' }).click();
    await expect(page.getByText(shown(day(-15))).first()).toBeVisible();
  });

  await test.step('US1: nach der Nachfrage zählt das neue Datum für den Widerspruch', async () => {
    await correct(page, day(-3), 'Tippfehler beim Abschluss');
    const question = page.getByRole('alertdialog', { name: 'Aushändigung berichtigen' });
    await expect(question).toContainText(`von ${shown(day(-15))} auf ${shown(day(-3))}`);
    await expect(question).toContainText(
      `bis ${shown(day(17))} erfassen, bisher bis ${shown(day(5))}`,
    );
    await question.getByRole('button', { name: 'Datum berichtigen' }).click();
    await expect(question).toHaveCount(0);
    await expect(page.getByText(shown(day(-3))).first()).toBeVisible();

    await page.getByRole('button', { name: 'Widerspruch erfassen' }).click();
    await page.getByLabel('Eingang des Widerspruchs').fill(TODAY);
    await page.getByRole('button', { name: 'Weiter' }).click();
    const objection = page.getByRole('alertdialog');
    await expect(objection).toContainText(`bis ${shown(day(17))}`);
    await objection.getByRole('button', { name: 'Abbrechen' }).click();
    expect(new URL(page.url()).pathname).toBe(`/mandate/${id}`);
    expect(
      await page.evaluate(() =>
        JSON.stringify([Object.entries(sessionStorage), Object.entries(localStorage)]),
      ),
    ).not.toContain('Tippfehler');
  });

  await test.step('US2: am archivierten Mandat bleibt nur die Berichtigung möglich', async () => {
    await page.getByRole('button', { name: 'Ausschluss wegen Nichtzahlung' }).click();
    await page
      .getByLabel('wirksam zum (laut Bescheid)')
      .fill(`${String(Number(TODAY.slice(0, 4)) - 1)}-05-15`);
    await page.getByRole('button', { name: 'Weiter' }).click();
    await page.getByRole('button', { name: 'Endgültig ausschließen' }).click();
    await expect(page.getByText(/Dieses Mandat ist archiviert/)).toContainText(
      'das Datum der Aushändigung',
    );
    await expect(page.getByRole('link', { name: 'Bearbeiten' })).toHaveCount(0);

    await correct(page, day(-4), 'Doch einen Tag früher');
    const question = page.getByRole('alertdialog');
    await expect(question).toContainText('weil das Mandat archiviert ist');
    await question.getByRole('button', { name: 'Datum berichtigen' }).click();
    await expect(page.getByText(shown(day(-4))).first()).toBeVisible();
    await expect(page.getByText(/Dieses Mandat ist archiviert/)).toBeVisible();
  });
});
