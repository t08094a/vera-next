/**
 * Changes data of the running stack for end-to-end tests of 040, where a test would have to wait for
 * years: the day a version was closed and the adopted prices.
 *
 * Runs `mongosh` inside the database container. The password stays there: the shell of the container
 * reads it from its own environment. Only for the local stack with invented data.
 */
import { execFileSync } from 'node:child_process';

/** Docker client by absolute path (Ubuntu runners and local installs), not via the search path. */
const DOCKER = '/usr/bin/docker';

/** Directories searched for docker: system directories only. */
const SAFE_PATH = '/usr/local/bin:/usr/bin:/bin';

/** Pattern of a public ID. */
const ID = /^[\w-]{22}$/;

/** Prices of one month as stored after an adoption (014 data-model.md). */
export interface PriceIssue {
  /** Month of the issue as `JJJJ-MM`. */
  readonly month: string;
  /** When it was adopted, as ISO time. */
  readonly adoptedAt: string;
  /** The price of each grain in euros per dt. */
  readonly price: string;
}

/**
 * Runs a script in the database `vera`.
 *
 * @param script the script
 * @returns its output
 */
function run(script: string): string {
  return execFileSync(
    DOCKER,
    [
      'compose',
      'exec',
      '-T',
      'mongodb',
      'sh',
      '-c',
      'mongosh --quiet --norc "mongodb://root:$MONGO_INITDB_ROOT_PASSWORD@localhost:27017/vera?authSource=admin&directConnection=true" --file /dev/stdin',
    ],
    {
      cwd: new URL('../../..', import.meta.url),
      encoding: 'utf8',
      env: { ...process.env, PATH: SAFE_PATH },
      input: script,
    },
  );
}

/**
 * Moves the closing of the last closed version of a mandate to another time.
 *
 * @param mandateId the mandate
 * @param closedAt the time as ISO time
 */
export function moveClosing(mandateId: string, closedAt: string): void {
  if (!ID.test(mandateId)) {
    throw new Error('not a public ID');
  }
  const output = run(`
    const last = db.mandate_versions
      .find({ mandateId: ${JSON.stringify(mandateId)}, closedAt: { $exists: true } })
      .sort({ number: -1 }).limit(1).toArray()[0];
    const result = db.mandate_versions.updateOne(
      { _id: last._id }, { $set: { closedAt: new Date(${JSON.stringify(closedAt)}) } });
    print('matched ' + result.matchedCount);
  `);
  if (!output.includes('matched 1')) {
    throw new Error('no closed version changed');
  }
}

/**
 * Stores adopted prices for grain, all kinds at the same price.
 *
 * @param issues the prices
 */
export function storePrices(issues: readonly PriceIssue[]): void {
  const documents = issues.map(
    ({ month, adoptedAt, price }) => `{
      _id: ${JSON.stringify(month)}, issueMonth: ${JSON.stringify(month)}, calendarWeek: 48,
      prices: Object.fromEntries(['WHEAT_BREAD', 'MALTING_BARLEY', 'FEED_BARLEY', 'GRAIN_MAIZE']
        .map((row) => [row, ${JSON.stringify(price)}])),
      adoptedAt: new Date(${JSON.stringify(adoptedAt)}) }`,
  );
  run(`db.reference_price_issues.insertMany([${documents.join(',')}]);`);
}

/**
 * Removes the prices of a test, so that other tests see none.
 *
 * @param months the months of the prices
 */
export function removePrices(months: readonly string[]): void {
  run(`db.reference_price_issues.deleteMany({ _id: { $in: ${JSON.stringify(months)} } });`);
}
