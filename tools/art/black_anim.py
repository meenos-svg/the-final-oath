"""Turn a short animation on a solid BLACK background into a decoranim sprite sheet (part 200).

  python3 black_anim.py clip.mp4 out.webp [cols=6] [cell=240] [fps=12] [xfade=4]

Black is keyed out in two layers: the solid subject (stone, flesh) is everything non-black that is part of a large
connected shape, holes filled, so dark stone stays opaque; outside it, glow, sparks and dust keep an alpha from their
brightness and are un-premultiplied, so green fire and trails stay bright on any map tile. Frames are cropped to one
box shared by every frame (the subject doesn't jitter), and the last [xfade] frames are blended into the first ones so
the loop has no jump.
"""
import os, subprocess, sys, tempfile
import numpy as np
from PIL import Image, ImageFilter
from scipy import ndimage

src, out = sys.argv[1], sys.argv[2]
cols = int(sys.argv[3]) if len(sys.argv) > 3 else 6
cell = int(sys.argv[4]) if len(sys.argv) > 4 else 240
fps = int(sys.argv[5]) if len(sys.argv) > 5 else 12
xfade = int(sys.argv[6]) if len(sys.argv) > 6 else 4

tmp = tempfile.mkdtemp()
subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", src, "-vf", f"fps={fps}", f"{tmp}/f_%03d.png"], check=True)
frames = [np.asarray(Image.open(f"{tmp}/{n}").convert("RGB")).astype(np.float32) for n in sorted(os.listdir(tmp))]

# seamless loop: blend the tail into the head
if xfade > 0 and len(frames) > xfade * 3:
    n = len(frames) - xfade
    for j in range(xfade):
        t = (j + 1) / (xfade + 1)
        frames[j] = frames[j] * t + frames[n + j] * (1 - t)
    frames = frames[:n]


# the building never moves: its outline comes from the median of every frame (dust and flung bodies drop out)
med = np.median(np.stack([f.max(axis=2) for f in frames]), axis=0)
base = ndimage.binary_closing(med > 22, iterations=3)
lab, k = ndimage.label(base)
if k:
    sizes = ndimage.sum(np.ones_like(med), lab, range(1, k + 1))
    base = lab == (1 + int(np.argmax(sizes)))
base = ndimage.binary_erosion(ndimage.binary_fill_holes(base), iterations=1)


def soft(mask, r=1.2):
    return np.asarray(Image.fromarray((mask * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(r))).astype(np.float32) / 255


def cut(im):
    m = im.max(axis=2)
    sat = m - im.min(axis=2)
    # moving solid things outside the building (flung bodies): darker than glow but not grey dust (dust has no colour)
    mov = ndimage.binary_closing((m > 40) & ~base & (sat > 18), iterations=2)
    lab, k = ndimage.label(mov)
    if k:
        sizes = ndimage.sum(np.ones_like(m), lab, range(1, k + 1))
        mov = np.isin(lab, [i + 1 for i, sz in enumerate(sizes) if sz > 500])
    mov = ndimage.binary_fill_holes(mov)
    a_solid = np.maximum(soft(base), soft(mov, 0.8))
    a_glow = np.clip((m - 10) / 130, 0, 1) * np.where(sat > 25, 1.0, 0.55)   # grey dust stays see-through
    a = np.maximum(a_solid, a_glow)
    glow_wins = (a_glow > a_solid)[..., None]
    rgb = np.where(glow_wins, im / np.clip(a_glow, 0.02, 1)[..., None], im)
    return np.dstack([np.clip(rgb, 0, 255), a * 255]).astype(np.uint8)

cut_frames = [cut(f) for f in frames]
# one crop box for all frames, square, centred on the union
alpha_any = np.max([c[..., 3] for c in cut_frames], axis=0) > 12
ys, xs = np.where(alpha_any)
y0, y1, x0, x1 = ys.min(), ys.max(), xs.min(), xs.max()
side = max(y1 - y0, x1 - x0) + 8
cy, cx = (y0 + y1) // 2, (x0 + x1) // 2
H, W = alpha_any.shape
def crop(c):
    pad = np.zeros((side, side, 4), np.uint8)
    ty, tx = cy - side // 2, cx - side // 2
    sy0, sx0, sy1, sx1 = max(ty, 0), max(tx, 0), min(ty + side, H), min(tx + side, W)
    pad[sy0 - ty:sy1 - ty, sx0 - tx:sx1 - tx] = c[sy0:sy1, sx0:sx1]
    return Image.fromarray(pad, "RGBA").resize((cell, cell), Image.LANCZOS)

cells = [crop(c) for c in cut_frames]
rows = (len(cells) + cols - 1) // cols
sheet = Image.new("RGBA", (cols * cell, rows * cell), (0, 0, 0, 0))
for i, c in enumerate(cells):
    sheet.paste(c, ((i % cols) * cell, (i // cols) * cell))
sheet.save(out, "WEBP", quality=88, method=6)
print(f"{len(cells)} frames, {cols}x{rows}, cell {cell}, {os.path.getsize(out) // 1024} KB, crop {side}px")
