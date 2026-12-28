#!/usr/bin/env python3
"""Writes the source files of the example PackedAtlasExample (ADR-0568): a sheet of four cells, a spark that grows in
the middle of a wide empty cell, its sheet file, and a strip of ground.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-packing-assets.py

Deterministic: the same files on every run. Standard library only. The atlas of these files, atlas.json and
atlas-0.png, is written by the editor command `pack`; PackedAtlasExampleTest compares it with a new one.
"""
import os
import struct
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
FOLDER = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "examples", "packing")
CELL = 32
RADII = (2, 4, 7, 5)
SHEET = """{
  "format": "lionengine.sheet",
  "version": 1,
  "image": "packing/spark.png",
  "cellWidth": 32,
  "cellHeight": 32,
  "animations": {
    "burst": {"frames": [0, 1, 2, 3], "frameDuration": 0.1, "loop": "loop"}
  }
}
"""
PACKING = """{
  "format": "lionengine.packing",
  "version": 1,
  "atlas": "packing/atlas.json",
  "images": ["packing/ground.png"],
  "sheets": ["packing/spark.json"]
}
"""


def spark(x, y):
    """Color of a pixel of the sheet: a diamond in the middle of its cell, brighter inside."""
    radius = RADII[x // CELL]
    distance = abs(x % CELL - CELL // 2) + abs(y - CELL // 2)
    if distance > radius:
        return (0, 0, 0, 0)
    return (255, 240, 160, 255) if distance * 2 <= radius else (240, 144, 32, 255)


def ground(x, y):
    """Color of a pixel of the ground: grass above, stones below."""
    if y < 3:
        return (72, 160, 64, 255)
    return (120, 88, 56, 255) if (x // 4 + y // 4) % 2 else (96, 68, 44, 255)


def png(width, height, color):
    """Encodes an RGBA picture."""
    def chunk(name, data):
        return struct.pack(">I", len(data)) + name + data + struct.pack(">I", zlib.crc32(name + data))

    rows = b"".join(b"\0" + b"".join(bytes(color(x, y)) for x in range(width)) for y in range(height))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(rows, 9)) + chunk(b"IEND", b""))


def main():
    """Writes the files."""
    files = {
        "spark.png": png(CELL * len(RADII), CELL, spark),
        "ground.png": png(64, 12, ground),
        "spark.json": SHEET.encode("ascii"),
        "stage.json": PACKING.encode("ascii"),
    }
    os.makedirs(FOLDER, exist_ok=True)
    for name, data in files.items():
        with open(os.path.join(FOLDER, name), "wb") as file:
            file.write(data)


if __name__ == "__main__":
    main()
