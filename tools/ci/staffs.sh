# the staffs, in the hand, on their screens and at work; part of client_check.sh
inv() { xdotool key Escape; sleep 0.4; }
S() { xdotool keydown Shift_L; sleep 0.25; xdotool click 3; sleep 0.3; xdotool keyup Shift_L; sleep 0.7; }
cmd "gamemode creative" "clear @s" "kill @e[type=!player]" "fill -14 -60 -3 14 -48 14 air" "tp @s 0 -60 0 0 0" "give @s stickcraft:staff" "give @s stickcraft:staff[stickcraft:inside=\"minecraft:tnt\"]" "give @s stickcraft:command_staff" "give @s stickcraft:golden_command_staff" "give @s stickcraft:ultimate_weapon" "give @s stickcraft:chance_staff" "give @s stickcraft:staff[stickcraft:inside=\"minecraft:grass_block\"]" "give @s stickcraft:staff[stickcraft:inside=\"minecraft:chest\"]" "give @s stickcraft:crown"
look 0.3; look 0.3
for n in 1 2 3 4 5 6 8; do key $n 0.7; shot 90-held$n; import -window root -crop 420x420+430+150 +repage -resize 200% out/90-near$n.jpg; done
key 5 0.3; for i in 1 2 3 4 5 6; do sleep 0.23; import -window root -crop 260x260+560+190 +repage -resize 150% out/91-core$i.jpg; done
look 0.5; shot 91-other-way; key a 0.1; hold d; sleep 0.6; shot 91-walk; up d
cmd "setblock 3 -60 0 stickcraft:ultimate_core" "setblock -3 -61 0 farmland" "setblock -4 -61 0 farmland" "item replace entity @s armor.head with stickcraft:crown" "setblock -3 -60 0 stickcraft:tomatoes[age=7]" "setblock -4 -60 0 stickcraft:tomatoes[age=5]"; sleep 0.5; shot 92-placed-crown
import -window root -crop 420x200+300+230 +repage -resize 200% out/92-near.jpg; import -window root -crop 300x200+680+230 +repage -resize 200% out/92-placed.jpg; cmd "fill -4 -60 0 3 -60 0 air" "fill -4 -61 0 3 -61 0 grass_block"
key 3 0.3; S; shot 93-command-screen; xdotool mousemove 536 284; sleep 0.4; shot 93-command-over; inv
key 4 0.3; S; shot 94-gold-screen; xdotool mousemove 420 330; sleep 0.4; shot 94-gold-over; inv
key 5 0.3; S; shot 95-ultimate-screen; inv
# swapping the block by hand, in survival
cmd "clear @s" "gamemode survival" "effect give @s resistance 1000 4 true" "give @s stickcraft:staff" "give @s tnt 3" "give @s anvil" "give @s stickcraft:ultimate_core" "give @s command_block" "give @s diamond_block 2"; key 1 0.3; S; shot 96-empty-screen; inv
key 1 0.2; S; xdotool mousemove 354 370; sleep 0.4; shot 96-over-tnt; xdotool click 1; sleep 0.6; shot 97-tnt-in; xdotool mousemove 442 370 click 1; sleep 0.6; shot 97-ultimate-in; xdotool mousemove 354 392; sleep 0.4; shot 97-over-out; xdotool click 1; sleep 0.6; shot 97-out; inv; key e 0.8; shot 97-inventory; key e 0.3
# the Ultimate Weapon flies, also in survival
cmd "clear @s" "give @s stickcraft:ultimate_weapon" "tp @s 0 -60 0 0 0"; key 1 0.8; xdotool keydown space; sleep 0.09; xdotool keyup space; sleep 0.09; xdotool keydown space; sleep 0.9; shot 97-flying; xdotool keyup space; sleep 0.8; shot 97-flying-still; cmd "attribute @s neoforge:creative_flight get"; sleep 0.3; shot 97-flying-number; cmd "tp @s 0 -60 0 0 0" "clear @s"; sleep 1; xdotool keydown space; sleep 0.09; xdotool keyup space; sleep 0.09; xdotool keydown space; sleep 0.9; shot 97-not-flying; xdotool keyup space; sleep 0.8; shot 97-not-flying-still; cmd "tp @s 0 -60 0 0 0"; sleep 0.5
# at work
go() { cmd "clear @s" "kill @e[type=!player]" "fill -14 -60 -3 14 -40 3 air" "fill -14 -63 -3 14 -62 3 dirt" "fill -14 -61 -3 14 -61 3 grass_block" "tp @s 0 -60 0 0 0" "give @s $1" "summon husk 5 -60 0.5 {NoAI:1b,Health:20f}" "summon husk 8 -60 0.5 {Health:20f}"; key 1 0.3; at 850 330; xdotool mousedown 3; for t in 1 2 3 4; do sleep "$3"; shot 98-$2-$t; done; xdotool mouseup 3; sleep 0.6; }
cmd "gamemode creative"
M() { go "stickcraft:command_staff[stickcraft:mode=$1]" "$2" "$3"; }; U() { go "stickcraft:ultimate_weapon[stickcraft:mode=$1]" "$2" "$3"; }; B() { go "stickcraft:staff[stickcraft:inside=\"minecraft:$1\"]" "$1" "$2"; }
M 6 fireball 0.18; M 7 arrows 0.12; cmd "clear @s" "kill @e[type=!player]" "give @s stickcraft:command_staff[stickcraft:mode=8]" "summon cow 5 -60 0.5"; key 1 0.2; at 845 350; xdotool mousedown 3; sleep 0.5; shot 98-hold-1; for i in 1 2 3 4 5; do xdotool mousemove_relative -- -10 -25; sleep 0.1; done; sleep 0.5; shot 98-hold-2; xdotool mouseup 3; sleep 0.25; shot 98-hold-3; M 10 wall 0.25; M 11 shield 0.5; M 14 glitch 0.5
U 0 beam 0.35; U 1 storm 0.3; U 2 void 0.9; U 3 meteors 0.4; U 4 stop 0.5
B tnt 0.3; B anvil 0.25; B beacon 0.1; B slime_block 0.3; B oak_log 0.12
go "stickcraft:grapple_hook" grapple 0.25
# the golden one: two corners, and back again
cmd "clear @s" "kill @e[type=!player]" "fill -14 -60 -3 14 -40 3 air" "fill -14 -63 -3 14 -62 3 dirt" "fill -14 -61 -3 14 -61 3 grass_block" "tp @s 0 -60 0 0 0" "give @s stickcraft:golden_command_staff[stickcraft:mode=17,stickcraft:builds=\"minecraft:gold_block\"]"; key 1 0.3; at 820 250; xdotool click 3; sleep 0.5; shot 99-corner; at 1000 420; xdotool click 3; sleep 0.8; shot 99-filled
cmd "clear @s" "give @s stickcraft:golden_command_staff[stickcraft:mode=29]"; xdotool click 3; sleep 0.8; shot 99-undone
cmd "clear @s" "kill @e[type=!player]" "fill -14 -60 -3 14 -48 14 air"
