#!/usr/bin/env python3
"""Generates the assets of the Windfall Ridge showcase game, deterministically.

Usage (from the repository root, Python 3 with Pillow):
    python3 -I lionengine-showcase/src/assets/generate-ridge-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/ridge/, with the provenance.json of
each folder:
- tiles/: the ground of each landscape (fields.png, isles.png, bluffs.png) with its tileset file, and the auto-tiling
  rules they share (ground.autotile);
- items/: the catalog of the crops the carts throw (crops.json).

Everything is drawn or written here, without third-party material and without generative model, so the assets share
the license of the repository. Two runs give the same files: the grain comes from fixed seeds and nothing reads a
clock. Each family of files has its function, called by main().
"""
import json
import os
import random
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "ridge")
TILES = os.path.join(ROOT, "tiles")
ITEMS = os.path.join(ROOT, "items")

CLEAR = (0, 0, 0, 0)

# The tilesets: 8 columns by 4 rows of 8 by 8 pixels, the 16 shapes of the soil, then those of the rock. The number
# of a shape tells its neighbors: north 1, east 2, south 4, west 8, set when the neighbor is ground.
TILE = 8
COLUMNS, ROWS = 8, 4
SHAPES = 16
NORTH, EAST, SOUTH, WEST = 1, 2, 4, 8
RULES = "tiles/ground.autotile"
# The bits of the same neighbors in the masks of the engine, which go clockwise from the north, corners included.
MASK = {NORTH: 1, EAST: 4, SOUTH: 16, WEST: 64}

# The colors of the ground of each landscape.
PALETTES = {
    # Midday: warm brown soil under a fresh green grass, pale stone.
    "fields": {
        "soil": (140, 94, 58), "soil_dark": (112, 72, 46), "soil_light": (164, 114, 72), "edge": (78, 48, 34),
        "grass": (98, 184, 68), "grass_light": (152, 222, 92), "grass_dark": (56, 128, 52),
        "rock": (138, 140, 146), "rock_dark": (108, 110, 120), "rock_light": (176, 178, 180), "rock_edge": (72, 74, 86),
    },
    # Golden evening: red soil under a dry golden grass, stone warmed by the low sun.
    "isles": {
        "soil": (150, 84, 58), "soil_dark": (120, 62, 50), "soil_light": (182, 108, 66), "edge": (80, 38, 44),
        "grass": (206, 164, 62), "grass_light": (250, 216, 112), "grass_dark": (146, 104, 44),
        "rock": (150, 122, 122), "rock_dark": (120, 92, 104), "rock_light": (204, 168, 146), "rock_edge": (80, 56, 76),
    },
    # Blue night: slate soil under a teal grass, stone lit by the moon.
    "bluffs": {
        "soil": (68, 70, 104), "soil_dark": (52, 52, 84), "soil_light": (86, 90, 126), "edge": (30, 30, 58),
        "grass": (52, 128, 128), "grass_light": (118, 204, 190), "grass_dark": (32, 84, 98),
        "rock": (96, 108, 146), "rock_dark": (74, 84, 122), "rock_light": (144, 160, 196), "rock_edge": (42, 48, 86),
    },
}

# The crops, in the order of the bar: every number of the rules is an attribute. A crop without "stock" is never used
# up. Angles are degrees, lengths meters, times seconds, speeds meters per second.
ATTRIBUTES = [
    ("kind", "Kind"), ("stock", "Stock"), ("speed", "Speed"), ("radius", "Radius"), ("damage", "Damage"),
    ("push", "Push"), ("wind", "Wind"), ("berries", "Berries"), ("berryRadius", "Berry radius"),
    ("berryDamage", "Berry damage"), ("berryPush", "Berry push"), ("restitution", "Bounce"), ("fuse", "Fuse"),
    ("boreLength", "Bore length"), ("boreSpeed", "Bore speed"), ("boreRadius", "Bore radius"),
]
CROPS = [
    ("apple", "Apple", {"kind": "shell", "speed": 1.0, "radius": 1.5, "damage": 40, "push": 5, "wind": 1.0}),
    ("grapes", "Grapes", {"kind": "cluster", "stock": 3, "speed": 1.0, "radius": 0.75, "damage": 12, "push": 2,
                          "wind": 1.0, "berries": 6, "berryRadius": 0.9, "berryDamage": 16, "berryPush": 3}),
    ("chestnut", "Chestnut", {"kind": "bouncer", "stock": 3, "speed": 0.9, "radius": 1.75, "damage": 50, "push": 6,
                              "wind": 0.6, "restitution": 0.55, "fuse": 3.0}),
    ("carrot", "Carrot", {"kind": "drill", "stock": 2, "speed": 1.1, "radius": 1.25, "damage": 45, "push": 4.5,
                          "wind": 0.5, "boreLength": 3.5, "boreSpeed": 9.0, "boreRadius": 0.3}),
    ("pumpkin", "Pumpkin", {"kind": "shell", "stock": 1, "speed": 0.75, "radius": 3.0, "damage": 80, "push": 7.5,
                            "wind": 0.4}),
    ("clod", "Clod", {"kind": "earth", "stock": 2, "speed": 0.9, "radius": 1.75, "damage": 0, "push": 0,
                      "wind": 0.8}),
    ("bean", "Bean", {"kind": "leap", "stock": 2, "speed": 0.55, "wind": 0}),
]
# The most of a crop a crew holds, and the icons: cells of a sheet, one per crop in the order above.
MAX_STACK = 9
ICONS = "sheets/crops.png"
ICON = 24


