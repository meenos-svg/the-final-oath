#!/usr/bin/env python3
"""Part 221: the citadel's live-effect maps, worked out from the painted city itself.

Run after replacing painted/city.jpg:
    python3 tools/art/city_fx.py app/src/main/assets/citadel/painted

Writes, next to city.jpg:
  fx_lava.webp   512x512 white with alpha = where lava is (soft)    -> flowing lava glow
  fx_water.webp  512x512 white with alpha = where water is (soft)   -> river shimmer
  fx.json        {"fires": [[x, y, size], ...], "smoke": [[x, y], ...]} in city.jpg pixels
                 fires = torches and braziers (small bright flames), smoke = the tops of the volcanoes' lava
"""
import json, sys
import numpy as np
from PIL import Image, ImageFilter
from scipy import ndimage

def main(folder):
    src = Image.open(f"{folder}/city.jpg").convert("RGB")
    W, H = src.size
    a = np.asarray(src).astype(int)
    r, g, b = a[..., 0], a[..., 1], a[..., 2]
    lava = (r > 190) & (g > 50) & (g < 215) & (b < 110) & (r - b > 120)
    # part 226: ripe wheat fields match the lava colour too. Fields are dense patches of yellow-orange (red only ~45
    # above green); lava is redder (~110), and torches are small isolated specks. Drop dense, yellow patches.
    win = 61
    dens = ndimage.uniform_filter(lava.astype(float), win)
    rg = ndimage.uniform_filter(np.where(lava, r - g, 0).astype(float), win) / np.maximum(dens, 1e-6)
    lava &= ~((dens > 0.12) & (rg < 75))
    water = (b - r > 12) & (b > 55) & (b - g > -6)
    water[: int(H * 0.06)] = False   # sky behind the mountains
    # drop specks from the water mask (blue-grey rocks), keep the river and ponds
    lab, n = ndimage.label(water)
    if n:
        sizes = ndimage.sum(water, lab, range(1, n + 1))
        keep = np.zeros(n + 1, bool); keep[1:] = sizes > 400
        water = keep[lab]
    for name, m, blur in (("lava", lava, 1.2), ("water", water, 1.5)):
        mask = Image.fromarray((m * 255).astype(np.uint8)).resize((512, 512), Image.BILINEAR).filter(ImageFilter.GaussianBlur(blur))
        out = Image.merge("RGBA", (Image.new("L", (512, 512), 255),) * 3 + (mask,))
        out.save(f"{folder}/fx_{name}.webp", "WEBP", quality=85, method=6)
    # fires: small bright flame blobs (torches, braziers); smoke: where lava starts high up (craters)
    lab, n = ndimage.label(lava)
    fires, smoke = [], []
    if n:
        idx = range(1, n + 1)
        sizes = ndimage.sum(lava, lab, idx)
        cents = ndimage.center_of_mass(lava, lab, idx)
        boxes = ndimage.find_objects(lab)
        for s, c, bx in zip(sizes, cents, boxes):
            if 60 < s < 2500:
                fires.append([int(c[1]), int(c[0]), int(s)])
            top = bx[0].start
            if 4 < top < H * 0.075 and s > 60:
                x = int((bx[1].start + bx[1].stop) / 2)
                if all(abs(x - p[0]) > 60 or abs(top - p[1]) > 60 for p in smoke):
                    smoke.append([x, int(top)])
    # torch and brazier flames: small bright yellow-white blobs (part 221b: the bright, golden-hour city)
    torch = (r > 235) & (g > 170) & (b < 150) & (r - b > 110)
    # not in ripe wheat: fields are wide patches of straw-yellow; torches stand alone
    straw = (r > 160) & (g > 120) & (b < 120) & (r - g < 60)
    torch &= ndimage.uniform_filter(straw.astype(float), 81) < 0.2
    lab, n = ndimage.label(torch)
    if n:
        idx = range(1, n + 1)
        for s, c in zip(ndimage.sum(torch, lab, idx), ndimage.center_of_mass(torch, lab, idx)):
            x, y = int(c[1]), int(c[0])
            if 6 < s < 900 and all(abs(x - f[0]) > 14 or abs(y - f[1]) > 14 for f in fires):
                fires.append([x, y, int(max(80, s * 3))])
    with open(f"{folder}/fx.json", "w") as f:
        json.dump({"size": [W, H], "fires": fires, "smoke": smoke}, f)
    print(f"lava {lava.mean():.3%}  water {water.mean():.3%}  fires {len(fires)}  smoke {len(smoke)}")

if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "app/src/main/assets/citadel/painted")
