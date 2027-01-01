#!/bin/bash
# The real game on a real Windows (drawn by the processor, with Mesa): to the desktop, through its edge into the world, and back.
curl -sfL -o mesa.7z "$(gh api repos/pal1000/mesa-dist-win/releases/latest --jq '.assets[].browser_download_url | select(test("release-msvc.7z$"))')" && 7z x -y -omesa mesa.7z >/dev/null
J=$(dirname "$(cygpath -u "$JAVA_HOME")/bin/java.exe"); cp mesa/x64/*.dll "$J/" ; export GALLIUM_DRIVER=llvmpipe
pip install -q pillow
mkdir -p run/config run/saves out; echo eula=true > run/eula.txt
printf 'online-mode=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\ngenerate-structures=false\nenable-rcon=true\nrcon.password=test\n' > run/server.properties
(./gradlew runServer --no-daemon > out/server.log 2>&1) &
for i in $(seq 150); do grep -q "RCON running" out/server.log && break; sleep 2; done
python tools/ci/rcon.py "gamerule doDaylightCycle false" "gamerule doMobSpawning false" "time set 2000" "setworldspawn 0 -60 0" "gamerule spawnRadius 0" "fill -9 -60 0 -7 -57 0 dirt" "fill -14 -60 -3 -4 -56 -3 bricks" "forceload add 80 -20 120 20" "fill 80 -60 -6 120 -34 6 stone" "fill 90 -52 -1 111 -47 2 air" "fill 86 -60 -5 89 -40 5 andesite" "setblock 96 -52 0 torch" "setblock 105 -52 0 lantern" "fill 99 -53 0 101 -53 0 diamond_ore" "save-all flush" "stop"
sleep 15; cp -r run/world run/saves/solo; rm -f run/saves/solo/session.lock
D=run/saves/solo/datapacks/t; mkdir -p $D/data/t/function $D/data/minecraft/tags/function
echo '{"pack":{"pack_format":48,"description":"test"}}' > $D/pack.mcmeta; echo '{"values":["t:tick"]}' > $D/data/minecraft/tags/function/tick.json
printf 'execute as @a[tag=!set] run function t:set\nexecute as @a[tag=!up,nbt={SelectedItemSlot:3}] run function t:up\n' > $D/data/t/function/tick.mcfunction
printf 'tag @s add set\ngive @s diamond_pickaxe\ngive @s crafting_table\ngive @s bricks 12\ngive @s bread 4\ntp @s 0 -60 0 180 0\n' > $D/data/t/function/set.mcfunction
printf 'tag @s add up\ntp @s 100 -33 0 180 0\n' > $D/data/t/function/up.mcfunction
echo 3d > run/config/stickcraft-view.txt
printf 'version:3955\nonboardAccessibility:false\nnarrator:0\nrenderDistance:4\ntutorialStep:none\nguiScale:2\nsoundCategory_master:0.0\nmaxFps:30\ngraphicsMode:0\n' > run/options.txt
powershell -c "(New-Object -ComObject Shell.Application).MinimizeAll()"
(./gradlew runClient -Psolo --no-daemon > out/client.log 2>&1) &
for i in $(seq 200); do grep -q "Tester joined the game" out/client.log && break; sleep 2; done
sleep 25; python tools/ci/windows_game.py
cp run/stickcraft/desktop.log out/ 2>/dev/null; grep -nE "ERROR|Exception|Desktop mode|Crash" out/client.log | cut -c1-240 | head -30
taskkill //F //IM java.exe >/dev/null 2>&1; grep -q "Desktop mode is ready" out/client.log
