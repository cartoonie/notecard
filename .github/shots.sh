#!/bin/bash
# Throwaway: screenshots of the Shrine's story on an emulator (debug runs jump to each scene).
PKG=dev.ethan.notecard
THEME=${THEME:-43}
OUT=shots/t$THEME-wolf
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
cat > /tmp/looks.xml <<'EOF'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <int name="song_purse" value="420" />
    <int name="song_earned" value="600" />
    <string name="song_gear">banner,heart_1,lantern,scarf_red,shield,boomerang</string>
    <int name="song_hat" value="1" />
    <int name="song_scarf" value="1" />
    <string name="song_beasts">0=12,1=5,2=3,3=2,5=4,6=2,7=3,10=1,20=1,21=1,22=1,23=1</string>
    <string name="song_songs">clouds,dawn,embers</string>
    <int name="shrine_best" value="7" />
</map>
EOF
for f in app looks; do
  adb push /tmp/$f.xml /data/local/tmp/$f.xml
  adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs && cp /data/local/tmp/$f.xml shared_prefs/$f.xml'" || \
    adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs && cat > shared_prefs/$f.xml'" < /tmp/$f.xml
done
adb shell settings put system screen_off_timeout 1800000
adb shell am start -n $PKG/.MainActivity
sleep 4
shot() { timeout 20 adb exec-out screencap -p > "$OUT/$1.png"; echo "shot $1"; }
dump() {
  for i in 1 2 3; do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 && timeout 10 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 && return 0
    sleep 1
  done
}
find_xy() {
  python3 - "$1" "${2:-0.5}" "${3:-0.5}" <<'PY'
import sys, re
want = sys.argv[1]; fx = float(sys.argv[2]); fy = float(sys.argv[3])
s = open('/tmp/ui.xml', encoding='utf-8').read()
for m in re.finditer(r'<node [^>]*>', s):
    n = m.group(0)
    t = re.search(r' text="([^"]*)"', n); c = re.search(r' content-desc="([^"]*)"', n)
    if (t and t.group(1).startswith(want)) or (c and c.group(1).startswith(want)):
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        x1, y1, x2, y2 = map(int, b.groups())
        if y2 > y1: print(int(x1 + (x2 - x1) * fx), int(y1 + (y2 - y1) * fy), x1, y1, x2, y2); break
PY
}
tap_text() { dump; XY=$(find_xy "$1" | cut -d' ' -f1,2); echo "tap '$1' at $XY"; [ -n "$XY" ] && adb shell input tap $XY; }
home() { adb shell input keyevent KEYCODE_BACK; sleep 2.5; tap_text "journal tab"; sleep 2; for k in 1 2 3; do adb shell input swipe 540 700 540 1800 250; done; sleep 1; }
down() { adb shell input swipe 540 1700 540 900 500; sleep 1.8; }
# the game view's bounds, once; then taps by fraction of it (it's 600dp tall)
G="The Shrine: the story"
GB=""
gbounds() { dump; GB=$(find_xy "$G" | cut -d' ' -f3-); echo "game at $GB"; }
gt() { read X1 Y1 X2 Y2 <<< "$GB"; adb shell input tap $((X1 + (X2 - X1) * $1 / 1000)) $((Y1 + (Y2 - Y1) * $2 / 1000)); }
# hold the stick toward (dx, dy) (per mille of its radius) for ms
stick() { read X1 Y1 X2 Y2 <<< "$GB"; W=$((X2 - X1)); H=$((Y2 - Y1)); R=$((H * 56 / 600)); CX=$((X1 + H * 20 / 600 + R)); CY=$((Y1 + H * 481 / 600))
  adb shell input swipe $((CX + R * $1 / 2000)) $((CY + R * $2 / 2000)) $((CX + R * $1 / 1000)) $((CY + R * $2 / 1000)) $3; }
