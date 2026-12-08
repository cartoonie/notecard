#!/bin/bash
# Throwaway: screenshots of the All Smiles theme on an emulator.
PKG=dev.ethan.notecard
THEME=${THEME:-42}
OUT=shots/t$THEME
mkdir -p $OUT
adb logcat -c
(adb logcat -v time > $OUT/logcat.txt 2>&1 &)
adb install -r app/build/outputs/apk/debug/app-debug.apk
cat > /tmp/app.xml <<'EOF'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <int name="theme" value="THEMEVAL" />
    <boolean name="seen_tut" value="true" />
    <boolean name="seen_friends_news" value="true" />
    <boolean name="secure" value="false" />
</map>
EOF
sed -i "s/THEMEVAL/$THEME/" /tmp/app.xml
adb push /tmp/app.xml /data/local/tmp/app.xml
adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs && cp /data/local/tmp/app.xml shared_prefs/app.xml'" || \
  adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs && cat > shared_prefs/app.xml'" < /tmp/app.xml
adb shell "run-as $PKG cat shared_prefs/app.xml"
adb shell settings put system screen_off_timeout 1800000
adb shell am start -n $PKG/.MainActivity
sleep 12
shot() { adb exec-out screencap -p > "$OUT/$1.png"; adb shell dumpsys meminfo dev.ethan.notecard | grep -E "TOTAL PSS|TOTAL:" | head -2 >> $OUT/mem.txt; echo "$1" >> $OUT/mem.txt; echo "shot $1"; }
tap_text() {
  for i in 1 2 3; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 && adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 && break
    sleep 1
  done
  XY=$(python3 - "$1" <<'PY'
import sys, re
want = sys.argv[1]
s = open('/tmp/ui.xml', encoding='utf-8').read()
for m in re.finditer(r'<node [^>]*>', s):
    n = m.group(0)
    t = re.search(r' text="([^"]*)"', n); c = re.search(r' content-desc="([^"]*)"', n)
    if (t and t.group(1) == want) or (c and c.group(1) == want):
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        x1, y1, x2, y2 = map(int, b.groups())
        print((x1 + x2) // 2, (y1 + y2) // 2); break
PY
)
  echo "tap '$1' at $XY"
  [ -n "$XY" ] && adb shell input tap $XY
}
shot 01_home_top
adb shell input swipe 540 1700 540 1000 600; sleep 2; shot 20_files_a
adb shell input swipe 540 1700 540 600 600; sleep 1; adb shell input swipe 540 1700 540 600 600; sleep 1; adb shell input swipe 540 1700 540 900 600; sleep 1; adb shell input swipe 540 1700 540 700 600; sleep 2; shot 24_front_b
for k in 1 2 3; do adb shell input swipe 540 1700 540 700 300; sleep 1; done; sleep 2; shot 26_front_d
tap_text "Sky Patrol · the game"; sleep 3; shot 30_game_title
adb shell input tap 540 1300; sleep 0.6; shot 31_game_slam
adb logcat -d | grep -iE "FATAL" | tail -40 > $OUT/log.txt
ls -la $OUT
