"""Makes the car pictures for one more paint out of the packs that are there already, in minutes and without a 3D program.

    python tools/recolor.py <folder with the packs> <name> <paint> [metal] [--check car-<name>.zip]

    python tools/recolor.py packs green 0.02,0.16,0.05 0.6        writes packs/new/car-green.zip
    python tools/recolor.py packs mygreen "#1d5c2f"               the same from a color as a phone's color picker shows it

The folder has the packs of the release (car-white.zip, car-stealth.zip ...). Three are enough when a dark, a light and the white
one are among them; more are better. paint is the color of the paint itself, 0 to 1 in linear light, metal how much flake is in it:
0 for a plain color, 0.5 to 0.8 for a metallic.

How: under the clear coat every pixel is a reflection that all cars have, plus the paint's color times the light that falls on it,
plus the paint's color times what the flake mirrors. Several cars in the same picture give those three, and with them any paint.
Where a light car is blown out it counts less, so the others say what was there. Needs numpy, Pillow and ffmpeg.
"""
import concurrent.futures
import io
import json
import os
import re
import subprocess
import sys
import time
import zipfile

import numpy as np
from PIL import Image

# what the packs were rendered with: color, metal
PAINTS = {"platinum": ((0.54, 0.535, 0.53), 0.80), "redline": ((0.19, 0.010, 0.015), 0.50), "stealth": ((0.092, 0.108, 0.130), 0.75),
          "infrared": ((0.28, 0.012, 0.020), 0.50), "thunder": ((0.075, 0.074, 0.084), 0.80), "white": ((0.80, 0.80, 0.785), 0.0),
          "blue": ((0.008, 0.095, 0.46), 0.60)}
STEADY = 1e-5 * np.eye(3)
_v = np.arange(256) / 255
LINEAR = np.where(_v <= 0.04045, _v / 12.92, ((_v + 0.055) / 1.055) ** 2.4).astype(np.float32)
_l = np.linspace(0, 1, 4097)
SHOWN = (np.where(_l <= 0.0031308, _l * 12.92, 1.055 * _l ** (1 / 2.4) - 0.055) * 255).round().astype(np.uint8)


def parts(paint, channel):
    color, metal = paint
    return [1.0, (1 - metal) * color[channel], metal * color[channel]]


def recolor(cars, paints, want):
    """cars: the same picture of every car, bytes. Returns it with the paint that is wanted."""
    light = [LINEAR[c] for c in cars]
    # from 0.75 on a car counts less and less: what is blown out says nothing about the paint
    trust = [np.clip((0.97 - x.max(-1)) / 0.22, 0.02, 1) for x in light]
    torn = np.min(trust, axis=0) < 1
    out = np.empty(light[0].shape, np.float32)
    weight = np.stack([t[torn] for t in trust]) if torn.any() else None
    for k in range(3):
        a, t = np.array([parts(p, k) for p in paints]), np.array(parts(want, k))
        share = np.linalg.solve(a.T @ a + STEADY, a.T).T @ t
        sheet = sum(float(s) * x[..., k] for s, x in zip(share, light))
        if weight is not None:
            left = np.einsum("ip,ia,ib->pab", weight, a, a) + STEADY
            right = np.einsum("ip,ia,ip->pa", weight, a, np.stack([x[..., k][torn] for x in light]))
            sheet[torn] = np.linalg.solve(left, right[..., None])[..., 0] @ t
        out[..., k] = sheet
    return SHOWN[(out.clip(0, 1) * 4096).round().astype(np.int32)]


def picture(blobs, paints, want):
    cars = [np.asarray(Image.open(io.BytesIO(b)).convert("RGBA")) for b in blobs]
    rgb = recolor([c[..., :3] for c in cars], paints, want)
    clear = cars[0][..., 3]
    im = Image.fromarray(rgb, "RGB") if clear.min() == 255 else Image.fromarray(np.dstack([rgb, clear]), "RGBA")
    b = io.BytesIO()
    im.save(b, "WEBP", quality=86, method=6)
    return b.getvalue()


