/**
 * End-to-end test of 004 US1 "Fristgerechte Löschung", acceptance scenario 7 (004 tasks.md T030):
 * the first run waits for an approval, the administrator approves after a renewed login, and the
 * next run erases.
 *
 * Needs a fresh stack with `VERA_SEED_RETENTION_OWNERS=e2e.80,e2e.78` (LocalRetentionSeeder: for
 * each, mandates ended in J−12, J−5 and J−1 and an erroneous mandate deleted in J−5). The run here
 * also executes the due rules for `e2e.78`, whose result `us20-reduzierte-angaben.spec.ts` checks. The run is started as a
 * process of its own (support/retention.mjs). Uses the seeded administrator `e2eadmin.12`.
 * The other scenarios are checked by `RetentionRunIT`, `EraseIT` and `RetentionAdministrationIT`.
 */
import { expect, test } from '@playwright/test';
import { retention } from './support/retention.mjs';
import { loggedInAs, personPage, renewOnPage } from './support/session';

/** The seeded mandate due for erasure. */
const DUE = 'Aufbewahrung Ende vor zwölf Jahren';

/** The seeded mandate whose retention has not ended. */
const KEPT = 'Aufbewahrung Ende im Vorjahr';

test('US1-7: erster Lauf wartet auf Freigabe, der nächste Lauf löscht', async ({
  browser,
  page,
}) => {
  const owner = await personPage(browser, 'e2e.80');
  await owner.getByLabel('Status', { exact: true }).selectOption('Archivierte');
  await expect(owner.getByText(DUE)).toBeVisible();

  expect(retention()).toContain('Löschlauf: WAITING_FOR_APPROVAL');
  await owner.reload();
  await owner.getByLabel('Status', { exact: true }).selectOption('Archivierte');
  await expect(owner.getByText(DUE)).toBeVisible();

  await loggedInAs(page, 'e2eadmin.12', 'Freigaben');
  await expect(page.getByRole('link', { name: /Aufbewahrung/ })).toContainText(
    'Aktion erforderlich',
  );
  await page.getByRole('link', { name: /Aufbewahrung/ }).click();
  const approval = page.getByRole('region', { name: 'Freigabe' });
  await expect(approval).toContainText('Der erste Löschlauf hat 6 fällige Mandate gefunden.');
  await expect(approval).toContainText('Mandate vollständig löschen: 2');
  await expect(approval).not.toContainText(DUE);
  await expect(approval.getByRole('button', { name: 'Löschung freigeben' })).toBeDisabled();

  await renewOnPage(page);
  await approval.getByRole('button', { name: 'Löschung freigeben' }).click();
  const dialog = page.getByRole('alertdialog');
  await expect(dialog).toContainText('Gelöschte Daten lassen sich nicht wiederherstellen.');
  await dialog.getByRole('button', { name: 'Löschung freigeben' }).click();
  await expect(approval).toContainText(/Freigegeben am .* von e2eadmin\.12/);

  expect(retention()).toContain('vollständig gelöscht 2');
  await owner.reload();
  await owner.getByLabel('Status', { exact: true }).selectOption('Archivierte');
  await expect(owner.getByText(KEPT)).toBeVisible();
  await expect(owner.getByText(DUE)).toHaveCount(0);
});
