"""Part 250: the game's other sound effects, built from scratch like the battle cries (no recordings needed).

  build_done  hammer on anvil, then a bright bell          (a building or upgrade finishes)
  victory     a brass fanfare rising to the high note       (a battle report you won)
  defeat      a low horn falling, a slow drum               (a battle report you lost)
  march       war drums and the tramp of boots              (an army sets out)
  teleport    a rising rush of air and a shimmer, a thump   (a castle lands somewhere new)
  summon      harp notes climbing into a glowing chord      (a Tavern pull)
  collect     a handful of coins                            (chests, rewards, the volume slider)
  notify      two soft bell notes                           (a gentle alert)

Any of them can be swapped for a recorded clip with the same file name.

  python3 tools/art/game_sfx.py [out_dir]   # writes app/src/main/assets/audio/sfx/*.ogg (and .wav to out_dir)
"""
import sys
from pathlib import Path

import numpy as np
from scipy.signal import butter, lfilter, sosfilt

sys.path.insert(0, str(Path(__file__).resolve().parent))
from battle_cries import SR, envelope, finish, hall, horn  # noqa: E402

rng = np.random.default_rng(250)


def secs(length):
    return np.arange(int(length * SR)) / SR


def place(x, part, at, gain=1.0):
    st = int(at * SR)
    part = part[: max(0, len(x) - st)]
    x[st: st + len(part)] += gain * part
    return x


def bell(f, length, partials=((1, 1.0), (2.0, 0.55), (2.76, 0.35), (5.4, 0.2), (8.93, 0.08)), decay=0.9):
    """A struck metal bell: inharmonic partials, the higher ones dying faster."""
    t = secs(length)
    out = sum(g * np.sin(2 * np.pi * f * k * t + rng.uniform(0, 6)) * np.exp(-t * k ** 0.7 / decay) for k, g in partials)
    return out * np.minimum(1, t / 0.002)


def anvil(length=0.5):
    """A hammer on an anvil: a click and a ringing, hard and bright."""
    t = secs(length)
    ring = bell(rng.uniform(1180, 1240), length, ((1, 1.0), (1.47, 0.6), (2.09, 0.5), (2.56, 0.3), (3.9, 0.15)), decay=0.22)
    click = rng.normal(0, 1, len(t)) * np.exp(-t / 0.004)
    click = sosfilt(butter(2, 2500 / (SR / 2), "high", output="sos"), click)
    return ring + 0.4 * click


def drum(length=0.6, f=62.0, snap=0.35):
    """A big skin drum: a falling thump with a slap of noise."""
    t = secs(length)
    fr = f * (1 + 0.9 * np.exp(-t / 0.03))
    body = np.sin(2 * np.pi * np.cumsum(fr) / SR) * np.exp(-t / 0.22)
    slap = sosfilt(butter(2, [200 / (SR / 2), 1800 / (SR / 2)], "band", output="sos"), rng.normal(0, 1, len(t))) * np.exp(-t / 0.03)
    return body + snap * slap


def pluck(f, length=1.4, bright=0.5):
    """A harp string (Karplus-Strong)."""
    n = int(length * SR); p = int(SR / f)
    buf = rng.uniform(-1, 1, p)
    buf = lfilter([bright], [1, -(1 - bright)], buf)
    out = np.zeros(n)
    for i in range(n):
        out[i] = buf[i % p]
        buf[i % p] = 0.996 * 0.5 * (buf[i % p] + buf[(i + 1) % p])
    return out


def brass(f, length, bright=1.0):
    """A short brass note, the battle cries' horn moved to any pitch."""
    h = horn(length, f)
    if bright != 1.0:
        h = sosfilt(butter(2, min(0.95, 2600 * bright / (SR / 2)), output="sos"), h)
    return h / np.max(np.abs(h))


def noise_band(length, lo, hi):
    return sosfilt(butter(2, [lo / (SR / 2), hi / (SR / 2)], "band", output="sos"), rng.normal(0, 1, int(length * SR)))


def build_done(out_dir):
    x = np.zeros(int(1.6 * SR))
    for i, at in enumerate((0.0, 0.22, 0.44)):
        place(x, anvil(), at, 0.7 if i < 2 else 0.9)
    chime = bell(1318.5, 1.1, decay=0.5) + 0.6 * bell(1975.5, 1.1, decay=0.45)   # E6 and B6
    place(x, chime / np.max(np.abs(chime)), 0.62, 0.8)
    finish(hall(x, 0.8, 0.2), "build_done", out_dir)


def victory(out_dir):
    # G3 C4 E4 G4 ... C5 held: a rising fanfare, two horns a fifth apart on the last note
    x = np.zeros(int(2.6 * SR))
    for f, at, ln in ((196.0, 0.0, 0.32), (261.6, 0.22, 0.32), (329.6, 0.44, 0.32), (392.0, 0.66, 0.55)):
        place(x, brass(f, ln), at, 0.7)
    place(x, brass(523.3, 1.5), 1.05, 0.9)
    place(x, brass(392.0, 1.5), 1.05, 0.55)
    for at in (0.0, 0.44, 1.05):
        place(x, drum(0.7, 70), at, 0.8)
    cym = noise_band(1.4, 3000, 12000) * np.exp(-secs(1.4) / 0.45)
    place(x, cym, 1.05, 0.25)
    finish(hall(x, 1.2, 0.25), "victory", out_dir)


