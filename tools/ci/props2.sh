# the things from the shorts; part of client_check.sh
field() { cmd "clear @s" "kill @e[type=!player]" "effect clear @s" "fill -14 -60 -3 14 -40 3 air" "tp @s 0 -60 0 0 0" "$@"; key 1 0.3; }
click3() { xdotool mousedown 3; sleep 0.12; xdotool mouseup 3; }
cmd "gamerule doMobLoot false" "kill @e[type=item]"
cmd "gamemode creative"; field "give @s stickcraft:tickle_feather" "summon husk 2 -60 0.5 {NoAI:1b}"; sleep 0.4; at 745 380; click3; sleep 0.7; shot e9-tickle
field "give @s stickcraft:mob_reins" "summon pig 3 -60 0.5"; sleep 0.2; at 745 425; click3; sleep 0.6; shot f0-pig; hold d; sleep 1; shot f0-pig-right; up d; hold a; sleep 1.4; shot f0-pig-left; up a; key w 0.8; shot f0-pig-lane; xdotool keydown Shift_L; sleep 0.3; xdotool keyup Shift_L; sleep 0.5; shot f0-off
field "give @s stickcraft:mob_reins" "summon ghast 3 -52 0.5" "summon husk 14 -60 0.5 {NoAI:1b}" "ride @s mount @e[type=ghast,limit=1]"; at 850 360; sleep 0.5; shot f1-ghast1; hold d; sleep 1.5; shot f1-ghast2-right; hold space; sleep 1; shot f1-ghast3-up; up space; up d; at 1000 560; xdotool mousedown 3; for i in 1 2 3 4 5; do sleep 0.12; shot f1-ghast4-fire$i; done; xdotool mouseup 3; hold a; sleep 1.5; shot f1-ghast6-left; up a; cmd "ride @s dismount"; sleep 0.5
cmd "gamemode survival"; field "effect give @s resistance 99 4 true" "summon chicken 1.6 -60 0.5 {NoAI:1b}"; at 735 430; key x 0.8; shot f2-chicken; cmd "tp @s 0 -40 0 0 0"; hold d; sleep 1.2; shot f2-glide; up d; key x 0.3
cmd "gamemode creative"; field "kill @e[type=!player]"
cmd "gamerule doMobLoot true"
