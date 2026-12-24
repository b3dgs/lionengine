#!/usr/bin/env python3
"""Writes the palette of the raster background example (RasterBackgroundExample, ADR-0505), with the provenance record
of its folder.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-hours.py

Deterministic: the same files on every run (every value comes from the constants below). Needs Pillow (13.0.0 used).

The image is read by RasterPaletteLoader: one column per color of the art, the source colors on the first row. The art
is that of other examples: floor/clouds.png, depth/mountains.png and depth/pillar.png. The second row holds the same
colors under the moon; the themes of the example give the others by the lines of the frame.
"""
import json
import os

from PIL import Image

OUTPUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "main", "resources", "com", "b3dgs",
                      "lionengine", "examples", "raster", "hours")

# The source color, then the color under the moon.
COLORS = (
    ("E8ECF4", "38446C"), ("ACB8D0", "242C50"),  # the clouds
    ("E4E8F4", "90A0D0"), ("626C96", "28305C"), ("404870", "181E40"),  # the snow and the rock of the mountains
    ("CEC6B4", "7880A8"), ("AAA296", "5C6490"), ("787270", "404868"), ("545058", "2C3050"), ("241E2E", "100E20"),
)


def main():
    """Writes the palette and the provenance record."""
    os.makedirs(OUTPUT, exist_ok=True)
    image = Image.new("RGBA", (len(COLORS), 2))
    for column, colors in enumerate(COLORS):
        for row, color in enumerate(colors):
            image.putpixel((column, row), (*bytes.fromhex(color), 255))
    image.save(os.path.join(OUTPUT, "palette.png"), optimize=True)
    provenance = {
        "format": "lionengine.provenance",
        "version": 1,
        "source": "generated",
        "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with Pillow 13.0.0: lionengine-examples/src/assets/generate-hours.py, deterministic; the "
                "JSON files are written by hand",
        "model": "none: written by the script, no AI model, no third-party material",
        "date": "2026-12-24",
        "comment": "The day and the night of the example RasterBackgroundExample (ADR-0505): two theme files, their "
                   "background file, and the palette image of the colors of floor/clouds.png, depth/mountains.png and "
                   "depth/pillar.png, 10 by 2 pixels.",
    }
    with open(os.path.join(OUTPUT, "provenance.json"), "w", encoding="utf-8", newline="\n") as file:
        json.dump(provenance, file, indent=2)
        file.write("\n")


if __name__ == "__main__":
    main()
