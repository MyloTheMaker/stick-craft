#!/usr/bin/env python3
"""Which of these are there for NeoForge 1.21.1? And the most downloaded ones."""
import json, sys, urllib.parse, urllib.request
API = "https://api.modrinth.com/v2"; HEAD = {"User-Agent": "MyloTheMaker/stick-craft compatibility check"}
def get(u): return json.loads(urllib.request.urlopen(urllib.request.Request(API + u, headers=HEAD), timeout=60).read())
F = '[["project_type:mod"],["versions:1.21.1"],["categories:neoforge"]%s]'
for cat in ["", "equipment", "mobs", "adventure", "transportation", "decoration", "magic", "technology", "utility"]:
    for off in (0, 100) if not cat else (0,):
        q = urllib.parse.urlencode({"index": "downloads", "limit": 100 if not cat else 45, "offset": off, "facets": F % (f',["categories:{cat}"]' if cat else "")})
        print(cat or "all", off, " ".join(h["slug"] for h in get("/search?" + q)["hits"]))
for w in sys.argv[1:]:
    q = urllib.parse.urlencode({"query": w, "limit": 5, "facets": F % ""}); print(w, "->", [h["slug"] for h in get("/search?" + q)["hits"]])
