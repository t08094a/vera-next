/**
 * End-to-end tests of 050 „Fragen an die Geschäftsstelle“: ask and read the answer (US1), write back and
 * forth and close (US2), refer to a mandate (US3).
 *
 * Uses the fresh test accounts `e2e.156` (asks), `e2e.157` (becomes „Geschäftsführer“) and `e2eadmin.38`
 * (administrator). All data is invented.
 */
import { expect, test, type Browser, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { closeVersion, createMandate, loggedInAs, renewOnPage } from './support/session';

/** Policyholder of the mandate; the word „Fragenhof“ must never reach the office. */
const POLICYHOLDER = 'Fragenhof Eins';

/** Word in every subject and text; it must not get into address or storage. */
const MARKER = 'Hagelfrage';

/** All pages of the test, checked for texts at the end. */
const pages: Page[] = [];

/**
 * Logs in a seeded account in its own browser context.
 *
 * @param browser the browser
 * @param username the account
 * @param home heading of its start page
 * @returns the page
 */
async function login(browser: Browser, username: string, home?: string): Promise<Page> {
  const page = await (await browser.newContext()).newPage();
  await loggedInAs(page, username, home);
  pages.push(page);
  return page;
}

/**
 * Tells whether address or storage of a page hold a text of a question (050 SC-006).
 *
 * @param page the page
 * @returns true if they do
 */
function leaks(page: Page): Promise<boolean> {
  return page.evaluate(
    (marker) =>
      JSON.stringify([
        location.href,
        history.state,
        Object.entries(sessionStorage),
        Object.entries(localStorage),
      ]).includes(marker),
    MARKER,
  );
}

/**
 * Writes below a question.
 *
 * @param page the page of the question
 * @param label the field
 * @param text the text
 * @param button the button
 */
async function write(page: Page, label: string, text: string, button: string): Promise<void> {
  await page.getByLabel(label, { exact: true }).fill(text);
  await page.getByRole('button', { name: button }).click();
}

test('Fragen stellen, beantworten, nachfragen und abschließen', async ({ browser }) => {
  test.setTimeout(240_000);
  const asker = await login(browser, 'e2e.156');
  const manager = await login(browser, 'e2e.157');
  const admin = await login(browser, 'e2eadmin.38', 'Freigaben');
  const breaches = await watchProtection(asker);
  const mandate = await createMandate(asker, POLICYHOLDER);

  await test.step('Rolle „Geschäftsführer“ für die Antworten', async () => {
    await admin.goto('/verwaltung/konten');
    await renewOnPage(admin);
    const row = admin.getByRole('row', { name: /e2e\.157/ });
    await row.getByRole('checkbox', { name: 'Vertrauensperson' }).click();
    await row.getByRole('checkbox', { name: 'Geschäftsführer' }).click();
    await row.getByRole('button', { name: 'Rollen ändern' }).click();
    await admin.getByRole('alertdialog').getByRole('button', { name: 'Rollen speichern' }).click();
    await expect(admin.getByRole('status')).toContainText('Die Rollen von e2e.157');
  });

  await test.step('US1: von den häufigen Fragen aus eine Frage stellen', async () => {
    await asker.goto('/haeufige-fragen');
    await asker
      .getByRole('link', { name: 'Stellen Sie eine Frage an die Geschäftsstelle' })
      .click();
    await asker.getByLabel('Betreff').fill(`${MARKER} ohne Mandat`);
    await write(asker, 'Frage', `${MARKER}: Welche Frist gilt?`, 'Frage senden');
    await expect(
      asker.getByText('Ihre Frage ist bei der Geschäftsstelle eingegangen.'),
    ).toBeVisible();
    await expect(asker.getByText('wartet auf Antwort')).toBeVisible();
    expect.soft(await appearanceProblems(asker, 'Eigene Frage')).toEqual([]);
  });

  await test.step('US3: ein nie abgeschlossenes Mandat abweisen, danach annehmen', async () => {
    await asker.goto('/fragen/neu');
    await asker.getByLabel('Betreff').fill(`${MARKER} mit Mandat`);
    await asker.getByLabel('Die Frage betrifft ein Mandat').check();
    await asker.getByLabel('Nummer oder Name').fill('Fragenhof');
    await asker.getByLabel('Nummer oder Name').press('Enter');
    await expect(asker.getByRole('option', { name: /Fragenhof Eins/ })).toHaveCount(1);
    await asker.getByLabel('Mandat', { exact: true }).selectOption({ index: 1 });
    await write(asker, 'Frage', `${MARKER}: Ist das versichert?`, 'Frage senden');
    await expect(
      asker.getByText(/^Zu diesem Mandat können Sie keine Frage stellen\./),
    ).toBeVisible();
    expect.soft(await appearanceProblems(asker, 'Frage stellen, abgewiesen')).toEqual([]);

    await closeVersion(asker, mandate);
    await asker.getByRole('button', { name: 'Frage senden' }).click();
    await expect(
      asker.getByText('Ihre Frage ist bei der Geschäftsstelle eingegangen.'),
    ).toBeVisible();
  });

  await test.step('US1: die Geschäftsstelle sieht beide Fragen und nur die Mandatsnummer', async () => {
    await manager.goto('/geschaeftsstelle');
    const item = manager.getByRole('link', { name: /^Fragen \(\d+\)$/ });
    await item.click();
    await expect(manager.getByRole('heading', { level: 1, name: 'Fragen' })).toBeVisible();
    await expect(item).toHaveAttribute('aria-current', 'page');
    await expect(manager.getByRole('link', { name: /^Meldungen/ })).not.toHaveAttribute(
      'aria-current',
    );
    const own = manager.getByRole('row', { name: /Test e2e\.156/ });
    await expect(own).toHaveCount(2);
    expect.soft(await appearanceProblems(manager, 'Fragen der Geschäftsstelle')).toEqual([]);

    await manager.getByRole('link', { name: `${MARKER} mit Mandat` }).click();
    await expect(manager.getByText(`${MARKER}: Ist das versichert?`)).toBeVisible();
    await expect(manager.getByText('+49 911 000000')).toBeVisible();
    await expect(manager.getByText('Fragenhof')).toHaveCount(0);
    await expect(manager.getByRole('button', { name: 'Frage abschließen' })).toHaveCount(0);

    const before = Number(/\d+/.exec((await item.textContent()) ?? '')?.[0]);
    await write(manager, 'Antwort', `${MARKER}: Ja, bei Hagel.`, 'Antwort senden');
    await expect(manager.getByText('Die Antwort ist gesendet.')).toBeVisible();
    await expect(
      manager.getByRole('link', {
        name: before === 1 ? 'Fragen' : `Fragen (${String(before - 1)})`,
        exact: true,
      }),
    ).toBeVisible();
    expect.soft(await appearanceProblems(manager, 'Frage, beantwortet')).toEqual([]);
  });

  await test.step('US1: Hinweis über der Mandatsliste, danach ist die Antwort gelesen', async () => {
    await asker.goto('/mandate');
    await expect(
      asker.getByText('Die Geschäftsstelle hat Ihre Frage beantwortet oder abgeschlossen.'),
    ).toBeVisible();
    await asker.getByRole('link', { name: 'Fragen ansehen' }).click();
    const row = asker.getByRole('row', { name: new RegExp(`${MARKER} mit Mandat neu`) });
    await expect(row).toContainText('beantwortet');
    expect.soft(await appearanceProblems(asker, 'Meine Fragen')).toEqual([]);
    await row.getByRole('link').click();
    await expect(asker.getByText(`${MARKER}: Ja, bei Hagel.`)).toBeVisible();
    await expect(asker.getByText('e2e.157')).toHaveCount(0);
    await asker.goto('/mandate');
    await expect(asker.getByRole('link', { name: 'Fragen an die Geschäftsstelle' })).toBeVisible();
    await expect(asker.getByRole('link', { name: 'Fragen ansehen' })).toHaveCount(0);
  });

  await test.step('US2: nachfragen; ein veraltetes Fenster zeigt erst den neuen Beitrag', async () => {
    await asker.goto('/fragen');
    await asker.getByRole('link', { name: `${MARKER} mit Mandat` }).click();
    await write(asker, 'Ihre Nachricht', `${MARKER}: Und bei Sturm?`, 'Nachricht senden');
    await expect(asker.getByText('Ihre Nachricht ist gesendet.')).toBeVisible();

    await write(manager, 'Antwort', `${MARKER}: Noch ein Hinweis.`, 'Antwort senden');
    await expect(
      manager.getByText('Inzwischen gibt es einen neuen Beitrag. Bitte lesen Sie ihn zuerst.'),
    ).toBeVisible();
    await expect(manager.getByText(`${MARKER}: Und bei Sturm?`)).toBeVisible();
    await expect(manager.getByLabel('Antwort', { exact: true })).toHaveValue(
      `${MARKER}: Noch ein Hinweis.`,
    );
    await manager.getByRole('button', { name: 'Antwort senden' }).click();
    await expect(manager.getByText('Die Antwort ist gesendet.')).toBeVisible();
  });

  await test.step('US2: abschließen; danach schreibt niemand mehr', async () => {
    await asker.reload();
    await expect(asker.getByText(`${MARKER}: Noch ein Hinweis.`)).toBeVisible();
    await asker.getByRole('button', { name: 'Frage abschließen' }).click();
    expect.soft(await appearanceProblems(asker, 'Frage abschließen')).toEqual([]);
    await asker.getByRole('alertdialog').getByRole('button', { name: 'Frage abschließen' }).click();
    await expect(asker.getByText('Die Frage ist abgeschlossen.')).toBeVisible();
    await expect(asker.getByLabel('Ihre Nachricht')).toHaveCount(0);

    await manager.reload();
    await expect(manager.getByText('abgeschlossen', { exact: true })).toBeVisible();
    await expect(manager.getByLabel('Antwort', { exact: true })).toHaveCount(0);
    await manager.goto('/geschaeftsstelle/fragen');
    await manager.getByLabel('Stand').selectOption('Abgeschlossen');
    await expect(manager.getByRole('link', { name: `${MARKER} mit Mandat` })).toBeVisible();
  });

  await test.step('Andere Personen und Rollen sehen die Frage nicht', async () => {
    await admin.goto('/geschaeftsstelle/fragen');
    await expect(admin.getByRole('heading', { name: 'Freigaben' })).toBeVisible();
    await asker.goto('/fragen/AAAAAAAAAAAAAAAAAAAAAA');
    await expect(asker.getByRole('alert')).toHaveText('Diese Frage gibt es nicht.');
  });

  expect(await Promise.all(pages.map(leaks))).toEqual(pages.map(() => false));
  expect(breaches).toEqual([]);
});
