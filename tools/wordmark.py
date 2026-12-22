"""Draws the name at the top of the Home and Vehicle pages: assets/wordmark.png, 400 x 60. Needs Pillow."""
import os

from PIL import Image, ImageDraw, ImageFont

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "assets")
TEXT, SPACE, UP = "CTS-V", 9, 4                 # drawn four times as large and scaled down


def main():
    font = ImageFont.truetype(os.path.join(ASSETS, "saira.ttf"), 52 * UP)
    font.set_variation_by_axes([600, 125])
    mask = Image.new("L", (400 * UP, 60 * UP), 0)
    draw, x = ImageDraw.Draw(mask), 2 * UP
    for letter in TEXT:
        draw.text((x, 30 * UP), letter, 255, font, anchor="lm")
        x += draw.textlength(letter, font) + SPACE * UP
    silver = Image.new("RGBA", mask.size)
    lines = ImageDraw.Draw(silver)
    for y in range(mask.height):
        v = 0.62 + 0.38 * (1 - abs(y / mask.height - 0.36) / 0.64)
        lines.line([(0, y), (mask.width, y)], (int(243 * v), int(246 * v), int(252 * v), 255))
    silver.putalpha(mask)
    silver.resize((400, 60), Image.LANCZOS).save(os.path.join(ASSETS, "wordmark.png"), optimize=True)


main()
