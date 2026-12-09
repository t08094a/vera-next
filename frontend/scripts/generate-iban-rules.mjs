/**
 * Generates the IBAN rules of the form from the one table of the server,
 * `backend/src/main/resources/iban/sepa-countries.json` (007 research R2, FR-002).
 *
 * Usage: `node scripts/generate-iban-rules.mjs` writes `src/shared/format/ibanRules.generated.ts`;
 * `node scripts/generate-iban-rules.mjs --check` fails if that file is missing or outdated, so
 * form and server cannot drift apart unnoticed.
 */
import { readFile, writeFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { format, resolveConfig } from 'prettier';

const SOURCE = new URL(
  '../../backend/src/main/resources/iban/sepa-countries.json',
  import.meta.url,
);
const TARGET = fileURLToPath(
  new URL('../src/shared/format/ibanRules.generated.ts', import.meta.url),
);
const HEADER =
  '/* Generated from backend/src/main/resources/iban/sepa-countries.json by\n' +
  ' * scripts/generate-iban-rules.mjs. Do not edit; run `npm run generate:iban`. */\n\n';

/**
 * Renders the table as a formatted TypeScript module.
 *
 * @returns {Promise<string>} the complete file content
 */
async function render() {
  const table = JSON.parse(await readFile(SOURCE, 'utf8'));
  const rules = Object.fromEntries(
    table.countries.map((rule) => [rule.country, { length: rule.length, bban: rule.bban }]),
  );
  const source =
    HEADER +
    "import type { CountryRule } from './ibanRuleTypes';\n\n" +
    '/** IBAN rules of the SEPA countries by country code. */\n' +
    'export const IBAN_RULES: Readonly<Record<string, CountryRule>> = ' +
    JSON.stringify(rules) +
    ';\n';
  const options = (await resolveConfig(TARGET)) ?? {};
  return format(source, { ...options, filepath: TARGET });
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
    console.error(
      'src/shared/format/ibanRules.generated.ts is outdated. Run: npm run generate:iban',
    );
    process.exitCode = 1;
  }
} else {
  await writeFile(TARGET, expected, 'utf8');
  console.log('Wrote src/shared/format/ibanRules.generated.ts');
}
