#!/usr/bin/env python3
"""Writes the images of the depth examples (DepthSceneExample, DepthCorridorExample, DepthFlightExample, ADR-0254): a
pillar, a door, a ridge of mountains, an asteroid and a star, with their provenance record.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-depth.py

Deterministic: the same files on every run (every value comes from the constants below and from a fixed sequence, no
clock and no random source). Needs Pillow (13.0.0 used). The files are packaged with the classes of lionengine-examples.

Sizes are in pixels at 16 pixels per meter, the scale of the examples at their reference depth: the pillar is 1 m by
3 m, the door 3 m by 4 m, the asteroid 2 m across.
"""
import json
import math
import os

from PIL import Image, ImageDraw

OUTPUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "main", "resources", "com", "b3dgs",
                      "lionengine", "examples", "depth")
OUTLINE = (36, 30, 46, 255)
STONE_LIGHT = (206, 198, 180, 255)
STONE = (170, 162, 150, 255)
STONE_DARK = (120, 114, 112, 255)
STONE_SHADOW = (84, 80, 88, 255)
CLEAR = (0, 0, 0, 0)


class Sequence:
    """A fixed sequence of numbers that looks shuffled: a linear congruential generator (Knuth, MMIX)."""

    def __init__(self, seed):
        self.state = seed

    def next(self, bound):
        """Returns the next value, from 0 to the bound excluded."""
        self.state = (self.state * 6364136223846793005 + 1442695040888963407) % (1 << 64)
        return (self.state >> 33) % bound


def pillar():
    """A stone column, 16 by 48: a capital, a fluted shaft lit from the left and a base, standing on its last row."""
    image = Image.new("RGBA", (16, 48), CLEAR)
    draw = ImageDraw.Draw(image)
    # Capital: two slabs, the upper one as wide as the image.
    draw.rectangle((0, 0, 15, 3), fill=STONE_LIGHT, outline=OUTLINE)
    draw.rectangle((1, 4, 14, 6), fill=STONE, outline=OUTLINE)
    # Shaft: light on the left, dark on the right, three flutes.
    draw.rectangle((3, 7, 12, 40), fill=STONE)
    draw.line((3, 7, 3, 40), fill=OUTLINE)
    draw.line((12, 7, 12, 40), fill=OUTLINE)
    draw.line((4, 7, 4, 40), fill=STONE_LIGHT)
    draw.line((5, 7, 5, 40), fill=STONE_LIGHT)
    draw.line((7, 8, 7, 39), fill=STONE_DARK)
    draw.line((9, 8, 9, 39), fill=STONE_DARK)
    draw.line((10, 7, 10, 40), fill=STONE_DARK)
    draw.line((11, 7, 11, 40), fill=STONE_SHADOW)
    # Base: two slabs, the lower one as wide as the image.
    draw.rectangle((1, 41, 14, 43), fill=STONE, outline=OUTLINE)
    draw.rectangle((0, 44, 15, 47), fill=STONE_DARK, outline=OUTLINE)
    draw.line((1, 45, 6, 45), fill=STONE)
    return image


def door():
    """An arched doorway, 48 by 64: a stone frame around two wooden leaves, standing on its last row."""
    image = Image.new("RGBA", (48, 64), CLEAR)
    draw = ImageDraw.Draw(image)
    # Frame: an arch over two jambs.
    draw.pieslice((0, 0, 47, 47), 180, 360, fill=STONE, outline=OUTLINE)
    draw.rectangle((0, 24, 47, 63), fill=STONE, outline=OUTLINE)
    draw.line((1, 24, 46, 24), fill=STONE)
    for y in range(28, 64, 9):
        draw.line((1, y, 6, y), fill=STONE_DARK)
        draw.line((41, y, 46, y), fill=STONE_DARK)
    draw.line((1, 25, 1, 62), fill=STONE_LIGHT)
    draw.line((46, 25, 46, 62), fill=STONE_SHADOW)
    # Leaves: dark wood with planks, iron bands and two rings.
    wood = (118, 74, 44, 255)
    plank = (92, 56, 34, 255)
    iron = (58, 60, 72, 255)
    draw.pieslice((7, 7, 40, 40), 180, 360, fill=wood, outline=OUTLINE)
    draw.rectangle((7, 24, 40, 63), fill=wood, outline=OUTLINE)
    draw.line((8, 24, 39, 24), fill=wood)
    for x in (12, 17, 29, 34):
        draw.line((x, 14, x, 62), fill=plank)
    draw.line((23, 8, 23, 62), fill=OUTLINE)
    draw.line((24, 8, 24, 62), fill=OUTLINE)
    for y in (30, 52):
        draw.rectangle((8, y, 39, y + 1), fill=iron)
    draw.rectangle((19, 41, 21, 43), outline=(220, 190, 96, 255))
    draw.rectangle((26, 41, 28, 43), outline=(220, 190, 96, 255))
    return image


