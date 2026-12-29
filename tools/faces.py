"""Draws the backgrounds of the gauge pages: Daily, Sport, Track, Warm-up and Tuning. Main has the picture of the theme.

    python tools/faces.py                      assets/face_<look>.png, 1024 x 600
    python tools/faces.py --small <folder>     the small pictures on the setup pages out of screenshots: <folder>/<name>.png, cut and scaled

Drawn from nothing but the numbers here, with a little noise, so the dark parts show no steps on the radio's screen.
Needs numpy and Pillow.
"""
import os
import sys

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "assets")
W, H, BIG = 1024, 600, 4
X, Y = np.meshgrid(np.arange(W) + 0.5, np.arange(H) + 0.5)


def rgb(c):
    return np.array([int(c[i:i + 2], 16) for i in (1, 3, 5)], float)


def flat(c):
    return np.tile(rgb(c), (H, W, 1))


def over(pic, color, a):
    """color over the picture, a = how much of it, for every point"""
    a = np.asarray(a, float)
    a = a[..., None] if a.ndim == 2 else a
    return pic * (1 - a) + color * a


def light(pic, cx, cy, rx, ry, stops):
    """A soft ellipse. stops: how far out, color, how strong; straight between them, as a gradient is"""
    r = np.clip(np.hypot((X - cx) / rx, (Y - cy) / ry), 0, 1)
    at = [s[0] for s in stops]
    a = np.interp(r, at, [s[2] for s in stops])
    color = np.stack([np.interp(r, at, [rgb(s[1])[i] for s in stops]) for i in range(3)], -1)
    return over(pic, color, a)


def line(pic, points, color, wide, strong):
    """Straight lines with smooth edges"""
    d = np.full((H, W), 1e9)
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        t = np.clip(((X - x0) * (x1 - x0) + (Y - y0) * (y1 - y0)) / ((x1 - x0) ** 2 + (y1 - y0) ** 2), 0, 1)
        d = np.minimum(d, np.hypot(X - x0 - t * (x1 - x0), Y - y0 - t * (y1 - y0)))
    return over(pic, rgb(color), np.clip(wide / 2 + 0.5 - d, 0, 1) * strong)


def daily():
    p = light(flat("#02070d"), 512, 650, 860, 340, ((0, "#3b8fd6", 0.60), (0.5, "#1a5a92", 0.26), (1, "#0a2740", 0)))
    p = over(p, np.asarray(Image.open(os.path.join(OUT, "bg_silver.png")).convert("RGB"), float), np.full((H, W), 0.5))
    a = np.zeros((H, W))
    a[478] = 0.42 * (1 - np.abs(X[478] - 512) / 512)
    return over(p, rgb("#a8dcff"), a)


def sport():
    p = flat("#070203")
    # fine lines at 45 degrees, 7 apart
    d = ((X + Y) / np.sqrt(2)) % 7
    p = over(p, rgb("#ffffff"), np.clip(1.2 - np.abs(d - 0.5), 0, 1) * 0.045)
    p = light(p, 512, 690, 800, 360, ((0, "#c0162e", 0.66), (0.45, "#8c0f1e", 0.34), (1, "#3a0409", 0)))
    p = line(p, ((196, 600), (512, 452), (828, 600)), "#e0263f", 1.5, 0.55)
    return line(p, ((40, 600), (512, 380), (984, 600)), "#e0263f", 1, 0.22)


def track():
    return light(flat("#000000"), 512, 290, 560, 250, ((0, "#ffffff", 0.055), (1, "#ffffff", 0)))


def warm():
    p = light(flat("#05030b"), 640, 680, 820, 360, ((0, "#6a4fd6", 0.55), (0.5, "#3a2a8c", 0.24), (1, "#150d38", 0)))
    for i in range(60):
        high = 4 + 0.44 * i
        a = np.zeros((H, W))
        top = 516 - high
        a[:516, 40 + 16 * i:42 + 16 * i] = np.clip(Y[:516, 40 + 16 * i:42 + 16 * i] + 0.5 - top, 0, 1) * (0.08 + 0.004 * i)
        p = over(p, rgb("#b9a6ff"), a)
    return p


def tuning():
    p = light(flat("#020809"), 170, 60, 700, 420, ((0, "#12907f", 0.42), (0.6, "#0b5a50", 0.16), (1, "#062b27", 0)))
    for lying in (False, True):
        for at in range(16 if lying else 32, H if lying else W, 32):
            a = np.zeros((H, W))
            a[(at, slice(None)) if lying else (slice(None), at)] = 0.10 if at % 160 == (16 if lying else 32) else 0.045
            p = over(p, rgb("#8fe6da"), a)
    return p


def small(folder):
    """A page as it looks on the radio, twice as large as it is shown, so it is sharp on a finer screen too. The three shift lights come in
    two: <name>.png with a black light, and <name>_white.png with a white one. What is lighter in the second is the light, and the launcher
    gives it the color the driver has picked."""
    def shot(name, size):
        return Image.open(os.path.join(folder, name + ".png")).convert("RGB").resize(size, Image.LANCZOS)

    def keep(pic, name):
        path = os.path.join(OUT, name + ".png")
        pic.save(path, optimize=True)
        print(name, os.path.getsize(path))

    for name, size in [("look_" + n, (264, 154)) for n in ("main", "daily", "sport", "track", "warm", "tuning")] + \
            [(n, (328, 192)) for n in ("shift_edges", "shift_bar", "shift_ring", "trouble_big", "trouble_card")]:
        if not os.path.exists(os.path.join(folder, name + ".png")):
            continue
        keep(shot(name, size).quantize(160, dither=Image.Dither.FLOYDSTEINBERG), name)
        if name.startswith("shift_"):
            dark, white = (np.asarray(shot(n, size), float) for n in (name, name + "_white"))
            a = ((white - dark) / np.maximum(255 - dark, 1)).max(-1)
            # the rims of the letters are never quite the same in two shots
            a[((white - dark).max(-1) < 7) | (dark.min(-1) > 150)] = 0
            keep(Image.fromarray(np.dstack([np.full(a.shape + (3,), 255), np.clip(a, 0, 1) * 255]).round().astype("uint8"), "RGBA"), name + "_light")


if "--small" in sys.argv:
    small(sys.argv[-1])
else:
    noise = np.random.default_rng(5)
    for f in (daily, sport, track, warm, tuning):
        pic = f()
        grain = noise.random((H, W, 1)) - noise.random((H, W, 1))
        # what is black stays black
        pic = np.where(pic.max(-1, keepdims=True) < 0.2, pic, pic + 0.55 * grain)
        path = os.path.join(OUT, "face_%s.png" % f.__name__)
        Image.fromarray(np.clip(np.round(pic), 0, 255).astype("uint8")).save(path, optimize=True)
        print(f.__name__, os.path.getsize(path))
