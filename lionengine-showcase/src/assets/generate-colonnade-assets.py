#!/usr/bin/env python3
"""Generates the images of the Moonlit Colonnade depth demo of the showcase, deterministically.

Usage (from the repository root, Python 3 with Pillow):
    python3 -I lionengine-showcase/src/assets/generate-colonnade-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/colonnade/images, at 32 pixels per
meter (the scale of the demo at its reference depth, a frame of 640 by 360 pixels showing 20 m):
- backdrop.png, 640 by 360: the night sky with its stars and its moon above the horizon (the middle row of the frame),
  the ground below; what is infinitely far and never moves;
- ridge.png, 640 by 96, and hills.png, 640 by 72: two lines of mountains that repeat side by side, drawn at their
  distance by the parallax layers;
- pillar.png, 40 by 160: a stone column of 1.25 m by 5 m;
- arch.png, 288 by 208: a gate of 9 m by 6.5 m with an opening of 5.5 m by 5 m;
- slab.png, 224 by 8: a joint of the paving across the walk, 7 m by 0.25 m;
- tree.png, 96 by 160: a cypress of 3 m by 5 m;
- glow.png, 24 by 24: a firefly;
- icon.png, 64 by 64: the icon of the window;
- provenance.json: the record of the folder;
and, in android/showcase/src/main/res/mipmap-xxxhdpi, showcase_colonnade.png, 192 by 192: the same icon for the activity
on Android.

Everything is drawn from the constants below and a fixed pseudo-random sequence (a linear congruential generator, no
clock, no random module): two runs give the same files. No generative image model, no third-party material.
"""
import json
import math
import os
import sys

from PIL import Image, ImageDraw
import PIL

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "colonnade", "images")
ANDROID = os.path.join(HERE, "..", "..", "..", "android", "showcase", "src", "main", "res", "mipmap-xxxhdpi")

# Side of the icon of the window, and the factor of the one of the activity.
ICON = 64
LAUNCHER_FACTOR = 3

WIDTH = 640
HEIGHT = 360
HORIZON = HEIGHT // 2

SKY_TOP = (6, 8, 26)
SKY_HORIZON = (44, 52, 104)
GROUND_FAR = (20, 24, 50)
GROUND_NEAR = (46, 50, 78)
MOON = (236, 240, 255)
STONE_DARK = (38, 42, 72)
STONE = (108, 116, 160)
STONE_LIGHT = (206, 214, 244)
RIDGE = (30, 36, 80)
HILLS = (16, 20, 50)
LEAF_DARK = (10, 22, 34)
LEAF = (28, 58, 66)
LEAF_LIGHT = (86, 132, 128)
GLOW = (255, 226, 140)


class Sequence:
    """A fixed pseudo-random sequence."""

    def __init__(self, seed):
        self.state = seed

    def next(self):
        """Returns the next value in [0, 1)."""
        self.state = (self.state * 1103515245 + 12345) % 2147483648
        return self.state / 2147483648.0


def mix(a, b, t):
    """Returns the color between two colors."""
    t = min(1.0, max(0.0, t))
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def backdrop():
    """Draws the sky, its stars and its moon, and the ground."""
    image = Image.new("RGBA", (WIDTH, HEIGHT))
    pixels = image.load()
    for y in range(HEIGHT):
        if y < HORIZON:
            t = (y / (HORIZON - 1)) ** 1.6
            color = mix(SKY_TOP, SKY_HORIZON, t)
        else:
            t = (y - HORIZON) / (HEIGHT - HORIZON - 1)
            color = mix(GROUND_FAR, GROUND_NEAR, t ** 0.7)
        for x in range(WIDTH):
            pixels[x, y] = color + (255,)
    sequence = Sequence(1107)
    for _ in range(170):
        x = int(sequence.next() * WIDTH)
        y = int(sequence.next() ** 1.4 * (HORIZON - 12))
        light = 0.35 + 0.65 * sequence.next()
        pixels[x, y] = mix(pixels[x, y][:3], MOON, light) + (255,)
        if light > 0.9 and 0 < x < WIDTH - 1 and 0 < y < HORIZON - 1:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                pixels[x + dx, y + dy] = mix(pixels[x + dx, y + dy][:3], MOON, 0.3) + (255,)
    cx, cy, radius = 468, 58, 22
    for y in range(cy - 70, cy + 71):
        for x in range(cx - 70, cx + 71):
            if 0 <= x < WIDTH and 0 <= y < HORIZON:
                d = math.hypot(x - cx, y - cy)
                if d <= radius:
                    shade = 1.0 - 0.22 * max(0.0, (x - cx + y - cy) / (2.0 * radius) + 0.3)
                    crater = math.hypot(x - cx + 7, y - cy - 5) < 5 or math.hypot(x - cx - 8, y - cy + 6) < 3.5
                    color = mix((0, 0, 0), MOON, shade - (0.1 if crater else 0.0))
                    edge = min(1.0, radius - d)
                    pixels[x, y] = mix(pixels[x, y][:3], color, edge) + (255,)
                else:
                    halo = max(0.0, 1.0 - (d - radius) / 48.0) ** 2 * 0.35
                    pixels[x, y] = mix(pixels[x, y][:3], MOON, halo) + (255,)
    return image


