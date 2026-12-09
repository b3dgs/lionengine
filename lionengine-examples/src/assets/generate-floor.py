#!/usr/bin/env python3
"""Writes the images of the perspective floor example (PerspectiveFloorExample, ADR-0289): a floor, a ceiling of clouds
and a ridge of mountains, with their provenance record.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-floor.py

Deterministic: the same files on every run (every value comes from the constants below and from a fixed sequence, no
clock and no random source). Needs Pillow (13.0.0 used). The files are packaged with the classes of lionengine-examples.

The floor and the clouds are drawn in perspective, as a PerspectiveLayer wants them: the row 0 is the far edge, and the
horizontal scale of the row i is scaleTop + (scaleBottom - scaleTop) * (i + 0.5) / 96 on screen, 0.5 and 2.0 at the
start of the example. The bands of the floor are of equal depth for those values: the depth of a row is the inverse of
its scale. Each texel of the floor holds its column in the low bits of its channels (3 bits of red, 3 of green, 2 of
blue): a test reads from a frame which texel of the image each pixel shows. Every texel of the clouds is either fully
transparent or fully opaque, so that the renderers agree exactly.
"""
import json
import math
import os

from PIL import Image, ImageDraw

OUTPUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "main", "resources", "com", "b3dgs",
                      "lionengine", "examples", "floor")
WIDTH = 256
ROWS = 96
SKY_ROWS = 168
CLEAR = (0, 0, 0, 0)
SCALE_TOP = 0.5
SCALE_BOTTOM = 2.0
BAND_DEPTH = 0.125
CELL = 32
FLOOR_LIGHT = (96, 152, 88)
FLOOR_DARK = (64, 112, 72)
FLOOR_LINE = (200, 208, 184)
CLOUD_LIGHT = (232, 236, 244, 255)
CLOUD_SHADE = (172, 184, 208, 255)


class Sequence:
    """A fixed sequence of numbers that looks shuffled: a linear congruential generator (Knuth, MMIX)."""

    def __init__(self, seed):
        self.state = seed

    def next(self, bound):
        """Returns the next value, from 0 to the bound excluded."""
        self.state = (self.state * 6364136223846793005 + 1442695040888963407) % (1 << 64)
        return (self.state >> 33) % bound


def row_scale(row):
    """Returns the scale of a row of the plane at the start of the example."""
    return SCALE_TOP + (SCALE_BOTTOM - SCALE_TOP) * (row + 0.5) / ROWS


def encode(color, column):
    """Returns a color with the column of its texel in the low bits of its channels."""
    red, green, blue = color
    return ((red & ~7) | (column & 7), (green & ~7) | ((column >> 3) & 7), (blue & ~3) | ((column >> 6) & 3), 255)


def floor():
    """A tiled floor of bands of equal depth, 256 by 96: light and dark cells, a pale line between the bands."""
    image = Image.new("RGBA", (WIDTH, ROWS), CLEAR)
    pixels = image.load()
    previous = -1
    for row in range(ROWS):
        band = int((1.0 / row_scale(row)) / BAND_DEPTH)
        edge = band != previous
        previous = band
        for column in range(WIDTH):
            cell = column // CELL
            if edge or column % CELL == 0:
                color = FLOOR_LINE
            else:
                color = FLOOR_LIGHT if (cell + band) % 2 == 0 else FLOOR_DARK
            pixels[column, row] = encode(color, column)
    return image


def puff(draw, x, y, width, height):
    """Draws a puff of a cloud, repeated one image to the left and to the right so that the image tiles."""
    for shift in (-WIDTH, 0, WIDTH):
        left = x + shift - width // 2
        draw.ellipse((left, y - height // 2, left + width, y + height // 2), fill=CLOUD_LIGHT)
        draw.ellipse((left + 2, y + height // 6, left + width - 2, y + height // 2), fill=CLOUD_SHADE)
        draw.ellipse((left + 4, y - height // 2 + 1, left + width - 4, y + height // 6), fill=CLOUD_LIGHT)


def clouds():
    """Clouds, 256 by 96, on a transparent background: flat puffs far away (the first rows), taller ones near."""
    image = Image.new("RGBA", (WIDTH, ROWS), CLEAR)
    draw = ImageDraw.Draw(image)
    sequence = Sequence(11)
    for cloud in range(16):
        centre = 8 + sequence.next(ROWS - 16)
        height = max(3, int(5 * row_scale(min(centre, ROWS - 1)) / SCALE_TOP * 0.5))
        x = cloud * (WIDTH // 16) + sequence.next(8)
        size = 28 + sequence.next(24)
        for part in range(3):
            puff(draw, x + part * size // 3, centre + sequence.next(3) - 1, size - part * 6, height + part % 2 * 2)
    return image


def mountains():
    """Two ridges of mountains over a sky, 256 by 168, that repeat side by side: opaque, the foot on the last row."""
    image = Image.new("RGBA", (WIDTH, SKY_ROWS), CLEAR)
    draw = ImageDraw.Draw(image)
    for row in range(SKY_ROWS):
        level = row * 255 // (SKY_ROWS - 1)
        draw.line((0, row, WIDTH - 1, row), fill=(24 + level // 3, 32 + level // 3, 72 + level // 2, 255))
    for column in range(WIDTH):
        angle = 2.0 * math.pi * column / WIDTH
        far = 70 + 20 * math.sin(angle + 1.0) + 9 * math.sin(3 * angle + 0.5) + 4 * math.sin(7 * angle)
        near = 40 + 26 * math.sin(angle) + 12 * math.sin(2 * angle + 2.0) + 6 * math.sin(5 * angle + 1.0)
        draw.line((column, SKY_ROWS - int(far), column, SKY_ROWS - 1), fill=(64, 72, 112, 255))
        draw.line((column, SKY_ROWS - int(near), column, SKY_ROWS - 1), fill=(36, 44, 76, 255))
        draw.point((column, SKY_ROWS - int(near)), fill=(120, 128, 160, 255))
    return image


def main():
    """Writes the images and their provenance record."""
    os.makedirs(OUTPUT, exist_ok=True)
    images = {
        "floor.png": floor(),
        "clouds.png": clouds(),
        "mountains.png": mountains(),
    }
    for name, image in images.items():
        image.save(os.path.join(OUTPUT, name), optimize=False, compress_level=9)
    provenance = {
        "format": "lionengine.provenance",
        "version": 1,
        "source": "generated",
        "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with Pillow 13.0.0: lionengine-examples/src/assets/generate-floor.py, deterministic",
        "model": "none: drawn by the script, no AI model, no third-party material",
        "date": "2026-12-08",
        "comment": "Images of the perspective floor example PerspectiveFloorExample (ADR-0289): a 256 by 96 floor "
                   "of bands of equal depth whose texels hold their column in their low bits, 256 by 96 clouds on a "
                   "transparent background, and a 256 by 168 ridge of mountains that repeats side by side, as PNG.",
    }
    with open(os.path.join(OUTPUT, "provenance.json"), "w", encoding="utf-8", newline="\n") as file:
        json.dump(provenance, file, indent=2)
        file.write("\n")


if __name__ == "__main__":
    main()
