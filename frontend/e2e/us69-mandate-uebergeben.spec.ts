/**
 * End-to-end tests of 049 „Mandate an eine andere Vertrauensperson übergeben“: offer and accept (US1),
 * mandates that are not settled (US2), refuse and withdraw (US3), a locked account (US4) and the notice to
 * the office (US5).
 *
 * Uses the fresh test accounts `e2e.152` (hands over), `e2e.153` (takes over), `e2e.154` (becomes
 * „Geschäftsführer“), `e2e.155` (is locked) and `e2eadmin.37` (administrator). All data is invented.
 */
import { expect, test, type Browser, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { closeVersion, createMandate, loggedInAs, renewOnPage } from './support/session';

/** The own transfers of a trusted person. */
const TRANSFERS = '/mandate/uebergaben';

/** Policyholders of the mandates; the word „Wechselhof“ must not get into address or storage. */
const NAMES = {
  first: 'Wechselhof Eins',
  second: 'Wechselhof Zwei',
  open: 'Wechselhof Offen',
  absent: 'Wechselhof Waise',
} as const;

/** All pages of the test, checked for mandate data at the end. */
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
 * Reads the number of a mandate over the API of its trusted person.
 *
 * @param page the logged in page
 * @param id the mandate
 * @returns the mandate number
 */
async function numberOf(page: Page, id: string): Promise<string> {
  return page.evaluate(async (mandate) => {
    const answer = await fetch(`/api/mandates/${mandate}`);
    return String(((await answer.json()) as { mandateNumber: number }).mandateNumber);
  }, id);
}

/**
 * Chooses the new trusted person and offers what is chosen.
 *
 * @param page the form
 * @param username the account that shall take over
 */
async function offerTo(page: Page, username: string): Promise<void> {
  await page
    .getByLabel('Neue Vertrauensperson')
    .selectOption({ label: `Test ${username}, +49 911 000000` });
  if ((await page.getByLabel('Passwort', { exact: true }).count()) > 0) {
    await renewOnPage(page);
  }
  await page.getByRole('button', { name: 'Übergabe anbieten' }).click();
}

/**
 * Decides an offer and confirms the question.
 *
 * @param page the page „Übergaben“
 * @param decision the label of the button
 */
async function decide(page: Page, decision: string): Promise<void> {
  await page.getByRole('button', { name: new RegExp(`^${decision}`) }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: decision }).click();
}

/**
 * Tells whether address or storage of a page hold the name of a policyholder (FR-022).
 *
 * @param page the page
 * @returns true if they do
 */
function leaks(page: Page): Promise<boolean> {
  return page.evaluate(() =>
    JSON.stringify([
      location.href,
      Object.entries(sessionStorage),
      Object.entries(localStorage),
    ]).includes('Wechselhof'),
  );
}

