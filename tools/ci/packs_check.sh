#!/bin/bash
# One player with a pile of popular mods: packs_check.sh SET (the sets are below)
SET=$1; export LIBGL_ALWAYS_SOFTWARE=1 DISPLAY=:98
Xvfb :98 -screen 0 1280x720x24 +extension Composite >/dev/null 2>&1 & sleep 2; openbox >/dev/null 2>&1 &
shot() { import -window root -quality 84 "out/$1.jpg"; echo "shot $1"; }
D() { import -window root out/$1.png; for t in 1 2 3 4 5 6 7 8; do [ "$(convert out/$1.png -format '%[fx:mean>0.003]' info:)" = 1 ] && break; sleep 0.3; import -window root out/$1.png; done; convert out/$1.png -quality 85 out/$1.jpg; rm out/$1.png; echo "shot $1"; }
r() { python3 tools/ci/rcon.py "$@" | cut -c1-200; }
MOUSE() { xdotool "$@"; }
# the view is from the side: the crosshair goes to a place in the window, or to the other side of the figure
look() { LOOK=$((${LOOK:-1}*-1)); if [ $LOOK = 1 ]; then at 750 360; else at 530 360; fi; sleep "${1:-0.4}"; }
at() { for i in 1 2 3; do MOUSE mousemove_relative -- -500 300; sleep 0.05; done; MOUSE mousemove_relative -- $((($1-13)/3)) $((($2-713)/3)); sleep 0.05; MOUSE mousemove_relative -- $((($1-13)/3)) $((($2-713)/3)); sleep 0.05; MOUSE mousemove_relative -- $((($1-13)-($1-13)/3*2)) $((($2-713)-($2-713)/3*2)); sleep 0.15; }
key() { xdotool key "$1"; sleep "${2:-0.6}"; }
STEVE=; [ "$SET" = steve ] && { SET=guns; STEVE=1; } # the guns in the hands of an ordinary player, to compare
case $SET in
  flat) MODS="lithium"; OWN="jade" ;;
  third) MODS="lithium do-a-barrel-roll"; OWN="leawind-third-person dynamiccrosshair" ;;
  mobs) MODS="touhou-little-maid naturalist legendary-monsters mutant-monsters critters-and-companions guard-villagers illager-invasion aquamirae enderman-overhaul creeper-overhaul"; OWN="subtle-effects" ;;
  trains) MODS="create create-aeronautics create-big-cannons create-steam-n-rails interiors createaddition create-connected create-deco"; OWN="jade" ;;
  tech) MODS="immersiveengineering ad-astra refined-storage iron-jetpacks cc-tweaked iron-furnaces security-craft automobility"; OWN="jei" ;;
  tales) MODS="vampirism mermod runes elemental-wizards-rpg forcemaster-rpg-class galosphere"; OWN="enhancedvisuals" ;;
  carts) MODS="astikorcarts-redux boatload horseman gliders gravestone-mod dynamictrees yungs-better-dungeons bartering-station"; OWN="sound-physics-remastered particle-rain make_bubbles_pop ambientsounds" ;;
  lanes) MODS="lithium naturalist mutant-monsters touhou-little-maid cobblemon geckolib"; OWN="jade sodium" ;;
  plain) MODS="ferrite-core"; OWN="" ;;
  anim) MODS="better-combat simply-swords combat-roll parcool emotecraft cut-through immersive-armors wizards carry-on mermod woodwalkers touhou-little-maid timeless-and-classics-zero do-a-barrel-roll supplementaries immersive-melodies exposure vampirism goety irons-spells-n-spellbooks=1.21.1-3 ars-nouveau cobblemon curios artifacts icarus aether quark naturalist vics-point-blank paragliders immersive-aircraft create"; OWN="sodium iris lithium xaeros-minimap xaeros-world-map subtle-effects lambdynamiclights dynamic-fps badoptimizations jade jei fancymenu not-enough-animations entity-model-features entitytexturefeatures wavey-capes entityculling immediatelyfast modernfix essential" ;;
  caves) MODS="lithium"; OWN="embeddium entityculling" ;;
  caves2) MODS="lithium scalablelux"; OWN="sodium sodium-extra reeses-sodium-options moreculling bettergrassify badoptimizations entityculling simple-voice-chat sound-physics-remastered" ;;
  hands) MODS="lithium"; OWN="controlify freecam just-zoom zoomify physicsmod invmove punchy-fpa fancy-player-animation player-animation-library" ;;
  worlds) MODS="oh-the-biomes-weve-gone the-undergarden the-twilight-forest lets-do-vinery lets-do-meadow promenade tectonic paradise-lost"; OWN="fancymenu" ;;
  arms) MODS="geckolib mythic-upgrades better-archeology guns_plus_plus lr-tactical-1.21.1 timeless-and-classics-zero basicweapons enchanting-infuser"; OWN="item-borders legendary-tooltips" ;;
  mounts) MODS="cobblemon cobblemon-journey-mounts cobblemon-fight-or-flight-reborn cobblemon-mega-showdown better-climbing"; OWN="rctmod" ;;
  rails) MODS="create minecraft-transit-railway dragonlib create-railways-navigator estrogen create-new-age create-dreams-and-desires create-diesel-generators create-enchantment-industry create-ore-excavation create-stuff-additions"; OWN="jade" ;;
  shapes) MODS="woodwalkers remorphed villagersplus"; OWN="ping-wheel" ;;
  works) MODS="powah industrial-foregoing pneumaticcraft-repressurized sophisticated-storage just-hammers veinminer productivebees mystical-agriculture extended-ae ae2 mekanism"; OWN="emi" ;;
  origins) MODS="neo-origins"; OWN="jade" ;;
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
  models) MODS="custom-player-models"; OWN="essential figura" ;;
  modpack) MODS="biomes-o-plenty terralith yungs-better-dungeons yungs-better-mineshafts dungeons-and-taverns waystones farmers-delight supplementaries amendments handcrafted another-furniture lootr comforts toms-storage polymorph visual-workbench chipped travelersbackpack sophisticated-backpacks artifacts better-combat simply-swords cut-through easy-anvils natures-compass open-parties-and-claims naturalist creeper-overhaul friends-and-foes immersive-armors simple-voice-chat cherished-worlds moonlight quark"; OWN="jei emi jade journeymap sodium iris appleskin mouse-tweaks controlling fancymenu sound-physics-remastered ambientsounds shulkerboxtooltip inventory-profiles-next enchantment-descriptions legendary-tooltips item-borders better-advancements betterf3 chat-heads 3dskinlayers wavey-capes not-enough-animations entityculling immediatelyfast modernfix particle-rain visuality eating-animation" ;;
