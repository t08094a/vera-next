/**
 * End-to-end tests of US4 "Mandat bearbeiten", acceptance scenarios 1 to 6 (tasks.md T079).
 *
 * Uses the fresh test accounts `e2e.29` to `e2e.34`. That changes are logged with user, time,
 * fields and old and new values (scenario 1) is checked by `UpdateMandateIT.updatesAndLogs`,
 * because the log is not visible in the interface.
 */
import { expect, test, type Page } from '@playwright/test';
import { createMandate, personPage } from './support/session';

/**
 * Finds a field of the mandate form by its label without the required marker.
 *
 * @param page the page
 * @param label the label
 * @returns the field
 */
function field(page: Page, label: string): ReturnType<Page['getByLabel']> {
  return page.getByLabel(new RegExp(`^(\\d[a-c]?[.)] )?${label}( \\(Einzelwert\\))?( \\*)?$`));
}

/**
 * Opens the edit page of a mandate.
 *
 * @param page the page
 * @param id the mandate
 */
async function edit(page: Page, id: string): Promise<void> {
  await page.goto(`/mandate/${id}`);
  await page.getByRole('link', { name: 'Bearbeiten' }).click();
  await expect(page.getByRole('heading', { name: /bearbeiten$/ })).toBeVisible();
}

/**
 * Saves the form.
 *
 * @param page the page
 */
async function save(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Änderungen speichern' }).click();
}

test('1: gültige Änderungen werden übernommen', async ({ browser }) => {
  const page = await personPage(browser, 'e2e.29');
  const id = await createMandate(page, 'Anna Alt');
  await edit(page, id);

  await field(page, 'Nachname').fill('Anna Neu');
  await field(page, 'Ort').fill('Augsburg');
  await save(page);

  await expect(page).toHaveURL(new RegExp(`/mandate/${id}$`));
  await expect(page.getByText('Anna Neu').first()).toBeVisible();
  await expect(page.getByText('80331 Augsburg')).toBeVisible();
});

test('2: geleertes Pflichtfeld weist die ganze Änderung ab', async ({ browser }) => {
  const page = await personPage(browser, 'e2e.30');
  const id = await createMandate(page, 'Berta Bestand');
  await edit(page, id);

  await field(page, 'Ort').fill('Augsburg');
  await field(page, 'Nachname').fill('');
  await save(page);

  await expect(field(page, 'Nachname')).toHaveAttribute('aria-invalid', 'true');
  await page.goto(`/mandate/${id}`);
  await expect(page.getByText('Berta Bestand').first()).toBeVisible();
  await expect(page.getByText('80331 München')).toBeVisible();
});

test('3: Speichern im zweiten Fenster auf veraltetem Stand wird abgewiesen', async ({
  browser,
}) => {
  const first = await personPage(browser, 'e2e.31');
  const id = await createMandate(first, 'Clara Zwei');
  const second = await first.context().newPage();
  await edit(first, id);
  await edit(second, id);

  await field(first, 'Ort').fill('Augsburg');
  await save(first);
  await expect(first).toHaveURL(new RegExp(`/mandate/${id}$`));
  await field(second, 'Ort').fill('Regensburg');
  await save(second);

  await expect(second.getByText(/inzwischen geändert/)).toBeVisible();
  await second.getByRole('button', { name: 'Aktuellen Stand laden' }).click();
  await expect(field(second, 'Ort')).toHaveValue('Augsburg');
});

test('4: Änderung eines fremden Mandats ändert nichts, Antwort wie nicht vorhanden', async ({
  browser,
}) => {
  const owner = await personPage(browser, 'e2e.32');
  const foreignId = await createMandate(owner, 'Dora Fremd');
  const other = await personPage(browser, 'e2e.33');

  const answers = await other.evaluate(
    async (ids) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
      const results: string[] = [];
      for (const id of ids) {
        const response = await fetch(`/api/mandates/${id}`, {
          method: 'PUT',
          headers: {
            'Content-Type': 'application/json',
            'X-XSRF-TOKEN': decodeURIComponent(token),
          },
          body: JSON.stringify({ version: 0, content: {} }),
        });
        const body = (await response.json()) as { code: string };
        results.push(`${String(response.status)} ${body.code}`);
      }
      return results;
    },
    [foreignId, 'AAAAAAAAAAAAAAAAAAAAAA'],
  );

  expect(answers).toEqual(['404 NOT_FOUND', '404 NOT_FOUND']);
  await owner.goto(`/mandate/${foreignId}`);
  await expect(owner.getByText('Dora Fremd').first()).toBeVisible();
});

test('5 und 6: Gesamtsummen neu und alt nach der Regel', async ({ browser }) => {
  const page = await personPage(browser, 'e2e.34');
  const id = await createMandate(page, 'Emil Summe', '99200');
  await page.goto(`/mandate/${id}`);
  await expect(
    page.getByRole('region', { name: 'Versicherungssummen in Euro' }).getByText('100.000,00'),
  ).toBeVisible();

  // 99.200 € precaution + 800 € fire brigade costs; the sums 1 to 4 follow positions (017)
  await edit(page, id);
  await field(page, 'Feuerwehrkosten').fill('5.800,00');
  await save(page);
  await expect(page).toHaveURL(new RegExp(`/mandate/${id}$`));
  await expect(
    page.getByRole('region', { name: 'Versicherungssummen in Euro' }).getByText('105.000,00'),
  ).toBeVisible();
  await expect(
    page.getByRole('region', { name: 'Versicherungssummen in Euro' }).getByText('100.000,00'),
  ).toBeVisible();

  await edit(page, id);
  await field(page, 'Vorsorgeversicherung').fill('94.200');
  await field(page, 'Feuerwehrkosten').fill('10.800');
  await save(page);
  await expect(page).toHaveURL(new RegExp(`/mandate/${id}$`));
  await expect(
    page.getByRole('region', { name: 'Versicherungssummen in Euro' }).getByText('105.000,00'),
  ).toBeVisible();
  await expect(
    page.getByRole('region', { name: 'Versicherungssummen in Euro' }).getByText('100.000,00'),
  ).toBeVisible();
});
