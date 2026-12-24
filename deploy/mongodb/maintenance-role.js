// Database role and user of the maintenance tool of the operator (research R7, FR-046, FR-055).
//
// The tool re-encrypts mandates and the values of the change log after a compromised key and
// ends sessions. It needs everything the application may do and, in addition, may update the
// change log, which the application may only read and append to (research R9). It may still not
// remove mandates, accounts, change log entries or security events.
//
// Idempotent: creates or updates the role `veraMaintenance` and, if MONGO_MAINTENANCE_PASSWORD
// is set, the user `vera_maintenance` in database `vera`. Locally the user has a password; in
// production it authenticates with its own X.509 client certificate and is used only for the
// documented maintenance (docs/operations, deploy/mongodb/README.md). Run after app-role.js.

const MAINTENANCE_DATABASE = 'vera';
const MAINTENANCE_ROLE = 'veraMaintenance';
const MAINTENANCE_USER = 'vera_maintenance';

const maintenanceDb = db.getSiblingDB(MAINTENANCE_DATABASE);
const maintenancePrivileges = [
  {
    resource: { db: MAINTENANCE_DATABASE, collection: 'change_log' },
    actions: ['find', 'update'],
  },
  // Feature 020: the key maintenance re-encrypts the closed versions with the new data key.
  {
    resource: { db: MAINTENANCE_DATABASE, collection: 'mandate_versions' },
    actions: ['find', 'update'],
  },
  // Feature 021: the key maintenance re-encrypts the stored PDFs of the versions.
  {
    resource: { db: MAINTENANCE_DATABASE, collection: 'mandate_version_documents' },
    actions: ['find', 'update'],
  },
  // Feature 025 (research R2): the key maintenance re-encrypts the drafts with new data keys.
  {
    resource: { db: MAINTENANCE_DATABASE, collection: 'mandate_drafts' },
    actions: ['find', 'update'],
  },
];
const inherited = [{ role: 'veraApp', db: MAINTENANCE_DATABASE }];

if (maintenanceDb.getRole(MAINTENANCE_ROLE) === null) {
  maintenanceDb.createRole({
    role: MAINTENANCE_ROLE,
    privileges: maintenancePrivileges,
    roles: inherited,
  });
} else {
  maintenanceDb.updateRole(MAINTENANCE_ROLE, {
    privileges: maintenancePrivileges,
    roles: inherited,
  });
}

const maintenancePassword = process.env.MONGO_MAINTENANCE_PASSWORD;
if (maintenancePassword !== undefined && maintenancePassword !== '') {
  const roles = [{ role: MAINTENANCE_ROLE, db: MAINTENANCE_DATABASE }];
  if (maintenanceDb.getUser(MAINTENANCE_USER) === null) {
    maintenanceDb.createUser({ user: MAINTENANCE_USER, pwd: maintenancePassword, roles });
  } else {
    maintenanceDb.updateUser(MAINTENANCE_USER, { pwd: maintenancePassword, roles });
  }
}
