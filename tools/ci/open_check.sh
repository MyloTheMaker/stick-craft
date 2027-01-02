#!/bin/bash
# One player opens a world to everyone, a stranger finds it in the list and joins through the relay: open_check.sh plain|essential
SET=$1; export LIBGL_ALWAYS_SOFTWARE=1; BOARD=stickcraft-test-$(date +%s)-$RANDOM$RANDOM; BAD=0
Xvfb :98 -screen 0 1280x720x24 +extension Composite >/dev/null 2>&1 & Xvfb :99 -screen 0 1280x720x24 +extension Composite >/dev/null 2>&1 & sleep 2
DISPLAY=:98 openbox >/dev/null 2>&1 & DISPLAY=:99 openbox >/dev/null 2>&1 &
A() { DISPLAY=:98 "$@"; }; B() { DISPLAY=:99 "$@"; }
Ac() { A xdotool mousemove $1 $2; sleep 0.3; A xdotool click 1; sleep 1; }; Bc() { B xdotool mousemove $1 $2; sleep 0.3; B xdotool click 1; sleep 1; }
shot() { DISPLAY=$1 import -window root -quality 84 "out/$2.jpg"; echo "shot $2"; }
until_log() { for i in $(seq $3); do grep -qE "$2" out/$1.log && return 0; sleep 1; done; echo "NOT SEEN in $1: $2"; BAD=1; return 1; }
board() { curl -s -m 15 "https://ntfy.sh/$BOARD/json?poll=1&since=10m"; }
echo "board: $(curl -s -m 15 -o /dev/null -w '%{http_code}' "https://ntfy.sh/$BOARD/json?poll=1")"
python3 tools/ci/mods.py run/mods e4mc $([ $SET = essential ] && echo essential); ls run/mods
echo eula=true > run/eula.txt; printf 'online-mode=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\ngenerate-structures=false\nenable-rcon=true\nrcon.password=test\n' > run/server.properties
mkdir -p run-a/saves run-a/mods run-b/mods run/own; mv run/mods/* run/own/
(./gradlew runServer --no-daemon > out/server.log 2>&1) & S=$!
until_log server "RCON running" 300 || { tail -40 out/server.log; exit 1; }
python3 tools/ci/rcon.py "gamerule doDaylightCycle false" "gamerule doMobSpawning false" "time set 2000" "setworldspawn 0 -60 0" "gamerule spawnRadius 0" "save-all flush"; sleep 3; python3 tools/ci/rcon.py stop; wait $S
cp -r run/world run-a/saves/solo; rm -f run-a/saves/solo/session.lock
python3 - <<'P'
import gzip
p='run-a/saves/solo/level.dat'; d=gzip.open(p).read(); i=d.find(b'allowCommands'); d=d[:i+13]+b'\1'+d[i+14:]; gzip.open(p,'wb').write(d)
P
for c in a b; do cp run/own/* run-$c/mods/; printf 'version:3955\nonboardAccessibility:false\nnarrator:0\nrenderDistance:5\ntutorialStep:none\nskipMultiplayerWarning:true\njoinedFirstServer:true\nguiScale:2\nsoundCategory_master:0.0\nmaxFps:30\n' > run-$c/options.txt; done
(DISPLAY=:98 ./gradlew runOpenHost -Pboard=$BOARD --no-daemon > out/a.log 2>&1) &
until_log a "Tester joined the game" 300 || { shot :98 nohost; exit 1; }
(DISPLAY=:99 ./gradlew runOpenGuest -Pboard=$BOARD --no-daemon > out/b.log 2>&1) &
sleep 25; A xdotool mousemove 640 360; A xdotool key Escape; sleep 2; shot :98 01-pause; Ac 122 32; shot :98 02-before; Ac 538 440; sleep 1; shot :98 03-opening
until_log a "Open to everyone|didn't open" 60; sleep 3; shot :98 04-open; grep -E "didn't open|Domain assigned|didn't take" out/a.log | sed -E 's/[a-z0-9-]+(\.[a-z0-9-]+)*\.e4mc/***.e4mc/'
echo "on the board:"; board | sed -E 's/[a-z0-9-]+(\.[a-z0-9-]+)*\.e4mc/***.e4mc/' | cut -c1-500
# somebody else, with other mods
python3 - $BOARD <<'P'
import base64, json, sys, urllib.request, zlib
m = base64.urlsafe_b64encode(zlib.compress(b"create 1234\nfarmersdelight 5678\nstickcraft 0001\nartifacts 1111\n")).decode().rstrip("=")
for i, t in ("0123456789abcdef", "Factory World"), ("0123456789abcdee", "Farm with Friends"):
    urllib.request.urlopen(urllib.request.Request("https://ntfy.sh/" + sys.argv[1], json.dumps(dict(id=i, at="nobody-%s.eu.e4mc.link" % i[-1], title=t, host="Somebody", mode="survival", ask=i[-1] == "f", mods=m)).encode()), timeout=20)
P
until_log b "Sound engine started|Created: .*textures/atlas/gui" 300; sleep 25; shot :99 10-title
Bc 640 344; sleep 4; shot :99 11-multiplayer
if [ $SET = essential ]; then Bc 874 92; else Bc 1170 32; fi; sleep 10; shot :99 12-open-tab
if [ $SET = essential ]; then R=124; else R=68; fi
Bc 300 $((R+34)); sleep 1; shot :99 13-mine-picked; Bc 300 $((R+102)); sleep 1; shot :99 14-other-mods; Bc 432 686; sleep 3; shot :99 15-cant-join; Bc 300 $((R+34))
A xdotool key Escape; sleep 1; A xdotool key Escape; sleep 1; Bc 432 686; sleep 12; shot :99 16-asked; shot :98 17-knock
grep -q "Second joined the game" out/a.log && { echo "CAME IN WITHOUT ASKING"; BAD=1; }
A xdotool mousemove 640 360; shot :98 18-host; A xdotool key t; sleep 1; A xdotool type --delay 25 "/openworld let Second"; A xdotool key Return; sleep 2; shot :98 19-let
Bc 644 420; sleep 3; shot :99 20-back; Bc 300 $((R+34)); Bc 432 686; until_log a "Second joined the game" 60; sleep 12; shot :99 21-joined; shot :98 22-visitor
grep "Second\[" out/a.log | head -3
A xdotool key Escape; sleep 1; Ac 122 32; sleep 1; shot :98 23-who; Ac 890 284; sleep 3; shot :98 24-blocked; shot :99 25-thrown-out; until_log a "Second left the game" 10
Ac 538 556; sleep 5; shot :98 26-closed; echo "on the board now:"; board | tail -1 | cut -c1-300; board | grep -q closed || { echo "STILL ON THE BOARD"; BAD=1; }
Bc 644 420; sleep 3; shot :99 26-back; if [ $SET = essential ]; then Bc 874 92; else Bc 1170 32; fi; sleep 5; shot :99 27-gone-from-list; B xdotool key Escape; sleep 2; shot :99 28-multiplayer-again
grep -hE "Mixin apply.*failed|InvalidInjection|Reported exception|Crash report saved|e4mc isn't" out/a.log out/b.log && BAD=1
pkill java; sleep 2; pkill Xvfb; exit $BAD
