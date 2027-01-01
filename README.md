# StickCraft

A NeoForge 1.21.1 mod: play as a procedural stick figure you design yourself, in Minecraft and on your real desktop. Inspired by stick figure animation on the internet. Every block, item, mob, sound and letter is Minecraft's own, read from your game while it runs, so resource packs work everywhere.

## Install
Get the jar from the newest green run under **Actions > build > Artifacts** and put it in `mods`. It needs NeoForge 21.1.150 or newer. In multiplayer the server needs it too.

## Keys
| Key | |
|---|---|
| K | Design your stick figure |
| J | Go to the desktop (or use a Computer) |
| G | Dash |
| B | Emotes |
| V | Use your power |
| N | Learn and pick powers |
| H | Switch between 2.5D and the normal view |
| Jump in the air | Flip; off a wall: wall jump |
| Sprint along a wall in the air | Wall run |
| Sneak while sprinting | Slide |
| Look down and sneak in the air | Ground slam |

Every fourth hit in a row sends them flying. In creative a second jump still starts flying.

## Things
- **Pixels** are what most things are made of: craft them from red, green and blue dye with an amethyst shard, take them from rivals, or earn them on the desktop.
- **Stylus**: draw solid lines in the air, rub them out, pick up and throw mobs and blocks, fill drawings with real blocks, draw doodles that fight for you. Ink fades after a minute (in creative it stays). Sneak and use to switch modes.
- **Command Staff** (from the Sketch Tyrant): barrage, lightning, lift and slam, freeze, giant, clones.
- **Chance Block** and **Chance Staff**: one of 20 surprises, good and bad.
- **Note Blaster**: look up for higher notes; a steady beat ends in a drop.
- **Speed Trowel**: bridge, stairs, wall, tower or shelter in a second.
- **Parkour Token**: an endless course that builds itself ahead of you.
- **Crew**: Mason, Flask, Clover and Cog turn up in the world. Hire them with a gold ingot, an emerald or a pixel.
- **Sketch of a Tyrant**: brings the boss.

## Powers
First a feat, then pixels: Fire (beat a blaze), Frost (beat a stray), Gust (15 jumps in one parkour run), Lightning (beat the Tyrant). Flame trails need Fire.

## 2.5D view
On by default; H switches it. You live in one lane of blocks, seen from the side. Everything nearer than that lane is cut away, so you can see into the ground and into houses, and the rest of the world is behind it. A and D walk, W and S step a lane deeper or nearer (up a block too, if there's room), the mouse moves a crosshair. It looks the way you were facing when it started: to turn it, press H twice. Mods that draw chunks their own way, such as Sodium, won't cut the world.

## Desktop mode
Your stick figure leaves the game and runs around on top of your real windows. One of your icons is one block, whatever size you have them.

- **Your inventory is the real one.** Blocks you place come out of it, and go back in when you dig them up. Arrows, food, pearls, rockets and totems work. 0, - and = are a pen, an eraser and a lead that always come along.
- **Your icons are real too**: stand on them, knock them about, or dig them out. They go straight into your inventory: place one on the desktop and the icon is there, place it in the world and it's a block you can look into. Only their *places* change, never the files. **Tidy icons** puts all of them back. While you play, Windows' own icons are hidden; press Esc and they're back. If you use "Auto arrange icons", moving one switches that off; with "Align icons to grid" Windows lines them up its own way afterwards.
- **Files in Minecraft**: go Home with an icon in your pocket and it's a block. Use it to see pictures and text in the game, or open the file on your computer (it asks first). Only you can look into yours; other players see its name.
- **Out of the screen**: punch the left or right edge until it breaks and walk through. Behind it is your real world, from the side, next to where you left your player. Digging and building there is real. The camera follows you as far as you go; hold W in the light where you came in to get back to the desktop. Press Home and your player comes out where you are. Without the game there's a made-up world instead.
- With more than one monitor (at the same scale) you can walk from one to the next.

- **Grab and throw** with X, then click: windows, icons, mobs, rivals. B keeps what you hold: a program becomes a block with a picture of its window. On a server others can read its name, but not see the picture.
- **Shatter windows** by hitting, throwing, stomping or blowing them up. Nothing is ever closed and nothing unsaved is lost: the window is only minimized, and Z, Esc or going home brings it back. Windows of programs that run as administrator don't budge.
- **Dig through the taskbar** (or the bottom edge, if yours hides) and jump in: those are the real caves under your player. Hold W in the light to climb back out. In a world of solid rock you get caves of its own, which are only worth pixels.
- **T** is gravity for icons and windows. A **fishing rod** is a rope: hold right click to swing, W and S make it shorter and longer.

Your player is safe while it stands where you left it. Press Esc to let go and the stick figure lives on your desktop by itself; click it to play again, or pick it up and throw it. On Mac and Linux there are no windows or icons. Double-clicking the jar starts desktop mode without the game.

## Working on it
- `rig/` is the skeleton: plain Java, used by the game and the desktop. `desktop/` is a program of its own that the game starts.
- `python3 tools/make_data.py` writes all models, recipes and texts.
- Put `[check]` in a commit message to have Actions play the real game and run desktop mode on a real Windows. Pictures go to the branches `ci-game` and `ci-windows`.
