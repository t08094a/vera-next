/**
 * Calls the maintenance tool of the running stack for end-to-end tests of 002 (US5).
 *
 * Runs `setup-code` inside the application container with `docker compose exec` and reads the
 * code from its output (docs/operations/maintenance.md). Only for a stack started with
 * `VERA_SEED=none` and the local maintenance user.
 */
import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';

/**
 * Reads the password of the local maintenance user from `.env` (invented local secret).
 *
 * @returns the password
 */
function maintenancePassword(): string {
  const env = readFileSync(new URL('../../../.env', import.meta.url), 'utf8');
  const line = env.split('\n').find((entry) => entry.startsWith('MONGO_MAINTENANCE_PASSWORD='));
  if (line === undefined) {
    throw new Error('MONGO_MAINTENANCE_PASSWORD fehlt in .env');
  }
  return line.slice('MONGO_MAINTENANCE_PASSWORD='.length);
}

/** Docker client by absolute path (Ubuntu runners and local installs), not via the search path. */
const DOCKER = '/usr/bin/docker';

/** Directories searched for docker: system directories only. */
const SAFE_PATH = '/usr/local/bin:/usr/bin:/bin';

/** Pattern of a code in the output. */
const CODE = /[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}/;

/**
 * Creates a setup code with the maintenance tool.
 *
 * @param args further arguments of the tool, default `setup-code`
 * @returns the output of the tool
 */
export function maintenance(args: readonly string[] = ['setup-code']): string {
  return execFileSync(
    DOCKER,
    [
      'compose',
      'exec',
      '-T',
      // Name only: docker takes the value from the environment below, so the password never
      // appears in the command line or in the message of a failed call.
      '-e',
      'VERA_MAINTENANCE_MONGODB_URI',
      'app',
      'java',
      '-cp',
      '/app/vera-next.jar',
      '-Dloader.main=de.vera.next.maintenance.MaintenanceApplication',
      'org.springframework.boot.loader.launch.PropertiesLauncher',
      ...args,
    ],
    // Fixed search path, so no writable directory of the environment decides which docker runs.
    {
      encoding: 'utf8',
      cwd: '..',
      env: {
        ...process.env,
        PATH: SAFE_PATH,
        VERA_MAINTENANCE_MONGODB_URI: `mongodb://vera_maintenance:${maintenancePassword()}@mongodb:27017/vera?authSource=vera&directConnection=true`,
      },
    },
  );
}

/**
 * Creates a setup code.
 *
 * @returns the code in blocks
 */
export function setupCode(): string {
  const match = CODE.exec(maintenance());
  if (match === null) {
    throw new Error('setup-code returned no code');
  }
  return match[0];
}
