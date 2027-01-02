#!/usr/bin/env python3
"""Writes the models, recipes, loot and texts. Pictures are Minecraft's own, used by name, but for the staffs, food and a few tools (CREDITS.txt). Run after changing anything here: python3 tools/make_data.py"""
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
flat("ink_line", "item/lead", "generated"); flat("stylus", "item/brush"); flat("speed_trowel", "item/iron_shovel"); flat("parkour_token", "item/rabbit_foot", "generated"); flat("tyrant_sketch", "item/filled_map", "generated"); flat("pixel", "item/amethyst_shard", "generated")
hold = {"thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 4, 1], "scale": [0.85, 0.85, 0.85]}, "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 4, 1], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, 15, 8], "translation": [3, 1, -3], "scale": [0.42, 0.42, 0.42]}, "firstperson_lefthand": {"rotation": [0, -15, -8], "translation": [3, 1, -3], "scale": [0.42, 0.42, 0.42]},
    "gui": {"rotation": [20, 45, 35], "translation": [0, -2, 0], "scale": [0.62, 0.62, 0.62]}, "ground": {"translation": [0, 4, 0], "scale": [0.5, 0.5, 0.5]}, "fixed": {"rotation": [0, 0, 45], "scale": [0.7, 0.7, 0.7]}}
# A staff is a rod with an open holder on its side, 80 dots long; the code puts the block into it (client/StaffLooks)
U = 0.55
def holder(color):
    Y = lambda r: round(31 - r * U, 3); Z = lambda c: round(8 + (c - 2) * U, 3); uv = lambda a, b, c, d: [a / 8, b / 8, c / 8, d / 8]
    def part(c0, c1, r0, r1, half=2):
        f = {"west": uv(c0, r0, c1, r1), "east": uv(c1, r0, c0, r1)}
        edge0, edge1 = uv(c0, r0, c0 + 1, r1), uv(c1 - 1, r0, c1, r1)
        if c1 - c0 == 4 and c0 == 0: edge0 = edge1 = uv(c0, r0, c1, r1)
        f |= {"north": edge0, "south": edge1, "up": uv(c0, r0, c1, r0 + 1), "down": uv(c0, r1 - 1, c1, r1)}
        return {"from": [round(8 - half * U, 3), Y(r1), Z(c0)], "to": [round(8 + half * U, 3), Y(r0), Z(c1)], "faces": {k: {"uv": v, "texture": "#staff", "tintindex": 0} for k, v in f.items()}}
    def out(n, els): w(f"{A}/models/item/{n}_{color}.json", {"textures": {"staff": f"{M}:item/staff_{color}", "particle": f"{M}:item/staff_{color}"}, "elements": els})
    out("rod", [part(0, 4, 22, 80)]); out("rod_short", [part(0, 4, 22, 46)]) # the short one is for the small pictures
    out("holder", [part(0, 4, 0, 6), part(0, 4, 20, 22), part(4, 14, 4, 6, 1.9), part(4, 14, 20, 22, 1.9), part(9, 14, 6, 20, 1.9)])
