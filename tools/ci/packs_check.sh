#!/bin/bash
# One player with a pile of popular mods: packs_check.sh fights|looks|builds|sees|magic|shaders|epic
SET=$1; export LIBGL_ALWAYS_SOFTWARE=1 DISPLAY=:98
Xvfb :98 -screen 0 1280x720x24 +extension Composite >/dev/null 2>&1 & sleep 2; openbox >/dev/null 2>&1 &
shot() { import -window root -quality 84 "out/$1.jpg"; echo "shot $1"; }
D() { import -window root out/$1.png; for t in 1 2 3 4 5 6 7 8; do [ "$(convert out/$1.png -format '%[fx:mean>0.003]' info:)" = 1 ] && break; sleep 0.3; import -window root out/$1.png; done; convert out/$1.png -quality 85 out/$1.jpg; rm out/$1.png; echo "shot $1"; }
r() { python3 tools/ci/rcon.py "$@" | cut -c1-200; }
key() { xdotool key "$1"; sleep "${2:-0.6}"; }
case $SET in
  fights) MODS="better-combat simply-swords emotecraft not-enough-animations"; OWN="first-person-model" ;;
  looks) MODS="geckolib playeranimator curios irons-spells-n-spellbooks=1.21.1-3 elytra-slot cosmetic-armor-reworked immersive-armors simple-voice-chat"; OWN="3dskinlayers wavey-capes entityculling immediatelyfast modernfix" ;;
  builds) MODS="create farmers-delight supplementaries mekanism ae2 waystones carry-on macaws-furniture"; OWN="jei jade xaeros-minimap appleskin mouse-tweaks" ;;
  sees) MODS="ferrite-core lithium pehkui"; OWN="sodium iris shoulder-surfing-reloaded dynamic-fps entity-model-features entitytexturefeatures" ;;
  magic) MODS="ars-nouveau the-twilight-forest quark aether relics"; OWN="vivecraft" ;;
  shaders) MODS="ferrite-core"; OWN="sodium iris"; python3 tools/ci/mods.py run-a/shaderpacks shader:makeup-ultra-fast-shaders; mkdir -p run-a/config; printf "enableShaders=true\nshaderPack=$(ls run-a/shaderpacks | head -1)\n" > run-a/config/iris.properties ;;
  epic) MODS="epic-fight"; OWN="jade" ;;
