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

## Desktop mode
Your stick figure leaves the game and runs around on top of your real windows. On Windows it stands on them, and your desktop icons are things in its world: stand on them, dig them out with the pickaxe, put them anywhere, knock them about or drag them with the lead. Kick a window by its side and it moves.

Only the *places* of icons change, never the files. **Tidy icons** puts all of them back where they were when you came. While you play, Windows' own icons are hidden and ours are shown instead; press Esc and the real ones are back. If you use "Auto arrange icons", moving one switches that off.

Press Esc to let go and it lives on your desktop by itself; click it to play again, or pick it up and throw it. On Mac and Linux there are no windows or icons, just the floor. Double-clicking the jar starts desktop mode without the game.

## Working on it
- `rig/` is the skeleton: plain Java, used by the game and the desktop. `desktop/` is a program of its own that the game starts.
- `python3 tools/make_data.py` writes all models, recipes and texts.
- Put `[check]` in a commit message to have Actions play the real game and run desktop mode on a real Windows. Pictures go to the branches `ci-game` and `ci-windows`.
