#!/bin/bash
# Plays the real game without a screen: a world made by a server, then single player, every feature once, with pictures (out/).
ROOT=$PWD; export LIBGL_ALWAYS_SOFTWARE=1 DISPLAY=:99
Xvfb :99 -screen 0 1280x720x24 +extension Composite >/dev/null 2>&1 & sleep 2
openbox >/dev/null 2>&1 &
shot() { import -window root -quality 82 "out/$1.jpg"; echo "shot $1"; }
hold() { xdotool keydown "$1"; }; up() { xdotool keyup "$1"; }; key() { xdotool key "$1"; sleep "${2:-0.5}"; }
cmd() { for c in "$@"; do xdotool key t; sleep 0.35; xdotool type --delay 8 "/$c"; xdotool key Return; sleep 0.35; done; }

# the world
mkdir -p run; echo eula=true > run/eula.txt; rm -rf run/world run/saves/solo
printf 'online-mode=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\ngenerate-structures=false\nenable-rcon=true\nrcon.password=test\n' > run/server.properties
(./gradlew runServer --no-daemon > out/server.log 2>&1) &
for i in $(seq 150); do grep -q "RCON running" out/server.log && break; sleep 2; done
python3 tools/ci/rcon.py "gamerule doDaylightCycle false" "gamerule doMobSpawning false" "gamerule doWeatherCycle false" "gamerule sendCommandFeedback false" "time set 2000" "setworldspawn 0 -60 0" "gamerule spawnRadius 0" "difficulty easy" "defaultgamemode creative" \
  "op Tester" "fill 6 -60 4 6 -50 40 stone_bricks" "fill -3 -60 6 -1 -60 6 stone_slab" "fill -3 -60 7 -1 -59 7 stone" "save-all flush" "stop"