test('Mandate anbieten, annehmen, ablehnen, zurückziehen und nach Ausfall übergeben', async ({
  browser,
}) => {
  test.setTimeout(300_000);
  const giver = await login(browser, 'e2e.152');
  const receiver = await login(browser, 'e2e.153');
  const manager = await login(browser, 'e2e.154');
  const absent = await login(browser, 'e2e.155');
  const admin = await login(browser, 'e2eadmin.37', 'Freigaben');
  const breaches = await watchProtection(giver);

  const first = await createMandate(giver, NAMES.first);
  const second = await createMandate(giver, NAMES.second);
  const open = await createMandate(giver, NAMES.open);
  await closeVersion(giver, first);
  await closeVersion(giver, second);
  const orphan = await createMandate(absent, NAMES.absent);
  const numbers = [await numberOf(giver, first), await numberOf(giver, second)];
  const openNumber = await numberOf(giver, open);
  const orphanNumber = await numberOf(absent, orphan);

  await test.step('US4: Rolle „Geschäftsführer“ für die Meldung und den Ausfall', async () => {
    await admin.goto('/verwaltung/konten');
    await renewOnPage(admin);
    const row = admin.getByRole('row', { name: /e2e\.154/ });
    await row.getByRole('checkbox', { name: 'Vertrauensperson' }).click();
    await row.getByRole('checkbox', { name: 'Geschäftsführer' }).click();
    await row.getByRole('button', { name: 'Rollen ändern' }).click();
    await admin.getByRole('alertdialog').getByRole('button', { name: 'Rollen speichern' }).click();
    await expect(admin.getByRole('status')).toContainText('Die Rollen von e2e.154');
  });

  await test.step('US1, US2: vom Mandat aus anbieten; das ungeklärte bleibt gesperrt', async () => {
    await giver.goto(`/mandate/${first}`);
    await giver.getByRole('link', { name: 'Mandat übergeben' }).click();
    await expect(giver.getByRole('heading', { name: 'Mandate übergeben' })).toBeVisible();
    await expect(giver).toHaveURL(`${TRANSFERS}/neu`);
    await expect(giver.getByLabel(`Mandat ${numbers[0] ?? ''} übergeben`)).toBeChecked();
    const blocked = giver.getByRole('row', { name: new RegExp(openNumber) });
    await expect(blocked).toContainText('offene Version');
    await expect(blocked.getByRole('checkbox')).toBeDisabled();
    await expect(giver.getByText('1 Mandat kann noch nicht übergeben werden.')).toBeVisible();
    expect.soft(await appearanceProblems(giver, 'Mandate übergeben')).toEqual([]);

    await giver.getByRole('button', { name: 'Alle wählen' }).click();
    await expect(giver.getByText('2 von 2 gewählt')).toBeVisible();
    await giver.getByLabel('Grund').selectOption('Nachfolge');
    await offerTo(giver, 'e2e.153');
    await expect(
      giver.getByText('Die Übergabe ist angeboten. Bis zur Annahme bleiben Sie zuständig.'),
    ).toBeVisible();
    expect.soft(await appearanceProblems(giver, 'Übergaben, angeboten')).toEqual([]);
  });

  await test.step('US1: das Angebot nennt nur Nummern; nach der Annahme wechselt der Zugriff', async () => {
    await receiver.goto(`/mandate/${first}`);
    await expect(receiver.getByRole('alert')).toBeVisible();
    await receiver.goto('/mandate');
    await expect(
      receiver.getByText('Ihnen wird die Übergabe von Mandaten angeboten.'),
    ).toBeVisible();
    await receiver.getByRole('link', { name: 'Übergaben ansehen' }).click();
    const incoming = receiver.getByRole('region', { name: 'An mich' });
    await expect(incoming).toContainText('Test e2e.152');
    await expect(incoming).toContainText(numbers[0] ?? '');
    await expect(incoming).not.toContainText('Wechselhof');
    expect.soft(await appearanceProblems(receiver, 'Übergaben, Angebot')).toEqual([]);

    await decide(receiver, 'Annehmen');
    await expect(receiver.getByText('Sie sind jetzt für 2 Mandate zuständig.')).toBeVisible();
    await receiver.goto(`/mandate/${first}`);
    await expect(
      receiver.getByRole('heading', {
        level: 1,
        name: new RegExp(`Mandat ${numbers[0] ?? ''} .*${NAMES.first}`),
      }),
    ).toBeVisible();

    await giver.goto(`/mandate/${first}`);
    await expect(giver.getByRole('alert')).toBeVisible();
    await expect(giver.getByText(NAMES.first)).toHaveCount(0);
    await giver.goto(TRANSFERS);
    await expect(giver.getByRole('region', { name: 'Tabelle der Übergaben' })).toContainText(
      'angenommen',
    );
    expect.soft(await appearanceProblems(giver, 'Übergaben, abgeschlossen')).toEqual([]);
  });

  await test.step('US3: zurückgeben, ablehnen, neu anbieten und zurückziehen', async () => {
    for (const end of ['Ablehnen', 'Zurückziehen'] as const) {
      await receiver.goto(`/mandate/${second}`);
      await receiver.getByRole('link', { name: 'Mandat übergeben' }).click();
      await receiver.getByLabel('Grund').selectOption('Anderer Grund');
      await offerTo(receiver, 'e2e.152');
      await expect(receiver.getByText(/^Die Übergabe ist angeboten\./)).toBeVisible();
      const decider = end === 'Ablehnen' ? giver : receiver;
      await decider.goto(TRANSFERS);
      await decide(decider, end);
      await expect(
        decider.getByText(
          end === 'Ablehnen' ? 'Die Übergabe ist abgelehnt.' : 'Die Übergabe ist zurückgezogen.',
        ),
      ).toBeVisible();
    }
    await receiver.goto(`/mandate/${second}`);
    await expect(receiver.getByRole('heading', { level: 1 })).toContainText(NAMES.second);
  });

  await test.step('US5: genau eine Meldung mit beiden Nummern', async () => {
    await manager.goto('/geschaeftsstelle');
    const row = manager.getByRole('row', { name: /Übergabe 2 Mandate/ });
    await expect(row).toHaveCount(1);
    await expect(row).toContainText('Test e2e.153');
    await row.getByRole('link', { name: 'Übergabe' }).click();
    await expect(
      manager.getByRole('heading', { level: 1, name: 'Übergabe, 2 Mandate' }),
    ).toBeVisible();
    await expect(manager.getByText(`2 Mandate: ${numbers.join(', ')}`)).toBeVisible();
    await expect(manager.getByLabel('Rückfrage an die Vertrauensperson')).toHaveCount(0);
    expect.soft(await appearanceProblems(manager, 'Meldung Übergabe')).toEqual([]);
    await manager.getByRole('button', { name: 'Als erledigt markieren' }).click();
    await expect(manager.getByText('Die Meldung ist erledigt.')).toBeVisible();
  });

  await test.step('US4: erst nach der Sperre; der Administrator sieht keine Namen', async () => {
    await admin.getByRole('link', { name: 'Übergaben bei Ausfall' }).click();
    await expect(
      admin.getByRole('heading', { name: 'Mandate bei Ausfall übergeben' }),
    ).toBeVisible();
    await expect(admin.getByRole('option', { name: /e2e\.155/ })).toHaveCount(0);

    await admin.goto('/verwaltung/konten');
    const row = admin.getByRole('row', { name: /e2e\.155/ });
    await row.getByRole('button', { name: 'Sperren' }).click();
    await admin.getByLabel('Grund').fill('verstorben');
    await admin.getByRole('button', { name: 'Weiter' }).click();
    await admin.getByRole('alertdialog').getByRole('button', { name: 'Konto sperren' }).click();
    await expect(row).toContainText('gesperrt seit');

    await admin.goto('/verwaltung/uebergaben');
    await admin
      .getByLabel('Gesperrte Vertrauensperson')
      .selectOption({ label: 'Test e2e.155 (1 Mandat)' });
    await expect(admin.getByRole('row', { name: new RegExp(orphanNumber) })).toContainText(
      'offene Version geht mit über',
    );
    await expect(admin.getByText('Wechselhof')).toHaveCount(0);
    expect.soft(await appearanceProblems(admin, 'Übergaben bei Ausfall, Verwaltung')).toEqual([]);
  });

  await test.step('US4: der Geschäftsführer bietet an, die neue Person nimmt an', async () => {
    await manager.getByRole('link', { name: 'Übergaben bei Ausfall' }).click();
    await manager
      .getByLabel('Gesperrte Vertrauensperson')
      .selectOption({ label: 'Test e2e.155 (1 Mandat)' });
    await expect(manager.getByRole('row', { name: new RegExp(orphanNumber) })).toContainText(
      NAMES.absent,
    );
    expect.soft(await appearanceProblems(manager, 'Übergaben bei Ausfall')).toEqual([]);
    await manager.getByRole('button', { name: 'Alle wählen' }).click();
    await offerTo(manager, 'e2e.153');
    await expect(manager.getByText(/^Die Übergabe ist angeboten\. Sie wirkt/)).toBeVisible();
    await expect(manager.getByRole('region', { name: 'Tabelle der Übergaben' })).toContainText(
      'offen',
    );

    await receiver.goto(TRANSFERS);
    await expect(receiver.getByText(/weil das Konto gesperrt ist/)).toBeVisible();
    await decide(receiver, 'Annehmen');
    await expect(receiver.getByText('Sie sind jetzt für 1 Mandat zuständig.')).toBeVisible();
    await receiver.goto(`/mandate/${orphan}`);
    await expect(receiver.getByRole('heading', { level: 1 })).toContainText(NAMES.absent);
  });

  expect(await Promise.all(pages.map(leaks))).toEqual(pages.map(() => false));
  expect(breaches).toEqual([]);
});
