#!/usr/bin/env python3
"""Generates the assets of the Bog and Bone showcase game (the tiles, the two maps, the unit and building sheets with
their team-color templates, the cursor, the selection marks, the panel and its icons, the title, the menu picture, the
font, the sounds and the music), deterministically.

Usage (from the repository root, Python 3 with Pillow, and ffmpeg with libvorbis for the music):
    python3 -I lionengine-showcase/src/assets/generate-bog-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/bog/: images/*.png, sheets/*.json,
levels/<tileset>.png with levels/<tileset>.tsj for the four tilesets ground, water, mountains and forest, the
auto-tiling rules levels/<layer>.autotile and the maps levels/crossing.tmj and levels/barrows.tmj, fonts/proportional.*, sounds/*.wav and sounds/*.ogg. Everything is drawn,
laid out or synthesized here, without third-party material and without a generative image or audio model.

A drowned marsh at dusk between a goblin bog town and a skeleton barrow (ADR-0272): peat browns, olive and moss
greens, black water, grey stone and bone white; the team colors are the only bright colors. The maps are 64 by 64
cells of 16 pixels in four tile layers, each over its own tileset (ADR-0291, ADR-0295, ADR-0296): "ground"
(always full), "water" (47 shapes, each in 4 frames of 0.25 s), "mountains" and "forest" (47 shapes each, one tree a
cell); each tileset numbers its tiles from 0. A shape is the look of a filled cell from its 8 neighbours, a corner counted only beside two filled sides; the
border of a filled cell is drawn inside it, over the ground. The rules files give the tile of each shape, the same
rules this script auto-tiles the maps with, so the game auto-tiling them again at load changes nothing. Every map is
fair by a half turn: the cell (x, y) is the cell (63 - x, 63 - y).

The units and the buildings are drawn part by part and lit from the top left by shading.py of the same folder, their
team parts in one key color that the templates "side1" and "side2" of their sheet definitions map, every light level
of it, to crimson and azure. The font is the proportional font of the examples, written by the font script of
lionengine-examples; the tone shapes of the sounds come from the Pearl Puff script.
"""
import importlib.util
import json
import math
import os
import random
import struct
import subprocess
import sys
import wave

from PIL import Image, ImageDraw

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "bog")
IMAGES = os.path.join(ROOT, "images")
SHEETS = os.path.join(ROOT, "sheets")
LEVELS = os.path.join(ROOT, "levels")
SOUNDS = os.path.join(ROOT, "sounds")
FONTS = os.path.join(ROOT, "fonts")
FONT_SCRIPT = os.path.join(HERE, "..", "..", "..", "lionengine-examples", "src", "assets", "generate-font-assets.py")


def load(path):
    """Loads another generator script as a module."""
    name = os.path.basename(path).replace("-", "_").replace(".py", "")
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


SHADING = load(os.path.join(HERE, "shading.py"))
REEF = load(os.path.join(HERE, "generate-reef-assets.py"))
RALLY = load(os.path.join(HERE, "generate-assets.py"))
note, sweep, mix, melody = REEF.note, REEF.sweep, REEF.mix, REEF.melody
Lit = SHADING.Lit

TILE = 16
SIZE = 64
HALF = SIZE // 2
FRAME = 24
RATE = 22050
DATE = "2026-12-08"

CLEAR = (0, 0, 0, 0)
OUTLINE = (16, 14, 18, 255)
WHITE = (255, 255, 255, 255)
# The marsh at dusk.
GRASS = (78, 90, 50, 255)
GRASS_DARK = (62, 74, 44, 255)
GRASS_LIGHT = (98, 108, 60, 255)
MOSS = (62, 92, 56, 255)
MOSS_DARK = (46, 72, 46, 255)
MOSS_LIGHT = (86, 116, 66, 255)
MUD = (86, 76, 50, 255)
MUD_DARK = (72, 62, 42, 255)
MUD_LIGHT = (104, 92, 60, 255)
PEAT = (68, 58, 40, 255)
PEAT_DARK = (56, 46, 34, 255)
PEAT_LIGHT = (82, 70, 48, 255)
REED = (132, 128, 70, 255)
REED_DARK = (96, 94, 54, 255)
WATER = (22, 30, 34, 255)
WATER_DEEP = (14, 20, 24, 255)
WATER_LIGHT = (46, 62, 64, 255)
WATER_GLINT = (92, 110, 104, 255)
BANK = (52, 44, 34, 255)
FOAM = (118, 132, 114, 255)
STONE = (98, 96, 102, 255)
STONE_DARK = (62, 60, 68, 255)
STONE_LIGHT = (140, 136, 134, 255)
LEAF = (40, 66, 42, 255)
LEAF_DARK = (26, 46, 32, 255)
LEAF_LIGHT = (66, 98, 56, 255)
BARK = (66, 50, 38, 255)
BONE = (222, 214, 190, 255)
BONE_DARK = (160, 152, 128, 255)
CAVITY = (36, 30, 38, 255)
GOBLIN = (104, 136, 62, 255)
GOBLIN_DARK = (74, 100, 50, 255)
EYE = (236, 206, 72, 255)
EMBER = (226, 92, 40, 255)
LEATHER = (102, 74, 50, 255)
WOOD = (110, 82, 54, 255)
IRON = (116, 122, 132, 255)
IRON_LIGHT = (176, 182, 190, 255)
RUST = (126, 84, 56, 255)
THATCH = (126, 104, 58, 255)
THATCH_DARK = (96, 78, 44, 255)
WALL = (104, 84, 62, 255)
SLATE = (64, 66, 78, 255)
GOLD = (232, 186, 72, 255)
GOLD_LIGHT = (255, 232, 150, 255)
# The key color of the team parts, mapped by the templates; and the two team colors (ADR-0272, "Sides").
TEAM = (200, 40, 200, 255)
CRIMSON = (0xB0, 0x24, 0x24, 255)
AZURE = (0x30, 0x70, 0xC8, 255)

# The light of the marsh: low and warm from the top left, cold violet shadows.
DUSK = SHADING.Light(glow=(255, 214, 170), dusk=(0.62, 0.64, 0.86), gains=(0.2, 0.38, 0.6))


def canvas(width, height=None, color=CLEAR):
    """A new image, transparent by default."""
    return Image.new("RGBA", (width, height or width), color)


def lit(width, height=None, **options):
    """A canvas lit by the light of the marsh, on which a picture is drawn part by part (see shading.py)."""
    options.setdefault("selout", 0)
    return Lit(width, height or width, DUSK, OUTLINE, **options)


def hexa(color):
    """A color as #RRGGBB."""
    return "#%02X%02X%02X" % color[:3]


def templates():
    """The two team templates of a sheet: every light level of the key color to the same level of the color of each
    side."""
    result = {}
    for name, target in (("side1", CRIMSON), ("side2", AZURE)):
        entries = SHADING.template(DUSK, {TEAM[:3]: target[:3]})
        result[name] = {hexa(source): hexa(color) for source, color in sorted(entries.items())}
    return result


def write_json(folder, name, value):
    """Writes a definition file."""
    with open(os.path.join(folder, name), "w", encoding="utf-8", newline="\n") as out:
        json.dump(value, out, indent=2)
        out.write("\n")


def provenance(folder, comment, music=False, lit_art=False, license_id="CC0-1.0", tool=None):
    """Writes the provenance record of a folder."""
    used = "Python 3 with Pillow 13.0.0"
    if music:
        used += ", and ffmpeg 6.1.1 with libvorbis for the music"
    used += ": lionengine-showcase/src/assets/generate-bog-assets.py"
    if lit_art:
        used += " with shading.py of the same folder"
    write_json(folder, "provenance.json", {
        "format": "lionengine.provenance", "version": 1, "source": "generated", "author": "LionEngine project",
        "license": license_id,
        "tool": (tool or used) + ", deterministic (fixed seeds)",
        "model": "none: drawn, laid out and synthesized by the script, no generative image or audio model, no "
                 "third-party material; the script itself was written with an AI coding agent",
        "date": DATE,
        "comment": comment + " Run the script again to regenerate everything."})


# --- Shapes of the auto-tiling ----------------------------------------------------------------------------------------

NORTH, NORTH_EAST, EAST, SOUTH_EAST, SOUTH, SOUTH_WEST, WEST, NORTH_WEST = (1 << bit for bit in range(8))
SIDES = NORTH | EAST | SOUTH | WEST
# The neighbours of a cell by bit, Y up: north is (x, y + 1).
NEIGHBOURS = ((0, 1), (1, 1), (1, 0), (1, -1), (0, -1), (-1, -1), (-1, 0), (-1, 1))


def shape(mask):
    """The shape of a mask: its sides, and each corner whose two sides are set."""
    result = mask & SIDES
    for corner in range(1, 8, 2):
        sides = 1 << (corner - 1) | 1 << ((corner + 1) % 8)
        if mask & sides == sides and mask & 1 << corner:
            result |= 1 << corner
    return result


SHAPES = [mask for mask in range(256) if shape(mask) == mask]
assert len(SHAPES) == 47
SHAPE_INDEX = {mask: index for index, mask in enumerate(SHAPES)}


def care(mask):
    """The neighbours that matter for a shape: the four sides and the corners whose two sides it has."""
    return shape(mask | ~SIDES & 0xFF) | SIDES


def rules(base, comment):
    """The auto-tiling rules of a layer: one rule per shape, its tile base + rank of the shape (lionengine.autotile,
    ADR-0032); together they cover the 256 masks, each matching exactly one rule."""
    entries = [{"neighbors": mask, "care": care(mask), "tile": base + index} for index, mask in enumerate(SHAPES)]
    for mask in range(256):
        matches = [entry for entry in entries if mask & entry["care"] == entry["neighbors"] & entry["care"]]
        assert len(matches) == 1 and matches[0]["tile"] == base + SHAPE_INDEX[shape(mask)]
    return {"format": "lionengine.autotile", "version": 1, "comment": comment, "rules": entries}


def ground_rules(comment):
    """The auto-tiling rules of the ground, by terrains (lionengine.autotile version 2, ADR-0318): the mud (its plain
    tiles, its puddles and its 47 shapes) and the peat (its plain tiles and its 47 shapes), each counting the other as
    its own; the plain tiles and the puddles are variants of the first plain tile, which the full shape gives; each
    terrain takes the 47 rules of the shapes, its own tiles."""
    terrains = [{"name": "mud", "tiles": [{"first": MUD_TILES[0], "last": MUD_TILES[-1]},
                                          {"first": PUDDLE_TILES[0], "last": PUDDLE_TILES[-1]},
                                          {"first": MUD_EDGE, "last": MUD_EDGE + SHAPE_COUNT - 1}], "joins": ["peat"]},
                {"name": "peat", "tiles": [{"first": PEAT_TILES[0], "last": PEAT_TILES[-1]},
                                           {"first": PEAT_EDGE, "last": PEAT_EDGE + SHAPE_COUNT - 1}],
                 "joins": ["mud"]}]
    variants = [{"tile": MUD_TILES[0], "variants": list(MUD_TILES[1:] + PUDDLE_TILES)},
                {"tile": PEAT_TILES[0], "variants": list(PEAT_TILES[1:])}]
    entries = []
    for name, edge, plain in (("mud", MUD_EDGE, MUD_TILES[0]), ("peat", PEAT_EDGE, PEAT_TILES[0])):
        for entry in rules(edge, comment)["rules"]:
            full = entry["tile"] == edge + SHAPE_COUNT - 1
            entries.append({"terrain": name, "neighbors": entry["neighbors"], "care": entry["care"],
                            "tile": plain if full else entry["tile"]})
    return {"format": "lionengine.autotile", "version": 2, "comment": comment, "terrains": terrains,
            "variants": variants, "rules": entries}


def depth(mask, x, y, margin, radius):
    """How deep a pixel lies inside the filled part of a cell of a shape, in pixels, negative outside. The part
    leaves a margin on each open side, its outer corners rounded, and a quarter disc of the margin open at each corner
    whose two sides are filled but not the corner itself; so a part meets its neighbours at their common edges."""
    px, py = x + 0.5, y + 0.5
    inner = TILE - margin
    near = []
    if not mask & NORTH:
        near.append(py - margin)
    if not mask & SOUTH:
        near.append(inner - py)
    if not mask & WEST:
        near.append(px - margin)
    if not mask & EAST:
        near.append(inner - px)
    value = min(near) if near else float(TILE)
    corners = ((NORTH, WEST, NORTH_WEST, 0.0, 0.0), (NORTH, EAST, NORTH_EAST, TILE, 0.0),
               (SOUTH, EAST, SOUTH_EAST, TILE, TILE), (SOUTH, WEST, SOUTH_WEST, 0.0, TILE))
    for first, second, diagonal, cx, cy in corners:
        if not mask & first and not mask & second:
            ox = margin + radius if cx == 0.0 else inner - radius
            oy = margin + radius if cy == 0.0 else inner - radius
            inside_x = px < ox if cx == 0.0 else px > ox
            inside_y = py < oy if cy == 0.0 else py > oy
            if inside_x and inside_y:
                value = min(value, radius - math.hypot(px - ox, py - oy))
        elif mask & first and mask & second and not mask & diagonal:
            value = min(value, math.hypot(px - cx, py - cy) - margin)
    return value


# --- Tiles ------------------------------------------------------------------------------------------------------------

# Four tilesets, each numbering its tiles from 0 (ADR-0296): the ground in 8 columns, the others in 16.
COLUMNS = 16
GROUND_COLUMNS = 8
GROUND = 0
GROUND_TILES = 16
# After the ground: the stumps of the felled trees (batch 2), then the rubble (batch 4): of a 2 by 2 footprint
# (4 tiles) and of a 3 by 3 footprint (9 tiles), each by rows from the top.
STUMP_BASE = 16
STUMPS = 2
SMALL_RUBBLE = STUMP_BASE + STUMPS
LARGE_RUBBLE = SMALL_RUBBLE + 4
# Then, from the fifth row, the 47 shapes of the mud with the grass at its open sides, and from the eleventh row the 47
# shapes of the peat (ADR-0314): a cell of dirt (mud, a puddle or peat) takes the shape of its neighbours of dirt, the
# water lying over mud, the grass of its other neighbours growing over its edge; the full shape keeps its own tile, by
# the terrains of the rules of the ground (ADR-0318).
MUD_EDGE = 32
PEAT_EDGE = 80
GROUND_COUNT = PEAT_EDGE + 47
# The water: the 47 shapes of each of its 4 frames, one frame after the other.
WATER_FRAMES = 4
FRAME_SLOTS = 47
WATER_MILLIS = 250
WATER_COUNT = WATER_FRAMES * FRAME_SLOTS
SHAPE_COUNT = 47
# Ground tiles: grass, mud, peat, moss, then grass with reeds and mud with a puddle.
GRASS_TILES = (0, 1, 2, 3)
MUD_TILES = (4, 5, 6, 7)
PEAT_TILES = (8, 9)
MOSS_TILES = (10, 11)
REED_TILES = (12, 13)
PUDDLE_TILES = (14, 15)


def water_tile(shape_index, frame):
    """The index of a frame of the water tile of a shape, in the tileset of the water."""
    return frame * FRAME_SLOTS + shape_index


def speckle(image, seed, colors, density):
    """Scatters single pixels of a few colors over an image: the grain of the ground."""
    rng = random.Random(seed)
    pixels = image.load()
    for y in range(image.height):
        for x in range(image.width):
            if rng.random() < density:
                pixels[x, y] = rng.choice(colors)


def ground_tile(index):
    """A ground tile, seamless: grass, mud, peat or moss in variants, grass with reeds, mud with a puddle."""
    rng = random.Random(1000 + index)
    if index in GRASS_TILES or index in REED_TILES:
        base, dark, light = GRASS, GRASS_DARK, GRASS_LIGHT
    elif index in MUD_TILES or index in PUDDLE_TILES:
        base, dark, light = MUD, MUD_DARK, MUD_LIGHT
    elif index in PEAT_TILES:
        base, dark, light = PEAT, PEAT_DARK, PEAT_LIGHT
    else:
        base, dark, light = MOSS, MOSS_DARK, MOSS_LIGHT
    image = canvas(TILE, color=base)
    speckle(image, 2000 + index, (dark, dark, light), 0.22)
    draw = ImageDraw.Draw(image)
    if index in GRASS_TILES:
        for _ in range(5):
            x, y = rng.randrange(1, TILE - 1), rng.randrange(2, TILE - 1)
            draw.line([(x, y), (x, y - 1)], fill=light)
            draw.point((x + 1, y), fill=dark)
    elif index in MUD_TILES:
        for _ in range(2):
            x, y = rng.randrange(2, TILE - 3), rng.randrange(2, TILE - 3)
            draw.point((x, y), fill=STONE_DARK)
            draw.point((x + 1, y), fill=STONE)
    elif index in PEAT_TILES:
        for _ in range(3):
            x, y = rng.randrange(1, TILE - 4), rng.randrange(2, TILE - 2)
            draw.line([(x, y), (x + 2, y)], fill=dark)
    elif index in MOSS_TILES:
        for _ in range(4):
            x, y = rng.randrange(1, TILE - 2), rng.randrange(1, TILE - 2)
            draw.rectangle([x, y, x + 1, y + 1], fill=light)
    elif index in REED_TILES:
        for stalk in range(4 + index % 2):
            x = 2 + stalk * 3 + rng.randrange(0, 2)
            top = rng.randrange(3, 7)
            draw.line([(x, 13), (x, top)], fill=REED_DARK)
            draw.point((x, top), fill=REED)
            draw.point((x, top + 1), fill=PEAT_LIGHT)
    else:
        left = 2 + index % 2 * 3
        draw.polygon([(left, 8), (left + 3, 5), (left + 8, 6), (left + 10, 9), (left + 6, 11), (left + 1, 10)],
                     fill=WATER)
        draw.line([(left + 3, 7), (left + 6, 7)], fill=WATER_LIGHT)
        draw.line([(left + 1, 10), (left + 6, 11)], fill=BANK)
    return image


def fringe(x, y):
    """How far the edge of the grass over the dirt waves at a pixel, in pixels: periodic over a tile, so that the edges
    of two neighbours meet."""
    return 0.8 * math.sin(math.tau * x / 8.0 + 0.7) + 0.6 * math.sin(math.tau * y / 8.0 + 1.9)


def edge_tile(base, mask):
    """A cell of dirt (the ground tile base, mud or peat) of a shape: the grass of the open sides grows over its edge,
    wavy, a dark lip where the dirt starts and a few blades of grass leaning into it."""
    image = ground_tile(base).copy()
    grass = ground_tile(GRASS_TILES[0])
    dark = MUD_DARK if base in MUD_TILES else PEAT_DARK
    pixels = image.load()
    lawn = grass.load()
    rng = random.Random(9000 + base * 64 + SHAPE_INDEX[mask])
    for y in range(TILE):
        for x in range(TILE):
            inside = depth(mask, x, y, 4, 4) - fringe(x, y)
            if inside <= 0.0:
                pixels[x, y] = lawn[x, y]
            elif inside < 1.0:
                pixels[x, y] = dark
    draw = ImageDraw.Draw(image)
    for _ in range(10):
        x, y = rng.randrange(0, TILE), rng.randrange(1, TILE)
        inside = depth(mask, x, y, 4, 4) - fringe(x, y)
        if 0.5 < inside < 2.5:
            draw.line([(x, y), (x, y - 1)], fill=GRASS_LIGHT)
    return image


