/**
 * End-to-end tests of 045 „Gekündigtes Mandat vorzeitig auf 0,00 € setzen“: the step with its
 * consequences and the locks after it (US1, US2), the revocation that brings back all positions
 * (US3), both corrections (US4), and the appearance of the dialog and the pages.
 *
 * Uses the fresh test accounts `e2e.143` to `e2e.145`. All data is invented. Which contribution the
 * direct debit file contains is checked by `ContributionZeroVersionIT`.
 */
import { expect, test, type Locator, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { addPositions, createFarmMandate } from './support/mandates';
import { closeVersion, loggedInAs } from './support/session';

/** Today in Berlin as ISO date. */
const TODAY = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' }).format(new Date());

/** Today as the page shows it. */
const TODAY_SHOWN = TODAY.split('-').reverse().join('.');

/** The label of the button that opens the dialog. */
const OPEN = 'Auf 0,00 € setzen …';

/**
 * The bar with the version of the insurance certificate.
 *
 * @param page the page
 * @returns the bar
 */
function bar(page: Page): Locator {
  return page.getByRole('region', { name: 'Version des Versicherungsscheins' });
}

/**
 * The section with the terminations.
 *
 * @param page the page
 * @returns the section
 */
function terminations(page: Page): Locator {
  return page.getByRole('region', { name: 'Kündigung' });
}

/**
 * The section with the current positions; the history of earlier versions stands elsewhere.
 *
 * @param page the page
 * @returns the section
 */
function positions(page: Page): Locator {
  return page.getByRole('region', { name: 'Positionen', exact: true });
}

/**
 * Creates a mandate with two positions and single values, closes version 1 and terminates it today.
 *
 * @param page the logged in page
 * @param name the name of the policyholder
 * @returns the public ID
 */
async function terminatedMandate(page: Page, name: string): Promise<string> {
  const id = await createFarmMandate(page, name);
  await addPositions(page, id, 2);
  await closeVersion(page, id);
  await page.goto(`/mandate/${id}`);
  await page.getByRole('button', { name: 'Kündigen' }).click();
  await page.getByLabel('Eingang der Kündigung').fill(TODAY);
  await page.getByRole('button', { name: 'Kündigung erfassen' }).click();
  await expect(page.getByText(/^gekündigt zum 31\.12\./)).toBeVisible();
  return id;
}

/**
 * Sets the opened mandate to 0,00 € from today.
 *
 * @param page the page
 */
async function setToZero(page: Page): Promise<void> {
  await page.getByRole('button', { name: OPEN }).click();
  const dialog = page.getByRole('dialog', { name: 'Mandat auf 0,00 € setzen' });
  await expect(dialog.getByLabel('Gültig ab')).toHaveValue(TODAY);
  await dialog.getByRole('button', { name: 'Auf 0,00 € setzen' }).click();
  await expect(dialog).toHaveCount(0);
  await expect(bar(page)).toContainText('Auf 0,00 € gesetzt.');
}

/**
 * Presses a button of a correction and confirms the question after checking it.
 *
 * @param page the page
 * @param correction the button of the correction
 * @param sentence what the question says about the versions
 * @param confirm the button that confirms
 */
async function correct(
  page: Page,
  correction: string,
  sentence: RegExp,
  confirm: string,
): Promise<void> {
  await page.getByRole('button', { name: correction }).click();
  const question = page.getByRole('alertdialog');
  await expect(question).toContainText(sentence);
  await question.getByRole('button', { name: confirm }).click();
  await expect(question).toHaveCount(0);
}

test('US1 bis US3: auf 0,00 € setzen, Folgen und Rücknahme mit allen Positionen', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.143');
  const id = await terminatedMandate(page, 'Nullsetzer Testhof');

  await test.step('US1: eine offene Version ist zuerst abzuschließen oder zu verwerfen', async () => {
    await page.getByRole('button', { name: 'Versicherungsschein aktualisieren' }).click();
    await expect(terminations(page)).toContainText('zuerst die offene Version abschließen');
    await expect(page.getByRole('button', { name: OPEN })).toHaveCount(0);
    await page.getByRole('button', { name: 'Version verwerfen …' }).click();
    await page.getByRole('alertdialog').getByRole('button', { name: 'Version verwerfen' }).click();
  });

  await test.step('US1, US2: der Dialog nennt Schutz, Positionen, Unterschrift und Beitrag', async () => {
    await page.getByRole('button', { name: OPEN }).click();
    const dialog = page.getByRole('dialog', { name: 'Mandat auf 0,00 € setzen' });
    await expect(dialog).toContainText(
      `Ab dem ${TODAY_SHOWN} besteht kein Versicherungsschutz mehr.`,
    );
    await expect(dialog).toContainText('Alle Positionen und Einzelwerte werden');
    await expect(dialog).toContainText('vom Mitglied zu unterschreiben');
    const year = TODAY.slice(0, 4);
    await expect(dialog).toContainText(
      TODAY.slice(5) < '03-01'
        ? `Für ${year} ist kein Beitrag fällig`
        : `Der Beitrag für ${year} ist trotzdem fällig`,
    );
    await dialog.getByLabel('Gültig ab').fill('2020-01-01');
    await dialog.getByRole('button', { name: 'Auf 0,00 € setzen' }).click();
    await expect(dialog.getByRole('alert')).toContainText('Dieser Tag ist nicht möglich.');
    await dialog.getByRole('button', { name: 'Abbrechen' }).click();
  });

  await test.step('US1: danach gibt es weder Positionen noch eine neue Version', async () => {
    await setToZero(page);
    await expect(bar(page)).toContainText('Version 2 (Reduzierung)');
    await expect(terminations(page)).toContainText(`ab ${TODAY_SHOWN} (Version 2)`);
    await expect(positions(page).getByText('Gerät 1')).toHaveCount(0);
    await expect(
      page.getByRole('button', { name: 'Versicherungsschein aktualisieren' }),
    ).toHaveCount(0);
    await expect(page.getByRole('link', { name: 'Versicherungsnehmer wechseln' })).toHaveCount(0);
    expect(
      await page.evaluate(() =>
        JSON.stringify([Object.entries(sessionStorage), Object.entries(localStorage)]),
      ),
    ).not.toContain('Nullsetzer');
  });

  await test.step('US3: die Rücknahme nennt die Folgen und stellt alles wieder her', async () => {
    await page.getByRole('button', { name: 'Kündigung zurücknehmen' }).click();
    const dialog = page.getByRole('dialog', { name: 'Kündigung zurücknehmen' });
    await expect(dialog).toContainText(
      'Version 2 (0,00 €) wird aufgehoben. Version 1 gilt wieder ab 01.01.2026',
    );
    await dialog.getByLabel('Eingang der Rücknahme').fill(TODAY);
    await dialog.getByRole('button', { name: 'Kündigung zurücknehmen' }).click();
    await expect(dialog).toHaveCount(0);
    await expect(bar(page)).toContainText('Version 1 (Neuaufnahme)');
    await expect(positions(page).getByText('Gerät 1').first()).toBeVisible();
    await expect(positions(page).getByText('Gerät 2').first()).toBeVisible();
    await expect(
      page.getByText(`aufgehoben am ${TODAY_SHOWN} (Rücknahme der Kündigung)`),
    ).toBeVisible();
    await page.goto(`/mandate/${id}/version/2`);
    await expect(page.getByText('Diese Version gilt nicht mehr')).toBeVisible();
  });
});