def write_text(path, text):
    """Writes a text file with Unix line ends."""
    with open(path, "w", encoding="utf-8", newline="\n") as handle:
        handle.write(text)


def write_json(path, value):
    """Writes a JSON document in the layout of the JSON writer of the engine."""
    write_text(path, json.dumps(value, indent=2) + "\n")


def provenance(folder, comment):
    """Writes the provenance of a folder."""
    write_json(os.path.join(folder, "provenance.json"), {
        "format": "lionengine.provenance",
        "version": 1,
        "source": "generated",
        "author": "LionEngine project",
        "license": "CC0-1.0",
        "tool": "Python 3 with Pillow 13.0.0: lionengine-showcase/src/assets/generate-ridge-assets.py, deterministic "
                "(fixed seeds)",
        "model": "none: drawn and written by the script, no generative model, no third-party material; the script "
                 "itself was written with an AI coding agent",
        "date": "2026-12-28",
        "comment": comment,
    })


def grain(rng, base, dark, light, darks, lights):
    """One tile of a plain color with a few darker and lighter grains, the same on every shape so that they join."""
    pixels = [[base for _ in range(TILE)] for _ in range(TILE)]
    for color, count in ((dark, darks), (light, lights)):
        for _ in range(count):
            pixels[rng.randrange(TILE)][rng.randrange(TILE)] = color
    return pixels


def shaded(pixels, shape, edge):
    """Darkens the open sides of a tile, but the top, which each terrain draws its way."""
    last = TILE - 1
    for i in range(TILE):
        if not shape & EAST:
            pixels[i][last] = edge
        if not shape & WEST:
            pixels[i][0] = edge
        if not shape & SOUTH:
            pixels[last][i] = edge
    return pixels


def rounded(pixels, shape):
    """Clears the pixel of each corner open on both of its sides."""
    last = TILE - 1
    for vertical, horizontal, y, x in ((NORTH, WEST, 0, 0), (NORTH, EAST, 0, last), (SOUTH, WEST, last, 0),
                                       (SOUTH, EAST, last, last)):
        if not shape & vertical and not shape & horizontal:
            pixels[y][x] = None
    return pixels


def soil_tile(palette, shape, base):
    """A tile of soil: grass over a side open to the north, the other open sides darker."""
    pixels = shaded([row[:] for row in base], shape, palette["edge"])
    if not shape & NORTH:
        blades = (3, 2, 3, 4, 2, 3, 4, 2)
        for x in range(TILE):
            pixels[0][x] = palette["grass_light"]
            for y in range(1, blades[x]):
                pixels[y][x] = palette["grass"]
            pixels[blades[x]][x] = palette["grass_dark"]
    return rounded(pixels, shape)


def rock_tile(palette, shape, base):
    """A tile of rock: a lit line on a side open to the north, the other open sides darker."""
    pixels = shaded([row[:] for row in base], shape, palette["rock_edge"])
    if not shape & NORTH:
        for x in range(TILE):
            pixels[0][x] = palette["rock_light"]
    return rounded(pixels, shape)


def rock_base(palette):
    """The plain tile of rock: two courses of blocks, a joint shifted between them."""
    pixels = [[palette["rock"] for _ in range(TILE)] for _ in range(TILE)]
    for x in range(TILE):
        pixels[3][x] = palette["rock_dark"]
        pixels[7][x] = palette["rock_dark"]
    for y in range(4):
        pixels[y][5] = palette["rock_dark"]
        pixels[y + 4][1] = palette["rock_dark"]
    pixels[4][3] = palette["rock_light"]
    pixels[1][2] = palette["rock_light"]
    return pixels


