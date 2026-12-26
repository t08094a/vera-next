/**
 * Checks the helper of the appearance tests with small pages of its own (031 T012): it must find each
 * kind of problem, otherwise the green results of the real pages would mean nothing. The pages are
 * served by the test itself, so no account and no data are needed.
 */
import { expect, test, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection, WIDTHS } from './support/appearance';

/** Policy of the test pages, as strict as the one of the server. */
const POLICY = "default-src 'self'; style-src 'self'; img-src 'self'";

/** A page on another server; nothing is really sent there. */
const FOREIGN = 'https://fremd.example/bild.png';

/**
 * Opens a test page.
 *
 * @param page the page
 * @param body content of the body
 * @param css content of the stylesheet
 * @param policy the policy sent with the page
 */
async function open(page: Page, body: string, css = '', policy = POLICY): Promise<void> {
  await page.route('**/pruefung.css', (route) =>
    route.fulfill({ contentType: 'text/css', body: css }),
  );
  await page.route('https://fremd.example/**', (route) =>
    route.fulfill({ contentType: 'image/png', body: '' }),
  );
  await page.route('**/pruefung', (route) =>
    route.fulfill({
      contentType: 'text/html; charset=utf-8',
      headers: { 'Content-Security-Policy': policy },
      body: `<!doctype html><html lang="de"><head><title>Prüfung</title>
        <meta name="viewport" content="width=device-width">
        <link rel="stylesheet" href="/pruefung.css"></head>
        <body><main><h1>Prüfung</h1>${body}</main></body></html>`,
    }),
  );
  await page.goto('/pruefung');
}

test('eine einwandfreie Seite hat keine Befunde und je Breite ein Bildschirmfoto', async ({
  page,
}) => {
  const breaches = await watchProtection(page);
  await open(page, '<button type="button">Weiter</button> <a href="/pruefung">Zurück</a>');

  expect(await appearanceProblems(page, 'Gute Seite')).toEqual([]);

  expect(breaches).toEqual([]);
  expect(test.info().attachments.map((attachment) => attachment.name)).toEqual(
    WIDTHS.map((width) => `Gute Seite, ${String(width)}`),
  );
});

test('findet waagrechtes Scrollen der Seite, aber nicht das einer Tabelle', async ({ page }) => {
  const css = '.breit { width: 600px } .rahmen { overflow: auto }';
  await open(
    page,
    '<div class="rahmen" tabindex="0"><div class="breit">Tabelle <button>Ziel</button></div></div>',
    css,
  );
  expect(await appearanceProblems(page, 'Tabelle')).toEqual([]);

  await open(page, '<div class="breit">Text</div>', css);
  const problems = await appearanceProblems(page, 'Zu breit');

  expect(problems).toHaveLength(1);
  expect(problems[0]).toContain('320: Seite scrollt waagrecht');
});

test('findet verdeckte und abgeschnittene Bedienelemente', async ({ page }) => {
  await open(
    page,
    `<button type="button">Verdeckt</button><div class="decke"></div>
     <div class="enge"><button type="button">Abgeschnitten und lang</button></div>`,
    `button { height: 40px } .decke { position: relative; margin-top: -40px; height: 40px; background: #fff }
     .enge { width: 60px; overflow: clip; white-space: nowrap }`,
  );

  const problems = await appearanceProblems(page, 'Verdeckt');

  expect(problems.filter((problem) => problem.includes('„Verdeckt“'))).toHaveLength(WIDTHS.length);
  expect(problems.filter((problem) => problem.includes('„Abgeschnitten und lang“'))).toHaveLength(
    WIDTHS.length,
  );
});

test('findet Barrieren nach WCAG', async ({ page }) => {
  await open(page, '<p>Kaum lesbar</p><input>', 'p { color: #ccc; background: #fff }');

  const problems = (await appearanceProblems(page, 'Barrieren')).join('\n');

  expect(problems).toContain('color-contrast');
  expect(problems).toContain('label');
});

test('wartet laufende Farbübergänge ab', async ({ page }) => {
  await open(
    page,
    '<p>Schmal gut lesbar</p>',
    'p { color: #ccc; transition: color 1s } @media (width < 1000px) { p { color: #000 } }',
  );

  const problems = await appearanceProblems(page, 'Übergang');

  expect(problems).toHaveLength(1);
  expect(problems[0]).toContain('1280: Barriere color-contrast');
});

test('zählt gesperrte Gestaltung und Anfragen an fremde Server', async ({ page }) => {
  const breaches = await watchProtection(page);
  await open(page, '<p style="color: red">Rot</p>');
  await expect.poll(() => breaches).toHaveLength(1);
  expect(breaches[0]).toContain('style-src');

  await open(page, `<img src="${FOREIGN}" alt="Bild">`, '', 'img-src *');
  await expect.poll(() => breaches).toHaveLength(2);
  expect(breaches[1]).toContain('https://fremd.example');
});

test('zählt auch Verstöße, die erst in der Druckansicht entstehen', async ({ page }) => {
  const breaches = await watchProtection(page);
  await open(page, '<p>Text</p>', `@media print { p { background: url(${FOREIGN}) } }`);
  expect(breaches).toEqual([]);

  await appearanceProblems(page, 'Druck');

  // The browser reports the blocked picture and names its server.
  await expect.poll(() => breaches.join('\n')).toContain('Verstoß gegen img-src');
  expect(breaches.join('\n')).toContain('Anfrage an fremden Server: https://fremd.example');
});
