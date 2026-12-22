"""Makes the pictures of the start-up show from rendered frames of the car.

    python tools/startup_frames.py <folder with a000.png ... a289.png, 1024 x 600>

The first 250 frames are the show, the last 40 its ending, 20 a second. The name is written under the car from second
2.6 on. Every picture is cut to the part that is not black (its place goes to trim.txt), which halves what the radio has
to read. Needs Pillow.
"""
import os
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "assets", "su")
SHOW, ALL, PER_SECOND = 250, 290, 20
WRITE_FROM, WRITE_TO = 2.6, 3.7


def name_plate():
    """The words in brushed silver, on black."""
    font = ImageFont.truetype(os.path.join(HERE, "..", "assets", "saira.ttf"), 92)
    font.set_variation_by_axes([600, 125])
    mask = Image.new("L", (1024, 140), 0)
    draw, x = ImageDraw.Draw(mask), 0
    letters = "CTS-V"
    wide = sum(draw.textlength(c, font) + 14 for c in letters) - 14
    x = (1024 - wide) / 2
    for c in letters:
        draw.text((x, 4), c, 255, font)
        x += draw.textlength(c, font) + 14
    silver = Image.new("RGB", mask.size)
    for y in range(mask.height):
        v = 1 - abs(y - 52) / 90.0
        ImageDraw.Draw(silver).line([(0, y), (1024, y)], (int(120 + 118 * v), int(124 + 118 * v), int(130 + 118 * v)))
    plate = Image.new("RGB", mask.size)
    plate.paste(silver, (0, 0), mask)
    return plate


def smooth(t):
    t = max(0.0, min(1.0, t))
    return t * t * (3 - 2 * t)


def written(plate, part):
    """The plate as far as it is written, with a soft edge."""
    if part >= 1:
        return plate
    edge = int(-120 + part * (1024 + 240))
    soft = Image.new("L", (1024, 1))
    soft.putdata([max(0, min(255, int((edge - x) * 255 / 120))) for x in range(1024)])
    return ImageChops.multiply(plate, Image.merge("RGB", [soft.resize(plate.size)] * 3))


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    plate = name_plate()
    os.makedirs(os.path.join(OUT, "m"), exist_ok=True)
    places = []
    for i in range(ALL):
        picture = Image.open(os.path.join(sys.argv[1], "a%03d.png" % i)).convert("RGB")
        part = smooth((i / PER_SECOND - WRITE_FROM) / (WRITE_TO - WRITE_FROM))
        if part > 0:
            words = Image.new("RGB", picture.size)
            words.paste(written(plate, part), (0, 452))
            picture = ImageChops.lighter(picture, words)
        left, top, right, bottom = picture.convert("L").point(lambda v: 255 if v > 8 else 0).getbbox() or (0, 0, 16, 16)
        left, top, right, bottom = left // 16 * 16, top // 16 * 16, min(1024, (right + 15) // 16 * 16), min(600, (bottom + 15) // 16 * 16)
        cut = picture.crop((left, top, right, bottom))
        if i < SHOW:
            cut.save(os.path.join(OUT, "m", "%05d.jpg" % i), quality=88, subsampling=2)
            places.append("%dx%d+%d+%d" % (right - left, bottom - top, left, top))
        else:
            picture.save(os.path.join(OUT, "t%03d.jpg" % (i - SHOW)), quality=88, subsampling=2)
        if i == SHOW - 1:
            picture.save(os.path.join(OUT, "last.png"), optimize=True)
    with open(os.path.join(OUT, "m", "trim.txt"), "w", newline="\n") as f:
        f.write("\n".join(places) + "\n")


main()
