"""Turn a short animation on a solid BLACK background into a decoranim sprite sheet (part 200).

  python3 black_anim.py clip.mp4 out.webp [cols=6] [cell=240] [fps=12] [xfade=4] [mode=static] [shape=square]

mode: soft   = like static (a still building stays solid), but everything else (flung bodies, smoke, glow, flapping
               wings) gets a smooth alpha from brightness, with no per-frame shape decisions: no flicker, no blobs;
               with no still building (wings), the whole subject is soft;
      softall = soft with no still building (wings): steeper, so dark painted parts stay solid and holes clear;
      static = the subject never moves (castle): its outline is the median of all frames, holes filled;
      ring   = static, but enclosed black stays see-through (a portrait frame's hole), every big piece kept;
      moving = the outline is cut frame by frame (flapping wings), every big piece kept.
shape: square = square cells [cell] wide; fit = the shared crop box keeps its shape, [cell] is the width.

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
mode = sys.argv[7] if len(sys.argv) > 7 else "static"
shape = sys.argv[8] if len(sys.argv) > 8 else "square"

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


def big_pieces(mask, min_px, only_largest=False):
    lab, k = ndimage.label(mask)
    if not k:
        return mask
    sizes = ndimage.sum(np.ones(mask.shape), lab, range(1, k + 1))
    if only_largest:
        return lab == (1 + int(np.argmax(sizes)))
    return np.isin(lab, [i + 1 for i, sz in enumerate(sizes) if sz > min_px])


# a still subject: its outline comes from the median of every frame (dust and flung bodies drop out)
med = np.median(np.stack([f.max(axis=2) for f in frames]), axis=0)
base = ndimage.binary_closing(med > int(os.environ.get("BLACK_T", 22)), iterations=int(os.environ.get("CLOSE_IT", 3)))   # part 224: tunable for very dark art
if mode == "ring":
    base = ndimage.binary_erosion(big_pieces(base, 1500), iterations=1)
else:
    base = ndimage.binary_erosion(ndimage.binary_fill_holes(big_pieces(base, 1500, only_largest=True)), iterations=1)


def soft(mask, r=1.2):
    return np.asarray(Image.fromarray((mask * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(r))).astype(np.float32) / 255


if mode in ("soft", "softall"):
    # a still building, if there is one: big and solid in the median frame (wings have none)
    still = ndimage.binary_fill_holes(big_pieces(ndimage.binary_closing(med > 30, iterations=2), 0.04 * med.size, only_largest=True))
    still = ndimage.binary_erosion(still, iterations=2) if still.mean() > 0.04 and mode == "soft" else np.zeros_like(still)


def cut(im):
    m = im.max(axis=2)
    sat = m - im.min(axis=2)
    if mode in ("soft", "softall"):
        # softall (wings, no building): a steeper ramp so dark painted parts are solid and only black goes
        t = np.clip((m - 10) / 55, 0, 1) if mode == "soft" else np.clip((m - 7) / 26, 0, 1)
        a_body = t * t * (3 - 2 * t)                          # smoothstep: dark grey stays see-through, art goes solid
        a = np.maximum(soft(still, 0.6), a_body)
        # light on black (glow, fire) keeps its colour: un-premultiply where it isn't solid
        rgb = np.where((a < 0.98)[..., None], im / np.clip(a, 0.05, 1)[..., None], im)
        return np.dstack([np.clip(rgb, 0, 255), a * 255]).astype(np.uint8)
    if mode == "moving":
        body = big_pieces(ndimage.binary_closing(m > 24, iterations=2), 1500)
        # fill only small enclosed specks (dark armour); real gaps between figures stay see-through
        holes, nh = ndimage.label(ndimage.binary_fill_holes(body) & ~body)
        if nh:
            hs = ndimage.sum(np.ones(m.shape), holes, range(1, nh + 1))
            body |= np.isin(holes, [i + 1 for i, sz in enumerate(hs) if sz < 0.0004 * m.size])
        body = ndimage.binary_erosion(body, iterations=1)
        a_solid = soft(body)
        a_glow = np.clip((m - 10) / 130, 0, 1) * np.where(sat > 25, 1.0, 0.55)
        a = np.maximum(a_solid, a_glow)
        rgb = np.where((a_glow > a_solid)[..., None], im / np.clip(a_glow, 0.02, 1)[..., None], im)
        return np.dstack([np.clip(rgb, 0, 255), a * 255]).astype(np.uint8)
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

def edge_fade(c, frac=0.06):
    """Fade alpha out near the video's own edges, so smoke or wing tips that ran out of frame end softly, not in a line."""
    h, w = c.shape[:2]
    fy = np.clip(np.minimum(np.arange(h), np.arange(h)[::-1]) / (frac * h), 0, 1)
    fx = np.clip(np.minimum(np.arange(w), np.arange(w)[::-1]) / (frac * w), 0, 1)
    c = c.copy()
    c[..., 3] = (c[..., 3] * np.minimum(fy[:, None], fx[None, :])).astype(np.uint8)
    return c


cut_frames = [edge_fade(cut(f)) for f in frames]
# one crop box for all frames, square, centred on the union
alpha_any = np.max([c[..., 3] for c in cut_frames], axis=0) > 12
ys, xs = np.where(alpha_any)
y0, y1, x0, x1 = ys.min(), ys.max(), xs.min(), xs.max()
cy, cx = (y0 + y1) // 2, (x0 + x1) // 2
H, W = alpha_any.shape
if shape == "fit":
    bw, bh = x1 - x0 + 8, y1 - y0 + 8
else:
    bw = bh = max(y1 - y0, x1 - x0) + 8
side = max(bw, bh)
out_w = cell
out_h = cell if shape != "fit" else round(cell * bh / bw)
def crop(c):
    pad = np.zeros((bh, bw, 4), np.uint8)
    ty, tx = cy - bh // 2, cx - bw // 2
    sy0, sx0, sy1, sx1 = max(ty, 0), max(tx, 0), min(ty + bh, H), min(tx + bw, W)
    pad[sy0 - ty:sy1 - ty, sx0 - tx:sx1 - tx] = c[sy0:sy1, sx0:sx1]
    return Image.fromarray(pad, "RGBA").resize((out_w, out_h), Image.LANCZOS)

cells = [crop(c) for c in cut_frames]
rows = (len(cells) + cols - 1) // cols
sheet = Image.new("RGBA", (cols * out_w, rows * out_h), (0, 0, 0, 0))
for i, c in enumerate(cells):
    sheet.paste(c, ((i % cols) * out_w, (i // cols) * out_h))
sheet.save(out, "WEBP", quality=88, method=6)
print(f"{len(cells)} frames, {cols}x{rows}, cell {out_w}x{out_h}, {os.path.getsize(out) // 1024} KB, crop {side}px")
