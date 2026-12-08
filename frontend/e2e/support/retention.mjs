/**
 * Starts the retention process of the running stack for end-to-end tests of 004 (tasks.md T039).
 *
 * Runs `RetentionApplication` as a process of its own inside the application container with
 * `docker compose exec`, connected with the role `veraRetention` (user `vera_retention`, password
 * `MONGO_RETENTION_PASSWORD` from `.env`, an invented local secret). The web application has no
 * trigger for the run (contracts/modules.md). `VERA_SEED=none` keeps the local test data out of
 * the process. Run with Node, the arguments are passed on: `npm run retention:run` or
 * `node e2e/support/retention.mjs status`.
 */
import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';

/** Docker client by absolute path (Ubuntu runners and local installs), not via the search path. */
const DOCKER = '/usr/bin/docker';

/** Directories searched for docker: system directories only. */
const SAFE_PATH = '/usr/local/bin:/usr/bin:/bin';

/**
 * Reads the password of the local retention user from `.env`.
 *
 * @returns {string} the password
 */
function retentionPassword() {
  const env = readFileSync(new URL('../../../.env', import.meta.url), 'utf8');
  const line = env.split('\n').find((entry) => entry.startsWith('MONGO_RETENTION_PASSWORD='));
  if (line === undefined) {
    throw new Error('MONGO_RETENTION_PASSWORD fehlt in .env');
  }
  return line.slice('MONGO_RETENTION_PASSWORD='.length);
}

/**
 * Runs one command of the retention process.
 *
 * @param {readonly string[]} args `run`, `status` or `restored`, default `run`
 * @returns {string} the output of the process
 */
export function retention(args = ['run']) {
  return execFileSync(
    DOCKER,
    [
      'compose',
      'exec',
      '-T',
      // Name only: docker takes the value from the environment below, so the password never
      // appears in the command line or in the message of a failed call.
      '-e',
      'VERA_RETENTION_MONGODB_URI',
      '-e',
      'VERA_SEED=none',
      'app',
      'java',
      '-cp',
      '/app/vera-next.jar',
      '-Dloader.main=de.vera.next.retention.RetentionApplication',
      'org.springframework.boot.loader.launch.PropertiesLauncher',
      ...args,
    ],
    // Fixed search path, so no writable directory of the environment decides which docker runs.
    {
      encoding: 'utf8',
      cwd: new URL('../../..', import.meta.url),
      env: {
        ...process.env,
        PATH: SAFE_PATH,
        VERA_RETENTION_MONGODB_URI: `mongodb://vera_retention:${retentionPassword()}@mongodb:27017/vera?authSource=vera&directConnection=true`,
      },
    },
  );
}

if (import.meta.url === `file://${process.argv[1]}`) {
  const args = process.argv.slice(2);
  process.stdout.write(retention(args.length === 0 ? ['run'] : args));
}