for c in ("crimson", "gold", "oak", "white"): holder(c)
wand = {**hold, "gui": {"rotation": [20, 45, -55], "translation": [-4.8, -6.1, 0], "scale": [0.8, 0.8, 0.8]}}
for n in ("staff", "command_staff", "golden_command_staff", "ultimate_weapon", "chance_staff", "nether_staff", "end_staff", "sea_staff"): w(f"{A}/models/item/{n}.json", {"parent": "builtin/entity", "textures": {"particle": "minecraft:block/crimson_planks"}, "display": wand})
def own(n, kind="generated"): w(f"{A}/models/item/{n}.json", {"parent": f"minecraft:item/{kind}", "textures": {"layer0": f"{M}:item/{n}"}})
FOODS = ["donut", "pizza", "sushi", "burger", "taco", "ramen", "cheese", "tomato"]
for n in FOODS + ["tomato_seeds"]: own(n)
for n in ("melon_sword", "powder_rod", "screwdriver"): own(n, "handheld")
flat("grapple_hook", "block/tripwire_hook", "generated")
flat("stick_flute", "item/bamboo"); flat("school_bell", "item/bell", "generated"); flat("mob_reins", "item/lead", "generated"); flat("tickle_feather", "item/feather"); flat("wonder_orb", "item/heart_of_the_sea", "generated")
w(f"{A}/blockstates/wand_wart.json", {"variants": {"": {"model": "minecraft:block/nether_wart_block"}}})
carry = lambda s, t=(0, 0, 0), g=(25, 135, 0): {"gui": at(list(g), list(t), s), "ground": at([0, 0, 0], [0, 3, 0], 0.5), "fixed": at([0, 90, 0], [0, 0, 0], 0.8), "thirdperson_righthand": at([0, 0, 0], [0, 2, 0], 0.75), "thirdperson_lefthand": at([0, 0, 0], [0, 2, 0], 0.75), "firstperson_righthand": at([0, 4, 0], [2, 3, -2], 0.7), "firstperson_lefthand": at([0, -4, 0], [2, 3, -2], 0.7), "head": at([0, 0, 0], [0, 0, 0], 1)}
tx = lambda **k: {**{a: f"minecraft:block/{b}" for a, b in k.items()}, "particle": f"minecraft:block/{list(k.values())[0]}"}
w(f"{A}/models/item/crop_cannon.json", {"textures": tx(a="barrel_side", b="copper_block", c="dispenser_front", d="iron_block"), "display": carry(0.72), "elements": [box([4, 5, 2], [12, 13, 14], "#a", uv=[0, 0, 16, 16]), box([4.5, 5.5, -6], [11.5, 12.5, 2], "#b", uv=[2, 2, 14, 14]), box([4, 5, -7.5], [12, 13, -6], "#c", uv=[3, 3, 13, 13]), box([6, 13, 5], [10, 17, 11], "#d", uv=[3, 3, 13, 13]), box([6.8, -1, 8], [9.2, 5, 11], "#a", uv=[0, 0, 4, 10])]})
w(f"{A}/models/item/note_guitar.json", {"textures": tx(a="note_block", b="stripped_dark_oak_log", c="gold_block", d="white_concrete", e="jukebox_side"), "display": carry(0.62, (-1, -2, 0), (15, 90, 45)), "elements": [box([6, -4, 3], [10, 5, 13], "#e", uv=[0, 0, 16, 16]), box([6, 5, 4], [10, 11, 12], "#a", uv=[0, 0, 16, 16]), box([7, 11, 7], [9, 25, 9], "#b", uv=[6, 0, 8, 14]), box([6.6, 25, 6.2], [9.4, 29, 9.8], "#c", uv=[4, 4, 10, 10]), box([5.8, -1, 7.3], [10.2, 25, 7.6], "#d", uv=[0, 0, 1, 16]), box([5.8, -1, 8.4], [10.2, 25, 8.7], "#d", uv=[0, 0, 1, 16])]})
w(f"{A}/models/item/nether_wart_wand.json", {"textures": tx(a="crimson_stem", b="nether_wart_block", c="shroomlight"), "display": carry(0.7, (0, -1, 0), (20, 45, 35)), "elements": [box([7, -8, 7], [9, 12, 9], "#a", uv=[6, 0, 8, 16]), box([5, 12, 5], [11, 18, 11], "#b", uv=[2, 2, 14, 14]), box([6.3, 18, 6.3], [9.7, 20.5, 9.7], "#b", uv=[2, 2, 8, 8]), box([4.5, 14, 7], [5, 16, 9], "#c", uv=[4, 4, 8, 8]), box([11, 13.5, 7], [11.5, 15.5, 9], "#c", uv=[4, 4, 8, 8]), box([7, 14, 4.5], [9, 16, 5], "#c", uv=[4, 4, 8, 8]), box([7, 14, 11], [9, 16, 11.5], "#c", uv=[4, 4, 8, 8])]})
hatty = [box([1, 8, 1], [15, 9.2, 15], "#a", uv=[0, 0, 16, 16]), box([3.5, 9.2, 3.5], [12.5, 19, 12.5], "#a", uv=[0, 0, 16, 16]), box([3.3, 9.2, 3.3], [12.7, 11.4, 12.7], "#b", uv=[0, 0, 16, 4])]
w(f"{A}/models/item/magic_hat.json", {"textures": tx(a="black_wool", b="red_wool"), "display": {**carry(0.78, (0, -4, 0), (25, 45, 180)), "thirdperson_righthand": at([180, 0, 0], [0, 9, -1], 0.65), "thirdperson_lefthand": at([180, 0, 0], [0, 9, -1], 0.65), "gui": at([25, 45, 0], [0, -4.5, 0], 0.85)}, "elements": hatty})
w(f"{A}/models/item/thinking_cap.json", {"textures": tx(a="crafting_table_side", b="crafting_table_top", c="redstone_lamp_on", d="iron_block"), "display": {**carry(0.9, (0, -5, 0), (25, 45, 0)), "thirdperson_righthand": at([0, 0, 0], [0, -3, 1], 0.6), "thirdperson_lefthand": at([0, 0, 0], [0, -3, 1], 0.6)}, "elements": [{"from": [3.5, 11, 3.5], "to": [12.5, 16, 12.5], "faces": {**{f: {"texture": "#a", "uv": [0, 0, 16, 9]} for f in ("north", "south", "east", "west")}, "up": {"texture": "#b"}, "down": {"texture": "#a"}}}, box([7.6, 16, 7.6], [8.4, 19, 8.4], "#d", uv=[4, 4, 6, 10]), box([6.5, 19, 6.5], [9.5, 22, 9.5], "#c", uv=[3, 3, 13, 13])]})
cube = {"parent": "builtin/entity", "textures": {"particle": "minecraft:block/dirt"}, "display": {"gui": at([30, 225, 0], [0, 0, 0], 0.72), "ground": at([0, 0, 0], [0, 3, 0], 0.3), "fixed": at([0, 0, 0], [0, 0, 0], 0.6), "thirdperson_righthand": at([75, 45, 0], [0, 2.5, 0], 0.42), "thirdperson_lefthand": at([75, 45, 0], [0, 2.5, 0], 0.42), "firstperson_righthand": at([0, 45, 0], [0, 0, 0], 0.4), "firstperson_lefthand": at([0, 225, 0], [0, 0, 0], 0.4)}}
for n in ("ultimate_core", "nether_core", "end_core", "sea_core"):
    w(f"{A}/models/item/{n}.json", cube); w(f"{A}/blockstates/{n}.json", {"variants": {"": {"model": f"{M}:block/{n}"}}}); w(f"{A}/models/block/{n}.json", {"textures": {"particle": "minecraft:block/dirt"}})
