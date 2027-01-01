#!/usr/bin/env python3
"""Writes the models, recipes, loot and texts. Every picture is Minecraft's own, used by name. Run after changing anything here: python3 tools/make_data.py"""
import json, os
R = os.path.join(os.path.dirname(__file__), "../src/main/resources")
M = "stickcraft"
def w(path, d):
    f = os.path.join(R, path); os.makedirs(os.path.dirname(f), exist_ok=True)
    json.dump(d, open(f, "w"), indent=1, ensure_ascii=False)
A, D = f"assets/{M}", f"data/{M}"
def box(a, b, tex, faces="north south east west up down", **k):
    return {"from": a, "to": b, "faces": {f: {"texture": tex, **k} for f in faces.split()}}

# ---- blocks
w(f"{A}/blockstates/ink.json", {"variants": {"": {"model": f"{M}:block/ink"}}})
w(f"{A}/models/block/ink.json", {"parent": "block/block", "ambientocclusion": False, "textures": {"all": "minecraft:block/white_concrete", "particle": "minecraft:block/white_concrete"}, "elements": [{**box([0, 0, 0], [16, 16, 16], "#all", tintindex=0), "shade": False}]})
w(f"{A}/blockstates/chance_block.json", {"variants": {"": {"model": f"{M}:block/chance_block"}}})
w(f"{A}/models/block/chance_block.json", {"parent": "block/block", "render_type": "minecraft:cutout", "textures": {"all": "minecraft:block/gold_block", "star": "minecraft:item/nether_star", "particle": "minecraft:block/gold_block"},
    "elements": [box([0, 0, 0], [16, 16, 16], "#all"), box([-0.05, -0.05, -0.05], [16.05, 16.05, 16.05], "#star", uv=[0, 0, 16, 16])]})
turn = {"north": 0, "east": 90, "south": 180, "west": 270}
w(f"{A}/blockstates/computer.json", {"variants": {f"facing={k}": {"model": f"{M}:block/computer", "y": v} for k, v in turn.items()}})
screen = box([1, 4, 4.9], [15, 13, 5], "#screen", "north", uv=[0, 0, 16, 16])
w(f"{A}/models/block/computer.json", {"parent": "block/block", "textures": {"case": "minecraft:block/iron_block", "dark": "minecraft:block/black_concrete", "screen": "minecraft:block/structure_block_load", "particle": "minecraft:block/iron_block"},
    "elements": [box([0, 3, 5], [16, 14, 7], "#dark"), screen, box([6, 1, 7], [10, 8, 9], "#case"), box([4, 0, 5], [12, 1, 10], "#case"), box([2, 0, 0], [14, 1, 4], "#dark")]})
w(f"{A}/blockstates/file.json", {"variants": {"": {"model": f"{M}:block/file"}}}); w(f"{A}/models/block/file.json", {"textures": {"particle": "minecraft:item/paper"}})
at = lambda r, t, s: {"rotation": r, "translation": t, "scale": [s] * 3}
w(f"{A}/models/item/file.json", {"parent": "builtin/entity", "textures": {"particle": "minecraft:item/paper"}, "display": {"gui": at([0, 0, 0], [0, 0, 0], 0.95), "ground": at([0, 0, 0], [0, 2, 0], 0.5), "fixed": at([0, 180, 0], [0, 0, 0], 0.9), "thirdperson_righthand": at([0, 0, 0], [0, 3, 1], 0.55), "thirdperson_lefthand": at([0, 0, 0], [0, 3, 1], 0.55), "firstperson_righthand": at([0, 20, 5], [1, 3, 1], 0.6), "firstperson_lefthand": at([0, -20, -5], [1, 3, 1], 0.6)}})
for b in ("ink", "chance_block", "computer"): w(f"{A}/models/item/{b}.json", {"parent": f"{M}:block/{b}"})

# ---- items
def flat(n, tex, kind="handheld"): w(f"{A}/models/item/{n}.json", {"parent": f"minecraft:item/{kind}", "textures": {"layer0": f"minecraft:{tex}"}})
flat("stylus", "item/brush"); flat("speed_trowel", "item/iron_shovel"); flat("parkour_token", "item/rabbit_foot", "generated"); flat("tyrant_sketch", "item/filled_map", "generated"); flat("pixel", "item/amethyst_shard", "generated")
hold = {"thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 4, 1], "scale": [0.85, 0.85, 0.85]}, "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 4, 1], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, 15, 8], "translation": [3, 1, -3], "scale": [0.42, 0.42, 0.42]}, "firstperson_lefthand": {"rotation": [0, -15, -8], "translation": [3, 1, -3], "scale": [0.42, 0.42, 0.42]},
    "gui": {"rotation": [20, 45, 35], "translation": [0, -2, 0], "scale": [0.62, 0.62, 0.62]}, "ground": {"translation": [0, 4, 0], "scale": [0.5, 0.5, 0.5]}, "fixed": {"rotation": [0, 0, 45], "scale": [0.7, 0.7, 0.7]}}
