"""Part 244: cut the load hanging from each crane out of the paintings, so the app can hoist and lower it.
For each quarry stage N it writes, next to the quarry art:
  quarry_crane_N.webp     the hanging block (and its slings) on a clear background
  quarry_cranebg_N.webp   the same patch of the painting with the block painted out (what shows when it lifts)
and for the two big cranes in the quarry district of city.jpg: crane_crate(.webp, _bg.webp), crane_hook(...).
It prints each patch's place in its painting for painted.js.

  python3 tools/art/quarry_crane.py            # writes the art
  python3 tools/art/quarry_crane.py /tmp/out   # also saves before/after previews there
"""
import sys
from pathlib import Path

import cv2
import numpy as np

ART = Path(__file__).resolve().parents[2] / "app/src/main/assets/citadel/painted"
# The hanging block in each painting: centre x, and y of its upper side corners (pixels). The block is a cube seen
# from above: 20 px to each side, its near top corner 11 px above those corners, its sides 16 px tall, and the
# slings meet 25 px above.
BLOCKS = {1: (227.5, 203), 2: (228, 206), 3: (228.3, 308), 4: (230, 307)}
PAD = 10          # painting kept around the block, so the painted-out ground blends in
LIFT = 16         # how far the app lifts it, in painting pixels (kept below the pulley)


def cut(stage: int, preview: Path | None):
    src = cv2.imread(str(ART / f"quarry_{stage}.webp"), cv2.IMREAD_UNCHANGED)
    cx, cy = BLOCKS[stage]
    hexagon = [[cx, cy - 11], [cx + 20, cy], [cx + 20, cy + 16], [cx, cy + 27], [cx - 20, cy + 16], [cx - 20, cy]]
    # the slings from the hook down to the block's top corners travel with it
    slings = [((cx, cy - 25), c) for c in ([cx - 19, cy], [cx + 19, cy], [cx, cy + 9])]
    box = (int(cx - 23), int(cy - 28), int(cx + 23), int(cy + 30))
    rect = lift_out(src[:, :, :3].copy(), src[:, :, 3], hexagon, slings, box, LIFT,
                    f"quarry_crane_{stage}.webp", f"quarry_cranebg_{stage}.webp", preview and preview / f"crane_{stage}.png")
    H, W = src.shape[:2]
    print(f"  // stage {stage}: [{rect[0] / W:.4f}, {rect[1] / H:.4f}, {rect[2] / W:.4f}, {rect[3] / H:.4f}]  lift {LIFT / rect[3]:.3f} of its height")


# The two big cranes painted into the quarry district of city.jpg: the load's outline, and how far it is hoisted.
CITY_LOADS = {
    "crate": dict(outline=[[203, 972], [215, 984], [215, 998], [203, 1006], [192, 998], [192, 984]], lift=18),
    "hook": dict(outline=[[267, 696], [277, 696], [278, 719], [266, 719]], lift=20),
}


def cut_city(name: str, preview: Path | None):
    bgr = cv2.imread(str(ART / "city.jpg"))
    d = CITY_LOADS[name]
    xs = [p[0] for p in d["outline"]]; ys = [p[1] for p in d["outline"]]
    box = (min(xs) - 2, min(ys) - 2, max(xs) + 2, max(ys) + 2)
    rect = lift_out(bgr, np.full(bgr.shape[:2], 255, np.uint8), d["outline"], [], box, d["lift"],
                    f"crane_{name}.webp", f"crane_{name}_bg.webp", preview and preview / f"city_{name}.png")
    print(f"  // {name}: map px [{rect[0]}, {rect[1]}, {rect[2]}, {rect[3]}]  lift {d['lift'] / rect[3]:.3f} of its height")


def lift_out(bgr, alpha, outline, slings, box, lift, load_name, ground_name, preview):
    """Cuts the thing inside [outline] out of the painting; returns its patch (x, y, w, h)."""
    x0, y0, x1, y1 = box
    # GrabCut is told where the thing is: surely it well inside the outline, surely not outside it, and it
    # settles the edge in between
    shape = np.zeros(bgr.shape[:2], np.uint8)
    cv2.fillPoly(shape, [np.array(outline, np.int32)], 1)
    mask = np.full(bgr.shape[:2], cv2.GC_BGD, np.uint8)
    mask[cv2.dilate(shape, np.ones((7, 7), np.uint8)) > 0] = cv2.GC_PR_FGD
    core = cv2.erode(shape, np.ones((9, 9), np.uint8))
    if core.sum() < 12: core = cv2.erode(shape, np.ones((3, 3), np.uint8))
    mask[core > 0] = cv2.GC_FGD
    cv2.grabCut(bgr, mask, None, np.zeros((1, 65)), np.zeros((1, 65)), 5, cv2.GC_INIT_WITH_MASK)
    block = ((mask == cv2.GC_FGD) | (mask == cv2.GC_PR_FGD)).astype(np.uint8)
    for a, b in slings:
        cv2.line(block, (int(a[0]), int(a[1])), (int(b[0]), int(b[1])), 1, 2)
    block = cv2.morphologyEx(block, cv2.MORPH_CLOSE, np.ones((5, 5), np.uint8))
    soft = cv2.GaussianBlur(block.astype(np.float32), (0, 0), 0.8)

    px0, py0, px1, py1 = x0 - PAD, y0 - PAD, x1 + PAD, y1 + PAD
    # paint the block out of the ground
    hole = cv2.dilate(block, np.ones((7, 7), np.uint8))
    ground = cv2.inpaint(bgr, hole * 255, 5, cv2.INPAINT_TELEA)
    # feather the patch edge so it sits in the painting without a seam
    h, w = py1 - py0, px1 - px0
    edge = np.ones((h, w), np.float32)
    for k in range(PAD):
        v = (k + 0.5) / PAD
        edge[k, :] = np.minimum(edge[k, :], v); edge[h - 1 - k, :] = np.minimum(edge[h - 1 - k, :], v)
        edge[:, k] = np.minimum(edge[:, k], v); edge[:, w - 1 - k] = np.minimum(edge[:, w - 1 - k], v)
    bg = np.dstack([ground[py0:py1, px0:px1], (edge * alpha[py0:py1, px0:px1]).astype(np.uint8)])
    load = np.dstack([bgr[py0:py1, px0:px1], (soft[py0:py1, px0:px1] * 255).astype(np.uint8)])
    cv2.imwrite(str(ART / ground_name), bg, [cv2.IMWRITE_WEBP_QUALITY, 92])
    cv2.imwrite(str(ART / load_name), load, [cv2.IMWRITE_WEBP_QUALITY, 92])
    if preview:
        def comp(dy):
            out = bgr.astype(np.float32)
            a = bg[:, :, 3:4].astype(np.float32) / 255
            out[py0:py1, px0:px1] = out[py0:py1, px0:px1] * (1 - a) + bg[:, :, :3] * a
            a2 = load[:, :, 3:4].astype(np.float32) / 255
            out[py0 - dy:py1 - dy, px0:px1] = out[py0 - dy:py1 - dy, px0:px1] * (1 - a2) + load[:, :, :3] * a2
            c = out[max(0, y0 - 70):y1 + 30, max(0, x0 - 70):x1 + 40].astype(np.uint8)
            return cv2.resize(c, None, fx=3, fy=3, interpolation=cv2.INTER_LANCZOS4)
        cv2.imwrite(str(preview), np.hstack([comp(0), comp(lift // 2), comp(lift)]))
    return px0, py0, w, h


if __name__ == "__main__":
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    for s in BLOCKS:
        cut(s, out)
    for name in CITY_LOADS:
        cut_city(name, out)
