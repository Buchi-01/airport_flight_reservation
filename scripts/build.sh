#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p out
javac -cp "lib/*" -d out common/*.java server/*.java client/*.java
echo "Build succeeded. Output written to out/"
