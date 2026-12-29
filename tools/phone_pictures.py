"""Makes the phone app's car pictures from the full-size renders (the launcher's own are too small for a phone).

    python tools/phone_pictures.py <folder with the renders>

The folder has the black car's: car3d/spin/f_000.png (1768 wide, see-through), open2/v2_*.png and lamps/headlamps.png (1600 x 880),
and those of color N, in the order of CarLook.KEY: colors/N/still_000.png (as large as the black one), colors/N/open_*.png and colors/N/headlamps.png.
Writes phone/assets/car/<color>/*.webp: the closed car, one picture for everything that can be open, and the one with the lamps
on; and once for all colors the shadow under the closed car, for the dark and the light look. The crops are those of the design:
what is seen is the same as in the launcher's pictures.
"""
import glob
import os
import re
import shutil
import sys

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DONE = os.path.join(HERE, "phone", "assets", "car")
# made in another place, and put there only when every picture is done: what lies in assets is packed
OUT = os.path.join(HERE, "build", "phone_car")
# the launcher's picture is 612 x 339 and the design cuts it at these edges; WIDE is what is kept of it
CUT, SMALL, WIDE = (40, 61, 612, 339), 612, 1520
KEYS = re.findall(r'"([a-z]*)"', re.search(r"KEY = \{(.*?)\}", open(os.path.join(HERE, "src", "ctsv", "dash", "CarLook.java"), encoding="utf-8").read()).group(1))


def flood_outside(solid):
    """255 inside the car's outline, 0 outside."""
    w, h = solid.size
    room = Image.new("L", (w + 2, h + 2), 0)
    room.paste(solid, (1, 1))
    ImageDraw.floodfill(room, (0, 0), 128)
    return room.crop((1, 1, w + 1, h + 1)).point(lambda v: 0 if v == 128 else 255)