sword() { read X1 Y1 X2 Y2 <<< "$GB"; H=$((Y2 - Y1)); adb shell input tap $((X2 - H * 68 / 600)) $((Y1 + H * 481 / 600)); }
beat() { gt 500 400; sleep ${1:-2.6}; }
# tap a tile of the room (column, row as decimals)
tile() { read X1 Y1 X2 Y2 <<< "$GB"; XY=$(python3 -c "
W=$X2-$X1; H=$Y2-$Y1; d=H/600; ts=min(W/11,(H-202*d)/9); ox=(W-11*ts)/2; oy=52*d
print(int($X1+ox+$1*ts), int($Y1+oy+$2*ts))"); adb shell input tap $XY; }
up_page() { adb shell input swipe 540 1000 540 300 500; sleep 1.8; }

shot 00_launch
sleep 6
shot 01_home_refund
down; down; shot 02_home_road
tap_text "The Shrine"; sleep 3.5
gbounds
shot 10_title
# run 1: the prologue, chapter I, the first room
gt 500 300; sleep 2.6; shot 11_beat_wolf
beat; shot 12_beat_seals
beat; shot 13_beat_camp
beat; shot 14_beat_goose
beat; shot 15_beat_title
beat; shot 16_beat_ch1
beat 1.2; shot 17_room1
stick 1000 0 900; sword; sleep 0.3; shot 18_room1_play
sleep 2; shot 19_room1_b
# run 2..4: each chapter's own room
tap_text "New run"; sleep 2.6; shot 20_flooded
stick 0 -1000 700; sleep 1.5; shot 21_flooded_b
tap_text "New run"; sleep 2.6; shot 22_forge
sleep 1.6; shot 23_forge_b
tap_text "New run"; sleep 2.6; shot 24_temple
sword; sleep 1.6; shot 25_temple_b
# run 5..7: the three guardians
tap_text "New run"; sleep 2.6; shot 30_warden_intro
beat 2.2; shot 31_warden
sleep 2.2; shot 32_warden_b
sleep 2.2; shot 33_warden_c
tap_text "New run"; sleep 2.6; shot 34_smith_intro
beat 2.2; shot 35_smith
sleep 2.2; shot 36_smith_b
sleep 2.2; shot 37_smith_c
tap_text "New run"; sleep 2.6; shot 38_thorn_intro
beat 2.2; shot 39_thorn
sleep 2.2; shot 40_thorn_b
sleep 2.2; shot 41_thorn_c
# run 8: the lair
tap_text "New run"; sleep 2.6; shot 42_lair_title
beat; shot 43_wolf_intro
beat 2.4; shot 44_lair
sleep 2.4; shot 45_lair_b
sleep 2.4; shot 46_lair_c
# run 9: the wolf at its worst, and the goose
tap_text "New run"; sleep 2.6
beat; beat; shot 47_rage_dark
beat; shot 48_rage_goose
beat 2; shot 49_goose_fight
sleep 2.5; shot 50_goose_fight_b
# run 10: Mossback's fire and stall
tap_text "New run"; sleep 2.6; shot 51_rest_moss
beat; beat 1.4; shot 52_rest_room
stick -640 -770 700; sleep 1.2; shot 53_stall
gt 500 257; sleep 1.2; shot 54_stall_bought
gt 500 800; sleep 1.2; shot 55_stall_left
tile 3.5 3.4; sleep 1.2; shot 55b_stall_tapped
gt 500 800; sleep 1
# run 11: falling
tap_text "New run"; sleep 2.6; beat 1
sleep 9; shot 56_fallen
sleep 3; shot 57_fallen_b
# run 12: choosing gear
tap_text "New run"; sleep 2.2; shot 58_pick
gt 500 300; sleep 1.2; shot 59_picked
# the kit chips, then the title with a saved run
up_page; shot 60_kit
tap_text "Lantern"; sleep 1.5; shot 61_kit_lantern
home; down; down; tap_text "The Shrine"; sleep 3.5; shot 62_title_saved
home; down; down; down; tap_text "Bestiary"; sleep 3.5; shot 70_bestiary
down; shot 71_bestiary_b
down; shot 72_bestiary_c
timeout 20 adb logcat -d | grep -iE "FATAL|AndroidRuntime" | tail -40 > $OUT/log.txt
ls -la $OUT