def is_dirt(tile):
    """Tells whether a ground tile is dirt: mud, a puddle or peat, plain or of a shape."""
    return tile in MUD_TILES or tile in PUDDLE_TILES or tile in PEAT_TILES or MUD_EDGE <= tile < GROUND_COUNT


def stump_tile(index):
    """A stump where a tree was felled, on the moss: the cut trunk with its pale face and rings, chips around it."""
    image = ground_tile(MOSS_TILES[index % len(MOSS_TILES)])
    rng = random.Random(1500 + index)
    cell = lit(TILE)
    trunk = cell.part(depth=2, cast=1)
    left = 4 + index
    trunk.rectangle([left, 7, left + 6, 12], fill=BARK)
    trunk.ellipse([left, 10, left + 6, 14], fill=BARK)
    face = cell.flat()
    face.ellipse([left, 5, left + 6, 9], fill=WOOD)
    face.ellipse([left + 2, 6, left + 4, 8], outline=BARK)
    face.point((left + 3, 7), fill=THATCH_DARK)
    roots = cell.paint()
    roots.line([(left - 1, 13), (left + 1, 12)], fill=BARK)
    roots.line([(left + 6, 12), (left + 8, 13)], fill=BARK)
    cell.outline(OUTLINE)
    image.alpha_composite(cell.image())
    draw = ImageDraw.Draw(image)
    for _ in range(4):
        x, y = rng.randrange(1, TILE - 1), rng.randrange(10, TILE - 1)
        draw.point((x, y), fill=THATCH)
    return image


def rubble(size):
    """The rubble of a fallen building of a footprint of size by size cells, over the grass: a scorched patch, broken
    beams, heaps of stones and ash; cut into its tiles by rows from the top."""
    side = size * TILE
    image = canvas(side, color=GRASS)
    speckle(image, 8000 + size, (GRASS_DARK, GRASS_DARK, GRASS_LIGHT), 0.22)
    rng = random.Random(8100 + size)
    cell = lit(side)
    ash = cell.paint()
    ash.ellipse([2, 2, side - 3, side - 3], fill=(48, 42, 40, 255))
    stones = cell.part(depth=2, cast=1)
    for _ in range(size * 5):
        x, y = rng.randrange(2, side - 6), rng.randrange(2, side - 6)
        stones.ellipse([x, y, x + rng.randrange(3, 6), y + rng.randrange(2, 5)], fill=rng.choice((STONE, STONE_DARK)))
    beams = cell.part(depth=1, cast=1)
    for _ in range(size + 1):
        x, y = rng.randrange(2, side - 12), rng.randrange(4, side - 4)
        beams.line([(x, y), (x + rng.randrange(6, 12), y + rng.randrange(-4, 5))], fill=BARK, width=2)
    embers = cell.flat()
    for _ in range(size * 2):
        embers.point((rng.randrange(4, side - 4), rng.randrange(4, side - 4)), fill=EMBER)
    cell.outline(OUTLINE)
    image.alpha_composite(cell.image())
    return [image.crop((column * TILE, row * TILE, (column + 1) * TILE, (row + 1) * TILE))
            for row in range(size) for column in range(size)]


def water_tile_image(mask, frame):
    """A frame of the water of a shape: black water with ripples that drift across the frames, a wet dark bank and a
    line of foam at its edge; the ground shows around it."""
    image = canvas(TILE)
    pixels = image.load()
    for y in range(TILE):
        for x in range(TILE):
            inside = depth(mask, x, y, 5, 5)
            if inside <= 0.0:
                continue
            if inside < 1.0:
                pixels[x, y] = FOAM
            elif inside < 2.0:
                pixels[x, y] = BANK
            elif inside < 3.0:
                pixels[x, y] = WATER_DEEP
            else:
                wave_value = math.sin(math.tau * (x + 4 * frame) / TILE + math.tau * 2 * y / TILE)
                ripple = math.sin(math.tau * (x - 4 * frame) / TILE * 2 + math.tau * y / TILE * 3)
                if wave_value > 0.86:
                    pixels[x, y] = WATER_GLINT if ripple > 0.3 else WATER_LIGHT
                elif wave_value < -0.7:
                    pixels[x, y] = WATER_DEEP
                else:
                    pixels[x, y] = WATER
    return image


def crag_tile(mask, seed):
    """Crags: a mass of grey stone set with boulders, lit from the top left, cracked, darker at its foot, with a dark
    outline on its open sides; the mass has no edge where its neighbours are crags too."""
    cell = lit(TILE)
    cell.part(depth=3, cast=1, closed=False)
    pixels = cell.layer().load()
    for y in range(TILE):
        for x in range(TILE):
            if depth(mask, x, y, 2, 4) > 0.0:
                pixels[x, y] = STONE
    rng = random.Random(seed)
    for _ in range(3):
        cx, cy, radius = rng.uniform(3.0, 13.0), rng.uniform(3.0, 12.0), rng.uniform(2.2, 3.6)
        draw = cell.part(depth=2, cast=1)
        layer = cell.layer().load()
        for y in range(TILE):
            for x in range(TILE):
                if math.hypot(x + 0.5 - cx, y + 0.5 - cy) < radius and depth(mask, x, y, 2, 4) > 1.0:
                    layer[x, y] = STONE_LIGHT if rng.random() < 0.15 else STONE
    draw = cell.paint()
    for _ in range(3):
        x, y = rng.randrange(2, TILE - 3), rng.randrange(2, TILE - 3)
        if depth(mask, x, y, 2, 4) > 2.0:
            draw.line([(x, y), (x + rng.choice((-1, 1)), y + 2)], fill=STONE_DARK)
    cell.grain(seed + 1, 0.18)
    image = cell.image()
    out = image.load()
    for y in range(TILE):
        for x in range(TILE):
            inside = depth(mask, x, y, 2, 4)
            if 0.0 < inside < 1.0:
                out[x, y] = OUTLINE
            elif inside >= 1.0 and not mask & SOUTH and y >= TILE - 5:
                red, green, blue, alpha = out[x, y]
                out[x, y] = (int(red * 0.72), int(green * 0.72), int(blue * 0.8), alpha)
    return image


# The forest is drawn from 9 pieces (ADR-0314): the inside of a forest and its 8 borders, north, north-east, east,
# south-east, south, south-west, west and north-west. A piece is a cell of canopy whose open sides (no tree beyond them)
# end it: rounded crowns lit at the north and the west, shaded at the east, the trunks and their shadow under the crowns
# at the south. Each quarter of a cell of a shape is the same quarter of the piece of its two sides, so the 47 shapes of
# the auto-tiling are made of the 9 pieces, and a lone tree is the four corners.
LEAF_GLOW = (94, 128, 70, 255)
# The crowns of a cell, (x, y, radius) in pixels, the northern first, the southern drawn over them: one in the middle
# of the cell and one at each corner, shared with the cells around (the canopy repeats every 16 pixels).
CROWNS = ((0.0, 0.0, 5.6), (16.0, 0.0, 5.6), (8.0, 7.5, 7.4), (0.0, 16.0, 5.6), (16.0, 16.0, 5.6))
# The margin of the canopy from each open side, in pixels: north, east, south (the trunks show), west.
CANOPY_MARGINS = (1.0, 1.0, 5.0, 1.0)
CANOPY_RADIUS = 5.5
LEAF_BANDS = (LEAF_DARK, LEAF, LEAF_LIGHT, LEAF_GLOW)


def canopy_inset(opened, x, y):
    """How deep a pixel lies inside the canopy of a piece, in pixels, negative outside; opened is the tuple of the open
    sides (north, east, south, west). The edge bulges with the crowns and dips between two trees; a corner whose two
    sides are open is rounded."""
    px, py = x + 0.5, y + 0.5
    north, east, south, west = opened
    top, right, bottom, left = CANOPY_MARGINS
    dip_x = 1.0 * (1.0 - math.cos(math.tau * (px - 8.0) / TILE))
    dip_y = 1.0 * (1.0 - math.cos(math.tau * (py - 7.5) / TILE))
    near = []
    if north:
        near.append(py - top - dip_x)
    if south:
        near.append(TILE - bottom - py - dip_x * 0.6)
    if west:
        near.append(px - left - dip_y)
    if east:
        near.append(TILE - right - px - dip_y)
    value = min(near) if near else float(TILE)
    for vertical, horizontal, oy, ox in ((north, west, top, left), (north, east, top, TILE - right),
                                         (south, east, TILE - bottom, TILE - right), (south, west, TILE - bottom, left)):
        if vertical and horizontal:
            cx = ox + CANOPY_RADIUS if ox < TILE / 2 else ox - CANOPY_RADIUS
            cy = oy + CANOPY_RADIUS if oy < TILE / 2 else oy - CANOPY_RADIUS
            beyond_x = px < cx if ox < TILE / 2 else px > cx
            beyond_y = py < cy if oy < TILE / 2 else py > cy
            if beyond_x and beyond_y:
                value = min(value, CANOPY_RADIUS - math.hypot(px - cx, py - cy))
    return value


def leaf_band(x, y):
    """The band of light of a pixel of the canopy, 0 (dark) to 3 (glow), and whether it lies on the shaded rim of its
    crown: the southern crown under the pixel, lit from the top left."""
    px, py = x + 0.5, y + 0.5
    found = None
    for cx, cy, radius in CROWNS:
        distance = math.hypot(px - cx, py - cy)
        if distance < radius:
            found = (cx, cy, radius, distance)
    if found is None:
        return 1, False
    cx, cy, radius, distance = found
    light = (-(px - cx) - (py - cy)) / (radius * math.sqrt(2.0))
    value = 0.6 * light + 0.45 * (1.0 - distance / radius) - 0.1
    band = 3 if value > 0.5 else 2 if value > 0.22 else 1 if value > -0.12 else 0
    rim = distance / radius > 0.84 and light < 0.1
    return band, rim


