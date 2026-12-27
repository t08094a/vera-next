/**
 * Tests of the check of the appearance (031 FR-001, FR-013, FR-018; research R9): for every rule at
 * least one accepted and one refused example. Runs with `node --test` as part of `check:styles`.
 */
import assert from 'node:assert/strict';
import { test } from 'node:test';
import {
  addressProblems,
  contrast,
  contrastProblems,
  screenProblems,
  sourceProblems,
  styleAttributeProblems,
  tokensOf,
} from './check-styles.mjs';

/** Tokens that pass every pair, as in data-model.md. */
const TOKENS = `@theme {
  --color-*: initial;
  --color-page: #f7f8fb;
  --color-surface: #ffffff;
  --color-ink: #1c2333;
  --color-muted: #525b70;
  --color-line: #d5d9e3;
  --color-control: #767f94;
  --color-accent: #0909e2;
  --color-accent-strong: #0707a8;
  --color-accent-soft: #ececfd;
  --color-mark: #ffe94a;
  --color-mark-soft: #fff8d1;
  --color-danger: #b3141d;
  --color-danger-soft: #fdecec;
  --color-success: #17663a;
  --color-success-soft: #e8f5ec;
}`;

test('Regeln am Bildschirm, Druckregeln und reine Variablen sind erlaubt', () => {
  const css = `
    @layer theme, base;
    @layer theme { :root, :host { --color-ink: #1c2333 } }
    @property --tw-shadow { syntax: "*"; inherits: false }
    @supports (color: red) { @layer properties { *, :before { --tw-shadow: 0 0 #0000 } } }
    @media screen { a { color: red } @media (min-width: 64rem) { a:hover { color: blue } } }
    @media screen and (min-width: 40rem) { p { margin: 0 } }
    @media print { @page { size: A4 } a { color: #000 } }`;
  assert.deepEqual(screenProblems(css), []);
});

test('Regeln, die auch im Druck gelten, werden gemeldet', () => {
  for (const css of [
    'a { color: red }',
    '@layer base { a { color: red } }',
    '@media (min-width: 40rem) { a { color: red } }',
    '@media screen, print { a { color: red } }',
    '@media not print { a { color: red } }',
    ':root { --color-ink: #000; margin: 0 }',
    '@media screen { a { color: red } } b { margin: 0 }',
  ]) {
    assert.equal(screenProblems(css).length, 1, css);
  }
});

test('Klammern und Semikolons in Texten und Kommentaren verschieben keine Regel', () => {
  assert.deepEqual(
    screenProblems('@media screen { a::before { content: "};{" } /* } b { margin: 0 } */ }'),
    [],
  );
  assert.equal(
    screenProblems('@media screen { a::before { content: "{" } } b { margin: 0 }').length,
    1,
  );
});

test('nur bekannte Regeln dürfen ohne Medium stehen, und nur unverändert', () => {
  assert.deepEqual(
    screenProblems('.mandate-list .amount{text-align:right;white-space:nowrap}'),
    [],
  );
  assert.equal(screenProblems('.mandate-list .amount{text-align:right;color:red}').length, 1);
});

test('eigene Dateien sind erlaubt, fremde und eingebettete Adressen nicht', () => {
  assert.deepEqual(
    addressProblems('/*! https://tailwindcss.com */ a { background: url(/assets/logo.svg) }'),
    [],
  );
  for (const css of [
    'a { background: url(https://example.org/a.png) }',
    'a { background: url("//example.org/a.png") }',
    'a { background: url(data:image/png;base64,AAAA) }',
    '@import "https://example.org/a.css";',
    '@font-face { font-family: x; src: url(HTTP://example.org/a.woff2) }',
  ]) {
    assert.equal(addressProblems(css).length, 1, css);
  }
});

test('Tokens und Systemfarben sind erlaubt, Farbwerte nur im Druck', () => {
  assert.deepEqual(
    sourceProblems(
      'a.css',
      `@media screen { a { color: var(--color-ink); border: 1px solid currentcolor; background: Canvas;
        white-space: nowrap; grid-area: red-line } #add { margin: 0 } }
       @media print { a { color: #000; border-color: rgb(0 0 0) } }`,
    ),
    [],
  );
  for (const value of [
    '#fff',
    '#1c2333',
    'rgb(0 0 0)',
    'oklch(50% 0.1 20)',
    'white',
    '1px solid Red',
  ]) {
    assert.equal(
      sourceProblems('a.css', `@media screen { a { border: ${value} } }`).length,
      1,
      value,
    );
  }
});

test('Farbwerte in Klassennamen werden gemeldet', () => {
  assert.deepEqual(sourceProblems('A.tsx', `<a className="bg-surface w-[30rem]" />`), []);
  for (const name of ['bg-[#fff]', 'text-[rgb(0,0,0)]', '[color:#ffffff]', 'border-[color:red]']) {
    assert.equal(sourceProblems('A.tsx', `<a className="${name}" />`).length, 1, name);
  }
});

test('Gestaltung in Elementen wird gemeldet', () => {
  assert.deepEqual(
    styleAttributeProblems('A.tsx', `<a className="hint" /> // style ohne Zuweisung`),
    [],
  );
  for (const source of [
    '<a style={{ color }} />',
    '<a style="color: red">',
    'node.style.color = value;',
    `node.setAttribute('style', value);`,
    '<style>a { margin: 0 }</style>',
    `document.createElement('style');`,
  ]) {
    assert.equal(styleAttributeProblems('A.tsx', source).length, 1, source);
  }
});

test('Kontrast nach WCAG', () => {
  assert.equal(contrast('#000000', '#ffffff'), 21);
  assert.equal(contrast('#ffffff', '#ffffff'), 1);
  assert.equal(contrast('#1c2333', '#f7f8fb').toFixed(1), '14.8');
});

test('alle Farbpaare genügen, ein schwacher oder fehlender Wert wird gemeldet', () => {
  assert.deepEqual(contrastProblems(tokensOf(TOKENS)), []);
  const weak = contrastProblems(tokensOf(TOKENS.replace('#525b70', '#a0a6b4')));
  assert.equal(weak.length, 3);
  assert.match(weak[0], /muted auf page.*4,5/);
  const missing = contrastProblems(tokensOf(TOKENS.replace('--color-mark-soft: #fff8d1;', '')));
  assert.equal(missing.length, 1);
  assert.match(missing[0], /mark-soft/);
});

test('Farbpaare in Meldungen und in der Zeile unter dem Zeiger werden geprüft', () => {
  const row = contrastProblems(tokensOf(TOKENS.replace('#ececfd', '#9a9ad0'))).join('\n');
  assert.match(row, /muted auf accent-soft/);
  assert.match(row, /control auf accent-soft/);
  const message = contrastProblems(tokensOf(TOKENS.replace('#fdecec', '#c08080'))).join('\n');
  assert.match(message, /accent auf danger-soft/);
});
