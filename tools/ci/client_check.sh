#!/bin/bash
# Plays the real game without a screen: a world made by a server, then single player, every feature once, with pictures (out/).
ROOT=$PWD; export LIBGL_ALWAYS_SOFTWARE=1 DISPLAY=:99
Xvfb :99 -screen 0 1280x720x24 +extension Composite >/dev/null 2>&1 & sleep 2
openbox >/dev/null 2>&1 &
shot() { import -window root -quality 82 "out/$1.jpg"; echo "shot $1"; }
MOUSE() { xdotool "$@"; }
# the view is from the side: the crosshair goes to a place in the window, or to the other side of the figure
look() { LOOK=$((${LOOK:-1}*-1)); if [ $LOOK = 1 ]; then at 750 360; else at 530 360; fi; sleep "${1:-0.4}"; }
at() { for i in 1 2 3; do MOUSE mousemove_relative -- -500 300; sleep 0.05; done; MOUSE mousemove_relative -- $((($1-13)/3)) $((($2-713)/3)); sleep 0.05; MOUSE mousemove_relative -- $((($1-13)/3)) $((($2-713)/3)); sleep 0.05; MOUSE mousemove_relative -- $((($1-13)-($1-13)/3*2)) $((($2-713)-($2-713)/3*2)); sleep 0.15; }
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
printf 'version:3955\nonboardAccessibility:false\nnarrator:0\nrenderDistance:6\ntutorialStep:none\nskipMultiplayerWarning:true\njoinedFirstServer:true\nguiScale:2\nsoundCategory_master:0.0\nmaxFps:60\n' > run/options.txt
(./gradlew runClient -Psolo --no-daemon > out/client.log 2>&1) &
for i in $(seq 200); do grep -q "Tester joined the game" out/client.log && break; sleep 2; done
grep -q "Tester joined the game" out/client.log || { shot nojoin; exit 1; }
if [ -n "$STAFFS" ]; then sleep 20; xdotool mousemove 640 360; eval "$(grep -E '^(inv|S|go)\(\)' tools/ci/staffs.sh)"; if [ "$STAFFS" = 2 ]; then . tools/ci/props2.sh; else . tools/ci/staffs2.sh; fi; echo "---- problems"; grep -nE "ERROR|Exception|Couldn't|Missing|Unable to" out/client.log | cut -c1-240 | head -60; pkill java; exit 0; fi
sleep 20; xdotool mousemove 640 360; cmd "gamemode creative" "tp @s 0 -60 0 0 0" "give @s stickcraft:command_staff"; sleep 1
shot 00-first; look 0.8; shot 01-back; look 0.8; shot 02-front
at 750 360; hold d; sleep 0.7; shot 03-walk; hold Control_L; sleep 0.8; shot 04-run; up d; up Control_L; cmd "tp @s 0 -60 0 0 0"
# editor
key k 1; shot 09-hub; xdotool mousemove 640 428 click 1; sleep 0.8; shot 09-guide; for y in 320 412 458; do xdotool mousemove 404 $y click 1; sleep 0.4; done; shot 09-guide-desktop; key Escape 0.6; xdotool mousemove 856 428 click 1; sleep 0.8; shot 09-settings; xdotool mousemove 638 163 click 1; sleep 0.8; shot 09-settings-mine; key Escape 0.5; key Escape 0.5; key Escape 0.5; key k 0.8; xdotool mousemove 424 308 click 1; sleep 1.5; shot 10-editor
T() { xdotool mousemove $1 $2 click 1; sleep ${3:-0.9}; }; C() { import -window root -quality 90 "out/$1.jpg"; echo "shot $1"; } # tabs are about 80 wide from x = 216, what's in them starts at y = 98
T 307 78; C 11-face-head; for n in 1 2 3 4; do T $((240+n*96)) 116; C 11-face$n; done; T 456 116; T 552 419; C 12-own-eyes; T 578 156; C 12-drawing; for q in "0 0" "1 1" "2 2" "9 2" "10 1" "11 0"; do set -- $q; T $((230+$1*28)) $((196+$2*28)) 0.15; done; C 12-drawn
T 383 78; C 13-hats; for n in 1 2 3 4; do T $((240+n*96)) 116; C 13-clothes$n; done; T 462 78; C 14-run; T 396 116; C 14-stand; T 516 116; C 14-trail; T 636 116; C 14-finish
T 539 78; C 15-colors; T 637 78; C 16-ready; T 552 284; C 16-picked; T 456 116; T 336 156; C 17-kept; T 616 116; C 17-share; T 274 690; C 18-random; T 274 690; C 18-random2; T 274 690; C 18-random3; T 656 690; C 19-me; look 0.4; look 0.4; C 19-front; look; key b 1.2; C 19-emotes; key Escape 0.5
# standing on steps, sleeping off a fall, emote
cmd "tp @s -1.5 -59.5 6.5 150 10"; sleep 1; shot 20-steps; cmd "tp @s 0 -60 0 0 0"; key b 0.5; key 2 0.9; shot 22-dance
cmd "gamemode survival" "effect give @s resistance 1000 4 true" "clear @s" "tp @s 0 20 0 0 0"; for n in 1 2 3 4 5 6 7 8 9; do shot 23-fall$n; sleep 0.28; done; sleep 2
# double jump, wall run
cmd "gamemode adventure" "tp @s 0 -60 0 0 0"; xdotool key space; sleep 0.3; xdotool key space; sleep 0.12; shot 24-flip; sleep 1
cmd "tp @s -6 -60 0.5 0 0" "fill -12 -60 -1 12 -52 -1 stone_bricks"; sleep 0.5; hold d; hold Control_L; sleep 0.35; hold space; sleep 0.15; up space; for n in 1 2 3; do sleep 0.15; shot 25-wall$n; done; up d; up Control_L; sleep 1; cmd "fill -12 -60 -1 12 -52 -1 air"
# fighting
cmd "gamemode creative" "clear @s" "tp @s 0 -60 0 0 0" "summon stickcraft:rival 1.6 -60 0.5 {NoAI:1b}" "summon stickcraft:crew 3.4 -60 0.5 {NoAI:1b}" "summon stickcraft:crew -3 -60 0.5" "give @s diamond_sword"; sleep 1; look; shot 30-first-fight; look; for n in 1 2 3 4; do xdotool click 1; sleep 0.12; shot 31-hit$n; sleep 0.35; done
cmd "kill @e[type=!player]" "clear @s" "item replace entity @s armor.chest with iron_chestplate" "item replace entity @s armor.head with diamond_helmet" "give @s stickcraft:stylus"; sleep 0.5; look 0.5; shot 32-armor; key e 1; shot 33-inventory; key e 0.5
# pen, powers, boss
look 0.3; cmd "tp @s 0 -60 0 0 -10"; xdotool mousedown 3; for i in $(seq 12); do xdotool mousemove_relative -- 22 -6; sleep 0.1; done; xdotool mouseup 3; shot 40-ink
key k 0.8; xdotool mousemove 640 308 click 1; sleep 0.8; shot 41-powers; xdotool mousemove 852 198 click 1; sleep 0.8; shot 42-fire; key Escape 0.5; look 0.5; key v 0.15; shot 43-blast; sleep 0.5; shot 44-hands
cmd "clear @s" "fill -9 -60 -6 9 -50 14 air replace stickcraft:ink" "tp @s 0 -60 0 0 20" "summon pig 1.8 -60 0.5 {NoAI:1b}"; sleep 0.5; at 740 425; key x 0.8; shot 45-lifted; look 0.3; look 0.5; shot 45-lifted-front; look 0.3; at 900 250; key x 0.35; shot 46-thrown; sleep 1; cmd "kill @e[type=!player]"
cmd "fill 3 -52 0 9 -52 0 stone" "give @s stickcraft:ink_line" "tp @s 0 -60 0 0 0"; at 950 20; sleep 0.5; xdotool mousedown 3; for n in 1 2 3; do sleep 0.45; shot 47-line$n; done; xdotool mouseup 3; sleep 1.5; look 0.3; look 0.3; cmd "fill 3 -52 0 9 -52 0 air" "clear @s"
cmd "tp @s 32 -60 40 0 5" "place feature stickcraft:sketch_hut 40 -60 40"; sleep 1.5; shot 48-hut; cmd "kill @e[type=!player]" "tp @s 40 -59 40 0 10"; sleep 0.6; shot 48-hut-inside
cmd "clear @s" "tp @s 0 -60 0 0 -8" "summon stickcraft:tyrant 7 -60 0.5"; sleep 3; shot 50-tyrant; sleep 3; shot 51-tyrant; cmd "kill @e[type=!player]"
cmd "setblock 2 -60 0 stickcraft:computer[facing=south]" "setblock 3 -60 0 stickcraft:chance_block" "setblock -2 -60 0 stickcraft:ink[color=5]" "give @s stickcraft:note_blaster" "give @s stickcraft:chance_staff" "give @s stickcraft:command_staff" "give @s stickcraft:speed_trowel" "tp @s 0 -60 0 0 15" "fill -12 -60 -2 12 -50 2 air replace stickcraft:ink"; look; look; sleep 0.5; shot 60-blocks; for s in 2 3; do key $s 0.8; shot 61-held$s; done; look 0.5; shot 62-staff
. tools/ci/staffs.sh; . tools/ci/staffs2.sh; . tools/ci/props.sh; . tools/ci/props2.sh
# armor, all four pieces, and then the whole world from the side
cmd "clear @s" "fill -12 -60 -2 12 -50 12 air" "tp @s 0 -60 0 0 0" "item replace entity @s armor.head with diamond_helmet" "item replace entity @s armor.chest with iron_chestplate" "item replace entity @s armor.legs with golden_leggings" "item replace entity @s armor.feet with netherite_boots"; look 0.5; shot 44-armor; look 0.5; shot 45-armor-back; look 0.5; shot 46-armor-front; hold d; sleep 0.9; shot 47-armor-walk; up d
cmd "item replace entity @s armor.head with carved_pumpkin" "item replace entity @s armor.chest with elytra" "item replace entity @s armor.legs with leather_leggings" "item replace entity @s armor.feet with leather_boots"; look 0.5; shot 48-elytra; look 0.5; shot 49-elytra; look 0.5; shot 49-elytra-back; cmd "item replace entity @s armor.head with air"; hold d; sleep 0.6; shot 49-elytra-walk; up d
cmd "clear @s" "tp @s 0 -60 30 180 0" "fill -12 -64 18 30 -61 40 stone" "fill -12 -61 18 30 -61 40 grass_block" "fill -10 -63 26 -4 -62 34 air" "fill 6 -60 26 12 -56 34 oak_planks hollow" "fill 6 -59 30 6 -58 30 air" "setblock 9 -59 30 crafting_table" "setblock 11 -59 29 lantern" "fill 15 -60 20 17 -58 24 oak_log" "fill 14 -57 19 18 -55 25 oak_leaves" "fill -14 -60 18 -13 -56 22 bricks" "summon cow 3 -60 27 {NoAI:1b}" "summon stickcraft:rival -6 -60 30 {NoAI:1b}" "item replace entity @s armor.chest with iron_chestplate" "give @s diamond_pickaxe" "give @s bricks 32"; sleep 2; at 750 360; shot 50-flat; hold d; sleep 1.3; shot 51-flat-walk; up d; sleep 1; shot 52-flat-house; hold a; sleep 0.6; up a
xdotool mousemove_relative -- -60 90; sleep 0.6; xdotool mousedown 1; sleep 0.5; xdotool mouseup 1; sleep 0.6; shot 53-flat-dig; key w 1.5; shot 54-flat-lane; key s 1; key s 1.5; shot 55-flat-nearer; xdotool key space; sleep 0.25; shot 56-flat-jump; sleep 1; key h 2.5; shot 57-turned; key h 1; key h 1; key h 2; shot 58-and-back
# files: one that desktop mode would have left
mkdir -p run/stickcraft/files; python3 - <<'P'
import base64
b=lambda s:base64.b64encode(s.encode()).decode(); h=lambda s:format(__import__('functools').reduce(lambda a,c:(a*31+ord(c))&0xffffffff,s,0),'x')
from subprocess import run
n='notes.txt'; open('/tmp/notes.txt','w').write('Hello from my desktop!\n'*30); open('run/stickcraft/files/files.txt','w').write(b(n)+'\t'+b('/tmp/notes.txt')+'\n')
run(['convert','-size','48x48','xc:none','-fill','#3E8BFF','-draw','roundrectangle 6,2 42,46 6,6','-fill','white','-draw','rectangle 12,12 36,16 rectangle 12,22 36,26','run/stickcraft/files/'+h(n)+'.png'])
P
U=$(python3 -c "
import hashlib; d=bytearray(hashlib.md5(b'OfflinePlayer:Tester').digest()); d[6]=d[6]&15|48; d[8]=d[8]&63|128; import struct; print(','.join(str(x) for x in struct.unpack('>4i',bytes(d))))")
cmd "clear @s" "tp @s 0 -60 0 0 10" "fill -12 -60 -2 12 -50 12 air"; look 0.3; look 0.3
key 1 0.2; xdotool key t; sleep 0.4; xdotool type --delay 5 "/give @s stickcraft:file[stickcraft:file={name:\"notes.txt\",owner:[I;$U]}]"; xdotool key Return; sleep 1; at 760 430; shot 65-file-held; xdotool click 3; sleep 0.8; shot 66-file-placed; cmd "clear @s"; sleep 0.3; xdotool click 3; sleep 1; shot 67-file-open; key Escape 0.5
# out to the desktop, with real things in hand, and through the edge into the world
cmd "gamemode survival" "give @s diamond_pickaxe" "give @s bricks 12" "give @s oak_stairs 5" "give @s bread 4" "give @s bow" "give @s arrow 20" "give @s crafting_table" "item replace entity @s armor.head with golden_helmet" "item replace entity @s armor.chest with iron_chestplate" "item replace entity @s armor.legs with diamond_leggings" "item replace entity @s armor.feet with leather_boots" "fill -30 -60 0 -12 -60 0 stone" "setblock -6 -60 0 oak_log" "fill -9 -60 0 -9 -57 0 oak_log" "fill -11 -56 0 -7 -54 0 oak_leaves" "setblock -14 -59 0 poppy" "fill -18 -59 -2 -18 -57 -2 bricks" "fill -24 -61 0 -21 -61 0 water" "setblock -16 -59 0 glass" "summon cow -4.5 -60 0.5" "summon stickcraft:crew -3.5 -60 0.5" "summon zombie -8 -60 0.5 {NoAI:1b,ArmorItems:[{},{},{},{id:\"minecraft:iron_helmet\",count:1}]}" "fill -7 -60 0 -7 -57 0 dirt" "tp @s 0 -60 0 180 0"; sleep 1
key j 1; for i in $(seq 40); do grep -q "Desktop mode is ready" out/client.log && break; sleep 1; done; sleep 3
D() { import -window root out/$1.png; for t in 1 2 3 4 5 6; do [ "$(convert out/$1.png -format '%[fx:mean>0.003]' info:)" = 1 ] && break; sleep 0.3; import -window root out/$1.png; done; convert out/$1.png -quality 85 out/$1.jpg; rm out/$1.png; echo "shot $1"; }
D 71-desktop; key 2 0.2; xdotool mousemove 740 690; xdotool mousedown 3; sleep 0.3; xdotool mousemove 790 690; sleep 0.3; xdotool mouseup 3; sleep 0.8; D 72-placed; key e 0.4; D 73-inventory; key e 0.3; key Escape 0.5; D 73-menu; key Escape 0.4
key 7 0.2; xdotool mousemove 740 640; xdotool mousedown 3; sleep 0.3; xdotool mouseup 3; sleep 0.8; xdotool mousedown 3; sleep 0.2; xdotool mouseup 3; sleep 3; D 74-crafting-table; key Escape 2; D 74-closed
hold a; sleep 5; up a; for i in 1 2 3 4 5 6 7; do xdotool mousemove 5 560 click 1; sleep 0.45; done; D 74-broken
hold a; sleep 1.5; D 75-leaving; up a; sleep 3; D 75-world
hold a; sleep 1.1; up a; key 1 0.3; D 76-world
xdotool mousedown 1; for i in 1 2 3 4 5; do sleep 0.7; xdotool mousemove_relative -- 0 26; done; xdotool mouseup 1; D 77-dug; sleep 3; D 77-still-dug
key 2 0.2; for y in 0 -30 -30; do xdotool mousemove_relative -- 0 $y; sleep 0.2; xdotool mousedown 3; sleep 0.1; xdotool mouseup 3; sleep 0.4; done; sleep 1; D 78-built
hold a; for i in 1 2 3; do sleep 0.7; D 79-run$i; done; up a; key e 1; D 79-inventory; key e 0.5
hold d; for i in 1 2 3 4 5 6 7 8; do sleep 0.7; xdotool key space; done; up d; sleep 2; D 79-came-back; key Escape 0.5; xdotool mousemove 640 326 click 1; sleep 4; shot 80-home
# through the taskbar into the caves, with a file to leave there
cmd "fill -30 -60 -3 30 -34 3 stone" "fill -11 -52 -1 11 -47 0 air" "fill -4 -52 0 -2 -52 0 stone" "fill 6 -52 0 8 -51 0 coal_ore" "fill -9 -53 0 -7 -53 0 diamond_ore" "setblock -6 -52 0 torch" "setblock 5 -52 0 lantern" "clear @s" "tp @s 0 -33 0 0 0"
key 1 0.2; xdotool key t; sleep 0.4; xdotool type --delay 5 "/give @s stickcraft:file[stickcraft:file={name:\"notes.txt\",owner:[I;$U]}]"; xdotool key Return; sleep 0.5; cmd "give @s iron_pickaxe"; sleep 0.5
N=$(grep -c "Desktop mode is ready" out/client.log); key j 1; for i in $(seq 40); do [ "$(grep -c "Desktop mode is ready" out/client.log)" -gt "$N" ] && break; sleep 1; done; sleep 3
key 2 0.2; xdotool mousemove 648 718; sleep 0.2; xdotool mousedown 1; sleep 0.5; D 82-taskbar; sleep 1.6; xdotool mouseup 1; sleep 2.5; D 83-caves
key 1 0.3; xdotool mousedown 3; sleep 0.1; xdotool mouseup 3; sleep 1; D 84-file-down-there; hold d; sleep 1.2; up d; sleep 0.8; D 84-walked
key j 3; D 85-up-again; key Escape 0.5; xdotool mousemove 640 326 click 1; sleep 4; shot 86-home
cp run/stickcraft/desktop.log out/ || true; (cd run/stickcraft && find . -type f | sort > "$ROOT/out/exported.txt"); mkdir -p out/faces; cp run/stickcraft/mc/items/*.png run/stickcraft/mc/faces/*.png out/faces/ 2>/dev/null; montage -background '#777' -geometry 64x64+4+4 -tile 10x out/faces/*.png out/faces.jpg; rm -rf out/faces
echo "---- problems"; grep -nE "ERROR|Exception|No picture|No sound|Couldn't|Missing|Unable to" out/client.log | cut -c1-240 | head -60
C=0; grep -qE 'Reported exception thrown|Crash report saved' out/client.log && C=1
pkill java; pkill Xvfb; exit $C
