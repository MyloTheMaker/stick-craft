#!/bin/bash
# Two players on one server, with other people's mods: mods_check.sh curios|accessories
SET=$1; export LIBGL_ALWAYS_SOFTWARE=1
Xvfb :98 -screen 0 1280x720x24 +extension Composite >/dev/null 2>&1 & Xvfb :99 -screen 0 1280x720x24 +extension Composite >/dev/null 2>&1 & sleep 2
DISPLAY=:98 openbox >/dev/null 2>&1 & DISPLAY=:99 openbox >/dev/null 2>&1 &
A() { DISPLAY=:98 "$@"; }; B() { DISPLAY=:99 "$@"; }
shot() { DISPLAY=$1 import -window root -quality 84 "out/$2.jpg"; echo "shot $2"; }
D() { DISPLAY=:98 import -window root out/$1.png; for t in 1 2 3 4 5 6 7 8; do [ "$(convert out/$1.png -format '%[fx:mean>0.003]' info:)" = 1 ] && break; sleep 0.3; DISPLAY=:98 import -window root out/$1.png; done; convert out/$1.png -quality 85 out/$1.jpg; rm out/$1.png; echo "shot $1"; }
r() { python3 tools/ci/rcon.py "$@"; }
case $SET in
  curios) python3 tools/ci/mods.py run/mods curios sophisticated-backpacks travelersbackpack artifacts ;;
  *) python3 tools/ci/mods.py run/mods accessories travelersbackpack artifacts ;;
