/**
 * End-to-end test of 004 US3 "Einschränkung und Löschung nicht aufbewahrungspflichtiger Angaben",
 * acceptance scenarios 1, 3 and 6 (004 tasks.md T054).
 *
 * Uses the archived test mandates of `e2e.78` (LocalRetentionSeeder with
 * `VERA_SEED_RETENTION_OWNERS=e2e.80,e2e.78`). The first run and its approval happen in
 * `us19-freigabe.spec.ts`, which Playwright runs before this file; the run there also reduces the
 * mandate of `e2e.78` ended in J−5 and erases the one ended in J−12. The restriction is switched off
 * as long as the export does not exist (FR-010a), so the reduced mandate stays visible. Scenarios 2,
 * 4 and 5 are checked by `RestrictIT`, `RestrictedMandateIT` and `ReduceIT`.
 */
import { expect, test, type Page } from '@playwright/test';
import { retention } from './support/retention.mjs';
import { loggedInAs } from './support/session';

/** The hint above the values of a reduced mandate (004 contracts/ui.md: Mandate). */
const HINT =
  /Kontaktdaten, Bemerkungen, ‚Mitglied seit‘ und die Aushändigung der Unterlagen wurden nach Ablauf der Aufbewahrungsfrist gelöscht\./;

/**
 * Opens an archived mandate of the logged in trusted person.
 *
 * @param page the page
 * @param policyholder the name in the list
 */
async function openArchived(page: Page, policyholder: string): Promise<void> {
  await page.goto('/mandate');
  await page.getByLabel('Status', { exact: true }).selectOption('Archivierte');
  await page
    .getByRole('row', { name: new RegExp(policyholder) })
    .getByRole('link', { name: new RegExp(policyholder) })
    .click();
  await expect(page.getByRole('heading', { name: /^Mandat \d{5} – / })).toBeVisible();
}

test('US3-1, US3-3, US3-6: Angaben ab X+4 gelöscht, Mandat bleibt ohne Export sichtbar', async ({
  page,
}) => {
  expect(retention()).not.toContain('WAITING_FOR_APPROVAL');
  await loggedInAs(page, 'e2e.78');

  await page.getByLabel('Status', { exact: true }).selectOption('Archivierte');
  await expect(page.getByText('Aufbewahrung Ende vor fünf Jahren')).toBeVisible();
  await expect(page.getByText('Aufbewahrung Ende vor zwölf Jahren')).toHaveCount(0);

  await openArchived(page, 'Aufbewahrung Ende vor fünf Jahren');
  await expect(page.getByText(HINT)).toBeVisible();
  await expect(page.getByText('DE89 3704 0044 0532 0130 00')).toBeVisible();
  for (const label of ['Telefon', 'E-Mail', 'Mitglied seit', 'Bemerkung (intern)']) {
    await expect(page.getByText(label, { exact: true })).toHaveCount(0);
  }
  // „Optierend“ stays with the sums and keeps their netto/brutto marks (018 FR-009).
  const tax = page.getByRole('region', { name: 'Steuer' });
  await expect(tax.getByText('Optierend', { exact: true })).toBeVisible();
  await expect(tax.getByText('Ja', { exact: true })).toBeVisible();
  await expect(
    page.getByRole('region', { name: 'Versicherungssummen in Euro' }).getByText('brutto'),
  ).toBeVisible();

  await openArchived(page, 'Aufbewahrung Ende im Vorjahr');
  await expect(page.getByText(HINT)).toHaveCount(0);
  await expect(page.getByText('Telefon', { exact: true })).toBeVisible();
  await expect(page.getByText('interne Bemerkung')).toBeVisible();
});
