#!/bin/bash
# One player with a pile of popular mods: packs_check.sh SET (the sets are below)
SET=$1; export LIBGL_ALWAYS_SOFTWARE=1 DISPLAY=:98
Xvfb :98 -screen 0 1280x720x24 +extension Composite >/dev/null 2>&1 & sleep 2; openbox >/dev/null 2>&1 &
shot() { import -window root -quality 84 "out/$1.jpg"; echo "shot $1"; }
D() { import -window root out/$1.png; for t in 1 2 3 4 5 6 7 8; do [ "$(convert out/$1.png -format '%[fx:mean>0.003]' info:)" = 1 ] && break; sleep 0.3; import -window root out/$1.png; done; convert out/$1.png -quality 85 out/$1.jpg; rm out/$1.png; echo "shot $1"; }
r() { python3 tools/ci/rcon.py "$@" | cut -c1-200; }
key() { xdotool key "$1"; sleep "${2:-0.6}"; }
STEVE=; [ "$SET" = steve ] && { SET=guns; STEVE=1; } # the guns in the hands of an ordinary player, to compare
case $SET in
  fights) MODS="better-combat simply-swords emotecraft not-enough-animations"; OWN="first-person-model" ;;
  looks) MODS="geckolib playeranimator curios irons-spells-n-spellbooks=1.21.1-3 elytra-slot cosmetic-armours immersive-armors simple-voice-chat"; OWN="3dskinlayers wavey-capes entityculling immediatelyfast modernfix" ;;
  builds) MODS="create farmers-delight supplementaries mekanism ae2 waystones carry-on macaws-furniture"; OWN="jei jade xaeros-minimap appleskin mouse-tweaks" ;;
  sees) MODS="ferrite-core lithium pehkui"; OWN="sodium iris shoulder-surfing-reloaded dynamic-fps entity-model-features entitytexturefeatures" ;;
  magic) MODS="geckolib ars-nouveau curios quark aether the-bumblezone"; OWN="vivecraft" ;;
  shaders) MODS="ferrite-core"; OWN="sodium iris"; python3 tools/ci/mods.py run-a/shaderpacks shader:makeup-ultra-fast-shaders; mkdir -p run-a/config; printf "enableShaders=true\nshaderPack=$(ls run-a/shaderpacks | head -1)\n" > run-a/config/iris.properties ;;
  epic) MODS="epic-fight"; OWN="jade" ;;
  guns) MODS="geckolib timeless-and-classics-zero vics-point-blank"; OWN="jade" ;;
  moves) MODS="parcool carry-on combat-roll immersive-melodies exposure supplementaries do-a-barrel-roll"; OWN="not-enough-animations real-camera" ;;
  casters) MODS="wizards paladins-and-priests rogues-and-warriors archers jewelry"; OWN="jei" ;;
  beasts) MODS="cobblemon l_enders-cataclysm mowzies-mobs goety deeperdarker"; OWN="entity-model-features entitytexturefeatures" ;;
  rides) MODS="immersive-aircraft small-ships man-of-many-planes create create-jetpack paragliders"; OWN="jade" ;;
  knights) MODS="epic-knights-shields-armor-and-weapons fantasy_armor simple-hats icarus cosmetic-armor-reworked-forked charm-of-undying advanced-netherite"; OWN="chat-heads" ;;
  views) MODS="lithium"; OWN="sodium distanthorizons lambdynamiclights better-third-person chat-heads" ;;
  models) MODS="custom-player-models"; OWN="essential" ;;
  modpack) MODS="biomes-o-plenty terralith yungs-better-dungeons yungs-better-mineshafts dungeons-and-taverns waystones farmers-delight supplementaries amendments handcrafted another-furniture lootr comforts toms-storage polymorph visual-workbench chipped travelersbackpack sophisticated-backpacks artifacts better-combat simply-swords cut-through easy-anvils natures-compass open-parties-and-claims naturalist creeper-overhaul friends-and-foes immersive-armors simple-voice-chat cherished-worlds moonlight quark"; OWN="jei emi jade journeymap sodium iris appleskin mouse-tweaks controlling fancymenu sound-physics-remastered ambientsounds shulkerboxtooltip inventory-profiles-next enchantment-descriptions legendary-tooltips item-borders better-advancements betterf3 chat-heads 3dskinlayers wavey-capes not-enough-animations entityculling immediatelyfast modernfix particle-rain visuality eating-animation" ;;
