/**
 * Fixed invitation codes of the end-to-end tests of 002, seeded by the local seeder
 * (VERA_SEED_INVITATION_CODES). Invented values for local tests only; they are valid only on an
 * instance with profile `local` and its own key. Printed comma-separated when run with Node.
 */
export const INVITATION_CODES = Object.freeze({
  /** US2-1: complete account creation. */
  create: 'E2EA-AAAA-AAA2',
  /** US2-3: correct code after wrong ones. */
  throttle: 'E2EA-AAAA-AAA3',
  /** US2-5: abort keeps the code valid. */
  abort: 'E2EA-AAAA-AAA4',
  /** US3-2: account to approve. */
  approve: 'E2EA-AAAA-AAA5',
  /** US3-3: account to reject. */
  reject: 'E2EA-AAAA-AAA6',
  /** US4: waiting account. */
  waiting: 'E2EA-AAAA-AAA7',
  /** US6: account that gets the role of an administrator. */
  roles: 'E2EA-AAAA-AAA8',
});

if (import.meta.url === `file://${process.argv[1]}`) {
  process.stdout.write(Object.values(INVITATION_CODES).join(','));
}