esac
python3 tools/ci/mods.py run/mods $MODS; python3 tools/ci/mods.py run/clientmods $OWN; ls run/mods run/clientmods
echo eula=true > run/eula.txt
printf 'online-mode=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\ngenerate-structures=false\nenable-rcon=true\nrcon.password=test\nview-distance=6\n' > run/server.properties
mkdir -p run-a/config; cp -r run/mods run-a/; cp run/clientmods/* run-a/mods/ 2>/dev/null; [ -n "$STEVE" ] && echo STICK-ARqwoBqwoBqwoGRkZGRkMjIAAAAAAAAAAA > run-a/config/stickcraft.txt
printf 'version:3955\nonboardAccessibility:false\nnarrator:0\nrenderDistance:5\ntutorialStep:none\nskipMultiplayerWarning:true\njoinedFirstServer:true\nguiScale:2\nsoundCategory_master:0.0\nmaxFps:30\nkey_key.freecam.toggle:key.keyboard.u\n' > run-a/options.txt
(./gradlew runServer --no-daemon > out/server.log 2>&1) &
for i in $(seq 200); do grep -q "RCON running" out/server.log && break; sleep 2; done
grep -q "RCON running" out/server.log || { grep -nE "ERROR|Exception|requires|Missing" out/server.log | head -30 | cut -c1-300; tail -40 out/server.log | cut -c1-300; exit 1; }
r "gamerule doDaylightCycle false" "gamerule doMobSpawning false" "gamerule doWeatherCycle false" "gamerule sendCommandFeedback false" "time set 2000" "setworldspawn 0 -60 0" "gamerule spawnRadius 0" "op Tester"
(./gradlew runClientA $([ $SET = plain -o $SET = anim ] && echo -Pfilm) --no-daemon > out/a.log 2>&1) &
for i in $(seq 200); do grep -q "Tester joined the game" out/server.log && break; sleep 2; done
grep -q "Tester joined the game" out/server.log || { shot nojoin; grep -nE "ERROR|Exception|requires|Missing" out/a.log | head -40 | cut -c1-300; exit 1; }
sleep 30; xdotool mousemove 640 360 click 1; sleep 1; shot 00-start
r "gamemode creative Tester" "clear Tester" "tp Tester 0 -60 0 0 8"; sleep 2; at 750 360; shot 01-right; look; shot 02-left; look; xdotool keydown d; sleep 0.6; shot 03-walk; xdotool key space; sleep 0.25; shot 04-jump; xdotool keyup d; sleep 0.8; key w; key w; shot 05-deeper; r "tp Tester 0 -60 0 0 8"; sleep 0.5
drive() { N=$(echo $1 | tr ':' '-'); r "tp Tester 0 -60 0" "summon $1 0 -60 0.5${2:+ $2}" "ride Tester mount @e[type=$1,limit=1]"; sleep 2; shot 10-ride-$N; pos; xdotool keydown d keydown space; sleep ${3:-2.5}; shot 10-ride-$N-right; pos; xdotool keyup d; xdotool keydown a; sleep ${3:-3.5}; shot 10-ride-$N-left; pos; xdotool keyup a keyup space; r "ride Tester dismount" "kill @e[type=$1]" "tp Tester 0 -60 0"; }
pos() { r "data get entity ${1:-Tester} Pos"; }
give() { r "item replace entity Tester weapon.mainhand with $1"; sleep "${2:-1}"; }
wear() { python3 tools/ci/ids.py run/mods sets $1 ${2:-3} | { n=0; while read h c l f; do n=$((n+1)); r "item replace entity Tester armor.head with $h" "item replace entity Tester armor.chest with $c" "item replace entity Tester armor.legs with $l" "item replace entity Tester armor.feet with $f" </dev/null; sleep 1.5; shot 30-wear-$1-$n </dev/null; done; }; r "clear Tester"; }
holds() { n=0; for i in $(python3 tools/ci/ids.py run/mods find $1 "$2" ${3:-3}); do n=$((n+1)); echo "holds $i"; give $i 1.5; shot 31-hold-$1-$n; xdotool mousedown 3; sleep 0.8; shot 31-hold-$1-$n-used; xdotool mouseup 3; sleep 0.5; [ -n "$4" ] && key Escape 0.3; done; give air 0.3; }
case $SET in
  lanes)
    at() { :; }; where() { for m in husk cow villager bat slime iron_golem naturalist:bear mutantmonsters:mutant_zombie; do echo "$1 $m $(r "data get entity @e[type=$m,limit=1] Pos" | grep -o "\[.*")"; done; }
    r "effect give Tester resistance infinite 5 true" "gamemode survival Tester" "summon husk 8 -60 -5" "summon cow -5 -60 6" "summon villager -7 -60 -8" "summon bat 4 -57 7" "summon slime 9 -60 9 {Size:1}" "summon iron_golem -10 -60 3" "summon naturalist:bear 11 -60 -6"; where before; shot 10-before; sleep 6; where "after 6 s, lane 0:"; shot 11-after; key w 0.5; key w 0.5; key w 2.5; pos; where "3 deeper, lane -3:"; shot 12-deeper; key s 0.3; key s 0.3; key s 2.5; sleep 1; shot 13-back
    key h 4; pos; where "turned, lane x=0:"; shot 14-turned; key h 1; key h 1; key h 3; r "kill @e[type=!player]" "fill -3 -60 -4 3 -58 -4 stone" "fill -3 -60 -8 3 -58 -8 stone" "fill -3 -60 -7 -3 -58 -5 stone" "fill 3 -60 -7 3 -58 -5 stone" "summon cow 0 -60 -5.5" "fill 8 -63 -9 12 -61 -7 lava" "summon villager 10 -60 -10.5"; sleep 6; where "cow in a pen, villager behind lava:"; shot 15-pen; r "kill @e[type=!player]" "gamemode creative Tester" "summon mutantmonsters:mutant_zombie 9 -60 7"; sleep 5; where giant; shot 16-giant; r "gamemode survival Tester"; for n in 1 2 3; do sleep 1.5; shot 17-fight$n; done; r "gamemode creative Tester" ;;
  plain|anim)
    film() { for n in $(seq $2); do import -window root -crop 200x170+520+300 +repage "out/f-$1-$n.png"; done; convert out/f-$1-*.png +append out/$1.jpg; rm out/f-$1-*.png; echo "film $1"; }
    run() { r "tp Tester 0 -60 0"; sleep 1; film $1-1stand 5; xdotool keydown d; sleep 0.3; film $1-2walk 7; sleep 2; xdotool keydown Control_L; sleep 0.3; film $1-3run 7; xdotool key space; film $1-4jump 6; xdotool keyup d keyup Control_L; film $1-5stop 5; }
    r "gamemode survival Tester" "effect give Tester resistance infinite 5 true"; run a-empty; give diamond_sword; run b-sword; for n in 1 2 3; do xdotool click 1; film b-sword-6hit$n 4; done; give bread; film c-bread 3
    [ $SET = anim ] && { give simplyswords:diamond_claymore; run d-claymore; xdotool click 1; film d-claymore-6hit 6; give "tacz:modern_kinetic_gun[minecraft:custom_data={GunId:\"tacz:ak47\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:10,HasBulletInBarrel:1b}]"; run e-gun; give air; r "emotes play Waving Tester"; sleep 1; film f-emote 6; }; r "gamemode creative Tester" ;;
  caves|caves2)
    r "fill -12 -52 -14 12 -61 14 stone" "fill -7 -58 -1 7 -55 1 air" "fill -7 -58 2 7 -55 14 stone" "setblock 3 -58 0 chest[facing=south]" "setblock 4 -58 0 furnace[facing=south]" "setblock -3 -58 0 red_bed[facing=east,part=foot]" "setblock -4 -58 -1 torch" "setblock 5 -58 -1 lantern" "setblock 2 -58 -1 oak_sign" "tp Tester 0 -58 0" "summon zombie -2 -58 0.5 {NoAI:1b}" "summon cow 6 -58 0.5 {NoAI:1b}" "summon stickcraft:crew 1.8 -58 0.5 {NoAI:1b}" "item replace entity Tester armor.head with diamond_helmet"; sleep 3; shot 10-cave; key s 1.5; shot 11-nearer; key w 1; sleep 1; shot 12-back; key h 3; shot 13-turned; key h 1; key h 1; key h 2; shot 14-again ;;
  hands)
    shot 10; give diamond_sword 1; xdotool click 1; sleep 0.2; shot 11-swing; xdotool keydown c; sleep 1; shot 12-zoom; xdotool keyup c; xdotool keydown z; sleep 1; shot 12-zoom-z; xdotool keyup z; xdotool keydown d; sleep 0.8; shot 13-walk; xdotool keyup d; key u 1; shot 14-freecam; xdotool keydown d; sleep 1; shot 15-freecam; xdotool keyup d; key u 1; shot 16-back ;;
  worlds)
    for d in undergarden:undergarden twilightforest:twilight_forest paradise_lost:paradise_lost minecraft:overworld; do r "effect give Tester resistance 100 5 true" "execute in $d run tp Tester 100 90 100" "execute in $d run fill 97 88 100 103 88 100 stone" "execute in $d positioned 100 200 100 run spreadplayers 100 100 1 4 false Tester"; sleep 9; shot 10-$(echo $d | tr ':' '-'); pos; xdotool keydown d; sleep 1.5; xdotool keyup d; sleep 1; shot 11-$(echo $d | tr ':' '-'); done; r "execute in minecraft:overworld run tp Tester 0 -60 0"; for m in $(python3 tools/ci/ids.py run/mods mobs "^(twilightforest|undergarden|promenade|biomeswevegone):" 60 | tr ' ' '\n' | shuf -n 8 --random-source=/dev/zero); do r "summon $m 2.5 -60 0.5 {NoAI:1b}"; sleep 1; shot 20-$(echo $m | tr ':' '-'); r "kill @e[type=!player]"; done ;;
  arms)
    holds soulsweapons "sword|scythe|spear|bow|staff" 5; wear soulsweapons 2; holds mythicupgrades "sword|axe" 2; wear mythicupgrades 1; holds jeg "rifle|pistol|shotgun|smg|minigun" 4; holds guns_plus_plus "." 3; holds lrtactical "." 3; holds basicweapons "." 4; holds betterarcheology "." 2 ;;
  mounts)
    for m in charizard rapidash lapras; do r "execute as Tester at Tester run pokespawnat 2 -60 0 $m level=50"; sleep 2; shot 10-$m; r "ride Tester mount @e[type=cobblemon:pokemon,limit=1]"; sleep 1; shot 11-$m-ride; xdotool keydown d; sleep 1.5; shot 12-$m-right; pos; xdotool keyup d; r "ride Tester dismount" "kill @e[type=cobblemon:pokemon]" "tp Tester 0 -60 0"; sleep 0.5; done ;;
  rails)
    for i in $(python3 tools/ci/ids.py run/mods find estrogen "." 4) $(python3 tools/ci/ids.py run/mods find create_sa "jetpack|exo|drill|axe|arm" 5); do give $i 1; shot 10-$(echo $i | tr ':' '-'); done; wear create_sa 2; r "fill -20 -60 0 20 -60 0 create:track[shape=xo]" "setblock 3 -60 -2 create_new_age:energiser_t1" "setblock 5 -60 -2 createdieselgenerators:diesel_engine"; sleep 1.5; shot 20-track; for m in $(python3 tools/ci/ids.py run/mods mobs "^(mtr|estrogen)" 3); do drive $m; done ;;
  shapes)
    shot 10; for c in "walkers switchShape Tester minecraft:wolf" "remorphed addShape Tester minecraft:wolf"; do r "$c"; done; r "help walkers"; sleep 2; shot 11-wolf; xdotool keydown d; sleep 1; shot 12-wolf; xdotool keyup d; r "walkers switchShape Tester normal"; sleep 2; shot 13-again ;;
  works)
    r "setblock 2 -60 0 powah:energy_cell_basic" "setblock 3 -60 0 powah:reactor_basic" "setblock 4 -60 0 industrialforegoing:dissolution_chamber" "setblock 5 -60 0 pneumaticcraft:air_compressor" "setblock -2 -60 0 sophisticatedstorage:chest" "setblock -3 -60 0 sophisticatedstorage:barrel" "setblock -4 -60 0 mekanism:digital_miner" "setblock 7 -60 0 productivebees:advanced_oak_beehive"; sleep 2; shot 10-machines; at 660 150; holds justhammers "hammer" 2; holds pneumaticcraft "minigun|jackhammer|drone|wrench" 4; holds industrialforegoing "infinity" 4; wear pneumaticcraft 2; wear mysticalagriculture 2 ;;
  origins)
    shot 10; for n in 1 2 3; do xdotool mousemove 120 195 click 1; sleep 0.7; shot 11-pick$n; xdotool mousemove 740 695 click 1; sleep 1; shot 12-next$n; done; key Escape 1; shot 13 ;;
  flat)
    r "fill -6 -60 -1 6 -55 -1 stone_bricks" "give Tester torch 9" "give Tester furnace 9" "give Tester chest 9" "give Tester stone 64" "give Tester diamond_pickaxe"; sleep 1.5
    key 1; at 750 330; xdotool click 3; sleep 0.5; at 530 330; xdotool click 3; sleep 0.5; key 2; at 760 430; xdotool click 3; sleep 0.5; key 3; at 470 430; xdotool click 3; sleep 0.5; key 4; at 545 430; xdotool click 3; sleep 0.5; shot 10-built; key Escape; shot 10-built-clear; key Escape
    for b in wall_torch furnace chest stone; do for x in -3 -2 -1 1 2 3; do for y in -60 -59 -58; do r "execute if block $x $y 0 $b run say IS $b $x $y" "execute if block $x $y 0 $b$([ $b = stone ] || echo "[facing=south]") run say FRONT $b $x $y" | grep -i "say\|passed\|IS" ; done; done; done; grep -oE "(IS|FRONT) (wall_torch|furnace|chest|stone) .*" out/server.log | sort | uniq -c
    key 5; at 760 250; xdotool click 1; sleep 0.5; shot 11-mined-behind; r "clear Tester" "fill -6 -60 -1 6 -55 0 air" "give Tester diamond_sword" "summon zombie 1.6 -60 2.5 {NoAI:1b,PersistenceRequired:1b}"; sleep 1; at 745 400; shot 12-in-front; xdotool click 1; sleep 0.4; shot 13-hit; r "data get entity @e[type=zombie,limit=1] Health" "kill @e[type=zombie]" "summon zombie 1.9 -60 -1.5 {NoAI:1b}"; sleep 1.5; at 735 400; shot 14-behind; xdotool click 1; sleep 0.3; shot 14-hit-behind; r "data get entity @e[type=zombie,limit=1] Health" "kill @e[type=zombie]" "clear Tester" "summon pig 1.9 -60 0.5 {NoAI:1b}"; at 740 425; sleep 0.5; key x 1; shot 15-lift; r "data get entity @e[type=pig,limit=1] Pos"; at 1000 200; key x 0.4; shot 16-throw; sleep 1; r "data get entity @e[type=pig,limit=1] Pos" "kill @e[type=pig]"
    r "fill -40 -61 -1 40 -61 1 water" "tp Tester 0 -60 0"; drive boat; r "summon boat 0 -60 0.5" "ride Tester mount @e[type=boat,limit=1]"; sleep 1; key w 1.5; pos; r "ride Tester dismount" "kill @e[type=boat]" "fill -40 -61 -1 40 -61 1 grass_block"
    drive horse "{Tame:1b,SaddleItem:{id:\"minecraft:saddle\",count:1}}"; r "fill -30 -60 0 30 -60 0 powered_rail[shape=east_west,powered=true]"; drive minecart; r "fill -30 -60 0 30 -60 0 air"
    r "item replace entity Tester armor.chest with elytra" "gamemode survival Tester" "tp Tester 0 -20 0"; sleep 0.5; key space 0.1; xdotool keydown d; sleep 0.8; shot 20-glide; sleep 0.5; shot 21-glide; xdotool keyup d; pos; r "effect give Tester slow_falling 10"; sleep 4; r "gamemode spectator Tester"; sleep 1; key w; key w; shot 22-spectator; pos; r "gamemode creative Tester" "clear Tester" "tp Tester 0 -60 0" "fill 3 -60 -3 3 -57 3 bricks" "fill -3 -60 -3 -3 -57 3 oak_planks"; sleep 1; shot 23-before; for n in east south west north; do key h 2.5; shot 24-turned-$n; done ;;
  third)
    shot 10; xdotool mousedown 3; sleep 0.5; shot 11; xdotool mouseup 3; r "give Tester bow" "give Tester arrow 9"; xdotool mousedown 3; sleep 1.2; shot 12-bow; xdotool mouseup 3; sleep 0.4; shot 13-shot; r "item replace entity Tester armor.chest with elytra" "tp Tester 0 -20 0"; key space 0.1; xdotool keydown d; sleep 1; shot 14-glide; xdotool keyup d ;;
  mobs)
    for m in touhou_little_maid:maid naturalist:bear naturalist:lion legendary_monsters:overgrown_colossus mutantmonsters:mutant_zombie crittersandcompanions:otter guardvillagers:guard illagerinvasion:basher aquamirae:anglerfish endermanoverhaul:cave_enderman creeperoverhaul:jungle_creeper; do r "summon $m 2.5 -60 0.5 {NoAI:1b}"; sleep 1.2; shot 20-$(echo $m | tr ':' '-'); r "kill @e[type=!player]"; sleep 0.3; done; r "gamemode survival Tester" "give Tester diamond_sword" "summon mutantmonsters:mutant_zombie 4 -60 0.5"; sleep 3; for n in 1 2 3; do xdotool click 1; sleep 0.5; shot 30-fight$n; done; r "gamemode creative Tester" "kill @e[type=!player]" ;;
  trains)
    r "fill -8 -60 -1 -2 -56 -1 create:andesite_casing" "setblock 2 -60 0 create:large_cogwheel[axis=z]" "setblock 4 -60 0 create:mechanical_press" "setblock 5 -60 0 create:fluid_tank" "setblock -4 -60 0 createbigcannons:cast_iron_cannon_chamber[facing=east]" "setblock -3 -60 0 createbigcannons:cast_iron_cannon_barrel[facing=east]" "setblock 3 -60 2 create:mechanical_drill[facing=east]" "setblock 1 -60 0 create:seat" "setblock 1 -60 0 create:white_seat"; sleep 1.5; shot 10-machines; at 710 440; xdotool click 3; sleep 1; shot 11-seat; key Shift_L 1; key s 1; shot 12-nearer; key w 1; key w 1; shot 13-deeper; key h 3; shot 14-turned; key h 1; key h 1; key h 2
    for i in $(python3 tools/ci/ids.py run/mods find createbigcannons "autocannon|shell" 2) $(python3 tools/ci/ids.py run/mods find aeronautics "." 4) $(python3 tools/ci/ids.py run/mods find simulated "." 6); do give $i 1; shot 20-$(echo $i | tr ':' '-'); done; key Shift_L 0.5; r "ride Tester dismount" "tp Tester 20 -60 0" "fill 22 -55 0 26 -54 0 oak_planks" "setblock 24 -53 0 furnace" "execute as Tester at Tester run sable assemble area 22 -55 0 26 -53 0" "help sable assemble area"; sleep 0.7; shot 30-ship; sleep 2; shot 31-ship; key h 2.5; shot 32-ship-turned ;;
  tech)
    r "setblock 2 -60 0 immersiveengineering:coke_oven" "setblock 3 -60 0 refinedstorage:controller" "setblock 4 -60 0 computercraft:computer_normal[facing=south]" "setblock 5 -60 0 ironfurnaces:iron_furnace[facing=south]" "setblock -2 -60 0 securitycraft:keypad"; sleep 1.5; shot 10-machines; r "fill -9 -60 0 9 -60 0 air"; holds immersiveengineering "revolver|railgun|chemthrower|drill$" 4; wear immersiveengineering 1; wear ad_astra 3; r "item replace entity Tester armor.chest with ironjetpacks:jetpack"; sleep 1; shot 12-jetpack; r "clear Tester"; for v in ad_astra:tier_1_rover ad_astra:tier_1_rocket automobility:automobile; do [ $v = ad_astra:tier_1_rover ] && drive $v "{FluidContainer:{StoredAmount:3000L,StoredFluid:{id:\"ad_astra:fuel\"}}}"; drive $v; done ;;
  tales)
    wear vampirism 3; holds vampirism "crossbow|axe|sword" 3; wear elemental_wizards_rpg 2; wear forcemaster_rpg 2; holds elemental_wizards_rpg "staff|wand" 2; holds forcemaster_rpg "knuckle|fist|staff" 2; r "summon vampirism:vampire 2.5 -60 0.5 {NoAI:1b}"; sleep 1; shot 40-vampire ;;
  carts)
    r "summon horse 2 -60 0.5 {NoAI:1b,Tame:1b}"; for c in $(python3 tools/ci/ids.py run/mods mobs "^astik" 4); do r "summon ${c} -2 -60 0.5"; sleep 1; shot 10-$(echo $c | tr ":" "-"); r "kill @e[type=$c]"; done; r "kill @e[type=horse]"; holds gliders "glider" 2; holds astikorcarts "." 2; r "tp Tester 0 -25 0"; xdotool keydown d; sleep 1; shot 20-glider; xdotool keyup d; sleep 2; r "fill -40 -61 -1 40 -61 1 water"; for c in $(python3 tools/ci/ids.py run/mods mobs "^(boatload|blueprint|gliders)" 3); do drive $c; done ;;
  guns)
    for g in ak47 glock_17 m95; do give "tacz:modern_kinetic_gun[minecraft:custom_data={GunId:\"tacz:$g\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:10,HasBulletInBarrel:1b}]" 2; shot 10-tacz-$g; xdotool mousedown 3; sleep 0.8; shot 10-tacz-$g-aim; xdotool mouseup 3; sleep 0.5; done; look; shot 11-tacz-eyes; look; look; r "tp Tester 0 -60 0 60 8"; sleep 1; shot 12-tacz-side; r "tp Tester 0 -60 0 0 8"
    for i in $(python3 tools/ci/ids.py run/mods find pointblank "^(ak47|m4a1|glock17|deserteagle|aug|mp5)$" 3) $(python3 tools/ci/ids.py run/mods find jeg "rifle|pistol|shotgun" 2); do echo "gun $i"; give $i 2; sleep 3; shot 13-$(echo $i | tr ':' '-'); xdotool mousedown 3; sleep 0.8; shot 13-$(echo $i | tr ':' '-')-aim; xdotool mouseup 3; sleep 0.5; done ;;
  moves)
    r "setblock 2 -60 0 barrel" "tp Tester 0 -60 0 0 40"; at 745 430; sleep 0.5; xdotool keydown Shift_L; sleep 0.3; xdotool click 3; sleep 0.8; xdotool keyup Shift_L; sleep 1; shot 10-carry-eyes; look; r "tp Tester 0 -60 0 0 8"; sleep 0.8; shot 10-carry-back; look; shot 10-carry-front; r "tp Tester 0 -60 0 150 8"; sleep 0.8; xdotool keydown a; sleep 0.6; shot 11-carry-walk; xdotool keyup a; r "clear Tester" "kill @e[type=item]"
    r "summon pig 1.9 -60 0.5 {NoAI:1b}" "tp Tester 0 -60 0 0 30"; at 740 425; sleep 1; xdotool keydown Shift_L; sleep 0.3; xdotool click 3; sleep 0.8; xdotool keyup Shift_L; sleep 0.8; look; look; r "tp Tester 0 -60 0 150 8"; sleep 0.8; shot 12-carry-pig; xdotool keydown Shift_L; sleep 0.3; xdotool click 3; sleep 0.5; xdotool keyup Shift_L; r "kill @e[type=pig]" "fill 6 -60 0 9 -59 0 stone" "gamemode survival Tester" "tp Tester 0 -60 0 0 8"
    key r 0.15; shot 13-roll-a; sleep 0.15; shot 13-roll-b; sleep 1; r "tp Tester 0 -60 0 0 8"; xdotool keydown Control_L keydown d; for n in 1 2 3 4 5 6; do sleep 0.25; shot 14-vault$n; done; xdotool keyup d keyup Control_L; r "gamemode creative Tester" "tp Tester 0 -60 0 0 8"
    holds immersive_melodies "^(lute|flute|bagpipe|piano|trumpet)$" 3 gui; holds exposure "^camera$" 1; holds supplementaries "^(flute|bubble_blower|lantern|slingshot)$" 3; r "summon boat 1 -60 2" "ride Tester mount @e[type=boat,limit=1]"; sleep 1; shot 20-boat; xdotool keydown d; sleep 0.8; shot 21-rowing; xdotool keyup d ;;
  casters)
    wear wizards 3; wear paladins 2; wear rogues 2; wear archers 2; holds wizards "^(staff|wand)_" 3; holds paladins "claymore|hammer|mace|staff" 2; holds rogues "dagger|sickle|glaive|axe" 2; holds archers "spear|bow" 2 ;;
  beasts)
    wear cataclysm 2; holds cataclysm "incinerator|void|meat|claw|laser" 3; wear mowziesmobs 2; holds mowziesmobs "axe|spear|ice" 2; wear goety 2; holds goety "wand|staff" 2; wear deeperdarker 1; r "pokespawnat 2 -60 4 pikachu level=10" "summon cobblemon:pokemon 2 -60 4"; sleep 2; shot 40-pokemon; holds cobblemon "^poke_ball$" 1 ;;
  rides)
     for v in immersive_aircraft:biplane immersive_aircraft:gyrodyne immersive_aircraft:airship man_of_many_planes:scarlet_biplane; do drive $v "" 7; r "ride Tester dismount" "kill @e[type=$v]" "tp Tester 0 -60 0 0 8"; sleep 0.5; done
    r "fill -60 -61 -4 60 -61 4 water" "summon smallships:cog 0 -60 0.5" "ride Tester mount @e[type=smallships:cog,limit=1]"; sleep 2; key r 1; pos; xdotool keydown d; sleep 6; shot 10-ship-right; pos; xdotool keyup d keydown a; sleep 8; shot 10-ship-left; pos; xdotool keyup a; r "ride Tester dismount" "kill @e[type=smallships:cog]" "fill -60 -61 -4 60 -61 4 grass_block" "tp Tester 0 -60 0"
    r "item replace entity Tester armor.chest with create_jetpack:jetpack"; give paraglider:paraglider 2; shot 11-jetpack; r "clear Tester" "fill -4 -60 3 4 -60 3 create:cogwheel[axis=z]" "fill -4 -60 -3 4 -60 -3 create:cogwheel[axis=z]" "fill -4 -60 0 -2 -60 0 create:large_cogwheel[axis=z]" "tp Tester 0 -60 0 180 0"; sleep 2; shot 12-flat-create; key s 1.5; key s 1.5; key s 2; key s 2; shot 13-flat-create-nearer; key w 1.5; key w 2; shot 14-flat-create-back ;;
  knights)
    wear magistuarmory 4; holds magistuarmory "zweihander|halberd|pike|shield" 4; wear fantasy_armor 4; wear advancednetherite 1; for i in $(python3 tools/ci/ids.py run/mods find simplehats "." 400 | tr ' ' '\n' | shuf -n 3 --random-source=/dev/zero); do r "item replace entity Tester armor.head with $i"; sleep 1.2; shot 32-hat-$(echo $i | tr ':' '-'); done; for i in $(python3 tools/ci/ids.py run/mods find icarus "wings" 2); do r "item replace entity Tester armor.head with air" "curios add back Tester" "curios replace back 0 Tester with $i"; sleep 1.2; look; look; shot 33-wings-$(echo $i | tr ':' '-'); look; done ;;
  views)
    sleep 30; shot 10; give torch 1.5; shot 11; key h 5; shot 12-turned; key w 1; shot 13; key h 2; key h 2; key h 2 ;;
  models)
    shot 10; shot 11-flat; key e 1.5; shot 12-inventory; key Escape ;;
  modpack)
    give simplyswords:diamond_claymore 1.5; xdotool click 1; sleep 0.25; shot 10-swing; r "item replace entity Tester armor.chest with immersive_armors:steampunk_chestplate" "curios add back Tester" "curios replace back 0 Tester with sophisticatedbackpacks:backpack"; sleep 1.5; look; look; shot 11-backpack; key j 2; shot 11-journeymap; key Escape 1; key Escape 1; shot 11-closed; key alt+h 4; shot 12-turned; key alt+h 1; key alt+h 1; key alt+h 3; key e 2; shot 13-inventory; key Escape ;;
  fights)
    give simplyswords:diamond_claymore 2; shot 10-claymore; for i in 1 2 3; do xdotool click 1; sleep 0.25; shot 11-swing$i-a; sleep 0.25; shot 11-swing$i-b; sleep 0.9; done
    give simplyswords:diamond_katana 1.5; look; look; xdotool click 1; sleep 0.3; shot 12-katana; sleep 0.8; look; look; give netherite_sword; xdotool click 1; sleep 0.25; shot 13-sword; sleep 1
    give simplyswords:diamond_spear 1.5; shot 14-spear; xdotool click 1; sleep 0.3; shot 15-spear; sleep 1
    look; look; look; look; look; shot 16-eyes; xdotool click 1; sleep 0.3; shot 17-eyes-swing; sleep 0.8; r "tp Tester 0 -60 0 0 60"; sleep 1; shot 18-looking-down; r "tp Tester 0 -60 0 0 8"
    look; look; give air; r "emotes play Waving Tester"; sleep 1; shot 21-emote; sleep 0.5; shot 22-emote ;;
  looks)
    for s in head chest legs feet; do case $s in head) n=helmet;; chest) n=chestplate;; legs) n=leggings;; feet) n=boots;; esac; r "item replace entity Tester armor.$s with irons_spellbooks:pyromancer_$n"; done; sleep 2; shot 10-pyromancer; look; look; shot 11-pyromancer-back; look
    for s in head chest legs feet; do case $s in head) n=helmet;; chest) n=chestplate;; legs) n=leggings;; feet) n=boots;; esac; r "item replace entity Tester armor.$s with irons_spellbooks:netherite_mage_$n"; done; sleep 2; shot 12-mage
    r "item replace entity Tester armor.head with immersive_armors:steampunk_helmet" "item replace entity Tester armor.chest with immersive_armors:steampunk_chestplate" "item replace entity Tester armor.legs with immersive_armors:steampunk_leggings" "item replace entity Tester armor.feet with immersive_armors:steampunk_boots"; sleep 2; shot 13-steampunk
    r "item replace entity Tester armor.head with air" "item replace entity Tester armor.legs with air" "item replace entity Tester armor.feet with air" "item replace entity Tester armor.chest with iron_chestplate" "curios add back Tester" "curios replace back 0 Tester with elytra"; sleep 2; look; look; shot 14-elytra-slot; look
    give irons_spellbooks:gold_spell_book; xdotool mousedown 3; sleep 0.7; shot 15-casting; xdotool mouseup 3; sleep 1; key e 2; shot 16-inventory; key Escape ;;
  builds)
    r "item replace entity Tester armor.head with create:goggles" "item replace entity Tester armor.chest with create:copper_backtank" "item replace entity Tester armor.feet with create:copper_diving_boots"; give create:wrench 2; shot 10-create; look; look; shot 11-create-back; look
    r "item replace entity Tester armor.chest with mekanism:jetpack" "item replace entity Tester armor.head with mekanism:mekasuit_helmet" "item replace entity Tester armor.feet with mekanism:free_runners"; give mekanism:atomic_disassembler 2; shot 12-mekanism; r "item replace entity Tester armor.chest with mekanism:mekasuit_bodyarmor" "item replace entity Tester armor.legs with mekanism:mekasuit_pants"; sleep 2; shot 13-mekasuit
    r "clear Tester" "fill -10 -60 0 -4 -60 0 create:andesite_casing" "setblock -5 -59 0 create:cogwheel[axis=z]" "setblock -6 -59 0 create:water_wheel[facing=south]" "setblock -7 -59 0 mekanism:digital_miner" "setblock -8 -59 0 farmersdelight:stove" "setblock -9 -59 0 waystones:waystone" "setblock -4 -59 0 ae2:charger" "setblock -4 -60 -2 create:large_cogwheel[axis=z]" "gamemode survival Tester" "give Tester farmersdelight:stove 3" "give Tester create:cogwheel 4" "give Tester mekanism:steel_casing 4" "give Tester ae2:certus_quartz_wrench" "give Tester farmersdelight:hamburger 3" "give Tester waystones:waystone" "tp Tester 0 -60 0 180 0"; sleep 1; look
    J=j; grep -q "Go to the desktop: ALT" out/a.log && J=alt+j; key $J 1; for i in $(seq 40); do grep -q "Desktop mode is ready" out/a.log && break; sleep 1; done; sleep 6; D 20-desktop
    n=0; for k in 1 2 3 6; do xdotool key $k; sleep 0.3; xdotool mousemove $((730+n*48)) 690; xdotool mousedown 3; sleep 0.3; xdotool mouseup 3; sleep 0.6; n=$((n+1)); done; D 21-their-blocks
    key 5 0.3; xdotool mousemove 500 300 mousedown 3; sleep 2.5; xdotool mouseup 3; sleep 1; D 22-ate
    xdotool keydown a; sleep 5; xdotool keyup a; for i in 1 2 3 4 5 6 7; do xdotool mousemove 5 560 click 1; sleep 0.5; done; xdotool keydown a; sleep 2; xdotool keyup a; sleep 5; D 23-out; xdotool keydown a; sleep 0.8; xdotool keyup a; sleep 2; D 24-machines; key e 2; D 25-inventory; key Escape 0.6
    key $J 4; D 26-back; key Escape 1; xdotool mousemove 640 326 click 1; sleep 4; shot 27-home ;;
  sees)
    r "scale set 1.6 Tester"; sleep 2; shot 10-big; r "scale set 1 Tester"; sleep 1
    shot 11-flat; xdotool keydown d; sleep 0.8; xdotool keyup d; shot 12-flat;  look; look; shot 14; look; shot 15; look; shot 16 ;;
  magic)
    r "item replace entity Tester armor.head with ars_nouveau:sorcerer_hood" "item replace entity Tester armor.chest with ars_nouveau:sorcerer_robes" "item replace entity Tester armor.legs with ars_nouveau:sorcerer_leggings" "item replace entity Tester armor.feet with ars_nouveau:sorcerer_boots"; give ars_nouveau:apprentice_spell_book 2; shot 10-ars; look; look; shot 11-ars-back; look
    r "item replace entity Tester armor.head with aether:valkyrie_helmet" "item replace entity Tester armor.chest with aether:valkyrie_chestplate" "item replace entity Tester armor.legs with aether:valkyrie_leggings" "item replace entity Tester armor.feet with aether:valkyrie_boots"; give aether:valkyrie_lance 2; shot 13-aether; shot 14-flat ;;
  shaders)
    sleep 30; r "tp Tester 0 -60 0 20 15" "item replace entity Tester armor.chest with iron_chestplate" "summon stickcraft:crew 2 -60 3"; sleep 15; shot 10-shaders; shot 11-shaders-flat; look 10; shot 12-shaders; look 10; shot 13-shaders ;;
  epic)
    give diamond_sword 2; shot 10-epic; xdotool click 1; sleep 0.3; shot 11-epic; sleep 1; shot 12-epic-mode; xdotool click 1; sleep 0.3; shot 13-epic-hit; sleep 0.3; shot 14-epic-hit; sleep 1; look 1; shot 15; xdotool click 1; for n in 1 2 3; do sleep 0.15; shot 15-hit$n; done; look 1; look 1; for n in 1 2 3 4; do xdotool click 1; sleep 0.2; shot 16-combo$n-a; sleep 0.2; shot 16-combo$n-b; sleep 0.3; done; xdotool keydown d; sleep 0.8; shot 17-walk; xdotool keyup d ;;
esac
# the new editor is made of the same things, so it's looked at here, too
key Escape 0.5; shot 89-before
r "list"; echo "---- problems"; for c in a server; do echo "-- $c"; grep -nE "ERROR|Exception|can't draw on|don't work on a stick|Couldn't|[Mm]ixin.*(fail|WARN)" out/$c.log | grep -viE "narrat|flite|OpenAL|SoundEngine|workaround" | cut -c1-260 | head -40; done
C=0; grep -qE 'Reported exception thrown|Crash report saved|Mod loading has failed' out/a.log out/server.log && C=1
pkill java; pkill Xvfb; exit $C