esac
python3 tools/ci/mods.py run/clientmods sodium # not for servers
ls run/mods
echo eula=true > run/eula.txt
printf 'online-mode=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\ngenerate-structures=false\nenable-rcon=true\nrcon.password=test\nview-distance=6\n' > run/server.properties
for c in a b; do mkdir -p run-$c/config; cp -r run/mods run-$c/; cp run/clientmods/* run-$c/mods/; echo 3d > run-$c/config/stickcraft-view.txt; printf 'version:3955\nonboardAccessibility:false\nnarrator:0\nrenderDistance:5\ntutorialStep:none\nskipMultiplayerWarning:true\njoinedFirstServer:true\nguiScale:2\nsoundCategory_master:0.0\nmaxFps:30\n' > run-$c/options.txt; done
(./gradlew runServer --no-daemon > out/server.log 2>&1) &
for i in $(seq 150); do grep -q "RCON running" out/server.log && break; sleep 2; done
grep -q "RCON running" out/server.log || { tail -60 out/server.log; exit 1; }
r "gamerule doDaylightCycle false" "gamerule doMobSpawning false" "gamerule doWeatherCycle false" "time set 2000" "setworldspawn 0 -60 0" "gamerule spawnRadius 0" "op Tester" "op Second"
(DISPLAY=:98 ./gradlew runClientA --no-daemon > out/a.log 2>&1) & sleep 30
(DISPLAY=:99 ./gradlew runClientB --no-daemon > out/b.log 2>&1) &
for i in $(seq 180); do [ "$(grep -cE '(Tester|Second) joined the game' out/server.log)" -ge 2 ] && break; sleep 2; done
[ "$(grep -cE '(Tester|Second) joined the game' out/server.log)" -ge 2 ] || { shot :98 nojoin-a; shot :99 nojoin-b; exit 1; }
sleep 20; A xdotool mousemove 640 360 click 1; B xdotool mousemove 640 360 click 1
r "gamemode creative @a" "clear @a" "tp Tester 0 -60 0 0 8" "tp Second 0.9 -60 2.6 0 0"; sleep 3; shot :98 01-two
if [ $SET = curios ]; then
  r "curios add back Second" "curios replace back 0 Second with sophisticatedbackpacks:backpack"; sleep 2; shot :98 02-sophisticated; r "tp Second 0.9 -60 2.6 90 0"; sleep 1.5; shot :98 03-sophisticated-side
  B xdotool keydown Control_L keydown w; sleep 0.5; shot :98 04-running; B xdotool keyup w keyup Control_L; r "tp Second 0.9 -60 2.6 0 0"
  r "curios replace back 0 Second with travelersbackpack:iron"; sleep 2; shot :98 05-travelers
  r "curios clear Second"; for s in necklace head belt hands; do r "curios add $s Second"; done
  r "curios replace necklace 0 Second with artifacts:cross_necklace" "curios replace head 0 Second with artifacts:plastic_drinking_hat" "curios replace belt 0 Second with artifacts:cloud_in_a_bottle" "curios replace hands 0 Second with artifacts:golden_hook" "tp Second 0.9 -60 2.6 180 0"; sleep 2; shot :98 06-artifacts
  PACK=sophisticatedbackpacks:backpack
else
  i=1; for n in artifacts:plastic_drinking_hat artifacts:cross_necklace artifacts:golden_hook travelersbackpack:iron; do r "item replace entity Second weapon.mainhand with $n"; sleep 0.6; B xdotool mousedown 3; sleep 0.3; B xdotool mouseup 3; sleep 1; done
  shot :99 01-accessories-hand; r "item replace entity Second weapon.mainhand with air" "tp Second 0.9 -60 2.6 0 0"; sleep 2; shot :98 02-accessories-back; r "tp Second 0.9 -60 2.6 180 0"; sleep 2; shot :98 03-accessories-front
  PACK=travelersbackpack:iron
fi
# Tester goes to the desktop, and Second watches
r "gamemode survival Tester" "give Tester diamond_pickaxe" "give Tester $PACK" "give Tester crafting_table" "give Tester chest 3" "give Tester bread 4" "tp Tester 0 -60 0 180 0" "tp Second 0 -60 -5 0 5" "fill -9 -60 0 -7 -57 0 dirt" "setblock -5 -60 -1 chest" "item replace entity Second weapon.mainhand with air"; sleep 1
[ $SET = curios ] && r "curios add back Tester" "curios replace back 0 Tester with sophisticatedbackpacks:gold_backpack"
A xdotool key j; for i in $(seq 40); do grep -q "Desktop mode is ready" out/a.log && break; sleep 1; done; sleep 6; D 10-desktop; shot :99 11-second-sees
A xdotool mousemove 500 400; A xdotool key 2; sleep 0.3; A xdotool mousedown 3; sleep 0.4; A xdotool mouseup 3; sleep 3; D 12-backpack-used; A xdotool key Escape; sleep 2; D 13-and-closed
A xdotool key i; sleep 3; D 14-inventory; A xdotool key Escape; sleep 2
A xdotool keydown a; sleep 5; A xdotool keyup a; for i in 1 2 3 4 5 6 7; do A xdotool mousemove 5 560 click 1; sleep 0.5; done
A xdotool keydown a; sleep 2; A xdotool keyup a; sleep 4; shot :98 15-out; shot :99 16-second-sees
A xdotool keydown a; sleep 1.2; A xdotool keyup a; A xdotool keydown 1 keyup 1; A xdotool mousedown 1; for i in 1 2 3 4; do sleep 0.6; A xdotool mousemove_relative -- 0 24; done; A xdotool mouseup 1; sleep 0.3; shot :98 17-dug; sleep 3; shot :98 18-still-dug; shot :99 19-second-sees
A xdotool key j; sleep 4; D 20-back; A xdotool key Escape; sleep 0.5; A xdotool mousemove 640 326 click 1; sleep 4; D 21-home; shot :99 22-second-sees
r "list"; for c in a b; do cp run-$c/stickcraft/desktop.log out/desktop-$c.log 2>/dev/null; done
echo "---- problems"; for c in a b server; do echo "-- $c"; grep -nE "ERROR|Exception|can't draw on|No picture|Couldn't|stickcraft.*(WARN|ERROR)" out/$c.log | cut -c1-260 | head -40; done
C=0; grep -qE 'Reported exception thrown|Crash report saved|Mod loading has failed' out/a.log out/b.log out/server.log && C=1
pkill java; pkill Xvfb; exit $C
