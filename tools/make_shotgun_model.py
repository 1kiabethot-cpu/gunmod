"""Builds the 3D shotgun from the author's Blockbench model (shotgun_1to1) + shoot animation frames.
Run: python tools/make_shotgun_model.py   (called by the GitHub build)"""
import os, json, base64, zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "gunmod")
for sub in ("textures/item", "models/item", "items"):
    os.makedirs(os.path.join(A, *sub.split("/")), exist_ok=True)

ICON_B64 = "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"
BLOB = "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"
D = json.loads(zlib.decompress(base64.b64decode(BLOB)))

open(os.path.join(A, "textures", "item", "shotgun3d.png"), "wb").write(base64.b64decode(D["png"]))
open(os.path.join(A, "textures", "item", "shotgun_icon.png"), "wb").write(base64.b64decode(ICON_B64))
json.dump({"parent": "minecraft:item/handheld", "textures": {"layer0": "gunmod:item/shotgun_icon"}},
          open(os.path.join(A, "models", "item", "shotgun_icon.json"), "w"), indent=1)
akp = os.path.join(A, "items", "ak.json")
_t = open(akp).read().replace("7291938", "9325112").replace("4869980", "5661294")
if _t.strip(): open(akp, "w").write(_t)

S = 0.4                       # Blockbench model is 74 units long -> scale to fit a block
OX, OY, OZ = 8.0, 4.3, 11.0
def sc(p, dz=0.0): return [round(p[0]*S+OX, 4), round(p[1]*S+OY, 4), round(p[2]*S+OZ+dz, 4)]
def snap(a):                  # Java 1.21.4 only allows 0, +-22.5, +-45
    return max(-45, min(45, round(a/22.5)*22.5))

def elements(pump_dz=0.0, shell_off=(0, 0, 0)):
    out = []
    for e in D["elements"]:
        g = D["elgroup"][e["name"]]
        dz = pump_dz if g == "pump" else 0.0
        f, t = list(e["from"]), list(e["to"])
        if g == "shotgun_shell":
            f = [f[i]+shell_off[i] for i in range(3)]
            t = [t[i]+shell_off[i] for i in range(3)]
        el = {"name": e["name"], "from": sc(f, dz), "to": sc(t, dz), "faces": {}}
        for face, fd in e["faces"].items():
            u1, v1, u2, v2 = fd["uv"]
            el["faces"][face] = {"uv": [u1/8, v1/8, u2/8, v2/8], "texture": "#0"}
        r = e.get("rotation")
        if r and any(r):
            ax = "x" if r[0] else ("y" if r[1] else "z")
            el["rotation"] = {"angle": snap(r["xyz".index(ax)]), "axis": ax, "origin": sc(e["origin"], dz)}
        out.append(el)
    return out

BASE = {
    # first person: muzzle near screen centre, barrel running down-right (tuned against the author's reference screenshot)
    "firstperson_righthand": {"rotation": [-3.55, 3.43, 0], "translation": [-6.8, 6.2, 1.58], "scale": [0.7, 0.7, 0.7]},
    "firstperson_lefthand":  {"rotation": [-3.55, 3.43, 0], "translation": [-6.8, 6.2, 1.58], "scale": [0.7, 0.7, 0.7]},
    # third person: barrel pointing forward from the hand (the game mirrors the left hand itself)
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 1, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_lefthand":  {"rotation": [0, 90, 0], "translation": [0, 1, 0], "scale": [0.5, 0.5, 0.5]},
    "gui": {"rotation": [0, -90, 0], "translation": [0, 0, 0], "scale": [0.7, 0.7, 0.7]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, -90, 0], "translation": [0, 0, 0], "scale": [0.7, 0.7, 0.7]},
}
def disp(pos=(0, 0, 0), rot=(0, 0, 0)):
    d = json.loads(json.dumps(BASE))
    for key in ("firstperson_righthand", "firstperson_lefthand", "thirdperson_righthand", "thirdperson_lefthand"):
        d[key]["rotation"] = [d[key]["rotation"][i] + rot[i] for i in range(3)]
        d[key]["translation"] = [d[key]["translation"][i] + pos[i]*S for i in range(3)]
    return d

def interp(kfs, t):
    if t <= kfs[0][0]: return kfs[0][1]
    for (t0, v0), (t1, v1) in zip(kfs, kfs[1:]):
        if t <= t1:
            k = (t - t0)/(t1 - t0)
            return [v0[i] + (v1[i]-v0[i])*k for i in range(3)]
    return kfs[-1][1]
AN = D["shoot"]; L = D["shoot_len"]
def pose(t):
    root_p = interp(AN["gun_root"]["position"], t); root_r = interp(AN["gun_root"]["rotation"], t)
    pump = interp(AN["pump"]["position"], t)
    shell = interp(AN["shotgun_shell"]["position"], t)
    return elements(pump_dz=pump[2], shell_off=shell), disp(root_p, root_r)

def save(name, els, dsp):
    json.dump({"textures": {"0": "gunmod:item/shotgun3d", "particle": "gunmod:item/shotgun3d"},
               "elements": els, "display": dsp}, open(os.path.join(A, "models", "item", name + ".json"), "w"), indent=1)

N = 12
frames = []
for i in range(N):
    els, dsp = pose((i + 0.5) * L / N)
    name = "shotgun3d_" + str(i)
    save(name, els, dsp); frames.append(name)
save("shotgun3d", elements(), disp())

mdl = lambda n: {"type": "minecraft:model", "model": "gunmod:item/" + n}
entries = [{"threshold": max(1.0 - (i + 1) / N, 0.02), "model": mdl(n)} for i, n in enumerate(frames)]
entries.sort(key=lambda e: e["threshold"])
item = {"model": {"type": "minecraft:select", "property": "minecraft:display_context",
  "cases": [{"when": ["gui", "fixed", "ground"], "model": mdl("shotgun_icon")}],
  "fallback": {"type": "minecraft:range_dispatch", "property": "minecraft:cooldown", "scale": 1.0,
               "fallback": mdl("shotgun3d"), "entries": entries}}}
json.dump(item, open(os.path.join(A, "items", "shotgun.json"), "w"), indent=1)
print("ok", len(frames), "frames")