G = lambda a, b: box(a, b, "#gold", uv=[5, 5, 11, 11])
ring = [G([3, 12, 3], [13, 15, 4]), G([3, 12, 12], [13, 15, 13]), G([3, 12, 4], [4, 15, 12]), G([12, 12, 4], [13, 15, 12])]
for x, z in ((3, 3), (12, 3), (3, 12), (12, 12), (7.5, 3), (7.5, 12), (3, 7.5), (12, 7.5)): ring += [G([x, 15, z], [x + 1, 18.5, z + 1]), G([x - 0.3, 18.5, z - 0.3], [x + 1.3, 20.1, z + 1.3])]
w(f"{A}/models/item/crown.json", {"textures": {"gold": "minecraft:block/gold_block", "particle": "minecraft:block/gold_block"}, "elements": ring, "display": {"gui": at([25, 30, 0], [0, -8.5, 0], 1.1), "ground": at([0, 0, 0], [0, -2, 0], 0.5), "fixed": at([0, 0, 0], [0, -8, 0], 1), "head": at([0, 0, 0], [0, 0, 0], 1), "thirdperson_righthand": at([0, 0, 0], [0, -3, 1], 0.6), "thirdperson_lefthand": at([0, 0, 0], [0, -3, 1], 0.6), "firstperson_righthand": at([0, 20, 0], [1, -4, 0], 0.7), "firstperson_lefthand": at([0, -20, 0], [1, -4, 0], 0.7)}})
stage = lambda i: f"minecraft:block/beetroots_stage{i // 2}" if i < 4 else f"{M}:block/tomatoes_" + ("green" if i < 7 else "ripe")
w(f"{A}/blockstates/tomatoes.json", {"variants": {f"age={i}": {"model": f"{M}:block/tomatoes_{i}"} for i in range(8)}})
for i in range(8): w(f"{A}/models/block/tomatoes_{i}.json", {"parent": "minecraft:block/crop" if i < 4 else "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"crop" if i < 4 else "cross": stage(i)}})

gun = {"thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.7, 0.7, 0.7]}, "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.7, 0.7, 0.7]},
    "firstperson_righthand": {"rotation": [0, 4, 0], "translation": [2, 3, -2], "scale": [0.7, 0.7, 0.7]}, "firstperson_lefthand": {"rotation": [0, -4, 0], "translation": [2, 3, -2], "scale": [0.7, 0.7, 0.7]},
    "gui": {"rotation": [20, 130, 0], "translation": [0, 1, 0], "scale": [0.72, 0.72, 0.72]}, "ground": {"translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]}, "fixed": {"rotation": [0, 90, 0], "scale": [0.8, 0.8, 0.8]}}
w(f"{A}/models/item/note_blaster.json", {"textures": {"note": "minecraft:block/note_block", "iron": "minecraft:block/iron_block", "gold": "minecraft:block/gold_block", "particle": "minecraft:block/note_block"}, "display": gun,
    "elements": [box([4, 5, 4], [12, 13, 14], "#note", uv=[0, 0, 16, 16]), box([6, 7, -4], [10, 11, 4], "#iron", uv=[4, 4, 12, 12]), box([5, 6, -6], [11, 12, -4], "#gold", uv=[2, 2, 14, 14]), box([6.5, -1, 9], [9.5, 5, 12], "#iron", uv=[4, 4, 8, 12])]})
for e in ("crew", "rival", "duelist"): w(f"{A}/models/item/{e}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})

# ---- recipes
def shaped(n, rows, count=1, **key):
    w(f"{D}/recipe/{n}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": rows, "key": {k: {"item": v if ":" in v else f"minecraft:{v}"} for k, v in key.items()}, "result": {"id": f"{M}:{n}", "count": count}})
P = f"{M}:pixel"
shaped("pixel", ["RGB", " A "], 8, R="red_dye", G="green_dye", B="blue_dye", A="amethyst_shard")
shaped("stylus", ["  F", " P ", "I  "], F="feather", P=P, I="ink_sac")
shaped("ink_line", [" P", "S ", "P "], P=P, S="string")
shaped("chance_block", ["GPG", "PDP", "GPG"], 2, G="gold_ingot", P=P, D="dropper")
shaped("chance_staff", [" C", "B "], C=f"{M}:chance_block", B="blaze_rod")
shaped("note_blaster", ["IIN", " PI"], I="iron_ingot", N="note_block", P=P)
shaped("speed_trowel", ["IP", "S "], I="iron_ingot", P=P, S="stick")
shaped("parkour_token", ["PPP", "PRP", "PPP"], P=P, R="rabbit_foot")
w(f"{D}/recipe/parkour_token_from_feather.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["PFP", "FPF", "PFP"], "key": {"P": {"item": P}, "F": {"item": "minecraft:feather"}}, "result": {"id": f"{M}:parkour_token"}})
shaped("computer", ["IGI", "IRI", "PIP"], I="iron_ingot", G="glass_pane", R="redstone_block", P=P)
shaped("tyrant_sketch", ["PEP", "EME", "PEP"], P=P, E="ender_eye", M="paper")

def mix(n, *things, count=1): w(f"{D}/recipe/{n}.json", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [{"item": t if ":" in t else f"minecraft:{t}"} for t in things], "result": {"id": f"{M}:{n}", "count": count}})
shaped("staff", ["P", "F", "F"], P="crimson_planks", F="crimson_fence")
shaped("nether_core", ["MNM", "BSB", "MNM"], M="magma_block", N="crimson_nylium", B="blaze_rod", S="netherite_ingot")
shaped("end_core", ["PEP", "CSC", "PEP"], P="purpur_block", E="end_stone", C="popped_chorus_fruit", S="dragon_breath")
shaped("sea_core", ["PNP", "SHS", "PNP"], P="prismarine", N="prismarine_crystals", S="nautilus_shell", H="heart_of_the_sea")
shaped("ultimate_core", [" G ", "ASB", " C "], G="grass_block", S="nether_star", A=f"{M}:nether_core", B=f"{M}:end_core", C=f"{M}:sea_core")
shaped("grapple_hook", ["H", "C", "I"], H="tripwire_hook", C="chain", I="iron_block")
shaped("melon_sword", ["G", "M", "T"], G="glistering_melon_slice", M="magma_cream", T="totem_of_undying")
shaped("powder_rod", ["P", "R"], P="blaze_powder", R="blaze_rod")
shaped("screwdriver", ["I", "Y"], I="iron_ingot", Y="yellow_dye")
shaped("crown", ["G G", "GBG"], G="gold_ingot", B="gold_block")
shaped("stick_flute", ["C", "B", "B"], C="candle", B="stick")
shaped("school_bell", [" S ", "GPG", "GGG"], S="stick", G="gold_ingot", P=P)
shaped("mob_reins", ["L L", " S ", "F F"], L="leather", S="saddle", F="fishing_rod")
shaped("crop_cannon", ["CHC", "CDC", " B "], C="copper_ingot", H="hopper", D="dispenser", B="barrel")
shaped("note_guitar", ["  G", "JS ", "NJ "], G="gold_ingot", S="string", J="jukebox", N="note_block")
shaped("nether_wart_wand", [" W", "R "], W="nether_wart_block", R="blaze_rod")
shaped("wonder_orb", ["PCP", "AEA", "PCP"], P=P, C=f"{M}:chance_block", A="amethyst_shard", E="ender_eye")
shaped("magic_hat", [" W ", "WPW", "RRR"], W="black_wool", P=P, R="rabbit_hide")
shaped("thinking_cap", [" L ", "HCH"], L="redstone_lamp", C="crafting_table", H="leather")
mix("tickle_feather", "feather", P, "pink_dye")
T, C = f"{M}:tomato", f"{M}:cheese"
mix("tomato_seeds", T, count=2); mix("donut", "wheat", "sugar", "cocoa_beans", count=2); mix("sushi", "cod", "salmon", "dried_kelp", "dried_kelp", count=2); mix("pizza", "bread", "bread", T, C, "cooked_beef", count=2); mix("burger", "bread", T, C, "cooked_beef"); mix("taco", "bread", T, C, "cooked_chicken"); mix("ramen", "bowl", "wheat", "egg", "dried_kelp", "cooked_porkchop")
w(f"{D}/recipe/cheese.json", {"type": "minecraft:smelting", "category": "food", "ingredient": {"item": "minecraft:milk_bucket"}, "result": {"id": C, "count": 3}, "experience": 0.2, "cookingtime": 200})

# ---- loot and worlds
def drops(n, pools): w(f"{D}/loot_table/{n}.json", {"type": "minecraft:entity" if n.startswith("entities") else "minecraft:block", "pools": pools})
def item(n, lo=1, hi=1): return {"rolls": 1, "entries": [{"type": "minecraft:item", "name": n if ":" in n else f"{M}:{n}", "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]}]}
drops("blocks/computer", [{**item("computer"), "conditions": [{"condition": "minecraft:survives_explosion"}]}])
f = item("file"); f["entries"][0]["functions"] = [{"function": "minecraft:copy_components", "source": "block_entity", "include": [f"{M}:file"]}]
drops("blocks/file", [f])
for n in ("ultimate_core", "nether_core", "end_core", "sea_core"): drops(f"blocks/{n}", [{**item(n), "conditions": [{"condition": "minecraft:survives_explosion"}]}])
drops("entities/duelist", [item("pixel", 2, 6), {**item("staff"), "conditions": [{"condition": "minecraft:random_chance", "chance": 0.25}]}])
# ---- enchantments
w(f"{D}/tags/item/staffs.json", {"values": [f"{M}:{n}" for n in ("staff", "command_staff", "golden_command_staff", "ultimate_weapon", "nether_staff", "end_staff", "sea_staff")]})
def enchant(n, most, weight, lo, per, cost, effects=None): w(f"{D}/enchantment/{n}.json", {"description": {"translate": f"enchantment.{M}.{n}"}, "supported_items": f"#{M}:staffs", "weight": weight, "max_level": most, "min_cost": {"base": lo, "per_level_above_first": per}, "max_cost": {"base": lo + 40, "per_level_above_first": per}, "anvil_cost": cost, "slots": ["mainhand"], "effects": effects or {}})
enchant("quick_hands", 3, 10, 5, 9, 1); enchant("echo", 2, 4, 15, 12, 4)
enchant("skyborne", 1, 1, 25, 0, 8, {"minecraft:attributes": [{"id": f"{M}:skyborne", "attribute": "neoforge:creative_flight", "amount": 1, "operation": "add_value"}]})
for t in ("in_enchanting_table", "tradeable", "on_random_loot"): w(f"data/minecraft/tags/enchantment/{t}.json", {"values": [f"{M}:quick_hands", f"{M}:echo"]})
w("data/minecraft/tags/enchantment/treasure.json", {"values": [f"{M}:skyborne"]})
ripe = [{"condition": "minecraft:block_state_property", "block": f"{M}:tomatoes", "properties": {"age": "7"}}]
drops("blocks/tomatoes", [item("tomato_seeds"), {**item("tomato", 1, 3), "conditions": ripe}])
seeds = {**item("tomato_seeds"), "conditions": [{"condition": "minecraft:random_chance", "chance": 0.04}]}
w(f"{D}/loot_table/grass.json", {"type": "minecraft:block", "pools": [seeds]})
w(f"{D}/loot_modifiers/tomatoes.json", {"type": "neoforge:add_table", "conditions": [{"condition": "minecraft:any_of", "terms": [{"condition": "neoforge:loot_table_id", "loot_table_id": f"minecraft:blocks/{b}"} for b in ("short_grass", "tall_grass")]}], "table": f"{M}:grass"})
w("data/neoforge/loot_modifiers/global_loot_modifiers.json", {"replace": False, "entries": [f"{M}:tomatoes"]})
w("data/minecraft/tags/block/crops.json", {"values": [f"{M}:tomatoes"]}); w("data/minecraft/tags/item/swords.json", {"values": [f"{M}:melon_sword"]})
drops("entities/rival", [item("pixel", 0, 3)]); drops("entities/crew", []); drops("entities/tyrant", [item("command_staff"), item("pixel", 24, 40), item("chance_block", 3, 6)])
w(f"data/minecraft/tags/block/mineable/pickaxe.json", {"values": [f"{M}:chance_block", f"{M}:computer"]})
w(f"{D}/neoforge/biome_modifier/spawns.json", {"type": "neoforge:add_spawns", "biomes": "#minecraft:is_overworld", "spawners": [{"type": f"{M}:rival", "weight": 14, "minCount": 1, "maxCount": 2}, {"type": f"{M}:duelist", "weight": 4, "minCount": 1, "maxCount": 1}, {"type": f"{M}:crew", "weight": 2, "minCount": 1, "maxCount": 1}]})

# the sketch hut
it = lambda n, lo, hi, weight: {"type": "minecraft:item", "weight": weight, "name": n if ":" in n else f"{M}:{n}", "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]}
w(f"{D}/loot_table/chests/sketch_hut.json", {"type": "minecraft:chest", "pools": [{"rolls": 1, "entries": [it("pixel", 8, 18, 1)]}, {"rolls": 1, "entries": [it("stylus", 1, 1, 3), it("ink_line", 1, 1, 3), it("note_blaster", 1, 1, 2), it("speed_trowel", 1, 1, 2), it("chance_staff", 1, 1, 1), it("tyrant_sketch", 1, 1, 1)]}, {"rolls": {"type": "minecraft:uniform", "min": 2, "max": 5}, "entries": [it("chance_block", 1, 2, 2), it("minecraft:paper", 2, 8, 4), it("minecraft:ink_sac", 1, 5, 4), it("minecraft:bread", 1, 4, 3), it("minecraft:iron_ingot", 1, 5, 3), it("minecraft:gold_ingot", 1, 3, 2)]}]})
w(f"{D}/worldgen/configured_feature/sketch_hut.json", {"type": f"{M}:sketch_hut", "config": {}})
w(f"{D}/worldgen/placed_feature/sketch_hut.json", {"feature": f"{M}:sketch_hut", "placement": [{"type": "minecraft:rarity_filter", "chance": 260}, {"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"}, {"type": "minecraft:biome"}]})
w(f"{D}/neoforge/biome_modifier/huts.json", {"type": "neoforge:add_features", "biomes": "#minecraft:is_overworld", "features": f"{M}:sketch_hut", "step": "surface_structures"})

book = lambda n, lvl, weight: {"type": "minecraft:item", "name": "minecraft:book", "weight": weight, "functions": [{"function": "minecraft:set_enchantments", "enchantments": {f"{M}:{n}": lvl}}]}
w(f"{D}/loot_table/chests/staff_shrine.json", {"type": "minecraft:chest", "pools": [{"rolls": 1, "entries": [it("staff", 1, 1, 1)]}, {"rolls": 1, "entries": [book("skyborne", 1, 3), book("echo", 1, 3), book("quick_hands", 2, 4), it("grapple_hook", 1, 1, 3), it("crown", 1, 1, 2)]}, {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 5}, "entries": [it(f"minecraft:{b}", lo, hi, k) for b, lo, hi, k in (("magma_block", 1, 2, 3), ("ice", 1, 3, 3), ("slime_block", 1, 2, 3), ("tnt", 1, 3, 3), ("note_block", 1, 1, 2), ("copper_block", 1, 2, 3), ("gold_block", 1, 1, 1), ("lapis_block", 1, 2, 2), ("honey_block", 1, 2, 2), ("cobweb", 1, 3, 2), ("crying_obsidian", 1, 1, 2), ("heart_of_the_sea", 1, 1, 1))]}, {"rolls": 1, "entries": [it("pixel", 6, 16, 1)]}]})
w(f"{D}/worldgen/configured_feature/staff_shrine.json", {"type": f"{M}:staff_shrine", "config": {}})
w(f"{D}/worldgen/placed_feature/staff_shrine.json", {"feature": f"{M}:staff_shrine", "placement": [{"type": "minecraft:rarity_filter", "chance": 420}, {"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"}, {"type": "minecraft:biome"}]})
w(f"{D}/neoforge/biome_modifier/shrines.json", {"type": "neoforge:add_features", "biomes": "#minecraft:is_overworld", "features": f"{M}:staff_shrine", "step": "surface_structures"})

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

adv("staff", "staff", "Room for a Block", "Make a staff", has("staff"), "pixel")
adv("ultimate", "ultimate_weapon", "All the Worlds in One", "Put an Ultimate Core into a staff", has("ultimate_weapon"), "tyrant", "challenge")
for n, icon, t, about in (("flute", "stick_flute", "Shhh", "Make a stick flute"), ("reins", "mob_reins", "Giddy Up", "Make mob reins"), ("bell", "school_bell", "Class Is in Session", "Make a school bell"), ("guitar", "note_guitar", "Encore", "Make a note guitar"), ("orb", "wonder_orb", "Ask the Orb", "Make a wonder orb")): adv(n, icon, t, about, has(icon), "pixel")
adv("duelist", "staff", "En Garde", "Beat a duelist", kill("duelist"), "rival")
for n, t in (("nether", "Hot Stuff"), ("end", "The Long Way Home"), ("sea", "High Tide")): adv(n, f"{n}_staff", t, f"Put a core into a staff: {n}", has(f"{n}_staff"), "staff")
adv("crown", "crown", "Long Live Me", "Make a crown", has("crown"), "pixel")
adv("line", "ink_line", "Swinger", "Make an ink line", has("ink_line"), "pixel")
never = {"trigger": "minecraft:impossible"}
for n, icon, title, about in [("icon", "minecraft:paper", "Borrowed From Myself", "Dig an icon out of your desktop"), ("caves", "minecraft:iron_pickaxe", "Under the Taskbar", "Dig through the taskbar"), ("edge", "minecraft:glass_pane", "Out of Frame", "Break the side of your screen"), ("throw", "minecraft:snowball", "Heavy Lifting", "Throw something on your desktop"), ("shatter", "minecraft:glass", "Have You Tried Turning It Off", "Shatter a window"), ("program", "minecraft:chest", "Portable Edition", "Take a program along as a block"), ("coins", "minecraft:gold_nugget", "Loose Change", "Collect every coin in a coin rush")]:
    adv(f"desktop_{n}", icon, title, about, never, "computer")

# ---- texts
L = {"itemGroup.stickcraft": "StickCraft", "key.categories.stickcraft": "StickCraft", "key.stickcraft.edit": "StickCraft menu", "key.stickcraft.desktop": "Go to the desktop", "key.stickcraft.dash": "Dash", "key.stickcraft.emote": "Emotes", "key.stickcraft.power": "Use your power", "key.stickcraft.powers": "Powers", "key.stickcraft.view": "Turn the view", "key.stickcraft.grab": "Grab and throw", "stickcraft.view.turned": "Turned: you look %s now", "stickcraft.view.north": "north", "stickcraft.view.east": "east", "stickcraft.view.south": "south", "stickcraft.view.west": "west",
 "block.stickcraft.ink": "Ink", "block.stickcraft.chance_block": "Chance Block", "block.stickcraft.computer": "Computer",
 "item.stickcraft.pixel": "Pixel", "item.stickcraft.stylus": "Stylus", "item.stickcraft.ink_line": "Ink Line", "item.stickcraft.ink_line.about": "Hold to swing from wherever you point", "item.stickcraft.command_staff": "Command Staff", "item.stickcraft.chance_staff": "Chance Staff", "item.stickcraft.note_blaster": "Note Blaster", "item.stickcraft.note_blaster.about": "Look up for higher notes. Keep a steady beat for a drop.",
 "item.stickcraft.speed_trowel": "Speed Trowel", "item.stickcraft.parkour_token": "Parkour Token", "item.stickcraft.tyrant_sketch": "Sketch of a Tyrant", "item.stickcraft.crew_spawn_egg": "Crew Spawn Egg", "item.stickcraft.rival_spawn_egg": "Rival Spawn Egg",
 "entity.stickcraft.crew": "Crew Member", "entity.stickcraft.rival": "Rival", "entity.stickcraft.tyrant": "The Sketch Tyrant", "entity.stickcraft.note": "Note",
 "stickcraft.editor": "Design your stick figure", "stickcraft.editor.flames": "Learn the Fire power to get flames", "stickcraft.switch": "Sneak and use to switch", "stickcraft.reward": "You brought %s pixels home from the desktop!",
 "stickcraft.fill.aim": "Point at something you drew", "stickcraft.fill.block": "Hold a block in your other hand", "stickcraft.trowel.none": "Put some full blocks in your other hand or hotbar",
 "stickcraft.parkour.room": "You need open sky above you for this", "stickcraft.parkour.go": "Go! Use the token again to stop", "stickcraft.parkour.score": "%s jumps", "stickcraft.parkour.end": "Parkour: %s jumps (best: %s)",
 "stickcraft.crew.joined": "%s joined your crew", "stickcraft.crew.hire": "%s %s Give a gold ingot, an emerald or a pixel to hire.", "stickcraft.crew.stay": "%s stays here", "stickcraft.crew.follow": "%s follows you",
 "stickcraft.crew.0": "builds a soft landing when you fall.", "stickcraft.crew.1": "throws healing and strength your way.", "stickcraft.crew.2": "calls wolves when there's a fight.", "stickcraft.crew.3": "shoots volleys with a homemade crossbow.", "stickcraft.crew.4": "is a doodle.",
 "stickcraft.away": "Your stick figure is out on your desktop", "stickcraft.away.wait": "Opening a way out...", "stickcraft.away.call": "Call it back", "stickcraft.away.both": "Keep playing here too", "stickcraft.away.pixels": "%s pixels so far", "stickcraft.away.trouble": "Desktop mode didn't start: %s",
 "block.stickcraft.file": "File", "stickcraft.file.about": "From your desktop. Place it and use it to look inside.", "stickcraft.file.other": "That one is on somebody else's computer", "stickcraft.file.none": "This is part of Windows, not a file", "stickcraft.file.gone": "It isn't there anymore", "stickcraft.file.other_kind": "This opens on your computer, not in here", "stickcraft.file.open": "Open on my computer", "stickcraft.file.sure": "Sure? Click again to open",
 "stickcraft.power.ready": "You can learn %s now: open Powers with %s pixels", "stickcraft.power.pixels": "You need %s pixels", "stickcraft.power.on": "On", "stickcraft.power.off": "Switch on", "stickcraft.power.learn": "Learn: %s pixels", "stickcraft.power.locked": "Locked",
 "stickcraft.power.fire": "Fire", "stickcraft.power.fire.about": "Burning fists and a blast of flames. Unlocks flame trails.", "stickcraft.power.fire.feat": "First beat a blaze",
 "stickcraft.power.frost": "Frost", "stickcraft.power.frost.about": "Hits slow them down; a blast freezes them.", "stickcraft.power.frost.feat": "First beat a stray",
 "stickcraft.power.gust": "Gust", "stickcraft.power.gust.about": "Blows them away. Aim down to launch yourself.", "stickcraft.power.gust.feat": "First make 15 jumps in one parkour run",
 "stickcraft.power.lightning": "Lightning", "stickcraft.power.lightning.about": "Dash straight through them as a bolt.", "stickcraft.power.lightning.feat": "First beat the Sketch Tyrant",
 "stickcraft.power.blink": "Blink", "stickcraft.power.blink.about": "Jump to where you look, straight through them.", "stickcraft.power.blink.feat": "First beat an enderman",
 "stickcraft.power.quake": "Quake", "stickcraft.power.quake.about": "The ground jumps up in a line ahead of you.", "stickcraft.power.quake.feat": "First hit three at once with a ground slam",
 "stickcraft.keys.moved": "Some of StickCraft's keys were taken by other mods, so they moved: %s", "stickcraft.out": "Behind your screen. %s, or the hole, takes you back", "stickcraft.hub.design": "Design", "stickcraft.hub.powers": "Powers", "stickcraft.hub.emotes": "Emotes", "stickcraft.hub.desktop": "Desktop", "stickcraft.hub.guide": "Guide", "stickcraft.hub.settings": "Settings",
 "stickcraft.guide.start": "Start", "stickcraft.guide.start.text": "%1$s opens the menu: design your stick figure there.\nMost things are made of pixels: red, green and blue dye with an amethyst shard make eight.\nYou see the world from the side: A and D walk, W and S step to the next lane.\n%6$s turns the world a quarter.",
 "stickcraft.guide.moves": "Moves", "stickcraft.guide.moves.text": "Jump again in the air to flip, off a wall to wall jump. Sprint along a wall to run on it.\nSneak while sprinting to slide; look down and sneak in the air to slam.\n%2$s dashes. Every fourth hit in a row sends them flying.",
 "stickcraft.guide.tools": "Tools", "stickcraft.guide.tools.text": "%3$s with your hands: lift a mob or block, again to throw it. Sneak to put it down.\nThe stylus draws solid lines in the air. The ink line lets you swing.\nSneak and use switches what a tool does.",
 "stickcraft.guide.powers.text": "Each power asks for a feat first, then pixels. The Powers page says which.\n%4$s uses the one that's on, and it goes into your punches too.",
 "stickcraft.guide.powers": "Powers", "stickcraft.guide.world": "World", "stickcraft.guide.world.text": "Crew members walk about by day: hire them with gold, an emerald or a pixel.\nRivals come at night, and guard the white sketch huts with a chest inside.\nA Sketch of a Tyrant brings the boss, who has the Command Staff.",
 "stickcraft.guide.desktop": "Desktop", "stickcraft.guide.desktop.text": "%7$s lets your figure out onto your real desktop, with your real inventory.\nDig out icons, throw windows. Break the side of the screen or the taskbar and you step out into your real world; %7$s brings you back.\nEsc opens the menu there. No file or program is ever changed or closed.",
 "stickcraft.configuration.otherMoves.ours": "Only StickCraft", "stickcraft.configuration.otherMoves.mix": "StickCraft first", "stickcraft.configuration.otherMoves.theirs": "Other mods first", "stickcraft.configuration.title": "StickCraft", "stickcraft.configuration.section.stickcraft.client.toml": "Yours", "stickcraft.configuration.section.stickcraft.client.toml.title": "Yours", "stickcraft.configuration.section.stickcraft.server.toml": "This world", "stickcraft.configuration.section.stickcraft.server.toml.title": "This world"}
for k, n, t in [("viewDistance", "Camera: distance", "How far away the camera is, in blocks"), ("viewTilt", "Camera: tilt", "How much the camera looks down, in degrees"), ("otherMoves", "Moves", "Whose moves your stick figure makes: always StickCraft's own; its own, but attacks, spells, rolls, emotes and guns of other mods too; or everything other mods do"), ("trails", "Trails", "Particles behind stick figures"), ("parkour", "Parkour", "Flips, wall runs, slides, dashes and slams"), ("powers", "Powers", "Using powers"), ("grabbing", "Grabbing", "Lifting and throwing mobs and blocks by hand"), ("desktopWorld", "World from the desktop", "Stepping out into this world through the edge of the screen"), ("desktopRewards", "Pixels from the desktop", "Bringing home what was earned on the desktop"), ("mobLanes", "Mobs in your lane", "Mobs come to the lane of the nearest player and stay in it"), ("fistBonus", "Fist damage", "How much harder stick figures hit with bare hands")]:
    L[f"stickcraft.configuration.{k}"] = n; L[f"stickcraft.configuration.{k}.tooltip"] = t
for k, n, t in [("draw", "Draw", "hold to draw solid lines in the air"), ("erase", "Erase", "hold to rub ink out"), ("grab", "Grab", "hold to lift a mob or block, let go to throw"), ("fill", "Fill", "turns a drawing into the blocks in your other hand"), ("doodle", "Doodle", "draws a friend who fights for a minute"),
    ("barrage", "Barrage", "throws the ground at them"), ("lightning", "Lightning", "strikes where you look"), ("levitate", "Lift and Slam", "everyone up, then down"), ("freeze", "Freeze", "stops everything around you"), ("giant", "Giant", "makes you huge for a while"), ("clones", "Clones", "three of you"),
    ("bridge", "Bridge", "16 blocks ahead"), ("stairs", "Stairs", "12 steps up"), ("wall", "Wall", "in front of you"), ("tower", "Tower", "up you go"), ("shelter", "Shelter", "walls and a roof")]:
    L[f"stickcraft.mode.{k}"] = n; L[f"stickcraft.mode.{k}.about"] = t
for k, n in {"item.stickcraft.staff": "Staff", "item.stickcraft.staff.of": "%s Staff", "item.stickcraft.golden_command_staff": "Golden Command Staff", "item.stickcraft.ultimate_weapon": "Ultimate Weapon", "block.stickcraft.ultimate_core": "Ultimate Core", "item.stickcraft.grapple_hook": "Grapple Hook", "item.stickcraft.grapple_hook.about": "Pulls you there, or pulls them here", "item.stickcraft.melon_sword": "Melon Sword of Undying", "item.stickcraft.melon_sword.about": "Saves you from dying while you hold it, once every 5 minutes", "item.stickcraft.powder_rod": "Powder Rod", "item.stickcraft.powder_rod.about": "Use it to throw a burning block", "item.stickcraft.screwdriver": "Screwdriver", "item.stickcraft.screwdriver.about": "Turns blocks around", "item.stickcraft.crown": "Crown", "item.stickcraft.crown.about": "Your crew fights harder near you, and piglins leave you alone",
    "item.stickcraft.donut": "Donut", "item.stickcraft.pizza": "Pizza", "item.stickcraft.sushi": "Sushi", "item.stickcraft.burger": "Burger", "item.stickcraft.taco": "Taco", "item.stickcraft.ramen": "Ramen", "item.stickcraft.cheese": "Cheese", "item.stickcraft.tomato": "Tomato", "item.stickcraft.tomato_seeds": "Tomato Seeds", "block.stickcraft.tomatoes": "Tomatoes",
    "stickcraft.staff.open": "Sneak and use: powers, and the block inside", "stickcraft.staff.empty": "Empty: sneak and use it to put a block in", "stickcraft.staff.inside": "Block inside", "stickcraft.staff.out": "Take it out", "stickcraft.staff.none": "No blocks in your inventory", "stickcraft.staff.powers": "Powers", "stickcraft.staff.pick": "Click: put inside. Right click: build with it", "stickcraft.staff.search": "Find a block", "stickcraft.staff.command": "Command to run where you point", "stickcraft.staff.building": "Building with: %s",
    "stickcraft.staff.admins": "Only admins can use this staff (in your own world: switch cheats on)", "stickcraft.staff.needs": "You need %s for that", "stickcraft.staff.build": "Hold a block in your other hand",
    "stickcraft.gold.corner": "First corner: %s. Use it again on the other corner", "stickcraft.gold.filled": "%s blocks changed", "stickcraft.gold.big": "Too big: %s blocks, at most %s", "stickcraft.gold.undone": "Undone: %s blocks", "stickcraft.gold.nothing": "Nothing to undo", "stickcraft.gold.nocommand": "Write a command first: sneak and use the staff", "stickcraft.gold.flyon": "You can fly", "stickcraft.gold.flyoff": "No more flying", "stickcraft.gold.godon": "Nothing can hurt you", "stickcraft.gold.godoff": "You can be hurt again", "stickcraft.gold.stopped": "Time stands still", "stickcraft.gold.runs": "Time goes on", "stickcraft.gold.purged": "%s monsters gone", "stickcraft.gold.healed": "%s healed"}.items(): L[k] = n
for k, n, t in [("fireball", "Fireball", "a burning block that bursts"), ("arrows", "Arrows", "a whole volley"), ("hold", "Hold", "hold to lift somebody, let go to throw"), ("push", "Push", "throws everyone back, arrows too"), ("raise", "Wall", "draws a wall ahead of you"), ("shield", "Shield", "turns arrows around for 8 seconds"), ("blink", "Blink", "jump to where you look"), ("bless", "Bless", "heals you and your friends"), ("curse", "Glitch", "they flicker about and grow weak"), ("build", "Build", "places the block in your other hand, from afar"),
    ("beam", "World Beam", "hold to burn through everything"), ("worlds", "World Storm", "throws pieces of all three worlds"), ("hole", "Void", "pulls them all in, then bursts"), ("meteors", "Meteors", "burning rocks from above"), ("stop", "Time Stop", "nobody else moves for 6 seconds"), ("shatter", "Shatter", "one enormous slam"), ("warp", "Warp", "jump up to 48 blocks"),
    ("place", "Place", "any block, as far as you see"), ("area", "Fill", "two corners, full of your block"), ("delete", "Delete", "the mob or block you point at"), ("copy", "Copy", "copies your other hand, or picks the block you point at"), ("command", "Command", "runs your command where you point"), ("heal", "Heal All", "everyone around is well and fed"), ("flight", "Fly", "flying on or off"), ("god", "Invincible", "on or off"), ("creative", "Game Mode", "creative or survival"), ("time", "Day and Night", "switches between them"), ("weather", "Weather", "clear, rain, thunder"), ("freezeall", "Stop the World", "everything stands still, or goes on"), ("purge", "No Monsters", "removes every monster around"), ("undo", "Undo", "takes back Place, Fill and Delete")]:
    L[f"stickcraft.mode.{k}"] = n; L[f"stickcraft.mode.{k}.about"] = t
for k, n in {"block.stickcraft.nether_core": "Nether Core", "block.stickcraft.end_core": "End Core", "block.stickcraft.sea_core": "Sea Core", "item.stickcraft.nether_staff": "Nether Staff", "item.stickcraft.end_staff": "End Staff", "item.stickcraft.sea_staff": "Sea Staff", "item.stickcraft.duelist_spawn_egg": "Duelist Spawn Egg", "entity.stickcraft.duelist": "Duelist",
    "enchantment.stickcraft.quick_hands": "Quick Hands", "enchantment.stickcraft.echo": "Echo", "enchantment.stickcraft.skyborne": "Skyborne", "stickcraft.staff.mend": "Hold something damaged in your other hand", "tag.item.stickcraft.staffs": "Staffs",
    "stickcraft.look": "Look", "stickcraft.look.rod": "Rod", "stickcraft.look.holder": "Holder", "stickcraft.look.glow": "Glow", "stickcraft.look.hue": "Color", "stickcraft.look.saturation": "Strength", "stickcraft.look.brightness": "Brightness", "stickcraft.look.code": "Color code", "stickcraft.look.made": "What it's made of", "stickcraft.look.finish": "Finish", "stickcraft.look.finish.plain": "Plain", "stickcraft.look.finish.rainbow": "Rainbow", "stickcraft.look.finish.shining": "Glows in the dark", "stickcraft.look.finish.pulse": "Pulse",
    "stickcraft.look.flight": "Flying", "stickcraft.look.flight.auto": "By speed", "stickcraft.look.flight.float": "Float", "stickcraft.look.flight.ride": "Ride", "stickcraft.look.flight.surf": "Surf", "stickcraft.look.flight.charge": "Charge", "stickcraft.look.flight.rotor": "Helicopter"}.items(): L[k] = n
for k, n, t in [("flames", "Flames", "fire right ahead of you"), ("ghast", "Ghast Shots", "three burning blocks"), ("eruption", "Eruption", "the ground bursts in a line"), ("inferno", "Inferno", "rings of fire around you"), ("seekers", "Seekers", "lights that find them and lift them up"), ("warpshort", "Warp", "jump up to 30 blocks"), ("breath", "Dragon Breath", "a cloud that burns"), ("gravity", "Gravity", "everyone up, then down"), ("wave", "Wave", "washes them away"), ("bubble", "Bubble", "traps them, then pops"), ("tridents", "Trident Rain", "six from above"), ("whirlpool", "Whirlpool", "round and round and in")]:
    L[f"stickcraft.mode.{k}"] = n; L[f"stickcraft.mode.{k}.about"] = t
for k, n, t in [("stick_flute", "Stick Flute", "Hold to play: monsters calm down, even the Warden"), ("school_bell", "School Bell", "Monsters nearby become your students for a minute, and fight for you"), ("mob_reins", "Mob Reins", "Use on a mob to ride it. Keep them in your hand to steer; use them to make a ghast spit fire"), ("crop_cannon", "Crop Cannon", "Shoots food: your other hand first. Heals friends. Baked potatoes burst"), ("note_guitar", "Note Guitar", "Keep playing: every fourth chord is a solo"), ("nether_wart_wand", "Nether Wart Wand", "Grows a bridge where you look; sneak for a wall. It withers after 10 seconds"), ("wonder_orb", "Wonder Orb", "Six pixels for something from some chest somewhere"), ("magic_hat", "Magic Hat", "What's in it? Mostly rabbits. Mostly nice ones"), ("thinking_cap", "Thinking Cap", "Use to craft anywhere. Sneak and use to wear it"), ("tickle_feather", "Tickle Feather", "Use it on a mob: it can't do anything but laugh")]:
    L[f"item.stickcraft.{k}"] = n; L[f"item.stickcraft.{k}.about"] = t
for k, n in (("music", "Music"), ("mixup", "Mix-up"), ("berserk", "Berserk"), ("awakening", "Awakening")):
    for i, t in (("potion", "Potion of %s"), ("splash_potion", "Splash Potion of %s"), ("lingering_potion", "Lingering Potion of %s"), ("tipped_arrow", "Arrow of %s")): L[f"item.minecraft.{i}.effect.stickcraft_{k}"] = t % n
L |= {"effect.stickcraft.music": "Music", "effect.stickcraft.calm": "Calm", "effect.stickcraft.student": "Student", "effect.stickcraft.tickled": "Tickled", "effect.stickcraft.berserk": "Berserk", "effect.stickcraft.mixup": "Mix-up", "effect.stickcraft.awakening": "Awakening", "block.stickcraft.wand_wart": "Nether Wart Growth",
    "stickcraft.props.needs": "You need %s %s", "stickcraft.props.class": "%s students in class", "stickcraft.props.hungry": "Nothing to eat to shoot with", "stickcraft.props.bunny": "That's no ordinary rabbit!"}
L["stickcraft.configuration.openBoard"] = "List of open worlds"; L["stickcraft.configuration.openBoard.tooltip"] = "The website that keeps the public list. Everyone who wants to find each other needs the same one."
for k, t in {"tab": "Open", "heading": "Open worlds: anyone can join", "title": "Open your world to everyone", "pause.off": "Open to Everyone", "pause.on": "Open: who's here?", "name": "World name", "mode": "Visitors play in", "ask": "New players", "ask.yes": "Ask me first", "ask.no": "Just come in", "ask.yes.about": "You get a message and decide who comes in", "ask.no.about": "Anyone in the world can walk in at any time",
    "about": "Your world goes on a public list. Everyone sees its name, your player name (%s) and your mods, and strangers can join. Don't put your real name or where you live in the name.", "go": "Open the world", "get": "Get e4mc (website)", "close": "Close it again", "opening": "Opening...", "isopen": "Open: %s", "alone": "Nobody is here yet. Keep playing, they'll find you.", "visitors": "Visitors: %s", "kick": "Kick", "block": "Block", "let": "[Let in]", "unblock": "Blocked players: %s", "unblock.one": "Unblock %s", "blocked.title": "These players can't join your open worlds",
    "failed.relay": "This needs the free mod e4mc, which makes your world reachable without changing your router. Put it in your mods folder.", "failed.relay_changed": "This version of e4mc works differently. Try version 6.2.3.", "failed.relay_down": "The relay doesn't answer. Check your internet, or try again later.", "failed.account": "You need to be signed in to Minecraft, so that nobody can pretend to be somebody else.", "failed.lan": "The world couldn't be opened to LAN.", "failed.many": "You have too many mods for the list.", "failed.board": "The list can't be reached right now, so nobody can find you.",
    "no": "You can't join this world", "kicked": "The owner asked you to leave", "asked": "The owner has been asked. Try again in a moment!", "knock": "%s wants to join.", "nobody": "%s isn't at the door", "blocked": "%s is blocked", "letin": "%s can come in now",
    "join": "Join World", "refresh": "Refresh", "show.all": "Showing: All", "show.same": "Showing: Same Mods", "looking": "Looking for open worlds...", "nolist": "The list can't be reached. Check your internet and press Refresh.", "none": "No open worlds right now. Open yours: in your world, press Escape, then Open to Everyone.", "none.same": "Nobody with the same mods right now.", "silent": "no answer", "row": "%s - %s - %s", "row.ask": "asks first", "row.free": "come in", "row.other": "Different mods", "pick": "Pick a world to see its mods.",
    "mods.same": "Same mods as you", "mods.other": "Not the same mods", "mods.missing": "+ %s (you need this)", "mods.extra": "- %s (they don't have this)", "mods.version": "~ %s (other version)"}.items(): L[f"stickcraft.open.{k}"] = t
for k, t in {"honey": "Makes them stick to the ground", "cactus": "Needles all around you", "wool": "A soft landing, and a hop in the air", "glass": "A fan of shards", "sculk": "A scream that goes through them, and darkness", "copper": "Lightning that jumps from one to the next", "iron": "A magnet for things and for armor", "piston": "One mighty punch", "web": "Wraps them up", "pumpkin": "Scares them away", "cake": "Feeds you and your friends", "books": "Mends what's in your other hand, for one lapis lazuli"}.items(): L[f"stickcraft.inside.{k}"] = t
for k, t in {"tnt": "Throws TNT", "anvil": "Drops anvils on them", "magma": "Throws burning rocks; fire can't hurt you", "bone": "Makes plants grow where you point", "lapis": "Turns lapis lazuli into experience", "redstone": "Makes you fast", "gold": "Golden hearts, and you take less damage", "netherite": "A heavy shockwave, and you take much less damage", "diamond": "Three sharp throws", "emerald": "Villagers see a hero", "ice": "Freezes everyone around", "slime": "Launches you up, and you land softly", "sponge": "Soaks up water", "light": "Shows where everyone is, and you see in the dark", "obsidian": "A shield that turns arrows around", "note": "A blast of sound", "dispenser": "Shoots a volley of arrows", "beacon": "A beam of light; heals you while you hold it", "chance": "A surprise, for one pixel", "blink": "Jump to where you look", "throw": "Throws copies of the block: harder blocks hurt more"}.items(): L[f"stickcraft.inside.{k}"] = t
L["stickcraft.guide.tools.text"] += "\nAny block fits into a staff, and each does something else: sneak and use the staff to change it."
w(f"{A}/lang/en_us.json", L)
