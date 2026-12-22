"""Draws the picture behind every screen, in the launcher's five colors.

    python tools/backdrop.py

It is drawn from nothing: a dark room, a horizon with a soft glow, and light trails like a long exposure of a road at
night. assets/bg_src.png is the full picture in blue; the launcher works the strengths of its Background slider out from
it (Look.java, the same arithmetic as here), and bg_<color>.png are ready-made for the strength it starts with.
Needs numpy and Pillow.
"""
import os

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "assets")
W, H = 1024, 600
FLOOR, GAIN, LOW = 0.035, 0.46, 0.45            # step 3 of the slider: keep equal to Look.STEPS[3]
TILE = (332, 140, 692, 600)                     # the part a Settings tile shows
# the color of the dim light, of the bright trails, and how much of it
LIGHT = {
    "red": ((1.00, 0.03, 0.05), (1.00, 0.33, 0.27), 1.00),
    "violet": ((0.42, 0.14, 1.00), (0.58, 0.34, 1.00), 0.95),
    "bronze": ((1.00, 0.46, 0.05), (1.00, 0.62, 0.20), 0.78),
}


def draw():
    y, x = np.mgrid[0:H, 0:W].astype(float)
    # the glow over the horizon, wider to the right, and its reflection
    glow = 0.13 * np.exp(-((y - 330) / 95) ** 2) * (0.55 + 0.45 * np.exp(-((x - 640) / 420) ** 2)) * (y < 330)
    glow += 0.26 * np.exp(-((y - 330) / 80) ** 2) * (0.45 + 0.55 * np.exp(-((x - 700) / 460) ** 2)) * (y >= 330)
    dim = np.stack([glow * 0.03, glow * 0.20, glow], -1)
    bright = np.zeros((H, W))
    # each trail: height at the left and right, bend, thickness, where it is brightest, how long, how bright
    for left, right, bend, thick, middle, length, power in (
            (372, 338, -16, 1.5, 250, 190, 0.52), (398, 352, 22, 1.8, 610, 210, 0.66), (352, 326, -9, 1.1, 820, 230, 0.34),
            (430, 372, 30, 1.3, 420, 260, 0.26), (470, 402, -26, 2.4, 330, 170, 0.36), (346, 344, 6, 0.9, 520, 330, 0.24),
            (505, 432, 18, 1.6, 760, 200, 0.18)):
        u = x / W
        path = left + (right - left) * u + bend * np.sin(np.pi * u * 1.3 + left)
        along = np.exp(-(np.abs(x - middle) / length) ** 2.2)
        above = np.where(y < path, thick, thick * 5)            # sharp on top, melting away below
        bright += power * along * np.exp(-np.abs(y - path) / above)
        dim[..., 2] += 0.16 * power * along * np.exp(-np.abs(y - path) / (thick * 26))
    bright = bright[..., None] * np.array([0.02, 0.62, 0.78])
    room = np.clip(1.15 - ((x - W / 2) / (W * 0.72)) ** 2, 0, 1)[..., None]
    return np.clip((dim + bright) * room, 0, 1)


def colored(a, key):
    if key == "blue":
        return a
    v = a.max(axis=2)
    t = np.clip((a[..., 1] / np.maximum(a[..., 2], 1e-4) - 0.15) / 0.45, 0, 1)
    if key == "silver":
        gray = v * (0.55 + 0.40 * t) * 0.80
        return np.stack([gray * 0.93, gray * 0.96, gray], -1)
    dim, bright, much = LIGHT[key]
    return (v * much)[..., None] * (np.array(dim) * (1 - t[..., None]) + np.array(bright) * t[..., None])


def picture(a):
    return Image.fromarray(np.clip(a * 255, 0, 255).round().astype(np.uint8))


def main():
    full = draw()
    noise = np.random.default_rng(5)

    def soft(a):
        """A little noise, less than one step of the screen: long dark gradients would show as bands."""
        return a + ((noise.random((H, W)) - noise.random((H, W))) * 0.8 / 255)[..., None]

    src = picture(soft(full))
    src.save(os.path.join(OUT, "bg_src.png"), optimize=True)
    src.crop(TILE).resize((180, 230), Image.LANCZOS).save(os.path.join(OUT, "bgt_src.png"), optimize=True)
    v = full.max(axis=2, keepdims=True)
    y = np.mgrid[0:H, 0:W][0][..., None]
    step = np.clip((y - 400) / 70, 0, 1)
    calm = full * np.clip(v - FLOOR, 0, 1) / np.maximum(v, 1e-5) * GAIN * (1 - (1 - LOW) * step ** 2 * (3 - 2 * step))
    for key in ("silver", "red", "blue", "violet", "bronze"):
        a = colored(calm, key)
        picture(soft(a)).save(os.path.join(OUT, "bg_%s.png" % key), optimize=True)
        picture(a).crop(TILE).resize((180, 230), Image.LANCZOS).save(os.path.join(OUT, "bgt_%s.png" % key), optimize=True)


main()
