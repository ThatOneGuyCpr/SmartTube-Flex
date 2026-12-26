#!/usr/bin/env bash
# Brings the newest SmartTube release into Flex as one commit on the current branch.
#
# Usage: sync.sh [release|latest]
#   release  up to the last commit where SmartTube raised its version (default)
#   latest   everything on SmartTube's master, released or not
#
# .github/flex/upstream holds the SmartTube commit Flex already contains.
# SmartTube's own .github folder is ignored: the token that GitHub gives this job
# may not push workflow changes, and Flex has its own workflow.
set -euo pipefail

#
# TARGET, if set, is the exact SmartTube commit to take. The jobs that follow the first one use it,
# so that all of them work on the same thing.
mode="${1:-release}"
url="${UPSTREAM_URL:-https://github.com/yuliskov/SmartTube.git}"
state=.github/flex/upstream
out="${GITHUB_OUTPUT:-/dev/null}"

git fetch --quiet --no-tags "$url" +master:refs/flex/upstream
base="$(cat "$state")"
if [ -n "${TARGET:-}" ]; then
  [[ "$TARGET" =~ ^[0-9a-f]{40}$ ]] && git merge-base --is-ancestor "$TARGET" refs/flex/upstream || {
    echo "::error::$TARGET isn't a SmartTube commit"; exit 1; }
  target="$TARGET"
elif [ "$mode" = latest ]; then
  target="$(git rev-parse refs/flex/upstream)"
else
  target="$(git log -1 --format=%H -G'^[[:space:]]*versionCode [0-9]' refs/flex/upstream -- smarttubetv/build.gradle)"
fi
[ -n "$target" ] || { echo "::error::Found no SmartTube release commit"; exit 1; }
echo "target=$target" >> "$out"

# SmartTube has rewritten its history before, so the old commit may be missing.
if ! git cat-file -e "$base^{commit}" 2>/dev/null; then
  git fetch --quiet --no-tags "$url" "$base" || {
    echo "::error::SmartTube rewrote its history and $base is gone. Sync by hand."; exit 1; }
fi

if git merge-base --is-ancestor "$target" "$base"; then
  echo "Already up to date with SmartTube ($base)"
  echo "changed=false" >> "$out"
  exit 0
fi

# Same commit, but with Flex's .github folder in place of SmartTube's.
own="$(git rev-parse HEAD:.github)"
with_own_github() {
  local index tree
  index="$(mktemp -u)"
  GIT_INDEX_FILE="$index" git read-tree "$1"
  GIT_INDEX_FILE="$index" git rm -r --cached --quiet --ignore-unmatch .github
  GIT_INDEX_FILE="$index" git read-tree --prefix=.github/ "$own"
  tree="$(GIT_INDEX_FILE="$index" git write-tree)"
  rm -f "$index"
  git commit-tree "$tree" -m "sync helper"
}
old="$(with_own_github "$base")"
new="$(with_own_github "$target")"

if ! result="$(git merge-tree --write-tree --name-only --merge-base="$old" HEAD "$new")"; then
  echo "$result"
  echo "::error::SmartTube changed something Flex also changed. Nothing was updated; the last good release stays up."
  exit 1
fi

version="$(git show "$target:smarttubetv/build.gradle" | sed -n 's/^[[:space:]]*versionName "\(.*\)"/\1/p' | head -n 1)"
git read-tree -m -u HEAD "$(head -n 1 <<< "$result")"
echo "$target" > "$state"
git add "$state"
{
  echo "Update to SmartTube $version"
  echo
  # A space after @ keeps GitHub from notifying people named in SmartTube's commits.
  git log --no-merges --format='- %s' "$base..$target" | sed 's/@/@ /g' | awk 'NR <= 40'
} | git commit --quiet --file=-
echo "Updated to SmartTube $version ($target)"
echo "changed=true" >> "$out"
