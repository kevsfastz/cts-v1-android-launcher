"""Draws the launcher's icon: the badge of the home screen on a black tile, res/mipmap-*/ic_launcher.png, 48 to 192 px. Needs Pillow.

Plain pictures and no adaptive icon: a radio's own menu may not know those. The tile has its own round corners.
"""
import os

from PIL import Image, ImageDraw

HERE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
WIDE, ROUND, UP = 0.90, 0.12, 8                 # of the tile; drawn eight times as large and scaled down


def main():
    badge = Image.open(os.path.join(HERE, "assets", "wordmark.png")).convert("RGBA")
    for name, size in SIZES.items():
        big = size * UP
        corners = Image.new("L", (big, big), 0)
        ImageDraw.Draw(corners).rounded_rectangle((0, 0, big - 1, big - 1), big * ROUND, 255)
        tile = Image.new("RGBA", (big, big), (0, 0, 0, 0))
        tile.paste((0, 0, 0, 255), mask=corners)
        wide = round(big * WIDE)
        high = round(badge.height * wide / badge.width)
        tile.alpha_composite(badge.resize((wide, high), Image.LANCZOS), ((big - wide) // 2, (big - high) // 2))
        folder = os.path.join(HERE, "res", "mipmap-" + name)
        os.makedirs(folder, exist_ok=True)
        tile.resize((size, size), Image.LANCZOS).save(os.path.join(folder, "ic_launcher.png"), optimize=True)


main()
