
# colors, flying and the newer things; part of client_check.sh. go() is from staffs.sh
K() { xdotool mousemove $1 $2 click 1; sleep 0.6; }
cmd "gamemode creative" "clear @s" "kill @e[type=!player]" "tp @s 0 -60 0 0 0" "give @s stickcraft:chance_staff"; key 1 0.4; S; sleep 2; shot a0-look; K 886 282; K 770 202; K 820 244; shot a1-colored; K 770 464; sleep 0.5; shot a2-rainbow; K 770 464; K 770 504; K 770 504; sleep 3; shot a3-fly; xdotool key Escape; sleep 0.8; shot a4-held
cmd "clear @s" "give @s stickcraft:command_staff"; key 1 0.3; S; shot a5-screen; inv
L='rod:3949738,holder:16701501,glow:16351261'; n=0
for f in 1 2 3 4 5 0; do cmd "clear @s" "tp @s -12 -58 0 0 0" "give @s stickcraft:command_staff[stickcraft:staff_look={$L,flight:$f}]"; key 1 0.4; [ $f = 1 ] && { xdotool keydown space; sleep 0.09; xdotool keyup space; sleep 0.09; xdotool keydown space; sleep 0.5; xdotool keyup space; }; cmd "tp @s -12 -56 0 0 0"; sleep 0.8; at 800 340; shot b$f-still; hold d; sleep 1; shot b$f-go1; sleep 0.15; shot b$f-go2; hold space; sleep 0.5; shot b$f-up; up space; up d; cmd "tp @s -12 -56 0 0 0"; hold d; hold Control_L; sleep 1.1; shot b$f-fast; up d; up Control_L; done
xdotool mousemove 800 340; cmd "tp @s 0 -56 0 0 0" "clear @s" "give @s stickcraft:command_staff[stickcraft:staff_look={$L,flight:3},stickcraft:mode=6]"; key 1 0.4; hold d; sleep 0.5; xdotool mousedown 3; sleep 0.25; shot b7-cast; xdotool mouseup 3; sleep 0.7; shot b7-after; up d
xdotool keydown space; sleep 0.09; xdotool keyup space; sleep 0.09; xdotool keydown space; sleep 0.09; xdotool keyup space; sleep 2
cmd "clear @s" "tp @s 0 -60 0 0 0" "setblock 2 -60 0 stickcraft:nether_core" "setblock 4 -60 0 stickcraft:end_core" "setblock 6 -60 0 stickcraft:sea_core" "setblock 8 -60 0 stickcraft:ultimate_core" "give @s stickcraft:nether_staff" "give @s stickcraft:end_staff" "give @s stickcraft:sea_staff" "give @s stickcraft:ultimate_weapon[stickcraft:staff_look={glow:5636095,rod:2236979,holder:5636095}]"; for n in 1 2 3 4; do key $n 0.5; shot c0-$n; done; cmd "fill 2 -60 0 8 -60 0 air"
W() { go "stickcraft:$1_staff[stickcraft:mode=$2]" "$1$2" "$3"; }
W nether 0 0.1; for w in nether end sea; do for m in 0 1 2 3; do W $w $m 0.3; done; done
for b in copper_block glass cactus sculk piston; do go "stickcraft:staff[stickcraft:inside=\"minecraft:$b\"]" "$b" 0.15; done
cmd "gamemode survival" "clear @s" "kill @e[type=!player]" "give @s iron_sword" "tp @s 0 -60 0 0 0" "summon stickcraft:duelist 9 -60 0.5"; for n in 1 2 3 4 5; do sleep 1; shot d1-duel$n; done
cmd "gamemode creative" "kill @e[type=!player]" "tp @s 30 -60 60 0 0" "place feature stickcraft:staff_shrine 40 -60 60" "tp @s 31 -60 60 0 0"; sleep 1.5; shot d2-shrine; cmd "kill @e[type=!player]" "tp @s 0 -60 0 0 0" "clear @s"