def forest_piece(opened):
    """A piece of the forest of its open sides (north, east, south, west): the canopy, its rim and outline at the open
    sides, the trunks and their shadow under an open south."""
    image = canvas(TILE)
    pixels = image.load()
    grain = random.Random(4000)
    noise = [[grain.random() for _ in range(TILE)] for _ in range(TILE)]
    north, east, south, west = opened
    if south:
        draw = ImageDraw.Draw(image)
        draw.ellipse([2, 12, 13, 16], fill=(12, 16, 14, 90))
        draw.rectangle([7, 9, 8, 14], fill=BARK)
        draw.line([(8, 9), (8, 14)], fill=(48, 36, 28, 255))
        draw.point((6, 14), fill=BARK)
        draw.point((9, 14), fill=(48, 36, 28, 255))
    for y in range(TILE):
        for x in range(TILE):
            inside = canopy_inset(opened, x, y)
            if inside <= 0.0:
                continue
            band, rim = leaf_band(x, y)
            if rim:
                band = 0
            elif noise[y][x] < 0.1:
                band = min(3, band + 1)
            elif noise[y][x] > 0.92:
                band = max(0, band - 1)
            if inside < 2.0:
                lit_side = (north and y < TILE // 2) or (west and x < TILE // 2)
                band = min(3, band + 1) if lit_side else max(0, band - 1)
            pixels[x, y] = OUTLINE if inside < 1.0 else LEAF_BANDS[band]
    return image


def forest_tile(mask):
    """A forest cell of a shape: each quarter the same quarter of the piece of the two sides of that quarter, open
    where the neighbour on that side holds no tree."""
    opened = (not mask & NORTH, not mask & EAST, not mask & SOUTH, not mask & WEST)
    half = TILE // 2
    image = canvas(TILE)
    for qx, qy, sides in ((0, 0, (True, False, False, True)), (half, 0, (True, True, False, False)),
                          (half, half, (False, True, True, False)), (0, half, (False, False, True, True))):
        piece = forest_piece(tuple(open_side and kept for open_side, kept in zip(opened, sides)))
        image.alpha_composite(piece.crop((qx, qy, qx + half, qy + half)), (qx, qy))
    return image


def sheet(columns, count, tiles):
    """A tileset image of count tiles of 16 by 16 in a number of columns, the tiles from the top left by rows."""
    image = canvas(columns * TILE, -(-count // columns) * TILE)
    for index, tile in tiles:
        image.alpha_composite(tile, ((index % columns) * TILE, (index // columns) * TILE))
    return image


def ground_image():
    """The tileset of the ground: 8 columns by 16 rows, the ground, the stumps and the rubble of a 2 by 2 and a 3 by 3
    footprint, then the 47 shapes of the mud and of the peat with the grass at their open sides."""
    tiles = [(GROUND + index, ground_tile(index)) for index in range(GROUND_TILES)]
    tiles += [(STUMP_BASE + index, stump_tile(index)) for index in range(STUMPS)]
    for base, size in ((SMALL_RUBBLE, 2), (LARGE_RUBBLE, 3)):
        tiles += [(base + index, tile) for index, tile in enumerate(rubble(size))]
    for edge, base in ((MUD_EDGE, MUD_TILES[0]), (PEAT_EDGE, PEAT_TILES[0])):
        tiles += [(edge + rank, edge_tile(base, mask)) for rank, mask in enumerate(SHAPES)]
    return sheet(GROUND_COLUMNS, GROUND_COUNT, tiles)


def water_image():
    """The tileset of the water: the 47 shapes of its first frame, then of each other frame, 16 columns."""
    return sheet(COLUMNS, WATER_COUNT, [(water_tile(rank, frame), water_tile_image(mask, frame))
                                        for rank, mask in enumerate(SHAPES) for frame in range(WATER_FRAMES)])


def mountains_image():
    """The tileset of the crags: the 47 shapes, 16 columns."""
    return sheet(COLUMNS, SHAPE_COUNT, [(rank, crag_tile(mask, 3000 + rank)) for rank, mask in enumerate(SHAPES)])


def forest_image():
    """The tileset of the forest: the 47 shapes made of the 9 pieces, 16 columns."""
    return sheet(COLUMNS, SHAPE_COUNT, [(rank, forest_tile(mask)) for rank, mask in enumerate(SHAPES)])


SOLID = [{"name": "collision", "type": "string", "value": "solid"}]


def tileset(name, columns, count, tiles):
    """A Tiled tileset of its image name.png, count tiles of 16 by 16 in a number of columns."""
    return {"type": "tileset", "version": "1.10", "tiledversion": "1.11.0", "name": name,
            "image": name + ".png", "imagewidth": columns * TILE, "imageheight": -(-count // columns) * TILE,
            "tilewidth": TILE, "tileheight": TILE, "columns": columns, "tilecount": count, "margin": 0,
            "spacing": 0, "tiles": tiles}


def tilesets():
    """The four Tiled tilesets by name, in the order of the layers: the ground, never solid; the water, solid, each
    shape animated over its four frames; the crags and the forest, solid."""
    water = [{"id": water_tile(rank, 0), "properties": SOLID,
              "animation": [{"tileid": water_tile(rank, frame), "duration": WATER_MILLIS}
                            for frame in range(WATER_FRAMES)]} for rank in range(SHAPE_COUNT)]
    solid = [{"id": rank, "properties": SOLID} for rank in range(SHAPE_COUNT)]
    return {"ground": tileset("ground", GROUND_COLUMNS, GROUND_COUNT, []),
            "water": tileset("water", COLUMNS, WATER_COUNT, water),
            "mountains": tileset("mountains", COLUMNS, SHAPE_COUNT, solid),
            "forest": tileset("forest", COLUMNS, SHAPE_COUNT, solid)}


# --- Maps -------------------------------------------------------------------------------------------------------------

LAYERS = ("ground", "water", "mountains", "forest")
WATER_LAYER, MOUNTAINS_LAYER, FOREST_LAYER = 1, 2, 3
HALL = 3
MINE = 3
START_GOLD = 4000
MIDDLE_GOLD = 6000
MINE_NEAR = 7.0
MINE_FAR = 10.0
FOREST_REACH = 12.0
FOREST_TREES = 60


def mirror(x, y):
    """The cell of the other side: a half turn about the middle of the map."""
    return SIZE - 1 - x, SIZE - 1 - y


class Board:
    """A map being drawn: which layer fills each cell (none, water, mountains or forest), the ground variant of each
    cell, the starts and the mines. Every change is made to a cell and to its mirror, so the map stays fair."""

    def __init__(self, seed):
        self.rng = random.Random(seed)
        self.cells = [[0] * SIZE for _ in range(SIZE)]
        self.ground = [[GRASS_TILES[0]] * SIZE for _ in range(SIZE)]
        self.starts = []
        self.mines = []
        self.kept = set()
        self.fixed = set()

    def inside(self, x, y):
        """Tells whether a cell is in the map."""
        return 0 <= x < SIZE and 0 <= y < SIZE

    def put(self, x, y, layer, fixed=False):
        """Fills a cell and its mirror with a layer (0 to empty them), unless the cell is kept clear; a fixed cell is
        left as it is by the smoothing."""
        for cx, cy in ((x, y), mirror(x, y)):
            if self.inside(cx, cy) and (cx, cy) not in self.kept:
                self.cells[cy][cx] = layer
                if fixed:
                    self.fixed.add((cx, cy))

    def keep(self, left, bottom, width, height):
        """Clears a rectangle and its mirror and keeps them clear of later fills."""
        for y in range(bottom, bottom + height):
            for x in range(left, left + width):
                if self.inside(x, y):
                    self.put(x, y, 0)
                    self.kept.add((x, y))
                    self.kept.add(mirror(x, y))

    def disc(self, cx, cy, radius, layer, ragged=0.0):
        """Fills the cells whose middle is within a radius of a point, the edge waving with the angle."""
        phases = [self.rng.uniform(0.0, math.tau) for _ in range(3)]
        for y in range(int(cy - radius - ragged - 2), int(cy + radius + ragged + 3)):
            for x in range(int(cx - radius - ragged - 2), int(cx + radius + ragged + 3)):
                angle = math.atan2(y + 0.5 - cy, x + 0.5 - cx)
                wave = sum(math.sin(angle * (index + 2) + phase) for index, phase in enumerate(phases)) / 3.0
                if math.hypot(x + 0.5 - cx, y + 0.5 - cy) < radius + ragged * wave:
                    self.put(x, y, layer)

    def band(self, points, width, layer, ragged=0.0):
        """Fills the cells within half a width of a polyline of points, the width waving along it."""
        phase = self.rng.uniform(0.0, math.tau)
        for (ax, ay), (bx, by) in zip(points, points[1:]):
            length = math.hypot(bx - ax, by - ay)
            for y in range(int(min(ay, by) - width - 2), int(max(ay, by) + width + 3)):
                for x in range(int(min(ax, bx) - width - 2), int(max(ax, bx) + width + 3)):
                    px, py = x + 0.5 - ax, y + 0.5 - ay
                    t = max(0.0, min(1.0, (px * (bx - ax) + py * (by - ay)) / (length * length)))
                    distance = math.hypot(px - (bx - ax) * t, py - (by - ay) * t)
                    half = width / 2.0 + ragged * math.sin(phase + t * length * 0.7)
                    if distance < half:
                        self.put(x, y, layer)

    def clean(self):
        """Smooths the layers: a filled cell with fewer than two sides of its layer is emptied, an empty cell with three
        or four sides of one layer is filled with it; then the free cells that no start reaches are filled with the
        layer most found around them (a map has no pocket)."""
        for _ in range(2):
            changes = []
            for y in range(HALF):
                for x in range(SIZE):
                    if (x, y) in self.kept or (x, y) in self.fixed:
                        continue
                    counts = {}
                    for dx, dy in ((0, 1), (1, 0), (0, -1), (-1, 0)):
                        nx, ny = x + dx, y + dy
                        if self.inside(nx, ny) and self.cells[ny][nx]:
                            counts[self.cells[ny][nx]] = counts.get(self.cells[ny][nx], 0) + 1
                    layer = self.cells[y][x]
                    if layer and counts.get(layer, 0) < 2:
                        changes.append((x, y, 0))
                    elif not layer:
                        best = max(sorted(counts), key=lambda key: counts[key], default=0)
                        if best and counts[best] >= 3:
                            changes.append((x, y, best))
            for x, y, layer in changes:
                self.put(x, y, layer)
        blocked = self.blocked()
        _, sx, sy = self.starts[0]
        reached = reach(blocked, sx - 1, sy - 1)
        for y in range(SIZE):
            for x in range(SIZE):
                if not blocked[y][x] and (x, y) not in reached:
                    counts = {}
                    for dx, dy in NEIGHBOURS:
                        nx, ny = x + dx, y + dy
                        if self.inside(nx, ny) and self.cells[ny][nx]:
                            counts[self.cells[ny][nx]] = counts.get(self.cells[ny][nx], 0) + 1
                    self.cells[y][x] = max(sorted(counts), key=lambda key: counts[key], default=MOUNTAINS_LAYER)

    def start(self, side, x, y):
        """Sets the start of side 1 and its mirror for side 2: the bottom-left cell of the town hall, a clearing
        around it."""
        self.starts = [(1, x, y), (2, SIZE - HALL - x, SIZE - HALL - y)]
        self.keep(x - 4, y - 4, HALL + 8, HALL + 8)
        assert side == 1

    def mine(self, x, y, gold):
        """Adds a mine of side 1's half and its mirror: the bottom-left cell of its footprint, a clearing around it."""
        self.mines.append((x, y, gold))
        self.mines.append((SIZE - MINE - x, SIZE - MINE - y, gold))
        self.keep(x - 2, y - 2, MINE + 4, MINE + 4)

    def scatter_ground(self, seed):
        """Gives each cell its ground from a smooth noise: grass, with patches of moss where it is high and of mud,
        then peat, where it is low; reeds and puddles here and there; the mirror of each cell the same variant."""
        rng = random.Random(seed)
        waves = [(rng.uniform(0.08, 0.22), rng.uniform(0.0, math.tau), rng.uniform(0.0, math.tau),
                  rng.uniform(0.0, math.tau)) for _ in range(5)]
        for y in range(HALF):
            for x in range(SIZE):
                value = sum(math.sin(x * frequency * math.cos(angle) + y * frequency * math.sin(angle) + phase)
                            * math.cos(y * frequency * 0.7 + shift) for frequency, angle, phase, shift in waves)
                value /= len(waves) * 0.5
                if value > 0.62:
                    family = MOSS_TILES
                elif value < -0.78:
                    family = PEAT_TILES
                elif value < -0.5:
                    family = MUD_TILES
                else:
                    family = GRASS_TILES
                roll = rng.random()
                if family is GRASS_TILES and roll < 0.05:
                    family = REED_TILES
                elif family is MUD_TILES and roll < 0.08:
                    family = PUDDLE_TILES
                tile = family[rng.randrange(len(family))]
                mx, my = mirror(x, y)
                self.ground[y][x] = tile
                self.ground[my][mx] = tile
        for y in range(HALF):
            for x in range(SIZE):
                if self.shore(x, y) and self.ground[y][x] not in MUD_TILES + PUDDLE_TILES + PEAT_TILES:
                    tile = MUD_TILES[rng.randrange(len(MUD_TILES))]
                    mx, my = mirror(x, y)
                    self.ground[y][x] = tile
                    self.ground[my][mx] = tile

    def shore(self, x, y):
        """Tells whether a cell is water or beside it, by a side: its ground is mud (ADR-0314)."""
        return any(self.inside(x + dx, y + dy) and self.cells[y + dy][x + dx] == WATER_LAYER
                   for dx, dy in ((0, 0), (0, 1), (1, 0), (0, -1), (-1, 0)))

    def dirt_like(self, x, y):
        """Tells whether a neighbour counts as dirt for the shape of a cell of dirt: dirt or outside the map, as the
        terrains of the rules of the ground count it; the water lies over mud (ADR-0318)."""
        return not self.inside(x, y) or is_dirt(self.ground[y][x])

    def shaped(self, x, y):
        """The ground tile of a cell as written in the map: a cell of dirt takes its shape from its neighbours (the
        full shape keeping its tile), the same rule the engine applies by the terrains of the rules (ADR-0314,
        ADR-0318)."""
        tile = self.ground[y][x]
        if not is_dirt(tile):
            return tile
        mask = 0
        for bit, (dx, dy) in enumerate(NEIGHBOURS):
            if self.dirt_like(x + dx, y + dy):
                mask |= 1 << bit
        rank = SHAPE_INDEX[shape(mask)]
        if rank == SHAPE_COUNT - 1:
            return tile
        return (PEAT_EDGE if tile in PEAT_TILES else MUD_EDGE) + rank

    def ford(self, cx, cy, width, length):
        """Opens a ford across the river at a point of its line (x + y = 64): the cells within half a width along the
        river and half a length across it, kept clear."""
        for y in range(int(cy - length), int(cy + length) + 1):
            for x in range(int(cx - length), int(cx + length) + 1):
                along = (x + 0.5 - cx - (y + 0.5 - cy)) / math.sqrt(2.0)
                across = (x + 0.5 - cx + (y + 0.5 - cy)) / math.sqrt(2.0)
                if abs(along) <= width / 2.0 and abs(across) <= length / 2.0:
                    self.keep(x, y, 1, 1)

    def filled(self, layer, x, y):
        """Tells whether a cell of a layer is filled; outside the map counts as filled, as for the engine."""
        return not self.inside(x, y) or self.cells[y][x] == layer

    def tile(self, layer, x, y, base):
        """The tile of a filled cell of a layer from its neighbours, by the rules of its tileset."""
        mask = 0
        for bit, (dx, dy) in enumerate(NEIGHBOURS):
            if self.filled(layer, x + dx, y + dy):
                mask |= 1 << bit
        return base + SHAPE_INDEX[shape(mask)]

    def blocked(self):
        """The blocked cells: water, mountains, trees and the footprints of the town halls and the mines."""
        result = [[self.cells[y][x] != 0 for x in range(SIZE)] for y in range(SIZE)]
        for _, x, y in self.starts:
            footprint(result, x, y, HALL)
        for x, y, _ in self.mines:
            footprint(result, x, y, MINE)
        return result


def footprint(grid, left, bottom, size):
    """Marks a square footprint in a grid of cells."""
    for y in range(bottom, bottom + size):
        for x in range(left, left + size):
            grid[y][x] = True


def reach(blocked, x, y):
    """The cells a walker reaches from a free cell, by eight moves that cut no corner."""
    seen = {(x, y)}
    queue = [(x, y)]
    while queue:
        cx, cy = queue.pop()
        for dx, dy in NEIGHBOURS:
            nx, ny = cx + dx, cy + dy
            if not (0 <= nx < SIZE and 0 <= ny < SIZE) or blocked[ny][nx] or (nx, ny) in seen:
                continue
            if dx and dy and (blocked[cy][nx] or blocked[ny][cx]):
                continue
            seen.add((nx, ny))
            queue.append((nx, ny))
    return seen


def beside(left, bottom, size):
    """The ring of cells around a footprint."""
    return [(x, y) for y in range(bottom - 1, bottom + size + 1) for x in range(left - 1, left + size + 1)
            if not (left <= x < left + size and bottom <= y < bottom + size)]


def check(board, name):
    """Checks a map: fair by a half turn, the starts reach each other, every mine has a free cell beside it reached
    from both starts, each start has its mine 7 to 10 cells from its town hall and 60 trees within 12 cells, a tree
    with a free side reached from it among them, and no free cell is out of reach of both starts."""
    for y in range(SIZE):
        for x in range(SIZE):
            mx, my = mirror(x, y)
            assert board.cells[y][x] == board.cells[my][mx], (name, x, y)
            assert board.ground[y][x] == board.ground[my][mx], (name, x, y)
    blocked = board.blocked()
    reached = []
    for _, x, y in board.starts:
        free = [cell for cell in beside(x, y, HALL) if not blocked[cell[1]][cell[0]]]
        assert free, (name, "start closed")
        reached.append(reach(blocked, *free[0]))
    assert reached[0] == reached[1], (name, "starts apart")
    for x, y, _ in board.mines:
        assert any(cell in reached[0] for cell in beside(x, y, MINE)), (name, "mine closed", x, y)
    free_cells = {(x, y) for y in range(SIZE) for x in range(SIZE) if not blocked[y][x]}
    assert free_cells == reached[0], (name, "pockets", sorted(free_cells - reached[0])[:5])
    for index, (_, x, y) in enumerate(board.starts):
        cx, cy = x + HALL / 2.0, y + HALL / 2.0
        near = [(mx, my) for mx, my, _ in board.mines
                if MINE_NEAR <= math.hypot(mx + MINE / 2.0 - cx, my + MINE / 2.0 - cy) <= MINE_FAR]
        assert near, (name, "no mine near start", index)
        trees = [(tx, ty) for ty in range(SIZE) for tx in range(SIZE) if board.cells[ty][tx] == FOREST_LAYER
                 and math.hypot(tx + 0.5 - cx, ty + 0.5 - cy) <= FOREST_REACH]
        assert len(trees) >= FOREST_TREES, (name, "trees near start", index, len(trees))
        assert any(any((tx + dx, ty + dy) in reached[index] for dx, dy in NEIGHBOURS) for tx, ty in trees), name


def crossing():
    """Mire Crossing: the starts in the bottom-left and the top-right corners, a black river from the top-left to the
    bottom-right with three fords of ground (the middle one 4 cells wide, the two others 2), forests along both banks,
    crags in the two other corners, the two middle mines on either side of the middle ford."""
    board = Board(11)
    board.band([(-3.0, 67.0), (32.0, 32.0)], 5.0, WATER_LAYER, 0.6)
    board.disc(3.0, 53.0, 5.0, MOUNTAINS_LAYER, 1.0)
    board.disc(11.0, 61.0, 5.0, MOUNTAINS_LAYER, 1.0)
    board.band([(3.0, 47.0), (13.0, 37.0)], 3.0, FOREST_LAYER, 0.8)
    board.band([(17.0, 33.0), (24.0, 26.0)], 3.0, FOREST_LAYER, 0.8)
    board.band([(17.0, 55.0), (27.0, 45.0)], 3.0, FOREST_LAYER, 0.8)
    board.band([(31.0, 41.0), (37.0, 35.0)], 3.0, FOREST_LAYER, 0.8)
    board.disc(17.0, 5.0, 5.0, FOREST_LAYER, 0.8)
    board.band([(1.0, 14.0), (4.0, 22.0)], 5.0, FOREST_LAYER, 0.8)
    board.disc(42.0, 12.0, 3.2, WATER_LAYER, 0.8)
    board.disc(30.0, 8.0, 3.0, FOREST_LAYER, 0.8)
    board.ford(32.0, 32.0, 4.0, 9.0)
    board.ford(16.0, 48.0, 2.0, 9.0)
    board.start(1, 5, 5)
    board.mine(12, 11, START_GOLD)
    board.mine(25, 25, MIDDLE_GOLD)
    board.clean()
    board.scatter_ground(12)
    return board


def barrows():
    """Twin Barrows: the starts at the left and the right edges, in the middle of their height; two ridges of crags
    from the top and the bottom edges toward the middle, a pass 5 cells wide in the middle (5 free cells in each
    column of the ridges) and a pass 3 cells wide near each edge; lakes and forests in the four quarters; the middle
    mines beside the pass, one south and one north of it."""
    board = Board(21)
    for y in range(HALF):
        edge_pass = y in (4, 5, 6)
        board.put(32, y, 0 if edge_pass or y >= 30 else MOUNTAINS_LAYER, True)
        board.put(31, y, 0 if edge_pass or y >= 29 else MOUNTAINS_LAYER, True)
        if 9 <= y <= 24 and y % 6 != 0:
            board.put(33, y, MOUNTAINS_LAYER)
        if 12 <= y <= 19:
            board.put(30, y, MOUNTAINS_LAYER)
    board.disc(15.0, 11.0, 4.4, WATER_LAYER, 1.0)
    board.disc(47.0, 9.0, 3.4, WATER_LAYER, 0.8)
    board.disc(10.0, 22.0, 5.0, FOREST_LAYER, 0.8)
    board.band([(4.0, 3.0), (10.0, 4.0)], 4.0, FOREST_LAYER, 0.8)
    board.disc(24.0, 7.0, 3.0, FOREST_LAYER, 0.8)
    board.band([(54.0, 23.0), (61.0, 25.0)], 5.0, FOREST_LAYER, 0.8)
    board.band([(40.0, 3.0), (54.0, 4.0)], 3.5, FOREST_LAYER, 0.8)
    board.disc(41.0, 20.0, 3.0, FOREST_LAYER, 0.8)
    board.start(1, 3, 30)
    board.mine(4, 21, START_GOLD)
    board.mine(26, 23, MIDDLE_GOLD)
    board.clean()
    board.scatter_ground(22)
    return board


def preview(board):
    """The map as text, the top row first: . ground, ~ water, ^ crags, T forest, H a town hall, $ a mine."""
    blocked = [[" .~^T"[1 + board.cells[y][x]] for x in range(SIZE)] for y in range(SIZE)]
    for _, x, y in board.starts:
        for cy in range(y, y + HALL):
            for cx in range(x, x + HALL):
                blocked[cy][cx] = "H"
    for x, y, _ in board.mines:
        for cy in range(y, y + MINE):
            for cx in range(x, x + MINE):
                blocked[cy][cx] = "$"
    return "\n".join("".join(row) for row in reversed(blocked))


def level_map(board):
    """The Tiled map of a board: four tile layers, auto-tiled by the rules of their tileset, and the object layer of
    the starts (property side, the bottom-left cell of the town hall) and the mines (property gold, the bottom-left
    cell of the footprint)."""
    sets = tilesets()
    firsts = []
    first = 1
    for name in LAYERS:
        firsts.append(first)
        first += sets[name]["tilecount"]
    layers = [{"id": 1, "name": LAYERS[0], "type": "tilelayer", "x": 0, "y": 0, "width": SIZE, "height": SIZE,
               "opacity": 1, "visible": True,
               "data": [board.shaped(x, y) + firsts[0] for y in reversed(range(SIZE)) for x in range(SIZE)]}]
    for layer in (WATER_LAYER, MOUNTAINS_LAYER, FOREST_LAYER):
        data = [board.tile(layer, x, y, 0) + firsts[layer] if board.cells[y][x] == layer else 0
                for y in reversed(range(SIZE)) for x in range(SIZE)]
        layers.append({"id": layer + 1, "name": LAYERS[layer], "type": "tilelayer", "x": 0, "y": 0, "width": SIZE,
                       "height": SIZE, "opacity": 1, "visible": True, "data": data})
    objects = []
    for side, x, y in board.starts:
        objects.append(point(len(objects) + 1, "start", x, y, "side", side))
    for x, y, gold in board.mines:
        objects.append(point(len(objects) + 1, "mine", x, y, "gold", gold))
    layers.append({"id": 5, "name": "objects", "type": "objectgroup", "draworder": "topdown", "x": 0, "y": 0,
                   "opacity": 1, "visible": True, "objects": objects})
    return {"compressionlevel": -1, "type": "map", "version": "1.10", "tiledversion": "1.11.0",
            "orientation": "orthogonal", "renderorder": "right-down", "infinite": False, "width": SIZE,
            "height": SIZE, "tilewidth": TILE, "tileheight": TILE, "nextlayerid": 6,
            "nextobjectid": len(objects) + 1, "tilesets": [{"firstgid": firsts[index], "source": name + ".tsj"} for index, name in enumerate(LAYERS)],
            "layers": layers}


def point(identifier, kind, column, row, name, value):
    """A point object in the middle of a cell (Tiled counts its rows from the top), with one whole number
    property."""
    return {"type": kind, "x": column * TILE + TILE // 2, "y": (SIZE - 1 - row) * TILE + TILE // 2, "point": True,
            "width": 0, "height": 0, "id": identifier, "name": "", "rotation": 0, "visible": True,
            "properties": [{"name": name, "type": "int", "value": value}]}


# --- Units ------------------------------------------------------------------------------------------------------------

UNITS = ("goblin_digger", "goblin_raider", "goblin_slinger", "bone_thrall", "skeleton_guard", "skeleton_archer")
FACINGS = ("down", "downside", "side", "upside", "up")
# The walk is 1.5 times faster than the first values of the page (ADR-0314): its frames last 0.08 s instead of 0.12 s.
POSES = (("idle", 2, 0.5), ("walk", 4, 0.08))
# The poses of the workers (batch 2): walking with wood or gold, a stroke on a tree (3 frames over 0.48 s, ADR-0314)
# and a hammer stroke on a site (3 frames over 0.8 s).
WORKER_POSES = POSES + (("carrywood", 4, 0.08), ("carrygold", 4, 0.08), ("strike", 3, 0.16), ("build", 3, 0.2667))
WORKERS = ("goblin_digger", "bone_thrall")
# The time of an attack of each unit, in seconds (ADR-0272, "Units and buildings", tuned by ADR-0286): the attack pose
# lasts it, 3 frames for a worker, 4 for a soldier. The death (4 frames of 0.12 s) and the body are drawn facing down.
ATTACK_TIMES = {"goblin_digger": 1.0, "goblin_raider": 1.0, "goblin_slinger": 1.3, "bone_thrall": 1.0,
                "skeleton_guard": 1.2, "skeleton_archer": 1.5}
# How high the weapon of a soldier is held at each frame of an attack: drawn back, raised, struck, recovered.
ATTACK_SWING = (-4, -7, 1, 3)
DEATH_FRAMES = 4
DEATH_SECONDS = 0.12
# The angle of a unit falling at each frame of its death, in degrees, its feet the pivot.
DEATH_ANGLES = (20, 45, 70, 90)
# How high the tool is swung at each frame of a stroke: raised, falling, struck.
SWING = (-5, -2, 2)
UNIT_COLUMNS = 4
FEET_X, FEET_Y = 12, 21
WALK_PHASE = (1, 0, -1, 0)
WALK_BOB = (0, 1, 0, 1)
IDLE_BOB = (0, 1)
# Where the front hand is, by facing, before the bob.
HANDS = ((17, 16), (16, 16), (14, 15), (16, 15), (17, 15))


def legs(cell, facing, phase, bony):
    """The two legs: side by side seen from the front or the back, one before the other seen from the side."""
    draw = cell.part(depth=1, cast=0)
    color = BONE if bony else GOBLIN_DARK
    width = 0 if bony else 1
    if facing in (0, 4):
        for leg, lift in ((10, max(0, phase)), (13, max(0, -phase))):
            draw.rectangle([leg, 17, leg + width, FEET_Y - lift], fill=color)
            draw.rectangle([leg - 1 + (0 if bony else 0), FEET_Y - lift, leg + 1, FEET_Y - lift], fill=BARK)
    else:
        for offset in (phase * 2, -phase * 2):
            x = 12 + offset
            draw.line([(12, 17), (x, FEET_Y)], fill=color, width=width + 1)
            draw.rectangle([x - 1, FEET_Y, x + 1, FEET_Y], fill=BARK)


def torso(cell, kind, facing, bob):
    """The body with its team clothes: a tunic, a hood or a rag."""
    bony = kind.startswith(("bone", "skeleton"))
    narrow = facing == 2
    left, right = (9, 14) if narrow else (8, 15)
    draw = cell.part(depth=2, cast=1)
    if bony:
        draw.rectangle([left + 1, 10 + bob, right - 1, 16 + bob], fill=BONE)
        draw.rectangle([left + 2, 16 + bob, right - 2, 17 + bob], fill=BONE_DARK)
        paint = cell.paint()
        for rib in range(11, 16, 2):
            paint.line([(left + 2, rib + bob), (right - 2, rib + bob)], fill=CAVITY)
        cloth = cell.part(depth=1, cast=1)
        cloth.rectangle([left, 15 + bob, right, 17 + bob], fill=TEAM)
        if kind == "skeleton_guard":
            cloth.line([(left, 10 + bob), (right, 15 + bob)], fill=TEAM, width=2)
    else:
        draw.ellipse([left, 10 + bob, right, 18 + bob], fill=TEAM)
        belt = cell.paint()
        belt.line([(left, 16 + bob), (right, 16 + bob)], fill=LEATHER)


def poses_of(kind):
    """The poses of a unit: the workers carry and work; every unit attacks (batch 4), 3 frames for a worker and 4 for
    a soldier over its attack time."""
    frames = 3 if kind in WORKERS else 4
    attack = (("attack", frames, round(ATTACK_TIMES[kind] / frames, 4)),)
    return (WORKER_POSES if kind in WORKERS else POSES) + attack


def arms(cell, kind, facing, phase, bob, front, swing=0):
    """The arms: both seen from the front or the back, swinging with the walk; the far one first; the front one
    raised by the swing of a stroke."""
    bony = kind.startswith(("bone", "skeleton"))
    color = BONE if bony else GOBLIN
    draw = cell.part(depth=1, cast=1, shift=0 if front else -1)
    width = 1 if bony else 2
    if facing in (0, 1, 4) or front:
        hand_x, hand_y = HANDS[facing]
        hand_y += bob + swing
        if front:
            draw.line([(hand_x - 2, 11 + bob), (hand_x, hand_y)], fill=color, width=width)
        elif facing in (0, 4):
            other = 24 - hand_x
            draw.line([(other + 2, 11 + bob), (other, hand_y - phase)], fill=color, width=width)


def head(cell, kind, facing, bob):
    """The head: a goblin with its long ears and yellow eyes, a skull with its dark sockets; a hood for the slinger
    and the archer."""
    bony = kind.startswith(("bone", "skeleton"))
    top = 3 + bob
    shift = (0, 1, 1, 0, 0)[facing]
    draw = cell.part(depth=2, cast=1)
    if bony:
        draw.ellipse([8 + shift, top, 15 + shift, top + 7], fill=BONE)
        draw.rectangle([10 + shift, top + 6, 14 + shift, top + 8], fill=BONE_DARK)
    else:
        if facing in (0, 4):
            draw.polygon([(8, top + 4), (3, top + 2), (8, top + 6)], fill=GOBLIN)
            draw.polygon([(15, top + 4), (20, top + 2), (15, top + 6)], fill=GOBLIN)
        else:
            draw.polygon([(9 + shift, top + 4), (5 + shift, top + 1), (9 + shift, top + 6)], fill=GOBLIN)
        draw.ellipse([8 + shift, top + 1, 15 + shift, top + 8], fill=GOBLIN)
        if facing == 2:
            draw.point((16, top + 5), fill=GOBLIN)
    if kind in ("goblin_slinger", "skeleton_archer"):
        hood = cell.part(depth=1, cast=1)
        hood.chord([7 + shift, top - 1, 16 + shift, top + 7], 180, 360, fill=TEAM)
        if facing == 4:
            hood.rectangle([8, top + 2, 15, top + 8], fill=TEAM)
    elif kind == "goblin_raider":
        band = cell.part(depth=1, cast=0)
        band.rectangle([8 + shift, top + 2, 15 + shift, top + 3], fill=TEAM)
    face = cell.flat()
    eyes = {0: (10, 13), 1: (11, 14), 2: (14,), 3: (), 4: ()}[facing]
    for eye in eyes:
        if bony:
            face.rectangle([eye, top + 3, eye + 1, top + 4], fill=CAVITY)
        else:
            face.point((eye, top + 4), fill=EYE)
            face.point((eye, top + 5), fill=OUTLINE)


def tool(cell, kind, facing, bob, swing=0):
    """What the unit holds in its front hand: a pick, a spade, a cleaver, a sling, a sword and a shield, a bow; raised
    by the swing of a stroke."""
    hand_x, hand_y = HANDS[facing]
    hand_y += bob + swing
    draw = cell.part(depth=1, cast=1)
    if kind == "goblin_digger":
        draw.line([(hand_x - 1, hand_y + 2), (hand_x + 2, hand_y - 6)], fill=WOOD, width=1)
        draw.line([(hand_x - 1, hand_y - 6), (hand_x + 5, hand_y - 5)], fill=IRON, width=1)
    elif kind == "bone_thrall":
        draw.line([(hand_x, hand_y - 6), (hand_x, hand_y + 3)], fill=WOOD, width=1)
        draw.rectangle([hand_x - 1, hand_y + 3, hand_x + 1, hand_y + 5], fill=IRON)
    elif kind == "goblin_raider":
        draw.line([(hand_x, hand_y + 1), (hand_x, hand_y - 1)], fill=WOOD, width=1)
        draw.rectangle([hand_x, hand_y - 6, hand_x + 3, hand_y - 1], fill=IRON)
        cell.flat().line([(hand_x + 3, hand_y - 6), (hand_x + 3, hand_y - 2)], fill=IRON_LIGHT)
    elif kind == "goblin_slinger":
        draw.line([(hand_x, hand_y), (hand_x + 1, hand_y + 4)], fill=LEATHER, width=1)
        cell.flat().point((hand_x + 1, hand_y + 5), fill=STONE_LIGHT)
    elif kind == "skeleton_guard":
        draw.line([(hand_x, hand_y), (hand_x + 1, hand_y - 8)], fill=IRON_LIGHT, width=1)
        draw.line([(hand_x - 1, hand_y - 1), (hand_x + 2, hand_y - 1)], fill=RUST, width=1)
    else:
        draw.arc([hand_x - 2, hand_y - 8, hand_x + 3, hand_y + 4], 270, 90, fill=WOOD, width=1)
        cell.flat().line([(hand_x + 1, hand_y - 7), (hand_x + 1, hand_y + 3)], fill=BONE_DARK)


def shield(cell, facing, bob):
    """The round shield of the guard on its far arm, its face in the team color with a rim of bone."""
    if facing == 4:
        return
    left = (3, 5, 6, 4, 0)[facing]
    draw = cell.part(depth=2, cast=1)
    draw.ellipse([left, 10 + bob, left + 6, 17 + bob], fill=BONE_DARK)
    draw = cell.part(depth=1, cast=0)
    draw.ellipse([left + 1, 11 + bob, left + 5, 16 + bob], fill=TEAM)


def burden(cell, pose, facing, bob):
    """What a worker carries on its head: a bundle of logs, or a sack of gold with a glint."""
    top = 2 + bob
    shift = (0, 1, 1, 0, 0)[facing]
    draw = cell.part(depth=1, cast=1)
    if pose == "carrywood":
        for row, offset in ((0, 0), (2, 1)):
            draw.rectangle([6 + shift + offset, top - row, 17 + shift - offset, top - row + 1], fill=WOOD)
        ends = cell.flat()
        ends.point((6 + shift, top), fill=THATCH)
        ends.point((17 + shift, top), fill=THATCH)
    else:
        draw.ellipse([8 + shift, top - 4, 15 + shift, top + 2], fill=LEATHER)
        tie = cell.flat()
        tie.line([(10 + shift, top - 3), (13 + shift, top - 3)], fill=BARK)
        tie.point((11 + shift, top - 1), fill=GOLD_LIGHT)
        tie.point((12 + shift, top), fill=GOLD)


def figure(kind, facing, pose, frame):
    """One frame of a unit: its legs, body, arms, head and what it holds, in that order (what is behind it first when
    it faces up), lit, outlined, over its shadow; a worker carrying holds its load on its head and no tool."""
    bony = kind.startswith(("bone", "skeleton"))
    walking = pose in ("walk", "carrywood", "carrygold")
    carrying = pose.startswith("carry")
    phase = WALK_PHASE[frame] if walking else 0
    if walking:
        bob = WALK_BOB[frame]
    else:
        bob = IDLE_BOB[frame] if pose == "idle" else 0
    if pose == "attack":
        swing = SWING[frame] if kind in WORKERS else ATTACK_SWING[frame]
    else:
        swing = SWING[frame] if pose in ("strike", "build") else 0
    cell = lit(FRAME)
    back = facing in (3, 4)
    if back and not carrying:
        tool(cell, kind, facing, bob, swing)
        arms(cell, kind, facing, phase, bob, True, swing)
    legs(cell, facing, phase, bony)
    torso(cell, kind, facing, bob)
    arms(cell, kind, facing, phase, bob, False)
    head(cell, kind, facing, bob)
    if kind == "skeleton_guard":
        shield(cell, facing, bob)
    if carrying:
        burden(cell, pose, facing, bob)
    elif not back:
        arms(cell, kind, facing, phase, bob, True, swing)
        tool(cell, kind, facing, bob, swing)
    cell.outline(OUTLINE)
    picture = cell.image()
    result = canvas(FRAME)
    ImageDraw.Draw(result).ellipse([7, 19, 17, 23], fill=(10, 8, 14, 96))
    result.alpha_composite(picture)
    return result


def fallen(kind, frame):
    """A frame of the death of a unit, facing down: the figure tilting to the ground around its feet; the last frame
    lying."""
    figure_image = figure(kind, 0, "idle", 0)
    angle = DEATH_ANGLES[frame]
    turned = figure_image.rotate(-angle if kind.startswith(("bone", "skeleton")) else angle, Image.NEAREST,
                                 center=(FEET_X, FEET_Y))
    result = canvas(FRAME)
    ImageDraw.Draw(result).ellipse([5, 19, 19, 23], fill=(10, 8, 14, 64))
    result.alpha_composite(turned, (0, frame // 2))
    return result


def body(kind):
    """The body of a unit: lying, darker but for its team parts; a dark green stain under a goblin, scattered bones
    around a skeleton."""
    lying = fallen(kind, DEATH_FRAMES - 1)
    dim(lying, 0, lying.height, 3 / 4)
    result = canvas(FRAME)
    draw = ImageDraw.Draw(result)
    if kind.startswith(("bone", "skeleton")):
        for x, y in ((4, 20), (18, 21), (7, 22), (20, 19)):
            draw.line([(x, y), (x + 2, y)], fill=BONE_DARK)
    else:
        draw.ellipse([5, 18, 20, 23], fill=(30, 52, 26, 160))
    result.alpha_composite(lying)
    return result


def unit_image(kind):
    """The sheet of a unit: one row per pose and facing, the frames from the left; then a row of its death and one of
    its body, facing down."""
    poses = poses_of(kind)
    image = canvas(UNIT_COLUMNS * FRAME, (len(poses) * len(FACINGS) + 2) * FRAME)
    row = 0
    for pose, count, _ in poses:
        for facing in range(len(FACINGS)):
            for frame in range(count):
                image.alpha_composite(figure(kind, facing, pose, frame), (frame * FRAME, row * FRAME))
            row += 1
    for frame in range(DEATH_FRAMES):
        image.alpha_composite(fallen(kind, frame), (frame * FRAME, row * FRAME))
    image.alpha_composite(body(kind), (0, (row + 1) * FRAME))
    return image


def unit_sheet(kind):
    """The sheet definition of a unit: its animations by pose and facing, its pivot at the feet and its two team
    templates."""
    animations = {}
    row = 0
    poses = poses_of(kind)
    for pose, count, duration in poses:
        for facing in FACINGS:
            animations[pose + "-" + facing] = {"frames": [row * UNIT_COLUMNS + frame for frame in range(count)],
                                               "frameDuration": duration, "loop": "loop"}
            row += 1
    animations["die"] = {"frames": [row * UNIT_COLUMNS + frame for frame in range(DEATH_FRAMES)],
                         "frameDuration": DEATH_SECONDS, "loop": "once"}
    animations["body"] = {"frames": [(row + 1) * UNIT_COLUMNS], "frameDuration": 1.0, "loop": "once"}
    return {"format": "lionengine.sheet", "version": 1,
            "comment": "The " + kind.replace("_", " ") + ": rows by pose (" + ", ".join(pose for pose, _, _ in poses)
                       + ") and facing (down, down-side, "
                       "side, up-side, up; the left facings mirrored by the game), then its death and its body facing "
                       "down, 24 by 24 pixels, the feet at the pivot; the templates side1 and side2 map the key color "
                       "of its team parts, every light level.",
            "image": "images/" + kind + ".png", "cellWidth": FRAME, "cellHeight": FRAME, "pivotX": FEET_X,
            "pivotY": FEET_Y, "animations": animations, "templates": templates()}


# --- Buildings and the mine -------------------------------------------------------------------------------------------

BUILDING_WIDTH, BUILDING_HEIGHT = 48, 64
BUILDING_COLUMNS = 4
MINE_WIDTH, MINE_HEIGHT = 48, 56


def grounded(picture, box, alpha=100):
    """Lays a picture over the soft shadow it drops on the ground."""
    image = canvas(picture.width, picture.height)
    draw = ImageDraw.Draw(image)
    draw.ellipse(box, fill=(10, 8, 14, alpha // 2))
    draw.ellipse([box[0] + 3, box[1] + 2, box[2] - 3, box[3] - 2], fill=(10, 8, 14, alpha))
    image.alpha_composite(picture)
    return image


def great_hut():
    """The great hut of the goblins, their town hall: a drum of mud under a cone of thatch, a dark door hung with
    bones, a fire glowing inside and a banner of the team on its pole."""
    cell = lit(BUILDING_WIDTH, BUILDING_HEIGHT)
    draw = cell.part(depth=4, cast=2)
    draw.rectangle([6, 36, 41, 56], fill=WALL)
    draw.ellipse([6, 50, 41, 61], fill=WALL)
    door = cell.flat()
    door.rectangle([19, 44, 28, 58], fill=CAVITY)
    door.ellipse([19, 40, 28, 49], fill=CAVITY)
    door.rectangle([21, 52, 26, 58], fill=(70, 34, 24, 255))
    door.point((23, 55), fill=EMBER)
    door.point((24, 56), fill=GOLD)
    paint = cell.paint()
    for y in range(39, 56, 4):
        paint.line([(7, y), (17, y + 1)], fill=MUD_DARK)
        paint.line([(30, y + 1), (40, y)], fill=MUD_DARK)
    roof = cell.part(depth=6, cast=2)
    roof.polygon([(1, 41), (24, 4), (46, 41)], fill=THATCH)
    roof.ellipse([1, 34, 46, 46], fill=THATCH)
    stripes = cell.paint()
    for index in range(-5, 6):
        stripes.line([(24, 6), (24 + index * 4, 44)], fill=THATCH_DARK)
    pole = cell.part(depth=1, cast=1)
    pole.line([(42, 8), (42, 46)], fill=WOOD, width=1)
    banner = cell.part(depth=1, cast=1)
    banner.polygon([(43, 9), (47, 9), (47, 20), (45, 17), (43, 20)], fill=TEAM)
    bones = cell.part(depth=1, cast=1)
    bones.ellipse([22, 36, 26, 40], fill=BONE)
    bones.line([(19, 41), (28, 41)], fill=BONE, width=1)
    face = cell.flat()
    face.point((23, 38), fill=CAVITY)
    face.point((25, 38), fill=CAVITY)
    face.line([(23, 3), (25, 3)], fill=BONE)
    cell.grain(51, 0.12)
    cell.outline(OUTLINE)
    return grounded(cell.image(), [0, 50, 47, 63])


def crypt():
    """The crypt of the skeletons, their town hall: a block of grey stone under a slate pediment, two pillars, a
    heavy dark door with a cold light, a skull carved above it and the banner of the team."""
    cell = lit(BUILDING_WIDTH, BUILDING_HEIGHT)
    draw = cell.part(depth=3, cast=2)
    draw.rectangle([4, 30, 43, 58], fill=STONE)
    steps = cell.part(depth=1, cast=1)
    steps.rectangle([14, 57, 33, 60], fill=STONE_DARK)
    pillars = cell.part(depth=2, cast=1)
    pillars.rectangle([6, 31, 11, 58], fill=STONE_LIGHT)
    pillars.rectangle([36, 31, 41, 58], fill=STONE_LIGHT)
    door = cell.flat()
    door.rectangle([17, 40, 30, 57], fill=CAVITY)
    door.ellipse([17, 34, 30, 46], fill=CAVITY)
    door.line([(20, 50), (27, 50)], fill=(70, 110, 130, 255))
    door.point((23, 48), fill=(130, 190, 210, 255))
    roof = cell.part(depth=5, cast=2)
    roof.polygon([(1, 32), (24, 10), (46, 32)], fill=SLATE)
    roof.rectangle([1, 30, 46, 33], fill=SLATE)
    seams = cell.paint()
    for y in range(36, 57, 5):
        seams.line([(12, y), (16, y)], fill=STONE_DARK)
        seams.line([(31, y + 2), (35, y + 2)], fill=STONE_DARK)
    skull = cell.part(depth=1, cast=1)
    skull.ellipse([21, 18, 27, 24], fill=BONE)
    face = cell.flat()
    face.point((23, 21), fill=CAVITY)
    face.point((25, 21), fill=CAVITY)
    banner = cell.part(depth=1, cast=1)
    banner.polygon([(19, 28), (29, 28), (29, 36), (24, 39), (19, 36)], fill=TEAM)
    cell.grain(52, 0.14)
    cell.outline(OUTLINE)
    return grounded(cell.image(), [0, 50, 47, 63])


def mushroom_farm():
    """The mushroom farm of the goblins (2 by 2 cells, 32 by 40 pixels in the lower left of its cell): a tilled bed
    of mud with three great mushrooms, one capped in the team color, and a little shed of thatch."""
    cell = lit(BUILDING_WIDTH, BUILDING_HEIGHT)
    bed = cell.part(depth=2, cast=1)
    bed.ellipse([1, 46, 30, 62], fill=MUD)
    furrows = cell.paint()
    for y in (50, 54, 58):
        furrows.line([(5, y), (26, y)], fill=MUD_DARK)
    shed = cell.part(depth=3, cast=2)
    shed.rectangle([18, 34, 29, 48], fill=WALL)
    shed.polygon([(16, 36), (23, 26), (31, 36)], fill=THATCH)
    door = cell.flat()
    door.rectangle([21, 41, 25, 48], fill=CAVITY)
    stems = cell.part(depth=1, cast=1)
    for x, top in ((5, 40), (12, 44), (8, 51)):
        stems.rectangle([x + 1, top + 3, x + 3, top + 8], fill=BONE)
    caps = cell.part(depth=2, cast=1)
    caps.ellipse([3, 38, 11, 44], fill=TEAM)
    caps.ellipse([10, 42, 18, 48], fill=EMBER)
    caps.ellipse([6, 49, 14, 55], fill=RUST)
    spots = cell.flat()
    for x, y in ((5, 40), (8, 39), (13, 44), (9, 51)):
        spots.point((x, y), fill=BONE)
    cell.grain(61, 0.12)
    cell.outline(OUTLINE)
    return grounded(cell.image(), [0, 52, 31, 63])


def graveyard():
    """The graveyard of the skeletons (2 by 2 cells, 32 by 40 pixels in the lower left of its cell): a plot of dark
    earth behind a fence of bones, three tombstones and a banner of the team."""
    cell = lit(BUILDING_WIDTH, BUILDING_HEIGHT)
    plot = cell.part(depth=2, cast=1)
    plot.rectangle([2, 42, 29, 61], fill=PEAT)
    stones = cell.part(depth=2, cast=2)
    for x, top in ((5, 38), (14, 41), (22, 37)):
        stones.rectangle([x, top + 3, x + 5, top + 12], fill=STONE)
        stones.ellipse([x, top, x + 5, top + 6], fill=STONE)
    marks = cell.flat()
    for x, top in ((5, 38), (14, 41), (22, 37)):
        marks.line([(x + 2, top + 4), (x + 2, top + 8)], fill=STONE_DARK)
        marks.line([(x + 1, top + 5), (x + 3, top + 5)], fill=STONE_DARK)
    fence = cell.part(depth=1, cast=1)
    for x in range(2, 30, 4):
        fence.line([(x, 54), (x, 61)], fill=BONE)
    fence.line([(2, 57), (29, 57)], fill=BONE_DARK)
    pole = cell.part(depth=1, cast=1)
    pole.line([(29, 26), (29, 52)], fill=WOOD)
    banner = cell.part(depth=1, cast=1)
    banner.polygon([(24, 27), (28, 27), (28, 38), (26, 35), (24, 38)], fill=TEAM)
    cell.grain(62, 0.12)
    cell.outline(OUTLINE)
    return grounded(cell.image(), [0, 52, 31, 63])


def war_camp():
    """The war camp of the goblins, their barracks (3 by 3 cells, 48 by 56 pixels): a hide tent striped in the team
    color inside a palisade of sharpened stakes, a rack of cleavers and a skull on a pole."""
    cell = lit(BUILDING_WIDTH, BUILDING_HEIGHT)
    tent = cell.part(depth=5, cast=2)
    tent.polygon([(6, 52), (24, 14), (42, 52)], fill=LEATHER)
    stripes = cell.paint()
    for offset in (-8, 0, 8):
        stripes.line([(24, 16), (24 + offset * 2, 52)], fill=TEAM, width=2)
    door = cell.flat()
    door.polygon([(20, 52), (24, 40), (28, 52)], fill=CAVITY)
    stakes = cell.part(depth=1, cast=1)
    for x in range(1, 48, 4):
        top = 46 + (x * 7) % 5
        stakes.polygon([(x, 61), (x + 1, top), (x + 3, 61)], fill=WOOD)
    rack = cell.flat()
    rack.line([(36, 38), (36, 30)], fill=IRON_LIGHT)
    rack.line([(39, 38), (39, 31)], fill=IRON)
    pole = cell.part(depth=1, cast=1)
    pole.line([(7, 22), (7, 50)], fill=WOOD)
    skull = cell.part(depth=1, cast=1)
    skull.ellipse([4, 17, 10, 23], fill=BONE)
    eyes = cell.flat()
    eyes.point((6, 20), fill=CAVITY)
    eyes.point((8, 20), fill=CAVITY)
    cell.grain(63, 0.12)
    cell.outline(OUTLINE)
    return grounded(cell.image(), [0, 50, 47, 63])


def bone_keep():
    """The bone keep of the skeletons, their barracks (3 by 3 cells, 48 by 56 pixels): a square tower of grey stone
    with a slate roof, crowned with bone spikes, a barred gate and two banners of the team."""
    cell = lit(BUILDING_WIDTH, BUILDING_HEIGHT)
    wall = cell.part(depth=3, cast=2)
    wall.rectangle([6, 24, 41, 60], fill=STONE)
    roof = cell.part(depth=4, cast=2)
    roof.polygon([(3, 26), (24, 9), (44, 26)], fill=SLATE)
    spikes = cell.part(depth=1, cast=1)
    for x in (8, 16, 31, 39):
        spikes.polygon([(x - 1, 26), (x, 18), (x + 1, 26)], fill=BONE)
    gate = cell.flat()
    gate.rectangle([18, 42, 29, 60], fill=CAVITY)
    gate.ellipse([18, 37, 29, 47], fill=CAVITY)
    for x in (20, 23, 26):
        gate.line([(x, 40), (x, 60)], fill=IRON)
    seams = cell.paint()
    for y in range(30, 58, 6):
        seams.line([(8, y), (15, y)], fill=STONE_DARK)
        seams.line([(32, y + 3), (39, y + 3)], fill=STONE_DARK)
    banners = cell.part(depth=1, cast=1)
    for x in (9, 34):
        banners.polygon([(x, 30), (x + 5, 30), (x + 5, 40), (x + 2, 37), (x, 40)], fill=TEAM)
    cell.grain(64, 0.14)
    cell.outline(OUTLINE)
    return grounded(cell.image(), [0, 50, 47, 63])


# The parts of a building shown at each stage of its site.
STAGES = (0.3, 0.55, 0.8)


def stage(picture, size, index):
    """A stage of the site of a building: the lower part of the complete building, stakes at the corners of its
    footprint and a scaffold of poles to its height, more of it shown at each stage."""
    image = canvas(BUILDING_WIDTH, BUILDING_HEIGHT)
    box = picture.getbbox()
    width = size * TILE
    cut = int(box[3] - (box[3] - box[1]) * STAGES[index])
    image.alpha_composite(picture.crop((0, cut, BUILDING_WIDTH, BUILDING_HEIGHT)), (0, cut))
    draw = ImageDraw.Draw(image)
    bottom = BUILDING_HEIGHT - 1
    for x in (1, width - 2):
        draw.line([(x, box[1] + 4), (x, bottom)], fill=OUTLINE, width=3)
        draw.line([(x, box[1] + 4), (x, bottom)], fill=WOOD, width=1)
    for y in range(cut, bottom, 8):
        draw.line([(1, y), (width - 2, y)], fill=THATCH_DARK)
    for x, y in ((0, bottom - 1), (width - 2, bottom - 1)):
        draw.rectangle([x, y - 3, x + 1, y], fill=BARK)
    return image


def team_levels():
    """Every light level of the key color of the team parts, which the templates map: a picture darkened keeps them
    as they are, so that its team parts still take the color of their side."""
    return set(SHADING.template(DUSK, {TEAM[:3]: CRIMSON[:3]}))


def dim(image, top, bottom, share):
    """Darkens the rows of an image from top to bottom by a share, its team parts kept."""
    pixels = image.load()
    keep = team_levels()
    for y in range(top, bottom):
        for x in range(image.width):
            r, g, b, a = pixels[x, y]
            if a and (r, g, b) not in keep:
                pixels[x, y] = (int(r * share), int(g * share), int(b * share), a)


def damaged(picture, seed):
    """The damaged look of a building (batch 4): its roof dimmer, cracks across its walls, a few holes; its team
    parts kept."""
    image = picture.copy()
    box = image.getbbox()
    pixels = image.load()
    roof = box[1] + (box[3] - box[1]) * 2 // 5
    dim(image, box[1], roof, 2 / 3)
    keep = team_levels()
    rng = random.Random(seed)
    draw = ImageDraw.Draw(image)
    for _ in range(5):
        x = rng.randrange(box[0] + 4, box[2] - 4)
        y = rng.randrange(roof, box[3] - 6)
        points = [(x, y)]
        for _ in range(3):
            x += rng.choice((-2, -1, 1, 2))
            y += rng.randrange(1, 4)
            points.append((x, y))
        inside = [pixels[px, py] for px, py in points if 0 <= px < image.width and 0 <= py < image.height]
        if all(pixel[3] and pixel[:3] not in keep for pixel in inside):
            draw.line(points, fill=OUTLINE)
    for _ in range(3):
        x = rng.randrange(box[0] + 6, box[2] - 6)
        y = rng.randrange(box[1] + 2, roof)
        if pixels[x, y][3] and pixels[x + 1, y + 1][3] and pixels[x, y][:3] not in keep:
            draw.rectangle([x, y, x + 1, y + 1], fill=CAVITY)
    return image


def building_image(hall, farm, barracks):
    """The sheet of the buildings of a faction: the town hall, the farm and the barracks complete, then the three
    stages of the site of each, then the damaged look of each (batch 4), in cells of 48 by 64 pixels, 4 columns."""
    pictures = [(hall, HALL), (farm, 2), (barracks, HALL)]
    frames = [picture for picture, _ in pictures]
    for picture, size in pictures:
        frames += [stage(picture, size, index) for index in range(len(STAGES))]
    frames += [damaged(picture, 7000 + index) for index, (picture, _) in enumerate(pictures)]
    image = canvas(BUILDING_COLUMNS * BUILDING_WIDTH, -(-len(frames) // BUILDING_COLUMNS) * BUILDING_HEIGHT)
    for index, frame in enumerate(frames):
        image.alpha_composite(frame, ((index % BUILDING_COLUMNS) * BUILDING_WIDTH,
                                      (index // BUILDING_COLUMNS) * BUILDING_HEIGHT))
    return image


def mine(state="still"):
    """The gold mine: a mound of rocks with veins of gold, a timbered entrance and a heap of nuggets; lit, a warm
    glow in its entrance and a lantern while workers are inside; caved, its entrance fallen in, its timbers broken and
    its gold gone."""
    caved = state == "caved"
    cell = lit(MINE_WIDTH, MINE_HEIGHT)
    draw = cell.part(depth=6, cast=2)
    draw.ellipse([2, 12, 45, 54], fill=STONE_DARK)
    draw.rectangle([2, 34, 45, 50], fill=STONE_DARK)
    rocks = cell.part(depth=3, cast=1)
    for left, top, size in ((6, 18, 10), (28, 14, 12), (16, 10, 9), (34, 28, 9), (4, 30, 8)):
        rocks.ellipse([left, top, left + size, top + size - 2], fill=STONE)
    veins = cell.flat()
    for x, y in ((12, 24), (13, 25), (33, 20), (34, 21), (38, 33), (8, 36)):
        veins.point((x, y), fill=STONE_LIGHT if caved else GOLD)
    hole = cell.flat()
    hole.rectangle([17, 32, 30, 50], fill=CAVITY)
    if state == "lit":
        glow = cell.flat()
        glow.ellipse([19, 38, 28, 50], fill=(120, 60, 30, 255))
        glow.ellipse([21, 42, 26, 50], fill=EMBER)
        glow.point((23, 46), fill=GOLD_LIGHT)
    timber = cell.part(depth=1, cast=1)
    if caved:
        timber.rectangle([14, 36, 16, 50], fill=WOOD)
        timber.line([(13, 34), (30, 42)], fill=WOOD, width=2)
        fallen = cell.part(depth=3, cast=1)
        for left, top, size in ((16, 34, 9), (22, 38, 10), (17, 43, 8), (26, 44, 7)):
            fallen.ellipse([left, top, left + size, top + size - 2], fill=STONE)
    else:
        timber.rectangle([14, 30, 16, 50], fill=WOOD)
        timber.rectangle([31, 30, 33, 50], fill=WOOD)
        timber.rectangle([13, 28, 34, 30], fill=WOOD)
        heap = cell.part(depth=2, cast=1)
        heap.ellipse([33, 44, 44, 52], fill=GOLD)
        shine = cell.flat()
        shine.point((37, 46), fill=GOLD_LIGHT)
        shine.point((40, 47), fill=GOLD_LIGHT)
    if state == "lit":
        lantern = cell.flat()
        lantern.line([(32, 30), (32, 33)], fill=IRON)
        lantern.rectangle([31, 33, 33, 36], fill=GOLD_LIGHT)
    cell.grain(53, 0.16)
    cell.outline(OUTLINE)
    return grounded(cell.image(), [0, 44, 47, 55])


MINE_STATES = ("still", "lit", "caved")


def mine_image():
    """The sheet of the mine: still, lit and caved, side by side."""
    image = canvas(len(MINE_STATES) * MINE_WIDTH, MINE_HEIGHT)
    for index, state in enumerate(MINE_STATES):
        image.alpha_composite(mine(state), (index * MINE_WIDTH, 0))
    return image


def building_sheet(name, comment):
    """The sheet definition of the buildings of a faction: cells of 48 by 64 pixels, the footprint of a building in
    their lower left (48 by 48 pixels, 32 by 32 for a farm); the team templates."""
    return {"format": "lionengine.sheet", "version": 1, "comment": comment, "image": "images/" + name + ".png",
            "cellWidth": BUILDING_WIDTH, "cellHeight": BUILDING_HEIGHT, "templates": templates()}


# --- Cursor and marks -------------------------------------------------------------------------------------------------

CURSOR = 16
CURSOR_COLUMNS = 8
CURSOR_ROWS = 2
HIGHLIGHT = (244, 236, 214, 255)
TARGET_RED = (222, 48, 40, 255)
MARK_WIDTH, MARK_HEIGHT = 52, 26
MARK_COLORS = ((86, 220, 86, 255), (230, 64, 52, 255), (240, 208, 64, 255))
MARK_SIZES = ((20, 10), (36, 18), (52, 26))


def outlined(image):
    """Adds a dark outline of one pixel around what is drawn."""
    result = canvas(image.width, image.height)
    source = image.load()
    pixels = result.load()
    for y in range(image.height):
        for x in range(image.width):
            if source[x, y][3] == 0:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < image.width and 0 <= ny < image.height and source[nx, ny][3]:
                        pixels[x, y] = OUTLINE
                        break
    result.alpha_composite(image)
    return result


def scroll_arrow(direction):
    """A scroll arrow pointing to one of the eight directions, its tip at the edge of its cell."""
    image = canvas(CURSOR)
    draw = ImageDraw.Draw(image)
    angle = math.radians(90 - direction * 45)
    tip = (7.5 + 7.0 * math.cos(angle) / max(abs(math.cos(angle)), abs(math.sin(angle))),
           7.5 - 7.0 * math.sin(angle) / max(abs(math.cos(angle)), abs(math.sin(angle))))
    back_x, back_y = tip[0] - 6.0 * math.cos(angle), tip[1] + 6.0 * math.sin(angle)
    side_x, side_y = 3.5 * math.sin(angle), 3.5 * math.cos(angle)
    draw.polygon([tip, (back_x + side_x, back_y + side_y), (back_x - side_x, back_y - side_y)], fill=GOLD)
    draw.line([(back_x, back_y), (back_x - 3.0 * math.cos(angle), back_y + 3.0 * math.sin(angle))], fill=GOLD,
              width=2)
    return outlined(image)


def tool_cursor(kind):
    """A cursor of work, its head at the top left (its hot spot at 3, 3) and its handle down to the right: the axe
    over a tree, the pick over a mine, the hammer over a site."""
    image = canvas(CURSOR)
    draw = ImageDraw.Draw(image)
    draw.line([(4, 4), (13, 13)], fill=WOOD, width=2)
    if kind == "axe":
        draw.polygon([(1, 5), (5, 1), (8, 4), (4, 8)], fill=IRON_LIGHT)
        draw.line([(1, 5), (5, 1)], fill=HIGHLIGHT)
    elif kind == "pick":
        draw.line([(1, 7), (3, 3), (7, 1)], fill=IRON_LIGHT, width=2)
        draw.point((1, 8), fill=HIGHLIGHT)
        draw.point((8, 1), fill=HIGHLIGHT)
    else:
        draw.rectangle([1, 3, 7, 6], fill=IRON)
        draw.line([(1, 3), (7, 3)], fill=IRON_LIGHT)
    return outlined(image)


def cursor_image():
    """The cursor sheet: arrow, select, target, forbidden, then the eight scroll arrows from north clockwise, then
    the axe, the pick and the hammer (batch 2); the last cell is free."""
    image = canvas(CURSOR_COLUMNS * CURSOR, CURSOR_ROWS * CURSOR)
    arrow = canvas(CURSOR)
    draw = ImageDraw.Draw(arrow)
    draw.polygon([(1, 1), (1, 12), (4, 9), (7, 14), (9, 13), (6, 8), (10, 8)], fill=HIGHLIGHT)
    draw.line([(2, 3), (2, 9)], fill=BONE_DARK)
    select = canvas(CURSOR)
    draw = ImageDraw.Draw(select)
    for x, y, dx, dy in ((1, 1, 1, 1), (14, 1, -1, 1), (14, 14, -1, -1), (1, 14, 1, -1)):
        draw.line([(x, y), (x + 4 * dx, y)], fill=HIGHLIGHT, width=1)
        draw.line([(x, y), (x, y + 4 * dy)], fill=HIGHLIGHT, width=1)
    target = canvas(CURSOR)
    draw = ImageDraw.Draw(target)
    draw.ellipse([2, 2, 13, 13], outline=TARGET_RED, width=1)
    for a, b in (((7.5, 0), (7.5, 5)), ((7.5, 10), (7.5, 15)), ((0, 7.5), (5, 7.5)), ((10, 7.5), (15, 7.5))):
        draw.line([a, b], fill=TARGET_RED, width=1)
    forbidden = canvas(CURSOR)
    draw = ImageDraw.Draw(forbidden)
    draw.ellipse([2, 2, 13, 13], outline=TARGET_RED, width=2)
    draw.line([(4, 11), (11, 4)], fill=TARGET_RED, width=2)
    pictures = [outlined(arrow), outlined(select), outlined(target), outlined(forbidden)]
    pictures += [scroll_arrow(direction) for direction in range(8)]
    pictures += [tool_cursor(kind) for kind in ("axe", "pick", "hammer")]
    for index, picture in enumerate(pictures):
        image.alpha_composite(picture, ((index % CURSOR_COLUMNS) * CURSOR, (index // CURSOR_COLUMNS) * CURSOR))
    return image


def marks_image():
    """The selection marks: an ellipse under a unit (20 by 10), a building of 2 by 2 (36 by 18) and of 3 by 3 (52 by
    26) cells, in green (own), red (another side) and yellow (a mine), each centered in its cell of 52 by 26."""
    image = canvas(len(MARK_COLORS) * MARK_WIDTH, len(MARK_SIZES) * MARK_HEIGHT)
    draw = ImageDraw.Draw(image)
    for row, (width, height) in enumerate(MARK_SIZES):
        for column, color in enumerate(MARK_COLORS):
            left = column * MARK_WIDTH + (MARK_WIDTH - width) // 2
            top = row * MARK_HEIGHT + (MARK_HEIGHT - height) // 2
            draw.ellipse([left, top, left + width - 1, top + height - 1], outline=color[:3] + (150,), width=2)
            draw.ellipse([left, top, left + width - 1, top + height - 1], outline=color, width=1)
    return image


ICON = 10
FOOD_CAP = (196, 64, 48, 255)


def icons_image():
    """The resource icons of the bar of the frame, 10 by 10 pixels each: a gold coin, a log and a mushroom (the
    food)."""
    image = canvas(3 * ICON, ICON)
    coin = canvas(ICON)
    draw = ImageDraw.Draw(coin)
    draw.ellipse([1, 1, 8, 8], fill=GOLD)
    draw.ellipse([3, 3, 6, 6], outline=(178, 136, 46, 255))
    draw.point((3, 2), fill=GOLD_LIGHT)
    log = canvas(ICON)
    draw = ImageDraw.Draw(log)
    draw.rectangle([1, 3, 8, 7], fill=WOOD)
    draw.line([(1, 3), (8, 3)], fill=THATCH)
    draw.ellipse([6, 3, 8, 7], fill=THATCH)
    draw.point((7, 5), fill=BARK)
    food = canvas(ICON)
    draw = ImageDraw.Draw(food)
    draw.rectangle([4, 5, 5, 8], fill=BONE)
    draw.chord([1, 1, 8, 8], 180, 360, fill=FOOD_CAP)
    draw.point((3, 3), fill=BONE)
    draw.point((6, 2), fill=BONE)
    for index, picture in enumerate((coin, log, food)):
        image.alpha_composite(outlined(picture).crop((0, 0, ICON, ICON)), (index * ICON, 0))
    return image


# --- The panel (batch 3) ----------------------------------------------------------------------------------------------

SLICE = 24
SLICE_BORDER = 3
BUTTON = 32
COMMAND = 28
COMMAND_COLUMNS = 8
BADGE = 16
COMMANDS = ("move", "stop", "attack", "attack_move", "gather", "return", "build", "back", "cancel")
BUILDING_ICONS = ("great_hut", "crypt", "mushroom_farm", "graveyard", "war_camp", "bone_keep")
ICON_UNITS = ("goblin_digger", "goblin_raider", "goblin_slinger", "bone_thrall", "skeleton_guard", "skeleton_archer")
NEUTRAL = (150, 146, 140, 255)
STONE_DEEP = (34, 31, 38, 255)
STONE_MID = (48, 44, 52, 255)
BUTTON_STATES = {"normal": (STONE_MID, BONE_DARK), "focused": ((62, 58, 66, 255), BONE),
                 "pressed": (STONE_DEEP, BONE), "disabled": ((40, 38, 42, 255), (92, 88, 80, 255))}


def slab(width, height, face, rim, seed, sunk=False, grain=True):
    """A slab of dark stone of a size: an outline, a rim of bone (lit at the top left, darker at the bottom right, or
    the reverse when sunk), its face speckled unless it is stretched (a grain stretched shows as blotches)."""
    image = canvas(width, height, OUTLINE)
    draw = ImageDraw.Draw(image)
    light, shadow = (rim, BONE_DARK if rim != BONE_DARK else STONE_DARK)
    if sunk:
        light, shadow = shadow, light
    draw.rectangle([1, 1, width - 2, height - 2], fill=shadow)
    draw.line([(1, 1), (width - 2, 1)], fill=light)
    draw.line([(1, 1), (1, height - 2)], fill=light)
    draw.rectangle([2, 2, width - 3, height - 3], fill=face)
    noise = random.Random(seed)
    pixels = image.load()
    for y in range(3, height - 3 if grain else 3):
        for x in range(3, width - 3):
            roll = noise.random()
            if roll < 0.08:
                pixels[x, y] = tuple(max(0, channel - 8) for channel in face[:3]) + (255,)
            elif roll < 0.14:
                pixels[x, y] = tuple(min(255, channel + 8) for channel in face[:3]) + (255,)
    return image


def frame_image():
    """The nine-slice frame of the panel, of the top bar and of the tooltips, 24 by 24 pixels, borders of 3: dark
    stone edged with bone, its face plain since the frame is stretched."""
    return slab(SLICE, SLICE, STONE_DEEP, BONE_DARK, 301, grain=False)


def hud_image():
    """The texture of the HUD, the size of the frame: dark masonry in rows of blocks with staggered joints, mottled,
    shaded toward the bottom, with a rivet at the end of every row, laid inside the border of the top bar and of the
    side panel; transparent elsewhere, so that it is drawn over the frame and leaves the world visible."""
    image = canvas(WIDTH, HEIGHT)
    pixels = image.load()
    noise = random.Random(303)
    regions = ((SLICE_BORDER, SLICE_BORDER, WIDTH - SLICE_BORDER, 12 - SLICE_BORDER),
               (SLICE_BORDER, 12 + SLICE_BORDER, 128 - SLICE_BORDER, HEIGHT - SLICE_BORDER))
    for left, top, right, bottom in regions:
        row_height = 6 if bottom - top < 16 else 14
        for y in range(top, bottom):
            row = (y - top) // row_height
            shade = 1.0 - 0.25 * (y - top) / max(1, bottom - top)
            for x in range(left, right):
                block = (x - left + (row % 2) * 20) // 40
                tone = 1.0 + ((block * 7 + row * 13) % 5 - 2) * 0.05
                level = STONE_MID if (y - top) % row_height else STONE_DARK
                joint = (y - top) % row_height == 0 or (x - left + (row % 2) * 20) % 40 == 0
                factor = (0.8 if joint else tone) * shade * (1.0 + (noise.random() - 0.5) * 0.14)
                color = tuple(max(0, min(255, int(channel * factor))) for channel in (STONE_DARK if joint else level)[:3])
                pixels[x, y] = color + (255,)
        for y in range(top + row_height // 2, bottom, row_height):
            for x in (left + 2, right - 3):
                pixels[x, y] = BONE_DARK
    return image


def button_image(state):
    """A look of the command buttons, 32 by 32 pixels, borders of 4 in the nine-slice: normal, focused (a brighter
    rim), pressed (sunk) and disabled (dim)."""
    face, rim = BUTTON_STATES[state]
    return slab(BUTTON, BUTTON, face, rim, 302, sunk=state == "pressed")


def neutral(picture):
    """Turns the team parts of a picture (every light level of the key color) into the same levels of a neutral
    grey: an icon stands for a unit of either side."""
    entries = SHADING.template(DUSK, {TEAM[:3]: NEUTRAL[:3]})
    pixels = picture.load()
    for y in range(picture.height):
        for x in range(picture.width):
            color = pixels[x, y]
            if color[3] and color[:3] in entries:
                pixels[x, y] = entries[color[:3]] + (color[3],)
    return picture


def fitted(picture, size):
    """A picture cropped to what it draws and fitted into a square of a size, kept whole when it is small enough,
    reduced by a box filter else, centered, its bottom on the bottom of the square."""
    picture = picture.crop(picture.getbbox())
    if picture.width > size or picture.height > size:
        ratio = min(size / picture.width, size / picture.height)
        picture = picture.resize((max(1, round(picture.width * ratio)), max(1, round(picture.height * ratio))),
                                 Image.BOX)
    image = canvas(size)
    image.alpha_composite(picture, ((size - picture.width) // 2, size - picture.height))
    return image


def command_glyph(name):
    """The drawing of a command, 28 by 28 pixels, outlined: a boot (move), a raised hand (stop), a sword (attack),
    a sword and an arrow (attack-move), an axe and a pick (gather), a sack and a roof (return), a hammer (build), a
    curved arrow (back) and a red cross (cancel)."""
    image = canvas(COMMAND)
    draw = ImageDraw.Draw(image)
    if name == "move":
        draw.polygon([(9, 5), (15, 5), (15, 17), (22, 19), (22, 23), (7, 23), (7, 17)], fill=LEATHER)
        draw.line([(9, 5), (15, 5)], fill=THATCH)
        draw.line([(7, 22), (22, 22)], fill=BARK)
    elif name == "stop":
        draw.rounded_rectangle([8, 13, 20, 24], radius=3, fill=BONE)
        for left in (8, 11, 14, 17):
            draw.rectangle([left, 4 + abs(left - 13) // 2, left + 1, 14], fill=BONE)
            draw.line([(left + 2, 6), (left + 2, 13)], fill=BONE_DARK)
        draw.polygon([(5, 14), (8, 16), (8, 20), (5, 17)], fill=BONE)
        draw.line([(9, 20), (19, 20)], fill=BONE_DARK)
    elif name in ("attack", "attack_move"):
        draw.line([(6, 22), (20, 6)], fill=IRON_LIGHT, width=3)
        draw.line([(7, 22), (21, 7)], fill=IRON)
        draw.line([(5, 15), (12, 22)], fill=GOLD, width=2)
        draw.line([(3, 25), (7, 21)], fill=LEATHER, width=2)
        if name == "attack_move":
            draw.polygon([(16, 18), (26, 18), (26, 15), (27, 15), (27, 26), (26, 26), (26, 23), (16, 23)], fill=GOLD)
            draw.polygon([(22, 13), (27, 20), (22, 28)], fill=GOLD)
    elif name == "gather":
        draw.line([(5, 23), (16, 7)], fill=WOOD, width=2)
        draw.polygon([(13, 4), (20, 4), (19, 11), (14, 9)], fill=IRON_LIGHT)
        draw.line([(23, 23), (12, 7)], fill=WOOD, width=2)
        draw.line([(7, 9), (12, 6), (17, 7)], fill=IRON, width=2)
    elif name == "return":
        draw.polygon([(14, 3), (25, 12), (3, 12)], fill=THATCH)
        draw.line([(3, 12), (14, 3), (25, 12)], fill=THATCH_DARK)
        draw.ellipse([8, 13, 20, 25], fill=LEATHER)
        draw.rectangle([12, 11, 16, 14], fill=LEATHER)
        draw.point((14, 19), fill=GOLD)
        draw.point((12, 21), fill=GOLD)
    elif name == "build":
        draw.line([(8, 24), (18, 10)], fill=WOOD, width=3)
        draw.polygon([(11, 6), (20, 3), (24, 10), (15, 13)], fill=IRON)
        draw.line([(11, 6), (20, 3)], fill=IRON_LIGHT)
    elif name == "back":
        draw.arc([6, 6, 24, 22], 270, 90 + 360, fill=BONE, width=3)
        draw.polygon([(4, 6), (13, 1), (13, 11)], fill=BONE)
    else:
        draw.line([(6, 6), (21, 21)], fill=TARGET_RED, width=4)
        draw.line([(21, 6), (6, 21)], fill=TARGET_RED, width=4)
    return outlined(image)


def commands_image():
    """The icons of the panel, 28 by 28 pixels, 8 a row: the 9 commands, the 6 units (their idle figure facing down,
    their team parts grey), the 6 buildings and the gold mine (their complete look, reduced)."""
    pictures = [command_glyph(name) for name in COMMANDS]
    pictures += [fitted(neutral(figure(kind, 0, "idle", 0)), COMMAND) for kind in ICON_UNITS]
    makers = {"great_hut": great_hut, "crypt": crypt, "mushroom_farm": mushroom_farm, "graveyard": graveyard,
              "war_camp": war_camp, "bone_keep": bone_keep}
    pictures += [fitted(neutral(makers[name]()), COMMAND - 2) for name in BUILDING_ICONS]
    pictures.append(fitted(mine("still"), COMMAND - 2))
    image = canvas(COMMAND_COLUMNS * COMMAND, -(-len(pictures) // COMMAND_COLUMNS) * COMMAND)
    for index, picture in enumerate(pictures):
        left = (index % COMMAND_COLUMNS) * COMMAND + (COMMAND - picture.width) // 2
        top = (index // COMMAND_COLUMNS) * COMMAND + (COMMAND - picture.height) // 2
        image.alpha_composite(picture, (left, top))
    return image


def badges_image():
    """The small icons of the units, 16 by 16 pixels, for the grid of a selection of several units and the training
    queue: the head and shoulders of their idle figure facing down, their team parts grey."""
    image = canvas(len(ICON_UNITS) * BADGE, BADGE)
    for index, kind in enumerate(ICON_UNITS):
        picture = neutral(figure(kind, 0, "idle", 0))
        box = picture.getbbox()
        middle = (box[0] + box[2]) // 2
        image.alpha_composite(picture.crop((middle - BADGE // 2, box[1], middle + BADGE // 2, box[1] + BADGE)),
                              (index * BADGE, 0))
    return image


# --- Particles --------------------------------------------------------------------------------------------------------

PARTICLES_DIR = os.path.join(ROOT, "particles")


def particles():
    """The particle definition files of batch 2 (ADR-0211, ADR-0214), drawn with the white pixel images/speck.png."""
    header = {"format": "lionengine.particles", "version": 1}
    files = {
        "chips.json": {"comment": "Wood chips of a stroke on a tree: thrown up and aside, falling.",
                       "direction": {"angle": 90, "spread": 140}, "speed": [1.0, 2.5], "life": [0.25, 0.5],
                       "gravity": [0, -9], "drag": 1, "size": {"start": [0.08, 0.12], "end": 0.06},
                       "color": {"start": "#8C6A40", "end": "#5A4028"}, "opacity": {"start": 1, "end": 0}},
        "leaves.json": {"comment": "Leaves of a tree that falls: scattered all around, drifting down slowly.",
                        "direction": {"angle": 90, "spread": 360}, "speed": [0.4, 1.4], "life": [0.8, 1.4],
                        "gravity": [0, -1.5], "drag": 2, "size": {"start": [0.1, 0.16], "end": 0.1},
                        "color": {"start": "#42623A", "end": "#2A4630"}, "opacity": {"start": 1, "end": 0}},
        "glint.json": {"comment": "Glints of gold of a worker out of a mine with gold.",
                       "direction": {"angle": 90, "spread": 120}, "speed": [0.5, 1.2], "life": [0.3, 0.6],
                       "gravity": [0, -2], "size": {"start": 0.1, "end": 0.02},
                       "color": {"start": "#FFE896", "end": "#E8BA48"}, "opacity": {"start": 1, "end": 0},
                       "blend": "ADDITIVE"},
        "dust.json": {"comment": "Dust of a hammer stroke, and the ring of a site started or a building complete.",
                      "direction": {"angle": 90, "spread": 360}, "speed": [0.3, 1.0], "life": [0.4, 0.8],
                      "drag": 3, "size": {"start": [0.15, 0.25], "end": 0.4},
                      "color": {"start": "#8A7A5C", "end": "#5A5040"}, "opacity": {"start": 0.7, "end": 0}},
    }
    for name, body in files.items():
        write_json(PARTICLES_DIR, name, {**header, **body})


# --- Title and backdrop -----------------------------------------------------------------------------------------------

TITLE_WIDTH, TITLE_HEIGHT = 320, 64
TITLE_SCALE = 4
WIDTH, HEIGHT = 640, 360


def title():
    """The title BOG AND BONE in big letters of the font glyphs: BOG in moss green, AND in ash, BONE in bone white,
    each lighter at its top, outlined, over a soft shadow."""
    image = canvas(TITLE_WIDTH, TITLE_HEIGHT)
    text = "BOG AND BONE"
    advance = 6 * TITLE_SCALE
    left = (TITLE_WIDTH - (len(text) * advance - TITLE_SCALE)) // 2
    top = 16
    letters = canvas(TITLE_WIDTH, TITLE_HEIGHT)
    pixels = letters.load()
    ramps = {"BOG": ((150, 182, 96), (64, 92, 48)), "AND": ((170, 160, 150), (96, 88, 84)),
             "BONE": ((246, 240, 220), (168, 156, 130))}
    words = ["BOG"] * 3 + [None] + ["AND"] * 3 + [None] + ["BONE"] * 4
    for index, character in enumerate(text):
        if character == " ":
            continue
        top_color, bottom_color = ramps[words[index]]
        rows = RALLY.FONT[character].split(" ")
        for row, line in enumerate(rows):
            for column, value in enumerate(line):
                if value != "#":
                    continue
                for dy in range(TITLE_SCALE):
                    for dx in range(TITLE_SCALE):
                        y = row * TITLE_SCALE + dy
                        weight = y / (len(rows) * TITLE_SCALE - 1)
                        color = tuple(int(a + (b - a) * weight) for a, b in zip(top_color, bottom_color)) + (255,)
                        pixels[left + index * advance + column * TITLE_SCALE + dx, top + y] = color
    shadow = canvas(TITLE_WIDTH, TITLE_HEIGHT)
    source, shade = letters.load(), shadow.load()
    for y in range(TITLE_HEIGHT):
        for x in range(TITLE_WIDTH):
            if source[x, y][3] and x + 3 < TITLE_WIDTH and y + 3 < TITLE_HEIGHT:
                shade[x + 3, y + 3] = (8, 6, 12, 150)
    image.alpha_composite(shadow)
    image.alpha_composite(outlined(outlined(letters)))
    return image


def backdrop():
    """The menu picture: the marsh at dusk, a violet sky warming to the horizon under a pale moon, a far line of dead
    trees, black water holding the sky, the goblin hut glowing on the left and the crypt in its cold light on the
    right, reeds in front and bands of fog."""
    rng = random.Random(90)
    image = canvas(WIDTH, HEIGHT)
    pixels = image.load()
    horizon = 212
    sky = ((26, 20, 42), (88, 54, 76), (184, 104, 70))
    for y in range(HEIGHT):
        for x in range(WIDTH):
            if y < horizon:
                t = y / horizon
                first, second, weight = (sky[0], sky[1], t / 0.7) if t < 0.7 else (sky[1], sky[2], (t - 0.7) / 0.3)
            else:
                t = (y - horizon) / (HEIGHT - horizon)
                first, second, weight = sky[2], (10, 12, 18), min(1.0, t * 2.2)
                first = tuple(int(value * 0.55) for value in first)
            color = tuple(int(a + (b - a) * weight) for a, b in zip(first, second))
            pixels[x, y] = color + (255,)
    draw = ImageDraw.Draw(image)
    for radius, alpha in ((44, 24), (30, 40), (22, 70)):
        glow = canvas(WIDTH, HEIGHT)
        ImageDraw.Draw(glow).ellipse([470 - radius, 70 - radius, 470 + radius, 70 + radius],
                                     fill=(230, 214, 190, alpha))
        image.alpha_composite(glow)
    draw.ellipse([452, 52, 488, 88], fill=(236, 226, 204, 255))
    draw.ellipse([458, 58, 470, 68], fill=(214, 204, 186, 255))
    for _ in range(9):
        y = rng.randrange(30, 170)
        x = rng.randrange(-80, WIDTH)
        cloud = canvas(WIDTH, HEIGHT)
        ImageDraw.Draw(cloud).ellipse([x, y, x + rng.randrange(120, 260), y + rng.randrange(6, 14)],
                                      fill=(30, 22, 44, 120))
        image.alpha_composite(cloud)
    height = 0.0
    for x in range(WIDTH):
        height += rng.uniform(-0.8, 0.8)
        height = max(-6.0, min(6.0, height))
        top = horizon - 10 + int(height)
        draw.line([(x, top), (x, horizon + 2)], fill=(30, 26, 36, 255))
        if rng.random() < 0.04:
            spike = rng.randrange(8, 26)
            draw.line([(x, top - spike), (x, top)], fill=(30, 26, 36, 255))
            draw.line([(x, top - spike // 2), (x + rng.choice((-3, 3)), top - spike // 2 - 4)],
                      fill=(30, 26, 36, 255))
    for y in range(horizon + 4, HEIGHT, 3):
        for _ in range(4):
            x = rng.randrange(0, WIDTH)
            length = rng.randrange(10, 50)
            color = image.getpixel((x, max(0, 2 * horizon - y - 40)))
            draw.line([(x, y), (x + length, y)], fill=tuple(int(c * 0.7) for c in color[:3]) + (255,))
    for y in range(horizon + 4, HEIGHT, 3):
        spread = 4 + (y - horizon) // 10
        glint = canvas(WIDTH, HEIGHT)
        left = 470 - spread + rng.randrange(-2, 3)
        ImageDraw.Draw(glint).line([(left, y), (left + 2 * spread, y)], fill=(214, 204, 184, 70))
        image.alpha_composite(glint)
    for left, right, top in ((0, 230, 262), (400, 640, 250)):
        draw.polygon([(left, HEIGHT), (left, top + 8), ((left + right) // 2, top), (right, top + 10),
                      (right, HEIGHT)], fill=(22, 24, 20, 255))
    for step in range(14):
        puff = canvas(WIDTH, HEIGHT)
        ImageDraw.Draw(puff).ellipse([116 + step * 3, 156 - step * 8, 128 + step * 5, 166 - step * 7],
                                     fill=(96, 84, 100, 34))
        image.alpha_composite(puff)
    draw.rectangle([80, 216, 160, 262], fill=(30, 24, 22, 255))
    draw.polygon([(62, 224), (120, 160), (178, 224)], fill=(40, 32, 26, 255))
    draw.polygon([(70, 222), (120, 166), (124, 168), (80, 222)], fill=(54, 44, 34, 255))
    draw.rectangle([110, 238, 130, 262], fill=(214, 110, 46, 255))
    draw.ellipse([110, 230, 130, 246], fill=(214, 110, 46, 255))
    draw.rectangle([115, 244, 125, 262], fill=(250, 186, 86, 255))
    draw.rectangle([92, 232, 98, 238], fill=(200, 100, 44, 255))
    draw.line([(168, 166), (168, 230)], fill=(36, 30, 26, 255), width=2)
    draw.polygon([(169, 166), (184, 170), (169, 178)], fill=(120, 30, 34, 255))
    draw.rectangle([486, 196, 590, 250], fill=(36, 36, 44, 255))
    draw.polygon([(478, 200), (538, 160), (598, 200)], fill=(30, 30, 40, 255))
    draw.rectangle([494, 198, 502, 250], fill=(48, 48, 58, 255))
    draw.rectangle([574, 198, 582, 250], fill=(48, 48, 58, 255))
    draw.rectangle([524, 214, 552, 250], fill=(40, 70, 88, 255))
    draw.rectangle([530, 222, 546, 250], fill=(90, 150, 170, 255))
    draw.ellipse([532, 174, 544, 186], fill=(170, 164, 146, 255))
    draw.polygon([(532, 200), (544, 200), (544, 212), (538, 216), (532, 212)], fill=(40, 70, 130, 255))
    for _ in range(140):
        x = rng.randrange(0, WIDTH)
        bottom = HEIGHT - rng.randrange(0, 30)
        height_reed = rng.randrange(14, 46)
        draw.line([(x, bottom), (x + rng.randrange(-3, 4), bottom - height_reed)], fill=(18, 20, 14, 255))
    fog = canvas(WIDTH, HEIGHT)
    mist = fog.load()
    for y in range(HEIGHT):
        strength = sum(max(0.0, 1.0 - abs(y - center) / 14.0) for center in (226, 290, 334))
        if strength > 0.0:
            for x in range(WIDTH):
                mist[x, y] = (150, 140, 150, int(30 * strength * (0.75 + 0.25 * math.sin(x / 37.0))))
    image.alpha_composite(fog)
    shade = canvas(WIDTH, HEIGHT)
    dark = shade.load()
    for y in range(60, 340):
        for x in range(150, 490):
            distance = math.hypot((x - 320) / 170.0, (y - 200) / 140.0)
            if distance < 1.0:
                dark[x, y] = (8, 6, 12, int(70 * (1.0 - distance) ** 0.7))
    image.alpha_composite(shade)
    return image


# --- Sounds -----------------------------------------------------------------------------------------------------------

def write_wav(name, samples):
    """Writes mono 16-bit PCM at 22.05 kHz, scaled to a peak of 0.9."""
    peak = max(abs(value) for value in samples) or 1.0
    with wave.open(os.path.join(SOUNDS, name), "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(b"".join(struct.pack("<h", int(value / peak * 0.9 * 32000)) for value in samples))


def smooth(samples, weight):
    """A one-pole low-pass filter: the closer the weight to 1, the darker the sound."""
    value, out = 0.0, []
    for sample in samples:
        value = value * weight + sample * (1.0 - weight)
        out.append(value)
    return out


def hertz(semitone):
    """The frequency of a note given in semitones from A4."""
    return 440.0 * 2 ** (semitone / 12)


def chatter(pitches, step, shape, volume, duty=0.5):
    """A voice made of short syllables: each a pitch sliding to the next, the shape of the throat."""
    tracks = []
    for index, (start, end) in enumerate(zip(pitches, pitches[1:])):
        tracks.append((index * step, sweep(start, end, step * 0.9, shape, 3.0, volume)))
    return tracks


def rattle(count, spacing, darkness):
    """Bones knocking: short clicks of noise, each a little darker."""
    return [(index * spacing, smooth(note(0, 0.035, "noise", 14.0, 0.6), darkness + index * 0.03))
            for index in range(count)]


def sounds():
    """Effects of batch 1: the menu (move, choice, back), the voices of each faction when its units are selected and
    when they take an order (2 variants each) and an order refused."""
    write_wav("menu_move.wav", mix((0.0, note(hertz(-5), 0.05, "triangle", 8.0, 0.5)),
                                   (0.0, note(1900, 0.025, "sine", 14.0, 0.1))))
    write_wav("menu_choice.wav", mix(*melody([(-5, 1), (2, 2)], 0.06, "triangle", 5.0, 0.5),
                                     (0.04, smooth(note(0, 0.05, "noise", 10.0, 0.25), 0.5))))
    write_wav("menu_back.wav", mix(*melody([(2, 1), (-7, 2)], 0.06, "triangle", 5.0, 0.5)))
    write_wav("goblin_select_1.wav", smooth(mix(*chatter([620, 840, 700], 0.07, "square", 0.4, 0.3)), 0.45))
    write_wav("goblin_select_2.wav", smooth(mix(*chatter([520, 760, 560, 900], 0.055, "square", 0.4)), 0.45))
    write_wav("goblin_order_1.wav", smooth(mix(*chatter([700, 980, 760, 1100], 0.05, "square", 0.42)), 0.4))
    write_wav("goblin_order_2.wav", smooth(mix(*chatter([480, 860, 1020], 0.06, "square", 0.42)), 0.4))
    write_wav("skeleton_select_1.wav", mix(*rattle(4, 0.045, 0.3), (0.0, sweep(150, 120, 0.3, "sine", 4.0, 0.4))))
    write_wav("skeleton_select_2.wav", mix(*rattle(3, 0.06, 0.35), (0.02, sweep(130, 100, 0.35, "sine", 4.0, 0.4))))
    write_wav("skeleton_order_1.wav", mix(*rattle(5, 0.035, 0.25), (0.0, sweep(170, 110, 0.25, "square", 5.0, 0.2))))
    write_wav("skeleton_order_2.wav", mix(*rattle(2, 0.08, 0.3), (0.0, sweep(120, 160, 0.28, "sine", 4.0, 0.4))))
    write_wav("refused.wav", mix(*melody([(-14, 1), (-15, 2)], 0.07, "square", 4.0, 0.3)))


def economy_sounds():
    """Effects of batch 2: a stroke on a tree, a tree felled, gold and wood dropped at the hall, a worker into the
    mine, a hammer stroke, a construction complete, a training complete, a mine caved in, a building placed."""
    write_wav("stroke.wav", mix((0.0, smooth(note(0, 0.05, "noise", 14.0, 0.7), 0.35)),
                                (0.0, note(150, 0.09, "sine", 10.0, 0.6))))
    write_wav("felled.wav", mix((0.0, sweep(420, 160, 0.35, "square", 3.0, 0.15)),
                                (0.3, smooth(note(0, 0.5, "noise", 5.0, 0.8), 0.7)),
                                (0.32, note(70, 0.4, "sine", 6.0, 0.7))))
    write_wav("gold_drop.wav", mix((0.0, note(2093, 0.12, "sine", 12.0, 0.4)),
                                   (0.05, note(2637, 0.14, "sine", 10.0, 0.35)),
                                   (0.1, note(3136, 0.16, "sine", 9.0, 0.3))))
    write_wav("wood_drop.wav", mix((0.0, note(196, 0.1, "triangle", 12.0, 0.6)),
                                   (0.08, note(165, 0.12, "triangle", 12.0, 0.6)),
                                   (0.0, smooth(note(0, 0.06, "noise", 16.0, 0.3), 0.5))))
    write_wav("mine_in.wav", mix((0.0, smooth(note(0, 0.08, "noise", 12.0, 0.5), 0.8)),
                                 (0.14, smooth(note(0, 0.08, "noise", 12.0, 0.35), 0.85)),
                                 (0.28, smooth(note(0, 0.08, "noise", 12.0, 0.2), 0.9))))
    write_wav("hammer.wav", mix((0.0, note(880, 0.08, "sine", 18.0, 0.5)),
                                (0.0, smooth(note(0, 0.03, "noise", 20.0, 0.5), 0.3)),
                                (0.0, note(220, 0.06, "triangle", 14.0, 0.4))))
    write_wav("built.wav", mix(*melody([(-5, 1), (-2, 1), (2, 1), (7, 3)], 0.09, "triangle", 4.0, 0.5)))
    write_wav("trained.wav", mix(*melody([(0, 1), (7, 2)], 0.08, "square", 5.0, 0.3)))
    write_wav("caved.wav", mix((0.0, smooth(note(0, 0.9, "noise", 3.0, 0.9), 0.9)),
                               (0.0, sweep(90, 45, 0.8, "sine", 3.0, 0.6))))
    write_wav("placed.wav", mix((0.0, note(120, 0.12, "sine", 9.0, 0.7)),
                                (0.06, note(660, 0.05, "square", 16.0, 0.15))))


def network_sounds():
    """Effects of batch 6 (ADR-0288): a line of the chat received, a player joined, a player left."""
    write_wav("chat.wav", mix((0.0, note(hertz(7), 0.05, "sine", 12.0, 0.35)),
                              (0.06, note(hertz(14), 0.07, "sine", 10.0, 0.3))))
    write_wav("joined.wav", mix(*melody([(-5, 1), (0, 1), (4, 2)], 0.07, "triangle", 5.0, 0.45)))
    write_wav("left.wav", mix(*melody([(4, 1), (0, 1), (-5, 2)], 0.08, "triangle", 4.5, 0.4)))


# --- Music ------------------------------------------------------------------------------------------------------------

# D minor; a chord is its root in semitones from A4 and whether its third is minor.
MENU_BARS = ((-19, 3), (-19, 3), (-23, 4), (-24, 4), (-19, 3), (-16, 4), (-14, 3), (-24, 4), (-19, 3), (-23, 4),
             (-14, 3), (-24, 4))
MENU_THEME = ((0, -7, 2), (2, -5, 1), (3, -4, 1), (4, -2, 2), (6, -4, 2), (8, -7, 3), (10, -9, 1), (11, -12, 1),
              (12, -7, 2), (14, -5, 1), (15, -7, 1), (16, -9, 2), (18, -10, 2), (20, -12, 3), (22, -14, 2),
              (24, -7, 2), (26, -5, 2), (28, -4, 3), (31, -2, 1), (32, -4, 2), (34, -7, 2), (36, -9, 2),
              (38, -12, 2), (40, -10, 2), (42, -12, 2), (44, -7, 4))
MARCH_BARS = ((-19, 3), (-19, 3), (-23, 4), (-24, 4), (-19, 3), (-14, 3), (-24, 4), (-19, 3)) * 2 + (
    (-23, 4), (-26, 4), (-24, 4), (-19, 3))
HORN = ((0.0, -7, 1.0), (1.0, -7, 0.5), (1.5, -2, 0.5), (2.0, 0, 1.5), (4.0, -2, 1.0), (5.0, -4, 1.0),
        (6.0, -7, 2.0))


class Score:
    """A loop being written: samples added at times, the tails of the end wrapping to the start so that it loops
    without a seam."""

    def __init__(self, seconds):
        self.total = int(seconds * RATE)
        self.out = [0.0] * self.total

    def add(self, start, samples):
        offset = int(start * RATE)
        for index, value in enumerate(samples):
            self.out[(offset + index) % self.total] += value

    def write(self, name):
        """Writes the loop as an OGG Vorbis file, through a temporary WAV file."""
        temporary = os.path.join(SOUNDS, name + "-source.wav")
        write_wav(name + "-source.wav", self.out)
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", temporary, "-c:a", "libvorbis", "-q:a", "3",
                        "-bitexact", "-map_metadata", "-1", os.path.join(SOUNDS, name + ".ogg")], check=True)
        os.remove(temporary)


def pad(frequency, seconds, volume, attack, release, partials=(1.0, 0.5, 0.33), vibrato=0.0):
    """A held tone: a few partials, a slow attack and release, an optional vibrato."""
    count = int(seconds * RATE)
    rise, fall = max(1, int(attack * RATE)), max(1, int(release * RATE))
    samples = []
    for index in range(count):
        t = index / RATE
        envelope = min(1.0, index / rise, (count - index) / fall)
        bend = 1.0 + vibrato * math.sin(math.tau * 5.0 * t)
        value = sum(weight * math.sin(math.tau * frequency * (number + 1) * bend * t)
                    for number, weight in enumerate(partials))
        samples.append(value * envelope * volume)
    return samples


def bell(frequency, volume):
    """A bell: a struck tone with inharmonic partials that die at different speeds."""
    count = int(3.0 * RATE)
    return [(math.sin(math.tau * frequency * index / RATE) * math.exp(-1.6 * index / RATE)
             + 0.5 * math.sin(math.tau * frequency * 2.76 * index / RATE) * math.exp(-3.5 * index / RATE))
            * min(1.0, index / 40.0) * volume for index in range(count)]


def drum(volume, low=72.0):
    """A frame drum: a falling thud and a short slap of skin."""
    return mix((0.0, sweep(low, low * 0.5, 0.45, "sine", 5.0, volume)),
               (0.0, smooth(note(0, 0.08, "noise", 12.0, volume * 0.4), 0.7)))


def menu_music():
    """The menu theme: a low drone, a bell on the first beat of every other bar and a slow theme on a reed, D minor,
    60 beats a minute, 12 bars of 4 beats (48 s), looped."""
    beat = 1.0
    score = Score(len(MENU_BARS) * 4 * beat)
    for index, (root, third) in enumerate(MENU_BARS):
        start = index * 4 * beat
        score.add(start, pad(hertz(root - 12), 4.0 + 1.2, 0.16, 1.0, 1.2))
        score.add(start, pad(hertz(root - 5), 4.0 + 1.2, 0.07, 1.2, 1.2))
        score.add(start + 0.3, pad(hertz(root + third), 3.6, 0.045, 1.0, 1.0))
        if index % 2 == 0:
            score.add(start, bell(hertz(root + 24), 0.12))
    for when, semitone, length in MENU_THEME:
        score.add(when * beat, pad(hertz(semitone), length * beat * 0.98, 0.11, 0.08, 0.25,
                                   (1.0, 0.0, 0.45, 0.0, 0.22), 0.006))
    score.write("music_menu")


def march_music():
    """The march of a match: a frame drum, low strings and a horn call every 8 bars, D minor, 75 beats a minute, 20
    bars of 4 beats (64 s), looped."""
    beat = 60.0 / 75.0
    score = Score(len(MARCH_BARS) * 4 * beat)
    for index, (root, third) in enumerate(MARCH_BARS):
        start = index * 4 * beat
        for interval, volume in ((-12, 0.12), (-5, 0.06), (third, 0.05), (7, 0.035)):
            score.add(start, pad(hertz(root + interval), 4 * beat + 0.6, volume, 0.4, 0.6,
                                 (1.0, 0.6, 0.4, 0.25, 0.15)))
        for hit in range(4):
            score.add(start + hit * beat, drum(0.5 if hit in (0, 2) else 0.3))
        score.add(start + 3.5 * beat, drum(0.18, 96.0))
        if index % 8 == 0:
            for when, semitone, length in HORN:
                score.add(start + when * beat, pad(hertz(semitone - 12), length * beat * 0.95, 0.12, 0.06, 0.2,
                                                   (1.0, 0.7, 0.5, 0.35, 0.2, 0.1)))
    score.write("music_march")


# --- Fog (batch 4) ----------------------------------------------------------------------------------------------------

FOG_COLUMNS = 16
FOG_SOFT = 8.0
SHROUD = (8, 6, 12)
VEIL_ALPHA = 128


def fog_tile(mask, alpha):
    """A tile of the fog of one of the 47 shapes: black over the filled part, fading to clear over FOG_SOFT pixels
    toward each open side and around each open corner, so that the edge of the explored land is soft."""
    image = canvas(TILE)
    pixels = image.load()
    for y in range(TILE):
        for x in range(TILE):
            inside = depth(mask, x, y, 0, FOG_SOFT)
            share = max(0.0, min(1.0, inside / FOG_SOFT))
            pixels[x, y] = SHROUD + (int(round(alpha * share)),)
    return image


def fog_image(alpha):
    """A fog layer: the 47 shapes, 16 a row (256 by 48)."""
    image = canvas(FOG_COLUMNS * TILE, -(-len(SHAPES) // FOG_COLUMNS) * TILE)
    for rank, mask in enumerate(SHAPES):
        image.alpha_composite(fog_tile(mask, alpha), ((rank % FOG_COLUMNS) * TILE, (rank // FOG_COLUMNS) * TILE))
    return image


# --- Shots (batch 4) --------------------------------------------------------------------------------------------------

SHOT = 8


def shots_image():
    """The shots: an arrow pointing right (turned by the render), a sling stone and their shadow, 8 by 8 each."""
    image = canvas(3 * SHOT, SHOT)
    draw = ImageDraw.Draw(image)
    draw.line([(1, 4), (6, 4)], fill=WOOD)
    draw.polygon([(5, 2), (7, 4), (5, 6)], fill=IRON_LIGHT)
    draw.point((0, 3), fill=BONE)
    draw.point((0, 5), fill=BONE)
    draw.point((1, 3), fill=BONE_DARK)
    draw.point((1, 5), fill=BONE_DARK)
    draw.ellipse([SHOT + 2, 2, SHOT + 5, 5], fill=STONE_DARK)
    draw.point((SHOT + 3, 3), fill=STONE_LIGHT)
    draw.ellipse([2 * SHOT + 1, 3, 2 * SHOT + 6, 5], fill=(10, 8, 14, 110))
    return image


# --- Particles of batch 4 ---------------------------------------------------------------------------------------------

def battle_particles():
    """The particle definition files of batch 4: ichor of a goblin hurt, bone shards of a skeleton hurt or fallen,
    the fire and the smoke of a building damaged, the debris of a building that falls, the puff of a sling stone."""
    header = {"format": "lionengine.particles", "version": 1}
    files = {
        "ichor.json": {"comment": "Dark green drops of a blow on a goblin: thrown up and aside, falling.",
                       "direction": {"angle": 90, "spread": 150}, "speed": [0.8, 2.0], "life": [0.25, 0.5],
                       "gravity": [0, -9], "drag": 1, "size": {"start": [0.08, 0.14], "end": 0.05},
                       "color": {"start": "#3A6A2A", "end": "#1E3A18"}, "opacity": {"start": 1, "end": 0.2}},
        "bones.json": {"comment": "Bone shards of a blow on a skeleton and of a skeleton that falls apart.",
                       "direction": {"angle": 90, "spread": 170}, "speed": [0.8, 2.4], "life": [0.3, 0.6],
                       "gravity": [0, -10], "drag": 1, "size": {"start": [0.08, 0.12], "end": 0.08},
                       "color": {"start": "#DED6BE", "end": "#A09880"}, "opacity": {"start": 1, "end": 0.3}},
        "fire.json": {"comment": "Flames of a building under half of its health: rising, shrinking, glowing.",
                      "direction": {"angle": 90, "spread": 40}, "speed": [0.6, 1.4], "life": [0.3, 0.6],
                      "gravity": [0, 1], "size": {"start": [0.25, 0.4], "end": 0.06},
                      "color": {"start": "#FFC850", "end": "#C83C1E"}, "opacity": {"start": 1, "end": 0},
                      "blend": "ADDITIVE"},
        "smoke.json": {"comment": "Smoke of a building under a quarter of its health: rising slowly, growing.",
                       "direction": {"angle": 90, "spread": 30}, "speed": [0.4, 0.9], "life": [1.0, 1.8],
                       "gravity": [0.3, 0.4], "drag": 0.5, "size": {"start": [0.3, 0.45], "end": 1.0},
                       "color": {"start": "#3C383A", "end": "#5A5658"}, "opacity": {"start": 0.6, "end": 0}},
        "debris.json": {"comment": "Debris and dust of a building that falls: thrown all around, falling, fading.",
                        "direction": {"angle": 90, "spread": 360}, "speed": [1.0, 3.5], "life": [0.5, 1.2],
                        "gravity": [0, -6], "drag": 1.5, "size": {"start": [0.12, 0.3], "end": 0.2},
                        "color": {"start": "#6E5A40", "end": "#4A4038"}, "opacity": {"start": 1, "end": 0}},
        "pebble.json": {"comment": "A puff where a sling stone hits or falls.",
                        "direction": {"angle": 90, "spread": 180}, "speed": [0.3, 0.9], "life": [0.2, 0.4],
                        "drag": 3, "size": {"start": [0.08, 0.14], "end": 0.2},
                        "color": {"start": "#8A8478", "end": "#5E5A54"}, "opacity": {"start": 0.8, "end": 0}},
    }
    for name, body_ in files.items():
        write_json(PARTICLES_DIR, name, {**header, **body_})


# --- Sounds of batch 4 ------------------------------------------------------------------------------------------------

def battle_sounds():
    """Effects of batch 4: the cleaver and the sword of a blow, the whirl of a sling and the bow of an arrow, hits on
    flesh, on bone and on a building, the death of a goblin, a skeleton falling apart, a building falling, the horn of
    the alarm, and the stingers of a victory and of a defeat."""
    write_wav("cleaver.wav", mix((0.0, sweep(900, 300, 0.12, "square", 6.0, 0.15)),
                                 (0.08, smooth(note(0, 0.08, "noise", 12.0, 0.6), 0.55)),
                                 (0.08, note(160, 0.1, "sine", 12.0, 0.5))))
    write_wav("sword.wav", mix((0.0, sweep(1800, 900, 0.1, "sine", 5.0, 0.25)),
                               (0.06, note(1320, 0.2, "triangle", 10.0, 0.35)),
                               (0.06, note(1980, 0.15, "sine", 12.0, 0.2))))
    write_wav("sling.wav", mix((0.0, smooth(sweep(220, 420, 0.25, "sine", 1.0, 0.4, wobble=0.3), 0.3)),
                               (0.0, smooth(note(0, 0.28, "noise", 4.0, 0.25), 0.8))))
    write_wav("bow.wav", mix((0.0, note(110, 0.18, "triangle", 10.0, 0.6)),
                             (0.0, sweep(600, 200, 0.06, "square", 8.0, 0.1)),
                             (0.02, smooth(note(0, 0.12, "noise", 10.0, 0.25), 0.6))))
    write_wav("hit_flesh.wav", mix((0.0, smooth(note(0, 0.09, "noise", 10.0, 0.7), 0.85)),
                                   (0.0, note(90, 0.12, "sine", 10.0, 0.6))))
    write_wav("hit_bone.wav", mix(*rattle(3, 0.03, 0.2), (0.0, note(700, 0.06, "square", 16.0, 0.2))))
    write_wav("hit_building.wav", mix((0.0, smooth(note(0, 0.12, "noise", 8.0, 0.7), 0.75)),
                                      (0.0, note(70, 0.18, "sine", 8.0, 0.7)),
                                      (0.04, note(140, 0.1, "triangle", 10.0, 0.3))))
    write_wav("goblin_death.wav", smooth(mix(*chatter([900, 600, 380, 240], 0.09, "square", 0.45)), 0.5))
    write_wav("skeleton_collapse.wav", mix(*rattle(8, 0.04, 0.25), (0.0, sweep(160, 70, 0.4, "sine", 4.0, 0.4))))
    write_wav("building_fall.wav", mix((0.0, smooth(note(0, 1.2, "noise", 2.5, 0.9), 0.88)),
                                       (0.0, sweep(80, 35, 1.0, "sine", 2.0, 0.8)),
                                       (0.2, smooth(note(0, 0.6, "noise", 4.0, 0.5), 0.7))))
    write_wav("alarm.wav", mix(*[(when, pad(hertz(semitone - 12), length, 0.5, 0.04, 0.12,
                                            (1.0, 0.8, 0.6, 0.4, 0.25, 0.12)))
                                 for when, semitone, length in ((0.0, -7, 0.3), (0.35, -7, 0.3), (0.7, 0, 0.8))]))
    write_wav("stinger_victory.wav", mix(*melody([(-7, 1), (-2, 1), (2, 1), (5, 4)], 0.11, "square", 3.0, 0.35),
                                         (0.0, drum(0.6))))
    write_wav("stinger_defeat.wav", mix(*melody([(2, 2), (1, 2), (-2, 2), (-7, 5)], 0.13, "triangle", 2.5, 0.45),
                                        (0.0, drum(0.5, 56.0))))


# --- Music of batch 4 -------------------------------------------------------------------------------------------------

def battle_music():
    """The battle layer: war drums and brass over the march, the same 20 bars at 75 beats a minute (64 s), looped,
    so that it starts with the march and fades in and out over it."""
    beat = 60.0 / 75.0
    score = Score(len(MARCH_BARS) * 4 * beat)
    for index, (root, third) in enumerate(MARCH_BARS):
        start = index * 4 * beat
        for hit in range(8):
            score.add(start + hit * beat / 2, drum(0.55 if hit % 2 == 0 else 0.3, 58.0 if hit % 4 == 0 else 84.0))
        score.add(start + 3.75 * beat, drum(0.25, 110.0))
        if index % 2 == 1:
            for when, interval, length in ((0.0, 0, 1.5), (1.5, third, 0.5), (2.0, 7, 2.0)):
                score.add(start + when * beat, pad(hertz(root + interval), length * beat * 0.95, 0.09, 0.03, 0.15,
                                                   (1.0, 0.85, 0.7, 0.5, 0.35, 0.2)))
    score.write("music_battle")


def theme(name, notes, beat, partials, roots):
    """A short theme played once, 8 s: a melody of brass over held chords and a drum, then its last chord held."""
    score = Score(8.0)
    for when, root in roots:
        score.add(when * beat, pad(hertz(root - 12), 4 * beat, 0.12, 0.2, 1.2))
        score.add(when * beat, pad(hertz(root - 5), 4 * beat, 0.06, 0.3, 1.2))
        score.add(when * beat, drum(0.45))
    for when, semitone, length in notes:
        score.add(when * beat, pad(hertz(semitone), length * beat * 0.95, 0.12, 0.03, 0.3, partials))
    score.write(name)


def themes():
    """The victory theme (D major, rising) and the defeat theme (D minor, falling), 8 s each, played once."""
    brass = (1.0, 0.8, 0.6, 0.45, 0.3, 0.15)
    theme("victory", ((0, -7, 1), (1, -2, 1), (2, 2, 1), (3, 5, 1), (4, 9, 2), (6, 7, 1), (7, 9, 4)), 0.6, brass,
          ((0, -19), (4, -14), (8, -19)))
    theme("defeat", ((0, 5, 2), (2, 4, 1), (3, 1, 1), (4, 0, 2), (6, -2, 2), (8, -7, 4)), 0.65, (1.0, 0.5, 0.3),
          ((0, -19), (4, -23), (8, -19)))


# --- Main -------------------------------------------------------------------------------------------------------------

def main():
    for folder in (IMAGES, SHEETS, LEVELS, SOUNDS, FONTS, PARTICLES_DIR):
        os.makedirs(folder, exist_ok=True)
    for name, make in (("ground", ground_image), ("water", water_image), ("mountains", mountains_image),
                       ("forest", forest_image)):
        make().save(os.path.join(LEVELS, name + ".png"))
    for name, value in tilesets().items():
        write_json(LEVELS, name + ".tsj", value)
    for name in LAYERS[1:]:
        write_json(LEVELS, name + ".autotile",
                   rules(0, "The rules of the layer " + name + ": the tile of each of the 47 shapes in the tileset of "
                            "the layer, its mask, the sides and the corners that matter (ADR-0272, ADR-0283, "
                            "ADR-0296)."))
    write_json(LEVELS, "ground.autotile",
               ground_rules("The rules of the dirt of the ground, by terrains: the mud and the peat, each counting "
                            "the other as its own, a neighbour of another ground not counted; the tile of each of the "
                            "47 shapes of each terrain, the full shape its first plain tile, which a cell of a plain "
                            "tile or a puddle keeps (ADR-0314, ADR-0318)."))
    fog_image(255).save(os.path.join(LEVELS, "shroud.png"))
    fog_image(VEIL_ALPHA).save(os.path.join(LEVELS, "veil.png"))
    write_json(LEVELS, "fog.autotile",
               rules(0, "The rules of the two layers of the fog, the shroud and the veil: the tile of each of the 47 "
                        "shapes in their own sheets (ADR-0272, ADR-0286)."))
    for name, make in (("crossing", crossing), ("barrows", barrows)):
        board = make()
        check(board, name)
        write_json(LEVELS, name + ".tmj", level_map(board))
        if "--preview" in sys.argv:
            print(name)
            print(preview(board))
    provenance(LEVELS, "The tilesets and the maps of the Bog and Bone showcase game (ADR-0272, ADR-0283, ADR-0286, "
                       "ADR-0296, ADR-0314): the four tilesets of the layers, each numbering its tiles from 0 (the "
                       "ground in variants with the stumps and the rubble of the fallen buildings and the 47 shapes of "
                       "the mud and of the peat with the grass at their edges; the 47 shapes of the water in four "
                       "frames of 0.25 s; the 47 shapes of the crags; the 47 shapes of the forest made of 9 pieces), "
                       "the auto-tiling rules of the dirt of the ground, the water, the crags and the forest, the 47 "
                       "shapes of the "
                       "shroud and of the veil of the fog with their rules, and the maps Mire Crossing and Twin "
                       "Barrows, 64 by 64 cells, fair by a half turn, openable in Tiled 1.10 and later; the script "
                       "checks the starts, the mines, the trees near each start and that no free cell is out of "
                       "reach.", lit_art=True)

    for kind in UNITS:
        unit_image(kind).save(os.path.join(IMAGES, kind + ".png"))
        write_json(SHEETS, kind + ".json", unit_sheet(kind))
    building_image(great_hut(), mushroom_farm(), war_camp()).save(os.path.join(IMAGES, "goblin_buildings.png"))
    building_image(crypt(), graveyard(), bone_keep()).save(os.path.join(IMAGES, "skeleton_buildings.png"))
    frames = ("; frames: the town hall, the farm and the barracks complete, then the three stages of the site of "
              "each, then the damaged look of each.")
    write_json(SHEETS, "goblin_buildings.json", building_sheet(
        "goblin_buildings", "The buildings of the goblins: the great hut (town hall), the mushroom farm and the war "
                            "camp (barracks)" + frames))
    write_json(SHEETS, "skeleton_buildings.json", building_sheet(
        "skeleton_buildings", "The buildings of the skeletons: the crypt (town hall), the graveyard (farm) and the "
                              "bone keep (barracks)" + frames))
    mine_image().save(os.path.join(IMAGES, "mine.png"))
    write_json(SHEETS, "mine.json", {"format": "lionengine.sheet", "version": 1,
                                     "comment": "The gold mine: still, lit (a worker inside) and caved, 48 by 56 "
                                                "pixels each, its footprint the lower 48 by 48.",
                                     "image": "images/mine.png", "cellWidth": MINE_WIDTH, "cellHeight": MINE_HEIGHT})
    icons_image().save(os.path.join(IMAGES, "icons.png"))
    write_json(SHEETS, "icons.json", {"format": "lionengine.sheet", "version": 1,
                                      "comment": "The resource icons of the bar of the frame: gold, wood, food, 10 by "
                                                 "10 pixels each.", "image": "images/icons.png", "cellWidth": ICON,
                                      "cellHeight": ICON})
    canvas(1, 1, WHITE).save(os.path.join(IMAGES, "speck.png"))
    shots_image().save(os.path.join(IMAGES, "shots.png"))
    write_json(SHEETS, "shots.json", {"format": "lionengine.sheet", "version": 1,
                                      "comment": "The shots: an arrow pointing right, turned by the game, a sling "
                                                 "stone and their shadow, 8 by 8 pixels each, centered.",
                                      "image": "images/shots.png", "cellWidth": SHOT, "cellHeight": SHOT,
                                      "pivotX": SHOT // 2, "pivotY": SHOT // 2})
    frame_image().save(os.path.join(IMAGES, "frame.png"))
    hud_image().save(os.path.join(IMAGES, "hud.png"))
    for state in BUTTON_STATES:
        button_image(state).save(os.path.join(IMAGES, "button_" + state + ".png"))
    commands_image().save(os.path.join(IMAGES, "commands.png"))
    badges_image().save(os.path.join(IMAGES, "badges.png"))
    cursor_image().save(os.path.join(IMAGES, "cursor.png"))
    write_json(SHEETS, "cursor.json", {"format": "lionengine.sheet", "version": 1,
                                       "comment": "The cursor: arrow, select, target, forbidden, the scroll arrows "
                                                  "from north clockwise, then axe, pick and hammer, 16 by 16 pixels "
                                                  "each; the hot spots are in the game.", "image": "images/cursor.png",
                                       "cellWidth": CURSOR, "cellHeight": CURSOR})
    marks_image().save(os.path.join(IMAGES, "marks.png"))
    write_json(SHEETS, "marks.json", {"format": "lionengine.sheet", "version": 1,
                                      "comment": "The selection marks: rows unit, 2 by 2 and 3 by 3 building; "
                                                 "columns own, other side, mine.", "image": "images/marks.png",
                                      "cellWidth": MARK_WIDTH, "cellHeight": MARK_HEIGHT})
    title().save(os.path.join(IMAGES, "title.png"))
    backdrop().convert("RGB").save(os.path.join(IMAGES, "backdrop.png"))
    provenance(IMAGES, "Images of the Bog and Bone showcase game (ADR-0272, ADR-0283, ADR-0284): the six units by "
                       "pose and facing (the workers also carrying and working), the town halls, farms and barracks "
                       "of both factions with the stages of their sites, the gold mine still, lit and caved, drawn "
                       "part by part and lit from the top left, their team parts in one key color; the cursor, the "
                       "selection marks, the resource icons, the white pixel of the particles, the title in the "
                       "glyphs of the Neon Rally script and the menu picture; the panel (ADR-0285): the texture of the HUD behind its bars, the nine-slice "
                       "frame of dark stone and bone, the four looks of the command buttons, the icons of the "
                       "commands, the units, the buildings and the mine (28 by 28) and the small icons of the units "
                       "(16 by 16); the fight (ADR-0286): the attacks, deaths and bodies of the units, the damaged "
                       "look of the buildings, the arrow, the sling stone and their shadow.", lit_art=True)
    provenance(SHEETS, "Sheet definitions of the Bog and Bone showcase game (ADR-0272, ADR-0283); the templates "
                       "side1 and side2 list every light level of the key color they map to crimson and azure.",
               lit_art=True)

    font_script = load(FONT_SCRIPT)
    font_script.build()
    font_script.check()
    places = font_script.pack()
    font_script.page(places).save(os.path.join(FONTS, "proportional.png"), "PNG", optimize=False)
    with open(os.path.join(FONTS, "proportional.fnt"), "w", encoding="utf-8", newline="\n") as output:
        output.write(font_script.font(places))
    provenance(FONTS, "Proportional pixel font of the showcase game (ADR-0195 decision 8), the font of the other "
                      "games: the font of the example ProportionalFontExample (the 95 printable ASCII characters and "
                      "the 26 accented capitals and inverted marks of the showcase), its page image and its BMFont "
                      "text file, written by lionengine-examples/src/assets/generate-font-assets.py through this "
                      "script.", license_id="GPL-3.0-or-later",
               tool="Python 3 with Pillow 13.0.0: lionengine-examples/src/assets/generate-font-assets.py, run by "
                    "lionengine-showcase/src/assets/generate-bog-assets.py")

    sounds()
    economy_sounds()
    battle_sounds()
    network_sounds()
    menu_music()
    march_music()
    battle_music()
    themes()
    provenance(SOUNDS, "Sound effects and music of the Bog and Bone showcase game (ADR-0272, ADR-0283, ADR-0284, "
                       "ADR-0286, ADR-0288): the menu, the voices of the goblins and the skeletons (2 variants each), "
                       "the refusal, the sounds of the economy (strokes, a tree felled, loads dropped, the mine, the "
                       "hammer, a building placed and complete, a unit trained, a mine caved in), the sounds of the "
                       "fight (blows, shots, hits, deaths, a building falling, the alarm, the stingers of a victory "
                       "and a defeat), the sounds of network play (a line of the chat, a player joined, a player "
                       "left), the menu theme, the march, its battle layer and the victory and defeat themes. The "
                       "tone shapes come from the Pearl Puff script.", music=True)
    particles()
    battle_particles()
    provenance(PARTICLES_DIR, "Particle definition files of the Bog and Bone showcase game (ADR-0211, ADR-0214, "
                              "ADR-0284, ADR-0286): wood chips, leaves, gold glints, dust, ichor, bone shards, fire, "
                              "smoke, debris and the puff of a sling stone, written by the script.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
