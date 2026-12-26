#!/usr/bin/env bash
# Runs tests from FlexScreensTest on an Android TV emulator.
#
# Usage: TESTS="<names>" screens.sh <folder with both test apps> <folder for pictures and logs>
set -uo pipefail
apks="$1"; out="$2"; mkdir -p "$out"
bin="$ANDROID_HOME/cmdline-tools/latest/bin"
image="system-images;android-30;android-tv;x86"
export ANDROID_AVD_HOME="$HOME/avd"; mkdir -p "$ANDROID_AVD_HOME"
id=io.github.thatoneguycpr.smarttubeflex

echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm.rules
sudo udevadm control --reload-rules && sudo udevadm trigger --name-match=kvm
yes | "$bin/sdkmanager" "$image" "emulator" "platform-tools" > /dev/null
echo no | "$bin/avdmanager" create avd -n tv -k "$image" -d tv_1080p --force 2>&1 | tee "$out/avd.txt"
adb="$ANDROID_HOME/platform-tools/adb"
# The emulator trusts the key it finds when it starts, so there has to be one by then
mkdir -p "$HOME/.android"; [ -f "$HOME/.android/adbkey" ] || "$adb" keygen "$HOME/.android/adbkey"
"$adb" start-server
booted=
for try in 1 2 3; do # now and then it hangs while starting, and a fresh start gets past that
  "$ANDROID_HOME/emulator/emulator" -avd tv -no-window -no-audio -no-boot-anim -no-snapshot -wipe-data -gpu swiftshader_indirect -memory 2048 > "$out/emulator.txt" 2>&1 &
  for _ in $(seq 1 90); do # the connection can drop while it starts, so keep asking
    [ "$(timeout 10 "$adb" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && booted=1 && break 2
    sleep 2
  done
  pkill -9 -f qemu-system; pkill -9 -f emulator/emulator; "$adb" kill-server; sleep 3
done
[ -n "$booted" ] || { echo "::error::The emulator did not start"; exit 1; }
sleep 10
"$adb" shell settings put global window_animation_scale 0
"$adb" shell wm size | tee "$out/size.txt"; "$adb" shell wm density | tee -a "$out/size.txt"

"$adb" install -r -g "$apks/app.apk" || exit 1
"$adb" install -r -g "$apks/tests.apk" || exit 1
"$adb" logcat -c
# A stand-in for a backup made by a regular SmartTube
"$adb" shell appops set "$id" MANAGE_EXTERNAL_STORAGE allow
"$adb" shell appops set "$id" REQUEST_INSTALL_PACKAGES allow
backup="$RUNNER_TEMP/backup"; mkdir -p "$backup/data/org.smarttube.stable/Backup/shared_prefs"
echo '<map><string name="marker_from_smarttube">came-over</string></map>' > "$backup/data/org.smarttube.stable/Backup/shared_prefs/org.smarttube.stable_preferences.xml"
(cd "$backup" && zip -qr org.smarttube.stable_20261225-133514.zip data)
"$adb" shell mkdir -p /sdcard/Documents/SmartTubeBackup
"$adb" push "$backup/org.smarttube.stable_20261225-133514.zip" /sdcard/Documents/SmartTubeBackup/

failed=
run() {
  "$adb" shell am instrument -w -e class "com.liskovsoft.smartyoutubetv2.tv.flex.FlexScreensTest#$1" \
    "$id.test/androidx.test.runner.AndroidJUnitRunner" 2>&1
}

for test in $TESTS; do # apart, so that one crash doesn't hide the other
  [ "$test" = importBackup ] && continue
  echo "=== $test" | tee -a "$out/result.txt"
  run "$test" | tee "$RUNNER_TEMP/one.txt"; cat "$RUNNER_TEMP/one.txt" >> "$out/result.txt"
  grep -q "^OK (" "$RUNNER_TEMP/one.txt" && continue
  # YouTube can be slow to answer. A real bug fails twice, and the first try stays in the results.
  echo "=== $test, second try" | tee -a "$out/result.txt"
  run "$test" | tee "$RUNNER_TEMP/one.txt"; cat "$RUNNER_TEMP/one.txt" >> "$out/result.txt"
  if grep -q "^OK (" "$RUNNER_TEMP/one.txt"; then
    echo "::warning::$test only passed on its second try"
  else
    echo "::error::$test failed"
    failed=1
  fi
done

# The import ends the app, so what it did is checked from here
if [[ " $TESTS " = *" importBackup "* ]]; then
  prefs="shared_prefs/${id}_preferences.xml"
  "$adb" shell appops set "$id" MANAGE_EXTERNAL_STORAGE deny # it's asked for on the way
  run importBackup > "$out/import.txt"
  "$adb" shell run-as "$id" cat "$prefs" > "$out/import-prefs.txt"

  # Then once the way a person starts it
  "$adb" shell am force-stop "$id"
  "$adb" shell monkey -p "$id" -c android.intent.category.LEANBACK_LAUNCHER 1
  sleep 15
  echo "--- after opening it again" >> "$out/import-prefs.txt"
  "$adb" shell run-as "$id" cat "$prefs" >> "$out/import-prefs.txt"
  "$adb" exec-out screencap -p > "$out/90-cold-start.png"
  echo "=== importBackup" | tee -a "$out/result.txt"
  if [ "$(grep -c came-over "$out/import-prefs.txt")" = 2 ] && grep -q '"flex_font"' "$out/import-prefs.txt"; then
    echo "OK (import)" | tee -a "$out/result.txt"
  else
    echo "FAILED (import)" | tee -a "$out/result.txt"
    echo "::error::importBackup failed"
    failed=1
  fi
fi
"$adb" logcat -d > "$RUNNER_TEMP/full.txt"
grep -E "FATAL EXCEPTION|onPlayerError|ExoPlaybackException|HttpDataSource|Decoder init|AndroidRuntime|TestRunner|System.err|F DEBUG|Force finishing|Process $id|has died|am_crash|Forcing|Killing" "$RUNNER_TEMP/full.txt" | tail -n 500 > "$out/logcat.txt"
"$adb" exec-out run-as "$id" tar c -C files shots | tar x -C "$out"
[ -z "$failed" ]
