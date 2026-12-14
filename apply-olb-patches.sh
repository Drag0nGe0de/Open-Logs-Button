#!/usr/bin/env bash
# Applies every patch in ~/Downloads/patches to its matching branch and pushes.
# Run this from anywhere inside your Open-Logs-Button clone while on the
# 1.21.11 branch with a clean working tree.
#
#   chmod +x apply-olb-patches.sh
#   ./apply-olb-patches.sh
#
# Each patch file must be named after its branch, for example
# ~/Downloads/patches/1.21-1.21.1.patch applies to branch 1.21-1.21.1.

set -euo pipefail

PATCH_DIR="$HOME/Downloads/patches"
START_BRANCH="$(git rev-parse --abbrev-ref HEAD)"

if [ ! -d "$PATCH_DIR" ]; then
  echo "no patch directory at $PATCH_DIR"
  exit 1
fi

if ! git diff-index --quiet HEAD --; then
  echo "working tree is not clean, commit or stash first"
  exit 1
fi

shopt -s nullglob
PATCHES=("$PATCH_DIR"/*.patch)
if [ ${#PATCHES[@]} -eq 0 ]; then
  echo "no .patch files found in $PATCH_DIR"
  exit 1
fi

FAILED=()

for PATCH in "${PATCHES[@]}"; do
  NAME="$(basename "$PATCH" .patch)"
  if git show-ref --verify --quiet "refs/heads/$NAME"; then
    echo "=== applying $NAME.patch to branch $NAME ==="
    git checkout -q "$NAME"
  elif git show-ref --verify --quiet "refs/remotes/origin/$NAME"; then
    echo "=== creating local branch $NAME from origin/$NAME ==="
    git checkout -q -B "$NAME" "origin/$NAME"
  else
    echo "=== no branch named $NAME, skipping ==="
    FAILED+=("$NAME")
    continue
  fi
  if git apply --3way "$PATCH"; then
    git add -A
    git commit -q -m "Fix title screen anchor, SDL mouse buttons, and build files"
    git push origin "$NAME"
    echo "=== $NAME done ==="
  else
    echo "=== $NAME FAILED to apply, skipping ==="
    FAILED+=("$NAME")
    git checkout -q -- .
  fi
done

git checkout -q "$START_BRANCH"

if [ ${#FAILED[@]} -gt 0 ]; then
  echo "skipped or failed: ${FAILED[*]}"
  exit 1
fi

echo "all patches applied and pushed"
