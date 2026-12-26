#!/usr/bin/env bash
# Fails the build if the app would pass for the official one or update from the wrong place.
set -euo pipefail
apk="$1"; version="$2"; code="$3"
id=io.github.thatoneguycpr.smarttubeflex
tools="$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -n 1)"
info="$("${tools}aapt2" dump badging "$apk")"
resources="$("${tools}aapt2" dump resources "$apk")"
manifest="$("${tools}aapt2" dump xmltree --file AndroidManifest.xml "$apk")"

need() { grep -qF -- "$2" <<< "$1" || { echo "::error::Missing from the app: $2"; exit 1; }; }
refuse() { ! grep -qF -- "$2" <<< "$1" || { echo "::error::Should not be in the app: $2"; exit 1; }; }

need "$info" "package: name='$id'"
need "$info" "versionCode='$code'"
need "$info" "versionName='$version'"
need "$info" "application-label:'SmartTube+'"
need "$resources" "SmartTube-Flex/releases/latest/download/flex.json"
refuse "$resources" "releases/download/latest/smarttube_"
need "$resources" "\"$id\""
refuse "$resources" '"org.smarttube.stable"'
refuse "$manifest" '"org.smarttube.stable"'
echo "App identity and update address are right"