def mountains(height, color, seed, peaks, roughness):
    """Draws a line of mountains that repeats side by side: a sum of whole periods of the width."""
    image = Image.new("RGBA", (WIDTH, height), (0, 0, 0, 0))
    pixels = image.load()
    sequence = Sequence(seed)
    waves = [(k, sequence.next() * math.tau, 1.0 / k ** roughness) for k in peaks]
    total = sum(w[2] for w in waves)
    for x in range(WIDTH):
        value = sum(a * math.sin(math.tau * k * x / WIDTH + p) for k, p, a in waves) / total
        top = round((0.5 - 0.5 * value) * (height - 10))
        for y in range(top, height):
            t = (y - top) / max(1, height - top)
            pixels[x, y] = mix(mix(color, MOON, 0.10), color, t * 3.0) + (255,)
    return image


def pillar():
    """Draws a stone column lit by the moon from the upper left."""
    w, h = 40, 160
    image = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    pixels = image.load()

    def shade(x, left, right):
        u = (x - left + 0.5) / (right - left)
        light = math.cos((u - 0.3) * math.pi * 0.9) ** 2
        return mix(STONE_DARK, STONE_LIGHT, light * 0.85) if light > 0.5 else mix(STONE_DARK, STONE, light * 2.0)

    for y in range(h):
        if y < 6 or y >= h - 6:
            left, right = 0, w
        elif y < 14 or y >= h - 12:
            left, right = 3, w - 3
        else:
            left, right = 7, w - 7
        for x in range(left, right):
            color = shade(x, left, right)
            if 14 <= y < h - 12 and (x - 7) % 5 == 4:
                color = mix(color, STONE_DARK, 0.35)
            if y in (5, 13, h - 13, h - 7):
                color = mix(color, STONE_DARK, 0.5)
            if y in (0, 6, 14):
                color = mix(color, STONE_LIGHT, 0.4)
            pixels[x, y] = color + (255,)
    return image


