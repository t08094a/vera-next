/**
 * End-to-end tests of 036 „Druck- und PDF-Profile“ (quickstart.md). `e2e.127` prints, saves and
 * maintains profiles; `e2e.128` checks foreign documents and profiles. The tests build on each other,
 * because each account can be set up only once. All data is invented.
 */
import { expect, test, type Browser, type Locator, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { addPositions } from './support/mandates';
import { confirmOutput, outputDialog } from './support/output';
import { pageSizes, press, preview, printedBy, savedFile, sheet } from './support/preview';
import { closeVersion, createMandate, loggedInAs } from './support/session';

/** Enough positions for contents of several pages. */
const POSITIONS = 60;

/** Name of the own profile for printing. */
const OFFICE = 'Für das Büro';

/** A logged in person with a closed version. */
interface Person {
  /** The page. */
  readonly page: Page;
  /** The mandate with a closed version. */
  readonly mandate: string;
  /** Breaches of the content security policy and requests to other servers. */
  readonly breaches: readonly string[];
}

/**
 * Logs in and closes a version.
 *
 * @param browser the browser
 * @param username the seeded account
 * @param positions number of positions of the mandate
 * @returns the person
 */
async function personWithDocument(
  browser: Browser,
  username: string,
  positions: number,
): Promise<Person> {
  const page = await (await browser.newContext()).newPage();
  const breaches = await watchProtection(page);
  await loggedInAs(page, username);
  const mandate = await createMandate(page, `Hof ${username}`);
  await addPositions(page, mandate, positions);
  await closeVersion(page, mandate);
  return { page, mandate, breaches };
}

/**
 * The version bar of the mandate page.
 *
 * @param page the page
 * @returns the section
 */
function versionBar(page: Page): Locator {
  return page.getByRole('region', { name: 'Version des Versicherungsscheins' });
}

/**
 * Opens the choice of a profile from the version bar.
 *
 * @param person the person
 * @param button „Drucken …“ or the button for the download
 */
async function choose(person: Person, button: string): Promise<void> {
  await person.page.goto(`/mandate/${person.mandate}`);
  await versionBar(person.page).getByRole('button', { name: button }).click();
  await expect(outputDialog(person.page).getByRole('combobox')).toBeVisible();
}

/**
 * Counts the pages of a file as the preview shows it.
 *
 * @param person the person
 * @param file the PDF
 * @returns the number of pages
 */
async function pagesOf(person: Person, file: Buffer): Promise<number> {
  const { page, mandate } = person;
  const document = `**/api/mandates/${mandate}/versions/1/document`;
  await page.route(document, (route) =>
    route.fulfill({ contentType: 'application/pdf', body: file }),
  );
  await page.goto(`/mandate/${mandate}`);
  await versionBar(page).getByRole('button', { name: 'Versicherungsschein ansehen' }).click();
  await expect(sheet(page, 1)).toBeVisible();
  // A single page has no field for the page, so the name of the page tells the number.
  const first = preview(page).getByRole('group', { name: /^Seite 1 von / });
  const count = Number((await first.getAttribute('aria-label'))?.replace('Seite 1 von ', ''));
  await press(page, 'Schließen');
  await page.unroute(document);
  return count;
}

/**
 * The section of the settings.
 *
 * @param page the page
 * @returns the section
 */
function section(page: Page): Locator {
  return page.getByRole('region', { name: 'Druck- und PDF-Profile' });
}

/**
 * The entry of a profile in the settings.
 *
 * @param page the page
 * @param name its name
 * @returns the entry
 */
function entry(page: Page, name: string): Locator {
  return section(page)
    .getByRole('listitem')
    .filter({ has: page.locator('strong', { hasText: new RegExp(`^${name}$`) }) });
}

/**
 * The status of a request in the session of a person.
 *
 * @param page the page
 * @param path the path
 * @returns the status with the code of the problem
 */
function answerOf(page: Page, path: string): Promise<string> {
  return page.evaluate(async (target) => {
    const answer = await fetch(target);
    const type = answer.headers.get('Content-Type') ?? '';
    const body = type.includes('json') ? ((await answer.json()) as { code?: string }) : {};
    return `${String(answer.status)} ${body.code ?? ''}`.trim();
  }, path);
}

test.describe.configure({ mode: 'serial' });

test.describe('036: Druck- und PDF-Profile', () => {
  /** Prints, saves and maintains profiles. */
  let owner: Person;
  /** Has a mandate of their own. */
  let other: Person;
  /** Number of pages of the stored certificate: one page and the contents. */
  let stored: number;

  test.beforeAll(async ({ browser }) => {
    test.setTimeout(120_000);
    owner = await personWithDocument(browser, 'e2e.127', POSITIONS);
    other = await personWithDocument(browser, 'e2e.128', 1);
    const answer = await owner.page.request.get(
      `/api/mandates/${owner.mandate}/versions/1/document`,
    );
    stored = await pagesOf(owner, await answer.body());
    expect(stored).toBeGreaterThan(2);
  });

  test.afterAll(async () => {
    await owner.page.context().close();
    await other.page.context().close();
  });

  test('US1: Druck nach Favorit und nach einmaliger Wahl (SC-001)', async () => {
    test.setTimeout(120_000);
    const { page } = owner;
    await choose(owner, 'Drucken …');
    const dialog = outputDialog(page);
    await expect(dialog).toContainText('Version 1');
    await expect(
      dialog
        .getByRole('combobox', { name: 'Druckprofil oder Dokument' })
        .locator('optgroup')
        .first()
        .locator('option'),
    ).toHaveText(['Gesamtausdruck (Favorit)', 'Einzeldruck', 'Mandant und Vertrauensperson']);
    await expect(dialog.getByText('3× Versicherungsschein, 2× Inhalt')).toBeVisible();
    expect(await appearanceProblems(page, 'Versicherungsschein drucken')).toEqual([]);

    const complete = await printedBy(page, () => confirmOutput(page));
    expect(pageSizes(complete)).toHaveLength(3 + 2 * (stored - 1));
    await expect(dialog).toHaveCount(0);
    await expect(versionBar(page).getByRole('button', { name: 'Drucken …' })).toBeFocused();

    await choose(owner, 'Drucken …');
    const single = await printedBy(page, () => confirmOutput(page, 'Einzeldruck'));
    expect(pageSizes(single)).toHaveLength(stored);

    await choose(owner, 'Drucken …');
    await expect(dialog.getByRole('combobox')).toHaveValue('complete');
    await page.keyboard.press('Escape');
    await expect(dialog).toHaveCount(0);
  });

  test('US2: PDF nach Standard gleicht der gespeicherten Datei (FR-012)', async () => {
    const { page, mandate } = owner;
    await choose(owner, 'Dokument herunterladen (PDF)');
    await expect(
      outputDialog(page).getByRole('combobox', { name: 'PDF-Profil oder Dokument' }),
    ).toHaveValue('certificate-and-contents');
    expect(await appearanceProblems(page, 'Versicherungsschein als PDF')).toEqual([]);
    const saved = await savedFile(page, () => confirmOutput(page));
    const original = await page.request.get(`/api/mandates/${mandate}/versions/1/document`);

    expect(saved.name).toMatch(/^Versicherungsschein-\d{5}-V1\.pdf$/);
    expect(saved.content.equals(await original.body())).toBe(true);
  });

  test('US3: eigenes Druckprofil mit Leerseiten nur mit der Tastatur anlegen (SC-006)', async () => {
    const { page } = owner;
    await page.goto('/einstellungen');
    await expect(entry(page, 'Gesamtausdruck').getByText('Favorit', { exact: true })).toBeVisible();
    expect(await appearanceProblems(page, 'Einstellungen mit Profilen')).toEqual([]);

    await section(page).getByRole('button', { name: 'Neues Druckprofil' }).focus();
    await page.keyboard.press('Enter');
    const form = page.getByRole('dialog', { name: 'Neues Druckprofil' });
    await page.keyboard.press('Tab');
    await expect(form.getByLabel('Name')).toBeFocused();
    await page.keyboard.type(OFFICE);
    await form.getByRole('combobox', { name: 'Anzahl 1' }).focus();
    await page.keyboard.type('2');
    await form.getByRole('button', { name: 'Dokument hinzufügen' }).focus();
    await page.keyboard.press('Enter');
    await form.getByRole('combobox', { name: 'Dokument 2' }).focus();
    await page.keyboard.type('Inhalt');
    await form.getByLabel('Leerseiten einfügen').focus();
    await page.keyboard.press('Space');
    expect(await appearanceProblems(page, 'Neues Druckprofil')).toEqual([]);
    await form.getByLabel('Name').focus();
    await page.keyboard.press('Enter');

    await expect(section(page).getByRole('status')).toHaveText('Das Profil ist gespeichert.');
    await expect(entry(page, OFFICE)).toContainText(
      '2× Versicherungsschein, 1× Inhalt, mit Leerseiten für beidseitigen Druck',
    );
    await section(page)
      .getByRole('button', { name: `Als Favorit, ${OFFICE}` })
      .click();
    await expect(entry(page, OFFICE).getByText('Favorit', { exact: true })).toBeVisible();
    await page.reload();
    await expect(entry(page, OFFICE).getByText('Favorit', { exact: true })).toBeVisible();
  });

  test('US4: Leerseiten im Ausdruck, jedes Dokument beginnt vorne (FR-011, FR-022)', async () => {
    const { page } = owner;
    await choose(owner, 'Drucken …');
    const dialog = outputDialog(page);
    await expect(dialog.getByRole('combobox').locator('option:checked')).toHaveText(
      `${OFFICE} (Favorit)`,
    );
    await expect(
      dialog.getByText('Bitte im Druckdialog den beidseitigen Druck wählen.'),
    ).toBeVisible();

    const printed = await printedBy(page, () => confirmOutput(page));

    // Certificate, blank, certificate, blank, then the contents.
    expect(pageSizes(printed)).toHaveLength(4 + stored - 1);
  });

  test('US3: eigenes PDF-Profil als Standard, danach gelöscht (FR-004, FR-005)', async () => {
    const { page } = owner;
    await page.goto('/einstellungen');
    await section(page).getByRole('button', { name: 'Neues PDF-Profil' }).click();
    const form = page.getByRole('dialog', { name: 'Neues PDF-Profil' });
    await form.getByLabel('Name').fill('Nur Schein');
    await form.getByRole('button', { name: 'Speichern' }).click();
    await section(page).getByRole('button', { name: 'Als Standard, Nur Schein' }).click();
    await expect(entry(page, 'Nur Schein').getByText('Standard', { exact: true })).toBeVisible();

    await choose(owner, 'Dokument herunterladen (PDF)');
    const saved = await savedFile(page, () => confirmOutput(page));
    expect(await pagesOf(owner, saved.content)).toBe(1);

    // Deleted in another window while the choice is open: nothing is saved, the choice is new.
    await choose(owner, 'Dokument herunterladen (PDF)');
    const second = await page.context().newPage();
    await second.goto('/einstellungen');
    await section(second).getByRole('button', { name: 'Löschen, Nur Schein' }).click();
    const question = second.getByRole('alertdialog', { name: 'Profil löschen' });
    await expect(question).toContainText(
      'Danach ist „Versicherungsschein und Inhalt“ der Standard.',
    );
    await question.getByRole('button', { name: 'Profil löschen' }).click();
    await expect(section(second).getByRole('status')).toHaveText('Das Profil ist gelöscht.');
    await second.close();
    await confirmOutput(page);
    await expect(outputDialog(page).getByRole('alert')).toHaveText(
      'Dieses Profil gibt es nicht mehr. Bitte ein anderes wählen.',
    );
    await expect(outputDialog(page).getByRole('combobox')).toHaveValue('certificate-and-contents');
    expect(owner.breaches).toEqual([]);
  });

  test('fremde Mandate und fremde Profile bleiben verschlossen (FR-030)', async () => {
    const { page } = other;
    const own = await owner.page.evaluate(async () => {
      const answer = await fetch('/api/trusted-person/output-profiles');
      const { print } = (await answer.json()) as { print: { favouriteId: string } };
      return print.favouriteId;
    });
    const [foreign, guessed, mine] = [owner.mandate, 'A'.repeat(22), other.mandate].map(
      (id) => `/api/mandates/${id}/versions/1/output?kind=PRINT&profile=`,
    ) as [string, string, string];

    expect(await answerOf(page, `${foreign}complete`)).toBe('404 NOT_FOUND');
    expect(await answerOf(page, `${guessed}complete`)).toBe('404 NOT_FOUND');
    expect(await answerOf(page, `${mine}${own}`)).toBe('409 PROFILE_NOT_AVAILABLE');
    expect(await answerOf(page, `${mine}complete`)).toBe('200');
    expect(other.breaches).toEqual([]);
  });
});
