// Health check and one-time setup of the local single-node replica set (research R8, R14).
//
// Transactions in MongoDB need a replica set. This script initiates it on first use, waits
// until the node is primary and then applies the roles (app-role.js, maintenance-role.js, retention-role.js). It exits with
// code 1 while the node is not ready, so Docker Compose and the tests can poll it.

const REPLICA_SET = 'rs0';
const MEMBER = 'localhost:27017';

try {
  rs.status();
} catch (error) {
  if (error.codeName !== 'NotYetInitialized') {
    throw error;
  }
  rs.initiate({ _id: REPLICA_SET, members: [{ _id: 0, host: MEMBER }] });
  quit(1);
}

if (!db.hello().isWritablePrimary) {
  quit(1);
}

load('/deploy/mongodb/app-role.js');
load('/deploy/mongodb/maintenance-role.js');
load('/deploy/mongodb/retention-role.js');
