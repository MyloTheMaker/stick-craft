#!/usr/bin/env python3
"""What's in those mods, going by their item pictures: ids.py FOLDER find NAMESPACE REGEX [N]  or  ids.py FOLDER sets NAMESPACE [N]"""
import glob, re, sys, zipfile
folder, what, ns = sys.argv[1:4]; names = set()
if what == "mobs": # everything that can be summoned, going by its name in English: ids.py FOLDER mobs REGEX [N]
    for j in glob.glob(folder + "/*.jar"):
        with zipfile.ZipFile(j) as z:
            for n in z.namelist():
                if re.fullmatch(r"assets/[^/]+/lang/en_us\.json", n): names |= {m[1] + ":" + m[2] for m in re.finditer(r'"entity\.([a-z0-9_]+)\.([a-z0-9_]+)"', z.read(n).decode("utf-8", "replace"))}
    print(" ".join([n for n in sorted(names) if re.search(ns, n)][:int((sys.argv[4:] or [3])[0])])); sys.exit()
for j in glob.glob(folder + "/*.jar"):
    with zipfile.ZipFile(j) as z: names |= {n.split("/models/item/")[1][:-5] for n in z.namelist() if n.startswith(f"assets/{ns}/models/item/") and n.endswith(".json") and "/" not in n.split("/models/item/")[1]}
if what == "find": print(" ".join(f"{ns}:{n}" for n in [n for n in sorted(names) if re.search(sys.argv[4], n)][:int((sys.argv[5:] or [3])[0])]))
else:
    parts = [("helmet", "hat", "hood", "head", "mask"), ("chestplate", "chest", "robe", "robes", "tunic", "body"), ("leggings", "legs", "pants"), ("boots", "feet", "shoes")]; sets = []
    for n in sorted(names):
        m = re.fullmatch(r"(.*?)_?(chestplate|chest|robes?|tunic)", n)
        if not m: continue
        got = [next((f"{ns}:{m[1]}_{q}" for q in p if f"{m[1]}_{q}" in names), "air") for p in parts]
        if sum(g != "air" for g in got) >= 3: sets.append(got)
    k = int((sys.argv[4:] or [3])[0]); step = max(1, len(sets) // k)
    for s in sets[::step][:k]: print(*s)
