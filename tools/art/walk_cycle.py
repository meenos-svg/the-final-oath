#!/usr/bin/env python3
"""Part 223 (227: KEY_T / HOLE_MAX env for pure-black clips with dark subjects): a walk-in-place clip on black -> a looping walker sprite strip for the citadel.

    python3 tools/art/walk_cycle.py clip.mp4 out.webp [frames=12] [height=96] [last_frame]

Finds one full stride (the frame that best matches the first), samples it to [frames] cells, keys out the black
(the figure is the big connected shape, holes filled, soft 1-px edge), crops every cell to one shared box with the
feet on the bottom row, and writes a 1-row strip, each cell [height] px tall. Prints the cell size.
"""
import os, subprocess, sys, tempfile
import numpy as np
from PIL import Image, ImageFilter
from scipy import ndimage

src, out = sys.argv[1], sys.argv[2]
N = int(sys.argv[3]) if len(sys.argv) > 3 else 12
HT = int(sys.argv[4]) if len(sys.argv) > 4 else 96
LAST = int(sys.argv[5]) if len(sys.argv) > 5 else 10**6   # ignore frames past this one (the clip turns round)
tmp = tempfile.mkdtemp()
subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", src, f"{tmp}/f_%03d.png"], check=True)
fr = [np.asarray(Image.open(f"{tmp}/{n}").convert("RGB")).astype(np.float32) for n in sorted(os.listdir(tmp))][:LAST]

KEY_T = int(os.environ.get("KEY_T", 22))          # brightness that counts as figure (part 227: 4 for pure-black clips)
HOLE_MAX = int(os.environ.get("HOLE_MAX", 0))     # 0 = fill every hole; else only holes up to this many px (keeps
                                                  # the black gaps between banner, poles and riders see-through)

def mask(a):
    m = a.max(2) > KEY_T
    lab, n = ndimage.label(m)
    if n == 0: return m
    sizes = ndimage.sum(m, lab, range(1, n + 1))
    keep = np.zeros(n + 1, bool); keep[1:] = sizes >= sizes.max() * 0.04
    m = keep[lab]
    if HOLE_MAX <= 0: return ndimage.binary_fill_holes(m)
    holes = ndimage.binary_fill_holes(m) & ~m
    hl, hn = ndimage.label(holes)
    if hn:
        hs = ndimage.sum(holes, hl, range(1, hn + 1))
        small = np.zeros(hn + 1, bool); small[1:] = hs <= HOLE_MAX
        m |= small[hl]
    return m

ms = [mask(f) for f in fr]
# one stride: the frame (after a quarter second) whose silhouette best matches frame 2
ref = 2
best, bk = 1e9, None
for k in range(ref + int(os.environ.get("MIN_STRIDE", 10)), min(len(ms), ref + 60)):
    d = (ms[k] ^ ms[ref]).sum()
    if d < best: best, bk = d, k
cyc = list(range(ref, bk))
pick = [cyc[int(round(i * len(cyc) / N)) % len(cyc)] for i in range(N)]
ys, xs = np.where(np.any([ms[i] for i in pick], axis=0))
y0, y1, x0, x1 = ys.min(), ys.max() + 1, xs.min(), xs.max() + 1
pad = 4; x0 = max(0, x0 - pad); x1 += pad; y0 = max(0, y0 - pad)
cells = []
for i in pick:
    m = Image.fromarray((ms[i] * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(0.8))
    rgba = Image.fromarray(fr[i].astype(np.uint8)).convert("RGBA"); rgba.putalpha(m)
    cells.append(rgba.crop((x0, y0, x1, y1)))
cw = round(cells[0].width * HT / cells[0].height)
strip = Image.new("RGBA", (cw * N, HT))
for j, c in enumerate(cells): strip.paste(c.resize((cw, HT), Image.LANCZOS), (j * cw, 0))
strip.save(out, "WEBP", quality=88, method=6)
print(f"stride {len(cyc)} frames of {len(fr)}; cell {cw}x{HT}; {out}")
