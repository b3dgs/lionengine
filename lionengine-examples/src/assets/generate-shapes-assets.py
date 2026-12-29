#!/usr/bin/env python3
"""Writes the images of the examples IsometricMapExample and HexagonalMapExample (ADR-0610, ADR-0616).

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-shapes-assets.py

Deterministic: the same files on every run. Standard library only.

ground.png, 17 tiles of 32 by 24 pixels, each a diamond of 32 by 16 pixels over 8 pixels of earth: a grass, then a road for
each set of the sides it goes to, the tile 1 + north + 2 * east + 4 * south + 8 * west, north up to the right and east down
to the right.
buildings.png, two tiles of 32 by 40 pixels: a house and a tower, standing on the diamond of the bottom of the tile.
hexagons.png, five tiles of 28 by 32 pixels, points up: a grass, a forest, a water, the mark of a way and a deep water.
walker.png, 8 by 14 pixels: a character.
"""
import os
import struct
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
FOLDER = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "examples", "tilemap", "shapes")
DIAMOND_WIDTH = 32
DIAMOND_HEIGHT = 16
EARTH = 8
BUILDING_HEIGHT = 40
HEXAGON_WIDTH = 28
HEXAGON_HEIGHT = 32
HEXAGON_SIDE = 16
ROADS = 16
ROAD_HALF = 0.22

GRASS = (112, 184, 80)
ROAD = (200, 176, 136)
HOUSE = (224, 112, 80)
TOWER = (144, 160, 208)
HEXAGONS = ((128, 192, 96), (64, 128, 64), (64, 128, 208), (240, 208, 96), (40, 88, 168))
HEAD = (240, 224, 64)
BODY = (208, 48, 64)


class Picture:
    """A transparent image to paint."""

    def __init__(self, width, height):
        self.width = width
        self.height = height
        self.rows = [bytearray(width * 4) for _ in range(height)]

    def put(self, x, y, color, darker=0):
        """Paints a pixel, each channel of the color less some value."""
        self.rows[y][x * 4:x * 4 + 4] = bytes([max(0, channel - darker) for channel in color] + [255])

    def write(self, name):
        """Writes the image as a PNG file of 32 bits per pixel."""
        def chunk(kind, data):
            return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

        header = struct.pack(">IIBBBBB", self.width, self.height, 8, 6, 0, 0, 0)
        data = zlib.compress(b"".join(b"\0" + bytes(row) for row in self.rows), 9)
        with open(os.path.join(FOLDER, name), "wb") as file:
            file.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", data) + chunk(b"IEND", b""))


def block(picture, left, top, sides, color):
    """Paints a block: a diamond seen from above, with a darker border, over a side in the light and one in the shade."""
    middle = DIAMOND_WIDTH / 2
    for x in range(DIAMOND_WIDTH):
        half = (middle - abs(x + 0.5 - middle)) * DIAMOND_HEIGHT / DIAMOND_WIDTH
        first = int(DIAMOND_HEIGHT / 2 - half)
        last = DIAMOND_HEIGHT - first
        for y in range(first, last):
            picture.put(left + x, top + y, color, 16 if y in (first, last - 1) else 0)
        for y in range(last, last + sides):
            picture.put(left + x, top + y, color, 32 if x < middle else 64)


def road(picture, left, sides):
    """Paints a road on a block, from the middle of its diamond to each of its sides: 1 north, 2 east, 4 south, 8 west."""
    for y in range(DIAMOND_HEIGHT):
        for x in range(DIAMOND_WIDTH):
            across = (x + 0.5) / DIAMOND_WIDTH - 0.5
            down = (y + 0.5) / DIAMOND_HEIGHT - 0.5
            east = across + down
            north = across - down
            if max(abs(east), abs(north)) >= 0.5:
                continue
            reach = ((1, north, east), (2, east, north), (4, -north, east), (8, -east, north))
            arm = any(sides & side and along > 0 and abs(aside) < ROAD_HALF for side, along, aside in reach)
            if arm or max(abs(east), abs(north)) < ROAD_HALF:
                picture.put(left + x, y, ROAD)


def hexagon(picture, left, color):
    """Paints a hexagon, its points up and down, with a darker border."""
    middle = HEXAGON_WIDTH / 2
    for y in range(HEXAGON_HEIGHT):
        for x in range(HEXAGON_WIDTH):
            slant = abs(x + 0.5 - middle) * (HEXAGON_HEIGHT - HEXAGON_SIDE) / 2 / middle
            border = min(y + 0.5, HEXAGON_HEIGHT - y - 0.5) - slant
            if border >= 0:
                edge = border < 1 or x in (0, HEXAGON_WIDTH - 1)
                picture.put(left + x, y, color, 24 if edge else 0)


def main():
    """Writes the images."""
    os.makedirs(FOLDER, exist_ok=True)
    ground = Picture(DIAMOND_WIDTH * (1 + ROADS), DIAMOND_HEIGHT + EARTH)
    for tile in range(1 + ROADS):
        block(ground, tile * DIAMOND_WIDTH, 0, EARTH, GRASS)
        if tile > 0:
            road(ground, tile * DIAMOND_WIDTH, tile - 1)
    ground.write("ground.png")

    buildings = Picture(DIAMOND_WIDTH * 2, BUILDING_HEIGHT)
    block(buildings, 0, BUILDING_HEIGHT - DIAMOND_HEIGHT * 2, DIAMOND_HEIGHT, HOUSE)
    block(buildings, DIAMOND_WIDTH, 0, BUILDING_HEIGHT - DIAMOND_HEIGHT, TOWER)
    buildings.write("buildings.png")

    hexagons = Picture(HEXAGON_WIDTH * len(HEXAGONS), HEXAGON_HEIGHT)
    for index, color in enumerate(HEXAGONS):
        hexagon(hexagons, index * HEXAGON_WIDTH, color)
    hexagons.write("hexagons.png")

    walker = Picture(8, 14)
    for y in range(7):
        for x in range(8):
            if (x - 3.5) ** 2 + (y - 3) ** 2 <= 12:
                walker.put(x, y, HEAD)
    for y in range(7, 14):
        for x in range(1, 7) if y == 7 else range(8):
            walker.put(x, y, BODY)
    walker.write("walker.png")


if __name__ == "__main__":
    main()
