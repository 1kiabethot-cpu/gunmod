"""Builds the 3D shotgun (cube model + palette texture + fire-animation frames). Run: python tools/make_shotgun_model.py"""
import os, json
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "gunmod")
import base64
ICON_B64 = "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"
os.makedirs(os.path.join(A, "textures", "item"), exist_ok=True)
os.makedirs(os.path.join(A, "models", "item"), exist_ok=True)
open(os.path.join(A, "textures", "item", "shotgun_icon.png"), "wb").write(base64.b64decode(ICON_B64))
json.dump({"parent": "minecraft:item/handheld", "textures": {"layer0": "gunmod:item/shotgun_icon"}},
          open(os.path.join(A, "models", "item", "shotgun_icon.json"), "w"), indent=1)
akp = os.path.join(A, "items", "ak.json")
ak = open(akp).read().replace("7291938", "9325112").replace("4869980", "5661294")
open(akp, "w").write(ak)

PAL = {
 "wood":(138,70,66),"wood_hi":(178,114,102),"wood_dk":(100,48,50),
 "metal":(74,92,104),"metal_hi":(112,136,148),"metal_dk":(42,50,60),"black":(20,22,28),
 "rust":(198,130,110),"rust_dk":(126,58,56),
 "red":(192,46,40),"brass":(232,172,50),
 "flash_y":(255,222,80),"flash_o":(255,140,30),"flash_w":(255,248,210),
}
NAMES = list(PAL)
tex = Image.new("RGBA", (16,16), (0,0,0,0))
for i, n in enumerate(NAMES):
    x, y = (i % 8)*2, (i // 8)*2
    for dx in range(2):
        for dy in range(2): tex.putpixel((x+dx, y+dy), PAL[n]+(255,))
tex.save(os.path.join(A, "textures", "item", "shotgun3d.png"))
def cell(n):
    i = NAMES.index(n); x, y = (i % 8)*2, (i // 8)*2
    return [x+0.5, y+0.5, x+1.5, y+1.5]

def cube(f, t, c, top=None, rot=None):
    faces = {}
    for face in ("north","south","east","west","up","down"):
        cn = top if (face == "up" and top) else c
        faces[face] = {"uv": cell(cn), "texture": "#0"}
    e = {"from": f, "to": t, "faces": faces}
    if rot: e["rotation"] = rot
    return e

X0, X1 = 7.2, 8.8     # body width 1.6
def body(forend_dz=0.0, flash=False, shell=False):
    E = []
    # stock (muzzle is -z, butt +z)
    E.append(cube([X0,6.0,16.5],[X1,9.6,19.0],"wood","wood_hi"))        # butt
    E.append(cube([X0,6.6,13.0],[X1,9.4,16.5],"wood","wood_hi"))        # stock body
    E.append(cube([X0+0.1,8.4,11.0],[X1-0.1,9.4,13.0],"wood","wood_hi")) # wrist / grip
    E.append(cube([X0,5.6,18.4],[X1,6.0,19.0],"metal_dk"))                # buttplate
    # receiver
    E.append(cube([7.3,8.0,6.0],[8.7,10.4,11.6],"metal","metal_hi"))
    E.append(cube([7.5,10.4,6.0],[8.5,10.8,11.6],"metal_hi"))             # top rail
    E.append(cube([8.7,9.0,7.0],[8.75,10.2,9.4],"black"))                 # ejection port
    E.append(cube([7.3,7.4,9.4],[8.7,8.0,11.6],"metal_dk"))               # lower receiver
    E.append(cube([7.85,6.4,10.2],[8.15,7.4,11.0],"metal_dk"))            # trigger
    E.append(cube([7.9,6.2,8.4],[8.1,7.4,8.6],"metal_dk"))                # guard front
    E.append(cube([7.9,6.2,8.4],[8.1,6.4,11.4],"metal_dk"))               # guard bottom
    # barrel + vent rib
    E.append(cube([7.45,9.0,-3.0],[8.55,10.2,6.0],"metal","metal_hi"))
    z = -2.6
    while z < 5.4:
        E.append(cube([7.6,10.2,z],[8.4,10.55,z+0.6],"metal_hi"))
        z += 1.3
    E.append(cube([7.2,8.6,-3.4],[8.8,10.5,-1.4],"metal_hi"))              # muzzle block
    E.append(cube([7.6,9.2,-3.45],[8.4,9.9,-3.4],"black"))                 # bore
    E.append(cube([7.8,10.5,-3.0],[8.2,10.9,-2.6],"metal_hi"))             # front sight
    # magazine tube
    E.append(cube([7.6,8.1,-2.0],[8.4,9.0,6.0],"metal_dk"))
    # forend (pump) - slides back during animation
    d = forend_dz
    E.append(cube([7.15,7.5,0.5+d],[8.85,9.0,5.5+d],"rust","rust"))
    for k in range(5):
        E.append(cube([7.1,7.6,0.9+d+k*0.9],[8.9,8.9,1.2+d+k*0.9],"rust_dk"))
    # loaded shell sticking out of the port (idle: tiny red tip)
    if shell:
        E.append(cube([8.2,10.8,9.6],[8.8,11.6,11.0],"red"))
        E.append(cube([8.2,10.8,10.6],[8.8,11.2,11.0],"brass"))
    if flash:
        E.append(cube([7.5,8.4,-7.0],[8.5,10.4,-3.5],"flash_o"))
        E.append(cube([7.9,8.8,-9.0],[8.1,10.0,-3.5],"flash_y"))
        E.append(cube([7.0,9.0,-6.0],[9.0,9.8,-3.5],"flash_y"))
        E.append(cube([7.75,9.1,-5.0],[8.25,9.7,-3.5],"flash_w"))
    return E

BASE = json.load(open(os.path.join(A, "models", "item", "shotgun.json")))["display"]
def disp(kick=0.0, back=0.0, lift=0.0):
    d = json.loads(json.dumps(BASE))
    for key in ("firstperson_righthand","firstperson_lefthand","thirdperson_righthand","thirdperson_lefthand"):
        d[key]["rotation"][0] += kick
        d[key]["translation"][2] += back
        d[key]["translation"][1] += lift
    return d

FRAMES = {   # name: (elements, display)
 "shotgun3d":    (body(), disp()),
 "shotgun3d_f1": (body(flash=True), disp(kick=16, back=2.5, lift=0.8)),
 "shotgun3d_f2": (body(shell=True), disp(kick=10, back=1.6, lift=0.4)),
 "shotgun3d_f3": (body(forend_dz=2.4), disp(kick=4, back=0.6)),
 "shotgun3d_f4": (body(forend_dz=1.0), disp(kick=1, back=0.2)),
}
for name, (els, dsp) in FRAMES.items():
    m = {"textures": {"0": "gunmod:item/shotgun3d", "particle": "gunmod:item/shotgun3d"}, "elements": els, "display": dsp}
    json.dump(m, open(os.path.join(A, "models", "item", name + ".json"), "w"), indent=1)

mdl = lambda n: {"type": "minecraft:model", "model": "gunmod:item/" + n}
item = {"model": {"type": "minecraft:select", "property": "minecraft:display_context",
  "cases": [{"when": ["gui","fixed","ground"], "model": mdl("shotgun_icon")}],
  "fallback": {"type": "minecraft:range_dispatch", "property": "minecraft:cooldown", "scale": 1.0,
    "fallback": mdl("shotgun3d"),
    "entries": [{"threshold": 0.05, "model": mdl("shotgun3d_f4")},
                {"threshold": 0.30, "model": mdl("shotgun3d_f3")},
                {"threshold": 0.50, "model": mdl("shotgun3d_f2")},
                {"threshold": 0.75, "model": mdl("shotgun3d_f1")}]}}}
json.dump(item, open(os.path.join(A, "items", "shotgun.json"), "w"), indent=1)
print("ok", len(FRAMES), "frames")