def car_mask(alpha):
    """The car without the render's floor shadow: the one big piece that is solid."""
    m = flood_outside(alpha.point(lambda v: 255 if v >= 254 else 0))
    w, h = m.size
    ImageDraw.floodfill(m, (w // 2, h // 2), 200)
    return m.point(lambda v: 255 if v == 200 else 0)


def closed(path):
    full = Image.open(path).convert("RGBA")
    k = full.width / SMALL
    im = full.crop([round(v * k) for v in CUT])
    return im.convert("RGBa").resize((WIDE, round(im.height * WIDE / im.width)), Image.LANCZOS).convert("RGBA")


def floor(size):
    """The light look's shadow: even and soft, drawn from where the car stands. The render's own is patchy."""
    def dark(shapes, blur, share):
        m = Image.new("L", size, 0)
        d = ImageDraw.Draw(m)
        for kind, points in shapes:
            (d.polygon if kind == "area" else d.ellipse)(points, fill=255)
        return m.filter(ImageFilter.GaussianBlur(blur)).point(lambda v: round(v * share))
    under = ("area", [(205, 425), (262, 456), (850, 655), (985, 640), (1235, 612), (1412, 540), (1000, 380), (500, 340)])
    tyres = [("spot", (225, 440, 320, 466)), ("spot", (800, 640, 915, 668))]
    m = ImageChops.lighter(dark([under], 46, 0.30), dark([under], 17, 0.42))
    return ImageChops.lighter(m, dark(tyres, 6, 0.75))


def save(im, name, **how):
    path = os.path.join(OUT, *name.split("/")) + ".webp"
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path, "WEBP", method=6, **how)
    return os.path.getsize(path)


def only(alpha):
    im = Image.new("RGBA", alpha.size, (0, 0, 0, 0))
    im.putalpha(alpha)
    return im


def sources(src):
    """Every render that is needed, or an end before anything is touched."""
    need = [os.path.join(src, "car3d", "spin", "f_000.png"), os.path.join(src, "lamps", "headlamps.png")]
    for n in range(1, len(KEYS)):
        need += [os.path.join(src, "colors", str(n), f) for f in ("still_000.png", "headlamps.png")]
    missing = [p for p in need if not os.path.isfile(p)]
    opened = [sorted(os.path.basename(p)[3:] for p in glob.glob(os.path.join(src, "open2", "v2_*.png")))]
    opened += [sorted(os.path.basename(p)[5:] for p in glob.glob(os.path.join(src, "colors", str(n), "open_*.png"))) for n in range(1, len(KEYS))]
    if missing or not opened[0] or any(o != opened[0] for o in opened):
        sys.exit("Nothing was changed. " + ("Missing: " + ", ".join(missing) if missing else "The pictures with something open are not the same for every color."))
    return need[:2]


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    src = sys.argv[1]
    black, lamps = sources(src)
    shutil.rmtree(OUT, ignore_errors=True)
    total = 0
    for n, key in enumerate(KEYS):
        here = os.path.join(src, "colors", str(n))
        im = closed(os.path.join(here, "still_000.png") if n else black)
        alpha = im.getchannel("A")
        solid = car_mask(alpha)
        if n:
            # its own outline; what is solid far outside the black car's is a dark spot of the floor
            solid = ImageChops.multiply(solid, near)
        else:
            near = solid.filter(ImageFilter.MaxFilter(9))
            # dark look: the render's shadow, softened; on a page that is nearly black it only just shows
            shadow = ImageChops.multiply(alpha, ImageChops.invert(solid)).filter(ImageFilter.GaussianBlur(WIDE / 70)).point(lambda v: round(v * 0.8))
            total += save(only(shadow), "shadow", quality=60) + save(only(floor(im.size)), "shadow_light", quality=60)
        # one more pixel around it: the render's own soft edge
        im.putalpha(ImageChops.multiply(alpha, solid.filter(ImageFilter.MaxFilter(3))))
        folder = (key or "black") + "/"
        size = save(im, folder + "closed", quality=84)
        # the pictures with something open: the car is in the left 640 of the launcher's 800 x 440
        for path in sorted(glob.glob(os.path.join(here, "open_*.png") if n else os.path.join(src, "open2", "v2_*.png"))):
            name = "open_" + os.path.basename(path)[5 if n else 3:-4]
            size += save(shaded(path).crop((0, 36, 1280, 838)), folder + name, quality=74)
        size += save(shaded(os.path.join(here, "headlamps.png") if n else lamps, lamps).crop((0, 0, 1280, 802)), folder + "headlamps", quality=80)
        print("%-9s %d pictures, %d KB" % (key or "black", len(os.listdir(os.path.join(OUT, folder))), size / 1024))
        total += size
    # the old ones go only now, and come back when the new ones can't take their place
    old = OUT + ".old"
    shutil.rmtree(old, ignore_errors=True)
    if os.path.isdir(DONE):
        os.rename(DONE, old)
    try:
        os.rename(OUT, DONE)
    except OSError:
        if os.path.isdir(old):
            os.rename(old, DONE)
        raise
    shutil.rmtree(old, ignore_errors=True)
    print("%.2f MB" % (total / 1e6))


def shaded(path, black=None):
    """As the launcher's: darker towards the right, and with the black car's picture a soft light around the lamps that are on."""
    p = np.asarray(Image.open(path).convert("RGB")).astype(np.float64)
    if black:
        # where the black car is bright there is a lamp: a light car's paint does not glow
        lamp = np.asarray(Image.open(black).convert("RGB")).max(axis=2) > 200
        lamp = np.asarray(Image.fromarray(np.where(lamp, 255, 0).astype(np.uint8)).filter(ImageFilter.MaxFilter(9))) > 0
        hot = np.where((p.max(axis=2) > 235) & lamp, 1.0, 0.0)[..., None] * p
        hot = Image.fromarray(hot.clip(0, 255).astype(np.uint8))
        p = p + 0.9 * np.asarray(hot.filter(ImageFilter.GaussianBlur(8))) + 1.1 * np.asarray(hot.filter(ImageFilter.GaussianBlur(28)))
    t = np.clip((np.arange(p.shape[1]) / 2 - 470) / 200, 0, 1)
    p *= (1 - t * t * (3 - 2 * t) * 0.5)[None, :, None]
    return Image.fromarray(p.round().clip(0, 255).astype(np.uint8), "RGB")


main()
