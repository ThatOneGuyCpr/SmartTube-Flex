#!/usr/bin/env bash
# Puts the two apps that screens.sh needs into a folder.
#
# Usage: test-apps.sh <folder>
set -euo pipefail
mkdir -p "$1"
cp smarttubetv/build/outputs/apk/stflex/debug/*_x86.apk "$1/app.apk"
cp smarttubetv/build/outputs/apk/androidTest/stflex/debug/*.apk "$1/tests.apk"
