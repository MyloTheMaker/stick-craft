#!/usr/bin/env python3
"""Downloads the newest files for these Modrinth projects, and what they need: mods.py FOLDER project [project ...]"""
import json, os, sys, urllib.error, urllib.parse, urllib.request
API = "https://api.modrinth.com/v2"; HEAD = {"User-Agent": "MyloTheMaker/stick-craft compatibility check"}
def get(u):
    import io, time, zipfile
    for i in range(4): # a jar that only came halfway is asked for again
        try:
            d = urllib.request.urlopen(urllib.request.Request(u, headers=HEAD), timeout=60).read()
            if not u.endswith(".jar") or zipfile.is_zipfile(io.BytesIO(d)): return d
        except OSError:
            if i == 3: raise
        time.sleep(3 + i * 4)
    raise SystemExit("broken download: " + u)
folder, todo, done = sys.argv[1], list(sys.argv[2:]), set(); os.makedirs(folder, exist_ok=True)
while todo:
    want = todo.pop(0); want, _, old = want.partition("="); shader = want.startswith("shader:"); want = want.removeprefix("shader:")
    try:
        try: slug = json.loads(get(f"{API}/project/{want}"))["slug"]
        except urllib.error.HTTPError: # not its name there: whatever a search finds first
            hits = json.loads(get(f"{API}/search?" + urllib.parse.urlencode({"query": want, "facets": '[["project_type:mod"],["versions:1.21.1"],["categories:neoforge"]]'})))["hits"]
            print("no", want, "but", [h["slug"] for h in hits[:6]]); continue
        if slug in done: continue
        done.add(slug)
        q = urllib.parse.urlencode({"loaders": '["iris"]' if shader else '["neoforge"]', "game_versions": '["1.21.1"]'})
        vs = json.loads(get(f"{API}/project/{slug}/version?{q}"))
        if not vs: print("none for 1.21.1:", slug); continue
        if old: vs = [v for v in vs if v["version_number"].startswith(old)] or vs
        v = next((v for v in vs if v["version_type"] == "release"), vs[0])
        f = next((f for f in v["files"] if f["primary"]), v["files"][0])
        open(os.path.join(folder, os.path.basename(f["filename"])), "wb").write(get(f["url"]))
        need = [d["project_id"] for d in v["dependencies"] if d["dependency_type"] == "required" and d["project_id"]]
        print(slug, v["version_number"], f["filename"], "needs", need, flush=True); todo += need
    except Exception as e: print("couldn't get", want, e)
