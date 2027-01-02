#!/usr/bin/env python3
"""Packs it all: make_pack.py pack.json stickcraft.jar VERSION OUT.zip [more.jar ...]. Inside: a .mrpack for launchers, and a folder with a double-click installer. Other people's mods aren't in it, only where they officially are."""
import hashlib, io, json, os, sys, zipfile
here = os.path.dirname(os.path.abspath(__file__)); files = json.load(open(sys.argv[1])); jar, version, out = sys.argv[2:5]
ours = open(jar, "rb").read(); name = os.path.basename(jar); neo = next(l.split("=")[1].strip() for l in open(os.path.join(here, "../../gradle.properties")) if l.startswith("neo_version"))
index = {"formatVersion": 1, "game": "minecraft", "versionId": version, "name": "StickCraft Giant Pack", "summary": "Play Minecraft as a stick figure, from the side, with a lot of mods", "dependencies": {"minecraft": "1.21.1", "neoforge": neo},
  "files": [{"path": "mods/" + f["file"], "hashes": {"sha1": f["sha1"], "sha512": f["sha512"]}, "env": {"client": "required", "server": "unsupported" if f["server"] == "unsupported" else "required"}, "downloads": [f["url"]], "fileSize": f["size"]} for f in files]}
own = {}
for d, _, n in os.walk(os.path.join(here, "overrides")):
    for x in n: p = os.path.join(d, x); own[os.path.relpath(p, os.path.join(here, "overrides")).replace(os.sep, "/")] = open(p, "rb").read()
own["mods/" + name] = ours
for j in sys.argv[5:]: own["mods/" + os.path.basename(j)] = open(j, "rb").read() # more of our own mods
b = io.BytesIO()
with zipfile.ZipFile(b, "w", zipfile.ZIP_DEFLATED) as z:
    z.writestr("modrinth.index.json", json.dumps(index, indent=1))
    for k, v in own.items(): z.writestr("overrides/" + k, v)
groups = {}
for f in files: groups.setdefault(f["group"], []).append(f["title"].strip())
order = [l.split(":")[0] for l in open(os.path.join(here, "mods.txt")) if ":" in l and not l.startswith("#")] + ["Needed by others"]
listing = "\n\n".join(f"{g} ({len(groups[g])})\n  " + "\n  ".join(sorted(groups[g], key=str.lower)) for g in order if g in groups)
text = lambda n: open(os.path.join(here, "files", n), encoding="utf-8").read().replace("{COUNT}", str(len(files) + 1 + len(sys.argv[5:]))).replace("{NEO}", neo).replace("{MB}", str(sum(f["size"] for f in files) // 1000000)).replace("{VERSION}", version).replace("\r\n", "\n").replace("\n", "\r\n")
root = "StickCraft Giant Pack/"
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    z.writestr(root + "READ ME FIRST.txt", text("READ ME FIRST.txt")); z.writestr(root + "StickCraft Giant Pack.mrpack", b.getvalue())
    z.writestr(root + "All mods.txt", listing.replace("\n", "\r\n"))
    z.writestr(root + "Without a modpack launcher/Download the mods.bat", text("Download the mods.bat")); z.writestr(root + "Without a modpack launcher/download.ps1", text("download.ps1"))
    z.writestr(root + "Without a modpack launcher/list.json", json.dumps([{k: f[k] for k in ("file", "url", "size", "sha512")} for f in files]))
    for k, v in own.items(): z.writestr(root + "Without a modpack launcher/game folder/" + k, v)
print(len(files) + 1 + len(sys.argv[5:]), "mods", os.path.getsize(out) // 1024, "KB")
