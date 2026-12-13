"""Part 246: the troop-training battle cries, built from scratch (no recordings needed).

  troops_open   a war horn, then the company shouts "Hoo-RAH!"   (opening a troop training hall)
  troops_train  three shield-bangs, then a rising "HAAAA!" roar   (pressing Train / Quick Train)

Each voice is a buzzing source shaped by the mouth's resonances (formants) gliding from one vowel to the next; about
two dozen voices with their own pitch, timing and size make a crowd, and a short echo puts them in a hall.

  python3 tools/art/battle_cries.py [out_dir]   # writes app/src/main/assets/audio/sfx/*.ogg (and .wav to out_dir)
"""
import subprocess
import sys
from pathlib import Path

import numpy as np
from scipy.signal import butter, lfilter, sosfilt

SR = 44100
OUT = Path(__file__).resolve().parents[2] / "app/src/main/assets/audio/sfx"
rng = np.random.default_rng(1244)

# Shouted vowel formants (Hz) and widths: men's voices.
VOWELS = {"u": ([340, 850, 2300], [90, 110, 160]), "a": ([800, 1250, 2650], [110, 120, 180]),
          "r": ([480, 1150, 1650], [100, 120, 150]), "h": ([700, 1200, 2600], [200, 220, 260])}


def resonator(x, f, bw, block):
    """A two-pole resonance whose frequency f[] and width bw[] can change every [block] samples."""
    y = np.zeros_like(x)
    zi = np.zeros(2)
    for i in range(0, len(x), block):
        k = i // block
        r = np.exp(-np.pi * bw[k] / SR)
        th = 2 * np.pi * f[k] / SR
        a = [1, -2 * r * np.cos(th), r * r]
        b = [1 - r]
        y[i:i + block], zi = lfilter(b, a, x[i:i + block], zi=zi)
    return y


def track(points, n, block):
    """Per-block values gliding between (time s, value) points."""
    t = np.arange(0, n, block) / SR
    ts, vs = zip(*points)
    return np.interp(t, ts, vs)


def voice(length, plan, f0_points, size, breath=0.006):
    """One shouting man. plan = [(time, vowel)], the vowels glide into each other."""
    n = int(length * SR); block = 220
    t = np.arange(n) / SR
    f0 = np.interp(t, *zip(*f0_points)) * (1 + 0.012 * np.sin(2 * np.pi * 5.5 * t + rng.uniform(0, 6)))
    f0 *= 1 + 0.01 * np.cumsum(rng.normal(0, 0.02, n)) / np.sqrt(np.arange(1, n + 1))   # jitter
    ph = np.cumsum(f0 / SR)
    saw = 2 * (ph % 1) - 1
    src = np.diff(np.concatenate([[0], saw])) * -1   # pulse train (glottal flow derivative, roughly)
    src = lfilter([1], [1, -0.97], src) * 0.25 + rng.normal(0, breath, n)
    out = np.zeros(n)
    for j in range(3):
        f = track([(tm, VOWELS[v][0][j] * size) for tm, v in plan], n, block)
        bw = track([(tm, VOWELS[v][1][j]) for tm, v in plan], n, block)
        out += resonator(src, f, bw, block) * [1.0, 0.7, 0.35][j]
    return out


def envelope(n, pts):
    t = np.arange(n) / SR
    return np.interp(t, *zip(*pts))


def crowd(length, plan, f0_shape, amp_pts, voices=24, spread=0.07, h_onset=True):
    n = int(length * SR)
    mix = np.zeros(n)
    for _ in range(voices):
        size = rng.uniform(0.9, 1.1)
        base = rng.uniform(105, 175)
        lag = abs(rng.normal(0, spread))
        f0 = [(tm + lag, base * k) for tm, k in f0_shape]
        p = [(tm + lag, v) for tm, v in plan]
        v = voice(length, p, [(0, f0[0][1])] + f0, size)
        env = envelope(n, [(0, 0)] + [(tm + lag, a) for tm, a in amp_pts])
        if h_onset:   # the breathy "h" before the shout
            st = int((plan[0][0] + lag) * SR)
            noise = rng.normal(0, 1, n)
            b, a = butter(2, [600 / (SR / 2), 3200 / (SR / 2)], "band")
            hn = lfilter(b, a, noise) * envelope(n, [(0, 0), (plan[0][0] + lag - 0.02, 0), (plan[0][0] + lag + 0.03, 0.5), (plan[0][0] + lag + 0.1, 0)])
            mix += hn * 0.05
        mix += v * env * rng.uniform(0.6, 1.0)
    return mix


