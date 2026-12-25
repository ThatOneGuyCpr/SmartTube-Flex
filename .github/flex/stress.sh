#!/usr/bin/env bash
# Presses random remote control buttons on an Android TV emulator and collects crashes.
set -uo pipefail
out="$1"; mkdir -p "$out"
apks=smarttubetv/build/outputs/apk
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

"$adb" install -r -g "$(ls $apks/stflex/debug/*_x86.apk)" || exit 1
"$adb" install -r -g "$(ls $apks/androidTest/stflex/debug/*.apk)" || exit 1
"$adb" root > /dev/null; sleep 5; "$adb" wait-for-device
"$adb" logcat -G 16M; "$adb" logcat -c
"$adb" logcat -v threadtime '*:W' > "$out/full.txt" 2>/dev/null &
"$adb" shell settings put global transition_animation_scale 0
# made-up history first, by way of the test that fills home
"$adb" shell am instrument -w -e class "com.liskovsoft.smartyoutubetv2.tv.flex.FlexScreensTest#menuEdits" "$id.test/androidx.test.runner.AndroidJUnitRunner" > "$out/first.txt" 2>&1
case "$SEED" in # different setups
  22) prefs='<boolean name="flex_side_menu" value="true" /><int name="flex_banner_video" value="1" />';;
  33) prefs='<int name="flex_banner_video" value="2" /><boolean name="flex_card_outline" value="false" />';;
  *) prefs='';;
esac
if [ -n "$prefs" ]; then
  "$adb" shell am force-stop "$id"
  f="/data/data/$id/shared_prefs/${id}_preferences.xml"
  "$adb" pull "$f" p.xml; sed -i "s#</map>#$prefs</map>#" p.xml; "$adb" push p.xml /data/local/tmp/p.xml; "$adb" shell "cat /data/local/tmp/p.xml > $f"
fi
"$adb" shell monkey -p "$id" -c android.intent.category.LEANBACK_LAUNCHER 1; sleep 12
for round in 1 2 3 4; do
  timeout 600 "$adb" shell monkey -p "$id" -c android.intent.category.LEANBACK_LAUNCHER -s "$((SEED * 10 + round))" --throttle 130 \
    --pct-touch 0 --pct-motion 0 --pct-trackball 0 --pct-rotation 0 --pct-pinchzoom 0 --pct-flip 0 --pct-permission 0 \
    --pct-nav 62 --pct-majornav 30 --pct-syskeys 3 --pct-appswitch 5 --pct-anyevent 0 \
    --ignore-crashes --ignore-timeouts --ignore-security-exceptions --monitor-native-crashes -v 3500 > "$out/monkey-$round.txt" 2>&1
  "$adb" exec-out screencap -p > "$out/after-$round.png"
  "$adb" shell dumpsys meminfo "$id" | grep -E "TOTAL|Activities|Views" > "$out/memory-$round.txt"
  "$adb" shell input keyevent 4; "$adb" shell input keyevent 4; sleep 2
done
"$adb" shell ls /data/anr /data/tombstones > "$out/anr-list.txt"
for f in $("$adb" shell ls /data/anr | tr -d '\r' | tail -3); do "$adb" shell cat "/data/anr/$f" | head -c 60000 > "$out/anr-$f.txt"; done
grep -E "AndroidRuntime|ANR in|Fatal signal|F DEBUG|leaked|IllegalState|NullPointer|System.err|StrictMode" "$out/full.txt" | tail -n 4000 > "$out/problems.txt"
cp "$ANDROID_HOME/../dev/null" /dev/null 2>/dev/null; gzip -f "$out/full.txt" || true
grep -h -E "CRASH|ANR|NOT RESPONDING" "$out"/monkey-*.txt | sort | uniq -c
exit 0