esac
python3 tools/ci/mods.py run/mods $MODS; python3 tools/ci/mods.py run/clientmods $OWN; ls run/mods run/clientmods
echo eula=true > run/eula.txt
printf 'online-mode=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\ngenerate-structures=false\nenable-rcon=true\nrcon.password=test\nview-distance=6\n' > run/server.properties
mkdir -p run-a/config; cp -r run/mods run-a/; cp run/clientmods/* run-a/mods/ 2>/dev/null; echo 3d > run-a/config/stickcraft-view.txt; [ -n "$STEVE" ] && echo STICK-ARqwoBqwoBqwoGRkZGRkMjIAAAAAAAAAAA > run-a/config/stickcraft.txt
printf 'version:3955\nonboardAccessibility:false\nnarrator:0\nrenderDistance:5\ntutorialStep:none\nskipMultiplayerWarning:true\njoinedFirstServer:true\nguiScale:2\nsoundCategory_master:0.0\nmaxFps:30\n' > run-a/options.txt
(./gradlew runServer --no-daemon > out/server.log 2>&1) &
for i in $(seq 200); do grep -q "RCON running" out/server.log && break; sleep 2; done
grep -q "RCON running" out/server.log || { grep -nE "ERROR|Exception|requires|Missing" out/server.log | head -30 | cut -c1-300; tail -40 out/server.log | cut -c1-300; exit 1; }
r "gamerule doDaylightCycle false" "gamerule doMobSpawning false" "gamerule doWeatherCycle false" "gamerule sendCommandFeedback false" "time set 2000" "setworldspawn 0 -60 0" "gamerule spawnRadius 0" "op Tester"
(./gradlew runClientA --no-daemon > out/a.log 2>&1) &
for i in $(seq 200); do grep -q "Tester joined the game" out/server.log && break; sleep 2; done
grep -q "Tester joined the game" out/server.log || { shot nojoin; grep -nE "ERROR|Exception|requires|Missing" out/a.log | head -40 | cut -c1-300; exit 1; }
sleep 30; xdotool mousemove 640 360 click 1; sleep 1; shot 00-start
r "gamemode creative Tester" "clear Tester" "tp Tester 0 -60 0 0 8"; sleep 1; shot 01-eyes; r "tp Tester 0 -60 0 0 65"; sleep 1; shot 01-eyes-down; r "tp Tester 0 -60 0 0 8"; key F5 1; shot 02-back; key F5 1; shot 03-front
give() { r "item replace entity Tester weapon.mainhand with $1"; sleep "${2:-1}"; }
wear() { python3 tools/ci/ids.py run/mods sets $1 ${2:-3} | { n=0; while read h c l f; do n=$((n+1)); r "item replace entity Tester armor.head with $h" "item replace entity Tester armor.chest with $c" "item replace entity Tester armor.legs with $l" "item replace entity Tester armor.feet with $f" </dev/null; sleep 1.5; shot 30-wear-$1-$n </dev/null; done; }; r "clear Tester"; }
holds() { n=0; for i in $(python3 tools/ci/ids.py run/mods find $1 "$2" ${3:-3}); do n=$((n+1)); echo "holds $i"; give $i 1.5; shot 31-hold-$1-$n; xdotool mousedown 3; sleep 0.8; shot 31-hold-$1-$n-used; xdotool mouseup 3; sleep 0.5; [ -n "$4" ] && key Escape 0.3; done; give air 0.3; }
case $SET in
  guns)
    for g in ak47 glock_17 m95; do give "tacz:modern_kinetic_gun[minecraft:custom_data={GunId:\"tacz:$g\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:10,HasBulletInBarrel:1b}]" 2; shot 10-tacz-$g; xdotool mousedown 3; sleep 0.8; shot 10-tacz-$g-aim; xdotool mouseup 3; sleep 0.5; done; key F5; shot 11-tacz-eyes; key F5; key F5; r "tp Tester 0 -60 0 60 8"; sleep 1; shot 12-tacz-side; r "tp Tester 0 -60 0 0 8"
    for i in $(python3 tools/ci/ids.py run/mods find pointblank "^(ak47|m4a1|glock17|deserteagle|aug|mp5)$" 3) $(python3 tools/ci/ids.py run/mods find jeg "rifle|pistol|shotgun" 2); do echo "gun $i"; give $i 2; sleep 3; shot 13-$(echo $i | tr ':' '-'); xdotool mousedown 3; sleep 0.8; shot 13-$(echo $i | tr ':' '-')-aim; xdotool mouseup 3; sleep 0.5; done ;;
  moves)
    r "setblock 0 -60 2 barrel" "tp Tester 0 -60 0 0 40"; key F5; sleep 0.5; xdotool keydown Shift_L; sleep 0.3; xdotool click 3; sleep 0.8; xdotool keyup Shift_L; sleep 1; shot 10-carry-eyes; key F5; r "tp Tester 0 -60 0 0 8"; sleep 0.8; shot 10-carry-back; key F5; shot 10-carry-front; r "tp Tester 0 -60 0 150 8"; sleep 0.8; xdotool keydown w; sleep 0.6; shot 11-carry-walk; xdotool keyup w; r "clear Tester" "kill @e[type=item]"
    key F5; r "summon pig 0 -60 2.2 {NoAI:1b}" "tp Tester 0 -60 0 0 30"; sleep 1; xdotool keydown Shift_L; sleep 0.3; xdotool click 3; sleep 0.8; xdotool keyup Shift_L; sleep 0.8; key F5; key F5; r "tp Tester 0 -60 0 150 8"; sleep 0.8; shot 12-carry-pig; xdotool keydown Shift_L; sleep 0.3; xdotool click 3; sleep 0.5; xdotool keyup Shift_L; r "kill @e[type=pig]" "fill -2 -60 8 2 -59 8 stone" "gamemode survival Tester" "tp Tester 0 -60 0 0 8"
    key r 0.15; shot 13-roll-a; sleep 0.15; shot 13-roll-b; sleep 1; r "tp Tester 0 -60 3 0 8"; xdotool keydown Control_L keydown w; for n in 1 2 3 4 5 6; do sleep 0.25; shot 14-vault$n; done; xdotool keyup w keyup Control_L; r "gamemode creative Tester" "tp Tester 0 -60 0 0 8"
    holds immersive_melodies "^(lute|flute|bagpipe|piano|trumpet)$" 3 gui; holds exposure "^camera$" 1; holds supplementaries "^(flute|bubble_blower|lantern|slingshot)$" 3; r "summon boat 1 -60 2" "ride Tester mount @e[type=boat,limit=1]"; sleep 1; shot 20-boat; xdotool keydown w; sleep 0.8; shot 21-rowing; xdotool keyup w ;;
  casters)
    wear wizards 3; wear paladins 2; wear rogues 2; wear archers 2; holds wizards "^(staff|wand)_" 3; holds paladins "claymore|hammer|mace|staff" 2; holds rogues "dagger|sickle|glaive|axe" 2; holds archers "spear|bow" 2 ;;
  beasts)
    wear cataclysm 2; holds cataclysm "incinerator|void|meat|claw|laser" 3; wear mowziesmobs 2; holds mowziesmobs "axe|spear|ice" 2; wear goety 2; holds goety "wand|staff" 2; wear deeperdarker 1; r "pokespawnat 2 -60 4 pikachu level=10" "summon cobblemon:pokemon 2 -60 4"; sleep 2; shot 40-pokemon; holds cobblemon "^poke_ball$" 1 ;;
  rides)
    for v in immersive_aircraft:biplane immersive_aircraft:gyrodyne immersive_aircraft:airship smallships:cog man_of_many_planes:scarlet_biplane; do r "summon $v 0 -60 3" "ride Tester mount @e[type=$v,limit=1]"; sleep 2; shot 10-ride-$(echo $v | tr ':' '-'); r "ride Tester dismount" "kill @e[type=$v]" "tp Tester 0 -60 0 0 8"; sleep 0.5; done
    r "item replace entity Tester armor.chest with create_jetpack:jetpack"; give paraglider:paraglider 2; shot 11-jetpack; r "clear Tester" "fill -4 -60 3 4 -60 3 create:cogwheel[axis=z]" "fill -4 -60 -3 4 -60 -3 create:cogwheel[axis=z]" "fill -4 -60 0 -2 -60 0 create:large_cogwheel[axis=z]" "tp Tester 0 -60 0 180 0"; sleep 2; key h 3; shot 12-flat-create; key s 1.5; key s 1.5; key s 2; key s 2; shot 13-flat-create-nearer; key w 1.5; key w 2; shot 14-flat-create-back; key h 2 ;;
  knights)
    wear magistuarmory 4; holds magistuarmory "zweihander|halberd|pike|shield" 4; wear fantasy_armor 4; wear advancednetherite 1; for i in $(python3 tools/ci/ids.py run/mods find simplehats "." 400 | tr ' ' '\n' | shuf -n 3 --random-source=/dev/zero); do r "item replace entity Tester armor.head with $i"; sleep 1.2; shot 32-hat-$(echo $i | tr ':' '-'); done; for i in $(python3 tools/ci/ids.py run/mods find icarus "wings" 2); do r "item replace entity Tester armor.head with air" "curios add back Tester" "curios replace back 0 Tester with $i"; sleep 1.2; key F5; key F5; shot 33-wings-$(echo $i | tr ':' '-'); key F5; done ;;
  views)
    sleep 30; shot 10; give torch 1.5; shot 11; key h 5; shot 12-flat; key h 4; shot 13 ;;
  models)
    shot 10; key h 4; shot 11-flat; key h 3; key e 1.5; shot 12-inventory; key Escape ;;
  modpack)
    give simplyswords:diamond_claymore 1.5; xdotool click 1; sleep 0.25; shot 10-swing; r "item replace entity Tester armor.chest with immersive_armors:steampunk_chestplate" "curios add back Tester" "curios replace back 0 Tester with sophisticatedbackpacks:backpack"; sleep 1.5; key F5; key F5; shot 11-backpack; key j 2; shot 11-journeymap; key Escape 1; key Escape 1; shot 11-closed; key alt+h 4; shot 12-flat; key alt+h 3; key e 2; shot 13-inventory; key Escape ;;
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
    r "item replace entity Tester armor.head with aether:valkyrie_helmet" "item replace entity Tester armor.chest with aether:valkyrie_chestplate" "item replace entity Tester armor.legs with aether:valkyrie_leggings" "item replace entity Tester armor.feet with aether:valkyrie_boots"; give aether:valkyrie_lance 2; shot 13-aether; key h 3; shot 14-flat; key h 2 ;;
  shaders)
    sleep 30; r "tp Tester 0 -60 0 20 15" "item replace entity Tester armor.chest with iron_chestplate" "summon stickcraft:crew 2 -60 3"; sleep 15; shot 10-shaders; key h 20; shot 11-shaders-flat; key h 10; key F5 10; shot 12-shaders; key F5 10; shot 13-shaders ;;
  epic)
    give diamond_sword 2; shot 10-epic; xdotool click 1; sleep 0.3; shot 11-epic; sleep 1; shot 12-epic-mode; xdotool click 1; sleep 0.3; shot 13-epic-hit; sleep 0.3; shot 14-epic-hit; sleep 1; key F5 1; shot 15; xdotool click 1; for n in 1 2 3; do sleep 0.15; shot 15-hit$n; done; key F5 1; key F5 1; for n in 1 2 3 4; do xdotool click 1; sleep 0.2; shot 16-combo$n-a; sleep 0.2; shot 16-combo$n-b; sleep 0.3; done; xdotool keydown w; sleep 0.8; shot 17-walk; xdotool keyup w ;;
esac
# the new editor is made of the same things, so it's looked at here, too
key Escape 0.5; shot 89-before
r "list"; echo "---- problems"; for c in a server; do echo "-- $c"; grep -nE "ERROR|Exception|can't draw on|don't work on a stick|Couldn't|[Mm]ixin.*(fail|WARN)" out/$c.log | grep -viE "narrat|flite|OpenAL|SoundEngine|workaround" | cut -c1-260 | head -40; done
C=0; grep -qE 'Reported exception thrown|Crash report saved|Mod loading has failed' out/a.log out/server.log && C=1
pkill java; pkill Xvfb; exit $C
