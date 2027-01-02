#!/bin/bash
# The whole giant pack: a server makes a world, one player hosts it, another one joins.
export LIBGL_ALWAYS_SOFTWARE=1; sudo rm -rf /usr/share/dotnet /usr/local/lib/android /opt/ghc /opt/hostedtoolcache/CodeQL /usr/share/swift /usr/local/.ghcup; df -h / /mnt | cat; sudo fallocate -l 10G /swap2 && sudo chmod 600 /swap2 && sudo mkswap /swap2 >/dev/null && sudo swapon /swap2; free -m
Xvfb :98 -screen 0 1280x720x24 +extension Composite >/dev/null 2>&1 & Xvfb :99 -screen 0 1280x720x24 +extension Composite >/dev/null 2>&1 & sleep 2
DISPLAY=:98 openbox >/dev/null 2>&1 & DISPLAY=:99 openbox >/dev/null 2>&1 &
A() { DISPLAY=:98 timeout 20 "$@"; }; B() { DISPLAY=:99 timeout 20 "$@"; }
shot() { DISPLAY=$1 timeout -k 3 20 import -window root -quality 84 "out/$2.jpg"; echo "shot $2"; }
r() { python3 tools/ci/rcon.py "$@" | cut -c1-200; }
cmd() { for c in "$@"; do A xdotool key t; sleep 0.8; A xdotool type --delay 12 "/$c"; A xdotool key Return; sleep 0.8; done; }
why() { echo "---- why ($1)"; grep -nE "Failure message|requires |is not installed|Mod loading has failed|Exception message|InvalidInjection|Mixin apply.*failed|Caused by|Crash report saved|Failed to|has failed to load|Duplicate|incompatible" out/$1.log | grep -viE "narrat|flite|OpenAL|texture|recipe|loot|advancement|model|way_sign|cannon_boat|Railways/|attempted to override|LithiumConfig" | cut -c1-260 | sort -t: -k2 -u | sort -n | head -70; }
(while sleep 5; do echo "$(date +%T) $(free -m | awk 'NR==2{print "used",$3,"free",$7} NR==3{print "swap",$3}' | tr "\n" " ") java $(ps -C java -o rss= | sort -rn | head -2 | awk '{printf "%d ", $1/1024}') load $(cut -d" " -f1 /proc/loadavg)" >> out/memory.txt; done) &
sudo apt-get install -y -qq earlyoom >/dev/null 2>&1; sudo pkill earlyoom; sudo earlyoom -m 4 -s 30 -r 0 --prefer java > out/earlyoom.txt 2>&1 &
live() { while sleep 30; do for d in 98 99; do DISPLAY=:$d timeout -k 3 12 import -window root -quality 60 out/live-$d.jpg 2>/dev/null; done; date > out/live.txt; free -m >> out/live.txt; df -h / >> out/live.txt; ps aux --sort=-rss | head -4 | cut -c1-120 >> out/live.txt; rm -rf /tmp/live; mkdir /tmp/live; cp out/*.jpg out/*.txt out/check.log /tmp/live/ 2>/dev/null; for l in server a b; do [ -f out/$l.log ] && { (head -c 400000 out/$l.log; echo; echo ......; tail -c 1500000 out/$l.log) > /tmp/live/$l.log; }; done; for q in $(pgrep -f DevLaunch); do timeout -k 2 15 jstack $q 2>/dev/null | grep -A25 '^"Render thread\|^"Server thread' ; done > /tmp/live/where.txt; cp out/memory.txt /tmp/live/; (cd /tmp/live && git init -q -b l && git add -A && git -c user.name=ci -c user.email=ci@localhost commit -qm l && timeout -k 3 60 git push -qf "$PUSH_TO" HEAD:ci-pack-live); done; }
live >/dev/null 2>&1 & L=$!; sudo renice -n -15 -p $L >/dev/null; (while sleep 5; do for q in $(pgrep -f DevLaunch); do sudo renice -n 5 -p $q; done; done >/dev/null 2>&1) &
python3 tools/pack/resolve.py tools/pack/mods.txt out/pack.json run/mods || exit 1
ls run/mods | wc -l; mkdir -p run/config run-a/saves run-a/config run-b/config; echo eula=true > run/eula.txt
printf 'online-mode=false\nlevel-seed=stickcraft\nspawn-protection=0\nenable-rcon=true\nrcon.password=test\nview-distance=5\nsimulation-distance=4\nmax-tick-time=-1\ndifficulty=easy\n' > run/server.properties
mkdir -p /tmp/own; python3 -c "
import json
for f in json.load(open('out/pack.json')):
    if f['server'] == 'unsupported' or f['slug'] in ('essential', 'sodium', 'iris'): print(f['file'])" | while IFS= read -r f; do mv "run/mods/$f" /tmp/own/; done; ls /tmp/own | wc -l # for players only
(./gradlew runServer -Pbig --no-daemon > out/server.log 2>&1) & S=$!
for i in $(seq 400); do grep -q "RCON running" out/server.log && break; kill -0 $S 2>/dev/null || break; sleep 2; done
grep -q "RCON running" out/server.log || { why server; kill $L; exit 1; }
r "gamerule doDaylightCycle false" "gamerule doWeatherCycle false" "time set 2000" "gamerule doMobSpawning false" "save-all flush" "neoforge tps"; sleep 5; r "stop"; for i in $(seq 60); do kill -0 $S 2>/dev/null || break; sleep 2; done; kill -0 $S 2>/dev/null && { echo "the server hangs when stopping"; jstack $(pgrep -f DevLaunch | head -1) > out/hang.txt 2>&1; }; pkill java; sleep 4; why server
mv /tmp/own/* run/mods/
cp -r run/world run-a/saves/solo; rm -f run-a/saves/solo/session.lock
python3 - <<'P'
import gzip
p='run-a/saves/solo/level.dat'; d=gzip.open(p).read(); i=d.find(b'allowCommands'); d=d[:i+13]+b'\1'+d[i+14:]; gzip.open(p,'wb').write(d)
P
for c in a b; do cp -rl run/mods run-$c/; cp -r tools/pack/overrides/config/. run-$c/config/; printf 'version:3955\nonboardAccessibility:false\nnarrator:0\nrenderDistance:4\nsimulationDistance:5\ntutorialStep:none\nskipMultiplayerWarning:true\njoinedFirstServer:true\nguiScale:2\nsoundCategory_master:0.0\nmaxFps:20\ngraphicsMode:0\nmipmapLevels:0\nrenderClouds:\"false\"\n' > run-$c/options.txt; done
(DISPLAY=:98 ./gradlew runHost --no-daemon > out/a.log 2>&1) & H=$!
for i in $(seq 400); do grep -q "HOSTTEST open" out/a.log && break; kill -0 $H 2>/dev/null || break; [ $((i%60)) = 0 ] && shot :98 wait-$i; sleep 2; done
grep -q "HOSTTEST open" out/a.log || { shot :98 nohost; why a; kill $L; exit 1; }
sleep 30; shot :98 00-host; free -m | head -3
for n in 1 2; do A xdotool mousemove 120 195 click 1; sleep 1.5; A xdotool mousemove 740 695 click 1; sleep 2; done; shot :98 01-origin; A xdotool mousemove 640 360; sleep 1
cmd "gamemode creative"; shot :98 02-creative; A xdotool keydown d; sleep 2; shot :98 03-walk; A xdotool keyup d; sleep 2; shot :98 04-stand
[ -n "$SOLO" ] && { why a; cp run-a/options.txt out/options.txt; pkill java; exit 0; }
(DISPLAY=:99 ./gradlew runGuest --no-daemon > out/b.log 2>&1) & G=$!
for i in $(seq 400); do grep -q "Second joined the game" out/a.log && break; kill -0 $G 2>/dev/null || break; [ $((i%60)) = 0 ] && shot :99 wait-b$i; sleep 2; done
grep -q "Second joined the game" out/a.log || { shot :99 noguest; why b; why a; kill $L; exit 1; }
sleep 45; shot :99 10-guest; free -m | head -3
for n in 1 2; do B xdotool mousemove 120 195 click 1; sleep 1.5; B xdotool mousemove 740 695 click 1; sleep 2; done; shot :99 11-guest-origin; B xdotool mousemove 640 360
cmd "gamemode creative Second" "tp Second Tester"; sleep 4; shot :98 12-together-host; shot :99 12-together-guest
cmd "item replace entity Tester weapon.mainhand with simplyswords:diamond_claymore" "item replace entity Second weapon.mainhand with diamond_pickaxe" "item replace entity Second armor.chest with immersive_armors:steampunk_chestplate"; sleep 2; A xdotool click 1; sleep 0.3; shot :98 13-swing-host; shot :99 13-swing-guest
B xdotool keydown a; sleep 2; shot :98 14-guest-walks-host; shot :99 14-guest-walks; B xdotool keyup a; B xdotool mousemove_relative -- -60 90; sleep 0.5; B xdotool mousedown 1; sleep 1; B xdotool mouseup 1; sleep 1; shot :98 15-guest-dug-host; shot :99 15-guest-dug
B xdotool key Escape; sleep 1; shot :99 16-guest-menu; B xdotool key Escape; A xdotool key Escape; sleep 1; shot :98 16-host-menu; A xdotool key Escape; sleep 1
cmd "say hello from the host"; sleep 2; shot :99 17-chat
sleep 60; grep -c "Second left" out/a.log; shot :98 20-later-host; shot :99 20-later-guest
why a; why b; cp run-a/options.txt out/options.txt; (cd run-a/config && ls) > out/configs.txt
C=0; grep -qE 'Reported exception thrown|Crash report saved' out/a.log out/b.log && C=1; grep -q "Second left the game" out/a.log && C=1
kill $L; pkill java; pkill Xvfb; exit $C
