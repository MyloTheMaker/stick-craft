# the things from the shorts; part of client_check.sh
field() { cmd "clear @s" "kill @e[type=!player]" "effect clear @s" "fill -14 -60 -3 14 -40 3 air" "tp @s 0 -60 0 0 0" "$@"; key 1 0.3; }
click3() { xdotool mousedown 3; sleep 0.12; xdotool mouseup 3; }
cmd "gamemode creative"
field "give @s stickcraft:stick_flute" "give @s stickcraft:school_bell" "give @s stickcraft:mob_reins" "give @s stickcraft:crop_cannon" "give @s stickcraft:note_guitar" "give @s stickcraft:nether_wart_wand" "give @s stickcraft:wonder_orb" "give @s stickcraft:magic_hat" "give @s stickcraft:thinking_cap"; at 850 330
for n in 1 4 5 6 7 8 9; do key $n 0.6; import -window root -crop 420x300+430+230 +repage -resize 150% out/e0-held$n.jpg; done; shot e0-bar
key 9 0.3; click3; sleep 0.8; shot e1-cap; key Escape 0.5; xdotool keydown Shift_L; sleep 0.25; click3; sleep 0.2; xdotool keyup Shift_L; sleep 0.5; import -window root -crop 420x300+430+230 +repage -resize 150% out/e1-worn.jpg
key 8 0.3; for i in 1 2 3; do click3; sleep 0.5; shot e2-hat$i; sleep 1.2; done; key 7 0.3; click3; sleep 0.5; shot e2-orb
H='"summon husk 5 -60 0.5 {NoAI:1b}" "summon husk 8 -60 0.5"'
field "give @s stickcraft:crop_cannon" "give @s carrot 9" "summon husk 5 -60 0.5 {NoAI:1b}" "summon husk 9 -60 0.5"; at 850 350; xdotool mousedown 3; for i in 1 2 3; do sleep 0.17; shot e3-cannon$i; done; xdotool mouseup 3
field "give @s stickcraft:note_guitar" "summon husk 4 -60 0.5 {NoAI:1b}" "summon husk 7 -60 0.5"; at 850 350; xdotool mousedown 3; for i in 1 2 3 4; do sleep 0.45; shot e4-guitar$i; done; xdotool mouseup 3
field "give @s stickcraft:nether_wart_wand"; at 850 270; click3; for i in 1 2; do sleep 0.45; shot e5-wart$i; done; field "give @s stickcraft:nether_wart_wand"; xdotool keydown Shift_L; sleep 0.25; click3; sleep 0.1; xdotool keyup Shift_L; sleep 0.6; shot e5-wall
for q in music mixup berserk; do field "give @s splash_potion[potion_contents=\"stickcraft:$q\"]" "summon pig 5 -60 0.5" "summon husk 6.5 -60 0.5" "summon husk 8 -60 0.5"; at 850 360; click3; for i in 1 2 3; do sleep 0.7; shot e6-$q$i; done; done
field "give @s potion[potion_contents=\"stickcraft:mixup\"]"; xdotool mousedown 3; sleep 2.2; xdotool mouseup 3; sleep 0.5; shot e6-small; key e 0.8; shot e6-inventory; key Escape 0.4
cmd "gamemode survival"; field "effect give @s resistance 99 4 true" "give @s stickcraft:school_bell" "summon husk 3 -60 0.5" "summon skeleton 5 -60 0.5" "summon husk -4 -60 0.5"; click3; sleep 0.3; cmd "summon zombie 9 -60 0.5 {ArmorItems:[{},{},{},{id:\"minecraft:iron_helmet\",count:1}]}"; for i in 1 2 3; do sleep 0.9; shot e7-class$i; done
field "effect give @s resistance 99 4 true" "give @s stickcraft:stick_flute" "summon warden 6 -60 0.5" "summon husk -5 -60 0.5"; sleep 1; xdotool mousedown 3; for i in 1 2 3; do sleep 1; shot e8-flute$i; done; xdotool mouseup 3
cmd "gamemode creative"; field "give @s stickcraft:tickle_feather" "summon husk 2 -60 0.5"; at 720 400; click3; sleep 0.7; shot e9-tickle
field "give @s stickcraft:mob_reins" "summon pig 3 -60 0.5"; at 745 425; click3; sleep 0.6; shot f0-pig; hold d; sleep 1; shot f0-pig-right; up d; hold a; sleep 1.4; shot f0-pig-left; up a; key w 0.8; shot f0-pig-lane; xdotool keydown Shift_L; sleep 0.3; xdotool keyup Shift_L; sleep 0.5; shot f0-off
field "give @s stickcraft:mob_reins" "summon ghast 7 -58 0.5" "summon husk 20 -60 0.5"; sleep 0.3; at 940 230; click3; sleep 0.8; shot f1-ghast; hold d; sleep 1.5; shot f1-ghast-right; hold space; sleep 1; shot f1-ghast-up; up space; up d; at 950 560; click3; sleep 0.3; shot f1-ghast-fire; sleep 0.5; shot f1-ghast-fire2; hold a; sleep 1.5; shot f1-ghast-left; up a; xdotool keydown Shift_L; sleep 0.3; xdotool keyup Shift_L; sleep 1.5
cmd "gamemode survival"; field "effect give @s resistance 99 4 true" "summon chicken 1.6 -60 0.5 {NoAI:1b}"; at 735 430; key x 0.8; shot f2-chicken; cmd "tp @s 0 -40 0 0 0"; hold d; sleep 1.2; shot f2-glide; up d; key x 0.3
cmd "gamemode creative"; field "kill @e[type=!player]"
