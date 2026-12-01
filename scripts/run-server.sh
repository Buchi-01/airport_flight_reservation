#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [ ! -d out ]; then
    ./scripts/build.sh
fi
exec java -cp "out:lib/*" server.Server "$@"
