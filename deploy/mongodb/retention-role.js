// Database role and user of the retention run (feature 004, research R1, R2, ADR 0010).
//
// The retention run is a separate process without a web server, started daily by the platform's
// scheduler. It is the only component that may remove change log entries of mandates, deletion
// records and lifted deletion holds. It may not remove mandates (a tombstone keeps the mandate
// number, research R6), may only append to the security events (TTL removes them, research R9)
// and has no access to accounts, sessions or other data of the identity module.
//
// Idempotent: creates or updates the role `veraRetention` and, if MONGO_RETENTION_PASSWORD is
// set, the user `vera_retention` in database `vera`. Locally the user has a password; in
// production it authenticates with its own X.509 client certificate (deploy/mongodb/README.md).
// The web application never connects with this user. Run after app-role.js.

const RETENTION_DATABASE = 'vera';
const RETENTION_ROLE = 'veraRetention';
const RETENTION_USER = 'vera_retention';

const retentionIndexActions = ['createCollection', 'createIndex', 'listIndexes'];
const retentionCollections = {
  mandates: ['find', 'update'],
  change_log: ['find', 'update', 'remove'],
  security_events: ['find', 'insert'],
  sequences: ['find'],
  deletion_holds: ['find', 'update', 'remove'],
  retention_approvals: ['find', 'insert', 'update', 'remove'],
  retention_state: ['find', 'insert', 'update'],
  retention_observations: ['find', 'insert', 'update', 'remove'],
  retention_runs: ['find', 'insert', 'update', 'remove'],
  deletion_records: ['find', 'insert', 'remove'],
  // Feature 010 (FR-031): photos are removed when a mandate is reduced or erased.
  mandate_photos: ['find', 'remove'],
  // Feature 020 (FR-014): versions are reduced like the mandate and erased with it.
  mandate_versions: ['find', 'update', 'remove'],
  // Feature 021 (FR-015): the PDF stays at the reduction and is erased with the mandate.
  mandate_version_documents: ['find', 'remove'],
  // Feature 030 (FR-030): letters of terminations stay at the reduction and are erased with the
  // mandate.
  mandate_letters: ['find', 'remove'],
  // Feature 044 (FR-040, FR-041): signed documents without retention duty are removed when a
  // mandate is reduced, all others when it is erased.
  signed_documents: ['find', 'remove'],
  // Feature 025 (FR-011): drafts are removed when their mandate is reduced, restricted or erased.
  mandate_drafts: ['find', 'remove'],
  // Feature 046 (FR-024): queries of the office are removed when their mandate is reduced or erased.
  mandate_queries: ['find', 'remove'],
};

// The retention process starts the same application context as the web application without web
// server. Its start-up only ensures indexes of the other modules; for their collections the role
// may manage indexes but neither read nor change documents.
const indexOnlyCollections = [
  'accounts',
  'passkeys',
  'login_throttles',
  'known_devices',
  'usage_limits',
  'sessions',
  'invitations',
  'invitation_counter',
  'invitation_attempts',
];

const retentionPrivileges = Object.entries(retentionCollections).map(([collection, actions]) => ({
  resource: { db: RETENTION_DATABASE, collection },
  actions: [...actions, ...retentionIndexActions],
}));
indexOnlyCollections.forEach((collection) =>
  retentionPrivileges.push({
    resource: { db: RETENTION_DATABASE, collection },
    actions: retentionIndexActions,
  }),
);
retentionPrivileges.push({
  resource: { db: RETENTION_DATABASE, collection: '' },
  actions: ['listCollections'],
});

const retentionDb = db.getSiblingDB(RETENTION_DATABASE);

if (retentionDb.getRole(RETENTION_ROLE) === null) {
  retentionDb.createRole({ role: RETENTION_ROLE, privileges: retentionPrivileges, roles: [] });
} else {
  retentionDb.updateRole(RETENTION_ROLE, { privileges: retentionPrivileges, roles: [] });
}

const retentionPassword = process.env.MONGO_RETENTION_PASSWORD;
if (retentionPassword !== undefined && retentionPassword !== '') {
  const roles = [{ role: RETENTION_ROLE, db: RETENTION_DATABASE }];
  if (retentionDb.getUser(RETENTION_USER) === null) {
    retentionDb.createUser({ user: RETENTION_USER, pwd: retentionPassword, roles });
  } else {
    retentionDb.updateUser(RETENTION_USER, { pwd: retentionPassword, roles });
  }
}
