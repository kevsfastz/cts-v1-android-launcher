"""Makes assets/top: the car from above in all eight colors, for the pages with the tires and the brake bleed.

    python tools/top_pictures.py FOLDER

FOLDER has car-top-0.png to car-top-7.png, the full-size renders (600 x 1200, nose up, clear background, all framed the same), in the
order of CarLook.KEY. TopCar.java knows where the wheels are in them, so the framing must stay as it is. Needs Pillow.
"""
import os
import re
import sys

from PIL import Image

HERE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SIZE = (300, 600)     # drawn at 180 x 360 on a screen of 1024 x 600; a larger screen still has enough


def main(folder):
    look = open(os.path.join(HERE, "src", "ctsv", "dash", "CarLook.java"), encoding="utf-8").read()
    keys = [k.strip().strip('"') or "black" for k in re.search(r"KEY = \{(.*?)\};", look).group(1).split(",")]
    out = os.path.join(HERE, "assets", "top")
    os.makedirs(out, exist_ok=True)
    total = 0
    for i, key in enumerate(keys):
        path = os.path.join(out, key + ".webp")
        Image.open(os.path.join(folder, "car-top-%d.png" % i)).convert("RGBA").resize(SIZE, Image.LANCZOS).save(path, quality=80, method=6, alpha_quality=90)
        total += os.path.getsize(path)
    print("%d pictures, %d KB" % (len(keys), total // 1024))


if __name__ == "__main__":
    main(sys.argv[1]) if len(sys.argv) == 2 else sys.exit(__doc__)
