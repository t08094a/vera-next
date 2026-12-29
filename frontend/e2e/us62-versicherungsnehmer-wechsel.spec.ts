/**
 * End-to-end tests of 042 „Wechsel des Versicherungsnehmers“: farm transfer with handover and its
 * correction (US1), the termination by the acquirer and who keeps paying (US2, US3), inheritance with
 * withdrawal and discarding (US1), the appearance of the new page and section, and the period of the
 * acquirer kept by administrators (US4).
 *
 * Uses the fresh test accounts `e2e.137` to `e2e.139` and `e2eadmin.31`. All data is invented. The
 * changed rule applies far in the future and is removed at the end, so that other tests see the
 * default.
 */
import { expect, test, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { createFarmMandate } from './support/mandates';
import { closeVersion, loggedInAs, renewOnPage } from './support/session';

/** Today in Berlin as ISO date. */
const TODAY = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' }).format(new Date());

/** Name of the section on the mandate page. */
const SECTION = 'Wechsel des Versicherungsnehmers';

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
 * Creates a mandate with closed version 1 and opens its page.
 *
 * @param page the logged in page
 * @param name the name of the policyholder
 * @returns the public ID
 */
async function closedMandate(page: Page, name: string): Promise<string> {
  const id = await createFarmMandate(page, name);
  await closeVersion(page, id);
  await page.goto(`/mandate/${id}`);
  return id;
}

/**
 * Fills in the new policyholder on the page of the change, without direct debit.
 *
 * @param page the page
 * @param lastName the last name
 */
async function fillHolder(page: Page, lastName: string): Promise<void> {
  await page.getByLabel('Nachname').fill(lastName);
  await page.getByLabel('Straße *').fill('Nachfolgerweg');
  await page.getByLabel('Hausnummer *').fill('7');
  await page.getByLabel('Postleitzahl *').fill('84028');
  await page.getByLabel('Ort *').fill('Landshut');
  await page.getByLabel('Nein', { exact: true }).check();
}

test('US1 bis US3: Hofübergabe, Aushändigung, Kündigung des Erwerbers', async ({ page }) => {
  await loggedInAs(page, 'e2e.137');
  const id = await closedMandate(page, 'Altbauer Testhof');
  const bar = page.getByRole('region', { name: 'Version des Versicherungsscheins' });
  const section = page.getByRole('region', { name: SECTION });

  await test.step('US1: nichts vom bisherigen vorbelegt, der Server prüft die Tage', async () => {
    await page.getByRole('link', { name: 'Versicherungsnehmer wechseln' }).click();
    await expect(page.getByRole('heading', { level: 1 })).toContainText('wechseln: Mandat');
    await expect(page.getByLabel('Straße *')).toHaveValue('');
    await expect(page.getByLabel('IBAN *')).toHaveValue('');
    await page.getByLabel('Grund *').selectOption('Hofübergabe');
    await page.getByLabel('Übergang am *').fill(day(1));
    await fillHolder(page, 'Jungbauer Testhof');
    await page.getByRole('button', { name: 'Wechsel speichern' }).click();
    await expect(page.getByText(/Der Übergang darf nicht in der Zukunft/)).toBeVisible();
    await page.getByLabel('Übergang am *').fill(day(-10));
    await page.getByRole('button', { name: 'Wechsel speichern' }).click();
  });

  await test.step('US1: der Wechsel öffnet Version 2 und nennt den bisherigen', async () => {
    await expect(page).toHaveURL(new RegExp(`/mandate/${id}$`));
    await expect(page.getByRole('heading', { level: 1 })).toContainText('Jungbauer Testhof');
    await expect(bar).toContainText('Version 2 in Bearbeitung (Entwurf)');
    await expect(section).toContainText('Altbauer Testhof');
    await expect(section).toContainText('gilt erst, wenn Version 2 abgeschlossen ist');
    expect(
      await page.evaluate(() =>
        JSON.stringify([Object.entries(sessionStorage), Object.entries(localStorage)]),
      ),
    ).not.toContain('Jungbauer');
  });

  await test.step('US1: der Abschluss verlangt die Aushändigung an den neuen', async () => {
    await bar.getByRole('button', { name: 'Version abschließen …' }).click();
    const closing = page.getByRole('dialog', { name: 'Version 2 abschließen' });
    await expect(closing).toContainText('Datenänderung, Wechsel des Versicherungsnehmers');
    await closing.getByRole('button', { name: 'Abschließen' }).click();
    await expect(closing.getByRole('alert')).toHaveText(
      'Bitte das Datum der Aushändigung eintragen.',
    );
    await closing.getByLabel('Unterlagen ausgehändigt am').fill(day(-3));
    await closing.getByRole('button', { name: 'Abschließen' }).click();
    await expect(bar).toContainText('Version 2 (Datenänderung)');
    await expect(section).toContainText(shown(day(-3)));
    await expect(page.getByRole('button', { name: 'Widerspruch erfassen' })).toHaveCount(0);
  });

  await test.step('US1: das Datum der Aushändigung lässt sich berichtigen (039 FR-014)', async () => {
    await section.getByRole('button', { name: /^Aushändigung/ }).click();
    const dialog = page.getByRole('dialog', { name: 'Aushändigung berichtigen' });
    await dialog.getByLabel('Unterlagen ausgehändigt am').fill(day(-4));
    await dialog.getByLabel('Begründung').fill('Tippfehler beim Abschluss');
    await dialog.getByRole('button', { name: 'Weiter' }).click();
    const question = page.getByRole('alertdialog');
    await expect(question).toContainText(`von ${shown(day(-3))} auf ${shown(day(-4))}`);
    await question.getByRole('button', { name: 'Datum berichtigen' }).click();
    await expect(section).toContainText(shown(day(-4)));
  });

  await test.step('US2 und US3: Kündigung des Erwerbers, der bisherige zahlt weiter', async () => {
    await expect(section).toContainText('Kündigung durch den Erwerber möglich bis');
    await page.getByRole('button', { name: 'Kündigen' }).click();
    const dialog = page.getByRole('dialog', { name: 'Kündigung erfassen' });
    await dialog.getByLabel('Eingang der Kündigung').fill(TODAY);
    await dialog.getByLabel(/durch den Erwerber, mit sofortiger Wirkung/).check();
    await expect(dialog.getByRole('note')).toContainText('Altbauer Testhof, nicht der Erwerber');
    await expect(dialog.getByText(shown(TODAY))).toBeVisible();
    await dialog.getByRole('button', { name: 'Kündigung erfassen' }).click();
    await expect(page.getByText(`gekündigt zum ${shown(TODAY)}`)).toBeVisible();
    await expect(page.getByRole('link', { name: 'Versicherungsnehmer wechseln' })).toHaveCount(0);

    await expect(page.getByRole('button', { name: 'Ausschluss wegen Nichtzahlung' })).toHaveCount(
      0,
    );

    const revoke = section.getByRole('button', {
      name: /^Einzugsermächtigung des bisherigen widerrufen/,
    });
    await revoke.click();
    const question = page.getByRole('alertdialog');
    await expect(question).toContainText('Altbauer Testhof');
    await question.getByRole('button', { name: 'Einzugsermächtigung widerrufen' }).click();
    await expect(question).toHaveCount(0);
    await expect(revoke).toHaveCount(0);
  });
});

test('US1: Erbfall ändern, zurücknehmen und mit der Version verwerfen', async ({ page }) => {
  await loggedInAs(page, 'e2e.138');
  const id = await closedMandate(page, 'Erblasser Testhof');
  const title = page.getByRole('heading', { level: 1 });

  /**
   * Records an inheritance.
   *
   * @param name the last name of the heir
   */
  async function inherit(name: string): Promise<void> {
    await page.goto(`/mandate/${id}/wechsel`);
    await page.getByLabel('Grund *').selectOption('Erbfall');
    await expect(page.getByLabel('Erwerber wusste davon seit')).toHaveCount(0);
    await page.getByLabel('Übergang am *').fill(day(-5));
    await fillHolder(page, name);
    await page.getByRole('button', { name: 'Wechsel speichern' }).click();
    await expect(title).toContainText(name);
  }

  await test.step('mit Eingaben fragt die Seite vor dem Verlassen nach', async () => {
    await page.getByRole('link', { name: 'Versicherungsnehmer wechseln' }).click();
    await page.getByLabel('Nachname').fill('Verworfen');
    await page.getByRole('link', { name: 'Abbrechen' }).click();
    await page.getByRole('alertdialog').getByRole('button', { name: 'Verwerfen' }).click();
    await expect(title).toContainText('Erblasser Testhof');
  });

  await test.step('ändern und zurücknehmen stellt den bisherigen wieder her', async () => {
    await inherit('Erbin Testhof');
    await page.getByRole('link', { name: 'Wechsel ändern' }).click();
    await expect(page.getByLabel('Nachname')).toHaveValue('Erbin Testhof');
    await page.getByLabel('Nachname').fill('Erbe Testhof');
    await page.getByRole('button', { name: 'Wechsel speichern' }).click();
    await expect(title).toContainText('Erbe Testhof');
    await page.getByRole('button', { name: 'Wechsel zurücknehmen …' }).click();
    const question = page.getByRole('alertdialog', { name: 'Wechsel zurücknehmen' });
    await expect(question).toContainText('Erblasser Testhof');
    await question.getByRole('button', { name: 'Wechsel zurücknehmen' }).click();
    await expect(title).toContainText('Erblasser Testhof');
    await expect(page.getByText('Hofweg 3')).toBeVisible();
    await expect(page.getByRole('region', { name: SECTION })).toHaveCount(0);
  });

  await test.step('das Verwerfen der Version verwirft auch den Wechsel', async () => {
    await inherit('Erbengemeinschaft Testhof');
    await page.getByRole('button', { name: 'Version verwerfen …' }).click();
    const question = page.getByRole('alertdialog');
    await expect(question).toContainText('Auch der Wechsel des Versicherungsnehmers');
    await question.getByRole('button', { name: 'Version verwerfen' }).click();
    await expect(title).toContainText('Erblasser Testhof');
  });
});

test('Seite, Abschnitt und Dialoge des Wechsels sind barrierefrei und passen in jede Breite', async ({
  page,
}) => {
  const breaches = await watchProtection(page);
  await loggedInAs(page, 'e2e.139');
  await closedMandate(page, 'Ansicht Testhof');
  await page.getByRole('link', { name: 'Versicherungsnehmer wechseln' }).click();
  await page.getByLabel('Grund *').selectOption('Hofübergabe');
  await page.getByRole('button', { name: 'Wechsel speichern' }).click();
  await expect(page.getByText('Bitte den Tag des Übergangs angeben.')).toBeVisible();
  expect.soft(await appearanceProblems(page, 'Versicherungsnehmer wechseln')).toEqual([]);

  await page.getByLabel('Übergang am *').fill(day(-10));
  await fillHolder(page, 'Ansicht Nachfolger');
  await page.getByRole('button', { name: 'Wechsel speichern' }).click();
  await expect(page.getByRole('region', { name: SECTION })).toBeVisible();
  expect.soft(await appearanceProblems(page, 'Mandat mit offenem Wechsel')).toEqual([]);

  await page.getByRole('button', { name: 'Version abschließen …' }).click();
  await expect(page.getByLabel('Unterlagen ausgehändigt am')).toBeVisible();
  expect.soft(await appearanceProblems(page, 'Version mit Wechsel abschließen')).toEqual([]);
  await page.getByRole('button', { name: 'Abbrechen' }).click();

  await page.getByRole('button', { name: 'Kündigen' }).click();
  const dialog = page.getByRole('dialog', { name: 'Kündigung erfassen' });
  await dialog.getByLabel('Eingang der Kündigung').fill(TODAY);
  await dialog.getByLabel(/zum Ende des Jahres/).check();
  expect.soft(await appearanceProblems(page, 'Kündigung des Erwerbers')).toEqual([]);
  expect(breaches).toEqual([]);
});

test('US4: Frist der Sonderkündigung ab einem Datum ändern', async ({ page }) => {
  await loggedInAs(page, 'e2eadmin.31', 'Freigaben');
  await page
    .getByRole('navigation', { name: 'Verwaltung' })
    .getByRole('link', { name: 'Sonderkündigung' })
    .click();
  await expect(page.getByRole('heading', { name: 'Sonderkündigung' })).toBeVisible();
  await renewOnPage(page);
  const save = page.getByRole('button', { name: 'Regeln speichern' });
  const second = page.getByRole('group', { name: 'Eintrag 2' });
  await expect(
    page.getByRole('group', { name: 'Eintrag 1' }).getByLabel('Frist in Monaten'),
  ).toHaveValue('1');

  await page.getByRole('button', { name: 'Eintrag hinzufügen' }).click();
  await second.getByLabel('Gültig ab').fill('2150-01-01');
  await second.getByLabel('Frist in Monaten').fill('13');
  await save.click();
  await expect(second.getByText('Erlaubt sind 1 bis 12 Monate.')).toBeVisible();
  await second.getByLabel('Frist in Monaten').fill('2');
  await save.click();
  await expect(page.getByRole('status')).toContainText('Die Regeln wurden gespeichert.');
  await expect(page.getByText(/Zuletzt geändert am .* von e2eadmin\.31\./)).toBeVisible();
  await page.goto('/verwaltung/organisation');
  await expect(page.getByText(/Sonderkündigung: vorher „/)).toBeVisible();

  // Back to the default, so that other tests see it.
  await page.goto('/verwaltung/sonderkuendigung');
  await page.getByRole('button', { name: 'Eintrag 2 entfernen' }).click();
  await save.click();
  await expect(page.getByRole('status')).toContainText('Die Regeln wurden gespeichert.');
});
