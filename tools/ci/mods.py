#!/usr/bin/env python3
"""Downloads the newest files for these Modrinth projects, and what they need: mods.py FOLDER project [project ...]"""
import json, os, sys, urllib.parse, urllib.request
API = "https://api.modrinth.com/v2"; HEAD = {"User-Agent": "MyloTheMaker/stick-craft compatibility check"}
def get(u): return urllib.request.urlopen(urllib.request.Request(u, headers=HEAD), timeout=60).read()
folder, todo, done = sys.argv[1], list(sys.argv[2:]), set(); os.makedirs(folder, exist_ok=True)
while todo:
    want = todo.pop(0)
    try:
        slug = json.loads(get(f"{API}/project/{want}"))["slug"]
        if slug in done: continue
        done.add(slug)
        q = urllib.parse.urlencode({"loaders": '["neoforge"]', "game_versions": '["1.21.1"]'})
        vs = json.loads(get(f"{API}/project/{slug}/version?{q}"))
        if not vs: print("none for 1.21.1:", slug); continue
        v = next((v for v in vs if v["version_type"] == "release"), vs[0])
        f = next((f for f in v["files"] if f["primary"]), v["files"][0])
        open(os.path.join(folder, os.path.basename(f["filename"])), "wb").write(get(f["url"]))
        need = [d["project_id"] for d in v["dependencies"] if d["dependency_type"] == "required" and d["project_id"]]
        print(slug, v["version_number"], f["filename"], "needs", need, flush=True); todo += need
    except Exception as e: print("couldn't get", want, e)