def defeat(out_dir):
    # a low horn sinking a minor third and then a half step, slow drum beats under it
    x = np.zeros(int(2.8 * SR))
    place(x, brass(110.0, 0.7, 0.6), 0.0, 0.8)     # A2
    place(x, brass(98.0, 0.7, 0.55), 0.6, 0.8)     # G2
    place(x, brass(82.4, 1.5, 0.5), 1.2, 0.95)     # E2, long
    for at in (0.0, 0.6, 1.2):
        place(x, drum(0.9, 52, 0.2), at, 0.9)
    finish(hall(x, 1.4, 0.3), "defeat", out_dir)


def march(out_dir):
    # two drum beats, then boots: dozens of feet landing in two loose groups, twice
    x = np.zeros(int(1.6 * SR))
    place(x, drum(0.6, 66), 0.0, 1.0)
    place(x, drum(0.6, 66), 0.3, 0.8)
    for at in (0.6, 0.85, 1.1, 1.35):
        for _ in range(18):
            step = noise_band(0.12, 90, 900) * np.exp(-secs(0.12) / 0.025)
            place(x, step, at + abs(rng.normal(0, 0.018)), rng.uniform(0.15, 0.3))
        jingle = noise_band(0.15, 4000, 9000) * np.exp(-secs(0.15) / 0.04)   # mail and buckles
        place(x, jingle, at + 0.01, 0.12)
    finish(hall(x, 0.7, 0.18), "march", out_dir)


def teleport(out_dir):
    L = 1.5
    t = secs(L)
    # a rush of air sweeping up
    rush = np.zeros(len(t))
    for lo in np.linspace(300, 3500, 14):
        seg = noise_band(L, lo, lo * 1.6)
        rush += seg * np.exp(-((t - (0.1 + 0.8 * (lo - 300) / 3200)) / 0.18) ** 2)
    # a shimmer: detuned sines gliding up
    sh = np.zeros(len(t))
    for k in range(6):
        f = np.interp(t, [0, 0.9], [400 * (1 + 0.012 * k), 1600 * (1 + 0.012 * k)])
        sh += np.sin(2 * np.pi * np.cumsum(f) / SR + k)
    sh *= envelope(len(t), [(0, 0), (0.3, 0.5), (0.9, 1.0), (1.0, 0)])
    x = 0.6 * rush / np.max(np.abs(rush)) + 0.25 * sh / np.max(np.abs(sh))
    place(x, drum(0.5, 55, 0.5), 0.95, 0.9)                         # the landing
    place(x, bell(1760, 0.55, decay=0.35), 0.95, 0.3)
    finish(hall(x, 0.9, 0.3), "teleport", out_dir)


def summon(out_dir):
    x = np.zeros(int(2.4 * SR))
    notes = (293.7, 370.0, 440.0, 587.3, 740.0, 880.0)   # D major, climbing
    for i, f in enumerate(notes):
        place(x, pluck(f, 1.6, 0.45), 0.09 * i, 0.5)
    # the glowing chord: soft detuned voices with a slow swell
    t = secs(1.8)
    pad = np.zeros(len(t))
    for f in (293.7, 440.0, 587.3, 740.0):
        for d in (-0.004, 0.0, 0.004):
            pad += np.sin(2 * np.pi * f * (1 + d) * t + rng.uniform(0, 6))
    pad *= envelope(len(t), [(0, 0), (0.5, 1.0), (1.2, 0.8), (1.8, 0)])
    place(x, pad / np.max(np.abs(pad)), 0.45, 0.35)
    for _ in range(14):   # sparkles
        place(x, bell(rng.uniform(2400, 4200), 0.3, decay=0.12), rng.uniform(0.5, 1.6), 0.07)
    finish(hall(x, 1.3, 0.35), "summon", out_dir)


def collect(out_dir):
    x = np.zeros(int(0.9 * SR))
    for i in range(9):
        f = rng.uniform(2600, 4200)
        c = bell(f, 0.35, ((1, 1.0), (1.34, 0.6), (2.41, 0.4), (3.66, 0.2)), decay=0.14)
        place(x, c, 0.03 * i + rng.uniform(0, 0.03), rng.uniform(0.3, 0.6))
    finish(hall(x, 0.4, 0.15), "collect", out_dir)


def notify(out_dir):
    x = np.zeros(int(1.0 * SR))
    place(x, bell(880.0, 0.8, decay=0.4), 0.0, 0.6)      # A5
    place(x, bell(1318.5, 0.8, decay=0.4), 0.14, 0.7)    # E6
    finish(hall(x, 0.5, 0.15), "notify", out_dir)


ALL = (build_done, victory, defeat, march, teleport, summon, collect, notify)

if __name__ == "__main__":
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    if out: out.mkdir(parents=True, exist_ok=True)
    for fn in ALL:
        fn(out)