def clip(blobs, paints, want, folder, name):
    paths = []
    for i, b in enumerate(blobs):
        paths.append(os.path.join(folder, "%s-%d.mp4" % (name, i)))
        with open(paths[-1], "wb") as f:
            f.write(b)
    s = json.loads(subprocess.run(["ffprobe", "-v", "error", "-select_streams", "v", "-show_entries", "stream=width,height,r_frame_rate", "-of", "json", paths[0]],
                                  capture_output=True, check=True).stdout)["streams"][0]
    w, h, out = s["width"], s["height"], os.path.join(folder, name + ".mp4")
    films = [subprocess.Popen(["ffmpeg", "-v", "error", "-i", p, "-f", "rawvideo", "-pix_fmt", "rgb24", "-"], stdout=subprocess.PIPE) for p in paths]
    made = subprocess.Popen(["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", "%dx%d" % (w, h), "-r", s["r_frame_rate"], "-i", "-",
                             # what the radio's video chip likes, as in the packs that are out
                             "-an", "-c:v", "libx264", "-preset", "slow", "-profile:v", "high", "-level", "3.1", "-bf", "0", "-g", "15", "-crf", "20",
                             "-x264-params", "aq-mode=3:aq-strength=1.1", "-pix_fmt", "yuv420p", "-movflags", "+faststart", "-map_metadata", "-1", out], stdin=subprocess.PIPE)
    while True:
        raw = [f.stdout.read(w * h * 3) for f in films]
        if min(map(len, raw)) < w * h * 3:
            break
        made.stdin.write(recolor([np.frombuffer(r, np.uint8).reshape(h, w, 3) for r in raw], paints, want).tobytes())
    made.stdin.close()
    if made.wait():
        sys.exit("ffmpeg could not write " + name)
    with open(out, "rb") as f:
        b = f.read()
    for p in paths + [out]:
        os.remove(p)
    return b


def color(s):
    if re.fullmatch(r"#[0-9a-fA-F]{6}", s):
        return tuple(float(LINEAR[int(s[i:i + 2], 16)]) for i in (1, 3, 5))
    c = tuple(float(v) for v in s.split(","))
    if len(c) != 3 or not all(0 <= v <= 1 for v in c):
        sys.exit("The paint is three numbers from 0 to 1, or #rrggbb")
    return c


def one(job):
    name, blobs, paints, want, folder = job
    return name, clip(blobs, paints, want, folder, os.path.basename(name)[:-4]) if name.endswith(".mp4") else picture(blobs, paints, want)


def main():
    a = sys.argv[1:]
    check = a[a.index("--check") + 1] if "--check" in a else None
    if check:
        i = a.index("--check")
        a = a[:i] + a[i + 2:]
    if len(a) < 3:
        sys.exit(__doc__)
    folder, name, want = a[0], a[1], (color(a[2]), float(a[3]) if len(a) > 3 else 0.0)
    if not re.fullmatch("[a-z]{1,16}", name):
        sys.exit("The name: small letters only")
    # the pack that is being made is never one of its own sources
    keys = [k for k in PAINTS if k != name and os.path.exists(os.path.join(folder, "car-%s.zip" % k))]
    if len(keys) < 2:
        sys.exit("At least a dark and a white pack have to be in " + folder)
    packs, paints = [zipfile.ZipFile(os.path.join(folder, "car-%s.zip" % k)) for k in keys], [PAINTS[k] for k in keys]
    names = sorted(packs[0].namelist())
    new = os.path.join(folder, "new")
    os.makedirs(new, exist_ok=True)
    begun, files = time.time(), {}
    jobs = [(n, [p.read(n) for p in packs], paints, want, new) for n in names]
    jobs.sort(key=lambda j: not j[0].endswith(".mp4"))
    with concurrent.futures.ProcessPoolExecutor(min(6, os.cpu_count() or 1)) as pool:
        for n, b in pool.map(one, jobs):
            files[n] = b
    path = os.path.join(new, "car-%s.zip" % name)
    with zipfile.ZipFile(path, "w", zipfile.ZIP_STORED) as z:
        for n in names:
            z.writestr(zipfile.ZipInfo(n, (2026, 1, 1, 0, 0, 0)), files[n])
    print("%s: %d files out of %s, %.1f MB, %.0f s" % (path, len(names), ", ".join(keys), os.path.getsize(path) / 1e6, time.time() - begun))
    if check:
        real, off = zipfile.ZipFile(check), []
        for n in names:
            if n.endswith(".webp"):
                x, y = (np.asarray(Image.open(io.BytesIO(b)).convert("RGBA")).astype(int) for b in (files[n], real.read(n)))
                car = y[..., 3] > 128
                off.append((np.abs(x - y)[..., :3][car].mean(), n))
        print("against %s: %.1f of 255 on average, most in %s: %.1f" % (check, np.mean([o for o, _ in off]), max(off)[1], max(off)[0]))


if __name__ == "__main__":
    main()