def horn(length, f=98.0):
    n = int(length * SR); t = np.arange(n) / SR
    fr = f * (1 + 0.004 * np.sin(2 * np.pi * 4.8 * t)) * np.interp(t, [0, 0.12, length], [0.94, 1.0, 1.0])
    ph = np.cumsum(fr / SR)
    tone = sum(np.sin(2 * np.pi * k * ph) / k ** 0.9 for k in range(1, 18))
    out = np.zeros(n)
    for fc, bw, g in ((520, 160, 1.0), (1100, 240, 0.55), (2300, 400, 0.18)):
        out += resonator(tone, np.full(n // 220 + 1, fc), np.full(n // 220 + 1, bw), 220) * g
    return out * envelope(n, [(0, 0), (0.18, 0.9), (length - 0.35, 1.0), (length, 0)])


def bangs(times, length):
    n = int(length * SR); out = np.zeros(n)
    for t0 in times:
        for _ in range(16):   # sixteen soldiers, not quite together
            st = int((t0 + abs(rng.normal(0, 0.012))) * SR)
            m = int(0.25 * SR)
            hit = rng.normal(0, 1, m) * np.exp(-np.arange(m) / (0.035 * SR))
            body = sum(resonator(hit, np.full(m // 220 + 1, fc * rng.uniform(0.9, 1.1)), np.full(m // 220 + 1, 60), 220) * g
                       for fc, g in ((180, 1.0), (420, 0.6), (2600, 0.12)))
            out[st:st + m] += body[: n - st] * rng.uniform(0.6, 1)
    return out


def hall(x, decay=0.9, wet=0.22):
    m = int(decay * SR)
    ir = rng.normal(0, 1, m) * np.exp(-np.arange(m) / (decay * SR / 6.9))
    ir = sosfilt(butter(2, 4000 / (SR / 2), output="sos"), ir)
    ir /= np.sqrt(np.sum(ir ** 2))
    tail = np.convolve(x, ir)[: len(x) + m]
    tail = np.pad(tail, (0, len(x) + m - len(tail)))
    y = np.concatenate([x, np.zeros(m)])
    return y + wet * tail


def finish(x, name, out_dir):
    x = sosfilt(butter(2, 70 / (SR / 2), "high", output="sos"), x)
    x = np.tanh(2.2 * x / np.max(np.abs(x))) / np.tanh(2.2)   # a little loudness, the way a shout clips
    x *= 0.89 / np.max(np.abs(x))
    k = int(0.03 * SR); x[-k:] *= np.linspace(1, 0, k)
    wav = (out_dir or Path("/tmp")) / f"{name}.wav"
    from scipy.io import wavfile
    wavfile.write(wav, SR, (x * 32767).astype(np.int16))
    OUT.mkdir(parents=True, exist_ok=True)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-c:a", "libvorbis", "-q:a", "4", str(OUT / f"{name}.ogg")], check=True)
    print(name, f"{len(x) / SR:.2f} s", (OUT / f"{name}.ogg").stat().st_size, "bytes")


def troops_open(out_dir):
    L = 2.4
    h = horn(1.05)
    shout = crowd(L - 0.75, [(0.0, "u"), (0.16, "u"), (0.24, "r"), (0.34, "a"), (1.2, "a")],
                  [(0.0, 1.0), (0.3, 1.25), (0.55, 1.35), (1.2, 1.1)],
                  [(0.0, 0.0), (0.04, 0.6), (0.18, 0.55), (0.32, 1.0), (0.9, 0.85), (1.3, 0.0)])
    x = np.zeros(int(L * SR))
    x[: len(h)] += 0.55 * h / np.max(np.abs(h))
    st = int(0.75 * SR); shout = shout[: len(x) - st]
    x[st: st + len(shout)] += shout / np.max(np.abs(shout))
    finish(hall(x), "troops_open", out_dir)


def troops_train(out_dir):
    L = 2.3
    b = bangs([0.0, 0.32, 0.64], 1.1)
    roar = crowd(L - 0.9, [(0.0, "h"), (0.08, "a"), (1.2, "a")],
                 [(0.0, 1.05), (0.4, 1.3), (0.9, 1.4), (1.3, 1.2)],
                 [(0.0, 0.0), (0.12, 0.7), (0.7, 1.0), (1.05, 0.9), (1.38, 0.0)], voices=26, spread=0.05)
    x = np.zeros(int(L * SR))
    x[: len(b)] += 0.8 * b / np.max(np.abs(b))
    st = int(0.92 * SR); roar = roar[: len(x) - st]
    x[st: st + len(roar)] += roar / np.max(np.abs(roar))
    finish(hall(x, 1.1, 0.26), "troops_train", out_dir)


if __name__ == "__main__":
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    troops_open(out)
    troops_train(out)
