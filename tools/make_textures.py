"""Generates item textures for gunmod. Run: python tools/make_textures.py"""
import os, json, random
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "gunmod")
OUT = os.path.join(ASSETS, "textures", "item")
os.makedirs(OUT, exist_ok=True)
def save(im, name): im.save(os.path.join(OUT, name + ".png"))

# ------------------------------------------------------------------ helpers
SS = 4  # supersampling for smooth shapes
def shade(v, k): return (min(255, int(v*k)),)*3 + (255,)

class Canvas:
    """Draw in 'grid' units, supersampled."""
    def __init__(self, size):
        self.size = size
        self.im = Image.new("RGBA", (size*SS, size*SS), (0,0,0,0))
        self.d = ImageDraw.Draw(self.im)
    def poly(self, pts, v=255, outline=True):
        P = [(x*SS, y*SS) for x, y in pts]
        self.d.polygon(P, fill=shade(v, 1.0))
        if outline:
            self.d.line(P + [P[0]], fill=shade(v, 0.62), width=max(1, SS//2))
    def column_shape(self, x0, x1, top0, top1, bot0, bot1, v=255):
        """Horizontal part with sloped top/bottom, 3 shading bands."""
        for px in range(int(x0*SS), int(x1*SS)):
            t = (px/SS - x0) / (x1 - x0)
            top = (top0 + (top1-top0)*t) * SS
            bot = (bot0 + (bot1-bot0)*t) * SS
            h = bot - top
            self.d.line([(px, top), (px, top + h*0.3)], fill=shade(v, 1.0))
            self.d.line([(px, top + h*0.3), (px, top + h*0.75)], fill=shade(v, 0.85))
            self.d.line([(px, top + h*0.75), (px, bot)], fill=shade(v, 0.68))
            self.d.point([(px, top)], fill=shade(v, 0.55))
            self.d.point([(px, bot)], fill=shade(v, 0.55))
    def rect(self, x0, y0, x1, y1, v=255):
        self.column_shape(x0, x1, y0, y0, y1, y1, v)
    def finish(self):
        return self.im

def downsample(im, size):
    sm = im.resize((size, size), Image.LANCZOS)
    px = sm.load()
    for x in range(size):
        for y in range(size):
            r, g, b, a = px[x, y]
            px[x, y] = (r, g, b, 255) if a > 110 else (0, 0, 0, 0)
    return sm

# ------------------------------------------------------------------ AK (48x48, two tinted gray layers)
N = 48
def draw_ak():
    wood, metal = Canvas(N), Canvas(N)
    # wood
    wood.column_shape(3, 16, 21, 21, 26, 31)              # stock (slopes down at butt)
    wood.poly([(21,27),(25.5,27),(24.5,36),(19.5,35)])      # pistol grip
    wood.column_shape(30, 39.5, 21, 21, 27, 27)           # lower handguard
    for gx in (32, 34.5, 37):                              # grip grooves
        wood.d.line([(gx*SS, 22*SS), (gx*SS, 26.5*SS)], fill=shade(255, 0.6), width=2)
    wood.column_shape(31, 38, 19.6, 19.6, 21, 21, 235)     # upper handguard
    # metal
    metal.column_shape(2, 3.4, 21, 21, 26, 31, 200)        # buttplate
    metal.column_shape(16, 30, 20, 20, 27, 27)             # receiver
    metal.column_shape(17, 29, 18.6, 18.6, 20, 20, 235)    # dust-cover ridge
    metal.rect(27, 17.2, 29.4, 18.8, 220)                  # rear sight
    metal.poly([(30,27),(34.5,27),(36.5,33),(40,37.5),(35,38.5),(31,33)], 215)  # magazine
    metal.d.line([(32.5*SS, 28*SS), (37*SS, 37*SS)], fill=shade(255, 0.6), width=2)
    metal.poly([(24,27),(30,27),(29.5,30),(25,30)], 190)   # trigger guard
    metal.rect(29.5, 17.4, 40, 19.4, 225)                  # gas tube
    metal.rect(39.5, 21.6, 46, 24, 235)                    # barrel
    metal.rect(40.6, 16.6, 42.4, 24, 215)                  # gas block + front sight
    metal.rect(44, 20.6, 46, 25, 200)                      # muzzle device
    # detail: heat-shield vents, receiver rivets/panel line, stock grain, magazine ribs
    for vx in (31.5, 33.2, 34.9, 36.6, 38.3):
        metal.d.rectangle([vx*SS, 17.8*SS, (vx+0.7)*SS, 18.5*SS], fill=shade(255, 0.35))
    for rx in (18.5, 21.5, 26):
        metal.d.ellipse([rx*SS, 22*SS, (rx+0.8)*SS, 22.8*SS], fill=shade(255, 0.45))
    metal.d.line([(16*SS, 24.2*SS), (30*SS, 24.2*SS)], fill=shade(255, 0.5), width=2)
    metal.rect(22, 20.4, 24.4, 21.4, 170)                  # ejection port
    for gy in (22.5, 24, 25.5, 27):
        wood.d.line([(4*SS, gy*SS), (15*SS, (gy+1.5)*SS)], fill=shade(255, 0.78), width=1)
    for my in (30.5, 32, 33.5, 35):
        metal.d.line([((my-3.2)*SS, (my-0.3)*SS), ((my-1)*SS, (my+0.4)*SS)], fill=shade(255, 0.5), width=2)
    return wood.finish(), metal.finish()

def rotate_pair(a, b):
    big = N*SS
    ra = a.rotate(45, resample=Image.BICUBIC, center=(big/2, big/2))
    rb = b.rotate(45, resample=Image.BICUBIC, center=(big/2, big/2))
    ra, rb = downsample(ra, N), downsample(rb, N)
    box = Image.alpha_composite(ra, rb).getbbox()
    dx = N//2 - (box[0]+box[2])//2; dy = N//2 - (box[1]+box[3])//2
    out = []
    for im in (ra, rb):
        n = Image.new("RGBA", (N, N), (0,0,0,0)); n.paste(im, (dx, dy)); out.append(n)
    return out

w, m = draw_ak()
w, m = rotate_pair(w, m)
save(w, "ak_wood"); save(m, "ak_metal")

# ------------------------------------------------------------------ Magazine (32x32)
c = Canvas(32)
c.poly([(11,3),(19,3),(20.5,13),(25.5,25),(26.5,29),(19,29.5),(13.5,17)], 200)
c.d.line([(15.2*SS,5*SS),(16*SS,14*SS),(20.5*SS,26*SS)], fill=shade(255,0.55), width=3)
for y in (8, 12, 16, 20):
    c.d.line([(13*SS+ (y-8)*0.2*SS, y*SS), (19.5*SS+(y-8)*0.55*SS, y*SS)], fill=shade(255,0.6), width=2)
c.d.rectangle([11*SS, 3*SS, 19*SS, 5*SS], fill=shade(255,0.5))
mag = downsample(c.finish(), 32)
px = mag.load()
for x in range(32):          # tint to gunmetal
    for y in range(32):
        r, g, b, a = px[x, y]
        if a: px[x, y] = (int(r*0.40), int(g*0.43), int(b*0.48), 255)
save(mag, "magazine")

# ------------------------------------------------------------------ Shotgun shells (16x16)
def shell(body, dark, light):
    s = Image.new("RGBA", (16,16), (0,0,0,0)); P = s.putpixel
    def rect(x0,y0,x1,y1,c):
        for x in range(x0,x1+1):
            for y in range(y0,y1+1): P((x,y),c)
    rect(6,3,9,11,body); rect(6,3,9,4,dark); rect(6,10,9,13,(214,170,70,255)); rect(6,13,9,13,(160,120,40,255))
    for y in range(5,10): P((6,y),light); P((9,y),dark)
    rect(7,1,8,2,body); P((7,1),light)
    return s
save(shell((200,40,40,255),(130,20,20,255),(240,100,100,255)), "shell_red")
save(shell((60,170,60,255),(30,110,30,255),(120,220,120,255)), "shell_green")
f = shell((240,130,20,255),(170,70,10,255),(255,200,80,255))
for p in [(3,6),(4,5),(3,4),(12,6),(11,5),(12,4),(7,0),(8,0)]: f.putpixel(p,(255,220,60,255))
for p in [(4,6),(11,6)]: f.putpixel(p,(255,100,20,255))
save(f, "shell_fire")

# ------------------------------------------------------------------ Shotgun atlas painted per model face (128x128)
T = 128; K = T/16.0
random.seed(7)
atlas = Image.new("RGBA", (T, T), (0,0,0,0)); ap = atlas.load()
METAL = (108,119,134); WOOD = (192,112,76)
WOOD_ELEMENTS = {1, 6, 8, 9}   # forend + stock parts
model = json.load(open(os.path.join(ASSETS, "models", "item", "shotgun.json")))
LIGHT = {"up":1.18, "north":1.0, "south":0.92, "east":0.98, "west":0.86, "down":0.7}
for i, el in enumerate(model["elements"]):
    base = WOOD if i in WOOD_ELEMENTS else METAL
    for face, fd in el["faces"].items():
        u1, v1, u2, v2 = fd["uv"]
        x0, x1 = sorted((u1*K, u2*K)); y0, y1 = sorted((v1*K, v2*K))
        xa, xb = int(round(x0)), max(int(round(x1)), int(round(x0))+1)
        ya, yb = int(round(y0)), max(int(round(y1)), int(round(y0))+1)
        k = LIGHT.get(face, 1.0)
        for x in range(xa, min(xb, T)):
            for y in range(ya, min(yb, T)):
                n = 1 + random.uniform(-0.05, 0.05)
                edge = 0.82 if (x in (xa, xb-1) or y in (ya, yb-1)) and (xb-xa > 3 and yb-ya > 3) else 1.0
                if i in WOOD_ELEMENTS and (x // 3) % 2 == 0 and i == 1: edge *= 0.85   # forend ribs
                ap[x, y] = tuple(min(255, int(c*k*n*edge)) for c in base) + (255,)
                if i not in WOOD_ELEMENTS and (x*7 + y*13) % 29 == 0 and xb-xa > 2: # rivets/vents
                    ap[x, y] = tuple(int(c*k*0.55) for c in base) + (255,)
                if i in WOOD_ELEMENTS and (y % 5 == 0) and xb-xa > 3:             # wood grain
                    ap[x, y] = tuple(int(c*k*0.82) for c in base) + (255,)
save(atlas, "shotgun")

# make the 3D shotgun model bright in inventory
mp = os.path.join(ASSETS, "models", "item", "shotgun.json")
if model.get("gui_light") != "front":
    model["gui_light"] = "front"
    json.dump(model, open(mp, "w"), indent=1)
print("textures written to", OUT)