def arch():
    """Draws a gate: two piers and a round arch over an opening."""
    w, h = 288, 208
    image = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    pixels = image.load()
    open_left, open_right = 56, w - 56
    spring = 96
    radius = (open_right - open_left) / 2.0
    cx = w / 2.0
    for y in range(h):
        for x in range(w):
            inside = open_left <= x < open_right and (y >= spring or math.hypot(x + 0.5 - cx, y + 0.5 - spring) < radius)
            if inside:
                continue
            brick = ((y // 16) % 2 * 16 + x) % 32 == 0 or y % 16 == 0
            light = 0.62 - 0.30 * (x / w) - 0.20 * (y / h)
            if y < 12:
                light += 0.25
            color = mix(STONE_DARK, STONE_LIGHT, light)
            rim = open_left - 6 <= x < open_right + 6 and (
                y >= spring or math.hypot(x + 0.5 - cx, y + 0.5 - spring) < radius + 6)
            if rim:
                color = mix(color, STONE_LIGHT, 0.35)
            elif brick:
                color = mix(color, STONE_DARK, 0.45)
            if y in (12, 13) or y >= h - 4:
                color = mix(color, STONE_DARK, 0.5)
            pixels[x, y] = color + (255,)
    return image


def slab():
    """Draws a joint of the paving: a pale line that fades at both ends."""
    w, h = 224, 8
    image = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    pixels = image.load()
    for y in range(h):
        for x in range(w):
            end = min(1.0, min(x, w - 1 - x) / 40.0)
            core = 1.0 - abs(y - (h - 1) / 2.0) / (h / 2.0)
            seam = 0.55 if (x // 32) % 2 == 0 else 0.4
            pixels[x, y] = mix(STONE, STONE_LIGHT, core * 0.5) + (round(255 * end * seam * (0.4 + 0.6 * core)),)
    return image


def tree():
    """Draws a cypress, darker on its right side."""
    w, h = 96, 160
    image = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    pixels = image.load()
    sequence = Sequence(2203)
    for y in range(h - 14):
        t = y / (h - 15)
        half = 4 + 34 * math.sin(min(1.0, t * 1.15) * math.pi * 0.5) * (1.0 - 0.25 * t)
        ragged = half + (sequence.next() - 0.5) * 6
        for x in range(w):
            d = (x + 0.5 - w / 2.0) / max(1.0, ragged)
            if abs(d) <= 1.0:
                light = 0.5 - 0.5 * d + (sequence.next() - 0.5) * 0.35
                color = mix(LEAF_DARK, LEAF, light * 1.4) if light < 0.7 else mix(LEAF, LEAF_LIGHT, (light - 0.7) * 2.0)
                pixels[x, y] = color + (255,)
    for y in range(h - 14, h):
        for x in range(w // 2 - 4, w // 2 + 4):
            pixels[x, y] = mix(LEAF_DARK, STONE_DARK, 0.5) + (255,)
    return image


def glow():
    """Draws a firefly: a warm point with its halo."""
    size = 24
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    pixels = image.load()
    for y in range(size):
        for x in range(size):
            d = math.hypot(x + 0.5 - size / 2.0, y + 0.5 - size / 2.0) / (size / 2.0)
            if d < 1.0:
                core = max(0.0, 1.0 - d * 4.0)
                pixels[x, y] = mix(GLOW, (255, 255, 255), core) + (round(255 * min(1.0, (1.0 - d) ** 2 * 1.2 + core)),)
    return image


def icon(column, backdrop_image, factor):
    """Draws the icon of the window, or of an activity at a whole factor of its size: two columns before the moon."""
    size = ICON * factor
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    sky = backdrop_image.crop((436, 26, 436 + ICON, 26 + ICON)).resize((size, size), Image.LANCZOS)
    mask = Image.new("L", (size * 4, size * 4), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, size * 4 - 1, size * 4 - 1], radius=48 * factor, fill=255)
    mask = mask.resize((size, size), Image.LANCZOS)
    image.paste(sky, (0, 0), mask)
    top = size - 14 * factor
    ground = Image.new("RGBA", (size, 14 * factor), GROUND_NEAR + (255,))
    image.paste(ground, (0, top), mask.crop((0, top, size, size)))
    small = column.resize((12 * factor, 48 * factor), Image.LANCZOS)
    large = column.resize((16 * factor, 60 * factor), Image.LANCZOS)
    image.alpha_composite(small, (36 * factor, 8 * factor))
    image.alpha_composite(large, (8 * factor, 2 * factor))
    return image


def main():
    """Writes the images and their record."""
    os.makedirs(OUT, exist_ok=True)
    sky = backdrop()
    column = pillar()
    images = {
        "backdrop.png": sky,
        "ridge.png": mountains(96, RIDGE, 31, (2, 3, 5, 9, 14, 23), 0.9),
        "hills.png": mountains(72, HILLS, 57, (1, 3, 4, 7, 11), 1.1),
        "pillar.png": column,
        "arch.png": arch(),
        "slab.png": slab(),
        "tree.png": tree(),
        "glow.png": glow(),
        "icon.png": icon(column, sky, 1),
    }
    for name, image in images.items():
        image.save(os.path.join(OUT, name), optimize=False)
    icon(column, sky, LAUNCHER_FACTOR).save(os.path.join(ANDROID, "showcase_colonnade.png"), optimize=False)
    record = {
        "format": "lionengine.provenance",
        "version": 1,
        "source": "generated",
        "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with Pillow " + PIL.__version__
                + ": lionengine-showcase/src/assets/generate-colonnade-assets.py, deterministic (fixed sequence)",
        "model": "none: drawn by the script, no generative image model, no third-party material; the script itself "
                 "was written with an AI coding agent",
        "date": "2026-12-09",
        "comment": "Images of the Moonlit Colonnade depth demo of the showcase (REQ-DEPTH-002 to REQ-DEPTH-004), at "
                   "32 pixels per meter: the night sky and the ground, two lines of mountains that repeat side by "
                   "side, a stone column, a gate, a joint of the paving, a cypress, a firefly and the icon of the "
                   "window, which the script also writes at 192 by 192 pixels for Android, "
                   "android/showcase/src/main/res/mipmap-xxxhdpi/showcase_colonnade.png. Run the script again to regenerate them.",
    }
    with open(os.path.join(OUT, "provenance.json"), "w", encoding="utf-8", newline="\n") as file:
        json.dump(record, file, indent=2)
        file.write("\n")


if __name__ == "__main__":
    main()
