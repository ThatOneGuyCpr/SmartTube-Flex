#!/usr/bin/env bash
# Fixes for SmartTube's own code, applied to the working copy right before a build and never committed.
# That way they can't hold up a SmartTube update: a fix that no longer fits is left out with a warning,
# which also happens once SmartTube has fixed the same thing.
#
# Usage: fixes.sh apply | undo
set -uo pipefail
cd "$(git rev-parse --show-toplevel)"

case "${1:-apply}" in
  apply)
    for fix in .github/flex/fixes/*.patch; do
      if git apply --check "$fix" 2>/dev/null && git apply --whitespace=nowarn "$fix"; then
        echo "Applied $(basename "$fix" .patch)"
      else
        echo "::warning::Left out $(basename "$fix" .patch): SmartTube's code has changed there"
      fi
    done ;;
  undo)
    for fix in .github/flex/fixes/*.patch; do
      git apply -R --check "$fix" 2>/dev/null && git apply -R --whitespace=nowarn "$fix"
    done
    true ;;
esac
