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
if [ "$THEME" = "42" ]; then T1="break room"; T2="lost & found"; T3="supplies"; T0="clients"; else T1="Settings"; T2="Search"; T3="Plugins"; T0="Notes"; fi
tap_text "$T1 tab"; sleep 6; shot 13_settings
tap_text "$T2 tab"; sleep 6; shot 14_search
tap_text "$T3 tab"; sleep 6; shot 15_plugins
tap_text "$T0 tab"; sleep 6; shot 01b_home_again
adb shell input swipe 540 1700 540 700 600; sleep 2; shot 02_home_mid
adb shell input swipe 540 1700 540 700 600; sleep 2; shot 03_home_low
adb shell input swipe 540 1700 540 700 600; sleep 2; shot 04_home_bottom
tap_text "Smile Rush · the game"; sleep 3; shot 05_rush_title
adb shell input tap 540 1200; sleep 5; shot 06_rush_play
for k in 1 2 3 4 5 6; do adb shell input tap $((300 + (k % 3) * 240)) $((900 + (k % 3) * 200)); sleep 0.4; done; sleep 1; shot 07_rush_more
sleep 9; shot 08_rush_later
sleep 14; shot 09_rush_late
tap_text "waiting room"; sleep 4; shot 10_waiting
tap_text "case files"; sleep 3; shot 11_cases
tap_text "Show them a dog" || true
sleep 2; shot 12_cases_done
adb logcat -d | grep -iE "FATAL|AndroidRuntime|notecard" | tail -40 > $OUT/log.txt
adb shell dumpsys gfxinfo dev.ethan.notecard | head -30 >> $OUT/log.txt
ls -la $OUT