def ridge(x, base, waves):
    """Returns the height of a ridge at a column: a sum of waves that each close over the 160 columns."""
    height = base
    for count, size, phase in waves:
        height += size * math.sin(2.0 * math.pi * (count * x / 160.0 + phase))
    return height


def mountains():
    """A ridge of mountains, 160 by 60, that repeats side by side: a far range, a near one, and snow on the summits."""
    image = Image.new("RGBA", (160, 60), CLEAR)
    pixels = image.load()
    far = (98, 108, 150, 255)
    near = (64, 72, 112, 255)
    snow = (228, 232, 244, 255)
    for x in range(160):
        far_top = round(60 - ridge(x, 34.0, ((2, 12.0, 0.10), (5, 5.0, 0.35), (11, 2.0, 0.60))))
        near_top = round(60 - ridge(x, 20.0, ((3, 8.0, 0.55), (7, 4.0, 0.20), (13, 1.5, 0.80))))
        for y in range(max(far_top, 0), 60):
            pixels[x, y] = snow if y < far_top + 3 and far_top < 16 else far
        for y in range(max(near_top, 0), 60):
            pixels[x, y] = near
    return image


def asteroid():
    """A rock, 32 by 32: an uneven outline lit from the upper left, with three craters."""
    image = Image.new("RGBA", (32, 32), CLEAR)
    pixels = image.load()
    sequence = Sequence(20261207)
    bumps = [sequence.next(1000) / 1000.0 for _ in range(12)]
    light = (176, 150, 124, 255)
    rock = (136, 112, 96, 255)
    dark = (92, 76, 72, 255)
    for y in range(32):
        for x in range(32):
            dx = x - 15.5
            dy = y - 15.5
            angle = (math.atan2(dy, dx) / (2.0 * math.pi) + 1.0) % 1.0 * 12.0
            first = int(angle) % 12
            part = angle - int(angle)
            radius = 11.0 + 4.0 * (bumps[first] * (1.0 - part) + bumps[(first + 1) % 12] * part)
            distance = math.hypot(dx, dy)
            if distance <= radius:
                shade = (dx + dy) / radius
                color = light if shade < -0.45 else dark if shade > 0.55 else rock
                pixels[x, y] = OUTLINE if distance > radius - 1.2 else color
    draw = ImageDraw.Draw(image)
    for left, top, size in ((9, 10, 5), (18, 16, 6), (12, 20, 3)):
        draw.ellipse((left, top, left + size, top + size), fill=dark, outline=OUTLINE)
        draw.arc((left, top, left + size, top + size), 20, 110, fill=light)
    return image


def star():
    """A star, 8 by 8: a white dot whose light fades to nothing at its edge."""
    image = Image.new("RGBA", (8, 8), CLEAR)
    pixels = image.load()
    for y in range(8):
        for x in range(8):
            distance = math.hypot(x - 3.5, y - 3.5)
            alpha = max(0.0, min(1.0, 1.4 - distance / 2.6))
            if alpha > 0.0:
                pixels[x, y] = (255, 250, 232, round(255 * alpha))
    return image


def main():
    """Writes the images and their provenance record."""
    os.makedirs(OUTPUT, exist_ok=True)
    images = {
        "pillar.png": pillar(),
        "door.png": door(),
        "mountains.png": mountains(),
        "asteroid.png": asteroid(),
        "star.png": star(),
    }
    for name, image in images.items():
        image.save(os.path.join(OUTPUT, name), optimize=False, compress_level=9)
    provenance = {
        "format": "lionengine.provenance",
        "version": 1,
        "source": "generated",
        "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with Pillow 13.0.0: lionengine-examples/src/assets/generate-depth.py, deterministic",
        "model": "none: drawn by the script, no AI model, no third-party material",
        "date": "2026-12-07",
        "comment": "Images of the depth examples DepthSceneExample, DepthCorridorExample and DepthFlightExample "
                   "(ADR-0254), at 16 pixels per meter: a 16 by 48 pillar, a 48 by 64 door, a 160 by 60 ridge of "
                   "mountains that repeats side by side, a 32 by 32 asteroid and an 8 by 8 star, as PNG.",
    }
    with open(os.path.join(OUTPUT, "provenance.json"), "w", encoding="utf-8", newline="\n") as file:
        json.dump(provenance, file, indent=2)
        file.write("\n")


if __name__ == "__main__":
    main()
