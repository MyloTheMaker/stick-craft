# the things from the shorts; part of client_check.sh
field() { cmd "clear @s" "kill @e[type=!player]" "effect clear @s" "fill -14 -60 -3 14 -40 3 air" "tp @s 0 -60 0 0 0" "$@"; key 1 0.3; }
click3() { xdotool mousedown 3; sleep 0.12; xdotool mouseup 3; }
cmd "gamerule doMobLoot false" "kill @e[type=item]"
cmd "gamemode creative"; field "give @s stickcraft:tickle_feather" "summon husk 2 -60 0.5"; at 720 400; click3; sleep 0.7; shot e9-tickle
field "give @s stickcraft:mob_reins" "summon pig 3 -60 0.5"; at 745 425; click3; sleep 0.6; shot f0-pig; hold d; sleep 1; shot f0-pig-right; up d; hold a; sleep 1.4; shot f0-pig-left; up a; key w 0.8; shot f0-pig-lane; xdotool keydown Shift_L; sleep 0.3; xdotool keyup Shift_L; sleep 0.5; shot f0-off
field "give @s stickcraft:mob_reins" "summon ghast 7 -58 0.5" "summon husk 20 -60 0.5"; sleep 0.3; at 940 230; click3; sleep 0.8; shot f1-ghast; hold d; sleep 1.5; shot f1-ghast-right; hold space; sleep 1; shot f1-ghast-up; up space; up d; at 950 560; click3; sleep 0.3; shot f1-ghast-fire; sleep 0.5; shot f1-ghast-fire2; hold a; sleep 1.5; shot f1-ghast-left; up a; xdotool keydown Shift_L; sleep 0.3; xdotool keyup Shift_L; sleep 1.5
cmd "gamemode survival"; field "effect give @s resistance 99 4 true" "summon chicken 1.6 -60 0.5 {NoAI:1b}"; at 735 430; key x 0.8; shot f2-chicken; cmd "tp @s 0 -40 0 0 0"; hold d; sleep 1.2; shot f2-glide; up d; key x 0.3
cmd "gamemode creative"; field "kill @e[type=!player]"
cmd "gamerule doMobLoot true"
