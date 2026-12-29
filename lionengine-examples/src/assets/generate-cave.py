#!/usr/bin/env python3
"""Draws the tiles of the cave of CaveExample (ADR-0603): a rock then the floor, 8 by 8 pixels each, as cave.png.

Deterministic: python3 -I generate-cave.py <output folder>. Needs Pillow.
"""

import sys
from pathlib import Path

from PIL import Image

TILE = 8
ROCK = (111, 106, 128)
FLOOR = (154, 143, 136)
JOINT = (95, 88, 96)


def main():
    image = Image.new("RGB", (2 * TILE, TILE))
    for y in range(TILE):
        for x in range(2 * TILE):
            joint = x % TILE == 0 or y == 0
            image.putpixel((x, y), JOINT if joint else ROCK if x < TILE else FLOOR)
    image.save(Path(sys.argv[1]) / "cave.png", optimize=True)


if __name__ == "__main__":
    main()