def tileset_image(name, seed):
    """The image of the ground of a landscape."""
    palette = PALETTES[name]
    soil = grain(random.Random(seed), palette["soil"], palette["soil_dark"], palette["soil_light"], 7, 5)
    rock = rock_base(palette)
    image = Image.new("RGBA", (COLUMNS * TILE, ROWS * TILE), CLEAR)
    for tile in range(COLUMNS * ROWS):
        shape = tile % SHAPES
        pixels = soil_tile(palette, shape, soil) if tile < SHAPES else rock_tile(palette, shape, rock)
        for y in range(TILE):
            for x in range(TILE):
                if pixels[y][x] is not None:
                    image.putpixel(((tile % COLUMNS) * TILE + x, (tile // COLUMNS) * TILE + y), pixels[y][x] + (255,))
    return image


def tileset_file(name):
    """The tileset file of a landscape: every tile solid, the rules shared."""
    return {
        "format": "lionengine.tileset",
        "version": 1,
        "image": f"tiles/{name}.png",
        "cellWidth": TILE,
        "cellHeight": TILE,
        "columns": COLUMNS,
        "rows": ROWS,
        "autoTileRules": RULES,
        "tiles": [{"tile": tile, "collision": "solid"} for tile in range(COLUMNS * ROWS)],
    }


def rules_file():
    """The auto-tiling rules: the 16 shapes of the soil and of the rock, each counting the other as its own."""
    care = sum(MASK.values())
    rules = []
    for index, terrain in enumerate(("soil", "rock")):
        for shape in range(SHAPES):
            rules.append({
                "terrain": terrain,
                "neighbors": sum(mask for bit, mask in MASK.items() if shape & bit),
                "care": care,
                "tile": index * SHAPES + shape,
            })
    return {
        "format": "lionengine.autotile",
        "version": 2,
        "comment": "The ground of Windfall Ridge by terrains: the soil, dug by the blasts, and the rock, each counting "
                   "the other as its own; the 16 shapes of each by its neighbors to the north (1), the east (2), the "
                   "south (4) and the west (8).",
        "terrains": [
            {"name": "soil", "tiles": [{"first": 0, "last": SHAPES - 1}], "joins": ["rock"]},
            {"name": "rock", "tiles": [{"first": SHAPES, "last": 2 * SHAPES - 1}], "joins": ["soil"]},
        ],
        "rules": rules,
    }


def tiles():
    """The ground of each landscape: its image, its tileset file and the rules they share."""
    for index, name in enumerate(PALETTES):
        tileset_image(name, 11 + index).save(os.path.join(TILES, f"{name}.png"))
        write_json(os.path.join(TILES, f"{name}.json"), tileset_file(name))
    write_json(os.path.join(ROOT, RULES), rules_file())
    provenance(TILES, "The ground of the three landscapes of the Windfall Ridge showcase game: the fields at midday, "
                      "the isles in a golden evening and the bluffs by night, each 32 tiles of 8 by 8 pixels, the 16 "
                      "shapes of the soil then those of the rock, with its tileset file (every tile solid), and the "
                      "auto-tiling rules they share. Run the script again to regenerate everything.")


def crops():
    """The catalog of the crops the carts throw."""
    items = []
    for index, (key, name, attributes) in enumerate(CROPS):
        items.append({
            "id": key,
            "name": name,
            "category": "crop",
            "maxStack": MAX_STACK,
            "quality": "harvest",
            "attributes": attributes,
            "icon": {"image": ICONS, "x": index * ICON, "y": 0, "width": ICON, "height": ICON},
        })
    write_json(os.path.join(ITEMS, "crops.json"), {
        "format": "lionengine.items",
        "version": 1,
        "comment": "The crops of Windfall Ridge, in the order of the bar: every number of a shot is an attribute read "
                   "by the rules, in meters, seconds and meters per second, the damage in points of health, the speed "
                   "and the wind factors of the shot. A crop without stock is never used up.",
        "qualities": [{"id": "harvest", "name": "Harvest", "color": "#FFFFFF"}],
        "attributes": [{"id": key, "label": label, "color": "#FFFFFF"} for key, label in ATTRIBUTES],
        "descriptionColor": "#A0A0A0",
        "items": items,
    })
    provenance(ITEMS, "The catalog of the seven crops of the Windfall Ridge showcase game (lionengine.items), written "
                      "by the script from its table: the numbers of the shots, and the cell of the icon of each crop. "
                      "Run the script again to regenerate it.")


def main():
    for folder in (TILES, ITEMS):
        os.makedirs(folder, exist_ok=True)
    tiles()
    crops()
    return 0


if __name__ == "__main__":
    sys.exit(main())