test('US4: Rücknahme und Kündigung irrtümlich erfasst', async ({ page }) => {
  await loggedInAs(page, 'e2e.144');
  await terminatedMandate(page, 'Irrtum Testhof');
  await setToZero(page);
  await page.getByRole('button', { name: 'Kündigung zurücknehmen' }).click();
  const dialog = page.getByRole('dialog', { name: 'Kündigung zurücknehmen' });
  await dialog.getByLabel('Eingang der Rücknahme').fill(TODAY);
  await dialog.getByRole('button', { name: 'Kündigung zurücknehmen' }).click();
  await expect(positions(page).getByText('Gerät 1').first()).toBeVisible();

  await correct(
    page,
    'Rücknahme irrtümlich erfasst',
    /Version 2 \(0,00 €\) gilt wieder ab/,
    'Rücknahme aufheben',
  );
  await expect(bar(page)).toContainText('Auf 0,00 € gesetzt.');
  await expect(positions(page).getByText('Gerät 1')).toHaveCount(0);

  await correct(
    page,
    'Kündigung irrtümlich erfasst',
    /Version 2 \(0,00 €\) wird aufgehoben\. Version 1 gilt wieder/,
    'Kündigung entfernen',
  );
  await expect(page.getByText('aktiv', { exact: true })).toBeVisible();
  await expect(positions(page).getByText('Gerät 1').first()).toBeVisible();
  await expect(page.getByText(/\(Kündigung irrtümlich erfasst\)/)).toBeVisible();
});

test('Dialog, Mandatsseite und aufgehobene Version sind barrierefrei und passen in jede Breite', async ({
  page,
}) => {
  const breaches = await watchProtection(page);
  await loggedInAs(page, 'e2e.145');
  const id = await terminatedMandate(page, 'Ansicht Nullhof');
  await page.getByRole('button', { name: OPEN }).click();
  await expect(page.getByLabel('Gültig ab')).toBeVisible();
  expect.soft(await appearanceProblems(page, 'Mandat auf 0 setzen')).toEqual([]);
  await page.getByRole('button', { name: 'Abbrechen' }).click();
  await setToZero(page);
  expect.soft(await appearanceProblems(page, 'Mandat auf 0 gesetzt')).toEqual([]);

  await correct(page, 'Kündigung irrtümlich erfasst', /wird aufgehoben/, 'Kündigung entfernen');
  await expect(page.getByText(/aufgehoben am/).first()).toBeVisible();
  expect.soft(await appearanceProblems(page, 'Mandat mit aufgehobener Version')).toEqual([]);
  await page.goto(`/mandate/${id}/version/2`);
  await expect(page.getByText('Diese Version gilt nicht mehr')).toBeVisible();
  expect.soft(await appearanceProblems(page, 'Aufgehobene Version')).toEqual([]);
  expect(breaches).toEqual([]);
});
