"""Generate original, deterministic launcher textures. No game artwork is used."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter
import random

out = Path(__file__).resolve().parents[1] / "android/app/src/main/res/drawable-nodpi"
out.mkdir(parents=True, exist_ok=True)
rng = random.Random(1453)
def grain(im, amount):
    p = im.load()
    for y in range(im.height):
        for x in range(im.width):
            n = rng.randint(-amount, amount)
            p[x,y] = tuple(max(0,min(255,c+n)) for c in p[x,y])
    return im
stone = Image.new("RGB",(512,256),(42,39,34))
d = ImageDraw.Draw(stone)
for row in range(4):
    for col in range(-1,4):
        x=col*160+(80 if row%2 else 0); y=row*64
        c=rng.randint(43,57)
        d.rectangle((x+2,y+2,x+157,y+61), fill=(c+4,c+1,c-4))
        d.line((x+3,y+3,x+156,y+3), fill=(82,76,65), width=2)
        d.line((x+3,y+60,x+156,y+60), fill=(27,25,22), width=2)
        for _ in range(22):
            a=x+rng.randrange(5,154); b=y+rng.randrange(5,58)
            d.line((a,b,a+rng.randrange(2,17),b+rng.randrange(-2,3)), fill=(c+6,c+3,c-2))
grain(stone,7).save(out/"launcher_stone.png")
wood=Image.new("RGB",(384,192),(68,43,25)); d=ImageDraw.Draw(wood)
for row in range(4):
    y=row*48
    d.rectangle((0,y,384,y+2),fill=(36,23,15))
    d.line((0,y+4,384,y+4),fill=(111,72,39),width=1)
    for _ in range(65):
        x=rng.randrange(384); yy=y+rng.randrange(6,46)
        d.line((x,yy,x+rng.randrange(8,95),yy+rng.choice([-1,0,1])),fill=rng.choice([(82,53,30),(57,35,20),(95,61,33)]))
grain(wood,4).save(out/"launcher_wood.png")
paper=Image.new("RGB",(256,128),(194,164,111))
grain(paper,9).save(out/"launcher_parchment.png")
