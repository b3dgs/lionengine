#!/usr/bin/env python3
"""Writes the images of the example DesertRun (ADR-0116): a desert backdrop as JPEG and a runner sprite sheet as PNG.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-desert-assets.py

Deterministic: the same files on every run. Needs Pillow with JPEG support (13.0.0 used). The files are packaged with
the classes of lionengine-examples for the desktop example, and copied into the assets of android/examples by its
task sharedAssets for the Android example.
"""
import math
import os

from PIL import Image, ImageDraw

OUTPUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "main", "resources", "com", "b3dgs",
                      "lionengine", "examples", "graphics", "desert")
WIDTH = 320
HEIGHT = 240
CELL_WIDTH = 24
CELL_HEIGHT = 32
FRAMES = 4


def mix(first, second, ratio):
    return tuple(round(a + (b - a) * ratio) for a, b in zip(first, second))


def backdrop():
    """Sky gradient, sun, and two rows of dunes."""
    image = Image.new("RGB", (WIDTH, HEIGHT))
    pixels = image.load()
    sky_top = (64, 120, 200)
    sky_bottom = (250, 214, 160)
    far_sand = (214, 160, 96)
    near_sand = (236, 190, 112)
    for y in range(HEIGHT):
        sky = mix(sky_top, sky_bottom, y / (HEIGHT - 1))
        for x in range(WIDTH):
            far = 150 + 14 * math.sin(x / 37.0) + 8 * math.sin(x / 13.0 + 1.0)
            near = 190 + 12 * math.sin(x / 29.0 + 2.0)
            if y >= near:
                pixels[x, y] = mix(near_sand, (200, 140, 80), (y - near) / (HEIGHT - near + 1))
            elif y >= far:
                pixels[x, y] = mix(far_sand, (190, 130, 76), (y - far) / (near - far + 1))
            else:
                pixels[x, y] = sky
    draw = ImageDraw.Draw(image)
    draw.ellipse((240, 30, 276, 66), fill=(255, 244, 200))
    return image


def runner():
    """Four running poses, 24 by 32 pixels each, on a transparent background."""
    sheet = Image.new("RGBA", (CELL_WIDTH * FRAMES, CELL_HEIGHT), (0, 0, 0, 0))
    draw = ImageDraw.Draw(sheet)
    skin = (120, 72, 40, 255)
    shirt = (200, 40, 48, 255)
    trousers = (40, 48, 120, 255)
    # Leg and arm swings of each frame: (front leg, back leg, front arm, back arm) horizontal offsets.
    poses = ((6, -6, -5, 5), (2, -2, -2, 2), (-6, 6, 5, -5), (-2, 2, 2, -2))
    for frame, (front, back, arm_front, arm_back) in enumerate(poses):
        left = frame * CELL_WIDTH
        center = left + CELL_WIDTH // 2
        draw.ellipse((center - 4, 1, center + 3, 8), fill=skin)
        draw.rectangle((center - 3, 9, center + 2, 19), fill=shirt)
        draw.line((center, 11, center + arm_back, 17), fill=skin, width=2)
        draw.line((center, 11, center + arm_front, 17), fill=skin, width=2)
        draw.line((center, 19, center + back, 30), fill=trousers, width=3)
        draw.line((center, 19, center + front, 30), fill=trousers, width=3)
    return sheet


if __name__ == "__main__":
    os.makedirs(OUTPUT, exist_ok=True)
    backdrop().save(os.path.join(OUTPUT, "desert.jpg"), "JPEG", quality=90, subsampling=0)
    runner().save(os.path.join(OUTPUT, "runner.png"), "PNG", optimize=False)
    print(f"Images written to {os.path.normpath(OUTPUT)}")
