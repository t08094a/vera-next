/**
 * End-to-end tests of 038 „Häufige Fragen“: a trusted person reads the questions with the keyboard
 * (US1), an administrator changes them and the trusted person sees the change (US2), and both pages
 * keep to the appearance from 320 pixels on.
 *
 * Uses the fresh test accounts `e2e.131` and `e2eadmin.28`. All texts are invented. The added
 * question is removed at the end, so that other tests see the questions VERA comes with.
 */
import { expect, test, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { loggedInAs, personPage, renewOnPage } from './support/session';

/** The added question. */
const QUESTION = 'Wer hilft mir bei einer Erfindung?';

/** Its answer: two paragraphs and markup that must stay text. */
const ANSWER = 'Die <b>Geschäftsstelle</b>.\n\nRufen Sie dort an.';

/** The first question VERA comes with. */
const FIRST = 'Was heißt „optierend“, was „pauschalierend“?';

/**
 * A folded question.
 *
 * @param page the page
 * @param text part of its heading
 * @returns the element with heading and content
 */
function question(page: Page, text: string): ReturnType<Page['locator']> {
  return page.locator('details').filter({ has: page.locator('summary', { hasText: text }) });
}

/**
 * Saves the questions and waits for the confirmation.
 *
 * @param page the administration page
 */
async function save(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Fragen speichern' }).click();
  await expect(page.getByRole('status')).toContainText('Die häufigen Fragen wurden gespeichert.');
}

test('US1 und US2: Fragen lesen, ändern und die Änderung sehen', async ({ page, browser }) => {
  test.setTimeout(180_000);
  const person = await personPage(browser, 'e2e.131');
  const personBreaches = await watchProtection(person);
  const breaches = await watchProtection(page);

  await test.step('US1: mitgelieferte Fragen nach Themen, mit der Tastatur aufgeklappt', async () => {
    await person.getByRole('link', { name: 'Häufige Fragen' }).click();
    await expect(person).toHaveURL(/\/haeufige-fragen$/);
    await expect(person.getByRole('heading', { level: 2 })).toHaveText([
      'Umsatzsteuer',
      'Versicherungsumfang',
      'Erntewerte und Referenzwerte',
      'Versicherungsschein und Versionen',
      'Sitzung und Entwürfe',
    ]);
    await expect(person.locator('details[open]')).toHaveCount(0);
    const first = question(person, FIRST);
    await first.locator('summary').focus();
    await person.keyboard.press('Enter');
    await expect(first.getByText(/^Optierend heißt/)).toBeVisible();
    expect.soft(await appearanceProblems(person, 'Häufige Fragen aufgeklappt')).toEqual([]);
  });

  await test.step('US2: abgewiesen, ergänzt, verschoben und gespeichert', async () => {
    await loggedInAs(page, 'e2eadmin.28', 'Freigaben');
    await page.goto('/verwaltung/haeufige-fragen');
    await expect(page.getByRole('heading', { level: 1, name: 'Häufige Fragen' })).toBeVisible();
    await renewOnPage(page);
    await page.getByRole('button', { name: 'Frage hinzufügen' }).click();
    const added = page.locator('details[open]');
    await expect(added.getByLabel('Thema')).toBeFocused();
    await added.getByLabel('Thema').fill('Umsatzsteuer');
    await added.getByLabel('Frage', { exact: true }).fill(QUESTION);
    await page.getByRole('button', { name: 'Fragen speichern' }).click();
    await expect(added.getByText('Bitte ausfüllen.')).toBeVisible();
    expect.soft(await appearanceProblems(page, 'Häufige Fragen abgewiesen')).toEqual([]);

    await added.getByLabel('Antwort').fill(ANSWER);
    await page.getByRole('button', { name: 'Frage 18 nach oben' }).click();
    await expect(page.locator('details').nth(16)).toContainText(QUESTION);
    await save(page);
    await expect(page.getByText(/Zuletzt geändert am .* von e2eadmin\.28\./)).toBeVisible();
    await page.goto('/verwaltung/organisation');
    await expect(page.getByText(/Wer hilft mir bei einer Erfindung/).first()).toBeVisible();
  });

  await test.step('US2: die Vertrauensperson sieht die Antwort als Text', async () => {
    await person.reload();
    const added = question(person, QUESTION);
    await added.locator('summary').click();
    await expect(added.locator('p')).toHaveText(ANSWER);
    await expect(added.locator('b')).toHaveCount(0);
  });

  // Back to the questions VERA comes with, so that other tests see them.
  await page.goto('/verwaltung/haeufige-fragen');
  await question(page, QUESTION).locator('summary').click();
  await question(page, QUESTION)
    .getByRole('button', { name: /entfernen$/ })
    .click();
  await save(page);
  await person.reload();
  await expect(person.locator('details')).toHaveCount(17);
  await expect(question(person, QUESTION)).toHaveCount(0);
  expect([...personBreaches, ...breaches]).toEqual([]);
  await person.context().close();
});
