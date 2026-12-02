import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "gunmod", "textures", "item")
os.makedirs(OUT, exist_ok=True)

def img(): return Image.new("RGBA", (16, 16), (0, 0, 0, 0))
def px(im, pts, c):
    for x, y in pts:
        if 0 <= x < 16 and 0 <= y < 16: im.putpixel((x, y), c)
def line(x0, y0, x1, y1):
    n = max(abs(x1 - x0), abs(y1 - y0)); pts = []
    for i in range(n + 1):
        t = i / n if n else 0
        pts.append((round(x0 + (x1 - x0) * t), round(y0 + (y1 - y0) * t)))
    return pts
def rect(x0, y0, x1, y1):
    return [(x, y) for x in range(x0, x1 + 1) for y in range(y0, y1 + 1)]
def thick(x0, y0, x1, y1): return line(x0, y0, x1, y1) + line(x0+1, y0, x1+1, y1)
def save(im, name): im.save(os.path.join(OUT, name + ".png"))

W1, W2, W3 = (255,255,255,255), (200,200,200,255), (150,150,150,255)

wood = img()
px(wood, thick(1,14,4,11), W1)
px(wood, line(1,14,3,12), W2)
px(wood, thick(5,10,6,9), W3)
px(wood, thick(10,5,12,3), W1)
px(wood, line(10,5,12,3), W2)
px(wood, line(5,11,6,13), W3)
save(wood, "ak_wood")

metal = img()
px(metal, thick(5,10,9,6), W1)
px(metal, line(6,10,10,6), W2)
px(metal, thick(13,2,14,1), W1)
px(metal, [(15,0),(15,1),(14,0)], W3)
px(metal, line(11,3,13,1), W3)
px(metal, line(7,11,8,14) + line(8,11,9,14), W2)
px(metal, [(9,14),(8,15)], W3)
save(metal, "ak_metal")

m = img()
px(m, rect(5,2,10,3), (60,60,64,255))
for x in (6,7,8,9): px(m, line(x,4,x,8), (95,98,105,255))
for x in (7,8,9,10): px(m, line(x,9,x,12), (95,98,105,255))
px(m, [(9,13),(10,13),(11,13)], (60,60,64,255))
px(m, [(6,4),(6,5),(6,6),(7,9),(7,10),(7,11)], (130,134,142,255))
px(m, [(5,2),(5,3)], (40,40,44,255))
px(m, [(9,5),(9,6),(9,7),(10,10),(10,11),(10,12)], (60,62,68,255))
save(m, "magazine")

def shell(body, dark, light):
    s = img()
    px(s, rect(6,3,9,11), body)
    px(s, rect(6,3,9,4), dark)
    px(s, rect(6,10,9,13), (214,170,70,255))
    px(s, rect(6,13,9,13), (160,120,40,255))
    px(s, [(6,y) for y in range(5,10)], light)
    px(s, [(9,y) for y in range(5,10)], dark)
    px(s, rect(7,1,8,2), body)
    px(s, [(7,1)], light)
    return s
save(shell((200,40,40,255),(130,20,20,255),(240,100,100,255)), "shell_red")
save(shell((60,170,60,255),(30,110,30,255),(120,220,120,255)), "shell_green")
f = shell((240,130,20,255),(170,70,10,255),(255,200,80,255))
px(f, [(3,6),(4,5),(3,4),(12,6),(11,5),(12,4),(7,0),(8,0)], (255,220,60,255))
px(f, [(4,6),(11,6)], (255,100,20,255))
save(f, "shell_fire")

G = [(58,60,66,255),(78,81,88,255),(98,102,110,255)]
sg = img()
for y in range(16):
    for x in range(16):
        sg.putpixel((x,y), G[(x*3 + y*5) % 3 if (x+y) % 4 == 0 else 1])
for y in range(5,9):
    for x in range(3,11):
        sg.putpixel((x,y), [(110,70,36,255),(132,86,46,255),(92,58,30,255)][(x+y*2) % 3])
for y in range(8,12):
    for x in range(0,3):
        sg.putpixel((x,y), (132,86,46,255))
save(sg, "shotgun")