esac
python3 tools/ci/mods.py run/mods $MODS; python3 tools/ci/mods.py run/clientmods $OWN; ls run/mods run/clientmods
echo eula=true > run/eula.txt
printf 'online-mode=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\ngenerate-structures=false\nenable-rcon=true\nrcon.password=test\nview-distance=6\n' > run/server.properties
mkdir -p run-a/config; cp -r run/mods run-a/; cp run/clientmods/* run-a/mods/ 2>/dev/null; echo 3d > run-a/config/stickcraft-view.txt
printf 'version:3955\nonboardAccessibility:false\nnarrator:0\nrenderDistance:5\ntutorialStep:none\nskipMultiplayerWarning:true\njoinedFirstServer:true\nguiScale:2\nsoundCategory_master:0.0\nmaxFps:30\n' > run-a/options.txt
(./gradlew runServer --no-daemon > out/server.log 2>&1) &
for i in $(seq 200); do grep -q "RCON running" out/server.log && break; sleep 2; done
grep -q "RCON running" out/server.log || { grep -nE "ERROR|Exception|requires|Missing" out/server.log | head -30 | cut -c1-300; tail -40 out/server.log | cut -c1-300; exit 1; }
r "gamerule doDaylightCycle false" "gamerule doMobSpawning false" "gamerule doWeatherCycle false" "gamerule sendCommandFeedback false" "time set 2000" "setworldspawn 0 -60 0" "gamerule spawnRadius 0" "op Tester"
(./gradlew runClientA --no-daemon > out/a.log 2>&1) &
for i in $(seq 200); do grep -q "Tester joined the game" out/server.log && break; sleep 2; done
grep -q "Tester joined the game" out/server.log || { shot nojoin; grep -nE "ERROR|Exception|requires|Missing" out/a.log | head -40 | cut -c1-300; exit 1; }
sleep 30; xdotool mousemove 640 360 click 1; sleep 1; shot 00-start
r "gamemode creative Tester" "clear Tester" "tp Tester 0 -60 0 0 8"; sleep 1; shot 01-eyes; key F5 1; shot 02-back; key F5 1; shot 03-front
give() { r "item replace entity Tester weapon.mainhand with $1"; sleep "${2:-1}"; }
case $SET in
  fights)
    give simplyswords:diamond_claymore 2; shot 10-claymore; for i in 1 2 3; do xdotool click 1; sleep 0.25; shot 11-swing$i-a; sleep 0.25; shot 11-swing$i-b; sleep 0.9; done
    give simplyswords:diamond_katana 1.5; key F5; key F5; xdotool click 1; sleep 0.3; shot 12-katana; sleep 0.8; key F5; key F5; give netherite_sword; xdotool click 1; sleep 0.25; shot 13-sword; sleep 1
    give simplyswords:diamond_spear 1.5; shot 14-spear; xdotool click 1; sleep 0.3; shot 15-spear; sleep 1
    key F5; key F5; key F5; key F5; key F5; shot 16-eyes; xdotool click 1; sleep 0.3; shot 17-eyes-swing; sleep 0.8; r "tp Tester 0 -60 0 0 60"; sleep 1; shot 18-looking-down; r "tp Tester 0 -60 0 0 8"
    key F5; key F5; give air; r "emotes play Waving Tester"; sleep 1; shot 21-emote; sleep 0.5; shot 22-emote ;;
  looks)
    for s in head chest legs feet; do case $s in head) n=helmet;; chest) n=chestplate;; legs) n=leggings;; feet) n=boots;; esac; r "item replace entity Tester armor.$s with irons_spellbooks:pyromancer_$n"; done; sleep 2; shot 10-pyromancer; key F5; key F5; shot 11-pyromancer-back; key F5
    for s in head chest legs feet; do case $s in head) n=helmet;; chest) n=chestplate;; legs) n=leggings;; feet) n=boots;; esac; r "item replace entity Tester armor.$s with irons_spellbooks:netherite_mage_$n"; done; sleep 2; shot 12-mage
    r "item replace entity Tester armor.head with immersive_armors:steampunk_helmet" "item replace entity Tester armor.chest with immersive_armors:steampunk_chestplate" "item replace entity Tester armor.legs with immersive_armors:steampunk_leggings" "item replace entity Tester armor.feet with immersive_armors:steampunk_boots"; sleep 2; shot 13-steampunk
    r "item replace entity Tester armor.head with air" "item replace entity Tester armor.legs with air" "item replace entity Tester armor.feet with air" "item replace entity Tester armor.chest with iron_chestplate" "curios add back Tester" "curios replace back 0 Tester with elytra"; sleep 2; key F5; key F5; shot 14-elytra-slot; key F5
    give irons_spellbooks:gold_spell_book; xdotool mousedown 3; sleep 0.7; shot 15-casting; xdotool mouseup 3; sleep 1; key e 2; shot 16-inventory; key Escape ;;
  builds)
    r "item replace entity Tester armor.head with create:goggles" "item replace entity Tester armor.chest with create:copper_backtank" "item replace entity Tester armor.feet with create:copper_diving_boots"; give create:wrench 2; shot 10-create; key F5; key F5; shot 11-create-back; key F5
    r "item replace entity Tester armor.chest with mekanism:jetpack" "item replace entity Tester armor.head with mekanism:mekasuit_helmet" "item replace entity Tester armor.feet with mekanism:free_runners"; give mekanism:atomic_disassembler 2; shot 12-mekanism; r "item replace entity Tester armor.chest with mekanism:mekasuit_bodyarmor" "item replace entity Tester armor.legs with mekanism:mekasuit_pants"; sleep 2; shot 13-mekasuit
    r "clear Tester" "fill -10 -60 0 -4 -60 0 create:andesite_casing" "setblock -5 -59 0 create:cogwheel[axis=z]" "setblock -6 -59 0 create:water_wheel[facing=south]" "setblock -7 -59 0 mekanism:digital_miner" "setblock -8 -59 0 farmersdelight:stove" "setblock -9 -59 0 waystones:waystone" "setblock -4 -59 0 ae2:charger" "setblock -4 -60 -2 create:large_cogwheel[axis=z]" "gamemode survival Tester" "give Tester farmersdelight:stove 3" "give Tester create:cogwheel 4" "give Tester mekanism:steel_casing 4" "give Tester ae2:certus_quartz_wrench" "give Tester farmersdelight:hamburger 3" "give Tester waystones:waystone" "tp Tester 0 -60 0 180 0"; sleep 1; key F5
    key j 1; for i in $(seq 40); do grep -q "Desktop mode is ready" out/a.log && break; sleep 1; done; sleep 6; D 20-desktop
    n=0; for k in 1 2 3 6; do xdotool key $k; sleep 0.3; xdotool mousemove $((730+n*48)) 690; xdotool mousedown 3; sleep 0.3; xdotool mouseup 3; sleep 0.6; n=$((n+1)); done; D 21-their-blocks
    key 5 0.3; xdotool mousemove 500 300 mousedown 3; sleep 2.5; xdotool mouseup 3; sleep 1; D 22-ate
    xdotool keydown a; sleep 5; xdotool keyup a; for i in 1 2 3 4 5 6 7; do xdotool mousemove 5 560 click 1; sleep 0.5; done; xdotool keydown a; sleep 2; xdotool keyup a; sleep 5; D 23-out; xdotool keydown a; sleep 0.8; xdotool keyup a; sleep 2; D 24-machines; key e 2; D 25-inventory; key Escape 0.6
    key j 4; D 26-back; key Escape 1; xdotool mousemove 640 326 click 1; sleep 4; shot 27-home ;;
  sees)
    r "scale set 1.6 Tester"; sleep 2; shot 10-big; r "scale set 1 Tester"; sleep 1
    key h 4; shot 11-flat; xdotool keydown d; sleep 0.8; xdotool keyup d; shot 12-flat; key h 3; shot 13-normal; key F5; key F5; shot 14; key F5; shot 15; key F5; shot 16 ;;
  magic)
    r "item replace entity Tester armor.head with ars_nouveau:sorcerer_hood" "item replace entity Tester armor.chest with ars_nouveau:sorcerer_robes" "item replace entity Tester armor.legs with ars_nouveau:sorcerer_leggings" "item replace entity Tester armor.feet with ars_nouveau:sorcerer_boots"; give ars_nouveau:apprentice_spell_book 2; shot 10-ars; key F5; key F5; shot 11-ars-back; key F5
    r "item replace entity Tester armor.head with twilightforest:yeti_helmet" "item replace entity Tester armor.chest with twilightforest:yeti_chestplate" "item replace entity Tester armor.legs with twilightforest:yeti_leggings" "item replace entity Tester armor.feet with twilightforest:yeti_boots"; give twilightforest:minotaur_axe 2; shot 12-yeti; r "item replace entity Tester armor.head with twilightforest:knight_phantom_trophy" "item replace entity Tester armor.chest with aether:valkyrie_chestplate" "item replace entity Tester armor.legs with aether:valkyrie_leggings" "item replace entity Tester armor.feet with aether:valkyrie_boots"; give aether:valkyrie_lance 2; shot 13-aether; key h 3; shot 14-flat; key h 2 ;;
  shaders)
    sleep 30; r "tp Tester 0 -60 0 20 15" "item replace entity Tester armor.chest with iron_chestplate" "summon stickcraft:crew 2 -60 3"; sleep 15; shot 10-shaders; key h 20; shot 11-shaders-flat; key h 10; key F5 10; shot 12-shaders; key F5 10; shot 13-shaders ;;
  epic)
    give diamond_sword 2; shot 10-epic; xdotool click 1; sleep 0.3; shot 11-epic; sleep 1; key r 2; shot 12-epic-mode; xdotool click 1; sleep 0.3; shot 13-epic-hit; sleep 0.3; shot 14-epic-hit; sleep 1; key F5 1; shot 15; key F5 1; shot 16 ;;
esac
# the new editor is made of the same things, so it's looked at here, too
key Escape 0.5; shot 89-before
r "list"; echo "---- problems"; for c in a server; do echo "-- $c"; grep -nE "ERROR|Exception|can't draw on|don't work on a stick|Couldn't|[Mm]ixin.*(fail|WARN)" out/$c.log | grep -viE "narrat|flite|OpenAL|SoundEngine|workaround" | cut -c1-260 | head -40; done
C=0; grep -qE 'Reported exception thrown|Crash report saved|Mod loading has failed' out/a.log out/server.log && C=1
pkill java; pkill Xvfb; exit $C
