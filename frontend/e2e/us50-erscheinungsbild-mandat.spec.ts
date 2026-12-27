/**
 * End-to-end tests of the second step of 031 (tasks.md T038, T046): confirmations and short dialogs
 * of a mandate stand in a window above the locked page (US2 scenarios 3 to 5, FR-011, FR-012,
 * FR-025), the forms for positions, groups and buildings beside the mandate (US2 scenarios 6 and 7,
 * FR-020, FR-024).
 *
 * Uses the seeded accounts `e2e.112` to `e2e.115`. What the actions do is covered by us5 and us7;
 * here nothing final is confirmed.
 */
import { chromium, expect, test, type Locator, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { walk } from './support/keyboard';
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

/** Width of the form beside the mandate at the usual font size (30 rem), in pixels. */
const FORM_WIDTH = 480;

/**
 * Creates a mandate with positions, long enough to scroll, and opens it.
 *
 * @param page the logged in page
 * @param name the name of the policyholder
 * @returns the public ID
 */
async function openLongMandate(page: Page, name: string): Promise<string> {
  const id = await createFarmMandate(page, name);
  await addWholeSumPositions(page, id, {
    deadStock: { amount: '29750.00', quantity: '4' },
    livestock: '23800.00',
    householdContents: '50000.00',
  });
  await page.goto(`/mandate/${id}`);
  await expect(page.getByRole('region', { name: 'Versionen' })).toContainText('Noch keine Version');
  return id;
}

/**
 * Opens the form for a new position.
 *
 * @param page the page of the mandate
 * @returns the form
 */
async function openPositionForm(page: Page): Promise<Locator> {
  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  const form = page.getByRole('dialog', { name: 'Position hinzufügen' });
  await expect(form.getByRole('heading', { name: 'Position hinzufügen' })).toBeFocused();
  return form;
}

/**
 * Tries to focus every element outside the open form.
 *
 * @param page the page
 * @returns the names of those that take the focus; the reading area by its role
 */
async function focusableOutside(page: Page): Promise<string[]> {
  return page.evaluate(() => {
    const form = document.querySelector('[role="dialog"]');
    const before = document.activeElement as HTMLElement;
    const names: string[] = [];
    for (const element of document.querySelectorAll<HTMLElement>('body *')) {
      if (form?.contains(element) !== false || element.tabIndex < 0) {
        continue;
      }
      element.focus({ preventScroll: true });
      if (document.activeElement === element) {
        const title = element.getAttribute('aria-labelledby');
        const name = title === null ? element : document.getElementById(title);
        names.push((name?.textContent ?? '').trim());
      }
    }
    before.focus({ preventScroll: true });
    return names;
  });
}

/**
 * The distance of an element from the upper edge of the window.
 *
 * @param element the element
 * @returns the distance in pixels
 */
async function top(element: Locator): Promise<number> {
  return element.evaluate((node) => node.getBoundingClientRect().top);
}

test('US2-6, US2-7: Formular neben dem lesbaren, gesperrten Mandat', async ({ page }) => {
  test.slow();
  const breaches = await watchProtection(page);
  await loggedInAs(page, 'e2e.114');
  await page.setViewportSize({ width: 1280, height: 800 });
  await openLongMandate(page, 'Hof Nebenan');
  const opener = page.getByRole('button', { name: 'Position hinzufügen' });
  const logout = page.getByRole('button', { name: 'Abmelden' });
  const mandate = page.getByRole('region', { name: /^Mandat \d{5}$/ });

  // The page becomes narrower, but what was clicked stays where it is.
  await opener.evaluate((button) => {
    button.scrollIntoView({ block: 'center' });
  });
  const before = await top(opener);
  const form = await openPositionForm(page);
  expect(Math.abs((await top(opener)) - before)).toBeLessThan(2);
  expect(await form.boundingBox()).toEqual({
    x: 1280 - FORM_WIDTH,
    y: 0,
    width: FORM_WIDTH,
    height: 800,
  });
  await expect(form).not.toHaveAttribute('aria-modal');
  const edges = await page
    .locator('header, main')
    .evaluateAll((parts) => parts.map((part) => part.getBoundingClientRect().right));
  expect(Math.max(...edges)).toBeLessThanOrEqual(1280 - FORM_WIDTH);

  // Locked, and recognisable as such; only „Abmelden“ and the area to read remain.
  const number = await page.getByRole('heading', { level: 1 }).textContent();
  expect(await focusableOutside(page)).toEqual(['Abmelden', number]);
  await expect(page.getByRole('button', { name: 'Kündigen' })).toBeDisabled();
  const menuItem = page.getByRole('link', { name: 'Meine Mandate' });
  await menuItem.click({ force: true });
  await expect(form).toBeVisible();
  await expect(menuItem).toHaveCSS('text-decoration-line', 'none');
  await expect(page.getByText('Hofweg 3')).toBeVisible();

  await test.info().attach('Formular neben dem Mandat, Fenster', {
    body: await page.screenshot(),
    contentType: 'image/png',
  });

  // Reading with mouse and keyboard; the form keeps its place and the inputs.
  const title = form.getByLabel(/^Titel/);
  await title.fill('Traktor');
  await page.mouse.move(200, 400);
  const start = await page.evaluate(() => scrollY);
  await page.mouse.wheel(0, 300);
  await expect.poll(() => page.evaluate(() => scrollY)).toBeGreaterThan(start + 200);
  await page.mouse.move(1100, 400);
  const read = await page.evaluate(() => scrollY);
  await page.mouse.wheel(0, 3000);
  await expect.poll(() => form.evaluate((box) => box.scrollTop)).toBeGreaterThan(100);
  await page.mouse.wheel(0, 3000);
  expect(await page.evaluate(() => scrollY)).toBe(read);
  await mandate.focus();
  await page.evaluate(() => {
    scrollTo(0, 0);
  });
  await page.keyboard.press('PageDown');
  await expect.poll(() => page.evaluate(() => scrollY)).toBeGreaterThan(300);
  await expect(title).toHaveValue('Traktor');

  // Only the arrangement follows the width.
  await title.focus();
  await page.setViewportSize({ width: 320, height: 800 });
  await expect(form).toHaveAttribute('aria-modal', 'true');
  expect(await form.boundingBox()).toEqual({ x: 0, y: 0, width: 320, height: 800 });
  await expect(title).toBeFocused();
  await expect(title).toHaveValue('Traktor');
  await expect(logout).toBeDisabled();
  expect(await focusableOutside(page)).toEqual([]);
  await page.setViewportSize({ width: 1280, height: 800 });
  await expect(title).toBeFocused();
  await expect(logout).toBeEnabled();
  expect.soft(await appearanceProblems(page, 'Position hinzufügen')).toEqual([]);

  // Closing keeps what is read, far away from the button that opened the form.
  const line = page.getByRole('heading', { name: /^4\. Häusliches Inventar/ });
  await line.evaluate((heading) => {
    heading.scrollIntoView({ block: 'center' });
  });
  const place = await top(line);
  await form.getByRole('button', { name: 'Abbrechen' }).click();
  await expect(form).toHaveCount(0);
  await expect(opener).toBeFocused();
  expect(Math.abs((await top(line)) - place)).toBeLessThan(24);
  await expect(page.locator(':disabled, [aria-disabled]')).toHaveCount(0);

  for (const [button, name] of [
    ['Raum oder Gruppe hinzufügen', 'Raum hinzufügen'],
    ['Gebäude hinzufügen', 'Gebäude hinzufügen'],
  ] as const) {
    await page.getByRole('button', { name: button }).click();
    const other = page.getByRole('dialog', { name });
    expect.soft(await appearanceProblems(page, name)).toEqual([]);
    await other.getByRole('button', { name: 'Abbrechen' }).click();
  }

  // The inputs stayed as a draft; its offer gets the first focus and then gives it to the form.
  await opener.click();
  const proceed = form.getByRole('button', { name: 'Entwurf fortsetzen' });
  await expect(proceed).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(form.getByRole('heading', { name: 'Position hinzufügen' })).toBeFocused();
  await expect(title).toHaveValue('Traktor');

  // „Abmelden“ asks above the form.
  await title.fill('Mähwerk');
  await logout.click();
  const question = page.getByRole('alertdialog', { name: 'Abmelden?' });
  await expect(question).toBeVisible();
  await expectFocusStays(page, question);
  await question.getByRole('button', { name: 'Abbrechen' }).click();
  await expect(title).toHaveValue('Mähwerk');
  await expect(logout).toBeFocused();
  await expect(page.getByRole('button', { name: 'Kündigen' })).toBeDisabled();
  await logout.click();
  await question.getByRole('button', { name: /Abmelden/ }).click();
  await expect(page.getByRole('heading', { name: 'Anmelden' })).toBeVisible();
  await expect(page.getByText('Hof Nebenan')).toHaveCount(0);
  await expect(page.getByText('Mähwerk')).toHaveCount(0);
  expect(breaches).toEqual([]);
});

test('US2-6: Trefferliste, fremde Änderung und fehlende Gestaltung', async ({ page }) => {
  test.slow();
  await loggedInAs(page, 'e2e.115');
  await page.setViewportSize({ width: 1440, height: 800 });
  const id = await openLongMandate(page, 'Hof Suchfeld');
  const search = page.getByLabel(/^Positionen im Entwurf/);
  await search.fill('Bestand');
  await search.press('Enter');
  const hits = page.getByRole('region', { name: 'Gefundene Positionen' });
  await expect(hits.getByText('3 Treffer')).toBeVisible();
  const heading = page.getByRole('heading', { level: 1 });

  // Three columns need 90 rem; below that the hits move above the page.
  const form = await openPositionForm(page);
  for (const [width, beside] of [
    [1440, true],
    [1424, false],
    [1024, false],
  ] as const) {
    await page.setViewportSize({ width, height: 800 });
    const [list, text] = [await hits.boundingBox(), await heading.boundingBox()];
    expect((list?.x ?? 0) + (list?.width ?? 0) <= (text?.x ?? 0), String(width)).toBe(beside);
    expect((list?.x ?? 0) + (list?.width ?? 0)).toBeLessThanOrEqual(width - FORM_WIDTH);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
  await expect(hits.getByRole('button', { name: 'Trefferliste schließen' })).toBeDisabled();
  expect.soft(await appearanceProblems(page, 'Treffer, Mandat und Formular')).toEqual([]);

  await test.info().attach('Treffer, Mandat und Formular, Fenster', {
    body: await page.screenshot(),
    contentType: 'image/png',
  });

  // Someone changes the mandate meanwhile: the server refuses, the inputs stay (FR-024).
  const title = form.getByLabel(/^Titel/);
  await title.fill('Ladewagen');
  await form.getByLabel(/^Betrag je Stück/).fill('5.000');
  const second = await page.context().newPage();
  await second.goto('/mandate');
  await addWholeSumPositions(second, id, { livestock: '100.00' });
  await second.close();
  await form.getByRole('button', { name: 'Speichern' }).click();
  await expect(form.getByRole('alert')).toBeVisible();
  await expect(title).toHaveValue('Ladewagen');
  await expect(page.getByRole('button', { name: 'Kündigen' })).toBeDisabled();
  await form.getByRole('button', { name: 'Abbrechen' }).click();

  // Neither the list hides an opened position nor the element with the focus (FR-013).
  await page.setViewportSize({ width: 320, height: 640 });
  await hits.getByRole('link').nth(1).click();
  const opened = page.locator('.target-position');
  await expect(opened).toBeInViewport();
  const list = await hits.boundingBox();
  expect(await top(opened)).toBeGreaterThanOrEqual((list?.y ?? 0) + (list?.height ?? 0));
  await page.evaluate(() => {
    scrollTo(0, 0);
  });
  await page.getByRole('link', { name: 'Zugang verwalten' }).focus();
  for (const key of ['Tab', 'Shift+Tab']) {
    expect.soft((await walk(page, key, 30)).problems, key).toEqual([]);
  }

  // Without the stylesheets everything stands in the text of the page, but the lock holds.
  const plain = await page.context().newPage();
  await plain.route('**/*.css', (route) => route.abort());
  await plain.goto(`/mandate/${id}`);
  const plainForm = await openPositionForm(plain);
  expect(await plainForm.evaluate((box) => getComputedStyle(box).position)).toBe('static');
  await expect(plain.getByRole('button', { name: 'Kündigen' })).toBeDisabled();
  await expect(plain.getByRole('link', { name: 'Meine Mandate' })).not.toHaveAttribute('href');
  const name = await plain.getByRole('heading', { level: 1 }).textContent();
  expect(await focusableOutside(plain)).toEqual(['Abmelden', name]);
});
