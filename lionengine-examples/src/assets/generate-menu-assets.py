#!/usr/bin/env python3
"""Writes the images of the example MenuDesktop (ADR-0222): the nine-slice frames of the widgets in the normal, focused
and pressed states, the frame of the pause dialog, and the backdrop of the menus.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-menu-assets.py

Deterministic: the same files on every run. Needs Pillow (13.0.0 used). Everything is drawn by this script with plain
shapes and a seeded generator for the stars, no AI model and no third-party material. The files are packaged with the
classes of lionengine-examples, under the folder ui/desktop, which the example serves before the font folder of the
examples, under the keys menu/<name>.png.
"""
import os
import random

from PIL import Image, ImageDraw

IMAGES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "main", "resources", "com", "b3dgs",
                      "lionengine", "examples", "ui", "desktop", "menu")

CLEAR = (0, 0, 0, 0)
FRAME_SIZE = 16
DIALOG_SIZE = 24
BACKDROP_WIDTH = 320
BACKDROP_HEIGHT = 180
SEED = 20261207


def frame(fill, edge, light):
    """16 by 16, borders of 4: a rounded outline in the edge color, a light line inside the top and left edges, a
    shadow line inside the bottom and right edges, and the fill."""
    image = Image.new("RGBA", (FRAME_SIZE, FRAME_SIZE), CLEAR)
    draw = ImageDraw.Draw(image)
    last = FRAME_SIZE - 1
    draw.rounded_rectangle((0, 0, last, last), radius=3, fill=fill, outline=edge)
    draw.line((2, 1, last - 2, 1), fill=light)
    draw.line((1, 2, 1, last - 2), fill=light)
    shadow = (fill[0] // 2, fill[1] // 2, fill[2] // 2, fill[3])
    draw.line((2, last - 1, last - 2, last - 1), fill=shadow)
    draw.line((last - 1, 2, last - 1, last - 2), fill=shadow)
    return image


def dialog():
    """24 by 24, borders of 8: a double outline, gold then dark, around an opaque deep blue fill."""
    image = Image.new("RGBA", (DIALOG_SIZE, DIALOG_SIZE), CLEAR)
    draw = ImageDraw.Draw(image)
    last = DIALOG_SIZE - 1
    draw.rounded_rectangle((0, 0, last, last), radius=5, fill=(16, 20, 44, 240), outline=(20, 20, 30, 255))
    draw.rounded_rectangle((2, 2, last - 2, last - 2), radius=4, outline=(232, 188, 72, 255))
    draw.rectangle((4, 4, last - 4, last - 4), outline=(70, 84, 140, 255))
    return image


def backdrop():
    """320 by 180: a night sky darkening upward, seeded stars, and two rows of hills."""
    image = Image.new("RGBA", (BACKDROP_WIDTH, BACKDROP_HEIGHT), CLEAR)
    draw = ImageDraw.Draw(image)
    for y in range(BACKDROP_HEIGHT):
        ratio = y / (BACKDROP_HEIGHT - 1)
        draw.line((0, y, BACKDROP_WIDTH - 1, y),
                  fill=(int(8 + 40 * ratio), int(10 + 30 * ratio), int(30 + 60 * ratio), 255))
    generator = random.Random(SEED)
    for _ in range(90):
        x = generator.randrange(BACKDROP_WIDTH)
        y = generator.randrange(120)
        level = generator.choice((120, 170, 220, 255))
        draw.point((x, y), fill=(level, level, min(255, level + 20), 255))
    far = [(0, BACKDROP_HEIGHT)]
    near = [(0, BACKDROP_HEIGHT)]
    for x in range(0, BACKDROP_WIDTH + 1, 8):
        far.append((x, 128 - (x * 7 % 23) - 8 * ((x // 40) % 2)))
        near.append((x, 150 - (x * 5 % 13) - 6 * ((x // 64) % 2)))
    far.append((BACKDROP_WIDTH, BACKDROP_HEIGHT))
    near.append((BACKDROP_WIDTH, BACKDROP_HEIGHT))
    draw.polygon(far, fill=(28, 34, 62, 255))
    draw.polygon(near, fill=(14, 18, 34, 255))
    return image


if __name__ == "__main__":
    os.makedirs(IMAGES, exist_ok=True)
    outputs = {
        "frame.png": frame((24, 32, 72, 210), (96, 116, 176, 255), (60, 76, 130, 255)),
        "frame_focused.png": frame((44, 56, 120, 235), (244, 204, 84, 255), (120, 130, 200, 255)),
        "frame_pressed.png": frame((112, 70, 24, 240), (255, 172, 40, 255), (160, 110, 50, 255)),
        "dialog.png": dialog(),
        "backdrop.png": backdrop(),
    }
    for name, image in outputs.items():
        image.save(os.path.join(IMAGES, name), "PNG", optimize=False)
