// Database role and user of the application (research R9, tasks.md T008).
//
// The application may never remove mandates or accounts and may only read and append to the
// change log and the security events, even in case of a programming error. TTL indexes are
// enforced by the server itself and need no remove privilege of the application.
//
// Idempotent: creates or updates the role `veraApp` and the user `vera_app` in database
// `vera`. The password comes from the environment variable MONGO_APP_PASSWORD (local only; in
// production the user authenticates with an X.509 client certificate, see README.md).
//
// Run with mongosh as an administrator, for example:
//   mongosh -u root -p ... --authenticationDatabase admin --file deploy/mongodb/app-role.js

const DATABASE = 'vera';
const ROLE = 'veraApp';
const USER = 'vera_app';

const appendOnly = ['find', 'insert'];
const noRemove = ['find', 'insert', 'update'];
const full = ['find', 'insert', 'update', 'remove'];
const maintenance = ['createCollection', 'createIndex', 'listIndexes'];

const collections = {
  mandates: noRemove,
  accounts: noRemove,
  change_log: appendOnly,
  security_events: appendOnly,
  sequences: noRemove,
  passkeys: full,
  login_throttles: full,
  known_devices: full,
  usage_limits: full,
  sessions: full,
  // Feature 002: codes and counters are never removed by the application; TTL indexes remove
  // ended codes and counters (data-model.md 002).
  invitations: noRemove,
  invitation_counter: noRemove,
  invitation_attempts: noRemove,
  // Feature 004 (research R2): the application sets deletion holds and requests their lifting,
  // approves retention runs and confirms holds after a restore, but never removes holds, creates
  // approvals, writes runs, observations or deletion records. Those belong to the separate
  // retention run (retention-role.js).
  deletion_holds: noRemove,
  retention_state: noRemove,
  retention_approvals: ['find', 'update'],
  retention_runs: ['find'],
  // Feature 005 (research R13): export jobs are created and updated, never removed; a TTL index
  // removes them.
  exports: noRemove,
  // Feature 006 (research R3, R11): the one organisation document is created and changed, never
  // removed; its change history is append-only and removed only by a TTL index.
  organisation: noRemove,
  organisation_history: appendOnly,
  // Which version each administrator checked after a change (R-19); kept, never removed.
  organisation_reviews: noRemove,
  // Feature 007 (research R4): downloaded versions of the bank sort code directory are stored
  // once and never changed; versions older than the previous one are removed.
  bank_directory_versions: ['find', 'insert', 'remove'],
  // Notices to the administrators about conspicuous changes (R-20): inserted and counted up, never
  // removed by the application (TTL index); confirmations per administrator are kept.
  bank_directory_notices: noRemove,
  bank_directory_reviews: noRemove,
  // Feature 009 (research R6, R7): the settings document is created and changed, never removed;
  // its change history and the record of created files are append-only and removed only by TTL
  // indexes; checks of the creditor details per person are kept.
  contribution_settings: noRemove,
  contribution_history: appendOnly,
  contribution_reviews: noRemove,
  contribution_runs: appendOnly,
  // Feature 010 (research R2): photos of positions are replaced and removed with their position or
  // mandate; the mandate itself is never removed.
  mandate_photos: full,
  // Feature 014 (research R10): reference values fetched by VERA itself; yields and states are
  // replaced, price issues are kept as history; nothing is removed.
  reference_yields: noRemove,
  reference_price_issues: noRemove,
  reference_status: noRemove,
  // Feature 020 (research R2, FR-006): closed versions of the insurance certificate are inserted
  // and read, and removed only with their mandate (erroneous creation, objection); never changed.
  mandate_versions: ['find', 'insert', 'remove'],
  // Feature 021 (research R3, FR-015): the PDF of a closed version is inserted with it, read and
  // removed only with the mandate; never changed.
  mandate_version_documents: ['find', 'insert', 'remove'],
  // Feature 023 (research R2): the details of a trusted person are created and changed by herself,
  // never removed by the application; removing them belongs to the deletion of accounts.
  trusted_person_details: noRemove,
  // Feature 036 (research R5): the profiles for printing and PDF, likewise.
  trusted_person_output_profiles: noRemove,
  // Feature 030 (research R6): letters of terminations are stored, replaced and removed with their
  // reference; the key maintenance encrypts them anew.
  mandate_letters: full,
  // Feature 044 (research R1): signed documents are stored and removed by their trusted person; the
  // key maintenance encrypts them anew.
  signed_documents: full,
  // Feature 025 (research R1, R10): drafts are saved, read and removed by their own account; the
  // application also removes them with an erroneously created mandate.
  mandate_drafts: full,
  // Feature 037 (research R3): templates of positions are created, changed and withdrawn, never
  // removed, because positions refer to them; their history is append-only and ends by a TTL index.
  position_templates: noRemove,
  position_template_history: appendOnly,
  // Feature 041 (research R2): published texts of the annexes prove which one a member received;
  // they are kept and can be neither changed nor removed.
  annex_texts: appendOnly,
  // Feature 046 (data-model.md): notices to the office refer to a mandate without its contents;
  // they change their state and end with the deletion of the mandate or by a TTL index.
  office_notices: full,
  // Feature 046 (research R10): queries of the office to a mandate, encrypted like its content; the
  // key maintenance, which inherits this role, encrypts them anew.
  mandate_queries: full,
  // Feature 048 (data-model.md): proposals for templates change their state, are removed when
  // withdrawn and end by a TTL index; assignments of positions to templates are replaced, lifted
  // and removed after their mandate. Neither holds contents of a mandate besides a title.
  position_template_proposals: full,
  position_assignments: full,
  // Feature 049 (data-model.md): transfers of mandates are offered and decided, never removed by
  // the application; a TTL index ends decided ones.
  mandate_transfers: noRemove,
  // Feature 050 (data-model.md): questions to the office are removed with their mandate when it is
  // deleted after an objection or as an erroneous creation; a TTL index ends the others.
  office_questions: full,
};

const privileges = Object.entries(collections).map(([collection, actions]) => ({
  resource: { db: DATABASE, collection },
  actions: [...actions, ...maintenance],
}));
privileges.push({ resource: { db: DATABASE, collection: '' }, actions: ['listCollections'] });

const vera = db.getSiblingDB(DATABASE);

if (vera.getRole(ROLE) === null) {
  vera.createRole({ role: ROLE, privileges, roles: [] });
} else {
  vera.updateRole(ROLE, { privileges, roles: [] });
}

const password = process.env.MONGO_APP_PASSWORD;
if (password !== undefined && password !== '') {
  if (vera.getUser(USER) === null) {
    vera.createUser({ user: USER, pwd: password, roles: [{ role: ROLE, db: DATABASE }] });
  } else {
    vera.updateUser(USER, { pwd: password, roles: [{ role: ROLE, db: DATABASE }] });
  }
}
