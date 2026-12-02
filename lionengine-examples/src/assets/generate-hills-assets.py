#!/usr/bin/env python3
"""Writes the level and the images of the example PlatformGameExample (ADR-0151): a Tiled level with its tileset, the
tiles, a sky, a ridge of hills for the parallax background and the hero.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-hills-assets.py

Deterministic: the same files on every run. Needs Pillow (13.0.0 used). The files are packaged with the classes of
lionengine-examples. The sounds of the example are the ones of SoundCheck (examples/audio/sounds).
"""
import json
import math
import os

from PIL import Image, ImageDraw

OUTPUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "main", "resources", "com", "b3dgs",
                      "lionengine", "examples", "composition", "hills")
TILE = 16
WIDTH = 48
HEIGHT = 12
FRAME_WIDTH = 320
FRAME_HEIGHT = 180
RIDGE_HEIGHT = 96

GRASS = 0
DIRT = 1
CRATE = 2
STONE = 3
TILES = 4
OUTLINE = (40, 32, 48, 255)


def tiles():
    """Four 16 by 16 tiles: grass over dirt, dirt, a crate and a stone block, all solid."""
    image = Image.new("RGBA", (TILE * TILES, TILE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    # Grass over dirt.
    draw.rectangle((0, 0, TILE - 1, TILE - 1), fill=(150, 96, 56, 255))
    draw.rectangle((0, 0, TILE - 1, 4), fill=(86, 172, 72, 255))
    for x in range(0, TILE, 3):
        draw.point((x, 5), fill=(86, 172, 72, 255))
    # Dirt with pebbles.
    left = TILE
    draw.rectangle((left, 0, left + TILE - 1, TILE - 1), fill=(150, 96, 56, 255))
    for x, y in ((3, 4), (10, 2), (6, 11), (13, 9)):
        draw.point((left + x, y), fill=(118, 74, 44, 255))
    # Crate.
    left = TILE * 2
    draw.rectangle((left, 0, left + TILE - 1, TILE - 1), fill=(196, 140, 72, 255), outline=OUTLINE)
    draw.line((left + 1, 1, left + TILE - 2, TILE - 2), fill=(150, 100, 48, 255))
    draw.line((left + 1, TILE - 2, left + TILE - 2, 1), fill=(150, 100, 48, 255))
    # Stone block.
    left = TILE * 3
    draw.rectangle((left, 0, left + TILE - 1, TILE - 1), fill=(128, 132, 148, 255), outline=OUTLINE)
    draw.line((left + 1, 7, left + TILE - 2, 7), fill=(96, 100, 116, 255))
    draw.line((left + 7, 1, left + 7, 6), fill=(96, 100, 116, 255))
    draw.line((left + 4, 8, left + 4, TILE - 2), fill=(96, 100, 116, 255))
    return image


def sky():
    """A vertical gradient with a sun, the size of the frame."""
    image = Image.new("RGBA", (FRAME_WIDTH, FRAME_HEIGHT))
    pixels = image.load()
    top = (72, 132, 220)
    bottom = (196, 228, 248)
    for y in range(FRAME_HEIGHT):
        ratio = y / (FRAME_HEIGHT - 1)
        color = tuple(round(a + (b - a) * ratio) for a, b in zip(top, bottom)) + (255,)
        for x in range(FRAME_WIDTH):
            pixels[x, y] = color
    ImageDraw.Draw(image).ellipse((250, 24, 282, 56), fill=(255, 240, 184, 255))
    return image


def ridge():
    """Rolling hills on a transparent background, repeating every frame width."""
    image = Image.new("RGBA", (FRAME_WIDTH, RIDGE_HEIGHT), (0, 0, 0, 0))
    pixels = image.load()
    for x in range(FRAME_WIDTH):
        phase = 2.0 * math.pi * x / FRAME_WIDTH
        top = 40 + 14 * math.sin(phase) + 8 * math.sin(3 * phase + 1.0)
        for y in range(RIDGE_HEIGHT):
            if y >= top:
                shade = (y - top) / (RIDGE_HEIGHT - top + 1)
                pixels[x, y] = (round(96 - 30 * shade), round(156 - 40 * shade), round(112 - 30 * shade), 255)
    return image


def hero():
    """A round hero facing right, 16 by 16 pixels."""
    image = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.ellipse((1, 1, 14, 13), fill=(236, 120, 48, 255), outline=OUTLINE)
    draw.rectangle((9, 4, 11, 7), fill=(255, 255, 255, 255))
    draw.point((11, 5), fill=OUTLINE)
    draw.rectangle((3, 13, 6, 15), fill=OUTLINE)
    draw.rectangle((9, 13, 12, 15), fill=OUTLINE)
    return image


def cells():
    """The tile of each cell, rows from the bottom, None for an empty cell."""
    grid = [[None] * WIDTH for _ in range(HEIGHT)]
    for x in range(WIDTH):
        grid[0][x] = DIRT
        grid[1][x] = GRASS
    # A crate of two by two tiles to jump onto, a floating ledge, and a wall closing the level on the right.
    for x in (14, 15):
        for y in (2, 3):
            grid[y][x] = CRATE
    for x in range(22, 28):
        grid[5][x] = STONE
    for x in (46, 47):
        for y in range(2, HEIGHT):
            grid[y][x] = STONE
    return grid


def level():
    """The Tiled map: one tile layer and one object layer with the start of the hero."""
    return {
        "type": "map", "version": "1.10", "tiledversion": "1.11.0", "orientation": "orthogonal",
        "renderorder": "right-down", "infinite": False, "compressionlevel": -1,
        "width": WIDTH, "height": HEIGHT, "tilewidth": TILE, "tileheight": TILE,
        "nextlayerid": 3, "nextobjectid": 2,
        "layers": [
            {"id": 1, "name": "ground", "type": "tilelayer", "x": 0, "y": 0, "width": WIDTH, "height": HEIGHT,
             "opacity": 1, "visible": True, "data": "DATA"},
            {"id": 2, "name": "objects", "type": "objectgroup", "draworder": "topdown", "x": 0, "y": 0,
             "opacity": 1, "visible": True,
             "objects": [{"id": 1, "name": "start", "type": "player", "x": 3 * TILE, "y": (HEIGHT - 2) * TILE,
                          "width": 0, "height": 0, "point": True, "rotation": 0, "visible": True}]}],
        "tilesets": [{"firstgid": 1, "source": "hills.tsj"}],
    }


def rows():
    """The global tile IDs of the tile layer, one list per map row from the top, 0 for an empty cell."""
    grid = cells()
    return [[0 if grid[row][x] is None else grid[row][x] + 1 for x in range(WIDTH)]
            for row in range(HEIGHT - 1, -1, -1)]


def tileset():
    """The Tiled tileset: every tile solid."""
    solid = [{"name": "collision", "type": "string", "value": "solid"}]
    return {
        "type": "tileset", "version": "1.10", "tiledversion": "1.11.0", "name": "hills", "image": "tiles.png",
        "imagewidth": TILE * TILES, "imageheight": TILE, "tilewidth": TILE, "tileheight": TILE,
        "columns": TILES, "tilecount": TILES, "margin": 0, "spacing": 0,
        "tiles": [{"id": tile, "properties": solid} for tile in range(TILES)],
    }


def write_json(name, content, rows=None):
    """Writes a JSON file; the tile data, if any, one map row per line."""
    text = json.dumps(content, indent=1)
    if rows is not None:
        data = ",\n   ".join(", ".join(str(gid) for gid in row) for row in rows)
        text = text.replace('"DATA"', "[\n   " + data + "]")
    with open(os.path.join(OUTPUT, name), "w", encoding="utf-8", newline="\n") as file:
        file.write(text + "\n")


def main():
    os.makedirs(OUTPUT, exist_ok=True)
    tiles().save(os.path.join(OUTPUT, "tiles.png"))
    sky().save(os.path.join(OUTPUT, "sky.png"))
    ridge().save(os.path.join(OUTPUT, "ridge.png"))
    hero().save(os.path.join(OUTPUT, "hero.png"))
    write_json("hills.tmj", level(), rows())
    write_json("hills.tsj", tileset())


if __name__ == "__main__":
    main()
