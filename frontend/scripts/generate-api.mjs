/**
 * Generates the TypeScript types of the HTTP interface from the contract
 * `specs/001-mandatsverwaltung/contracts/openapi.yaml` (tasks.md T007).
 *
 * Usage: `node scripts/generate-api.mjs` writes `src/shared/api/schema.d.ts`;
 * `node scripts/generate-api.mjs --check` fails if that file is missing or outdated, so the
 * frontend cannot drift from the contract unnoticed.
 */
import { readFile, writeFile, mkdir } from 'node:fs/promises';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import openapiTS, { astToString } from 'openapi-typescript';

const CONTRACT = new URL(
  '../../specs/001-mandatsverwaltung/contracts/openapi.yaml',
  import.meta.url,
);
const TARGET = fileURLToPath(new URL('../src/shared/api/schema.d.ts', import.meta.url));
const HEADER =
  '/* Generated from specs/001-mandatsverwaltung/contracts/openapi.yaml by\n' +
  ' * scripts/generate-api.mjs. Do not edit; run `npm run generate:api`. */\n\n';

/**
 * Renders the contract as TypeScript declarations.
 *
 * @returns {Promise<string>} the complete file content
 */
async function render() {
  const ast = await openapiTS(CONTRACT);
  return HEADER + astToString(ast);
}

/**
 * Reads the current generated file.
 *
 * @returns {Promise<string | undefined>} its content, or undefined if it does not exist
 */
async function readCurrent() {
  try {
    return await readFile(TARGET, 'utf8');
  } catch (error) {
    if (error instanceof Error && 'code' in error && error.code === 'ENOENT') {
      return undefined;
    }
    throw error;
  }
}

const expected = await render();
if (process.argv.includes('--check')) {
  if ((await readCurrent()) !== expected) {
    console.error('src/shared/api/schema.d.ts is outdated. Run: npm run generate:api');
    process.exitCode = 1;
  }
} else {
  await mkdir(dirname(TARGET), { recursive: true });
  await writeFile(TARGET, expected, 'utf8');
  console.log('Wrote src/shared/api/schema.d.ts');
}
