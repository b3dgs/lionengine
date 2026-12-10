#!/usr/bin/env python3
"""Writes the files of the example TiledWangSetExample (ADR-0319): a Tiled tileset of grass and water whose corner
wang set gives the terrain rules, its image, and a Tiled map of a lake painted with the set.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-wang-assets.py

Deterministic: the same files on every run. Standard library only. The files are drawn and written by this script,
not saved by Tiled: they follow the JSON layout of Tiled 1.11 (a wang set of type corner, its colors, and the wang id
of each tile, 8 colors from the top edge clockwise, 0 for none), so that the example reads what a game reads.

The tileset, 18 tiles of 16 pixels in a grid of 6 by 3: tile k (0 to 15) shows water at its top-right corner when bit
0 of k is set, at its bottom-right corner for bit 1, at its bottom-left corner for bit 2 and at its top-left corner for
bit 3, grass elsewhere; tile 16 is open water with waves (all four corners water, a variant of tile 15) and tile 17
grass with flowers (all four corners grass, a variant of tile 0). The map, 20 by 12 cells, is painted the way the
terrain brush of Tiled paints: each vertex of the grid is grass or water (water inside an ellipse), and each cell takes
the tile of its four corners.
"""
import json
import os
import struct
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
FOLDER = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "examples", "tilemap", "wang")
IMAGE = "shore.png"
TILESET = "shore.tsj"
MAP = "shore.tmj"
TILE = 16
COLUMNS = 6
ROWS = 3
TILES = COLUMNS * ROWS
WIDTH = 20
HEIGHT = 12
FULL_WATER = 15
WAVES = 16
FLOWERS = 17
GRASS_COLOR = 1
WATER_COLOR = 2
# The lake: water at the vertices inside the ellipse, in vertices from the top-left corner of the map.
LAKE_X = 8.0
LAKE_Y = 6.0
LAKE_RADIUS_X = 5.2
LAKE_RADIUS_Y = 3.4

GRASS = (84, 158, 62, 255)
FLOWER = (236, 214, 72, 255)
SAND = (214, 194, 128, 255)
WATER = (52, 104, 196, 255)
WAVE = (120, 168, 232, 255)


def corners(tile):
    """Returns the water of the corners of a tile: top-left, top-right, bottom-left, bottom-right, 1 for water."""
    if tile == WAVES:
        return 1, 1, 1, 1
    if tile == FLOWERS:
        return 0, 0, 0, 0
    return (tile >> 3) & 1, tile & 1, (tile >> 2) & 1, (tile >> 1) & 1


def draw_tile(tile, x, y):
    """Returns the pixel (x, y) of a tile, y down: the water where the corners blend over one half, a sand shore."""
    top_left, top_right, bottom_left, bottom_right = corners(tile)
    u = (x + 0.5) / TILE
    v = (y + 0.5) / TILE
    water = ((1 - u) * (1 - v) * top_left + u * (1 - v) * top_right + (1 - u) * v * bottom_left
             + u * v * bottom_right)
    if water > 0.5:
        if tile == WAVES and y % 6 == 2 and (x + y) % 8 < 4:
            return WAVE
        return WATER
    if water > 0.38:
        return SAND
    if tile == FLOWERS and (x * 5 + y * 3) % 17 == 0:
        return FLOWER
    return GRASS


def png(width, height, pixel):
    """Encodes an RGBA image as a PNG file."""
    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    raw = b"".join(b"\x00" + bytes(channel for x in range(width) for channel in pixel(x, y)) for y in range(height))
    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(raw, 9))
            + chunk(b"IEND", b""))


def image():
    """Returns the tileset image: the tiles in rows of COLUMNS."""
    def pixel(x, y):
        return draw_tile((y // TILE) * COLUMNS + x // TILE, x % TILE, y % TILE)

    return png(COLUMNS * TILE, ROWS * TILE, pixel)


def wang_id(tile):
    """Returns the wang id of a tile: top, top-right, right, bottom-right, bottom, bottom-left, left, top-left."""
    top_left, top_right, bottom_left, bottom_right = (WATER_COLOR if water else GRASS_COLOR
                                                      for water in corners(tile))
    return [0, top_right, 0, bottom_right, 0, bottom_left, 0, top_left]


def tileset():
    """Returns the Tiled tileset with its corner wang set of grass and water."""
    return {
        "type": "tileset", "version": "1.10", "tiledversion": "1.11.0", "name": "shore", "image": IMAGE,
        "imagewidth": COLUMNS * TILE, "imageheight": ROWS * TILE, "tilewidth": TILE, "tileheight": TILE,
        "columns": COLUMNS, "tilecount": TILES, "margin": 0, "spacing": 0,
        "wangsets": [{
            "name": "shore", "class": "", "type": "corner", "tile": FULL_WATER,
            "colors": [
                {"name": "grass", "class": "", "color": "#549e3e", "tile": 0, "probability": 1},
                {"name": "water", "class": "", "color": "#3468c4", "tile": FULL_WATER, "probability": 1}],
            "wangtiles": [{"tileid": tile, "wangid": wang_id(tile)} for tile in range(TILES)]}],
    }


def water(i, j):
    """Tells whether the vertex (i, j) of the grid is water, j from the top."""
    return ((i - LAKE_X) / LAKE_RADIUS_X) ** 2 + ((j - LAKE_Y) / LAKE_RADIUS_Y) ** 2 <= 1


def cell(x, y):
    """Returns the tile of the cell (x, y), y from the top: the tile of its four corners, or a variant."""
    tile = (water(x + 1, y) | water(x + 1, y + 1) << 1 | water(x, y + 1) << 2 | water(x, y) << 3)
    if tile == FULL_WATER and (x * 3 + y * 5) % 7 == 0:
        return WAVES
    if tile == 0 and (x * 5 + y * 3) % 9 == 0:
        return FLOWERS
    return tile


def level():
    """Returns the Tiled map: one tile layer of the lake."""
    return {
        "type": "map", "version": "1.10", "tiledversion": "1.11.0", "orientation": "orthogonal",
        "renderorder": "right-down", "infinite": False, "compressionlevel": -1,
        "width": WIDTH, "height": HEIGHT, "tilewidth": TILE, "tileheight": TILE,
        "nextlayerid": 2, "nextobjectid": 1,
        "layers": [{"id": 1, "name": "ground", "type": "tilelayer", "x": 0, "y": 0, "width": WIDTH,
                    "height": HEIGHT, "opacity": 1, "visible": True, "data": "DATA"}],
        "tilesets": [{"firstgid": 1, "source": TILESET}],
    }


def write_json(name, content, rows=None):
    """Writes a JSON file; the tile data, if any, one map row per line."""
    text = json.dumps(content, indent=1)
    if rows is not None:
        data = ",\n   ".join(", ".join(str(gid) for gid in row) for row in rows)
        text = text.replace('"DATA"', "[\n   " + data + "]")
    with open(os.path.join(FOLDER, name), "w", encoding="utf-8", newline="\n") as file:
        file.write(text + "\n")


def main():
    os.makedirs(FOLDER, exist_ok=True)
    with open(os.path.join(FOLDER, IMAGE), "wb") as file:
        file.write(image())
    write_json(TILESET, tileset())
    write_json(MAP, level(), [[cell(x, y) + 1 for x in range(WIDTH)] for y in range(HEIGHT)])


if __name__ == "__main__":
    main()
