#!/bin/bash
# Entry point of the local MongoDB container (research R14).
#
# A replica set with authentication needs a key file shared by its members. For the local
# single node it is generated at every start, readable only by the mongodb user, and then the
# image's regular entry point takes over.
set -euo pipefail

KEY_FILE=/data/keyfile
head -c 756 /dev/urandom | base64 -w 0 > "$KEY_FILE"
chmod 400 "$KEY_FILE"
chown mongodb:mongodb "$KEY_FILE"

exec docker-entrypoint.sh "$@"
