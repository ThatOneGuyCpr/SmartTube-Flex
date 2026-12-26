#!/usr/bin/env bash
# Leaves the owner a comment on the current commit, which GitHub also sends as a notification.
# The same thing is only said once.
#
# Usage: tell.sh <key> <file with the text>
set -euo pipefail
mark="<!-- flex:$1 -->"
place="repos/$GITHUB_REPOSITORY/commits/$GITHUB_SHA/comments"
if gh api --paginate "$place" --jq '.[].body' | grep -qF -- "$mark"; then
  echo "Already said"
  exit 0
fi
{ echo "$mark"; echo "@$GITHUB_REPOSITORY_OWNER"; echo; cat "$2"; } > "$2.full"
gh api "$place" -F body=@"$2.full" --jq '.html_url'
