#!/usr/bin/env bash
# Tells the owner that an update is waiting for approval, and why.
#
# Usage: hold.sh <approval code> <version> <file with what's new>
set -euo pipefail
page="$GITHUB_SERVER_URL/$GITHUB_REPOSITORY/actions/workflows/flex.yml"
text="$(mktemp)"
{
  echo "**SmartTube $2 is waiting for your OK.** It brings something that could change how the app is built or what it may do:"
  echo
  cat "$3"
  echo
  echo "This is usually harmless, such as a newer library. Have someone look at the changes if you aren't sure:"
  echo "[SmartTube]($GITHUB_SERVER_URL/yuliskov/SmartTube/commit/$1), [SharedModules]($GITHUB_SERVER_URL/yuliskov/SharedModules/commits), [MediaServiceCore]($GITHUB_SERVER_URL/yuliskov/MediaServiceCore/commits)"
  echo
  echo "To let it through, open [Flex under Actions]($page), press **Run workflow** and enter this code: \`$1\`"
  echo
  echo "Until then your app keeps working as it is."
} > "$text"
cat "$text" >> "$GITHUB_STEP_SUMMARY"
echo "::warning::SmartTube $2 is waiting for approval"
bash "$(dirname "$0")/tell.sh" "hold-$1-$(sha256sum < "$3" | head -c 8)" "$text"
