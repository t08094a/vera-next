/**
 * End-to-end tests of the second step of 031 (tasks.md T038): confirmations and short dialogs of a
 * mandate stand in a window above the locked page (US2 scenarios 3 to 5, FR-011, FR-012, FR-025).
 *
 * Uses the seeded accounts `e2e.112` and `e2e.113`. What the actions do is covered by us5 and us7;
 * here nothing final is confirmed.
 */
import { chromium, expect, test, type Locator, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { addWholeSumPositions, createFarmMandate } from './support/mandates';
import { createMandate, goBackAfterLogout, loggedInAs } from './support/session';

/** Smallest distance between a final action and „Abbrechen“ (FR-012), in pixels. */
const DISTANCE = 24;

/**
 * Checks a window right after opening: its beginning names what it is about, it does not scroll
 * sideways, and neither mouse nor keyboard reaches the page behind.
 *
 * @param page the page
 * @param dialog the window
 * @param beginning texts at the beginning, for example the name of the policyholder
 */
async function expectWindow(
  page: Page,
  dialog: Locator,
  beginning: readonly string[],
): Promise<void> {
  await expect(dialog.getByRole('heading', { level: 2 })).toBeInViewport({ ratio: 1 });
  for (const text of beginning) {
    await expect(dialog.getByText(text, { exact: true }).first()).toBeInViewport({ ratio: 1 });
  }
  expect(await dialog.evaluate((box) => box.scrollWidth - box.clientWidth)).toBe(0);
  const covered = await page.evaluate(() =>
    [0.02, 0.5, 0.98].every((part) =>
      [0.02, 0.5, 0.98].every((other) => {
        const hit = document.elementFromPoint(innerWidth * part, innerHeight * other);
        return hit?.closest('.modal-backdrop') !== null;
      }),
    ),
  );
  expect(covered).toBe(true);
}

/**
 * Walks through a window with the Tab key. After its last element the focus is in the toolbar of the
 * browser and then in the window again, but never on the page behind.
 *
 * @param page the page
 * @param dialog the window
 */
async function expectFocusStays(page: Page, dialog: Locator): Promise<void> {
  for (let step = 0; step < 8; step += 1) {
    await page.keyboard.press('Tab');
    const inside = await dialog.evaluate((box) => box.contains(document.activeElement));
    expect(inside || !(await page.evaluate(() => document.hasFocus()))).toBe(true);
  }
  await dialog.getByRole('button', { name: 'Abbrechen' }).focus();
}

/**
 * Measures the distance between two buttons, beside or below each other.
 *
 * @param first the one button
 * @param second the other button
 * @returns the larger one of the two gaps, in pixels
 */
async function gap(first: Locator, second: Locator): Promise<number> {
  const [a, b] = [await first.boundingBox(), await second.boundingBox()];
  if (a === null || b === null) {
    throw new Error('button not shown');
  }
  return Math.max(
    Math.max(a.x, b.x) - Math.min(a.x + a.width, b.x + b.width),
    Math.max(a.y, b.y) - Math.min(a.y + a.height, b.y + b.height),
  );
}

test('US2-3, US2-4: Rückfrage über der gesperrten Seite, endgültige Aktion deutlich abgesetzt', async ({
  page,
}) => {
  test.slow();
  const breaches = await watchProtection(page);
  await loggedInAs(page, 'e2e.112');
  const id = await createMandate(page, 'Hof Fenster');
  await page.goto(`/mandate/${id}`);
  const title = page.getByRole('heading', { name: /^Mandat \d{5}$/ });
  await expect(title).toBeVisible();
  const number = ((await title.textContent()) ?? '').replace('Mandat ', '');
  const beginning = [number, 'Hof Fenster'];
  const open = page.getByRole('button', { name: 'Als Fehlanlage löschen' });
  const question = page.getByRole('alertdialog', { name: 'Als Fehlanlage löschen' });
  const cancel = question.getByRole('button', { name: 'Abbrechen' });
  const final = question.getByRole('button', { name: 'Endgültig löschen' });

  for (const width of [320, 1280]) {
    await page.setViewportSize({ width, height: 700 });
    await open.click();
    await expect(cancel).toBeFocused();
    await expectWindow(page, question, beginning);
    expect(await gap(cancel, final)).toBeGreaterThanOrEqual(DISTANCE);
    const { sign, edge } = await final.evaluate((element) => ({
      sign: getComputedStyle(element, '::before').content,
      edge: getComputedStyle(element).borderTopWidth,
    }));
    expect(sign).not.toBe('none');
    expect(edge).toBe('2px');
    await expectFocusStays(page, question);

    // A click beside the window does nothing.
    await page.mouse.click(3, 3);
    await expect(question).toBeVisible();
    await page.keyboard.press('Escape');
    await expect(question).toHaveCount(0);
    await expect(open).toBeFocused();
    await expect(page.locator('[inert]')).toHaveCount(0);
  }

  await open.click();
  expect.soft(await appearanceProblems(page, 'Als Fehlanlage löschen')).toEqual([]);
  // Enter cancels, also on the button of the final action.
  await final.focus();
  await page.keyboard.press('Enter');
  await expect(question).toHaveCount(0);

  // Dialogs with a date begin at their heading; the question that follows returns to the page.
  const exclude = page.getByRole('button', { name: 'Ausschluss wegen Nichtzahlung' });
  await exclude.click();
  const date = page.getByRole('dialog', { name: 'Ausschluss wegen Nichtzahlung' });
  await expect(date.getByRole('heading')).toBeFocused();
  await expectWindow(page, date, beginning);
  expect.soft(await appearanceProblems(page, 'Ausschluss, Datum')).toEqual([]);
  await date.getByLabel('wirksam zum (laut Bescheid)').fill('2026-06-30');
  await date.getByRole('button', { name: 'Weiter' }).click();
  const exclusion = page.getByRole('alertdialog', { name: /^Ausschluss wegen Nichtzahlung zum/ });
  await expect(exclusion.getByRole('button', { name: 'Abbrechen' })).toBeFocused();
  await expectWindow(page, exclusion, beginning);
  await page.keyboard.press('Escape');
  await expect(exclusion).toHaveCount(0);
  await expect(exclude).toBeFocused();

  await page.getByRole('button', { name: 'Kündigen' }).click();
  const termination = page.getByRole('dialog', { name: 'Kündigung erfassen' });
  await expect(termination.getByRole('heading')).toBeFocused();
  await termination.getByLabel('Eingang der Kündigung').fill('2026-06-30');
  await expect(termination.getByText('31.12.2026')).toBeVisible();
  const record = termination.getByRole('button', { name: 'Kündigung erfassen' });
  await expect(record).toHaveClass('primary');
  expect.soft(await appearanceProblems(page, 'Kündigung erfassen')).toEqual([]);
  await expectFocusStays(page, termination);
  await termination.getByRole('button', { name: 'Abbrechen' }).click();
  await expect(page.locator('[inert]')).toHaveCount(0);
  expect(breaches).toEqual([]);
});

test('US2-5: hoher Dialog lässt sich scrollen, auch bei doppelt so großer Schrift', async ({
  page,
  baseURL,
}) => {
  test.slow();
  await page.clock.install();
  await loggedInAs(page, 'e2e.113');
  const id = await createFarmMandate(page, 'Hof Langdialog');
  await addWholeSumPositions(page, id, {
    deadStock: { amount: '29750.00', quantity: '4' },
    livestock: '23800.00',
    householdContents: '50000.00',
  });

  const large = await chromium.launch({ args: ['--blink-settings=defaultFontSize=32'] });
  const zoomed = await large.newPage({
    ...(baseURL === undefined ? {} : { baseURL }),
    storageState: await page.context().storageState(),
    viewport: { width: 320, height: 800 },
  });
  await page.setViewportSize({ width: 320, height: 480 });
  for (const [view, name] of [
    [page, 'niedriges Fenster'],
    [zoomed, 'Schrift 200 %'],
  ] as const) {
    await view.goto(`/mandate/${id}`);
    await view.getByRole('button', { name: 'Version abschließen' }).click();
    const dialog = view.getByRole('dialog', { name: 'Version 1 abschließen' });
    await expect(dialog.getByRole('heading', { name: 'Version 1 abschließen' })).toBeFocused();
    await expectWindow(view, dialog, ['Hof Langdialog']);
    await test.info().attach(`Version abschließen, ${name}`, {
      body: await view.screenshot(),
      contentType: 'image/png',
    });
    const confirm = dialog.getByRole('button', { name: 'Abschließen' });
    await expect(confirm).not.toBeInViewport();
    await confirm.scrollIntoViewIfNeeded();
    await expect(confirm).toBeInViewport({ ratio: 1 });
    await dialog.getByRole('button', { name: 'Abbrechen' }).click();
    await expect(dialog).toHaveCount(0);

    // The focus on „Abbrechen“ far down does not push the title out of sight.
    await view.getByRole('button', { name: 'Als Fehlanlage löschen' }).click();
    const question = view.getByRole('alertdialog', { name: 'Als Fehlanlage löschen' });
    await expect(question.getByRole('button', { name: 'Abbrechen' })).toBeFocused();
    await expectWindow(view, question, ['Hof Langdialog']);
    await view.keyboard.press('Escape');
  }
  await large.close();

  // The warning lies above the question and is usable; afterwards the question goes on.
  await page.setViewportSize({ width: 1280, height: 900 });
  await page.getByRole('button', { name: 'Als Fehlanlage löschen' }).click();
  const question = page.getByRole('alertdialog', { name: 'Als Fehlanlage löschen' });
  await page.clock.fastForward('13:05');
  const extend = page.getByRole('button', { name: 'Sitzung verlängern' });
  await expect(extend).toBeFocused();
  expect.soft(await appearanceProblems(page, 'Warnung über „Löschen“')).toEqual([]);
  await extend.click();
  await expect(extend).toHaveCount(0);
  await expect(question.getByRole('button', { name: 'Abbrechen' })).toBeFocused();

  // After the end of the session nothing of the mandate stays visible (FR-025).
  // The XSRF cookie outlives the session, so only the others go.
  await page.context().clearCookies({ name: /^(?!XSRF-TOKEN$)/ });
  await question.getByRole('button', { name: 'Endgültig löschen' }).click();
  await expect(page.getByRole('heading', { name: 'Anmelden' })).toBeVisible();
  await expect(page.getByText('Ihre Sitzung ist abgelaufen.')).toBeVisible();
  await expect(page.getByText('Hof Langdialog')).toHaveCount(0);
  await goBackAfterLogout(page);
  await expect(page.getByRole('heading', { name: 'Anmelden' })).toBeVisible();
  await expect(page.getByText('Hof Langdialog')).toHaveCount(0);
  await expect(question).toHaveCount(0);
});