sleep 12; pkill -f GradleWrapperMain; sleep 2
mkdir -p run/saves run/config; cp -r run/world run/saves/solo; rm -f run/saves/solo/session.lock
python3 - <<'P'
import gzip
p='run/saves/solo/level.dat'; d=gzip.open(p).read(); i=d.find(b'allowCommands'); d=d[:i+13]+b'\1'+d[i+14:]; gzip.open(p,'wb').write(d)
P
printf 'version:3955\nonboardAccessibility:false\nnarrator:0\npauseOnLostFocus:false\nrenderDistance:6\ntutorialStep:none\nskipMultiplayerWarning:true\njoinedFirstServer:true\nguiScale:2\nsoundCategory_master:0.0\nmaxFps:60\n' > run/options.txt
(./gradlew runClient -Psolo --no-daemon > out/client.log 2>&1) &
for i in $(seq 200); do grep -q "Tester joined the game" out/client.log && break; sleep 2; done
grep -q "Tester joined the game" out/client.log || { shot nojoin; exit 1; }
sleep 20; xdotool mousemove 640 360; cmd "gamemode creative" "tp @s 0 -60 0 0 0" "give @s stickcraft:command_staff"; sleep 1
shot 00-first; key F5 0.8; shot 01-back; key F5 0.8; shot 02-front
hold w; sleep 0.7; shot 03-walk; hold Control_L; sleep 0.8; shot 04-run; up w; up Control_L; cmd "tp @s 0 -60 0 0 0"
# editor
key k 1.2; shot 10-editor; xdotool mousemove 388 68 click 1; sleep 1; shot 11-style; xdotool mousemove 490 68 click 1; sleep 1; shot 12-colors; xdotool mousemove 592 68 click 1; sleep 1; shot 13-share
xdotool mousemove 338 238 click 1; sleep 1; shot 14-preset; xdotool mousemove 574 688 click 1; sleep 1; shot 15-royal
# standing on steps, sleeping off a fall, emote
cmd "tp @s -1.5 -59.5 6.5 150 10"; sleep 1; shot 20-steps; cmd "tp @s 0 -60 0 0 0"; key b 0.5; shot 21-emotes; key 2 0.9; shot 22-dance
cmd "gamemode survival" "effect give @s resistance 1000 4 true" "clear @s" "tp @s 0 20 0 0 0"; for n in 1 2 3 4 5 6 7 8 9; do shot 23-fall$n; sleep 0.28; done; sleep 2
# double jump, wall run
cmd "gamemode adventure" "tp @s 0 -60 0 0 0"; xdotool key space; sleep 0.3; xdotool key space; sleep 0.12; shot 24-flip; sleep 1
cmd "tp @s 5.4 -60 5 0 0"; hold w; hold Control_L; sleep 0.35; hold space; sleep 0.15; up space; for n in 1 2 3; do sleep 0.15; shot 25-wall$n; done; up w; up Control_L; sleep 1
# fighting
cmd "gamemode creative" "clear @s" "tp @s 0 -60 0 0 0" "summon stickcraft:rival 1.2 -60 3 {NoAI:1b}" "summon stickcraft:crew 3 -60 3 {NoAI:1b}" "summon stickcraft:crew -3 -60 3" "give @s diamond_sword"; sleep 1; key F5; shot 30-first-fight; key F5; for n in 1 2 3 4; do xdotool click 1; sleep 0.12; shot 31-hit$n; sleep 0.35; done
cmd "kill @e[type=!player]" "clear @s" "item replace entity @s armor.chest with iron_chestplate" "item replace entity @s armor.head with diamond_helmet" "give @s stickcraft:stylus"; sleep 0.5; key F5 0.5; shot 32-armor; key e 1; shot 33-inventory; key e 0.5
# pen, powers, boss
key F5 0.3; cmd "tp @s 0 -60 0 0 -10"; xdotool mousedown 3; for i in $(seq 12); do xdotool mousemove_relative -- 22 -6; sleep 0.1; done; xdotool mouseup 3; shot 40-ink
key n 0.8; shot 41-powers; xdotool mousemove 808 248 click 1; sleep 0.8; shot 42-fire; key Escape 0.5; key F5 0.5; key v 0.15; shot 43-blast; sleep 0.5; shot 44-hands
cmd "clear @s" "tp @s 0 -60 0 0 -8" "summon stickcraft:tyrant 0 -60 12"; sleep 3; shot 50-tyrant; sleep 3; shot 51-tyrant; cmd "kill @e[type=!player]"
cmd "setblock 2 -60 3 stickcraft:computer[facing=north]" "setblock 0 -60 3 stickcraft:chance_block" "setblock -2 -60 3 stickcraft:ink[color=5]" "give @s stickcraft:note_blaster" "give @s stickcraft:chance_staff" "give @s stickcraft:command_staff" "give @s stickcraft:speed_trowel" "tp @s 0 -60 0 0 15" "fill -5 -60 1 5 -50 12 air replace stickcraft:ink"; key F5; key F5; sleep 0.5; shot 60-blocks; for s in 2 3; do key $s 0.8; shot 61-held$s; done; key F5 0.5; shot 62-staff
# out to the desktop
key j 1; shot 70-away; for i in $(seq 40); do grep -q "Desktop mode is ready" out/client.log && break; sleep 1; done; sleep 3; shot 71-desktop
xdotool mousemove 900 560; hold d; sleep 0.5; xdotool mousedown 1; sleep 0.25; shot 72-desktop-hit; xdotool mouseup 1; up d; key e 0.6; shot 73-all; key e 0.3; key c 0.5; key g 3; shot 74-waves; sleep 4; shot 75-waves; for i in 1 2 3 4 5 6; do sleep 2; shot 76-waves$i; done
key Escape 1; sleep 2; shot 77-resting; cp run/stickcraft/desktop.log out/ || true; (cd run/stickcraft && find . -type f | sort > "$ROOT/out/exported.txt")
pkill -f DesktopMain; sleep 4; shot 78-home
echo "---- problems"; grep -nE "ERROR|Exception|No picture|No sound|Couldn't|Missing|Unable to" out/client.log | cut -c1-240 | head -60
C=0; grep -qE 'Reported exception thrown|Crash report saved' out/client.log && C=1
pkill java; pkill Xvfb; exit $C
