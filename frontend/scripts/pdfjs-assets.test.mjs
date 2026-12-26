/**
 * Tests of the delivery of fonts and decoders for the preview (032 FR-022, research R3). Runs with
 * `node --test` as `check:pdfjs`.
 */
import assert from 'node:assert/strict';
import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { mock, test } from 'node:test';
import { pdfjsAssets, readAssets } from './pdfjs-assets.mjs';

/** The installed package. */
const PACKAGE = path.resolve(import.meta.dirname, '../node_modules/pdfjs-dist');

/** Version of the installed package. */
const { version } = JSON.parse(await readFile(path.join(PACKAGE, 'package.json'), 'utf8'));

/** Folder of the files at the server. */
const FOLDER = `assets/pdfjs-${version}`;

/**
 * Asks the development server of the plugin for an address.
 *
 * @param {string} url the address
 * @returns {Promise<{passedOn: boolean, headers: Map<string, string>, body?: Buffer}>} the answer
 */
async function request(url) {
  const use = mock.fn();
  await pdfjsAssets().configureServer({ middlewares: { use } });
  const next = mock.fn();
  const response = { setHeader: mock.fn(), end: mock.fn() };
  use.mock.calls[0].arguments[0]({ url }, response, next);
  return {
    passedOn: next.mock.callCount() > 0,
    headers: new Map(response.setHeader.mock.calls.map((call) => call.arguments)),
    body: response.end.mock.calls[0]?.arguments[0],
  };
}

test('Schriften, beide Dekoder und die Lizenztexte liegen in einem Ordner mit der Version', async () => {
  const names = [...(await readAssets(PACKAGE)).keys()];

  assert.ok(names.every((name) => name.startsWith(`${FOLDER}/`)));
  for (const name of [
    'LiberationSans-Regular.ttf',
    'FoxitSymbol.pfb',
    'LICENSE_LIBERATION',
    'LICENSE_FOXIT',
    'openjpeg_nowasm_fallback.js',
    'jbig2_nowasm_fallback.js',
    'LICENSE_OPENJPEG',
    'LICENSE_JBIG2',
    'LICENSE_PDFJS_OPENJPEG',
    'LICENSE_PDFJS_JBIG2',
    'LICENSE',
  ]) {
    assert.ok(names.includes(`${FOLDER}/${name}`), name);
  }
});

test('WebAssembly und Skripte aus PDFs werden nicht ausgeliefert', async () => {
  const names = [...(await readAssets(PACKAGE)).keys()];

  assert.deepEqual(
    names.filter((name) => /\.wasm$|quickjs|qcms/i.test(name)),
    [],
  );
});

test('Der Build übernimmt die Dateien unverändert', async () => {
  const emitFile = mock.fn();

  await pdfjsAssets().generateBundle.call({ emitFile });

  const files = emitFile.mock.calls.map((call) => call.arguments[0]);
  const emitted = new Map(files.map(({ fileName, source }) => [fileName, source]));
  assert.ok(files.every(({ type }) => type === 'asset'));
  assert.deepEqual([...emitted.keys()], [...(await readAssets(PACKAGE)).keys()]);
  assert.deepEqual(
    emitted.get(`${FOLDER}/LiberationSans-Regular.ttf`),
    await readFile(path.join(PACKAGE, 'standard_fonts/LiberationSans-Regular.ttf')),
  );
});

test('Der Entwicklungsserver liefert Schrift und Dekoder mit passendem Typ', async () => {
  const font = await request(`/${FOLDER}/LiberationSans-Regular.ttf`);
  const decoder = await request(`/${FOLDER}/openjpeg_nowasm_fallback.js?v=1`);

  assert.equal(font.headers.get('Content-Type'), 'font/ttf');
  assert.ok(font.body.length > 0);
  assert.equal(decoder.headers.get('Content-Type'), 'text/javascript');
  assert.ok(decoder.body.length > 0);
});

test('Andere Adressen gehen an den nächsten Teil des Entwicklungsservers', async () => {
  for (const url of [
    '/',
    '/src/main.tsx',
    `/${FOLDER}/fehlt.ttf`,
    `/${FOLDER}/../package.json`,
    undefined,
  ]) {
    const answer = await request(url);
    assert.equal(answer.passedOn, true, String(url));
    assert.equal(answer.body, undefined, String(url));
  }
});

test('Eine fehlende Datei bricht den Build ab', async () => {
  const folder = await mkdtemp(path.join(tmpdir(), 'pdfjs-assets-'));
  try {
    await writeFile(path.join(folder, 'package.json'), '{"version":"1.2.3"}');
    await writeFile(path.join(folder, 'LICENSE'), 'Lizenz');
    await mkdir(path.join(folder, 'standard_fonts'));
    await assert.rejects(readAssets(folder), /pdfjs-dist 1\.2\.3.*LiberationSans-Regular\.ttf/s);
  } finally {
    await rm(folder, { recursive: true });
  }
});
