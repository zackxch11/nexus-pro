#!/usr/bin/env bash
set -euo pipefail
REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
mkdir -p "$REPO_ROOT/dist/android"
cd "$REPO_ROOT/android"
gradle assembleDebug assembleRelease
cp app/build/outputs/apk/debug/*.apk "$REPO_ROOT/dist/android/"
cp app/build/outputs/apk/release/*.apk "$REPO_ROOT/dist/android/"
echo "Android APKs built into $REPO_ROOT/dist/android/"
