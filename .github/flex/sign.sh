#!/usr/bin/env bash
# Signs the finished apps. Runs apart from the build, so that SmartTube's code is never near the key.
#
# Usage: KEY=… KEY_PASSWORD=… sign.sh <folder with unsigned apps> <folder for signed apps>
set -euo pipefail
from="$1"; to="$2"; mkdir -p "$to"
# The public fingerprint of Flex's key. Android refuses updates signed with any other.
expected=dbec1c45e8cab20e9d4bcf7163b4ba5bd8ad4ff7b1d8572b2cbb0e96300c31d0
tools="$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -n 1)"

key="$(mktemp)"
trap 'rm -f "$key"' EXIT
printf '%s' "$KEY" | tr -d '[:space:]' | base64 --decode > "$key"
alias="$(keytool -list -keystore "$key" -storetype PKCS12 -storepass:env KEY_PASSWORD | grep PrivateKeyEntry | head -n 1 | cut -d, -f1)"
[ -n "$alias" ] || { echo "::error::FLEX_KEY holds no private key"; exit 1; }

for apk in "$from"/*.apk; do
  out="$to/$(basename "$apk")"
  "${tools}zipalign" -f -p 4 "$apk" "$out"
  "${tools}apksigner" sign --ks "$key" --ks-type PKCS12 --ks-key-alias "$alias" --ks-pass env:KEY_PASSWORD \
    --v3-signing-enabled false --v4-signing-enabled false "$out"
  "${tools}apksigner" verify --print-certs "$out" | grep -q "certificate SHA-256 digest: $expected" || {
    echo "::error::$(basename "$apk") isn't signed with Flex's key"; exit 1; }
  echo "Signed $(basename "$apk")"
done
