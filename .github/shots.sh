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
adb shell input swipe 540 1700 540 1000 600; sleep 2; shot 21_files_b
adb shell input swipe 540 1700 540 900 600; sleep 2; shot 22_files_c
adb shell input swipe 540 1700 540 900 600; sleep 2; shot 23_front_a
adb shell input swipe 540 1700 540 900 600; sleep 2; shot 24_front_b
adb shell input swipe 540 1700 540 900 600; sleep 2; shot 25_front_c
adb shell input swipe 540 1700 540 900 600; sleep 2; shot 26_front_d
tap_text "Sky Patrol · the game"; sleep 3; shot 30_game_title
adb shell input tap 540 1300; sleep 2.5; shot 31_game_slam
adb shell input swipe 540 1500 300 1100 800; adb shell input swipe 300 1100 800 1200 800; sleep 0.5; shot 32_game_play
adb shell input swipe 800 1200 500 900 900; adb shell input swipe 500 900 300 1300 900; adb shell input swipe 300 1300 700 1000 900; shot 33_game_more
sleep 6; shot 34_game_later
sleep 8; shot 35_game_late
sleep 10; shot 36_game_end
tap_text "costume lab"; sleep 3; shot 40_lab
tap_text "Crimson"; sleep 2; tap_text "Bolt"; sleep 2; tap_text "New codename"; sleep 3; shot 41_lab_changed
tap_text "letters page"; sleep 3; shot 42_letters
adb shell input keyevent KEYCODE_BACK; sleep 3
tap_text "hq tab"; sleep 4; shot 50_settings
tap_text "gadgets tab"; sleep 4; shot 51_plugins
adb logcat -d | grep -iE "FATAL|AndroidRuntime" | tail -40 > $OUT/log.txt
ls -la $OUT