def staff(n, rod, top):
    w(f"{A}/models/item/{n}.json", {"textures": {"rod": f"minecraft:{rod}", "top": f"minecraft:{top}", "particle": f"minecraft:{top}"}, "display": hold,
        "elements": [box([7, -12, 7], [9, 18, 9], "#rod", uv=[7, 0, 9, 16]), box([6.5, -12.5, 6.5], [9.5, -9, 9.5], "#rod", uv=[4, 4, 8, 8]), box([6.5, 15, 6.5], [9.5, 17.5, 9.5], "#rod", uv=[4, 4, 8, 8]), box([4, 17.5, 4], [12, 25.5, 12], "#top", uv=[0, 0, 16, 16])]})
staff("command_staff", "block/purpur_pillar", "block/command_block_front"); staff("chance_staff", "block/oak_log", "block/gold_block")
gun = {"thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.7, 0.7, 0.7]}, "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.7, 0.7, 0.7]},
    "firstperson_righthand": {"rotation": [0, 4, 0], "translation": [2, 3, -2], "scale": [0.7, 0.7, 0.7]}, "firstperson_lefthand": {"rotation": [0, -4, 0], "translation": [2, 3, -2], "scale": [0.7, 0.7, 0.7]},
    "gui": {"rotation": [20, 130, 0], "translation": [0, 1, 0], "scale": [0.72, 0.72, 0.72]}, "ground": {"translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]}, "fixed": {"rotation": [0, 90, 0], "scale": [0.8, 0.8, 0.8]}}
w(f"{A}/models/item/note_blaster.json", {"textures": {"note": "minecraft:block/note_block", "iron": "minecraft:block/iron_block", "gold": "minecraft:block/gold_block", "particle": "minecraft:block/note_block"}, "display": gun,
    "elements": [box([4, 5, 4], [12, 13, 14], "#note", uv=[0, 0, 16, 16]), box([6, 7, -4], [10, 11, 4], "#iron", uv=[4, 4, 12, 12]), box([5, 6, -6], [11, 12, -4], "#gold", uv=[2, 2, 14, 14]), box([6.5, -1, 9], [9.5, 5, 12], "#iron", uv=[4, 4, 8, 12])]})
for e in ("crew", "rival"): w(f"{A}/models/item/{e}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})

# ---- recipes
def shaped(n, rows, count=1, **key):
    w(f"{D}/recipe/{n}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": rows, "key": {k: {"item": v if ":" in v else f"minecraft:{v}"} for k, v in key.items()}, "result": {"id": f"{M}:{n}", "count": count}})
P = f"{M}:pixel"
shaped("pixel", ["RGB", " A "], 8, R="red_dye", G="green_dye", B="blue_dye", A="amethyst_shard")
shaped("stylus", ["  F", " P ", "I  "], F="feather", P=P, I="ink_sac")
shaped("chance_block", ["GPG", "PDP", "GPG"], 2, G="gold_ingot", P=P, D="dropper")
shaped("chance_staff", [" C", "B "], C=f"{M}:chance_block", B="blaze_rod")
shaped("note_blaster", ["IIN", " PI"], I="iron_ingot", N="note_block", P=P)
shaped("speed_trowel", ["IP", "S "], I="iron_ingot", P=P, S="stick")
shaped("parkour_token", ["PPP", "PRP", "PPP"], P=P, R="rabbit_foot")
w(f"{D}/recipe/parkour_token_from_feather.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["PFP", "FPF", "PFP"], "key": {"P": {"item": P}, "F": {"item": "minecraft:feather"}}, "result": {"id": f"{M}:parkour_token"}})
shaped("computer", ["IGI", "IRI", "PIP"], I="iron_ingot", G="glass_pane", R="redstone_block", P=P)
shaped("tyrant_sketch", ["PEP", "EME", "PEP"], P=P, E="ender_eye", M="paper")

# ---- loot and worlds
def drops(n, pools): w(f"{D}/loot_table/{n}.json", {"type": "minecraft:entity" if n.startswith("entities") else "minecraft:block", "pools": pools})
def item(n, lo=1, hi=1): return {"rolls": 1, "entries": [{"type": "minecraft:item", "name": n if ":" in n else f"{M}:{n}", "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]}]}
drops("blocks/computer", [{**item("computer"), "conditions": [{"condition": "minecraft:survives_explosion"}]}])
f = item("file"); f["entries"][0]["functions"] = [{"function": "minecraft:copy_components", "source": "block_entity", "include": [f"{M}:file"]}]
drops("blocks/file", [f])
drops("entities/rival", [item("pixel", 0, 3)]); drops("entities/crew", []); drops("entities/tyrant", [item("command_staff"), item("pixel", 24, 40), item("chance_block", 3, 6)])
w(f"data/minecraft/tags/block/mineable/pickaxe.json", {"values": [f"{M}:chance_block", f"{M}:computer"]})
w(f"{D}/neoforge/biome_modifier/spawns.json", {"type": "neoforge:add_spawns", "biomes": "#minecraft:is_overworld", "spawners": [{"type": f"{M}:rival", "weight": 14, "minCount": 1, "maxCount": 2}, {"type": f"{M}:crew", "weight": 2, "minCount": 1, "maxCount": 1}]})

# ---- advancements
def adv(n, icon, title, about, crit, parent="root", frame="task"):
    d = {"display": {"icon": {"id": icon if ":" in icon else f"{M}:{icon}"}, "title": title, "description": about, "frame": frame}, "criteria": {"it": crit}}
    if n == "root": d["display"] |= {"background": "minecraft:textures/block/white_concrete.png", "announce_to_chat": False}
    else: d["parent"] = f"{M}:{parent}"
    w(f"{D}/advancement/{n}.json", d)
has = lambda i: {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": f"{M}:{i}"}]}}
kill = lambda e: {"trigger": "minecraft:player_killed_entity", "conditions": {"entity": {"type": f"{M}:{e}"}}}
adv("root", "stylus", "StickCraft", "A line, a circle, and a lot of trouble", {"trigger": "minecraft:tick"})
adv("pixel", "pixel", "One Dot at a Time", "Get a pixel", has("pixel"))
adv("stylus", "stylus", "The Pen Is Mightier", "Make a stylus and draw on thin air", has("stylus"), "pixel")
adv("chance", "chance_block", "What Could Go Wrong", "Make a chance block", has("chance_block"), "pixel")
adv("blaster", "note_blaster", "Drop the Beat", "Make a note blaster", has("note_blaster"), "pixel")
adv("trowel", "speed_trowel", "Speed Builder", "Make a speed trowel", has("speed_trowel"), "pixel")
adv("computer", "computer", "Out of the Box", "Make a computer and leave the game through it", has("computer"), "pixel")
adv("rival", "minecraft:iron_sword", "Stick Fight", "Beat a rival", kill("rival"))
adv("tyrant", "command_staff", "Redrawn", "Beat the Sketch Tyrant", kill("tyrant"), "rival", "challenge")

# ---- texts
L = {"itemGroup.stickcraft": "StickCraft", "key.categories.stickcraft": "StickCraft", "key.stickcraft.edit": "Design your stick figure", "key.stickcraft.desktop": "Go to the desktop", "key.stickcraft.dash": "Dash", "key.stickcraft.emote": "Emotes", "key.stickcraft.power": "Use your power", "key.stickcraft.powers": "Powers", "key.stickcraft.view": "2.5D or normal view", "stickcraft.view.flat": "2.5D view: A D walk, W S change lanes", "stickcraft.view.normal": "Normal view",
 "block.stickcraft.ink": "Ink", "block.stickcraft.chance_block": "Chance Block", "block.stickcraft.computer": "Computer",
 "item.stickcraft.pixel": "Pixel", "item.stickcraft.stylus": "Stylus", "item.stickcraft.command_staff": "Command Staff", "item.stickcraft.chance_staff": "Chance Staff", "item.stickcraft.note_blaster": "Note Blaster", "item.stickcraft.note_blaster.about": "Look up for higher notes. Keep a steady beat for a drop.",
 "item.stickcraft.speed_trowel": "Speed Trowel", "item.stickcraft.parkour_token": "Parkour Token", "item.stickcraft.tyrant_sketch": "Sketch of a Tyrant", "item.stickcraft.crew_spawn_egg": "Crew Spawn Egg", "item.stickcraft.rival_spawn_egg": "Rival Spawn Egg",
 "entity.stickcraft.crew": "Crew Member", "entity.stickcraft.rival": "Rival", "entity.stickcraft.tyrant": "The Sketch Tyrant", "entity.stickcraft.note": "Note",
 "stickcraft.editor": "Design your stick figure", "stickcraft.editor.flames": "Learn the Fire power to get flames", "stickcraft.switch": "Sneak and use to switch", "stickcraft.reward": "You brought %s pixels home from the desktop!",
 "stickcraft.fill.aim": "Point at something you drew", "stickcraft.fill.block": "Hold a block in your other hand", "stickcraft.trowel.none": "Put some full blocks in your other hand or hotbar",
 "stickcraft.parkour.room": "You need open sky above you for this", "stickcraft.parkour.go": "Go! Use the token again to stop", "stickcraft.parkour.score": "%s jumps", "stickcraft.parkour.end": "Parkour: %s jumps (best: %s)",
 "stickcraft.crew.joined": "%s joined your crew", "stickcraft.crew.hire": "%s %s Give a gold ingot, an emerald or a pixel to hire.", "stickcraft.crew.stay": "%s stays here", "stickcraft.crew.follow": "%s follows you",
 "stickcraft.crew.0": "builds a soft landing when you fall.", "stickcraft.crew.1": "throws healing and strength your way.", "stickcraft.crew.2": "calls wolves when there's a fight.", "stickcraft.crew.3": "shoots volleys with a homemade crossbow.", "stickcraft.crew.4": "is a doodle.",
 "stickcraft.away": "Your stick figure is out on your desktop", "stickcraft.away.wait": "Opening a way out...", "stickcraft.away.call": "Call it back", "stickcraft.away.both": "Keep playing here too", "stickcraft.away.pixels": "%s pixels so far", "stickcraft.away.trouble": "Desktop mode didn't start: %s",
 "block.stickcraft.file": "File", "stickcraft.file.about": "From your desktop. Place it and use it to look inside.", "stickcraft.file.other": "That one is on somebody else's computer", "stickcraft.file.none": "This is part of Windows, not a file", "stickcraft.file.gone": "It isn't there anymore", "stickcraft.file.other_kind": "This opens on your computer, not in here", "stickcraft.file.open": "Open on my computer", "stickcraft.file.sure": "Sure? Click again to open",
 "stickcraft.power.ready": "You can learn %s now: open Powers (N) with %s pixels", "stickcraft.power.pixels": "You need %s pixels", "stickcraft.power.on": "On", "stickcraft.power.off": "Switch on", "stickcraft.power.learn": "Learn: %s pixels", "stickcraft.power.locked": "Locked",
 "stickcraft.power.fire": "Fire", "stickcraft.power.fire.about": "Burning fists and a blast of flames. Unlocks flame trails.", "stickcraft.power.fire.feat": "First beat a blaze",
 "stickcraft.power.frost": "Frost", "stickcraft.power.frost.about": "Hits slow them down; a blast freezes them.", "stickcraft.power.frost.feat": "First beat a stray",
 "stickcraft.power.gust": "Gust", "stickcraft.power.gust.about": "Blows them away. Aim down to launch yourself.", "stickcraft.power.gust.feat": "First make 15 jumps in one parkour run",
 "stickcraft.power.lightning": "Lightning", "stickcraft.power.lightning.about": "Dash straight through them as a bolt.", "stickcraft.power.lightning.feat": "First beat the Sketch Tyrant"}
for k, n, t in [("draw", "Draw", "hold to draw solid lines in the air"), ("erase", "Erase", "hold to rub ink out"), ("grab", "Grab", "hold to lift a mob or block, let go to throw"), ("fill", "Fill", "turns a drawing into the blocks in your other hand"), ("doodle", "Doodle", "draws a friend who fights for a minute"),
    ("barrage", "Barrage", "throws the ground at them"), ("lightning", "Lightning", "strikes where you look"), ("levitate", "Lift and Slam", "everyone up, then down"), ("freeze", "Freeze", "stops everything around you"), ("giant", "Giant", "makes you huge for a while"), ("clones", "Clones", "three of you"),
    ("bridge", "Bridge", "16 blocks ahead"), ("stairs", "Stairs", "12 steps up"), ("wall", "Wall", "in front of you"), ("tower", "Tower", "up you go"), ("shelter", "Shelter", "walls and a roof")]:
    L[f"stickcraft.mode.{k}"] = n; L[f"stickcraft.mode.{k}.about"] = t
w(f"{A}/lang/en_us.json", L)
