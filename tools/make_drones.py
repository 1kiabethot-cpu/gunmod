"""Adds the tablet and 4 drones (author's Blockbench models) as items. Run: python tools/make_drones.py"""
import os, json, base64, zlib
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "gunmod")
RD = os.path.join(ROOT, "src", "main", "resources", "data", "gunmod", "recipe")
for sub in ("textures/item", "models/item", "items", "lang"):
    os.makedirs(os.path.join(A, *sub.split("/")), exist_ok=True)
os.makedirs(RD, exist_ok=True)
D = json.loads(zlib.decompress(base64.b64decode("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")))
NAMES = {"tablet": ("Тактичний планшет", "Tactical Tablet"), "drone_sun_octa": ("Дрон P1 Sun Octa", "P1 Sun Octa Drone"),
         "drone_octopus": ("Дрон Octopus-100", "Octopus-100 Drone"), "drone_sting": ("Дрон Sting", "Sting Drone"),
         "drone_merops": ("Дрон Merops", "Merops Drone")}

def snap(a): return max(-45, min(45, round(a/22.5)*22.5))

def rot_dims(f, t, o, ax, a):
    i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[ax]
    pts = []
    for cx in (f[0], t[0]):
        for cy in (f[1], t[1]):
            for cz in (f[2], t[2]):
                p = [cx-o[0], cy-o[1], cz-o[2]]
                u, v = p[i], p[j]
                p[i], p[j] = (-v, u) if a > 0 else (v, -u)
                pts.append([p[k]+o[k] for k in range(3)])
    return [min(p[k] for p in pts) for k in range(3)], [max(p[k] for p in pts) for k in range(3)]

def norm(e):
    fr, to, org = list(e["from"]), list(e["to"]), list(e["origin"])
    r = e["rot"]
    ax = max(range(3), key=lambda k: abs(r[k])) if any(r) else 0
    ang = r[ax] if any(r) else 0
    ang = ((ang + 180) % 360) - 180
    while abs(ang) > 45:
        q = 90 if ang > 0 else -90
        fr, to = rot_dims(fr, to, org, "xyz"[ax], q)
        ang -= q
    return fr, to, org, "xyz"[ax], snap(ang)

# per item: gui / hand display tweaks
DISP = {
  "tablet": {"gui": ([20, 200, 0], 1.0), "fp": ([-15, 180, 0], [0, 3, -4], 1.5), "tp": ([60, 180, 0], [0, 2, 1], 0.8)},
}
for gid, g in D.items():
    els0 = g["els"]; rw, rh = g["uvres"]
    allp = [[], [], []]
    for e in els0:
        fr, to, _, _, _ = norm(e)
        for k in range(3): allp[k] += [fr[k], to[k]]
    ext = max(max(a)-min(a) for a in allp)
    S = min(1.2, 14.0/ext)
    off = [8 - (min(a)+max(a))/2*S for a in allp]
    sc = lambda p: [round(p[k]*S+off[k], 4) for k in range(3)]
    elements = []
    for e in els0:
        fr, to, org, ax, ang = norm(e)
        el = {"from": sc(fr), "to": sc(to), "faces": {}}
        for n, uv in e["faces"].items():
            el["faces"][n] = {"uv": [round(uv[0]*16/rw, 3), round(uv[1]*16/rh, 3), round(uv[2]*16/rw, 3), round(uv[3]*16/rh, 3)], "texture": "#0"}
        if ang: el["rotation"] = {"angle": ang, "axis": ax, "origin": sc(org)}
        elements.append(el)
    allv = [v for e in elements for v in e["from"] + e["to"]]
    assert min(allv) > -16 and max(allv) < 32, gid
    if gid == "tablet":
        disp = {"gui": {"rotation": [15, 200, 0], "translation": [0, 0, 0], "scale": [1.05, 1.05, 1.05]},
                "firstperson_righthand": {"rotation": [-20, 160, 0], "translation": [-1, 3, 3], "scale": [1.1, 1.1, 1.1]},
                "firstperson_lefthand": {"rotation": [-20, 160, 0], "translation": [-1, 3, 3], "scale": [1.1, 1.1, 1.1]},
                "thirdperson_righthand": {"rotation": [75, 180, 0], "translation": [0, 3, 2], "scale": [0.7, 0.7, 0.7]},
                "thirdperson_lefthand": {"rotation": [75, 180, 0], "translation": [0, 3, 2], "scale": [0.7, 0.7, 0.7]},
                "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.6, 0.6, 0.6]},
                "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]}}
    else:
        disp = {"gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.95, 0.95, 0.95]},
                "firstperson_righthand": {"rotation": [10, 200, 0], "translation": [0, 3, 2], "scale": [0.6, 0.6, 0.6]},
                "firstperson_lefthand": {"rotation": [10, 200, 0], "translation": [0, 3, 2], "scale": [0.6, 0.6, 0.6]},
                "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.45, 0.45, 0.45]},
                "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.45, 0.45, 0.45]},
                "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
                "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]}}
    tex = {"0": "gunmod:item/" + gid, "particle": "gunmod:item/" + gid}
    json.dump({"textures": tex, "elements": elements, "display": disp}, open(os.path.join(A, "models", "item", gid + ".json"), "w"))
    open(os.path.join(A, "textures", "item", gid + ".png"), "wb").write(base64.b64decode(g["png"]))
    json.dump({"model": {"type": "minecraft:model", "model": "gunmod:item/" + gid}}, open(os.path.join(A, "items", gid + ".json"), "w"))
json.dump({"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": ["III", "IGI", "IRI"],
           "key": {"I": "minecraft:iron_ingot", "G": "minecraft:glass_pane", "R": "minecraft:redstone"},
           "result": {"id": "gunmod:tablet", "count": 1}}, open(os.path.join(RD, "tablet.json"), "w"))
for i, fn in enumerate(("uk_ua.json", "en_us.json")):
    p = os.path.join(A, "lang", fn)
    L = json.load(open(p, encoding="utf-8")) if os.path.exists(p) else {}
    for gid, n in NAMES.items(): L["item.gunmod." + gid] = n[i]
    L["key.gunmod.drone_exit"] = ["Відключити дрон", "Disconnect drone"][i]
    json.dump(L, open(p, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print("ok", len(D), "items")
