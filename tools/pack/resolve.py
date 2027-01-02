#!/usr/bin/env python3
"""Turns mods.txt into pack.json (exact files, where they come from, checksums) and downloads them: resolve.py mods.txt pack.json FOLDER"""
import concurrent.futures as cf, hashlib, json, os, sys, time, urllib.error, urllib.parse, urllib.request
API = "https://api.modrinth.com/v2"; HEAD = {"User-Agent": "MyloTheMaker/stick-craft modpack"}
def get(u):
    for t in range(5):
        try: return urllib.request.urlopen(urllib.request.Request(u, headers=HEAD), timeout=120).read()
        except urllib.error.HTTPError as e:
            if e.code == 404: raise
            time.sleep(5 * (t + 1))
        except OSError: time.sleep(3 * (t + 1))
    raise OSError("no answer: " + u)
groups, todo, pin = {}, [], {}
for l in open(sys.argv[1]):
    if l.startswith("#") or ":" not in l: continue
    g, _, n = l.partition(":")
    for m in n.split(): m, _, v = m.partition("="); groups[m] = g.strip(); pin[m] = v; todo.append(m)
done, files = set(), []
while todo:
    want = todo.pop(0)
    try: p = json.loads(get(f"{API}/project/{want}"))
    except urllib.error.HTTPError: print("NOT THERE", want); continue
    if p["id"] in done: continue
    done.add(p["id"]); q = urllib.parse.urlencode({"loaders": '["neoforge"]', "game_versions": '["1.21.1"]'})
    vs = json.loads(get(f"{API}/project/{p['id']}/version?{q}"))
    if not vs: print("NONE FOR 1.21.1", p["slug"]); continue
    old = pin.get(want); vs = [v for v in vs if old and v["version_number"].startswith(old)] or vs
    v = next((v for v in vs if v["version_type"] == "release"), vs[0]); f = next((f for f in v["files"] if f["primary"]), v["files"][0])
    files.append({"slug": p["slug"], "title": p["title"], "group": groups.get(want, "Needed by others"), "version": v["version_number"], "file": f["filename"], "url": f["url"], "size": f["size"], "sha1": f["hashes"]["sha1"], "sha512": f["hashes"]["sha512"], "server": p["server_side"], "license": (p.get("license") or {}).get("id")})
    todo += [d["project_id"] for d in v["dependencies"] if d["dependency_type"] == "required" and d["project_id"]]
files.sort(key=lambda f: f["slug"]); json.dump(files, open(sys.argv[2], "w"), indent=1)
os.makedirs(sys.argv[3], exist_ok=True)
def load(f):
    b = get(f["url"]); assert hashlib.sha512(b).hexdigest() == f["sha512"], f["file"]; open(os.path.join(sys.argv[3], f["file"]), "wb").write(b)
with cf.ThreadPoolExecutor(8) as x: list(x.map(load, files))
print(len(files), "mods,", sum(f["size"] for f in files) // 1048576, "MB")
