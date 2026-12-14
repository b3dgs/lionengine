#!/usr/bin/env python3
"""Generates the assets of the Grim Hollow showcase game (images, sheet definitions, the level, the item catalog, the
inventory panels, sounds and music), deterministically.

Usage (from the repository root, Python 3 with Pillow, and ffmpeg with libvorbis for the music):
    python3 -I lionengine-showcase/src/assets/generate-hollow-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/hollow/: images/*.png,
sheets/*.json, levels/hollow.tmj with its tileset levels/hollow.tsj, inventory/*.png and inventory/*.json,
sounds/*.wav and sounds/music.ogg. Everything is drawn, laid out or synthesized here, without third-party material
and without generative image or audio model, so the assets share the license of the repository.

The level is a Tiled map of three tile layers over one tileset: "ground" (grass, dirt, ash, planks, furrows), "things"
(what stands on the ground: trunks, rocks, walls, fences; the solid ones stop the walkers) and "tops" (tree tops, wall
tops, peaks: drawn over the walkers), with an object layer of the start, the first monsters and their lairs. The
fighters use eight poses with a consistent weapon hand. The 5 by 7 glyphs of the font come from the Neon Rally
script of the same folder, given a dark outline here; the tone shapes come from the Pearl Puff script.

The tiles, the characters, the items and the panels are drawn part by part and lit from the top left by shading.py of
the same folder: each part is a small volume that drops a shadow on the parts below it, in whole light levels. The
skeleton and the goblin are drawn with exact body colors, which the templates "knight" and "brute" of their sheet
definitions map to other colors: a template lists every light level of each of them, and no anti-aliasing may blend
them. A worn item is drawn alone in the cell of the character, lit as on the body, so the layers the game stacks
agree.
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
ROOT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "hollow")
IMAGES = os.path.join(ROOT, "images")
SHEETS = os.path.join(ROOT, "sheets")
LEVELS = os.path.join(ROOT, "levels")
INVENTORY = os.path.join(ROOT, "inventory")
SOUNDS = os.path.join(ROOT, "sounds")

WIDTH, HEIGHT = 640, 360
TILE = 32
CELL = 48
SLOT = 24
RATE = 22050

CLEAR = (0, 0, 0, 0)
OUTLINE = (18, 14, 20, 255)
WHITE = (255, 255, 255, 255)
GRASS = (56, 70, 48, 255)
GRASS_DARK = (44, 56, 40, 255)
GRASS_LIGHT = (74, 90, 56, 255)
GRASS_DRY = (98, 96, 60, 255)
DIRT = (92, 74, 56, 255)
DIRT_DARK = (72, 58, 46, 255)
DIRT_LIGHT = (112, 92, 68, 255)
ASH = (52, 48, 50, 255)
ASH_DARK = (38, 34, 38, 255)
ASH_LIGHT = (82, 78, 80, 255)
EMBER = (168, 72, 32, 255)
WOOD = (88, 64, 44, 255)
WOOD_DARK = (58, 42, 32, 255)
WOOD_LIGHT = (118, 90, 60, 255)
STONE = (104, 102, 112, 255)
STONE_DARK = (68, 66, 80, 255)
STONE_LIGHT = (142, 140, 148, 255)
ROCK = (78, 76, 88, 255)
ROCK_DARK = (50, 48, 62, 255)
ROCK_LIGHT = (112, 110, 120, 255)
LEAF = (40, 62, 44, 255)
LEAF_DARK = (26, 42, 34, 255)
LEAF_LIGHT = (62, 88, 54, 255)
BARK = (64, 48, 40, 255)
BARK_DARK = (42, 32, 30, 255)
BONE = (214, 208, 188, 255)
BONE_DARK = (150, 144, 124, 255)
BONE_LIGHT = (240, 236, 220, 255)
CAVITY = (40, 34, 42, 255)
RUST = (134, 88, 58, 255)
RUST_DARK = (92, 58, 44, 255)
STEEL = (124, 134, 150, 255)
STEEL_DARK = (78, 86, 106, 255)
STEEL_LIGHT = (184, 194, 206, 255)
CRIMSON = (132, 36, 44, 255)
CRIMSON_DARK = (86, 24, 34, 255)
BLOOD = (112, 20, 28, 255)
SKIN = (214, 170, 134, 255)
SKIN_DARK = (170, 124, 96, 255)
BOOT = (58, 42, 36, 255)
GOBLIN = (98, 130, 62, 255)
GOBLIN_DARK = (64, 92, 48, 255)
GOBLIN_LIGHT = (134, 164, 84, 255)
BRUTE = (156, 74, 60, 255)
BRUTE_DARK = (106, 46, 46, 255)
BRUTE_LIGHT = (196, 112, 86, 255)
KNIGHT = (112, 124, 150, 255)
KNIGHT_DARK = (66, 74, 100, 255)
KNIGHT_LIGHT = (170, 184, 206, 255)
HIDE = (104, 74, 48, 255)
HIDE_DARK = (72, 50, 36, 255)
GOLD = (232, 188, 72, 255)
GOLD_DARK = (164, 116, 40, 255)
GOLD_LIGHT = (255, 232, 140, 255)
YELLOW = (226, 206, 70, 255)
POTION = (196, 40, 52, 255)
POTION_LIGHT = (244, 110, 110, 255)
DRAUGHT = (64, 168, 96, 255)
DRAUGHT_LIGHT = (140, 226, 150, 255)
GLASS = (170, 196, 204, 255)
LEATHER = (116, 82, 52, 255)
LEATHER_DARK = (78, 54, 38, 255)
LEATHER_LIGHT = (150, 112, 72, 255)
PANEL = (44, 36, 36, 255)
PANEL_DARK = (28, 22, 26, 255)
PANEL_LIGHT = (72, 58, 52, 255)
PANEL_EDGE = (104, 88, 70, 255)
WATER = (38, 62, 84, 255)
WATER_DARK = (26, 44, 66, 255)
WATER_LIGHT = (66, 98, 118, 255)
FOAM = (132, 160, 166, 255)
MUD = (58, 50, 44, 255)
FLAME = (232, 120, 40, 255)
FLAME_LIGHT = (252, 208, 96, 255)
FLAME_DARK = (160, 52, 28, 255)
TROLL = (106, 120, 104, 255)
TROLL_DARK = (70, 82, 78, 255)
TROLL_LIGHT = (146, 160, 132, 255)
HAIR = (70, 48, 34, 255)
CLOTH = (112, 100, 78, 255)
CLOTH_DARK = (80, 70, 58, 255)


def load(name):
    """Loads another generator script of this folder as a module."""
    spec = importlib.util.spec_from_file_location(name.replace("-", "_"), os.path.join(HERE, name))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


RALLY = load("generate-assets.py")
REEF = load("generate-reef-assets.py")
note, sweep, mix, melody = REEF.note, REEF.sweep, REEF.mix, REEF.melody


SHADING = load("shading.py")
Lit = SHADING.Lit
# The light of the hollow: low and warm, from the top left; the shadows it leaves are cold.
GLOOM = SHADING.Light(glow=(255, 226, 176), dusk=(0.66, 0.65, 0.88), gains=(0.2, 0.4, 0.62))
SHADE = (14, 12, 18)


def canvas(width, height=None, color=CLEAR):
    """A new image, transparent by default."""
    return Image.new("RGBA", (width, height or width), color)


def sheet(columns, rows, width=CELL, height=None):
    """A transparent sheet."""
    return canvas(columns * width, rows * (height or width))


def paste(target, cell, image, columns):
    """Pastes an image into a cell of a sheet."""
    target.alpha_composite(image, ((cell % columns) * image.width, (cell // columns) * image.height))


def shade(color, factor):
    """A color made darker (below 1) or lighter (above 1)."""
    return tuple(max(0, min(255, int(c * factor))) for c in color[:3]) + (color[3],)


def tone(color, level):
    """A color moved along its ramp under the light of the hollow: lit above 0, shaded below."""
    return GLOOM.ramp(color, level)


def lit(width=TILE, height=None, **options):
    """A canvas lit by the light of the hollow, on which a picture is drawn part by part (see shading.py)."""
    options.setdefault("selout", 0)
    return Lit(width, height or width, GLOOM, OUTLINE, **options)


def grounded(picture, *boxes, alpha=104):
    """Lays a picture over the shadows it drops on the ground: dark ellipses, lighter at their rim."""
    image = canvas(picture.width, picture.height)
    draw = ImageDraw.Draw(image)
    for left, top, right, bottom in boxes:
        draw.ellipse([left, top, right, bottom], fill=SHADE + (alpha // 2,))
    for left, top, right, bottom in boxes:
        draw.ellipse([left + 2, top + 1, right - 2, bottom - 1], fill=SHADE + (alpha,))
    image.alpha_composite(picture)
    return image


def dropped(picture, reach=1, alpha=92):
    """Lays a picture over the shadow of its own shape, thrown down and right on the ground: for what lies flat."""
    image = canvas(picture.width, picture.height)
    source, pixels = picture.load(), image.load()
    for y in range(picture.height):
        for x in range(picture.width):
            for step in range(1, reach + 1):
                if x >= step and y >= step and source[x - step, y - step][3] == 255:
                    pixels[x, y] = SHADE + (alpha,)
                    break
    image.alpha_composite(picture)
    return image


def facet(cell, points, step):
    """Turns a face of a volume toward the light (above 0) or away from it: the pixels of a polygon change level."""
    mask = Image.new("1", (cell.width, cell.height), 0)
    ImageDraw.Draw(mask).polygon(points, fill=1)
    inside = mask.load()
    cell.shift([(x, y) for y in range(cell.height) for x in range(cell.width) if inside[x, y]], step)


def erase(cell, cut):
    """Clears the pixels of the layer being drawn for which cut(x, y) holds."""
    pixels = cell.layer().load()
    for y in range(cell.height):
        for x in range(cell.width):
            if cut(x, y):
                pixels[x, y] = CLEAR


def font():
    """Font sheet: 16 columns by 6 rows of 8 by 10 cells, the characters of the Neon Rally script: white glyphs fading
    to a pale bone color, a shade darker on their lower right corners, with a near-black outline; tinted by the
    game."""
    glyphs = RALLY.FONT
    image = sheet(16, RALLY.FONT_ROWS, 8, 10)
    pixels = image.load()
    for index, character in enumerate(RALLY.CHARACTERS):
        rows = glyphs[character].split(" ")
        lit_pixels = set()
        for y, row in enumerate(rows):
            for x, value in enumerate(row):
                if value == "#":
                    lit_pixels.add((x + 1, y + 1))
        left, top = (index % 16) * 8, (index // 16) * 10
        for x, y in lit_pixels:
            for dx in (-1, 0, 1):
                for dy in (-1, 0, 1, 2):
                    px, py = x + dx, y + dy
                    if (px, py) not in lit_pixels and 0 <= px < 8 and 0 <= py < 10:
                        pixels[left + px, top + py] = OUTLINE
        for x, y in lit_pixels:
            level = 255 - (y - 1) * 6
            corner = (x + 1, y) not in lit_pixels and (x, y + 1) not in lit_pixels
            red = 232 if corner else 255
            pixels[left + x, top + y] = (red, level - (22 if corner else 0), level - (36 if corner else 14), 255)
    return image


# --- Tiles ----------------------------------------------------------------------------------------------------------

FLOWERS = ((190, 176, 214, 255), (226, 206, 150, 255), (206, 138, 138, 255))


def rough(image, seed, color, density, levels=(-1, -1, 1)):
    """Roughens a ground of one color: random pixels go a level darker or lighter."""
    rng = random.Random(seed)
    pixels = image.load()
    for y in range(image.height):
        for x in range(image.width):
            if rng.random() < density:
                pixels[x, y] = tone(color, rng.choice(levels))
    return image


def patches(image, seed, color, count, margin=5):
    """Lays a few ragged patches of another color on a ground, inside the tile so that it joins any other tile."""
    rng = random.Random(seed)
    pixels = image.load()
    for _ in range(count):
        cx, cy = rng.randrange(margin, TILE - margin), rng.randrange(margin, TILE - margin)
        radius = rng.randrange(3, margin + 1)
        for y in range(cy - radius, cy + radius + 1):
            for x in range(cx - radius, cx + radius + 1):
                reach = math.hypot(x - cx, (y - cy) * 1.4) / radius
                if reach < 1.0 and rng.random() > reach * reach:
                    pixels[x, y] = color


def pebble(pixels, x, y, wide, ground):
    """A small stone on a ground, lit from the top left, with the shadow it drops down and right."""
    for dx in range(wide):
        pixels[x + dx, y] = STONE_LIGHT if dx < wide - 1 else STONE
        pixels[x + dx, y + 1] = STONE if dx < wide - 1 else STONE_DARK
        pixels[x + dx + 1, y + 2] = tone(ground, -2)
    pixels[x + wide, y + 1] = tone(ground, -2)


def grass_tile(seed):
    """Grass: dark moss in patches, with tufts whose blades catch the light and drop a shadow, and here and there
    pale flowers or a stone."""
    image = canvas(TILE, color=GRASS)
    patches(image, seed * 3 + 11, GRASS_DARK, 3)
    patches(image, seed * 5 + 2, tone(GRASS, 1), 2, 4)
    rough(image, seed, GRASS, 0.14)
    rng = random.Random(seed * 7 + 1)
    pixels = image.load()
    for _ in range(7 + seed % 3):
        x, y = rng.randrange(2, TILE - 4), rng.randrange(4, TILE - 2)
        blade = GRASS_DRY if rng.random() < 0.25 else GRASS_LIGHT
        pixels[x + 1, y + 1] = tone(GRASS_DARK, -1)
        pixels[x, y] = blade
        pixels[x, y - 1] = blade
        pixels[x, y - 2] = tone(blade, 1)
        if rng.random() < 0.6:
            pixels[x + 2, y] = tone(blade, -1)
            pixels[x + 2, y - 1] = blade
            pixels[x + 3, y + 1] = tone(GRASS_DARK, -1)
    if seed % 2 == 1:
        for _ in range(2 + seed // 2):
            x, y = rng.randrange(3, TILE - 4), rng.randrange(4, TILE - 3)
            flower = FLOWERS[rng.randrange(len(FLOWERS))]
            pixels[x, y] = flower
            pixels[x, y - 1] = tone(flower, 1)
            pixels[x, y + 1] = GRASS_LIGHT
            pixels[x + 1, y + 1] = tone(GRASS_DARK, -1)
    elif seed == 2:
        pebble(pixels, 20, 9, 3, GRASS)
        pebble(pixels, 8, 22, 2, GRASS)
    return image


def dirt_tile(seed):
    """Dirt: brown earth in lighter and darker patches, with pebbles and cracks."""
    image = canvas(TILE, color=DIRT)
    patches(image, seed * 3 + 7, DIRT_DARK, 2)
    patches(image, seed * 5 + 3, DIRT_LIGHT, 2, 4)
    rough(image, seed, DIRT, 0.16)
    rng = random.Random(seed * 13 + 5)
    pixels = image.load()
    for _ in range(2):
        x, y = rng.randrange(8, TILE - 12), rng.randrange(8, TILE - 10)
        for step in range(rng.randrange(3, 6)):
            pixels[x + step, y + step // 2] = tone(DIRT, -2)
            pixels[x + step, y + step // 2 + 1] = tone(DIRT, 1)
    for _ in range(1 + seed % 2):
        pebble(pixels, rng.randrange(7, TILE - 11), rng.randrange(7, TILE - 10), 2 + rng.randrange(2), DIRT)
    return image


def ash_tile(seed):
    """Scorched earth: ash in drifts, charred twigs, pale flakes and rare embers that still glow."""
    image = canvas(TILE, color=ASH)
    patches(image, seed * 3 + 5, ASH_DARK, 3)
    rough(image, seed, ASH, 0.2)
    rng = random.Random(seed * 17 + 3)
    pixels = image.load()
    for _ in range(9):
        pixels[rng.randrange(TILE), rng.randrange(TILE)] = ASH_LIGHT
    for _ in range(2):
        x, y, lean = rng.randrange(8, TILE - 12), rng.randrange(8, TILE - 9), rng.choice((-1, 1))
        for step in range(4):
            pixels[x + step, y + lean * (step // 2)] = (20, 16, 20, 255)
        pixels[x + 1, y - 1 if lean > 0 else y + 1] = ASH_LIGHT
    if seed % 3 == 0:
        x, y = rng.randrange(8, TILE - 9), rng.randrange(8, TILE - 9)
        pixels[x, y] = FLAME
        pixels[x + 1, y] = EMBER
        pixels[x, y + 1] = EMBER
        pixels[x - 1, y] = FLAME_DARK
        pixels[x, y - 1] = FLAME_DARK
    return image


# The pixels around a pixel of turf, whose lack of turf shows that the pixel is at the edge, where the ash creeps.
BURNT = ((2, 0), (-2, 0), (0, 2), (0, -2), (2, 2), (-2, -2), (2, -2), (-2, 2))


def edged(base, mask, seed, corner=-1, scorch=False):
    """A ground tile whose sides join the grass: bit 0 north, 1 east, 2 south, 3 west set when grass lies there.
    The turf stands over the ground: its edge is lit toward the top left and drops a shadow down and right. A tile
    with no side set may instead round one corner, the grass lying only on the diagonal: 0 north-east, 1 south-east,
    2 south-west, 3 north-west. With scorch, the turf is burnt along its edge: the ash creeps over it in a dither."""
    image = base.copy()
    grass = grass_tile(seed % 4).load()
    source = base.load()
    pixels = image.load()
    rng = random.Random(seed)
    depth = [[3 + rng.randrange(4) for _ in range(TILE)] for _ in range(4)]
    radius = 7 + rng.randrange(3)

    def rounded(x, y):
        """Tells whether a pixel is in the rounded corner."""
        if corner < 0:
            return False
        near_x = TILE - 1 - x if corner in (0, 1) else x
        near_y = y if corner in (0, 3) else TILE - 1 - y
        return near_x + near_y < radius

    def turf(x, y):
        if y < 0 or x >= TILE or y >= TILE or x < 0:
            bit = 1 if y < 0 else 2 if x >= TILE else 4 if y >= TILE else 8
            return bool(mask & bit)
        if rounded(x, y):
            return True
        return bool((mask & 1 and y < depth[0][x]) or (mask & 2 and TILE - 1 - x < depth[1][y])
                    or (mask & 4 and TILE - 1 - y < depth[2][x]) or (mask & 8 and x < depth[3][y]))

    for y in range(TILE):
        for x in range(TILE):
            if turf(x, y):
                color = grass[x, y]
                if not turf(x + 1, y) or not turf(x, y + 1):
                    color = tone(color, -1)
                elif (not turf(x - 1, y) or not turf(x, y - 1)) and (x + y) % 3:
                    color = tone(color, 1)
                if scorch and (x + y) % 2 == 0 and not all(turf(x + dx, y + dy) for dx, dy in BURNT):
                    color = tone(source[x, y], 1)
                pixels[x, y] = color
            elif turf(x - 1, y - 1) or turf(x, y - 1) or turf(x - 1, y):
                pixels[x, y] = tone(source[x, y], -1)
    return image


def planks_tile(seed=31, broken=True):
    """A floor of old boards with their grain, joints and nails, one of them broken: each board is lit along its
    upper edge and shaded along its lower one. Without broken, the floor keeps every board whole and shows a dark
    stain instead (a variant, ADR-0313)."""
    image = canvas(TILE, color=WOOD)
    pixels = image.load()
    rng = random.Random(seed)
    for board in range(4):
        top = board * 8
        wood = (0, -1, 0, 1)[board]
        for y in range(top, top + 8):
            level = -3 if y == top else wood + 1 if y == top + 1 else wood - 1 if y == top + 7 else wood
            for x in range(TILE):
                pixels[x, y] = tone(WOOD, level)
        for _ in range(5):
            x, y, length = rng.randrange(TILE), top + rng.randrange(3, 7), rng.randrange(4, 12)
            for step in range(length):
                pixels[(x + step) % TILE, y] = tone(WOOD, wood - 1)
    for x, y in ((10, 1), (22, 9), (6, 17), (27, 25)):
        for step in range(7):
            pixels[x, y + step] = tone(WOOD, -3)
            pixels[x + 1, y + step] = tone(WOOD, 1)
        for nail in (x - 2, x + 3):
            pixels[nail, y + 3] = OUTLINE
            pixels[nail - 1, y + 2] = tone(WOOD, 2)
    if not broken:
        stain(image, rng, WOOD)
        return image
    hole = Image.new("1", (TILE, TILE), 0)
    ImageDraw.Draw(hole).polygon([(14, 18), (20, 17), (22, 22), (16, 23)], fill=1)
    inside = hole.load()
    for y in range(1, TILE - 1):
        for x in range(1, TILE - 1):
            if inside[x, y]:
                edge = not inside[x - 1, y] or not inside[x, y - 1]
                pixels[x, y] = (12, 10, 14, 255) if edge else ASH_DARK
            elif inside[x - 1, y] or inside[x, y - 1]:
                pixels[x, y] = tone(WOOD, 2)
    return image


def furrows_tile():
    """A burnt field: dark soil in ridges, each lit on its slope toward the top and shaded behind, with stubble."""
    soil = (60, 50, 44, 255)
    image = canvas(TILE, color=soil)
    pixels = image.load()
    for y in range(TILE):
        level = (1, 0, -2, -2, -1, 0, 2, 1)[(y + 2) % 8]
        for x in range(TILE):
            pixels[x, y] = tone(soil, level)
    rough(image, 77, soil, 0.16, (-1, -2, 1))
    rng = random.Random(78)
    for _ in range(10):
        x, y = rng.randrange(1, TILE - 1), rng.randrange(1, TILE - 1)
        pixels[x, y] = GRASS_DRY if rng.random() < 0.5 else ASH_LIGHT
        pixels[x, y - 1] = tone(GRASS_DRY, -1)
    return image


def cobble_tile(seed=41, wear=0):
    """Old paving stones in the dirt, each a low volume that drops a shadow. A worn variant (ADR-0313): with wear 1,
    grass grows in the joints; with wear 2, a stone is missing and one is cracked."""
    cell = lit()
    cell.stamp(dirt_tile(3), "paint")
    rng = random.Random(seed)
    draw = cell.part(depth=2, cast=1)
    stones = []
    for y in range(1, TILE - 6, 10):
        for x in range(1 + (y // 10 % 2) * 5, TILE - 8, 11):
            w, h = 7 + rng.randrange(3), 6 + rng.randrange(2)
            color = rng.choice((STONE, STONE, (112, 104, 106, 255), (96, 98, 112, 255)))
            stones.append((x, y, w, h))
            if wear != 2 or len(stones) != 5:
                draw.rounded_rectangle([x, y, x + w, y + h], radius=1, fill=color)
    cell.grain(seed + 1, 0.06, 2, 1, only=[STONE, (112, 104, 106, 255), (96, 98, 112, 255)])
    draw = cell.flat()
    if wear == 1:
        for x, y, w, h in stones[1::2]:
            draw.point([(x + w + 1, y + h - 1), (x + w + 1, y + h - 2), (x + w + 2, y + h)], fill=GRASS_LIGHT)
            draw.point([(x + w + 2, y + h - 1)], fill=GRASS)
    elif wear == 2:
        x, y, w, h = stones[1]
        draw.line([(x + 2, y + 1), (x + 4, y + 3), (x + 3, y + h - 1)], fill=STONE_DARK)
        x, y, w, h = stones[4]
        draw.point([(x + 2, y + 3), (x + w - 2, y + 2)], fill=STONE_LIGHT)
        draw.point([(x + 3, y + 3), (x + w - 1, y + 2)], fill=STONE)
    return cell.image()


# Fallen leaves, from ochre to rust, and the dull ones of the bleak lands.
AUTUMN = ((150, 112, 52, 255), (134, 72, 42, 255), (112, 86, 50, 255))
WITHERED = ((96, 84, 66, 255), (84, 74, 64, 255), (110, 100, 80, 255))


def stain(image, rng, ground):
    """A dark ragged stain inside a tile: damp, soot or old blood soaked in."""
    pixels = image.load()
    cx, cy = rng.randrange(10, TILE - 10), rng.randrange(10, TILE - 10)
    for y in range(cy - 5, cy + 6):
        for x in range(cx - 7, cx + 8):
            reach = math.hypot((x - cx) / 7.0, (y - cy) / 5.0)
            if reach < 1.0 and rng.random() > reach * reach:
                pixels[x, y] = tone(ground, -2 if reach < 0.5 else -1)


def tuft(pixels, x, y, blade, ground, tall=3):
    """A tuft of a few blades, the middle one the tallest, lit at its tip, dropping its shadow down and right."""
    for dx, height in ((-1, tall - 1), (0, tall), (1, tall - 1)):
        for step in range(height):
            pixels[x + dx, y - step] = tone(blade, 1) if step == height - 1 else blade
    pixels[x + 2, y + 1] = tone(ground, -2)
    pixels[x + 1, y + 1] = tone(ground, -1)


def fallen_leaf(pixels, x, y, color, ground):
    """A fallen leaf: three pixels and their shadow."""
    pixels[x, y] = tone(color, 1)
    pixels[x + 1, y] = color
    pixels[x + 1, y + 1] = tone(color, -1)
    pixels[x + 2, y + 1] = tone(ground, -1)


def spots(rng, count, margin=6, spread=None):
    """Draws places of details inside a tile, around one center when spread is given, so that the tile joins any
    other one."""
    if spread is None:
        return [(rng.randrange(margin, TILE - margin), rng.randrange(margin, TILE - margin)) for _ in range(count)]
    cx, cy = rng.randrange(margin + spread, TILE - margin - spread), rng.randrange(margin + spread,
                                                                                   TILE - margin - spread)
    return [(cx + rng.randrange(-spread, spread + 1), cy + rng.randrange(-spread, spread + 1)) for _ in range(count)]


def grass_detail(kind):
    """A grass tile with one detail that breaks the repeats of a large lawn (ADR-0313), kept inside the tile so that
    it joins any other grass tile: 0 a clump of tall tufts, 1 pebbles, 2 a patch of flowers, 3 fallen leaves, 4 dark
    moss, 5 clover, 6 small mushrooms, 7 a fallen twig."""
    image = grass_tile(10 + 2 * kind)
    pixels = image.load()
    rng = random.Random(500 + kind)
    if kind == 0:
        for x, y in spots(rng, 5, 7, 4):
            tuft(pixels, x, y, GRASS_LIGHT if rng.random() < 0.7 else GRASS_DRY, GRASS, 4)
    elif kind == 1:
        for x, y in spots(rng, 4, 7):
            pebble(pixels, x, y, 2 + rng.randrange(2), GRASS)
    elif kind == 2:
        flower = FLOWERS[rng.randrange(len(FLOWERS))]
        for x, y in spots(rng, 8, 7, 5):
            pixels[x, y] = flower
            pixels[x, y - 1] = tone(flower, 1)
            pixels[x, y + 1] = GRASS_LIGHT
            pixels[x + 1, y + 1] = tone(GRASS_DARK, -1)
    elif kind == 3:
        for x, y in spots(rng, 7, 6):
            fallen_leaf(pixels, x, y, AUTUMN[rng.randrange(len(AUTUMN))], GRASS)
    elif kind == 4:
        patches(image, 520, tone(GRASS_DARK, -1), 2, 7)
        for x, y in spots(rng, 6, 9):
            pixels[x, y] = tone(GRASS_LIGHT, 1)
    elif kind == 5:
        for x, y in spots(rng, 5, 6):
            for dx, dy in ((0, 0), (1, 0), (0, 1), (-1, 0)):
                pixels[x + dx, y + dy] = GRASS_LIGHT if dy == 0 else tone(GRASS_LIGHT, 1)
            pixels[x + 1, y + 1] = tone(GRASS_DARK, -1)
    elif kind == 6:
        for x, y in spots(rng, 3, 8, 5):
            cap = (178, 72, 58, 255) if rng.random() < 0.5 else BONE_DARK
            pixels[x, y + 1] = BONE
            pixels[x, y + 2] = BONE_DARK
            for dx in (-1, 0, 1):
                pixels[x + dx, y] = tone(cap, 1) if dx < 1 else cap
            pixels[x, y - 1] = tone(cap, 1)
            pixels[x + 1, y + 2] = tone(GRASS, -2)
            pixels[x + 2, y + 1] = tone(GRASS, -2)
    else:
        x, y = rng.randrange(7, 12), rng.randrange(10, TILE - 10)
        for step in range(13):
            row = y + step // 4
            pixels[x + step, row] = BARK if step % 3 else BARK_DARK
            pixels[x + step, row + 1] = tone(GRASS, -2)
        for dx, dy in ((4, -1), (5, -2), (9, 3), (10, 4)):
            pixels[x + dx, y + dy] = BARK
        fallen_leaf(pixels, x + 6, y - 3, AUTUMN[0], GRASS)
    return image


def bleak_grass(kind):
    """A tile of the bleak lands: the grass gone dry in patches inside the tile, so that it joins any other grass
    tile (ADR-0313): 0 dry patches and dead tufts, 1 bare cracked earth, 2 a bone in the dry grass, 3 withered
    leaves."""
    image = grass_tile(20 + 2 * kind)
    pixels = image.load()
    rng = random.Random(540 + kind)
    patches(image, 560 + kind, tone(GRASS_DRY, -1), 3, 7)
    patches(image, 570 + kind, GRASS_DRY, 2, 6)
    if kind == 0:
        for x, y in spots(rng, 5, 7):
            tuft(pixels, x, y, GRASS_DRY, GRASS, 3)
    elif kind == 1:
        patches(image, 580, DIRT_DARK, 2, 7)
        x, y = rng.randrange(9, 14), rng.randrange(10, 18)
        for step in range(9):
            pixels[x + step, y + (step * 2) // 5] = tone(DIRT_DARK, -2)
    elif kind == 2:
        x, y = rng.randrange(9, 16), rng.randrange(12, 20)
        for step in range(6):
            pixels[x + step, y + step // 3] = BONE if step % 5 else BONE_LIGHT
            pixels[x + step + 1, y + step // 3 + 1] = tone(GRASS, -2)
        pixels[x - 1, y - 1] = BONE
        pixels[x - 1, y + 1] = BONE
        pixels[x + 6, y + 1] = BONE_DARK
    else:
        for x, y in spots(rng, 6, 6):
            fallen_leaf(pixels, x, y, WITHERED[rng.randrange(len(WITHERED))], GRASS)
    return image


def dirt_variant(kind):
    """A tile of dirt to mix with the plain one in a large patch (ADR-0313): 0 a scatter of pebbles, 1 a long crack,
    2 grass growing through, 3 fallen leaves."""
    image = dirt_tile(20 + kind)
    pixels = image.load()
    rng = random.Random(600 + kind)
    if kind == 0:
        for x, y in spots(rng, 4, 7):
            pebble(pixels, x, y, 2, DIRT)
    elif kind == 1:
        x, y = rng.randrange(5, 9), rng.randrange(9, 14)
        for step in range(20):
            row = y + (step * 3) // 7 + (1 if step % 6 == 3 else 0)
            pixels[x + step, row] = tone(DIRT, -2)
            pixels[x + step, row + 1] = tone(DIRT, 1)
    elif kind == 2:
        for x, y in spots(rng, 4, 7, 4):
            tuft(pixels, x, y, GRASS_LIGHT, DIRT, 3)
    else:
        for x, y in spots(rng, 6, 6):
            fallen_leaf(pixels, x, y, AUTUMN[rng.randrange(len(AUTUMN))], DIRT)
    return image


def ash_variant(kind):
    """A tile of scorched earth to mix with the plain one (ADR-0313): 0 a charred bone, 1 a nest of embers, 2 a
    burnt plank, 3 a drift of pale ash."""
    image = ash_tile(20 + kind)
    pixels = image.load()
    rng = random.Random(640 + kind)
    x, y = rng.randrange(9, TILE - 14), rng.randrange(9, TILE - 12)
    if kind == 0:
        for step in range(7):
            pixels[x + step, y] = BONE_DARK if step % 6 else BONE
            pixels[x + step, y + 1] = tone(ASH, -2)
        pixels[x + 2, y] = (40, 34, 34, 255)
    elif kind == 1:
        for dx, dy in ((0, 0), (1, 0), (0, 1), (2, 1), (1, 2), (3, 0)):
            pixels[x + dx, y + dy] = FLAME if (dx + dy) % 2 == 0 else EMBER
        pixels[x + 1, y + 1] = FLAME_LIGHT
        pixels[x - 1, y + 1] = FLAME_DARK
    elif kind == 2:
        for step in range(10):
            pixels[x + step, y] = tone(WOOD_DARK, -1)
            pixels[x + step, y + 1] = (24, 18, 20, 255) if step % 4 else EMBER
            pixels[x + step, y + 2] = tone(ASH, -2)
    else:
        patches(image, 660, ASH_LIGHT, 2, 6)
        patches(image, 661, tone(ASH_LIGHT, 1), 1, 4)
    return image


def upright(tile):
    """The opaque part of a prop tile, without the shadow it drops on the ground: drawn again over the walkers that
    stand behind the prop, the same pixels as the tile, so that a prop sorts with them by its foot (ADR-0313)."""
    image = tile.copy()
    pixels = image.load()
    for y in range(image.height):
        for x in range(image.width):
            if pixels[x, y][3] < 255:
                pixels[x, y] = CLEAR
    return image


def trunk_tile(dead):
    """The foot of a tree: its trunk and roots, and the bottom of its top when alive."""
    cell = lit()
    draw = cell.part(depth=2, cast=0)
    draw.polygon([(13, 23), (8, 29), (9, 30), (14, 28)], fill=BARK)
    draw.polygon([(19, 23), (24, 29), (23, 30), (18, 28)], fill=BARK)
    draw = cell.part(depth=3.5, cast=0, closed=dead)
    draw.rectangle([13, 4 if dead else 0, 19, 27], fill=BARK)
    draw = cell.paint()
    for x, top, bottom in ((15, 5, 12), (17, 9, 24), (14, 15, 23), (16, 20, 27)):
        draw.line([(x, top), (x, bottom)], fill=BARK_DARK)
    draw.point([(16, 13), (15, 25), (18, 7)], fill=WOOD)
    if dead:
        draw = cell.part(depth=1.5, cast=0)
        draw.line([(13, 8), (7, 2)], fill=BARK, width=2)
        draw.line([(19, 10), (26, 3)], fill=BARK, width=2)
    else:
        draw = cell.part(depth=5, cast=3, closed=False)
        draw.ellipse([2, -12, 29, 9], fill=LEAF_DARK)
        draw = cell.part(depth=4, cast=0, closed=False)
        draw.ellipse([5, -10, 26, 6], fill=LEAF)
        cell.grain(5, 0.14, 2, 1, (2, 0, 30, 10), [LEAF, LEAF_DARK])
    return grounded(cell.image(), (6, 22, 30, 31), alpha=110)


def canopy_tile(dead):
    """The top of a tree, drawn over the walkers: clumps of leaves lit from the top left, or bare branches."""
    cell = lit()
    if dead:
        draw = cell.part(depth=1.5, cast=0, closed=False)
        draw.line([(16, 31), (16, 14)], fill=BARK, width=3)
        draw.line([(7, 31), (13, 26)], fill=BARK_DARK, width=2)
        draw.line([(26, 31), (19, 27)], fill=BARK, width=2)
        draw = cell.part(depth=1.5, cast=0)
        for start, end in (((16, 24), (6, 15)), ((16, 20), (27, 12)), ((16, 15), (10, 5)), ((16, 14), (22, 3))):
            draw.line([start, end], fill=BARK, width=2)
        draw = cell.flat()
        for start, end in (((8, 17), (3, 16)), ((25, 14), (29, 16)), ((11, 7), (7, 3)), ((21, 6), (25, 5)),
                           ((9, 18), (8, 12))):
            draw.line([start, end], fill=BARK_DARK, width=1)
        return cell.image()
    draw = cell.part(depth=6, cast=0, closed=False)
    draw.ellipse([1, 4, 30, 40], fill=LEAF_DARK)
    for box in ((14, 6, 28, 19), (3, 7, 18, 20), (16, 17, 29, 31), (3, 19, 15, 33), (8, 13, 23, 28)):
        draw = cell.part(depth=4, cast=2, closed=False)
        draw.ellipse(box, fill=LEAF)
    draw = cell.part(depth=3, cast=0)
    draw.ellipse([7, 8, 15, 14], fill=LEAF_LIGHT)
    draw.ellipse([11, 15, 18, 20], fill=LEAF_LIGHT)
    cell.grain(9, 0.16, 2, 1)
    return cell.image()


def rock_tile(seed):
    """A rock, or two smaller ones: faces turned to the light and away from it, cracks and moss."""
    cell = lit()
    if seed == 0:
        draw = cell.part(depth=5, cast=0)
        draw.polygon([(5, 26), (7, 12), (14, 6), (23, 8), (27, 17), (26, 27), (14, 29)], fill=ROCK)
        facet(cell, [(7, 12), (14, 6), (23, 8), (18, 13), (10, 15)], 1)
        facet(cell, [(18, 13), (23, 8), (27, 17), (26, 27), (20, 28)], -1)
        draw = cell.paint()
        draw.line([(10, 15), (12, 26)], fill=ROCK_DARK)
        draw.line([(18, 13), (20, 21)], fill=ROCK_DARK)
        draw.point([(8, 24), (9, 25), (7, 22), (15, 27), (16, 27)], fill=LEAF)
        draw.point([(8, 23), (16, 26)], fill=LEAF_LIGHT)
    else:
        draw = cell.part(depth=4, cast=0)
        draw.polygon([(3, 27), (5, 17), (11, 14), (16, 18), (16, 28)], fill=ROCK)
        facet(cell, [(5, 17), (11, 14), (16, 18), (10, 20)], 1)
        draw = cell.part(depth=4, cast=0)
        draw.polygon([(16, 29), (18, 21), (24, 19), (29, 23), (28, 29)], fill=ROCK)
        facet(cell, [(18, 21), (24, 19), (29, 23), (23, 24)], 1)
        facet(cell, [(23, 24), (29, 23), (28, 29), (22, 29)], -1)
        draw = cell.paint()
        draw.line([(10, 20), (10, 27)], fill=ROCK_DARK)
        draw.point([(4, 26), (5, 27), (19, 28)], fill=LEAF)
    cell.grain(60 + seed, 0.07, 2, 1)
    cell.outline(OUTLINE)
    return grounded(cell.image(), (4, 21, 31, 31), alpha=100)


def bush_tile():
    """A thorn bush: clumps of dark leaves, dry twigs and red berries."""
    cell = lit()
    draw = cell.part(depth=5, cast=0)
    draw.ellipse([4, 10, 27, 29], fill=LEAF_DARK)
    for box in ((14, 11, 25, 21), (6, 12, 17, 22), (10, 17, 23, 27)):
        draw = cell.part(depth=3, cast=1)
        draw.ellipse(box, fill=(48, 62, 40, 255))
    draw = cell.paint()
    rng = random.Random(15)
    for _ in range(9):
        x, y = rng.randrange(7, 25), rng.randrange(12, 26)
        draw.line([(x, y), (x + rng.choice((-2, 2)), y - 2)], fill=GRASS_DRY)
    draw = cell.flat()
    for x, y in ((10, 16), (20, 14), (16, 22), (22, 21), (8, 22)):
        draw.point([(x + 1, y), (x, y + 1)], fill=BLOOD)
        draw.point((x, y), fill=POTION)
    return grounded(cell.image(), (4, 21, 30, 31), alpha=100)


def stump_tile():
    """A stump: its bark, its roots and the rings of its cut."""
    cell = lit()
    draw = cell.part(depth=2, cast=0)
    draw.polygon([(10, 24), (6, 28), (10, 28)], fill=BARK)
    draw.polygon([(22, 24), (26, 28), (22, 28)], fill=BARK)
    draw = cell.part(depth=5, cast=0)
    draw.rectangle([10, 16, 22, 27], fill=BARK)
    draw = cell.paint()
    for x, top in ((12, 19), (15, 21), (18, 20), (20, 22)):
        draw.line([(x, top), (x, 27)], fill=BARK_DARK)
    draw = cell.part(depth=1.5, cast=0)
    draw.ellipse([9, 11, 23, 20], fill=WOOD_LIGHT)
    draw = cell.paint()
    draw.ellipse([11, 12, 21, 19], outline=WOOD)
    draw.ellipse([14, 14, 18, 17], outline=WOOD)
    draw.point((16, 15), fill=WOOD_DARK)
    draw.line([(19, 12), (22, 14)], fill=WOOD_DARK)
    cell.outline(OUTLINE)
    return grounded(cell.image(), (7, 22, 29, 31), alpha=100)


def grave_tile(cross):
    """A gravestone with its carving and moss, or a wooden cross bound with a cord."""
    cell = lit()
    if cross:
        draw = cell.part(depth=1.5, cast=0)
        draw.rectangle([14, 6, 17, 28], fill=WOOD)
        draw = cell.part(depth=1.5, cast=1)
        draw.rectangle([8, 11, 23, 14], fill=WOOD)
        draw = cell.paint()
        draw.line([(16, 16), (16, 27)], fill=WOOD_DARK)
        draw.line([(10, 13), (13, 13)], fill=WOOD_DARK)
        draw.line([(19, 12), (22, 12)], fill=WOOD_DARK)
        draw.line([(13, 10), (18, 15)], fill=CLOTH)
        draw.line([(18, 10), (13, 15)], fill=CLOTH_DARK)
    else:
        draw = cell.part(depth=3, cast=0)
        draw.rounded_rectangle([8, 6, 23, 28], radius=6, fill=STONE)
        draw.rectangle([8, 18, 23, 28], fill=STONE)
        draw = cell.paint()
        draw.line([(13, 13), (19, 13)], fill=STONE_DARK)
        draw.line([(16, 10), (16, 19)], fill=STONE_DARK)
        draw.line([(12, 23), (20, 23)], fill=STONE_DARK)
        draw.line([(20, 7), (22, 11)], fill=STONE_DARK)
        draw.point([(9, 27), (10, 27), (11, 26), (10, 26), (21, 27), (22, 26), (22, 27), (12, 28)], fill=LEAF)
        draw.point([(10, 25), (21, 26)], fill=LEAF_LIGHT)
        cell.shift([(x, 14) for x in range(13, 20)] + [(17, y) for y in range(10, 20)]
                   + [(x, 24) for x in range(12, 21)], 1)
    cell.grain(46 + cross, 0.05, 2, 1)
    cell.outline(OUTLINE)
    return grounded(cell.image(), (6, 23, 30, 31), alpha=130)


BRICKS = (STONE, STONE, (112, 104, 106, 255), (96, 98, 112, 255))


def bricks(cell, box, seed, cut=None):
    """Fills a box of a canvas with stone bricks of a few grays over their dark mortar, each one a small volume.
    cut(x, y) tells the pixels that are missing."""
    left, top, right, bottom = box
    draw = cell.paint()
    draw.rectangle([left, top, right, bottom], fill=tone(STONE_DARK, -1))
    if cut:
        erase(cell, cut)
    draw = cell.part(depth=1.5, cast=0, closed=False, soft=True)
    rng = random.Random(seed)
    for row, y in enumerate(range(top, bottom + 1, 8)):
        x = left - (row % 2) * 6
        while x <= right:
            w = 10 + rng.randrange(3)
            x0, x1, y1 = max(left, x), min(right, x + w - 1), min(bottom, y + 6)
            color = rng.choice(BRICKS)
            if x1 >= x0:
                draw.rectangle([x0, y, x1, y1], fill=color)
            x += w + 1
    if cut:
        erase(cell, cut)


def wall_tile(kind):
    """A ruined wall seen from the front: whole, crumbled low, or a broken pillar; moss grows at its foot."""
    cell = lit()
    if kind == "whole":
        bricks(cell, (0, 0, TILE - 1, TILE - 1), 21)
        draw = cell.paint()
        draw.point([(3, 30), (4, 31), (5, 30), (12, 31), (20, 30), (21, 31), (27, 30), (9, 13), (10, 14), (24, 6)],
                   fill=LEAF)
        draw.line([(17, 3), (15, 9)], fill=STONE_DARK)
        draw.line([(15, 9), (16, 13)], fill=STONE_DARK)
        cell.shade(lambda x, y: y >= 29, -1)
        cell.grain(22, 0.05, 2, 1)
        return cell.image()
    if kind == "low":
        crumbled = (3, 0, 5, 2, 6, 1, 4, 0)
        bricks(cell, (0, 12, TILE - 1, TILE - 1), 23, lambda x, y: y < 12 + crumbled[x // 4])
        draw = cell.paint()
        draw.point([(2, 31), (3, 30), (14, 31), (15, 30), (25, 31), (26, 31), (29, 30)], fill=LEAF)
        cell.shift([(x, 12 + crumbled[x // 4]) for x in range(TILE)], 2)
        cell.shade(lambda x, y: y >= 29, -1)
        cell.grain(24, 0.05, 2, 1)
        return cell.image()
    broken = (4, 1, 0, 3, 5, 2, 0)
    bricks(cell, (9, 4, 22, 29), 27, lambda x, y: 9 <= x <= 22 and y < 4 + broken[(x - 9) // 2])
    draw = cell.paint()
    draw.point([(9, 29), (10, 28), (10, 29), (21, 29), (22, 28)], fill=LEAF)
    cell.shade(lambda x, y: x <= 10, 1)
    cell.shade(lambda x, y: x >= 21, -1)
    cell.grain(28, 0.05, 2, 1)
    cell.outline(OUTLINE)
    return grounded(cell.image(), (5, 24, 30, 31), alpha=110)


def wall_top_tile(full):
    """The top of a wall, drawn over the walkers behind it: flagstones lit from the top left; the whole cell, or its
    broken upper edge."""
    top = 0 if full else 16
    broken = (2, 5, 1, 0, 4, 6, 3, 1)

    def cut(x, y):
        return y < top or (not full and y < top + broken[x // 4])

    cell = lit()
    draw = cell.paint()
    draw.rectangle([0, top, TILE - 1, TILE - 1], fill=STONE)
    erase(cell, cut)
    draw = cell.part(depth=1.5, cast=0, closed=False, soft=True)
    rows = [top] + list(range(top + 4, TILE, 9)) + [TILE]
    columns = [0] + list(range(6, TILE, 11)) + [TILE]
    for row in range(len(rows) - 1):
        for column in range(len(columns) - 1):
            box = [columns[column], rows[row], columns[column + 1] - 2, rows[row + 1] - 2]
            if box[2] >= box[0] and box[3] >= box[1]:
                draw.rectangle(box, fill=STONE_LIGHT if (row + column) % 3 else (150, 146, 150, 255))
    erase(cell, cut)
    draw = cell.paint()
    draw.line([(0, TILE - 1), (TILE - 1, TILE - 1)], fill=STONE_DARK)
    draw.point([(3, top + 9), (4, top + 10), (20, top + 12), (27, 29), (28, 30)], fill=LEAF)
    cell.grain(35 + top, 0.06, 2, 1)
    return cell.image()


def fence_tile(broken):
    """A fence of stakes and rails, or its remains: the rails drop their shadow on the stakes."""
    cell = lit()
    if broken:
        draw = cell.part(depth=1.5, cast=0)
        draw.rectangle([4, 17, 6, 28], fill=WOOD)
        draw.point((5, 16), fill=WOOD)
        draw = cell.part(depth=1.5, cast=1)
        draw.line([(7, 24), (20, 28)], fill=WOOD_DARK, width=2)
        draw = cell.part(depth=1.5, cast=1)
        draw.line([(22, 27), (29, 26)], fill=WOOD, width=2)
        cell.outline(OUTLINE)
        return dropped(cell.image())
    draw = cell.part(depth=1.5, cast=0)
    for x in (4, 15, 26):
        draw.rectangle([x, 9, x + 2, 28], fill=WOOD)
        draw.point((x + 1, 8), fill=WOOD)
    draw = cell.part(depth=1.5, cast=1, closed=False)
    draw.rectangle([0, 13, TILE - 1, 15], fill=WOOD_LIGHT)
    draw.rectangle([0, 21, TILE - 1, 23], fill=WOOD)
    draw = cell.paint()
    draw.line([(9, 14), (13, 14)], fill=WOOD)
    draw.line([(19, 22), (24, 22)], fill=WOOD_DARK)
    draw = cell.flat()
    draw.point([(5, 14), (16, 14), (27, 14), (5, 22), (16, 22), (27, 22)], fill=CAVITY)
    cell.outline(OUTLINE)
    return grounded(cell.image(), (2, 27, 10, 30), (13, 27, 21, 30), (24, 27, 31, 30), alpha=90)


def rubble_tile():
    """Fallen stones, walked over."""
    cell = lit()
    draw = cell.part(depth=2, cast=0)
    for index, (x, y, w, h) in enumerate(((4, 18, 7, 5), (14, 22, 6, 4), (21, 15, 6, 5), (9, 9, 5, 4),
                                           (24, 25, 4, 3), (17, 11, 3, 3))):
        draw.rounded_rectangle([x, y, x + w, y + h], radius=1, fill=BRICKS[index % len(BRICKS)])
    cell.grain(53, 0.08, 2, 1)
    return dropped(cell.image(), 2, 84)


def bones_tile():
    """Old bones and a skull on the ground."""
    cell = lit()
    draw = cell.part(depth=1.5, cast=0)
    draw.line([(5, 22), (15, 17)], fill=BONE_DARK, width=2)
    draw.line([(18, 13), (25, 19)], fill=BONE_DARK, width=1)
    draw.rectangle([4, 21, 5, 23], fill=BONE)
    draw.rectangle([15, 16, 16, 18], fill=BONE)
    draw = cell.part(depth=1.5, cast=1)
    draw.line([(12, 25), (22, 24)], fill=BONE, width=2)
    draw.rectangle([11, 24, 12, 26], fill=BONE)
    draw.rectangle([22, 23, 23, 25], fill=BONE)
    draw = cell.part(depth=3, cast=1)
    draw.ellipse([7, 8, 14, 14], fill=BONE)
    draw.rectangle([9, 13, 12, 15], fill=BONE)
    draw = cell.flat()
    draw.point([(9, 10), (12, 10), (9, 11), (12, 11)], fill=CAVITY)
    draw.point([(10, 15), (12, 15)], fill=BONE_DARK)
    return dropped(cell.image(), 1, 80)


def well_tile():
    """A stone well: its round wall, its rim and the dark water in it."""
    cell = lit()
    draw = cell.part(depth=5, cast=0)
    draw.ellipse([4, 8, 27, 28], fill=STONE_DARK)
    draw = cell.paint()
    for x in (9, 16, 22):
        draw.line([(x, 22), (x, 27)], fill=tone(STONE_DARK, -2))
    draw.point([(6, 24), (7, 25), (24, 25)], fill=LEAF)
    draw = cell.part(depth=2, cast=0)
    draw.ellipse([4, 6, 27, 22], fill=STONE)
    draw = cell.paint()
    for start, end in (((5, 14), (8, 14)), ((23, 14), (26, 14)), ((15, 7), (15, 9)), ((15, 19), (15, 21)),
                       ((8, 9), (10, 11)), ((22, 9), (20, 11)), ((8, 19), (10, 17)), ((22, 19), (20, 17))):
        draw.line([start, end], fill=STONE_DARK)
    draw = cell.flat()
    draw.ellipse([8, 9, 23, 19], fill=(22, 26, 40, 255))
    draw.arc([8, 9, 23, 19], 150, 300, fill=(10, 10, 16, 255))
    draw.arc([8, 9, 23, 19], 330, 110, fill=STONE_DARK)
    draw.line([(15, 16), (19, 16)], fill=(58, 74, 104, 255))
    draw.point((13, 14), fill=(58, 74, 104, 255))
    cell.outline(OUTLINE)
    return grounded(cell.image(), (3, 22, 31, 31), alpha=110)


def barrel(broken):
    """A barrel standing, with its staves, hoops and lid, or its staves and hoops once broken."""
    cell = lit()
    if broken:
        staves = (((6, 26), (13, 21)), ((12, 28), (20, 26)), ((18, 23), (26, 27)), ((9, 22), (11, 28)))
        for index, (start, end) in enumerate(staves):
            draw = cell.part(depth=1.5, cast=1)
            draw.line([start, end], fill=WOOD if index % 2 else WOOD_LIGHT, width=3)
            draw = cell.paint()
            draw.line([start, end], fill=WOOD_DARK)
        draw = cell.part(depth=1.5, cast=1)
        draw.arc([10, 20, 22, 28], 160, 380, fill=STEEL_DARK, width=2)
        draw = cell.flat()
        draw.point([(7, 24), (24, 22), (16, 29)], fill=WOOD_LIGHT)
    else:
        draw = cell.part(depth=7, cast=0)
        draw.rounded_rectangle([8, 8, 23, 28], radius=4, fill=WOOD)
        draw = cell.paint()
        for x in (11, 14, 17, 20):
            draw.line([(x, 9), (x, 27)], fill=WOOD_DARK)
        draw.rectangle([8, 13, 23, 14], fill=STEEL_DARK)
        draw.rectangle([8, 22, 23, 23], fill=STEEL_DARK)
        cell.shift([(x, y) for x in range(8, 24) for y in (13, 22)], 1)
        draw = cell.part(depth=1.5, cast=0)
        draw.ellipse([9, 6, 22, 12], fill=WOOD_LIGHT)
        draw = cell.paint()
        draw.ellipse([11, 7, 20, 11], fill=WOOD)
        draw.line([(14, 7), (14, 11)], fill=WOOD_DARK)
        draw.line([(17, 7), (17, 11)], fill=WOOD_DARK)
        draw = cell.flat()
        draw.point([(10, 13), (15, 14), (21, 13), (10, 22), (15, 23), (21, 22)], fill=STEEL_LIGHT)
    cell.outline(OUTLINE)
    return cell.image()


def barrel_tile():
    """A barrel."""
    return grounded(barrel(False), (6, 23, 28, 31), alpha=110)


def cart_tile():
    """A wrecked cart: a tilted bed of boards, a wheel and a shaft."""
    cell = lit()
    draw = cell.part(depth=1.5, cast=0)
    draw.line([(3, 20), (1, 27)], fill=WOOD_DARK, width=2)
    draw = cell.part(depth=3, cast=0)
    draw.polygon([(3, 12), (27, 17), (27, 23), (3, 20)], fill=WOOD)
    draw = cell.paint()
    draw.line([(3, 16), (27, 20)], fill=WOOD_DARK)
    for x in (9, 15, 21):
        top = 12 + (x - 3) * 5 // 24
        draw.line([(x, top + 1), (x, top + 7)], fill=WOOD_DARK)
    draw.point([(5, 14), (5, 18), (25, 18), (25, 21)], fill=STEEL_LIGHT)
    draw = cell.part(depth=3, cast=2)
    draw.ellipse([15, 16, 28, 29], fill=WOOD_DARK)
    draw = cell.part(depth=1.5, cast=0)
    draw.ellipse([18, 19, 25, 26], fill=WOOD)
    draw = cell.paint()
    draw.line([(21, 19), (22, 26)], fill=WOOD_DARK)
    draw.line([(18, 22), (25, 23)], fill=WOOD_DARK)
    draw = cell.flat()
    draw.rectangle([21, 22, 22, 23], fill=STEEL_DARK)
    draw.point((21, 22), fill=STEEL_LIGHT)
    cell.outline(OUTLINE)
    return grounded(cell.image(), (3, 24, 31, 31), alpha=110)


def scarecrow_tile(top):
    """A scarecrow: its post, or, drawn over the walkers, its ragged arms, patched coat and sack head."""
    cell = lit()
    if top:
        draw = cell.part(depth=1.5, cast=0, closed=False)
        draw.rectangle([15, 12, 17, 31], fill=WOOD)
        draw = cell.part(depth=1.5, cast=1)
        draw.rectangle([4, 20, 28, 22], fill=WOOD_DARK)
        draw = cell.part(depth=3, cast=1, closed=False)
        draw.polygon([(9, 20), (23, 20), (22, 31), (10, 31)], fill=CRIMSON_DARK)
        draw.polygon([(4, 22), (9, 22), (6, 29)], fill=CRIMSON_DARK)
        draw.polygon([(23, 22), (28, 22), (26, 30)], fill=CRIMSON_DARK)
        draw = cell.paint()
        draw.rectangle([12, 25, 14, 27], fill=CLOTH_DARK)
        draw.rectangle([18, 22, 19, 24], fill=CRIMSON)
        draw.line([(16, 21), (16, 30)], fill=tone(CRIMSON_DARK, -2))
        draw.point([(3, 23), (4, 24), (28, 23), (29, 24), (11, 20), (21, 20)], fill=GRASS_DRY)
        draw = cell.part(depth=4, cast=2)
        draw.ellipse([11, 6, 21, 18], fill=GRASS_DRY)
        draw = cell.paint()
        draw.line([(12, 17), (20, 17)], fill=CLOTH_DARK)
        draw = cell.flat()
        draw.point([(14, 11), (18, 11), (14, 12), (18, 12)], fill=CAVITY)
        draw.line([(14, 15), (18, 15)], fill=CAVITY)
        draw.point([(15, 14), (17, 16)], fill=CAVITY)
        draw = cell.part(depth=2, cast=2)
        draw.polygon([(9, 8), (16, 1), (23, 8)], fill=WOOD_DARK)
        draw.rectangle([8, 8, 24, 8], fill=WOOD_DARK)
        cell.outline(OUTLINE)
        return cell.image()
    draw = cell.part(depth=1.5, cast=0, closed=False)
    draw.rectangle([15, 0, 17, 28], fill=WOOD)
    draw = cell.part(depth=3, cast=1, closed=False)
    draw.polygon([(10, 0), (22, 0), (21, 10), (18, 7), (15, 11), (12, 8)], fill=CRIMSON_DARK)
    draw = cell.paint()
    draw.line([(16, 0), (16, 8)], fill=tone(CRIMSON_DARK, -2))
    cell.outline(OUTLINE)
    return grounded(cell.image(), (9, 24, 26, 31), alpha=110)


def pumpkin_tile():
    """Rotten crops: three gourds with their ribs and stalks, among withered leaves."""
    cell = lit()
    draw = cell.paint()
    draw.line([(9, 15), (15, 11), (21, 9)], fill=LEAF_DARK)
    draw.line([(21, 17), (20, 22)], fill=LEAF_DARK)
    draw.ellipse([13, 11, 17, 13], fill=LEAF)
    draw.ellipse([14, 25, 17, 28], fill=LEAF)
    for x, y, r, color in ((9, 20, 5, (172, 92, 36, 255)), (22, 13, 4, (124, 76, 40, 255)),
                           (21, 25, 3, (98, 66, 40, 255))):
        draw = cell.part(depth=r, cast=1)
        draw.ellipse([x - r, y - r + 1, x + r, y + r], fill=color)
        draw = cell.paint()
        draw.line([(x, y - r + 2), (x, y + r - 1)], fill=shade(color, 0.72))
        if r > 3:
            draw.arc([x - r + 1, y - r + 1, x + 1, y + r], 100, 260, fill=shade(color, 0.72))
            draw.arc([x - 1, y - r + 1, x + r - 1, y + r], 280, 80, fill=shade(color, 0.72))
        draw = cell.flat()
        draw.point((x, y - r), fill=LEAF_LIGHT)
        draw.point((x + 1, y - r - 1), fill=LEAF)
    cell.outline(OUTLINE)
    return grounded(cell.image(), (4, 22, 17, 27), (18, 15, 29, 19), (18, 26, 27, 30), alpha=84)


def campfire_tile():
    """The remains of a campfire: a bed of ash in a ring of stones, charred logs and a few embers."""
    cell = lit()
    draw = cell.paint()
    draw.ellipse([6, 12, 26, 28], fill=ASH_DARK)
    draw.ellipse([10, 15, 22, 25], fill=(26, 22, 26, 255))
    draw.point([(9, 17), (13, 24), (22, 19), (18, 14), (12, 14), (20, 25)], fill=ASH_LIGHT)
    draw = cell.part(depth=2, cast=1)
    for x, y in ((6, 18), (10, 11), (20, 10), (25, 17), (22, 26), (11, 27), (15, 9), (16, 28), (6, 23), (26, 22)):
        draw.rounded_rectangle([x, y, x + 3, y + 3], radius=1, fill=BRICKS[(x + y) % len(BRICKS)])
    draw = cell.part(depth=1.5, cast=1)
    draw.line([(11, 22), (21, 16)], fill=BARK_DARK, width=2)
    draw = cell.part(depth=1.5, cast=1)
    draw.line([(12, 16), (20, 23)], fill=BARK, width=2)
    draw = cell.flat()
    draw.point([(15, 19), (17, 20), (16, 18)], fill=EMBER)
    draw.point([(16, 19)], fill=FLAME)
    draw.point([(13, 17), (19, 22)], fill=FLAME_DARK)
    return cell.image()


def cliff_tile(face):
    """The rock of the mountains: its top, crags lit on their side toward the top left and capped with snow, or its
    face on the south side, under a lit ledge, ribbed and darker toward its foot."""
    if face:
        image = canvas(TILE, color=ROCK)
        pixels = image.load()
        for y in range(TILE):
            for x in range(TILE):
                rib = x % 8
                spike = 14 + (x - rib) % 5 - abs(rib - 4)
                if y < 2:
                    color = tone(ROCK_LIGHT, 1)
                elif y < 10 or y < spike:
                    color = ROCK_LIGHT if rib < 6 else ROCK
                elif y >= 27:
                    color = tone(ROCK_DARK, -1 if rib >= 6 else 0)
                else:
                    level = 1 if rib < 2 else -2 if rib >= 6 else 0
                    if y < spike + 2:
                        level -= 1
                    if y >= 23:
                        level -= 1
                    color = tone(ROCK, level)
                pixels[x, y] = color
        rough(image, 51, ROCK, 0.1, (-1, -2, 1))
        return image
    cell = lit(wrap=True)
    cell.stamp(canvas(TILE, color=ROCK_LIGHT), "paint")
    draw = cell.part(depth=4, cast=0, closed=False)
    draw.polygon([(0, 20), (9, 11), (17, 19), (25, 9), (31, 15), (31, 31), (0, 31)], fill=ROCK)
    facet(cell, [(9, 11), (17, 19), (12, 31), (5, 31)], -1)
    facet(cell, [(25, 9), (31, 15), (31, 31), (24, 31)], -1)
    facet(cell, [(0, 20), (9, 11), (5, 31), (0, 31)], 1)
    facet(cell, [(17, 19), (25, 9), (24, 31), (12, 31)], 1)
    draw = cell.paint()
    draw.line([(3, 4), (8, 6)], fill=ROCK)
    draw.line([(19, 3), (23, 2)], fill=ROCK)
    draw.line([(12, 7), (14, 5)], fill=ROCK)
    draw.line([(20, 21), (22, 28)], fill=ROCK_DARK)
    draw.line([(3, 23), (4, 29)], fill=ROCK_DARK)
    draw = cell.flat()
    draw.polygon([(7, 13), (9, 11), (11, 13)], fill=WHITE)
    draw.polygon([(23, 11), (25, 9), (27, 11)], fill=WHITE)
    draw.point([(10, 13), (11, 13), (26, 11), (27, 11)], fill=(176, 188, 214, 255))
    cell.grain(52, 0.1, 2, 1)
    return cell.image()


def peak_tile():
    """The upper edge of the mountains, drawn over the walkers behind them: two summits with their snow."""
    cell = lit()
    draw = cell.part(depth=5, cast=0, closed=False)
    draw.polygon([(0, 31), (0, 22), (6, 13), (12, 21), (19, 9), (26, 20), (31, 16), (31, 31)], fill=ROCK_LIGHT)
    facet(cell, [(6, 13), (12, 21), (11, 31), (6, 31)], -1)
    facet(cell, [(19, 9), (26, 20), (25, 31), (19, 31)], -1)
    draw = cell.paint()
    draw.line([(3, 22), (4, 30)], fill=ROCK)
    draw.line([(15, 19), (16, 30)], fill=ROCK)
    draw.line([(28, 21), (29, 30)], fill=ROCK)
    draw = cell.flat()
    draw.polygon([(17, 12), (19, 9), (21, 12)], fill=WHITE)
    draw.polygon([(5, 15), (6, 13), (7, 15)], fill=WHITE)
    draw.point([(20, 11), (20, 12), (21, 12), (7, 15)], fill=(176, 188, 214, 255))
    cell.grain(53, 0.1, 2, 1)
    cell.outline(ROCK_DARK)
    return cell.image()


def beam_tile():
    """A fallen roof beam, charred, drawn over the walkers under it."""
    cell = lit()
    draw = cell.part(depth=3, cast=0, closed=False)
    draw.polygon([(0, 8), (31, 18), (31, 24), (0, 14)], fill=WOOD_DARK)
    draw = cell.paint()
    draw.line([(0, 11), (31, 21)], fill=BARK_DARK)
    draw.line([(4, 12), (12, 15)], fill=WOOD)
    draw.line([(18, 15), (28, 18)], fill=WOOD)
    for x in (6, 17, 27):
        draw.rectangle([x, 11 + x // 3, x + 1, 12 + x // 3], fill=ASH_DARK)
    draw = cell.flat()
    draw.point([(11, 13), (23, 19)], fill=EMBER)
    return cell.image()


ROUND = 15


def water_tile(mask):
    """Still water, laid on the layer of the things over the ground: the sides where the bank lies (bit 0 north,
    1 east, 2 south, 3 west) are cut into a shore that lets the ground show. The bank stands over the water: the
    north and west shores drop their shadow on it, the south and east ones are lit, with foam at their foot."""
    image = canvas(TILE, color=WATER)
    rough(image, 300 + mask, WATER, 0.07)
    draw = ImageDraw.Draw(image)
    rng = random.Random(900 + mask)
    for _ in range(3):
        x, y = rng.randrange(7, TILE - 13), rng.randrange(8, TILE - 8)
        draw.line([(x, y), (x + 4, y)], fill=WATER_DARK)
        draw.line([(x + 1, y - 1), (x + 3, y - 1)], fill=WATER_LIGHT)
    depth = []
    for _ in range(4):
        value, line = 4, []
        for _ in range(TILE):
            value = max(3, min(6, value + rng.choice((-1, 0, 0, 1))))
            line.append(value)
        depth.append(line)
    pixels = image.load()
    for y in range(TILE):
        for x in range(TILE):
            gaps = []
            if mask & 1:
                gaps.append((y - depth[0][x], True))
            if mask & 2:
                gaps.append((TILE - 1 - x - depth[1][y], False))
            if mask & 4:
                gaps.append((TILE - 1 - y - depth[2][x], False))
            if mask & 8:
                gaps.append((x - depth[3][y], True))
            for bits, corner_x, corner_y in ((9, 0, 0), (3, TILE - 1, 0), (6, TILE - 1, TILE - 1), (12, 0, TILE - 1)):
                # A corner of the bank is rounded: the water keeps inside a circle that touches both sides.
                inside_x, inside_y = abs(x - corner_x), abs(y - corner_y)
                if mask & bits == bits and inside_x < ROUND and inside_y < ROUND:
                    shaded = bits == 9 or (bits == 3 and inside_y < inside_x) or (bits == 12 and inside_x < inside_y)
                    gaps.append((int(ROUND - math.hypot(ROUND - inside_x, ROUND - inside_y)) - 4, shaded))
            if gaps:
                gap, shaded = min(gaps)
                if gap < 0:
                    pixels[x, y] = CLEAR
                elif gap == 0:
                    pixels[x, y] = tone(MUD, -1 if shaded else 1)
                elif shaded and gap <= 3:
                    pixels[x, y] = tone(WATER_DARK, -1 if gap == 1 else 0)
                elif gap == 1:
                    pixels[x, y] = FOAM if (x + y) % 3 else WATER_LIGHT
                elif gap == 2:
                    pixels[x, y] = WATER_LIGHT
    return image


TILE_COLUMNS = 8
GRASS_TILES = 0
PLANKS, FURROWS, COBBLE = 4, 5, 6
DIRT_TILES = 8
ASH_TILES = 24
# The tiles of dirt and of ash that round one corner, the grass lying only on the diagonal: north-east, south-east,
# south-west, north-west.
DIRT_CORNERS = 88
ASH_CORNERS = 92
TRUNK, DEAD_TRUNK, ROCK_TILE, STONES, BUSH, STUMP, GRAVE, CROSS = 40, 41, 42, 43, 44, 45, 46, 47
WALL, WALL_LOW, PILLAR, FENCE, FENCE_BROKEN, RUBBLE, BONES, WELL = 48, 49, 50, 51, 52, 53, 54, 55
BARREL, CART, SCARECROW, PUMPKIN, CAMPFIRE, CLIFF, CLIFF_TOP = 56, 57, 58, 59, 60, 61, 62
# Tile 63 stays empty: the other crest of a cliff is CLIFF_TOP mirrored left to right (FLIP_HORIZONTAL, ADR-0268).
CANOPY, DEAD_CANOPY, PEAK, WALL_TOP, WALL_TOP_EDGE, SCARECROW_TOP, BEAM = 64, 65, 66, 67, 68, 69, 70
WATER_TILES = 72
# The later frames of the shimmer of the water (ADR-0268): frame k (1 to 3) of the water tile WATER_TILES + mask is
# the tile WATER_FRAMES + (k - 1) * 16 + mask, its first frame the water tile itself.
WATER_FRAMES = 96
SHIMMER_FRAMES, SHIMMER_MILLIS = 4, 300
# The variants of the grounds (ADR-0313), after the frames of the water: eight lawns with a detail, four tiles of the
# bleak lands, four of dirt and four of ash to mix with the plain ones, two worn pavings and an unbroken floor.
GRASS_DETAILS, BLEAK_GRASSES, DIRT_VARIANTS, ASH_VARIANTS = 144, 152, 156, 160
COBBLE_VARIANTS, PLANKS_VARIANT = 164, 166
# Tile 167 stays empty. The prop tiles without their shadow (ADR-0313), drawn over the walkers behind them: in the
# order of UPRIGHT_PROPS.
UPRIGHT = 168
TILE_COUNT = 176
# Tiled's flag of a cell mirrored left to right, in the bits of a global tile id above the tile (ADR-0231).
FLIP_HORIZONTAL = 1 << 31
TILE_BITS = (1 << 28) - 1
UPRIGHT_PROPS = (ROCK_TILE, STONES, BUSH, STUMP, GRAVE, CROSS, BONES)
SOLID = (TRUNK, DEAD_TRUNK, ROCK_TILE, STONES, BUSH, STUMP, GRAVE, CROSS, WALL, WALL_LOW, PILLAR, FENCE, WELL, BARREL,
         CART, SCARECROW, CLIFF, CLIFF_TOP, WALL_TOP) + tuple(range(WATER_TILES, WATER_TILES + 16))


def water_frame(mask, frame):
    """The tile of a frame of the shimmer of the water tile of a mask: the water tile itself for the first frame, the
    rows after the tiles placed in the level for the others."""
    return WATER_TILES + mask if frame == 0 else WATER_FRAMES + (frame - 1) * 16 + mask


def shimmering(water, glints, frame):
    """A frame of the shimmer of a water tile: the glints of the frame drawn over it, as the shimmer was drawn over
    each water cell before the tiles were animated."""
    image = water.copy()
    image.alpha_composite(glints.crop((frame * TILE, 0, (frame + 1) * TILE, TILE)))
    return image


def shimmer_animation(mask):
    """The Tiled animation of the water tile of a mask: its four frames, from the frame given by the mask, so that
    the banks of a lake do not all shimmer together."""
    start = mask % SHIMMER_FRAMES
    return [{"tileid": water_frame(mask, (start + step) % SHIMMER_FRAMES), "duration": SHIMMER_MILLIS}
            for step in range(SHIMMER_FRAMES)]


def tiles():
    """The tileset: 8 columns by 22 rows of 32 by 32 tiles: the tiles placed in the levels, six rows of the later
    frames of the water, then the variants of the grounds and the upright parts of the props (ADR-0313)."""
    image = sheet(TILE_COLUMNS, TILE_COUNT // TILE_COLUMNS, TILE)
    drawn = {PLANKS: planks_tile(), FURROWS: furrows_tile(), COBBLE: cobble_tile(),
             TRUNK: trunk_tile(False), DEAD_TRUNK: trunk_tile(True), ROCK_TILE: rock_tile(0), STONES: rock_tile(1),
             BUSH: bush_tile(), STUMP: stump_tile(), GRAVE: grave_tile(False), CROSS: grave_tile(True),
             WALL: wall_tile("whole"), WALL_LOW: wall_tile("low"), PILLAR: wall_tile("pillar"),
             FENCE: fence_tile(False), FENCE_BROKEN: fence_tile(True), RUBBLE: rubble_tile(), BONES: bones_tile(),
             WELL: well_tile(), BARREL: barrel_tile(), CART: cart_tile(), SCARECROW: scarecrow_tile(False),
             PUMPKIN: pumpkin_tile(), CAMPFIRE: campfire_tile(), CLIFF: cliff_tile(True),
             CLIFF_TOP: cliff_tile(False),
             CANOPY: canopy_tile(False), DEAD_CANOPY: canopy_tile(True), PEAK: peak_tile(),
             WALL_TOP: wall_top_tile(True), WALL_TOP_EDGE: wall_top_tile(False),
             SCARECROW_TOP: scarecrow_tile(True), BEAM: beam_tile()}
    for variant in range(4):
        drawn[GRASS_TILES + variant] = grass_tile(variant)
        drawn[BLEAK_GRASSES + variant] = bleak_grass(variant)
        drawn[DIRT_VARIANTS + variant] = dirt_variant(variant)
        drawn[ASH_VARIANTS + variant] = ash_variant(variant)
    for variant in range(8):
        drawn[GRASS_DETAILS + variant] = grass_detail(variant)
    drawn[COBBLE_VARIANTS] = cobble_tile(43, 1)
    drawn[COBBLE_VARIANTS + 1] = cobble_tile(47, 2)
    drawn[PLANKS_VARIANT] = planks_tile(33, False)
    for index, prop in enumerate(UPRIGHT_PROPS):
        drawn[UPRIGHT + index] = upright(drawn[prop])
    glints = ripples()
    for mask in range(16):
        drawn[DIRT_TILES + mask] = edged(dirt_tile(mask), mask, 100 + mask)
        drawn[ASH_TILES + mask] = edged(ash_tile(mask), mask, 200 + mask, scorch=True)
        if mask < 4:
            drawn[DIRT_CORNERS + mask] = edged(dirt_tile(mask), 0, 300 + mask, mask)
            drawn[ASH_CORNERS + mask] = edged(ash_tile(mask), 0, 400 + mask, mask, True)
        water = water_tile(mask)
        for frame in range(SHIMMER_FRAMES):
            drawn[water_frame(mask, frame)] = shimmering(water, glints, frame)
    for index, tile in drawn.items():
        paste(image, index, tile, TILE_COLUMNS)
    return image


# --- Characters -----------------------------------------------------------------------------------------------------

FEET = 38
CENTER = 24
SHADOW = (14, 12, 16, 96)
INK = (24, 18, 26, 255)
DOWN, SIDE, UP = "down", "side", "up"
DOWN_RIGHT, UP_RIGHT = "down-right", "up-right"
DIAGONAL_VIEWS = (DOWN_RIGHT, UP_RIGHT)
FRONT = (DOWN, DOWN_RIGHT)
BACK = (UP, UP_RIGHT)
# West rows are drawn in right-facing coordinates and reflected by the renderer.
# Exchange the near and far arms before reflection to preserve anatomical handedness.
WEST_VIEWS = {"left": SIDE, "down-left": DOWN_RIGHT, "up-left": UP_RIGHT}
FACINGS = (DOWN, SIDE, UP, DOWN_RIGHT, UP_RIGHT, *WEST_VIEWS)
SOLDIER, SKELETON, GOBLIN_KIND = "soldier", "skeleton", "goblin"
HEIGHTS = {SOLDIER: 30, SKELETON: 30, GOBLIN_KIND: 24}
# Weapon angle in degrees (0 right, 90 up) of each facing: at rest, then for the three frames of an attack.
REST = {DOWN: 105, SIDE: 32, UP: 75, DOWN_RIGHT: -27, UP_RIGHT: 62}
SWING = {DOWN: (128, 267, 310), SIDE: (125, 8, -42), UP: (48, 65, 98),
         DOWN_RIGHT: (86, -45, -65), UP_RIGHT: (55, 45, 74)}


# Angle of a bow or a crossbow that shoots, by facing.
AIM = {DOWN: 270, SIDE: 0, UP: 90, DOWN_RIGHT: 315, UP_RIGHT: 45}
# The weapons the soldier holds: a blade (length, blade, edge, guard), an axe (length, size of the head, two heads),
# a bow or a crossbow.
HELD = {"fist": None,
        "rusty_sword": ("blade", 12, RUST, RUST_DARK, STONE_DARK),
        "iron_sword": ("blade", 14, STEEL_LIGHT, STEEL, GOLD_DARK),
        "hatchet": ("axe", 11, 3, False),
        "battle_axe": ("axe", 13, 4, True),
        "great_axe": ("axe", 15, 5, True),
        "short_bow": ("bow",),
        "crossbow": ("crossbow",)}


class Nowhere:
    """A canvas that keeps nothing: the parts of the soldier that were not asked are drawn there."""

    def __init__(self):
        self.draw = ImageDraw.Draw(canvas(CELL))

    def part(self, **_):
        """A volume that is not kept."""
        return self.draw

    def paint(self):
        """A mark that is not kept."""
        return self.draw

    def flat(self):
        """A detail that is not kept."""
        return self.draw


def projected_length(hand, angle, length, size, margin):
    """Foreshorten extended swings so the tip and its outline stay inside the frame."""
    radians = math.radians(angle)
    for position, direction in zip(hand, (math.cos(radians), -math.sin(radians))):
        if direction > 0:
            length = min(length, (size - position - margin) / direction)
        elif direction < 0:
            length = min(length, (position - margin) / -direction)
    return length


def blade(cv, hand, angle, length, colors, guard):
    """A blade held in a hand, with its guard: a dark edge around a bright flat."""
    radians = math.radians(angle)
    dx, dy = math.cos(radians), -math.sin(radians)
    length = projected_length(hand, angle, length, CELL, 4)
    tip = (hand[0] + dx * length, hand[1] + dy * length)
    draw = cv.part(depth=1.5, cast=1)
    draw.line([hand, tip], fill=colors[1], width=3)
    draw = cv.paint()
    draw.line([hand, tip], fill=colors[0], width=1)
    cross = (hand[0] + dx * 3, hand[1] + dy * 3)
    draw = cv.part(depth=1.5, cast=0)
    draw.line([(cross[0] - dy * 3, cross[1] + dx * 3), (cross[0] + dy * 3, cross[1] - dx * 3)], fill=guard, width=2)


def held(cv, style, hand, angle, drawn):
    """The weapon of the soldier, held in a hand: its angle in degrees, the string of a bow drawn or not."""
    shape = HELD[style]
    if shape is None:
        return
    radians = math.radians(angle)
    dx, dy = math.cos(radians), -math.sin(radians)
    px, py = -dy, dx
    if shape[0] == "blade":
        blade(cv, hand, angle, shape[1], (shape[2], shape[3]), shape[4])
    elif shape[0] == "axe":
        length, size, double = shape[1], shape[2], shape[3]
        length = projected_length(hand, angle, length, CELL, 7)
        tip = (hand[0] + dx * length, hand[1] + dy * length)
        draw = cv.part(depth=1.5, cast=1)
        draw.line([(hand[0] - dx * 2, hand[1] - dy * 2), tip], fill=WOOD_DARK, width=2)
        neck = (hand[0] + dx * (length - 3), hand[1] + dy * (length - 3))
        for side in ((1, -1) if double else (1,)):
            edge = [(neck[0] + dx * (size - 1) + px * size * side, neck[1] + dy * (size - 1) + py * size * side),
                    (neck[0] - dx * (size - 1) + px * size * side, neck[1] - dy * (size - 1) + py * size * side)]
            draw = cv.part(depth=1.5, cast=1)
            draw.polygon([(neck[0] - dx * 2, neck[1] - dy * 2), (neck[0] + dx * 2, neck[1] + dy * 2)] + edge,
                         fill=STEEL)
            draw = cv.flat()
            draw.line(edge, fill=STEEL_LIGHT)
    elif shape[0] == "bow":
        grip = (hand[0] + dx * 3, hand[1] + dy * 3)
        ends = [(hand[0] - dx * 2 + px * 8 * side, hand[1] - dy * 2 + py * 8 * side) for side in (1, -1)]
        pull = (hand[0] - dx * (5 if drawn else 2), hand[1] - dy * (5 if drawn else 2))
        draw = cv.flat()
        draw.line([ends[0], pull, ends[1]], fill=BONE_DARK, width=1)
        draw = cv.part(depth=1.5, cast=0)
        draw.line([ends[0], grip, ends[1]], fill=WOOD, width=2)
        draw = cv.flat()
        draw.point(grip, fill=LEATHER_LIGHT)
        if drawn:
            draw.line([pull, (hand[0] + dx * 7, hand[1] + dy * 7)], fill=BONE, width=1)
    else:
        front = (hand[0] + dx * 8, hand[1] + dy * 8)
        draw = cv.part(depth=1.5, cast=0)
        draw.line([(hand[0] - dx * 3, hand[1] - dy * 3), front], fill=WOOD, width=3)
        cross = (hand[0] + dx * 6, hand[1] + dy * 6)
        ends = [(cross[0] + px * 6 * side, cross[1] + py * 6 * side) for side in (1, -1)]
        pull = (hand[0] + dx * (1 if drawn else 4), hand[1] + dy * (1 if drawn else 4))
        draw = cv.flat()
        draw.line([ends[0], pull, ends[1]], fill=BONE_DARK, width=1)
        draw = cv.part(depth=1.5, cast=0)
        draw.line([ends[0], ends[1]], fill=STEEL_DARK, width=2)
        if drawn:
            draw = cv.flat()
            draw.line([pull, front], fill=STEEL_LIGHT, width=1)


def weapon(cv, kind, hand, angle, length):
    """The weapon of a monster, held in a hand: a stone blade with its guard, or the nailed club of the goblin."""
    radians = math.radians(angle)
    dx, dy = math.cos(radians), -math.sin(radians)
    tip = (hand[0] + dx * length, hand[1] + dy * length)
    if kind == GOBLIN_KIND:
        draw = cv.part(depth=1.5, cast=1)
        draw.line([hand, tip], fill=WOOD_DARK, width=2)
        knob = (hand[0] + dx * (length - 2), hand[1] + dy * (length - 2))
        draw = cv.part(depth=3, cast=1)
        draw.ellipse([knob[0] - 3, knob[1] - 3, knob[0] + 3, knob[1] + 3], fill=WOOD)
        draw = cv.flat()
        draw.point((knob[0] + 2, knob[1] + 1), fill=STEEL)
        draw.point((knob[0] - 2, knob[1] + 2), fill=STEEL_DARK)
    else:
        blade(cv, hand, angle, length, (STONE_LIGHT, STONE_DARK), STONE_DARK)


def bare_head(cv, facing, x, top):
    """The head of the soldier without a helm: its face under brown hair."""
    draw = cv.part(depth=5, cast=2)
    draw.ellipse([x, top, x + 12, top + 11], fill=SKIN)
    draw = cv.paint()
    draw.chord([x, top - 1, x + 12, top + 9], 180, 360, fill=HAIR)
    draw.line([(x + 3, top + 1), (x + 7, top + 1)], fill=shade(HAIR, 1.4))
    if facing == DOWN_RIGHT:
        draw.rectangle([x, top + 4, x + 2, top + 8], fill=HAIR)
        draw.point((x + 9, top + 8), fill=SKIN_DARK)
        draw.line([(x + 6, top + 10), (x + 9, top + 10)], fill=SKIN_DARK)
        draw = cv.flat()
        draw.point([(x + 6, top + 7), (x + 11, top + 7)], fill=INK)
    elif facing in BACK:
        draw.ellipse([x, top, x + 12, top + 11], fill=HAIR)
        if facing == UP_RIGHT:
            draw.rectangle([x + 10, top + 5, x + 11, top + 8], fill=SKIN)
            draw.point((x + 10, top + 7), fill=SKIN_DARK)
            x -= 1
        draw.line([(x + 4, top + 2), (x + 4, top + 8)], fill=shade(HAIR, 1.4))
        draw.line([(x + 8, top + 3), (x + 8, top + 9)], fill=shade(HAIR, 0.7))
        draw.line([(x + 2, top + 5), (x + 2, top + 9)], fill=shade(HAIR, 0.7))
    elif facing == DOWN:
        draw.line([(x + 4, top + 10), (x + 8, top + 10)], fill=SKIN_DARK)
        draw.point([(x + 1, top + 5), (x + 11, top + 5), (x + 2, top + 5), (x + 10, top + 5)], fill=HAIR)
        draw.point((x + 6, top + 8), fill=SKIN_DARK)
        draw = cv.flat()
        draw.point([(x + 3, top + 7), (x + 9, top + 7)], fill=INK)
    else:
        draw.rectangle([x, top + 4, x + 3, top + 8], fill=HAIR)
        draw.line([(x + 7, top + 10), (x + 10, top + 10)], fill=SKIN_DARK)
        draw.point((x + 4, top + 7), fill=SKIN_DARK)
        draw = cv.flat()
        draw.point((x + 8, top + 7), fill=INK)


def helm(cv, facing, x, top):
    """The iron helm, over the head of the soldier: its dome, its band, its nasal and its crimson crest."""
    draw = cv.part(depth=4, cast=1)
    draw.chord([x, top - 1, x + 12, top + 10], 180, 360, fill=STEEL)
    draw.rectangle([x, top + 4, x + 12, top + 5], fill=STEEL_DARK)
    if facing in BACK:
        draw.ellipse([x, top, x + 12, top + 11], fill=STEEL)
    elif facing == DOWN_RIGHT:
        draw.rectangle([x + 8, top + 4, x + 9, top + 8], fill=STEEL_DARK)
    elif facing == DOWN:
        draw.rectangle([x + 5, top + 4, x + 7, top + 8], fill=STEEL_DARK)
    else:
        draw.rectangle([x + 9, top + 4, x + 10, top + 8], fill=STEEL_DARK)
    draw = cv.paint()
    if facing in BACK:
        seam = x + (3 if facing == UP_RIGHT else 6)
        draw.line([(seam, top), (seam, top + 10)], fill=STEEL_DARK)
        draw.line([(x + 1, top + 8), (x + 11, top + 8)], fill=STEEL_DARK)
    else:
        draw.point([(x + 2, top + 4), (x + 10, top + 4)] if facing == DOWN else [(x + 2, top + 4), (x + 6, top + 4)],
                   fill=STEEL_LIGHT)
    draw = cv.flat()
    if facing in DIAGONAL_VIEWS:
        draw.line([(x + 3, top - 1), (x + 7, top - 2)], fill=CRIMSON)
    draw.line([(x + 6, top - 2), (x + 6, top - 1)], fill=CRIMSON)
    draw.point((x + 6, top - 2), fill=tone(CRIMSON, 1))


def torso_offset(facing):
    """Offset of the breast or spine from the middle of a turned torso."""
    return {DOWN_RIGHT: 2, UP_RIGHT: -2}.get(facing, 0)


def tunic(cv, facing, box):
    """The clothes of the soldier under its armor: a plain tunic and a belt."""
    left, top, right, bottom = box
    middle = (left + right) // 2 + torso_offset(facing)
    draw = cv.part(depth=3, cast=1)
    draw.rectangle(box, fill=CLOTH)
    draw = cv.paint()
    draw.rectangle([left, bottom - 2, right, bottom - 1], fill=LEATHER_DARK)
    if facing in FRONT:
        draw.line([(middle - 1, top), (middle, top + 2)], fill=CLOTH_DARK)
        draw.line([(middle + 2, top), (middle + 1, top + 2)], fill=CLOTH_DARK)
        draw.point([(left + 2, top + 5), (right - 2, top + 6), (left + 3, top + 6)], fill=CLOTH_DARK)
        draw.point((middle, bottom - 2), fill=STEEL)
    elif facing in BACK:
        draw.line([(middle, top + 1), (middle, bottom - 3)], fill=CLOTH_DARK)
    else:
        draw.line([(left + 2, top + 3), (left + 2, bottom - 3)], fill=CLOTH_DARK)


def armor(cv, style, facing, box):
    """The armor of the soldier over its tunic: boiled leather with straps and studs, or mail under a crimson
    surcoat."""
    left, top, right, bottom = box
    middle = (left + right) // 2 + torso_offset(facing)
    draw = cv.part(depth=3, cast=1)
    if style == "chain_mail":
        draw.rectangle(box, fill=STEEL)
        draw = cv.paint()
        for y in range(top, bottom + 1, 2):
            for x in range(left + (y // 2) % 2, right + 1, 2):
                draw.point((x, y), fill=STEEL_DARK)
        draw.rectangle([left + 2, top + 2, right - 2, bottom - 3], fill=CRIMSON)
        draw.rectangle([left, bottom - 2, right, bottom - 1], fill=LEATHER_DARK)
        draw.rectangle([left, top, right, top + 1], fill=STEEL_LIGHT)
        if facing in FRONT:
            draw.point((middle, bottom - 2), fill=GOLD)
            draw.point([(middle, top + 4), (middle + 1, top + 4), (middle, top + 6), (middle + 1, top + 6),
                        (middle - 1, top + 5), (middle + 2, top + 5)], fill=GOLD_DARK)
        elif facing in BACK:
            draw.line([(middle, top + 3), (middle, bottom - 4)], fill=CRIMSON_DARK)
    else:
        draw.rectangle(box, fill=LEATHER)
        draw = cv.paint()
        draw.rectangle([left, bottom - 2, right, bottom - 1], fill=BARK_DARK)
        draw.rectangle([left, top, right, top + 1], fill=LEATHER_LIGHT)
        if facing != SIDE:
            draw.line([(left + 2, top + 2), (right - 2, bottom - 4)], fill=LEATHER_DARK)
            draw.point((middle, bottom - 2), fill=STEEL)
            draw.point([(left + 2, bottom - 4), (right - 2, top + 3)], fill=LEATHER_LIGHT)
        else:
            draw.line([(left + 3, top + 3), (left + 3, bottom - 3)], fill=LEATHER_DARK)


def sleeve(style):
    """The color of the arms of the soldier under an armor."""
    return STEEL if style == "chain_mail" else LEATHER_DARK


def head(cv, kind, facing, x, top):
    """The head of a monster, its top-left corner given: a skull with an ember in its sockets, or a goblin face with
    its ears."""
    if kind == SKELETON:
        draw = cv.part(depth=5, cast=2)
        draw.ellipse([x, top, x + 12, top + 10], fill=BONE)
        draw.rectangle([x + 3, top + 8, x + 9, top + 12], fill=BONE)
        if facing == DOWN_RIGHT:
            draw.rectangle([x + 5, top + 8, x + 11, top + 12], fill=BONE)
            draw = cv.flat()
            draw.rectangle([x + 5, top + 4, x + 7, top + 6], fill=CAVITY)
            draw.rectangle([x + 10, top + 4, x + 11, top + 6], fill=CAVITY)
            draw.point([(x + 6, top + 5), (x + 11, top + 5)], fill=EMBER)
            draw.point([(x + 9, top + 8), (x + 7, top + 11), (x + 9, top + 11)], fill=CAVITY)
        elif facing in BACK:
            x += torso_offset(facing)
            draw = cv.paint()
            draw.line([(x + 6, top + 2), (x + 6, top + 8)], fill=BONE_DARK)
            draw.point([(x + 5, top + 5), (x + 4, top + 6)], fill=BONE_DARK)
        elif facing == DOWN:
            draw = cv.flat()
            draw.rectangle([x + 2, top + 4, x + 4, top + 6], fill=CAVITY)
            draw.rectangle([x + 8, top + 4, x + 10, top + 6], fill=CAVITY)
            draw.point((x + 6, top + 8), fill=CAVITY)
            draw.point([(x + 4, top + 11), (x + 6, top + 11), (x + 8, top + 11)], fill=CAVITY)
            draw.point([(x + 3, top + 5), (x + 9, top + 5)], fill=EMBER)
        else:
            draw = cv.flat()
            draw.rectangle([x + 7, top + 4, x + 9, top + 6], fill=CAVITY)
            draw.point((x + 11, top + 8), fill=CAVITY)
            draw.point([(x + 7, top + 11), (x + 9, top + 11)], fill=CAVITY)
            draw.point((x + 8, top + 5), fill=EMBER)
        return
    draw = cv.part(depth=2, cast=0)
    if facing in DIAGONAL_VIEWS:
        draw.polygon([(x + 3, top + 5), (x - 5, top + 2), (x + 2, top + 9)], fill=GOBLIN_DARK)
        draw.polygon([(x + 10, top + 4), (x + 14, top), (x + 11, top + 7)], fill=GOBLIN_DARK)
    elif facing == SIDE:
        draw.polygon([(x + 2, top + 4), (x - 4, top + 1), (x + 3, top + 8)], fill=GOBLIN_DARK)
    else:
        draw.polygon([(x + 1, top + 4), (x - 5, top + 1), (x + 1, top + 8)], fill=GOBLIN_DARK)
        draw.polygon([(x + 11, top + 4), (x + 17, top + 1), (x + 11, top + 8)], fill=GOBLIN_DARK)
    draw = cv.part(depth=5, cast=2)
    draw.ellipse([x, top, x + 12, top + 10], fill=GOBLIN)
    if facing == DOWN_RIGHT:
        draw = cv.paint()
        draw.line([(x + 4, top + 2), (x + 7, top + 3)], fill=GOBLIN_DARK)
        draw.line([(x + 9, top + 6), (x + 11, top + 7)], fill=GOBLIN_LIGHT)
        draw = cv.flat()
        draw.rectangle([x + 5, top + 4, x + 7, top + 5], fill=YELLOW)
        draw.rectangle([x + 10, top + 4, x + 11, top + 5], fill=YELLOW)
        draw.point([(x + 7, top + 5), (x + 11, top + 5)], fill=INK)
        draw.line([(x + 6, top + 8), (x + 10, top + 8)], fill=INK)
        draw.point((x + 7, top + 9), fill=BONE_LIGHT)
    elif facing == DOWN:
        draw = cv.paint()
        draw.line([(x + 2, top + 3), (x + 4, top + 3)], fill=GOBLIN_DARK)
        draw.line([(x + 8, top + 3), (x + 10, top + 3)], fill=GOBLIN_DARK)
        draw.point((x + 6, top + 6), fill=GOBLIN_LIGHT)
        draw = cv.flat()
        draw.rectangle([x + 2, top + 4, x + 4, top + 5], fill=YELLOW)
        draw.rectangle([x + 8, top + 4, x + 10, top + 5], fill=YELLOW)
        draw.point([(x + 3, top + 5), (x + 9, top + 5)], fill=INK)
        draw.line([(x + 4, top + 8), (x + 8, top + 8)], fill=INK)
        draw.point([(x + 4, top + 9), (x + 8, top + 9)], fill=BONE_LIGHT)
    elif facing == SIDE:
        draw = cv.part(depth=1.5, cast=0)
        draw.polygon([(x + 12, top + 5), (x + 15, top + 7), (x + 12, top + 8)], fill=GOBLIN_DARK)
        draw = cv.paint()
        draw.line([(x + 8, top + 3), (x + 10, top + 3)], fill=GOBLIN_DARK)
        draw = cv.flat()
        draw.rectangle([x + 8, top + 4, x + 10, top + 5], fill=YELLOW)
        draw.point((x + 10, top + 5), fill=INK)
        draw.line([(x + 8, top + 8), (x + 11, top + 8)], fill=INK)
        draw.point((x + 9, top + 9), fill=BONE_LIGHT)
    else:
        draw = cv.paint()
        draw.line([(x + 4, top + 3), (x + 8, top + 3)], fill=GOBLIN_DARK)
        draw.point([(x + 5, top + 6), (x + 7, top + 7)], fill=GOBLIN_DARK)


def torso(cv, kind, facing, box):
    """The body of a monster: ribs under rags, or a patched hide."""
    left, top, right, bottom = box
    draw = cv.part(depth=3, cast=1)
    if kind == SKELETON:
        draw.rectangle(box, fill=RUST_DARK)
        draw = cv.paint()
        middle = (left + right) // 2 + torso_offset(facing)
        if facing != SIDE:
            draw.line([(middle, top), (middle, bottom)], fill=BONE)
            for y in range(top + 1, bottom - 2, 3):
                draw.line([(left + 1, y), (right - 1, y)], fill=BONE)
        else:
            for y in range(top + 1, bottom - 2, 3):
                draw.line([(left + 1, y), (right, y)], fill=BONE)
        draw.rectangle([left, bottom - 3, right, bottom], fill=RUST)
        draw.point([(left + 1, bottom), (right - 2, bottom), (left + 4, bottom - 1)], fill=RUST_DARK)
        draw.rectangle([left, top, left, top + 2], fill=RUST)
        draw.rectangle([right, top, right, top + 2], fill=RUST)
    else:
        draw.rectangle(box, fill=GOBLIN)
        draw = cv.paint()
        draw.polygon([(left, top + 3), (right, top), (right, bottom), (left, bottom)], fill=HIDE)
        draw.rectangle([left, bottom - 1, right, bottom], fill=HIDE_DARK)
        draw.point([(left + 3, top + 5), (right - 2, top + 4), (left + 5, top + 8)], fill=HIDE_DARK)
        draw.point([(left + 2, top + 7), (right - 3, top + 7)], fill=LEATHER_LIGHT)


def limb_colors(kind):
    """The colors of the arms, the hands, the legs and the feet of a figure."""
    if kind == SOLDIER:
        return CLOTH_DARK, SKIN, LEATHER_DARK, BOOT
    if kind == SKELETON:
        return BONE_DARK, BONE, BONE_DARK, BONE
    return GOBLIN_DARK, GOBLIN, GOBLIN_DARK, HIDE_DARK


def shield(cv, style, facing, x, y):
    """The shield of the soldier, on its arm: boards with an iron rim, or iron with a crimson boss."""
    iron = style == "iron_shield"
    base, dark, rim = (STEEL, STEEL_DARK, STEEL_LIGHT) if iron else (WOOD, WOOD_DARK, STEEL)
    if facing == SIDE:
        draw = cv.part(depth=1.5, cast=0)
        draw.rectangle([x - 1, y - 4, x + 1, y + 5], fill=dark)
        draw = cv.paint()
        draw.line([(x + 1, y - 4), (x + 1, y + 5)], fill=rim)
        return
    width = 3 if facing in DIAGONAL_VIEWS else 4
    draw = cv.part(depth=3, cast=1)
    draw.rounded_rectangle([x - width, y - 5, x + width, y + 5], radius=3, fill=base if facing in FRONT else dark)
    draw = cv.paint()
    if facing in FRONT and not iron:
        draw.line([(x - 1, y - 4), (x - 1, y + 4)], fill=WOOD_DARK)
        draw.line([(x + 2, y - 4), (x + 2, y + 4)], fill=WOOD_DARK)
    draw.rounded_rectangle([x - width, y - 5, x + width, y + 5], radius=3, outline=rim)
    if facing in FRONT:
        draw = cv.part(depth=1.5, cast=1)
        draw.rectangle([x - 1, y - 1, x + 1, y + 1], fill=CRIMSON if iron else GOLD_DARK)
    else:
        draw.line([(x - 2, y), (x + 2, y)], fill=LEATHER_DARK)


# The parts of the soldier, each drawn on its own sheet: the game lays them over one another by what is worn.
BODY, ARMOR, HEAD, SHIELD, WEAPON = "body", "armor", "head", "shield", "weapon"


def flash(image):
    """A figure struck: one pixel in three of its body turns white, its outline kept."""
    pixels = image.load()
    for y in range(image.height):
        for x in range(image.width):
            if pixels[x, y][3] == 255 and pixels[x, y] != OUTLINE and (x + y) % 3 == 0:
                pixels[x, y] = WHITE


def lean_offset(facing, lean):
    """Project the lunge or recoil along the facing in image coordinates."""
    if facing in DIAGONAL_VIEWS:
        lean = round(lean / math.sqrt(2))
    dx = lean if facing == SIDE or facing in DIAGONAL_VIEWS else 0
    dy = lean if facing in FRONT else -lean if facing in BACK else 0
    return dx, dy


def foreground_arms(facing, west):
    """Arm indices in front of the torso, matching the soldier layers in Puppet."""
    if facing == DOWN:
        return (0, 1)
    if facing == UP:
        return ()
    return (1,) if west else (0,)


def arms_pose(facing, west, cx, top, pose, frame, large=False):
    """Shoulder and grip pairs in image coordinates, weapon first. The east side shows
    the right arm, the west side the left. Both arms recede when facing north."""
    step = (1, 0, -1, 0)[frame] if pose == "walk" else 0
    forward = 1 if facing in FRONT else -1
    spread = 0 if facing == SIDE else forward * (-1 if west else 1)
    diagonal = facing in DIAGONAL_VIEWS
    shoulder = 11 if large else 5
    width = 15 if large else 8
    if diagonal:
        width = 10 if large else 6
        shoulder -= 2 if large else 1
    shoulder_y = top + (16 if large else 13)
    waist = top + (27 if large else 17)
    depth = 0 if facing in (UP, DOWN) else (-1 if west else 1)
    swing = step * (3 if large else 2)
    lead = 0 if facing in (UP, DOWN) else (5 if large else 3)
    lift = 0
    reach = 0
    if pose == "attack":
        lift = (-7, -2, 0)[frame] if facing in FRONT else (-4, -6, -7)[frame]
        if large:
            lift += (-3, -3, -4)[frame]
        if facing == SIDE:
            lift = (-6, -1, 2)[frame]
            reach = (0, 3, 1)[frame]
        elif diagonal:
            reach = (0, 6, 4)[frame] if spread > 0 else (0, -2, -1)[frame]
    # The walking hands travel in opposite directions, along the direction of travel.
    travel = swing if lead else 0
    rise = forward * swing if facing != SIDE else 0
    hand = (cx - spread * width + lead + reach + travel, waist + depth * 2 + lift + rise)
    other = (cx + spread * width + lead - travel, waist - depth * 2 - rise)
    if facing != SIDE and spread < 0:
        hand = (min(cx + (12 if large else 7), hand[0]), hand[1])
    if facing == SIDE:
        other = (cx + (7 if west else 6), waist - depth - rise)
    elif facing in BACK:
        other = (cx + spread * width, waist - 3 - depth - rise)
        if west:
            hand = (cx + 3 + travel, waist - 2 + lift + rise)
    return (((cx - spread * shoulder, shoulder_y + depth), hand),
            ((cx + spread * shoulder, shoulder_y - depth), other))


def figure(kind, facing, pose, frame, part=None, style=None, flat=False):
    """One frame of a figure standing on the bottom middle of its cell, in one of eight views: each limb, the
    body and the head are volumes lit from the top left, the far limbs a shade darker. A monster is drawn whole; of
    the soldier, only the asked part is drawn, in the given style (the item worn). flat: the figure alone in its
    flat colors, outlined, to be turned and lit afterwards."""
    west = facing in WEST_VIEWS
    facing = WEST_VIEWS.get(facing, facing)
    cell = lit(CELL)
    nowhere = Nowhere()

    def on(*parts):
        return cell if part is None or part in parts else nowhere

    height = HEIGHTS[kind]
    arm, hand_color, leg, foot = limb_colors(kind)
    bob = 1 if (pose == "idle" and frame == 1) or (pose == "walk" and frame % 2 == 1) else 0
    lean = {"attack": (-1, 2, 1)[frame] if pose == "attack" else 0, "hurt": -2}.get(pose, 0)
    diagonal = facing in DIAGONAL_VIEWS
    dx, dy = lean_offset(facing, lean)
    cx = CENTER + dx
    top = FEET - height + bob + dy
    hips = FEET - 9 + min(0, dy)
    lift_left = 3 if pose == "walk" and frame == 0 else 0
    lift_right = 3 if pose == "walk" and frame == 2 else 0
    recoil = 12 if facing != DOWN else 6
    angle = (36 if west and facing == UP_RIGHT else REST[facing]) + (recoil if pose == "hurt" else 0)
    length = 13 if kind != GOBLIN_KIND else 11
    if pose == "attack":
        angle = AIM[facing] if style in ("short_bow", "crossbow") else SWING[facing][frame]
        length += 2 if frame == 1 else 0

    def trunk(box):
        if kind == SOLDIER:
            tunic(on(BODY), facing, box)
            if part == ARMOR:
                armor(cell, style, facing, box)
        else:
            torso(cell, kind, facing, box)

    def skull(x):
        if kind == SOLDIER:
            bare_head(on(BODY), facing, x, top)
            if part == HEAD:
                helm(cell, facing, x, top)
        else:
            head(cell, kind, facing, x, top)

    def limb(left, right, lift, reach, far):
        draw = on(BODY).part(depth=2, cast=0, shift=-1 if far else 0)
        draw.rectangle([left, hips, right, FEET - 1 - lift], fill=leg)
        draw.rectangle([left, FEET - 2 - lift, right + reach, FEET - 1 - lift], fill=foot)

    def fist(target, at):
        draw = target.part(depth=1.5, cast=0)
        draw.rectangle([at[0] - 1, at[1] - 1, at[0] + 1, at[1] + 1], fill=hand_color)

    sides = arms_pose(facing, west, cx, top, pose, frame)

    def draw_arm(index):
        start, hand = sides[index]
        # The hand and its weapon share a layer so armor cannot hide the grip.
        target = on(WEAPON if index == 0 else BODY)
        draw = target.part(depth=1.5, cast=1)
        draw.line([start, hand], fill=arm, width=3)
        if part == ARMOR:
            elbow = ((start[0] + hand[0]) // 2, (start[1] + hand[1]) // 2)
            cell.part(depth=1.5, cast=0).line([start, elbow], fill=sleeve(style), width=3)
        if index == 0:
            if kind == SOLDIER:
                held(target, style if part == WEAPON else "fist", hand, angle, pose == "attack" and frame == 0)
            else:
                weapon(cell, kind, hand, angle, length)
        fist(target, hand)
        if index == 1 and part == SHIELD:
            shield(cell, style, facing, hand[0], hand[1] - 1)

    if facing == SIDE:
        stride = {0: 4, 2: -4}.get(frame, 0) if pose == "walk" else 0
        limb(cx - 2 - stride, cx + 1 - stride, 2 if stride > 0 else 0, 1, True)
        limb(cx - 2 + stride, cx + 1 + stride, 2 if stride < 0 else 0, 1, False)
        inset = 2
    else:
        stride = {0: 2, 2: -2}.get(frame, 0) if diagonal and pose == "walk" else 0
        if facing in BACK:
            stride = -stride
        limb(cx - 5 - stride, cx - 2 - stride, lift_left + int(facing == UP_RIGHT), int(diagonal), False)
        limb(cx + 1 + stride, cx + 4 + stride, lift_right + int(facing == DOWN_RIGHT), int(diagonal), True)
        inset = int(diagonal)
    near = foreground_arms(facing, west)
    for index in (0, 1):
        if index not in near:
            draw_arm(index)
    trunk((cx - 6 + inset, top + 11, cx + 5 - inset, hips))
    skull(cx - 6 + int(diagonal))
    for index in near:
        draw_arm(index)
    cell.outline(OUTLINE)
    if flat:
        return cell.base.copy()
    body = cell.image()
    if pose == "hurt" and part is None:
        flash(body)
    image = canvas(CELL)
    if part in (None, BODY):
        draw = ImageDraw.Draw(image)
        draw.ellipse([CENTER - 9, FEET - 4, CENTER + 9, FEET + 2], fill=SHADOW)
        draw.ellipse([CENTER - 6, FEET - 3, CENTER + 6, FEET + 1], fill=SHADOW[:3] + (124,))
    image.alpha_composite(body)
    return image


def lying(standing, angle, center, dead):
    """A standing figure in flat colors, turned to lie on its back and lit again as one body from the top left; a
    shade darker once dead."""
    turned = standing.rotate(angle, resample=Image.NEAREST, center=center)
    cell = lit(turned.width)
    cell.stamp(turned, "part", depth=3, cast=0)
    if dead:
        cell.shade(lambda x, y: True, -1)
    return cell.image()


def fallen(kind, frame, part=None, style=None):
    """One frame of a figure falling on its back: the standing figure turned by steps, then lying, then fading into
    the ground. The parts of the soldier turn the same way, so they stay over one another."""
    body = figure(kind, DOWN, "hurt" if frame == 0 else "idle", 0, part, style, True)
    standing = canvas(CELL)
    standing.paste(body.crop((0, 0, CELL, FEET - 4)), (0, 0))
    turned = lying(standing, (20, 55, 90, 90)[frame], (CENTER, FEET - 6), frame == 3)
    if frame == 0 and part is None:
        flash(turned)
    image = canvas(CELL)
    draw = ImageDraw.Draw(image)
    width = (10, 13, 16, 17)[frame]
    whole = part in (None, BODY)
    if whole:
        draw.ellipse([CENTER - width, FEET - 5, CENTER + width - 6, FEET + 2], fill=SHADOW)
    if frame == 3 and whole:
        blood = BLOOD if kind != SKELETON else BONE_DARK
        draw.ellipse([CENTER - 13, FEET - 6, CENTER + 6, FEET + 2], fill=blood[:3] + (150,))
        draw.ellipse([CENTER - 9, FEET - 4, CENTER + 1, FEET], fill=tone(blood, -1)[:3] + (170,))
        draw.point([(CENTER - 10, FEET - 4), (CENTER - 9, FEET - 5)], fill=tone(blood, 1)[:3] + (190,))
    image.alpha_composite(turned, (0, (0, 2, 4, 4)[frame]))
    return image


CHARACTER_COLUMNS = 10
POSES = (("idle", 2), ("walk", 4), ("attack", 3), ("hurt", 1))


def paste_pose(image, row, column, picture, name):
    """Leave a transparent border around each pose, including the longest swings."""
    bounds = picture.getbbox()
    if not bounds or min(bounds[:2]) == 0 or max(bounds[2:]) == picture.width:
        raise ValueError(f"{name} {FACINGS[row]} frame {column} empty or clipped: {bounds}")
    paste(image, row * CHARACTER_COLUMNS + column, picture, CHARACTER_COLUMNS)


def character(kind, part=None, style=None):
    """The sheet of a figure: one row per view with two idle frames, four walking, three attacking and one hurt.
    The last row holds the four frames of the fall."""
    image = sheet(CHARACTER_COLUMNS, len(FACINGS) + 1)
    for row, facing in enumerate(FACINGS):
        column = 0
        for pose, count in POSES:
            for frame in range(count):
                picture = figure(kind, facing, pose, frame, part, style)
                paste_pose(image, row, column, picture, style or kind)
                column += 1
    for frame in range(4):
        paste(image, len(FACINGS) * CHARACTER_COLUMNS + frame, fallen(kind, frame, part, style), CHARACTER_COLUMNS)
    return image


# What the soldier wears, by part: one sheet each, named after the item ("fist" is the bare hand).
WORN = ((WEAPON, ("fist", "rusty_sword", "iron_sword", "hatchet", "battle_axe", "great_axe", "short_bow",
                  "crossbow")),
        (SHIELD, ("wooden_shield", "iron_shield")), (ARMOR, ("leather_armor", "chain_mail")),
        (HEAD, ("iron_helm",)))


def hexa(color):
    """A color as #RRGGBB."""
    return "#%02X%02X%02X" % color[:3]


def character_sheet(kind, comment, templates=None, cell=CELL, pivot=(CENTER, FEET), attack=0.1):
    """The sheet definition of a figure: its animations by pose and facing, and its color templates."""
    animations = {}
    durations = {"idle": 0.45, "walk": 0.12, "attack": attack, "hurt": 0.2}
    for row, facing in enumerate(FACINGS):
        column = 0
        for pose, count in POSES:
            frames = [row * CHARACTER_COLUMNS + column + frame for frame in range(count)]
            animations[pose + "-" + facing] = {"frames": frames, "frameDuration": durations[pose],
                                               "loop": "loop" if pose in ("idle", "walk") else "once"}
            column += count
    fall = len(FACINGS) * CHARACTER_COLUMNS
    animations["die"] = {"frames": list(range(fall, fall + 4)), "frameDuration": 0.14, "loop": "once"}
    definition = {"format": "lionengine.sheet", "version": 1, "comment": comment,
                  "image": "images/" + kind + ".png", "cellWidth": cell, "cellHeight": cell,
                  "pivotX": pivot[0], "pivotY": pivot[1], "animations": animations}
    if templates:
        definition["templates"] = templates
    return definition


def templated(mapping):
    """The entries of a color template for a sheet lit by the light of the hollow: every shade of each mapped color
    goes to the same shade of its target."""
    entries = SHADING.template(GLOOM, {key[:3]: target[:3] for key, target in mapping.items()})
    return {hexa(source): hexa(target) for source, target in entries.items()}


SKELETON_TEMPLATES = {"knight": templated({RUST: KNIGHT, RUST_DARK: KNIGHT_DARK, BONE: KNIGHT_LIGHT,
                                           BONE_DARK: STEEL_DARK})}
GOBLIN_TEMPLATES = {"brute": templated({GOBLIN: BRUTE, GOBLIN_DARK: BRUTE_DARK, GOBLIN_LIGHT: BRUTE_LIGHT})}


# --- The troll --------------------------------------------------------------------------------------------------------

BIG = 64
BIG_FEET = 54
BIG_CENTER = 32
TROLL_KIND = "troll"


def club(cv, hand, angle, length):
    """The club of the troll: a trunk with a knotted head set with stones."""
    radians = math.radians(angle)
    dx, dy = math.cos(radians), -math.sin(radians)
    length = projected_length(hand, angle, length, BIG, 6)
    tip = (hand[0] + dx * length, hand[1] + dy * length)
    draw = cv.part(depth=2.5, cast=1)
    draw.line([(hand[0] - dx * 3, hand[1] - dy * 3), tip], fill=BARK, width=5)
    draw = cv.paint()
    draw.line([hand, tip], fill=BARK_DARK, width=1)
    knob = (hand[0] + dx * (length - 3), hand[1] + dy * (length - 3))
    draw = cv.part(depth=4, cast=1)
    draw.ellipse([knob[0] - 5, knob[1] - 5, knob[0] + 5, knob[1] + 5], fill=BARK)
    draw = cv.paint()
    draw.ellipse([knob[0] - 3, knob[1] - 4, knob[0] + 2, knob[1] + 1], fill=WOOD)
    draw = cv.flat()
    for x, y in ((knob[0] - 4, knob[1]), (knob[0] + 3, knob[1] - 3), (knob[0] + 1, knob[1] + 4)):
        draw.point((x, y), fill=STONE_LIGHT)
        draw.point((x + 1, y + 1), fill=STONE_DARK)


def troll(facing, pose, frame, flat=False):
    """One frame of the troll, in a cell of 64 by 64: a hunched giant with long arms, tusks and a club, its bulk lit
    from the top left. flat: the troll alone in its flat colors, outlined, to be turned and lit afterwards."""
    west = facing in WEST_VIEWS
    facing = WEST_VIEWS.get(facing, facing)
    cell = lit(BIG)
    bob = 1 if (pose == "idle" and frame == 1) or (pose == "walk" and frame % 2 == 1) else 0
    lean = {"attack": (-2, 3, 1)[frame] if pose == "attack" else 0, "hurt": -3}.get(pose, 0)
    diagonal = facing in DIAGONAL_VIEWS
    dx, dy = lean_offset(facing, lean)
    cx = BIG_CENTER + dx
    top = BIG_FEET - 42 + bob + dy
    hips = BIG_FEET - 12 + min(0, dy)
    lift_left = 4 if pose == "walk" and frame == 0 else 0
    lift_right = 4 if pose == "walk" and frame == 2 else 0
    recoil = 12 if facing != DOWN else 6
    angle = (36 if west and facing == UP_RIGHT else REST[facing]) + (recoil if pose == "hurt" else 0)
    length = 19
    if pose == "attack":
        angle = SWING[facing][frame]
        length += 3 if frame == 1 else 0
    foot = shade(TROLL_DARK, 0.8)

    def limb(left, right, lift, back, reach, far):
        draw = cell.part(depth=3, cast=0, shift=-1 if far else 0)
        draw.rectangle([left, hips, right, BIG_FEET - 1 - lift], fill=TROLL_DARK)
        draw.rectangle([left - back, BIG_FEET - 3 - lift, right + reach, BIG_FEET - 1 - lift], fill=foot)
        draw = cell.flat()
        draw.point([(right + reach, BIG_FEET - 1 - lift), (right + reach - 2, BIG_FEET - 1 - lift)], fill=BONE_DARK)

    def cloth(left, right):
        draw = cell.part(depth=2, cast=1)
        draw.rectangle([left, hips - 1, right, hips + 4], fill=HIDE)
        draw = cell.paint()
        draw.line([(left, hips + 4), (right, hips + 4)], fill=HIDE_DARK)
        draw.point([(left + 3, hips + 1), (right - 4, hips + 2), (left + 8, hips + 3)], fill=HIDE_DARK)
        draw.point((left + 6, hips), fill=LEATHER_LIGHT)

    def paw(at):
        draw = cell.part(depth=3, cast=0)
        draw.ellipse([at[0] - 3, at[1] - 3, at[0] + 3, at[1] + 3], fill=TROLL)

    sides = arms_pose(facing, west, cx, top, pose, frame, large=True)

    def draw_arm(index):
        start, hand = sides[index]
        if index == 0:
            club(cell, hand, angle, length)
        draw = cell.part(depth=3, cast=1)
        draw.line([start, hand], fill=TROLL_DARK, width=6)
        paw(hand)

    near = foreground_arms(facing, west)
    for index in (0, 1):
        if index not in near:
            draw_arm(index)
    if facing == SIDE:
        stride = {0: 5, 2: -5}.get(frame, 0) if pose == "walk" else 0
        limb(cx - 4 - stride, cx + 2 - stride, 3 if stride > 0 else 0, 0, 3, True)
        limb(cx - 4 + stride, cx + 2 + stride, 3 if stride < 0 else 0, 0, 3, False)
        draw = cell.part(depth=7, cast=1)
        draw.ellipse([cx - 11, top + 10, cx + 8, hips + 4], fill=TROLL)
        draw = cell.paint()
        draw.ellipse([cx - 2, top + 18, cx + 8, hips + 1], fill=TROLL_LIGHT)
        draw.point([(cx - 7, top + 16), (cx - 8, top + 22), (cx - 5, top + 27), (cx - 6, top + 19)], fill=TROLL_DARK)
        cloth(cx - 8, cx + 6)
        draw = cell.part(depth=2, cast=0)
        draw.polygon([(cx - 2, top + 5), (cx - 7, top + 2), (cx - 1, top + 9)], fill=TROLL_DARK)
        draw = cell.part(depth=6, cast=2)
        draw.ellipse([cx - 3, top + 1, cx + 11, top + 14], fill=TROLL)
        draw = cell.paint()
        draw.line([(cx + 4, top + 5), (cx + 10, top + 6)], fill=TROLL_DARK, width=2)
        draw.point([(cx, top + 4), (cx + 1, top + 9)], fill=TROLL_DARK)
        draw = cell.flat()
        draw.rectangle([cx + 7, top + 7, cx + 8, top + 8], fill=YELLOW)
        draw.point((cx + 8, top + 8), fill=INK)
        draw.line([(cx + 5, top + 11), (cx + 10, top + 11)], fill=INK)
        draw.rectangle([cx + 8, top + 9, cx + 9, top + 11], fill=BONE_LIGHT)
        draw.point((cx + 9, top + 11), fill=BONE_DARK)
    else:
        mirror = 1 if facing in FRONT else -1
        swing = {0: 3, 2: -3}.get(frame, 0) if pose == "walk" else 0
        stride = swing * mirror if diagonal else 0
        limb(cx - 9 - stride, cx - 3 - stride, lift_left + 2 * (facing == UP_RIGHT), 1, int(diagonal), False)
        limb(cx + 2 + stride, cx + 8 + stride, lift_right + 2 * (facing == DOWN_RIGHT), 0, 1 + int(diagonal), True)
        draw = cell.part(depth=8, cast=1)
        draw.ellipse([cx - 13, top + 9, cx + 12, hips + 4], fill=TROLL)
        draw = cell.paint()
        # The belly turns toward the viewer on the way down, the spine away on the way up.
        mid = cx + 2 * torso_offset(facing)
        if facing in FRONT:
            draw.ellipse([mid - 7, top + 18, mid + 6, hips + 2], fill=TROLL_LIGHT)
            draw.point((mid, hips - 3), fill=TROLL_DARK)
            draw.line([(mid - 6, top + 16), (mid - 2, top + 17)], fill=TROLL_DARK)
            draw.line([(mid + 1, top + 17), (mid + 5, top + 16)], fill=TROLL_DARK)
        else:
            draw.line([(mid, top + 14), (mid, hips - 2)], fill=TROLL_DARK)
            draw.point([(mid - 6, top + 19), (mid + 5, top + 22), (mid - 4, top + 25), (mid + 7, top + 17)],
                       fill=TROLL_DARK)
        cloth(cx - 10, cx + 9)
        mid = cx + (3 if diagonal else 0)
        draw = cell.part(depth=2, cast=0)
        draw.polygon([(mid - 6, top + 5), (mid - 12, top + 2), (mid - 6, top + 9)], fill=TROLL_DARK)
        draw.polygon([(mid + 5, top + 5), (mid + 11, top + 2), (mid + 5, top + 9)], fill=TROLL_DARK)
        draw = cell.part(depth=6, cast=2)
        draw.ellipse([mid - 7, top, mid + 6, top + 13], fill=TROLL)
        if facing in FRONT:
            if diagonal:
                mid += 2
            draw = cell.paint()
            draw.line([(mid - 5, top + 5), (mid + 4, top + 5)], fill=TROLL_DARK, width=2)
            draw.point([(mid - 1, top + 9), (mid, top + 9)], fill=TROLL_DARK)
            draw = cell.flat()
            draw.rectangle([mid - 5, top + 7, mid - 3, top + 8], fill=YELLOW)
            draw.rectangle([mid + 2, top + 7, mid + 4, top + 8], fill=YELLOW)
            draw.point([(mid - 4, top + 8), (mid + 3, top + 8)], fill=INK)
            draw.line([(mid - 4, top + 11), (mid + 3, top + 11)], fill=INK)
            draw.rectangle([mid - 5, top + 9, mid - 4, top + 11], fill=BONE_LIGHT)
            draw.rectangle([mid + 3, top + 9, mid + 4, top + 11], fill=BONE_LIGHT)
            draw.point([(mid - 4, top + 11), (mid + 4, top + 11)], fill=BONE_DARK)
        else:
            draw = cell.paint()
            draw.line([(mid - 2, top + 4), (mid + 1, top + 4)], fill=TROLL_DARK)
            draw.point([(mid - 4, top + 8), (mid + 3, top + 7)], fill=TROLL_DARK)
    for index in near:
        draw_arm(index)
    cell.outline(OUTLINE)
    if flat:
        return cell.base.copy()
    body = cell.image()
    if pose == "hurt":
        flash(body)
    image = canvas(BIG)
    draw = ImageDraw.Draw(image)
    draw.ellipse([BIG_CENTER - 15, BIG_FEET - 6, BIG_CENTER + 15, BIG_FEET + 4], fill=SHADOW)
    draw.ellipse([BIG_CENTER - 11, BIG_FEET - 4, BIG_CENTER + 11, BIG_FEET + 2], fill=SHADOW[:3] + (124,))
    image.alpha_composite(body)
    return image


def troll_fallen(frame):
    """One frame of the troll falling on its back, as the smaller figures do."""
    body = troll(DOWN, "hurt" if frame == 0 else "idle", 0, True)
    standing = canvas(BIG)
    standing.paste(body.crop((0, 0, BIG, BIG_FEET - 6)), (0, 0))
    turned = lying(standing, (20, 55, 90, 90)[frame], (BIG_CENTER, BIG_FEET - 9), frame == 3)
    if frame == 0:
        flash(turned)
    image = canvas(BIG)
    draw = ImageDraw.Draw(image)
    width = (15, 19, 23, 24)[frame]
    draw.ellipse([BIG_CENTER - width, BIG_FEET - 7, BIG_CENTER + width - 8, BIG_FEET + 4], fill=SHADOW)
    if frame == 3:
        draw.ellipse([BIG_CENTER - 19, BIG_FEET - 8, BIG_CENTER + 8, BIG_FEET + 4], fill=BLOOD[:3] + (150,))
        draw.ellipse([BIG_CENTER - 14, BIG_FEET - 5, BIG_CENTER + 2, BIG_FEET + 1], fill=tone(BLOOD, -1)[:3] + (170,))
        draw.point([(BIG_CENTER - 15, BIG_FEET - 5), (BIG_CENTER - 14, BIG_FEET - 6)],
                   fill=tone(BLOOD, 1)[:3] + (190,))
    image.alpha_composite(turned, (0, (0, 3, 6, 6)[frame]))
    return image


def troll_image():
    """The sheet of the troll: laid out as the other figures, in cells of 64 by 64."""
    image = sheet(CHARACTER_COLUMNS, len(FACINGS) + 1, BIG)
    for row, facing in enumerate(FACINGS):
        column = 0
        for pose, count in POSES:
            for frame in range(count):
                paste_pose(image, row, column, troll(facing, pose, frame), TROLL_KIND)
                column += 1
    for frame in range(4):
        paste(image, len(FACINGS) * CHARACTER_COLUMNS + frame, troll_fallen(frame), CHARACTER_COLUMNS)
    return image


# --- Props: trees, barrels, fires, shadows and the shimmer of the water -----------------------------------------------

TREE_WIDTH, TREE_HEIGHT, TREE_FOOT = 64, 96, 88
FIRE_WIDTH, FIRE_HEIGHT, FIRE_FOOT = 32, 48, 42
SHADOW_WIDTH, SHADOW_HEIGHT = 64, 32


def tree(variant, dead):
    """A tree standing on the bottom middle of its cell of 64 by 96: its trunk and roots, then clumps of leaves that
    drop their shadow on one another and on the trunk, or bare branches. The game draws it among the walkers by its
    foot, so one walks behind its top and in front of its trunk."""
    cell = lit(TREE_WIDTH, TREE_HEIGHT)
    cx = TREE_WIDTH // 2
    lean = (-2, 2)[variant]
    draw = cell.part(depth=2, cast=0)
    draw.polygon([(cx - 4, TREE_FOOT - 5), (cx - 10, TREE_FOOT + 3), (cx - 3, TREE_FOOT + 1)], fill=BARK)
    draw.polygon([(cx + 4, TREE_FOOT - 5), (cx + 10, TREE_FOOT + 3), (cx + 3, TREE_FOOT + 1)], fill=BARK)
    draw = cell.part(depth=4, cast=0)
    draw.polygon([(cx - 4, TREE_FOOT), (cx - 3 + lean, 40), (cx + 3 + lean, 40), (cx + 4, TREE_FOOT)], fill=BARK)
    draw = cell.paint()
    for x, top, bottom in ((cx - 2, 46, 60), (cx + 1, 52, 72), (cx - 1, 66, 84), (cx + 2, 76, 86), (cx, 42, 50)):
        draw.line([(x, top), (x, bottom)], fill=BARK_DARK)
    draw.point([(cx, 58), (cx - 1, 70), (cx + 1, 79)], fill=BARK_DARK)
    draw.point([(cx + 1, 62), (cx - 2, 75), (cx + 2, 48)], fill=WOOD)
    draw.point([(cx - 4, TREE_FOOT - 2), (cx - 5, TREE_FOOT - 1), (cx - 3, TREE_FOOT - 4), (cx + 5, TREE_FOOT)],
               fill=LEAF)
    if dead:
        crown = (cx + lean * 2, 12)
        draw = cell.part(depth=2, cast=0)
        draw.line([(cx + lean, 42), (TREE_WIDTH - crown[0], crown[1]) if variant else crown], fill=BARK, width=4)
        limbs = (((cx, 50), (cx - 16, 34)), ((cx + lean, 44), (cx + 17, 28)), ((cx + lean, 34), (cx - 13, 18)),
                 ((cx + lean * 2, 26), (cx + 13, 10)), ((cx - 16, 34), (cx - 24, 32)), ((cx + 17, 28), (cx + 24, 30)),
                 ((cx - 13, 18), (cx - 18, 9)), ((cx + 13, 10), (cx + 20, 6)), (crown, (cx + lean * 2 - 5, 3)),
                 ((cx - 9, 41), (cx - 12, 30)), ((cx + 10, 35), (cx + 15, 22)))
        if variant:
            limbs = tuple(((TREE_WIDTH - a, b), (TREE_WIDTH - c, d)) for (a, b), (c, d) in limbs)
        for start, end in limbs[:4]:
            draw = cell.part(depth=1.5, cast=1)
            draw.line([start, end], fill=BARK, width=2)
        draw = cell.flat()
        for index, (start, end) in enumerate(limbs[4:]):
            draw.line([start, end], fill=BARK if index % 2 else BARK_DARK, width=1)
    else:
        blobs = ((-15, 42, 15), (15, 41, 15), (0, 47, 15), (lean, 29, 21), (-11, 23, 14), (11, 24, 14))
        draw = cell.part(depth=7, cast=3)
        for ox, oy, radius in blobs:
            draw.ellipse([cx + ox - radius, oy - radius, cx + ox + radius, oy + radius], fill=LEAF_DARK)
        for ox, oy, radius in blobs:
            draw = cell.part(depth=6, cast=2)
            draw.ellipse([cx + ox - radius + 2, oy - radius + 1, cx + ox + radius - 3, oy + radius - 5], fill=LEAF)
        draw = cell.paint()
        for ox, oy, radius in blobs[3:]:
            draw.ellipse([cx + ox - radius + 4, oy - radius + 3, cx + ox + 1, oy - 1], fill=LEAF_LIGHT)
            draw.ellipse([cx + ox - radius + 7, oy - radius + 6, cx + ox + 3, oy + 2], fill=LEAF)
        rng = random.Random(90 + variant)
        for _ in range(9):
            x, y = cx + rng.randrange(-22, 23), rng.randrange(14, 54)
            draw.point((x, y), fill=GRASS_DRY if rng.random() < 0.6 else RUST)
        cell.grain(9 + variant, 0.14, 2, 1, (0, 0, TREE_WIDTH, 62), [LEAF, LEAF_DARK, LEAF_LIGHT])
    cell.outline(OUTLINE)
    return cell.image()


def trees():
    """The trees: two in leaf, then two dead."""
    image = canvas(4 * TREE_WIDTH, TREE_HEIGHT)
    for index in range(4):
        image.alpha_composite(tree(index % 2, index >= 2), (index * TREE_WIDTH, 0))
    return image


def props():
    """The small props: the barrel, then what is left of it."""
    image = canvas(2 * TILE, TILE)
    image.alpha_composite(barrel(False), (0, 0))
    image.alpha_composite(barrel(True), (TILE, 0))
    return image


HOT = (255, 244, 204, 255)


def fire(frame):
    """One frame of a fire burning on charred beams, in a cell of 32 by 48: tongues from dark red to a white heart,
    their glow around them and on the ground, the beams lit from above, and sparks."""
    image = canvas(FIRE_WIDTH, FIRE_HEIGHT)
    draw = ImageDraw.Draw(image)
    draw.ellipse([0, FIRE_FOOT - 8, 31, FIRE_FOOT + 5], fill=FLAME[:3] + (34,))
    draw.ellipse([3, FIRE_FOOT - 6, 28, FIRE_FOOT + 4], fill=(20, 16, 16, 190))
    draw.ellipse([8, FIRE_FOOT - 4, 23, FIRE_FOOT + 2], fill=(52, 26, 20, 210))
    glow = canvas(FIRE_WIDTH, FIRE_HEIGHT)
    glow_draw = ImageDraw.Draw(glow)
    lick = (frame % 2) * 2
    glow_draw.ellipse([3, FIRE_FOOT - 30 - lick, 28, FIRE_FOOT + 1], fill=FLAME_DARK[:3] + (40,))
    glow_draw.ellipse([6, FIRE_FOOT - 24 - lick, 25, FIRE_FOOT], fill=FLAME[:3] + (56,))
    image.alpha_composite(glow)
    draw = ImageDraw.Draw(image)
    draw.line([(6, FIRE_FOOT + 1), (25, FIRE_FOOT - 3)], fill=BARK_DARK, width=3)
    draw.line([(6, FIRE_FOOT), (25, FIRE_FOOT - 4)], fill=EMBER)
    draw.line([(7, FIRE_FOOT - 3), (26, FIRE_FOOT + 1)], fill=CAVITY, width=3)
    draw.line([(7, FIRE_FOOT - 4), (26, FIRE_FOOT)], fill=FLAME_DARK)
    for color, scale in ((FLAME_DARK, 1.0), (FLAME, 0.7), (FLAME_LIGHT, 0.4), (HOT, 0.2)):
        for tongue in range(3):
            base = 10 + tongue * 6 + (frame + tongue) % 2
            height = (20, 30, 24, 16)[(tongue + frame) % 4] * scale
            half = 5 * scale + 1
            tip = base + ((frame + tongue * 2) % 3 - 1) * 2
            draw.polygon([(base - half, FIRE_FOOT - 1), (tip, FIRE_FOOT - 1 - height), (base + half, FIRE_FOOT - 1)],
                         fill=color)
        draw.ellipse([8 + (1 - scale) * 7, FIRE_FOOT - 1 - 9 * scale, 24 - (1 - scale) * 7, FIRE_FOOT + 1], fill=color)
    for index in range(5):
        x = 8 + (index * 7 + frame * 3) % 17
        y = FIRE_FOOT - 28 - (index * 5 + frame * 4) % 13
        draw.point((x, y), fill=FLAME_LIGHT if (index + frame) % 2 else FLAME)
        if index % 2:
            draw.point((x, y + 1), fill=FLAME_DARK[:3] + (150,))
    return image


def fires():
    """The four frames of a fire."""
    image = canvas(4 * FIRE_WIDTH, FIRE_HEIGHT)
    for frame in range(4):
        image.alpha_composite(fire(frame), (frame * FIRE_WIDTH, 0))
    return image


def shadows():
    """The shadows laid on the ground under what stands on it: wide for a tree, then for a barrel, then small; soft
    at their rim, and thrown a little down and right, away from the light."""
    image = canvas(3 * SHADOW_WIDTH, SHADOW_HEIGHT)
    draw = ImageDraw.Draw(image)
    for index, (half_width, half_height) in enumerate(((27, 11), (14, 6), (8, 4))):
        cx, cy = index * SHADOW_WIDTH + SHADOW_WIDTH // 2 + (3, 2, 1)[index], SHADOW_HEIGHT // 2 + 1
        for inset, alpha in ((0, 30), (2, 58), (4, 88)):
            if half_height - inset // 2 > 0:
                draw.ellipse([cx - half_width + inset, cy - half_height + inset // 2, cx + half_width - inset,
                              cy + half_height - inset // 2], fill=(14, 12, 16, alpha))
    return image


def ripples():
    """The shimmer of the water, four frames of 32 by 32 drawn into the frames of each water tile: short glints that
    drift, each with a spark at its head and a dim wake under it."""
    image = canvas(4 * TILE, TILE)
    draw = ImageDraw.Draw(image)
    glints = ((9, 10, 5), (17, 15, 4), (11, 21, 6), (19, 24, 3))
    for frame in range(4):
        for index, (x, y, length) in enumerate(glints):
            shift = (frame + index) % 4
            if shift == 3:
                continue
            left = frame * TILE + x + shift
            alpha = (170, 120, 70)[shift]
            draw.line([(left, y), (left + length - shift, y)], fill=FOAM[:3] + (alpha,))
            draw.line([(left + 1, y + 1), (left + length - shift, y + 1)], fill=WATER_LIGHT[:3] + (alpha * 2 // 3,))
            if shift == 0:
                draw.point((left, y), fill=(220, 236, 236, 210))
    return image


def looped(count, duration):
    """An animation that loops over the first cells of a sheet."""
    return {"frames": list(range(count)), "frameDuration": duration, "loop": "loop"}


def prop_sheets():
    """The sheet definitions of the props."""
    def definition(comment, image, width, height, pivot=None, animations=None):
        result = {"format": "lionengine.sheet", "version": 1, "comment": comment, "image": "images/" + image,
                  "cellWidth": width, "cellHeight": height}
        if pivot:
            result["pivotX"], result["pivotY"] = pivot
        if animations:
            result["animations"] = animations
        return result
    return {"trees.json": definition("Trees standing on their pivot: two in leaf, then two dead.", "trees.png",
                                     TREE_WIDTH, TREE_HEIGHT, (TREE_WIDTH // 2, TREE_FOOT)),
            "props.json": definition("The barrel, then what is left of it once broken.", "props.png", TILE, TILE,
                                     (TILE // 2, 26)),
            "fire.json": definition("A fire burning on charred beams.", "fire.png", FIRE_WIDTH, FIRE_HEIGHT,
                                    (FIRE_WIDTH // 2, FIRE_FOOT), {"burn": looped(4, 0.11)}),
            "shadows.json": definition("Shadows on the ground: wide, medium, small.", "shadows.png", SHADOW_WIDTH,
                                       SHADOW_HEIGHT, (SHADOW_WIDTH // 2, SHADOW_HEIGHT // 2))}


# --- Effects, items and display ---------------------------------------------------------------------------------------

EFFECT = 32


def slash(frame):
    """The trail of a swing toward the right: an arc opening, then fading, cold at its rim and white at its heart,
    with sparks at its head."""
    image = canvas(EFFECT)
    draw = ImageDraw.Draw(image)
    start, end = ((-70, -10), (-60, 50), (10, 70))[frame]
    alpha = (230, 255, 130)[frame]
    for width, color in ((6, (96, 120, 176, alpha // 3)), (5, (150, 160, 180, alpha // 2)),
                         (3, (226, 232, 240, alpha)), (1, (255, 255, 255, alpha))):
        draw.arc([-6, 2, 28, 30], start, end, fill=color, width=width)
    head = math.radians(end)
    x, y = 11 + 17 * math.cos(head), 16 + 14 * math.sin(head)
    for dx, dy in ((2, -2), (-1, 3), (3, 2)):
        draw.point((x + dx, y + dy), fill=(255, 250, 220, alpha))
    return image


def puff(frame, color):
    """The mark of a blow: shards flying apart, each lit on its upper left corner, around a flash."""
    image = canvas(EFFECT)
    draw = ImageDraw.Draw(image)
    radius = (4, 8, 11, 13)[frame]
    alpha = (255, 235, 180, 110)[frame]
    if frame == 0:
        draw.ellipse([10, 10, 22, 22], fill=color[:3] + (110,))
        draw.ellipse([12, 12, 20, 20], fill=(255, 255, 255, 230))
    for index in range(7):
        angle = math.tau * index / 7 + 0.4
        x, y = int(16 + radius * math.cos(angle)), int(16 + radius * math.sin(angle) + frame)
        size = 2 if frame < 2 else 1
        draw.rectangle([x - size, y - size, x + size - 1, y + size - 1], fill=color[:3] + (alpha,))
        draw.point((x - size, y - size), fill=tone(color, 2)[:3] + (alpha,))
        if size > 1:
            draw.point((x + size - 1, y + size - 1), fill=tone(color, -2)[:3] + (alpha,))
    return image


def glint(frame):
    """The glint of an item on the ground: a star growing and shrinking in a faint golden halo."""
    image = canvas(EFFECT)
    draw = ImageDraw.Draw(image)
    size = (2, 5, 7, 4)[frame]
    draw.ellipse([16 - size, 16 - size, 16 + size, 16 + size], fill=(255, 220, 130, 40))
    draw.line([(16 - size, 16), (16 + size, 16)], fill=(255, 250, 210, 255))
    draw.line([(16, 16 - size), (16, 16 + size)], fill=(255, 250, 210, 255))
    reach = size // 2
    for step in range(1, reach + 1):
        for dx, dy in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
            draw.point((16 + dx * step, 16 + dy * step), fill=(255, 236, 170, 200))
    draw.point([(16 - size, 16), (16 + size, 16), (16, 16 - size), (16, 16 + size)], fill=(255, 226, 150, 170))
    draw.point((16, 16), fill=WHITE)
    return image


def missile(bolt):
    """An arrow or a crossbow bolt flying to the right."""
    cell = lit(EFFECT)
    draw = cell.part(depth=1.5, cast=0)
    if bolt:
        draw.line([(10, 16), (21, 16)], fill=WOOD_DARK, width=2)
        draw.polygon([(21, 13), (26, 16), (21, 19)], fill=STEEL)
        draw = cell.flat()
        draw.line([(9, 14), (12, 16), (9, 18)], fill=LEATHER_LIGHT)
    else:
        draw.line([(6, 16), (23, 16)], fill=WOOD_LIGHT)
        draw.polygon([(23, 14), (27, 16), (23, 18)], fill=STEEL_LIGHT)
        draw = cell.flat()
        draw.line([(5, 14), (8, 16), (5, 18)], fill=BONE)
        draw.line([(7, 14), (10, 16), (7, 18)], fill=BONE_DARK)
    cell.outline(OUTLINE)
    return cell.image()


def leaf(frame):
    """A dead leaf turning in the wind: its half toward the light is paler, with its vein and its stalk."""
    image = canvas(EFFECT)
    draw = ImageDraw.Draw(image)
    color = (RUST, GRASS_DRY, RUST_DARK, GRASS_DRY)[frame]
    shape = (((11, 16), (16, 12), (21, 16), (16, 19)), ((12, 12), (18, 13), (20, 20), (14, 18)),
             ((16, 11), (19, 16), (16, 21), (13, 16)), ((12, 19), (14, 13), (20, 12), (18, 18)))[frame]
    draw.polygon(shape, fill=tone(color, -1))
    draw.polygon([shape[0], shape[1], shape[2]], fill=tone(color, 1))
    draw.line([shape[0], shape[2]], fill=tone(color, -2))
    draw.point(shape[1], fill=tone(color, 2))
    draw.point((shape[2][0] + 1, shape[2][1] + 1), fill=tone(color, -2))
    return image


def effects():
    """The effects sheet, 4 columns by 8 rows of 32 by 32: the swing trail, blood, bone shards, the glint, splinters,
    embers, the arrow and the bolt, and the leaf in the wind."""
    image = sheet(4, 8, EFFECT)
    for frame in range(3):
        paste(image, frame, slash(frame), 4)
    for frame in range(4):
        paste(image, 4 + frame, puff(frame, BLOOD), 4)
        paste(image, 8 + frame, puff(frame, BONE), 4)
        paste(image, 12 + frame, glint(frame), 4)
        paste(image, 16 + frame, puff(frame, WOOD_LIGHT), 4)
        paste(image, 20 + frame, puff(frame, FLAME), 4)
        paste(image, 28 + frame, leaf(frame), 4)
    paste(image, 24, missile(False), 4)
    paste(image, 25, missile(True), 4)
    return image


def effects_sheet():
    """The sheet definition of the effects."""
    def once(first, count, duration):
        return {"frames": [first + frame for frame in range(count)], "frameDuration": duration, "loop": "once"}
    def loop(first, count, duration):
        return {"frames": [first + frame for frame in range(count)], "frameDuration": duration, "loop": "loop"}
    return {"format": "lionengine.sheet", "version": 1,
            "comment": "Swing trail, blood, bone shards, item glint, splinters, embers, arrow, bolt and leaf, in "
                       "cells of 32 by 32 pixels.",
            "image": "images/effects.png", "cellWidth": EFFECT, "cellHeight": EFFECT,
            "animations": {"slash": once(0, 3, 0.06), "blood": once(4, 4, 0.07), "bones": once(8, 4, 0.07),
                           "glint": loop(12, 4, 0.14), "wood": once(16, 4, 0.07), "burn": once(20, 4, 0.07),
                           "arrow": loop(24, 1, 1.0), "bolt": loop(25, 1, 1.0), "leaf": loop(28, 4, 0.16)}}


def blade_icon(width, height, blade, edge, guard, length, broad=False):
    """A sword standing in its cells, the point up: a blade in two faces, its guard, its bound grip and its
    pommel."""
    cell = lit(width, height)
    cx = width // 2
    top = height - 14 - length
    half = 3 if broad else 2
    draw = cell.part(depth=half + 0.5, cast=0)
    draw.polygon([(cx, top), (cx + half, top + 5), (cx + half, height - 15), (cx - half, height - 15),
                  (cx - half, top + 5)], fill=blade)
    draw = cell.paint()
    draw.line([(cx, top + 2), (cx, height - 16)], fill=edge)
    if not broad:
        draw.point([(cx + half, top + 14), (cx - half, top + 27), (cx + 1, top + 20), (cx - 1, top + 33)], fill=edge)
    draw = cell.part(depth=1.5, cast=0)
    draw.rectangle([cx - 1, height - 13, cx + 1, height - 6], fill=LEATHER)
    draw = cell.paint()
    for y in (height - 12, height - 10, height - 8):
        draw.point([(cx - 1, y), (cx, y)], fill=LEATHER_DARK)
    draw = cell.part(depth=1.5, cast=1)
    draw.rectangle([cx - 7, height - 15, cx + 7, height - 13], fill=guard)
    draw = cell.part(depth=2.5, cast=0)
    draw.ellipse([cx - 2, height - 6, cx + 2, height - 2], fill=guard)
    cell.outline(OUTLINE)
    return cell.image()


def haft(cell, box, grip):
    """The wooden haft of a weapon and the leather bound around its grip."""
    draw = cell.part(depth=2, cast=0)
    draw.rectangle(box, fill=WOOD)
    draw = cell.paint()
    draw.line([(box[0] + 1, box[1] + 6), (box[0] + 1, box[3] - 8)], fill=WOOD_DARK)
    draw = cell.part(depth=1.5, cast=1)
    draw.rectangle(grip, fill=LEATHER)
    draw = cell.paint()
    for y in range(grip[1] + 1, grip[3], 2):
        draw.line([(grip[0], y), (grip[2], y)], fill=LEATHER_DARK)


def axe_icon(great=False):
    """An axe with two heads: 2 by 3 cells; the great axe is wider and ends in a spike."""
    cell = lit(2 * SLOT, 3 * SLOT)
    haft(cell, [22, 6, 25, 66], [21, 50, 26, 60])
    left, right = ([1, 2, 43, 44], [5, 2, 47, 44]) if great else ([4, 4, 40, 40], [8, 4, 44, 40])
    draw = cell.part(depth=5, cast=0)
    draw.pieslice(left, 110, 250, fill=STEEL)
    draw = cell.paint()
    draw.arc(left, 110, 250, fill=STEEL_LIGHT, width=2)
    draw = cell.part(depth=5, cast=0)
    draw.pieslice(right, -70, 70, fill=STEEL)
    draw = cell.paint()
    draw.arc(right, -70, 70, fill=STEEL_LIGHT, width=2)
    draw = cell.part(depth=2, cast=1)
    draw.rectangle([20, 14, 27, 30], fill=STEEL_DARK)
    draw = cell.flat()
    draw.point([(23, 18), (23, 26)], fill=STEEL_LIGHT)
    draw.point([(24, 19), (24, 27)], fill=CAVITY)
    if great:
        draw = cell.part(depth=1.5, cast=0)
        draw.polygon([(21, 6), (23, 0), (26, 6)], fill=STEEL_LIGHT)
        draw = cell.part(depth=1.5, cast=0)
        draw.rectangle([21, 62, 26, 66], fill=GOLD_DARK)
    cell.outline(OUTLINE)
    return cell.image()


def hatchet_icon():
    """The hatchet: 1 by 3 cells, one small head."""
    cell = lit(SLOT, 3 * SLOT)
    haft(cell, [9, 12, 11, 66], [8, 54, 12, 62])
    draw = cell.part(depth=4, cast=0)
    draw.polygon([(11, 10), (20, 7), (21, 26), (11, 22)], fill=STEEL)
    draw = cell.paint()
    draw.line([(20, 7), (21, 26)], fill=STEEL_LIGHT, width=2)
    draw = cell.part(depth=1.5, cast=1)
    draw.rectangle([7, 12, 12, 20], fill=STEEL_DARK)
    draw = cell.flat()
    draw.point((9, 16), fill=STEEL_LIGHT)
    cell.outline(OUTLINE)
    return cell.image()


def bow_icon():
    """The bow: 1 by 3 cells."""
    cell = lit(SLOT, 3 * SLOT)
    draw = cell.flat()
    draw.line([(6, 6), (6, 66)], fill=BONE_DARK)
    draw = cell.part(depth=1.5, cast=0)
    draw.arc([-10, 4, 18, 68], -78, 78, fill=WOOD, width=3)
    draw = cell.part(depth=1.5, cast=0)
    draw.rectangle([15, 31, 18, 41], fill=LEATHER)
    draw = cell.paint()
    for y in (33, 36, 39):
        draw.line([(15, y), (18, y)], fill=LEATHER_DARK)
    draw = cell.flat()
    draw.point([(6, 6), (6, 66)], fill=BONE)
    cell.outline(OUTLINE)
    return cell.image()


def crossbow_icon():
    """The crossbow: 2 by 2 cells."""
    cell = lit(2 * SLOT)
    draw = cell.flat()
    draw.line([(5, 16), (23, 26), (42, 16)], fill=BONE_DARK)
    draw = cell.part(depth=1.5, cast=1)
    draw.arc([4, 6, 43, 30], 190, 350, fill=STEEL_DARK, width=3)
    draw = cell.paint()
    draw.arc([4, 6, 43, 30], 190, 350, fill=STEEL, width=1)
    draw = cell.part(depth=2.5, cast=0)
    draw.rectangle([21, 6, 26, 42], fill=WOOD)
    draw = cell.paint()
    draw.line([(22, 26), (22, 33)], fill=WOOD_DARK)
    draw = cell.part(depth=1.5, cast=1)
    draw.rectangle([20, 34, 27, 43], fill=LEATHER)
    draw = cell.paint()
    for y in (36, 39, 42):
        draw.line([(20, y), (27, y)], fill=LEATHER_DARK)
    draw = cell.part(depth=1.5, cast=1)
    draw.rectangle([22, 9, 25, 24], fill=STEEL_LIGHT)
    draw.polygon([(22, 9), (24, 4), (25, 9)], fill=STEEL_LIGHT)
    draw = cell.part(depth=1.5, cast=0)
    draw.rectangle([22, 28, 25, 30], fill=GOLD_DARK)
    cell.outline(OUTLINE)
    return cell.image()


def quiver_icon(bolts):
    """A bundle of arrows, or of shorter and thicker bolts: one cell."""
    cell = lit(SLOT)
    for offset in (0, 4, 8):
        draw = cell.part(depth=1.5, cast=1)
        if bolts:
            draw.line([(5 + offset, 18), (13 + offset, 7)], fill=WOOD_DARK, width=2)
            draw.polygon([(12 + offset, 5), (16 + offset, 4), (15 + offset, 9)], fill=STEEL)
            draw = cell.flat()
            draw.line([(4 + offset, 17), (7 + offset, 20)], fill=LEATHER_LIGHT)
        else:
            draw.line([(3 + offset, 20), (14 + offset, 5)], fill=WOOD_LIGHT)
            draw.polygon([(13 + offset, 3), (17 + offset, 2), (16 + offset, 7)], fill=STEEL_LIGHT)
            draw = cell.flat()
            draw.line([(2 + offset, 18), (5 + offset, 21)], fill=BONE)
    draw = cell.part(depth=1.5, cast=1)
    draw.line([(6, 14), (18, 14)], fill=LEATHER, width=2)
    cell.outline(OUTLINE)
    return cell.image()


def shield_icon(iron):
    """A shield: 2 by 2 cells, boards bound in iron around a boss, or iron with a crimson device."""
    cell = lit(2 * SLOT)
    base, rim = (STEEL, STEEL_LIGHT) if iron else (WOOD, STEEL)
    shape = [(6, 6), (41, 6), (41, 26), (24, 43), (6, 26)]
    draw = cell.part(depth=7, cast=0)
    draw.polygon(shape, fill=base)
    draw = cell.paint()
    if not iron:
        for x in (15, 24, 32):
            draw.line([(x, 8), (x, 40 - abs(x - 24))], fill=WOOD_DARK)
        draw.point([(10, 14), (19, 22), (28, 12), (36, 20), (20, 33)], fill=WOOD_DARK)
    draw.line(shape + [(6, 6)], fill=rim, width=2)
    draw = cell.flat()
    draw.point([(8, 8), (39, 8), (8, 24), (39, 24), (24, 40)], fill=CAVITY)
    if iron:
        draw = cell.part(depth=3, cast=1)
        draw.polygon([(24, 12), (31, 20), (24, 34), (17, 20)], fill=CRIMSON)
        draw = cell.flat()
        draw.point([(24, 19), (24, 20), (23, 20), (25, 20), (24, 21)], fill=GOLD)
    else:
        draw = cell.part(depth=3, cast=1)
        draw.ellipse([20, 17, 28, 25], fill=STEEL_DARK)
        draw = cell.flat()
        draw.point((23, 20), fill=STEEL_LIGHT)
    cell.outline(OUTLINE)
    return cell.image()


def armor_icon(mail):
    """A body armor: 2 by 3 cells, studded leather with its lacing, or mail with a belt."""
    cell = lit(2 * SLOT, 3 * SLOT)
    base, dark, light = (STEEL, STEEL_DARK, STEEL_LIGHT) if mail else (LEATHER, LEATHER_DARK, LEATHER_LIGHT)
    draw = cell.part(depth=7, cast=0)
    draw.polygon([(12, 10), (19, 6), (29, 6), (36, 10), (44, 16), (40, 28), (36, 26), (36, 62), (12, 62), (12, 26),
                  (8, 28), (4, 16)], fill=base)
    draw.chord([18, 0, 30, 12], 0, 180, fill=CLEAR)
    cell.commit()
    solid = cell.base.load()
    draw = cell.paint()
    draw.line([(12, 26), (14, 20)], fill=dark)
    draw.line([(36, 26), (34, 20)], fill=dark)
    if mail:
        for y in range(8, 62, 2):
            for x in range(5 + (y // 2) % 2 * 2, 44, 4):
                if solid[x, y][3] != 0:
                    draw.point((x, y), fill=light)
                    if solid[x + 1, y + 1][3] != 0:
                        draw.point((x + 1, y + 1), fill=dark)
        draw.rectangle([12, 44, 36, 47], fill=LEATHER_DARK)
        draw = cell.part(depth=1.5, cast=1)
        draw.rectangle([22, 43, 26, 48], fill=GOLD_DARK)
    else:
        draw.rectangle([12, 44, 36, 47], fill=BARK_DARK)
        draw.line([(19, 8), (24, 14), (29, 8)], fill=dark)
        for y in (18, 26, 34):
            draw.point([(22, y), (26, y)], fill=LEATHER_LIGHT)
            draw.line([(22, y + 1), (26, y + 3)], fill=BARK_DARK)
        draw.point([(15, 30), (15, 40), (33, 30), (33, 40), (15, 54), (33, 54), (8, 18), (40, 18)], fill=light)
        draw.line([(13, 58), (35, 58)], fill=dark)
        draw = cell.part(depth=1.5, cast=1)
        draw.rectangle([22, 43, 26, 48], fill=STEEL)
    cell.outline(OUTLINE)
    return cell.image()


def helm_icon():
    """The iron helm: 2 by 2 cells, its dome, its brim and nasal, its cheek guards and its crimson crest."""
    cell = lit(2 * SLOT)
    draw = cell.part(depth=2, cast=0)
    draw.rectangle([8, 34, 14, 40], fill=STEEL_DARK)
    draw.rectangle([34, 34, 40, 40], fill=STEEL_DARK)
    draw = cell.part(depth=8, cast=0)
    draw.chord([8, 6, 40, 46], 180, 360, fill=STEEL)
    draw.rectangle([8, 26, 40, 34], fill=STEEL)
    draw = cell.paint()
    draw.line([(24, 8), (24, 23)], fill=STEEL_DARK)
    draw = cell.flat()
    draw.rectangle([12, 29, 20, 31], fill=CAVITY)
    draw.rectangle([28, 29, 36, 31], fill=CAVITY)
    draw = cell.part(depth=1.5, cast=1)
    draw.rectangle([6, 24, 42, 27], fill=STEEL_LIGHT)
    draw.rectangle([22, 24, 26, 40], fill=STEEL_LIGHT)
    draw = cell.flat()
    draw.point([(9, 26), (16, 26), (32, 26), (39, 26)], fill=STEEL_DARK)
    draw = cell.part(depth=1.5, cast=0)
    draw.polygon([(22, 6), (26, 6), (25, 1), (23, 1)], fill=CRIMSON)
    cell.outline(OUTLINE)
    return cell.image()


def flask_icon(liquid, light):
    """A flask: one cell; the glass rounds around its liquid, with a glint and bubbles."""
    cell = lit(SLOT)
    draw = cell.part(depth=1.5, cast=0)
    draw.rectangle([10, 6, 13, 10], fill=GLASS)
    draw = cell.part(depth=1.5, cast=1)
    draw.rectangle([10, 3, 13, 5], fill=WOOD_LIGHT)
    draw = cell.part(depth=6, cast=0)
    draw.ellipse([5, 8, 18, 21], fill=GLASS)
    draw = cell.paint()
    draw.chord([6, 9, 17, 20], -20, 200, fill=liquid)
    draw.rectangle([7, 13, 16, 14], fill=liquid)
    draw.line([(7, 12), (16, 12)], fill=light)
    draw = cell.flat()
    draw.point([(8, 11), (9, 10)], fill=WHITE)
    draw.point([(12, 16), (14, 15), (10, 18)], fill=light)
    cell.outline(OUTLINE)
    return cell.image()


def gold_icon():
    """Gold coins: one cell; each coin has its thickness, its face and its mark."""
    cell = lit(SLOT)
    for x, y in ((5, 13), (12, 14), (8, 8)):
        draw = cell.part(depth=1.5, cast=1)
        draw.ellipse([x, y, x + 8, y + 6], fill=GOLD_DARK)
        draw = cell.part(depth=2, cast=0)
        draw.ellipse([x, y - 1, x + 8, y + 5], fill=GOLD)
        draw = cell.paint()
        draw.line([(x + 3, y + 3), (x + 5, y + 3)], fill=GOLD_DARK)
        draw = cell.flat()
        draw.line([(x + 2, y), (x + 4, y)], fill=GOLD_LIGHT)
    cell.outline(OUTLINE)
    return cell.image()


def bone_icon():
    """An old bone: one cell."""
    cell = lit(SLOT)
    draw = cell.part(depth=2, cast=0)
    draw.line([(7, 16), (16, 7)], fill=BONE, width=3)
    for x, y in ((5, 15), (7, 18), (15, 5), (18, 7)):
        draw.ellipse([x - 2, y - 2, x + 2, y + 2], fill=BONE)
    draw = cell.paint()
    draw.line([(10, 15), (15, 10)], fill=BONE_DARK)
    draw.point([(6, 17), (17, 6)], fill=BONE_DARK)
    cell.outline(OUTLINE)
    return cell.image()


RUSTY_SWORD, IRON_SWORD, BATTLE_AXE = "rusty_sword", "iron_sword", "battle_axe"
HATCHET, GREAT_AXE, SHORT_BOW, CROSSBOW, ARROW, BOLT = "hatchet", "great_axe", "short_bow", "crossbow", "arrow", "bolt"
WOODEN_SHIELD, IRON_SHIELD, LEATHER_ARMOR, CHAIN_MAIL, IRON_HELM = ("wooden_shield", "iron_shield", "leather_armor",
                                                                    "chain_mail", "iron_helm")
HEALTH_POTION, STAMINA_DRAUGHT, GOLD_ITEM, BONE_ITEM = "health_potion", "stamina_draught", "gold", "bone"
ITEM_ORDER = (RUSTY_SWORD, IRON_SWORD, BATTLE_AXE, WOODEN_SHIELD, IRON_SHIELD, LEATHER_ARMOR, CHAIN_MAIL, IRON_HELM,
              HEALTH_POTION, STAMINA_DRAUGHT, GOLD_ITEM, BONE_ITEM, HATCHET, GREAT_AXE, SHORT_BOW, CROSSBOW, ARROW,
              BOLT)


def item_icons():
    """The icon of each item, of the size of its cells in the backpack (24 by 24 pixels a cell)."""
    return {RUSTY_SWORD: blade_icon(SLOT, 3 * SLOT, RUST, RUST_DARK, STONE_DARK, 40),
            IRON_SWORD: blade_icon(SLOT, 3 * SLOT, STEEL_LIGHT, STEEL, GOLD_DARK, 46, True),
            BATTLE_AXE: axe_icon(), WOODEN_SHIELD: shield_icon(False), IRON_SHIELD: shield_icon(True),
            LEATHER_ARMOR: armor_icon(False), CHAIN_MAIL: armor_icon(True), IRON_HELM: helm_icon(),
            HEALTH_POTION: flask_icon(POTION, POTION_LIGHT), STAMINA_DRAUGHT: flask_icon(DRAUGHT, DRAUGHT_LIGHT),
            GOLD_ITEM: gold_icon(), BONE_ITEM: bone_icon(), HATCHET: hatchet_icon(), GREAT_AXE: axe_icon(True),
            SHORT_BOW: bow_icon(), CROSSBOW: crossbow_icon(), ARROW: quiver_icon(False), BOLT: quiver_icon(True)}


LOOT = 20


def loot(icons):
    """The items lying on the ground, one cell of 20 by 20 each in the order of the catalog: the icon of the item
    made smaller, the long ones laid on their side, over its shadow."""
    image = sheet(len(ITEM_ORDER), 1, LOOT)
    for index, name in enumerate(ITEM_ORDER):
        icon = icons[name]
        if icon.height > icon.width * 2:
            icon = icon.rotate(-60, resample=Image.NEAREST, expand=True)
        box = icon.getbbox()
        icon = icon.crop(box)
        scale = min((LOOT - 2) / icon.width, (LOOT - 2) / icon.height, 1.0)
        small = icon.resize((max(1, round(icon.width * scale)), max(1, round(icon.height * scale))), Image.NEAREST)
        cell = canvas(LOOT)
        draw = ImageDraw.Draw(cell)
        draw.ellipse([2, LOOT - 6, LOOT - 2, LOOT - 1], fill=SHADOW[:3] + (60,))
        draw.ellipse([4, LOOT - 5, LOOT - 3, LOOT - 2], fill=SHADOW)
        cell.alpha_composite(small, ((LOOT - small.width) // 2, LOOT - 2 - small.height))
        paste(image, index, cell, len(ITEM_ORDER))
    return image


def icons():
    """The display icons, 16 by 16: heart, bolt, clock, skull, coin, bag."""
    image = sheet(6, 1, 16)
    heart = lit(16)
    draw = heart.part(depth=3, cast=0)
    draw.polygon([(2, 6), (4, 3), (7, 4), (8, 6), (9, 4), (12, 3), (14, 6), (13, 9), (8, 14), (3, 9)], fill=POTION)
    draw = heart.flat()
    draw.point([(4, 5), (5, 4)], fill=POTION_LIGHT)
    heart.outline(OUTLINE)
    paste(image, 0, heart.image(), 6)
    bolt = lit(16)
    draw = bolt.part(depth=2, cast=0)
    draw.polygon([(9, 1), (4, 9), (7, 9), (6, 14), (12, 6), (9, 6)], fill=DRAUGHT_LIGHT)
    bolt.outline(OUTLINE)
    paste(image, 1, bolt.image(), 6)
    clock = lit(16)
    draw = clock.part(depth=2, cast=0)
    draw.ellipse([2, 2, 13, 13], fill=BONE_DARK)
    draw = clock.paint()
    draw.ellipse([3, 3, 12, 12], fill=BONE)
    draw.point([(8, 3), (12, 8), (8, 12), (3, 8)], fill=BONE_DARK)
    draw = clock.flat()
    draw.line([(8, 8), (8, 4)], fill=INK)
    draw.line([(8, 8), (10, 9)], fill=INK)
    clock.outline(OUTLINE)
    paste(image, 2, clock.image(), 6)
    skull = lit(16)
    draw = skull.part(depth=4, cast=0)
    draw.ellipse([2, 2, 13, 11], fill=BONE)
    draw.rectangle([5, 10, 10, 13], fill=BONE)
    draw = skull.flat()
    draw.rectangle([4, 6, 6, 8], fill=CAVITY)
    draw.rectangle([9, 6, 11, 8], fill=CAVITY)
    draw.point([(6, 12), (8, 12), (7, 9)], fill=CAVITY)
    skull.outline(OUTLINE)
    paste(image, 3, skull.image(), 6)
    coin = lit(16)
    draw = coin.part(depth=3, cast=0)
    draw.ellipse([3, 3, 12, 12], fill=GOLD)
    draw = coin.paint()
    draw.ellipse([5, 5, 10, 10], outline=GOLD_DARK)
    draw.line([(7, 6), (7, 9)], fill=GOLD_DARK)
    draw = coin.flat()
    draw.point([(5, 5), (6, 4)], fill=GOLD_LIGHT)
    coin.outline(OUTLINE)
    paste(image, 4, coin.image(), 6)
    paste(image, 5, bag(16), 6)
    return image


def cursor():
    """The cursor of the game, two cells of 16 by 16 (ADR-0313): the steel arrow of a gauntlet, its hot spot at its
    tip (1, 1), and the red sight shown over a monster, its hot spot at its middle (7, 7)."""
    image = sheet(2, 1, 16)
    arrow = lit(16)
    draw = arrow.part(depth=2, cast=0)
    draw.polygon([(1, 1), (1, 12), (4, 9), (7, 14), (9, 13), (6, 8), (11, 8)], fill=STEEL)
    draw = arrow.paint()
    draw.line([(2, 3), (2, 9)], fill=STEEL_LIGHT)
    draw.line([(3, 4), (7, 7)], fill=STEEL_LIGHT)
    draw = arrow.flat()
    draw.point([(3, 7)], fill=GOLD)
    draw.point([(7, 12), (8, 12)], fill=LEATHER)
    arrow.outline(OUTLINE)
    paste(image, 0, arrow.image(), 2)
    sight = canvas(16)
    draw = ImageDraw.Draw(sight)
    draw.ellipse([2, 2, 12, 12], outline=OUTLINE, width=3)
    for box in ((6, 0, 8, 4), (6, 10, 8, 14), (0, 6, 4, 8), (10, 6, 14, 8)):
        draw.rectangle(box, fill=OUTLINE)
    draw.ellipse([3, 3, 11, 11], outline=POTION)
    draw.line([(7, 1), (7, 3)], fill=POTION_LIGHT)
    draw.line([(7, 11), (7, 13)], fill=CRIMSON)
    draw.line([(1, 7), (3, 7)], fill=POTION_LIGHT)
    draw.line([(11, 7), (13, 7)], fill=CRIMSON)
    draw.rectangle([6, 6, 8, 8], fill=OUTLINE)
    draw.point((7, 7), fill=POTION_LIGHT)
    paste(image, 1, sight, 2)
    return image


def bag(size):
    """A leather bag: its strap, its body, its flap and its clasp."""
    cell = lit(size)
    k = size / 16.0
    draw = cell.part(depth=1.5, cast=0)
    draw.arc([5 * k, 1 * k, 10 * k, 8 * k], 180, 360, fill=LEATHER_DARK, width=max(1, int(k)))
    draw = cell.part(depth=3 * k, cast=0)
    draw.rounded_rectangle([2 * k, 5 * k, 13 * k, 14 * k], radius=int(3 * k), fill=LEATHER)
    draw = cell.paint()
    draw.rectangle([2 * k, 5 * k, 13 * k, 8 * k], fill=LEATHER_LIGHT)
    draw.line([(2 * k, 8 * k), (13 * k, 8 * k)], fill=LEATHER_DARK)
    draw.point([(4 * k, 11 * k), (11 * k, 12 * k)], fill=LEATHER_DARK)
    draw = cell.part(depth=1.5, cast=1)
    draw.rectangle([7 * k, 7 * k, 8 * k, 10 * k], fill=GOLD)
    cell.outline(OUTLINE)
    return cell.image()


def frame(width, height, light=PANEL_EDGE, base=PANEL, dark=PANEL_DARK):
    """A panel: a dark board sunk in a worn frame. The frame is lit along its top and left sides and shaded along
    the others; it drops its shadow on the board, whose grain runs across; a brass stud holds each corner."""
    image = canvas(width, height, dark)
    pixels = image.load()
    rng = random.Random(width * 31 + height)
    for y in range(1, height - 1):
        for x in range(1, width - 1):
            ring = min(x, y, width - 1 - x, height - 1 - y)
            near = min(x, y) < min(width - 1 - x, height - 1 - y) or (min(x, y) == ring and ring < 3
                                                                      and x + y < min(width, height))
            if ring == 1:
                color = tone(light, 1 if near else -1)
            elif ring == 2:
                color = tone(PANEL_LIGHT, 0 if near else -1)
            elif ring == 3:
                color = tone(base, -2 if near else 1)
            elif ring == 4 and near:
                color = tone(base, -1)
            else:
                color = base
                roll = rng.random()
                if roll < 0.04:
                    color = PANEL_DARK
                elif roll < 0.08:
                    color = shade(base, 1.12)
            pixels[x, y] = color
    for y in range(7, height - 6, 5):
        start = 6 + rng.randrange(8)
        for x in range(start, width - 6):
            if rng.random() < 0.82 and (x // 16 + y) % 3:
                pixels[x, y] = tone(base, -1)
    draw = ImageDraw.Draw(image)
    for x, y in ((3, 3), (width - 5, 3), (3, height - 5), (width - 5, height - 5)):
        draw.rectangle([x, y, x + 1, y + 1], fill=GOLD_DARK)
        draw.point((x, y), fill=GOLD)
        draw.point((x + 1, y + 1), fill=tone(GOLD_DARK, -2))
    return image


def recess(image, box):
    """A hollow in a panel, for a slot: dark along its top and left sides, where its rim drops a shadow, and lit
    along its bottom and right ones."""
    draw = ImageDraw.Draw(image)
    left, top, right, bottom = box
    draw.rectangle([left - 1, top - 1, right + 1, bottom + 1], fill=PANEL_LIGHT)
    draw.rectangle([left - 1, top - 1, right, bottom], fill=OUTLINE)
    draw.rectangle([left, top, right, bottom], fill=PANEL_DARK)
    draw.line([(left, top), (right, top)], fill=tone(PANEL_DARK, -2))
    draw.line([(left, top), (left, bottom)], fill=tone(PANEL_DARK, -2))
    draw.line([(left + 1, top + 1), (right, top + 1)], fill=tone(PANEL_DARK, -1))
    draw.line([(left + 1, top + 1), (left + 1, bottom)], fill=tone(PANEL_DARK, -1))
    draw.point((right + 1, bottom + 1), fill=PANEL_EDGE)


def label(image, text, x, y, color=PANEL_EDGE):
    """Writes a small label with the glyphs of the font, without outline, over its shadow."""
    pixels = image.load()
    for ink, offset in ((PANEL_DARK, 1), (color, 0)):
        left = x
        for character in text:
            rows = RALLY.FONT[character].split(" ")
            for row, line in enumerate(rows):
                for column, value in enumerate(line):
                    if value == "#":
                        pixels[left + column + offset, y + row + offset] = ink
            left += 6


def button(image, box, text):
    """A button drawn on a panel, standing out of it: lit along its top and left sides."""
    draw = ImageDraw.Draw(image)
    left, top, right, bottom = box
    draw.rectangle([left, top, right, bottom], fill=OUTLINE)
    draw.rectangle([left + 1, top + 1, right - 1, bottom - 1], fill=tone(PANEL_LIGHT, -1))
    draw.rectangle([left + 1, top + 1, right - 2, bottom - 2], fill=PANEL_EDGE)
    draw.rectangle([left + 2, top + 2, right - 2, bottom - 2], fill=PANEL_LIGHT)
    draw.rectangle([left + 2, bottom - 4, right - 2, bottom - 2], fill=shade(PANEL_LIGHT, 0.88))
    label(image, text, left + (right - left + 1 - len(text) * 6) // 2 + 1, top + (bottom - top - 6) // 2, BONE)


BACKPACK_COLUMNS, BACKPACK_ROWS = 8, 5
BACKPACK_WIDTH, BACKPACK_HEIGHT = 216, 290
BACKPACK_GRID = (12, 140)
SLOTS = {"weapon": (12, 22, 56, 104), "armor": (80, 22, 56, 104), "head": (148, 22, 56, 50),
         "shield": (148, 76, 56, 50)}
BUTTONS = {"sort": (12, 266, 60, 16), "close": (144, 266, 60, 16)}
BELT_COLUMNS = 4
BELT_WIDTH, BELT_HEIGHT = 112, 40


def backpack_panel():
    """The backpack panel: the four equipment slots, each with the faint shape of what it takes, the grid of 8 by 5
    cells and two buttons."""
    image = frame(BACKPACK_WIDTH, BACKPACK_HEIGHT)
    label(image, "EQUIPMENT", 12, 8)
    label(image, "BACKPACK", 12, 130)
    silhouettes = {"weapon": blade_icon(SLOT, 3 * SLOT, PANEL, PANEL, PANEL, 40),
                   "armor": armor_icon(False), "head": helm_icon(), "shield": shield_icon(False)}
    for name, (x, y, width, height) in SLOTS.items():
        recess(image, (x, y, x + width - 1, y + height - 1))
        ghost = silhouettes[name]
        pixels = ghost.load()
        for py in range(ghost.height):
            for px in range(ghost.width):
                if pixels[px, py][3] != 0:
                    rim = px == 0 or py == 0 or pixels[px - 1, py][3] == 0 or pixels[px, py - 1][3] == 0
                    pixels[px, py] = shade(PANEL, 1.45 if rim else 1.25)
        image.alpha_composite(ghost, (x + (width - ghost.width) // 2, y + (height - ghost.height) // 2))
    gx, gy = BACKPACK_GRID
    recess(image, (gx, gy, gx + BACKPACK_COLUMNS * SLOT - 1, gy + BACKPACK_ROWS * SLOT - 1))
    for name, (x, y, width, height) in BUTTONS.items():
        button(image, (x, y, x + width - 1, y + height - 1), name.upper())
    return image


def belt_panel():
    """The belt panel: four cells for the flasks."""
    image = frame(BELT_WIDTH, BELT_HEIGHT, base=LEATHER_DARK)
    recess(image, (8, 8, 8 + BELT_COLUMNS * SLOT - 1, 8 + SLOT - 1))
    return image


def bag_panel():
    """The button that opens the backpack."""
    image = frame(28, 28, base=LEATHER_DARK)
    image.alpha_composite(bag(20), (4, 4))
    return image


def cell():
    """A cell of a grid: a shallow hollow, dark along its top and left sides, lit along the others."""
    image = canvas(SLOT, color=PANEL_DARK)
    draw = ImageDraw.Draw(image)
    edge = (52, 42, 44, 255)
    draw.rectangle([0, 0, SLOT - 1, SLOT - 1], outline=edge)
    draw.line([(1, 1), (SLOT - 2, 1)], fill=tone(PANEL_DARK, -2))
    draw.line([(1, 1), (1, SLOT - 2)], fill=tone(PANEL_DARK, -2))
    draw.line([(2, SLOT - 2), (SLOT - 2, SLOT - 2)], fill=(40, 32, 36, 255))
    draw.line([(SLOT - 2, 2), (SLOT - 2, SLOT - 2)], fill=(40, 32, 36, 255))
    draw.line([(0, SLOT - 1), (SLOT - 1, SLOT - 1)], fill=tone(edge, 1))
    draw.line([(SLOT - 1, 0), (SLOT - 1, SLOT - 1)], fill=tone(edge, 1))
    draw.point([(0, 0), (SLOT - 1, SLOT - 1)], fill=(60, 50, 50, 255))
    return image


def bars():
    """The frame of a gauge of the display, 104 by 12, lit along its top and left sides, with a brass cap at each
    end: the game fills its hollow with a tinted bar."""
    image = canvas(104, 12, OUTLINE)
    draw = ImageDraw.Draw(image)
    draw.rectangle([1, 1, 102, 10], fill=tone(PANEL_EDGE, -1))
    draw.line([(1, 1), (102, 1)], fill=tone(PANEL_EDGE, 1))
    draw.line([(1, 1), (1, 10)], fill=tone(PANEL_EDGE, 1))
    draw.point([(1, 1), (102, 1)], fill=GOLD)
    draw.point([(1, 10), (102, 10)], fill=GOLD_DARK)
    draw.rectangle([2, 2, 101, 9], fill=PANEL_DARK)
    draw.line([(2, 2), (101, 2)], fill=tone(PANEL_DARK, -2))
    draw.line([(2, 2), (2, 9)], fill=tone(PANEL_DARK, -2))
    return image


def big_text(text, scale, top_color, bottom_color):
    """A line of large letters from the glyphs of the font, with a vertical gradient and an outline: each letter is
    cut like a stone, lit along its top and left edges, shaded along the others, and its stain drips unevenly."""
    width = len(text) * 6 * scale
    image = canvas(width + 4, 7 * scale + 4)
    draw = ImageDraw.Draw(image)
    rng = random.Random(len(text) * 97 + scale)
    for index, character in enumerate(text):
        rows = RALLY.FONT[character].split(" ")
        for row, line in enumerate(rows):
            for column, value in enumerate(line):
                if value == "#":
                    x, y = 2 + (index * 6 + column) * scale, 2 + row * scale
                    drip = rng.randrange(-scale, scale + 1) / (6.0 * scale)
                    for step in range(scale):
                        ratio = min(1.0, max(0.0, (row + step / scale) / 6.5 + drip))
                        ratio = ratio * ratio
                        color = tuple(int(top_color[i] * (1 - ratio) + bottom_color[i] * ratio) for i in range(3))
                        draw.line([(x, y + step), (x + scale - 1, y + step)], fill=color + (255,))
    source = image.copy().load()
    pixels = image.load()
    for y in range(image.height):
        for x in range(image.width):
            if source[x, y][3] == 0:
                continue
            lit_edge = source[x - 1, y][3] == 0 or source[x, y - 1][3] == 0
            dark_edge = source[x + 1, y][3] == 0 or source[x, y + 1][3] == 0
            deep_edge = source[x + 2, y][3] == 0 or source[x, y + 2][3] == 0
            if lit_edge:
                pixels[x, y] = tone(source[x, y], 2)
            elif dark_edge:
                pixels[x, y] = tone(source[x, y], -2)
            elif deep_edge:
                pixels[x, y] = tone(source[x, y], -1)
    cell = lit(image.width, image.height)
    cell.stamp(image, "flat")
    cell.outline(OUTLINE)
    cell.outline(OUTLINE)
    return cell.image()


def title():
    """The title: GRIM HOLLOW in bone letters stained at the bottom."""
    return big_text("GRIM HOLLOW", 6, BONE_LIGHT, (150, 50, 54, 255))


MOON = (492, 74)


def skyline(seed, base, swell, ripple):
    """The top of a line of hills at each column of the menu picture."""
    rng = random.Random(seed)
    phase, other = rng.uniform(0, 6), rng.uniform(0, 6)
    return [base + int(swell * math.sin(x / 70.0 + phase) + ripple * math.sin(x / 23.0 + other)) for x in range(WIDTH)]


def moonlit(image, mask, color, rim, reach=2):
    """Paints the pixels of a mask in a dark color, with a pale rim where they face the moon: on their upper and
    right edges."""
    pixels = image.load()
    inside = mask.load()
    for y in range(HEIGHT):
        for x in range(WIDTH):
            if not inside[x, y]:
                continue
            facing = False
            for step in range(1, reach + 1):
                if (y - step >= 0 and not inside[x, y - step]) or (x + step < WIDTH and not inside[x + step, y]):
                    facing = True
                    break
            pixels[x, y] = rim if facing else color


def backdrop():
    """The picture behind the menu: a pale moon in its halo over the hills, lit clouds, dead trees and a ruined
    chapel with one window still lit, graves, all edged by the moonlight, in the fog."""
    image = canvas(WIDTH, HEIGHT, (10, 10, 18, 255))
    pixels = image.load()
    for y in range(HEIGHT):
        ratio = y / HEIGHT
        for x in range(WIDTH):
            reach = math.hypot(x - MOON[0], (y - MOON[1]) * 1.2)
            halo = max(0.0, 1.0 - reach / 260.0) ** 2.2
            pixels[x, y] = (int(10 + 40 * ratio + 44 * halo), int(12 + 24 * ratio + 50 * halo),
                            int(26 + 30 * ratio + 62 * halo), 255)
    rng = random.Random(1313)
    draw = ImageDraw.Draw(image)
    for _ in range(110):
        x, y = rng.randrange(WIDTH), rng.randrange(HEIGHT // 2)
        if math.hypot(x - MOON[0], y - MOON[1]) < 60:
            continue
        roll = rng.random()
        draw.point((x, y), fill=(150, 150, 170, 255) if roll < 0.7 else (220, 220, 230, 255))
        if roll > 0.95:
            draw.point([(x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)], fill=(110, 116, 150, 255))
    glow = canvas(WIDTH, HEIGHT)
    glow_draw = ImageDraw.Draw(glow)
    for radius, alpha in ((62, 16), (52, 22), (45, 30)):
        glow_draw.ellipse([MOON[0] - radius, MOON[1] - radius, MOON[0] + radius, MOON[1] + radius],
                          fill=(170, 184, 214, alpha))
    image.alpha_composite(glow)
    draw = ImageDraw.Draw(image)
    draw.ellipse([452, 34, 532, 114], fill=(104, 108, 132, 255))
    draw.ellipse([455, 37, 529, 111], fill=(206, 200, 184, 255))
    draw.chord([455, 37, 529, 111], 20, 150, fill=(186, 180, 170, 255))
    draw.ellipse([462, 42, 510, 86], fill=(222, 216, 198, 255))
    for x, y, r in ((478, 62, 7), (502, 84, 9), (496, 54, 4), (474, 88, 5), (512, 66, 3)):
        draw.ellipse([x - r, y - r, x + r, y + r], fill=(176, 170, 160, 255))
        draw.arc([x - r, y - r, x + r, y + r], 180, 300, fill=(150, 146, 144, 255))
        draw.arc([x - r, y - r, x + r, y + r], 0, 110, fill=(226, 220, 204, 255))
    clouds = canvas(WIDTH, HEIGHT)
    cloud_draw = ImageDraw.Draw(clouds)
    for cx, cy, wide in ((380, 96, 120), (560, 120, 90), (150, 70, 140), (300, 140, 80), (60, 130, 70)):
        for step in range(7):
            x = cx - wide // 2 + step * wide // 6 + rng.randrange(-6, 7)
            ry = 5 + rng.randrange(5) - abs(step - 3)
            rx = wide // 6 + rng.randrange(4, 12)
            near = max(0.0, 1.0 - math.hypot(x - MOON[0], cy - MOON[1]) / 300.0)
            cloud_draw.ellipse([x - rx, cy - ry, x + rx, cy + ry + 2], fill=(34, 36, 56, 150))
            cloud_draw.ellipse([x - rx + 2, cy - ry, x + rx - 2, cy + ry - 2],
                               fill=(int(60 + 90 * near), int(64 + 92 * near), int(92 + 90 * near), 120))
    image.alpha_composite(clouds)
    for seed, base, swell, ripple, color, rim in ((3, 196, 26, 14, (40, 42, 68, 255), (78, 84, 118, 255)),
                                                  (5, 250, 16, 8, (20, 20, 30, 255), (50, 52, 76, 255))):
        tops = skyline(seed, base, swell, ripple)
        mask = Image.new("1", (WIDTH, HEIGHT), 0)
        ImageDraw.Draw(mask).polygon([(0, HEIGHT)] + [(x, tops[x]) for x in range(WIDTH)] + [(WIDTH - 1, HEIGHT)],
                                     fill=1)
        moonlit(image, mask, color, rim, 1)
        if seed == 3:
            mist = canvas(WIDTH, HEIGHT)
            mist_draw = ImageDraw.Draw(mist)
            for y in range(214, 262):
                mist_draw.line([(0, y), (WIDTH, y)], fill=(96, 100, 130, int(46 * (y - 214) / 48)))
            image.alpha_composite(mist)
    dark = (10, 10, 16, 255)
    rim = (70, 74, 100, 255)
    things = Image.new("1", (WIDTH, HEIGHT), 0)
    draw = ImageDraw.Draw(things)
    draw.rectangle([96, 196, 150, 270], fill=1)
    draw.polygon([(96, 196), (104, 176), (112, 196)], fill=1)
    draw.polygon([(124, 196), (150, 150), (150, 196)], fill=1)
    draw.rectangle([146, 120, 150, 196], fill=1)
    draw.rectangle([140, 132, 156, 136], fill=1)
    for x, height, lean in ((40, 90, -6), (230, 110, 8), (330, 70, -4), (560, 120, 6), (610, 80, -8)):
        base = 270 + (x % 7)
        draw.line([(x, base), (x + lean, base - height)], fill=1, width=5)
        for step in range(4):
            y = base - height * (0.45 + 0.14 * step)
            side = 1 if step % 2 == 0 else -1
            sx = x + lean * (0.45 + 0.14 * step)
            draw.line([(sx, y), (sx + side * (26 - step * 4), y - 18)], fill=1, width=2)
            draw.line([(sx + side * (14 - step * 2), y - 10), (sx + side * (20 - step * 2), y - 24)], fill=1)
            draw.line([(sx + side * (20 - step * 3), y - 14), (sx + side * (30 - step * 3), y - 16)], fill=1)
    for x in (270, 292, 380, 404, 424):
        draw.rounded_rectangle([x, 266, x + 10, 286], radius=4, fill=1)
    draw.rectangle([460, 262, 463, 288], fill=1)
    draw.rectangle([455, 268, 468, 271], fill=1)
    moonlit(image, things, dark, rim, 1)
    draw = ImageDraw.Draw(image)
    for row in range(200, 268, 9):
        for x in range(98 + (row // 9 % 2) * 6, 148, 13):
            draw.line([(x, row), (x + 6, row)], fill=(22, 22, 32, 255))
    spill = canvas(WIDTH, HEIGHT)
    spill_draw = ImageDraw.Draw(spill)
    for radius, alpha in ((30, 14), (20, 22), (13, 34)):
        spill_draw.ellipse([120 - radius, 240 - radius, 120 + radius, 240 + radius], fill=(232, 150, 60, alpha))
    spill_draw.polygon([(110, 270), (130, 270), (146, 300), (96, 300)], fill=(232, 150, 60, 12))
    spill_draw.polygon([(113, 270), (127, 270), (136, 290), (104, 290)], fill=(232, 150, 60, 22))
    image.alpha_composite(spill)
    draw = ImageDraw.Draw(image)
    draw.chord([110, 220, 130, 256], 180, 360, fill=(120, 60, 36, 255))
    draw.rectangle([110, 238, 130, 270], fill=(120, 60, 36, 255))
    draw.chord([113, 224, 127, 252], 180, 360, fill=(214, 132, 56, 255))
    draw.rectangle([113, 238, 127, 268], fill=(214, 132, 56, 255))
    draw.ellipse([116, 244, 124, 258], fill=(250, 204, 110, 255))
    draw.line([(120, 222), (120, 270)], fill=dark, width=2)
    draw.line([(110, 244), (130, 244)], fill=dark, width=2)
    for x, y in ((180, 150), (196, 158), (420, 170), (212, 146)):
        draw.line([(x - 3, y - 1), (x, y), (x + 3, y - 2)], fill=dark)
    fog = canvas(WIDTH, HEIGHT)
    fog_draw = ImageDraw.Draw(fog)
    for y in range(230, HEIGHT):
        alpha = int(78 * (y - 230) / (HEIGHT - 230))
        fog_draw.line([(0, y), (WIDTH, y)], fill=(120, 122, 146, alpha))
    image.alpha_composite(fog)
    for index in range(9):
        wisp = canvas(WIDTH, HEIGHT)
        cx, cy = rng.randrange(WIDTH), rng.randrange(262, 340)
        wide, tall = rng.randrange(60, 150), rng.randrange(4, 9)
        wisp_draw = ImageDraw.Draw(wisp)
        wisp_draw.ellipse([cx - wide, cy - tall, cx + wide, cy + tall], fill=(150, 154, 182, 16 + index % 3 * 6))
        wisp_draw.ellipse([cx - wide * 2 // 3, cy - tall // 2, cx + wide * 2 // 3, cy + tall // 2],
                          fill=(160, 164, 190, 30 + index % 3 * 8))
        image.alpha_composite(wisp)
    return image


# --- Level ------------------------------------------------------------------------------------------------------------

MAP_WIDTH, MAP_HEIGHT = 80, 60
GRASS_KIND, DIRT_KIND, ASH_KIND, PLANKS_KIND, FURROWS_KIND, COBBLE_KIND = range(6)
# The old farm, its chapel and the goblin camp are laid out from this corner: the middle of the hollow.
VILLAGE = (16, 12)
START = (40, 29)
TREE, DEAD_TREE, BARREL_PROP, FIRE_PROP = "tree", "dead_tree", "barrel", "fire"
# The props that stop the walkers.
STANDING = (TREE, DEAD_TREE, BARREL_PROP)


def village(places):
    """Places given from the corner of the village, as cells of the map."""
    return tuple((kind, column + VILLAGE[0], row + VILLAGE[1]) for kind, column, row in places)


# The trolls come first: the hunt lets in the first monsters of the list only.
MONSTERS = ((("troll", 70, 26), ("troll", 11, 50), ("troll", 38, 8))
            + village((("skeleton", 33, 6), ("skeleton", 33, 10), ("skeleton", 40, 12), ("knight", 39, 6),
                       ("skeleton", 12, 16), ("skeleton", 16, 15), ("skeleton", 11, 8), ("skeleton", 28, 5),
                       ("skeleton", 44, 17), ("skeleton", 5, 9), ("goblin", 37, 26), ("brute", 40, 28),
                       ("goblin", 36, 29), ("goblin", 10, 27), ("goblin", 11, 28), ("goblin", 27, 30),
                       ("goblin", 21, 27)))
            + (("skeleton", 31, 8), ("skeleton", 44, 9), ("knight", 38, 5), ("skeleton", 12, 14), ("goblin", 20, 50),
               ("goblin", 22, 52), ("brute", 22, 50), ("goblin", 52, 51), ("goblin", 68, 44), ("skeleton", 66, 17),
               ("skeleton", 8, 30)))
LAIRS = (village((("skeleton", 33, 8), ("skeleton", 39, 5), ("skeleton", 12, 17), ("goblin", 38, 28),
                  ("goblin", 10, 27)))
         + (("skeleton", 32, 6), ("goblin", 21, 53), ("goblin", 67, 46), ("skeleton", 10, 13)))
# The middle of each lake with its half width and half height, in tiles.
LAKES = ((10, 23, 4.4, 3.2), (66, 10, 3.4, 2.4), (31, 53, 3.2, 2.2), (58, 51, 4.2, 2.6), (72, 38, 2.4, 2.2))


class Level:
    """The three tile layers and the props of the level under construction, rows counted from the top as in the map
    file. The cells given to its methods count from its origin, which a site moves to its own corner."""

    def __init__(self):
        self.rng = random.Random(4242)
        self.kind = [[GRASS_KIND] * MAP_WIDTH for _ in range(MAP_HEIGHT)]
        self.things = [[-1] * MAP_WIDTH for _ in range(MAP_HEIGHT)]
        self.tops = [[-1] * MAP_WIDTH for _ in range(MAP_HEIGHT)]
        self.mountain = [[False] * MAP_WIDTH for _ in range(MAP_HEIGHT)]
        self.walls = set()
        self.reserved = set()
        self.water = set()
        self.props = {}
        self.origin = (0, 0)

    def at(self, column, row):
        """A cell given from the origin, as a cell of the map."""
        return column + self.origin[0], row + self.origin[1]

    def fill(self, left, top, right, bottom, kind):
        """Sets the ground of a rectangle and keeps the scattered things out of it."""
        for row in range(top, bottom + 1):
            for column in range(left, right + 1):
                c, r = self.at(column, row)
                self.kind[r][c] = kind
                self.reserved.add((c, r))

    def disc(self, column, row, radius, kind):
        """Sets the ground of a disc, grass only, and keeps the scattered things out of it."""
        for dr in range(-radius, radius + 1):
            for dc in range(-radius, radius + 1):
                if dc * dc + dr * dr <= radius * radius + 1:
                    c, r = self.at(column + dc, row + dr)
                    if self.kind[r][c] == GRASS_KIND:
                        self.kind[r][c] = kind
                    self.reserved.add((c, r))

    def reserve(self, left, top, right, bottom):
        """Keeps the scattered things out of a rectangle."""
        for row in range(top, bottom + 1):
            for column in range(left, right + 1):
                self.reserved.add(self.at(column, row))

    def road(self, points):
        """A dirt road two tiles wide along the straight segments between points."""
        for (c0, r0), (c1, r1) in zip(points, points[1:]):
            for column in range(min(c0, c1), max(c0, c1) + 2):
                for row in range(min(r0, r1), max(r0, r1) + 2):
                    c, r = self.at(column, row)
                    if self.kind[r][c] == GRASS_KIND:
                        self.kind[r][c] = DIRT_KIND
                    self.reserved.add((c, r))

    def put(self, column, row, tile, top=-1):
        """Places a thing, and what stands over the cell above it."""
        c, r = self.at(column, row)
        self.things[r][c] = tile
        self.reserved.add((c, r))
        if top >= 0:
            self.tops[r - 1][c] = top

    def top(self, column, row, tile):
        """Places a tile over the walkers."""
        c, r = self.at(column, row)
        self.tops[r][c] = tile

    def prop(self, column, row, kind):
        """Stands a prop in the middle of a cell."""
        cell = self.at(column, row)
        self.props[cell] = kind
        self.reserved.add(cell)

    def wall(self, cells):
        """Marks wall cells."""
        for column, row in cells:
            cell = self.at(column, row)
            self.walls.add(cell)
            self.reserved.add(cell)

    def free(self, column, row):
        """Tells whether a scattered thing may stand on a cell of the map."""
        return ((column, row) not in self.reserved and self.things[row][column] < 0
                and not self.mountain[row][column] and self.kind[row][column] == GRASS_KIND)


def run(c0, r0, c1, r1):
    """The cells of a straight line."""
    return [(column, row) for row in range(r0, r1 + 1) for column in range(c0, c1 + 1)]


def mountains(level):
    """The ring of mountains around the hollow: two or three tiles thick, thicker in the corners."""
    rng = level.rng
    north = [2 + (rng.random() < 0.4) for _ in range(MAP_WIDTH)]
    south = [2 + (rng.random() < 0.4) for _ in range(MAP_WIDTH)]
    west = [2 + (rng.random() < 0.4) for _ in range(MAP_HEIGHT)]
    east = [2 + (rng.random() < 0.4) for _ in range(MAP_HEIGHT)]
    for row in range(MAP_HEIGHT):
        for column in range(MAP_WIDTH):
            corner = min(column, MAP_WIDTH - 1 - column) + min(row, MAP_HEIGHT - 1 - row) < 7
            level.mountain[row][column] = (row < north[column] or row >= MAP_HEIGHT - south[column]
                                           or column < west[row] or column >= MAP_WIDTH - east[row] or corner)


def lakes(level):
    """The lakes: still water the walkers go around, each an uneven ellipse."""
    for cx, cy, half_width, half_height in LAKES:
        for row in range(int(cy - half_height) - 1, int(cy + half_height) + 2):
            for column in range(int(cx - half_width) - 1, int(cx + half_width) + 2):
                value = ((column - cx) / half_width) ** 2 + ((row - cy) / half_height) ** 2
                if value <= 1.0 + level.rng.uniform(-0.18, 0.12):
                    level.water.add((column, row))
        level.reserve(int(cx - half_width) - 2, int(cy - half_height) - 2, int(cx + half_width) + 2,
                      int(cy + half_height) + 2)
    # A lone water cell, or one held by a single neighbor, would draw as a puddle with four banks: dry it.
    for cell in sorted(level.water):
        near = sum((cell[0] + dc, cell[1] + dr) in level.water for dc, dr in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if near < 2:
            level.water.discard(cell)


def structures(level):
    """The roads and the ruins of the village: farmhouse, barn, burnt field, well, chapel and graveyard, goblin
    camp."""
    level.origin = VILLAGE
    level.road([(-12, 21), (58, 21)])
    level.road([(20, 21), (20, 11), (11, 11)])
    level.road([(24, 14), (24, 21)])
    level.road([(30, 21), (30, 15), (38, 15), (38, 9)])
    level.road([(38, 22), (38, 24)])
    level.road([(22, 2), (22, 5)])
    level.road([(5, 21), (5, 38)])
    level.road([(50, 21), (50, 30), (53, 30), (53, 34)])
    level.reserve(22, 15, 26, 19)

    # Farmhouse: a board floor inside broken walls, the door to the south, a breach to the east where it still burns.
    level.fill(9, 6, 13, 9, PLANKS_KIND)
    level.fill(11, 10, 11, 10, PLANKS_KIND)
    level.fill(14, 7, 15, 8, DIRT_KIND)
    level.wall(run(8, 5, 9, 5) + run(12, 5, 14, 5) + run(8, 6, 8, 10) + run(14, 6, 14, 6) + run(14, 9, 14, 10)
               + run(9, 10, 10, 10) + run(12, 10, 13, 10))
    level.put(10, 5, WALL_LOW)
    level.put(11, 5, WALL_LOW)
    level.prop(9, 6, BARREL_PROP)
    level.put(12, 6, BONES)
    level.put(13, 9, RUBBLE)
    level.put(15, 8, RUBBLE)
    level.top(12, 7, BEAM)
    level.top(10, 8, BEAM)
    level.prop(15, 7, FIRE_PROP)
    level.prop(16, 9, FIRE_PROP)
    level.prop(7, 8, FIRE_PROP)

    # Barn: two walls left, pillars, a wrecked cart, embers under the fallen roof.
    level.fill(18, 6, 21, 8, DIRT_KIND)
    level.wall(run(17, 5, 19, 5) + run(17, 6, 17, 9))
    level.put(20, 5, WALL_LOW)
    level.put(22, 5, PILLAR)
    level.put(22, 9, PILLAR)
    level.put(20, 7, CART)
    level.prop(18, 6, BARREL_PROP)
    level.prop(18, 8, BARREL_PROP)
    level.put(21, 6, RUBBLE)
    level.top(19, 7, BEAM)
    level.prop(21, 8, FIRE_PROP)
    level.prop(23, 7, FIRE_PROP)
    level.reserve(17, 5, 23, 9)

    # Burnt field: furrows in the ash behind what is left of a fence, a scarecrow and rotten crops.
    level.fill(7, 13, 18, 19, ASH_KIND)
    level.fill(8, 14, 17, 18, FURROWS_KIND)
    fence = run(7, 13, 18, 13) + run(7, 19, 18, 19) + run(7, 14, 7, 18) + run(18, 14, 18, 18)
    gates = {(12, 13), (13, 13), (18, 16), (18, 17), (10, 19)}
    for column, row in fence:
        if (column, row) in gates:
            continue
        level.put(column, row, FENCE if level.rng.random() < 0.62 else FENCE_BROKEN)
    level.put(13, 16, SCARECROW, SCARECROW_TOP)
    for column, row in ((10, 15), (15, 17), (9, 18), (16, 14)):
        level.put(column, row, PUMPKIN)
    level.prop(17, 18, DEAD_TREE)

    # Well: old paving around it.
    level.fill(23, 11, 26, 14, COBBLE_KIND)
    level.put(24, 12, WELL)
    level.prop(26, 11, BARREL_PROP)

    # Chapel: paved, the door to the south, the east wall fallen, a fire where the altar stood.
    level.fill(37, 4, 41, 7, COBBLE_KIND)
    level.fill(38, 8, 39, 8, COBBLE_KIND)
    level.wall(run(36, 3, 42, 3) + run(36, 4, 36, 8) + run(42, 4, 42, 5) + run(37, 8, 37, 8) + run(40, 8, 41, 8))
    level.put(42, 6, WALL_LOW)
    level.put(42, 8, PILLAR)
    level.put(39, 4, CROSS)
    level.put(37, 6, PILLAR)
    level.put(41, 6, RUBBLE)
    level.put(40, 5, BONES)
    level.put(43, 7, RUBBLE)
    level.top(38, 6, BEAM)
    level.prop(41, 4, FIRE_PROP)
    level.prop(44, 6, FIRE_PROP)
    level.reserve(36, 3, 44, 9)

    # Graveyard: rows of stones and crosses west and south of the chapel, behind a broken fence.
    level.fill(31, 5, 34, 9, ASH_KIND)
    graves = [(column, row) for column in (31, 33, 35) for row in (5, 7, 9)]
    graves += [(column, row) for column in (34, 36, 41, 43) for row in (11, 13)]
    for index, (column, row) in enumerate(graves):
        c, r = level.at(column, row)
        if (c, r) not in level.reserved or level.kind[r][c] == ASH_KIND:
            level.put(column, row, GRAVE if index % 3 else CROSS)
    for column, row in run(29, 4, 29, 10) + run(31, 14, 36, 14) + run(40, 14, 44, 14):
        if level.at(column, row) not in level.reserved and level.rng.random() < 0.7:
            level.put(column, row, FENCE if level.rng.random() < 0.6 else FENCE_BROKEN)
    for column, row in ((30, 4), (32, 11), (44, 10), (35, 4)):
        level.prop(column, row, DEAD_TREE)
    level.reserve(30, 3, 44, 13)

    # Goblin camp: a fire in the ash, barrels and bones, behind a palisade open to the north.
    level.disc(38, 27, 3, ASH_KIND)
    palisade = (run(34, 23, 37, 23) + run(40, 23, 42, 23) + run(33, 24, 33, 26) + run(33, 29, 33, 30)
                + run(34, 31, 36, 31) + run(39, 31, 42, 31) + run(43, 24, 43, 25) + run(43, 28, 43, 30))
    for column, row in palisade:
        level.put(column, row, FENCE if level.rng.random() < 0.8 else FENCE_BROKEN)
    level.put(38, 27, CAMPFIRE)
    for column, row in ((35, 25), (36, 25), (41, 29), (41, 25)):
        level.prop(column, row, BARREL_PROP)
    for column, row, tile in ((40, 25, BONES), (36, 29, BONES), (36, 27, STUMP), (40, 27, STUMP), (41, 26, RUBBLE)):
        level.put(column, row, tile)
    level.reserve(33, 23, 43, 31)

    # A clearing in the forest, where goblins gather.
    level.reserve(9, 26, 12, 29)
    level.put(9, 26, STUMP)
    level.put(12, 29, BONES)
    level.origin = (0, 0)


def house(level, left, top, width, height, door, breach, floor):
    """The walls of a burnt house: a door in its south wall, a breach in another, rubble and fire around."""
    right, bottom = left + width - 1, top + height - 1
    level.fill(left + 1, top + 1, right - 1, bottom - 1, floor)
    cells = run(left, top, right, top) + run(left, bottom, right, bottom) + run(left, top, left, bottom)
    cells += run(right, top, right, bottom)
    gaps = {(door, bottom), breach}
    level.wall([cell for cell in cells if cell not in gaps])
    level.fill(door, bottom, door, bottom, floor)
    level.put(breach[0], breach[1], RUBBLE)
    level.reserve(left - 1, top - 1, right + 1, bottom + 1)


def outskirts(level):
    """What lies around the village: a burnt hamlet to the north, the crags of the trolls to the east, a goblin
    den in the southern forest, a drowned shrine and the far ends of the road."""
    # Burnt hamlet: three houses around a yard of ash, still burning.
    level.disc(38, 8, 5, ASH_KIND)
    level.fill(30, 5, 46, 10, ASH_KIND)
    house(level, 29, 4, 5, 4, 31, (33, 5), PLANKS_KIND)
    house(level, 42, 4, 5, 5, 44, (42, 6), PLANKS_KIND)
    house(level, 35, 9, 6, 4, 37, (40, 10), COBBLE_KIND)
    for column, row in ((34, 6), (41, 8), (36, 7), (47, 7), (39, 13), (33, 11), (30, 5), (45, 6)):
        level.prop(column, row, FIRE_PROP)
    for column, row in ((35, 5), (40, 6), (43, 5), (36, 10), (47, 9)):
        level.prop(column, row, BARREL_PROP)
    for column, row, tile in ((38, 7, BONES), (32, 9, RUBBLE), (46, 11, RUBBLE), (39, 5, STONES)):
        level.put(column, row, tile)
    level.top(31, 6, BEAM)
    level.top(44, 7, BEAM)
    level.reserve(28, 3, 48, 14)

    # Crags of the trolls: bare rock and old bones east of the road.
    level.disc(70, 26, 4, DIRT_KIND)
    for column, row, tile in ((67, 23, ROCK_TILE), (73, 24, ROCK_TILE), (74, 28, STONES), (66, 28, ROCK_TILE),
                              (69, 30, STONES), (71, 23, BONES), (68, 27, BONES), (72, 29, BONES), (70, 22, STUMP)):
        level.put(column, row, tile)
    level.prop(72, 26, BARREL_PROP)
    level.prop(67, 25, DEAD_TREE)
    level.prop(74, 22, DEAD_TREE)

    # Goblin den in the southern forest: a clearing of ash around a fire.
    level.disc(21, 51, 3, ASH_KIND)
    level.put(21, 51, CAMPFIRE)
    for column, row in ((19, 49), (23, 49), (23, 53)):
        level.prop(column, row, BARREL_PROP)
    for column, row, tile in ((19, 53, BONES), (18, 51, STUMP), (24, 51, STUMP)):
        level.put(column, row, tile)

    # Drowned shrine by the south-eastern lake.
    level.fill(51, 47, 54, 49, COBBLE_KIND)
    for column, row, tile in ((51, 46, PILLAR), (54, 46, PILLAR), (52, 47, CROSS), (55, 49, RUBBLE)):
        level.put(column, row, tile)
    level.prop(53, 47, BARREL_PROP)
    level.prop(50, 49, FIRE_PROP)

    # The troll of the south-west and the dead of the north-east have room to stand; barrels wait by the road.
    level.reserve(9, 48, 13, 52)
    level.reserve(64, 15, 68, 19)
    for column, row in ((6, 33), (62, 31), (27, 34), (49, 32), (72, 34)):
        level.prop(column, row, BARREL_PROP)
    for kind, column, row in MONSTERS + LAIRS:
        level.reserved.add((column, row))
    level.reserve(START[0] - 2, START[1] - 2, START[0] + 2, START[1] + 2)


def is_bleak(column, row):
    """Tells whether a cell is in the bleak lands: near the graves, the hamlet and the southern lakes."""
    return (column >= 43 and row <= 28) or (24 <= column <= 50 and row <= 16) or (40 <= column and row >= 46)


def scatter(level):
    """Trees, rocks and bushes over the free grass: a forest in the south-west, a wood in the north-east, dead trees
    near the graves, the hamlet and the southern lakes."""
    rng = level.rng
    for row in range(3, MAP_HEIGHT - 2):
        for column in range(2, MAP_WIDTH - 2):
            if not level.free(column, row) or (column, row) in level.water:
                continue
            forest = (4 <= column <= 34 and 36 <= row <= 56) or (58 <= column <= 76 and 3 <= row <= 15)
            bleak = is_bleak(column, row)
            value = rng.random()
            if forest:
                choices = ((0.2, TREE), (0.25, BUSH), (0.27, STUMP), (0.29, ROCK_TILE), (0.3, DEAD_TREE))
            elif bleak:
                choices = ((0.05, DEAD_TREE), (0.07, ROCK_TILE), (0.09, STONES), (0.11, BONES), (0.12, STUMP))
            else:
                choices = ((0.04, TREE), (0.06, DEAD_TREE), (0.08, ROCK_TILE), (0.095, STONES), (0.115, BUSH),
                           (0.125, STUMP), (0.132, BONES))
            for limit, thing in choices:
                if value < limit:
                    if isinstance(thing, str):
                        if level.props.get((column, row - 1)) not in (TREE, DEAD_TREE):
                            level.props[(column, row)] = thing
                    else:
                        level.things[row][column] = thing
                    break


def raise_walls(level):
    """Turns the wall cells, the mountains and the lakes into tiles: a wall shows a face where the ground lies to
    the south, a top elsewhere, and an upper edge drawn over what walks behind; the water joins its banks."""
    for column, row in level.walls:
        below = (column, row + 1) in level.walls
        level.things[row][column] = WALL_TOP if below else WALL
        if (column, row - 1) not in level.walls and level.tops[row - 1][column] < 0:
            level.tops[row - 1][column] = WALL_TOP_EDGE
    for column, row in level.water:
        mask = 0
        for bit, (dc, dr) in enumerate(((0, -1), (1, 0), (0, 1), (-1, 0))):
            if (column + dc, row + dr) not in level.water:
                mask |= 1 << bit
        level.things[row][column] = WATER_TILES + mask
        level.props.pop((column, row), None)
    for row in range(MAP_HEIGHT):
        for column in range(MAP_WIDTH):
            if level.mountain[row][column]:
                south = row + 1 < MAP_HEIGHT and not level.mountain[row + 1][column]
                level.things[row][column] = CLIFF if south else CLIFF_TOP | (0, FLIP_HORIZONTAL)[(row + column) % 2]
                level.tops[row][column] = -1
                level.props.pop((column, row), None)
            elif row + 1 < MAP_HEIGHT and level.mountain[row + 1][column]:
                level.tops[row][column] = PEAK


def blocked(level, column, row):
    """Tells whether a cell stops the walkers: a solid thing, or a prop that stands."""
    return placed(level.things[row][column]) in SOLID or level.props.get((column, row)) in STANDING


def placed(cell):
    """The tile of a cell without its flip flag, or -1 for none."""
    return cell & TILE_BITS if cell >= 0 else cell


def reach(level):
    """The cells the soldier can walk to from the start."""
    seen = {START}
    todo = [START]
    while todo:
        column, row = todo.pop()
        for dc, dr in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            cell = (column + dc, row + dr)
            if (0 <= cell[0] < MAP_WIDTH and 0 <= cell[1] < MAP_HEIGHT and cell not in seen
                    and not blocked(level, *cell)):
                seen.add(cell)
                todo.append(cell)
    return seen


def close_pockets(level):
    """Fills the cells no path leads to with thorn bushes, and checks that every monster and lair can be reached."""
    seen = reach(level)
    for row in range(MAP_HEIGHT):
        for column in range(MAP_WIDTH):
            if not blocked(level, column, row) and (column, row) not in seen:
                level.things[row][column] = BUSH
                level.props.pop((column, row), None)
    for kind, column, row in MONSTERS + LAIRS:
        if (column, row) not in seen:
            raise ValueError("No path to the %s at %d, %d" % (kind, column, row))
    if len(seen) < MAP_WIDTH * MAP_HEIGHT * 0.5:
        raise ValueError("The hollow is too closed: %d cells" % len(seen))


# The choices of a grass tile (the table of Plan.GRASSES): the four plain ones most often, then each lawn with a
# detail (ADR-0313).
GRASSES = (0,) * 8 + (1,) * 4 + (2,) * 4 + (3,) * 2 + tuple(range(GRASS_DETAILS, GRASS_DETAILS + 8))
# The choices of a grass tile of the bleak lands (Plan.BLEAK_GRASSES).
BLEAK_CHOICES = (0,) * 4 + (1, 1, 2, 3) + tuple(range(BLEAK_GRASSES, BLEAK_GRASSES + 4)) * 2
# The variants of the inner tiles of the other grounds, the plain tile first (Plan.DIRTS, Plan.ASHES, Plan.COBBLES,
# Plan.FLOORS).
DIRT_CHOICES = (DIRT_TILES,) * 4 + tuple(range(DIRT_VARIANTS, DIRT_VARIANTS + 4))
ASH_CHOICES = (ASH_TILES,) * 4 + tuple(range(ASH_VARIANTS, ASH_VARIANTS + 4))
COBBLE_CHOICES = (COBBLE, COBBLE, COBBLE_VARIANTS, COBBLE_VARIANTS + 1)
PLANKS_CHOICES = (PLANKS, PLANKS, PLANKS_VARIANT)


def ground_tile(level, column, row):
    """The ground tile of a cell: its kind, joined to the grass around it, rounding the first corner where the grass lies
    on a diagonal only (ADR-0305, ADR-0320); an inner tile drawn among its variants otherwise."""
    kind = level.kind[row][column]
    if kind == GRASS_KIND:
        choices = BLEAK_CHOICES if is_bleak(column, row) else GRASSES
        tile = level.rng.choice(choices)
        return GRASS_TILES + tile if tile < GRASS_DETAILS else tile
    if kind in (DIRT_KIND, ASH_KIND):
        mask = 0
        for bit, (dc, dr) in enumerate(((0, -1), (1, 0), (0, 1), (-1, 0))):
            c, r = column + dc, row + dr
            if 0 <= c < MAP_WIDTH and 0 <= r < MAP_HEIGHT and level.kind[r][c] == GRASS_KIND:
                mask |= 1 << bit
        if mask == 0:
            # The draw is made for every inner cell, so that the cells after it keep their draws.
            inner = level.rng.choice(DIRT_CHOICES if kind == DIRT_KIND else ASH_CHOICES)
            for index, (dc, dr) in enumerate(((1, -1), (1, 1), (-1, 1), (-1, -1))):
                c, r = column + dc, row + dr
                if 0 <= c < MAP_WIDTH and 0 <= r < MAP_HEIGHT and level.kind[r][c] == GRASS_KIND:
                    return (DIRT_CORNERS if kind == DIRT_KIND else ASH_CORNERS) + index
            return inner
        return (DIRT_TILES if kind == DIRT_KIND else ASH_TILES) + mask
    if kind == COBBLE_KIND:
        return level.rng.choice(COBBLE_CHOICES)
    if kind == PLANKS_KIND:
        return level.rng.choice(PLANKS_CHOICES)
    return FURROWS


def build_level():
    """Builds the level: the mountains, the lakes, the ruins and the roads, the scattered things, then the walls."""
    level = Level()
    mountains(level)
    lakes(level)
    structures(level)
    outskirts(level)
    scatter(level)
    raise_walls(level)
    close_pockets(level)
    level.ground = [[ground_tile(level, column, row) for column in range(MAP_WIDTH)] for row in range(MAP_HEIGHT)]
    return level


def point(identifier, kind, column, row, value=None):
    """A point object in the middle of a cell."""
    result = {"type": kind, "x": column * TILE + TILE / 2, "y": row * TILE + TILE // 2, "point": True, "width": 0,
              "height": 0, "id": identifier, "name": "", "rotation": 0, "visible": True}
    if value is not None:
        result["properties"] = [{"name": "kind", "type": "string", "value": value}]
    return result


def tile_layer(identifier, name, cells):
    """A tile layer of the map."""
    data = [(tile & TILE_BITS) + 1 | tile & FLIP_HORIZONTAL if tile >= 0 else 0 for row in cells for tile in row]
    return {"id": identifier, "name": name, "type": "tilelayer", "x": 0, "y": 0, "width": MAP_WIDTH,
            "height": MAP_HEIGHT, "opacity": 1, "visible": True, "data": data}


def level_map(level):
    """The Tiled map: three tile layers and the object layer (start, monsters, lairs and props)."""
    objects = [point(1, "start", START[0], START[1])]
    for kind, column, row in MONSTERS:
        objects.append(point(len(objects) + 1, "monster", column, row, kind))
    for kind, column, row in LAIRS:
        objects.append(point(len(objects) + 1, "lair", column, row, kind))
    for (column, row), kind in sorted(level.props.items(), key=lambda entry: (entry[0][1], entry[0][0])):
        objects.append(point(len(objects) + 1, "prop", column, row, kind))
    return {"compressionlevel": -1, "type": "map", "version": "1.10", "tiledversion": "1.11.0",
            "orientation": "orthogonal", "renderorder": "right-down", "infinite": False, "width": MAP_WIDTH,
            "height": MAP_HEIGHT, "tilewidth": TILE, "tileheight": TILE, "nextlayerid": 5,
            "nextobjectid": len(objects) + 1, "tilesets": [{"firstgid": 1, "source": "hollow.tsj"}],
            "layers": [tile_layer(1, "ground", level.ground), tile_layer(2, "things", level.things),
                       tile_layer(3, "tops", level.tops),
                       {"id": 4, "name": "objects", "type": "objectgroup", "draworder": "topdown", "x": 0, "y": 0,
                        "opacity": 1, "visible": True, "objects": objects}]}


def level_tileset():
    """The Tiled tileset: the tiles that stop the walkers are solid; each water tile shimmers in four frames of
    0.3 s (ADR-0268)."""
    entries = {tile: {"id": tile, "properties": [{"name": "collision", "type": "string", "value": "solid"}]}
               for tile in SOLID}
    for mask in range(16):
        entries[WATER_TILES + mask]["animation"] = shimmer_animation(mask)
    solid = [entries[tile] for tile in sorted(entries)]
    return {"type": "tileset", "version": "1.10", "tiledversion": "1.11.0", "name": "hollow",
            "image": "../images/tiles.png", "imagewidth": TILE_COLUMNS * TILE,
            "imageheight": TILE_COUNT // TILE_COLUMNS * TILE, "tilewidth": TILE, "tileheight": TILE,
            "columns": TILE_COLUMNS, "tilecount": TILE_COUNT, "margin": 0, "spacing": 0,
            "properties": [{"name": "autotile", "type": "file", "value": RULES_FILE}], "tiles": solid}


# The rules file the tileset names (its property autotile, ADR-0320), and the bits of the neighbors in its masks:
# north first, then clockwise (ADR-0089).
RULES_FILE = "hollow.autotile"
NORTH, NORTH_EAST, EAST, SOUTH_EAST, SOUTH, SOUTH_WEST, WEST, NORTH_WEST = (1 << bit for bit in range(8))
# The sides in the order of the bits of a joined tile of the game (north, east, south, west), and the diagonals in
# the order of the tiles that round a corner.
SIDES = (NORTH, EAST, SOUTH, WEST)
DIAGONALS = (NORTH_EAST, SOUTH_EAST, SOUTH_WEST, NORTH_WEST)
ALL_SIDES = NORTH | EAST | SOUTH | WEST


def joined_rules(terrain, first, corners=None):
    """The rules of a terrain of 16 joined tiles: the tile of the mask of the sides where another terrain lies, then,
    with no such side, the tile that rounds the first diagonal where another terrain lies (when the terrain has
    such tiles), then the first tile, the full shape, which a cell of a variant keeps."""
    entries = []
    for mask in range(1, 16):
        neighbors = sum(bit for index, bit in enumerate(SIDES) if not mask & 1 << index)
        entries.append({"terrain": terrain, "neighbors": neighbors, "care": ALL_SIDES, "tile": first + mask})
    if corners is not None:
        joined = ALL_SIDES
        for index, bit in enumerate(DIAGONALS):
            entries.append({"terrain": terrain, "neighbors": joined, "care": joined | bit, "tile": corners + index})
            joined |= bit
    entries.append({"terrain": terrain, "neighbors": ALL_SIDES, "care": ALL_SIDES, "tile": first})
    return entries


def level_rules():
    """The auto-tiling rules of the tileset, by terrains (lionengine.autotile version 2, ADR-0318, ADR-0320): the
    dirt and the ash, each joining the other and the floors, so that only the grass draws their borders, round a
    corner where the grass lies on a diagonal only (ADR-0305); the floors (planks, furrows, paving) have no rule and
    keep their tiles; the water joins itself only, a bank drawn on each side where no water lies. The inner variants
    of the grounds (ADR-0313) are variants of their plain tile."""
    terrains = [{"name": "dirt", "tiles": [{"first": DIRT_TILES, "last": DIRT_TILES + 15},
                                           {"first": DIRT_CORNERS, "last": DIRT_CORNERS + 3},
                                           {"first": DIRT_VARIANTS, "last": DIRT_VARIANTS + 3}],
                 "joins": ["ash", "floors"]},
                {"name": "ash", "tiles": [{"first": ASH_TILES, "last": ASH_TILES + 15},
                                          {"first": ASH_CORNERS, "last": ASH_CORNERS + 3},
                                          {"first": ASH_VARIANTS, "last": ASH_VARIANTS + 3}],
                 "joins": ["dirt", "floors"]},
                {"name": "floors", "tiles": [{"first": PLANKS, "last": COBBLE},
                                             {"first": COBBLE_VARIANTS, "last": PLANKS_VARIANT}]},
                {"name": "water", "tiles": [{"first": WATER_TILES, "last": WATER_TILES + 15}]}]
    variants = [{"tile": PLANKS, "variants": [PLANKS_VARIANT]},
                {"tile": COBBLE, "variants": [COBBLE_VARIANTS, COBBLE_VARIANTS + 1]},
                {"tile": DIRT_TILES, "variants": list(range(DIRT_VARIANTS, DIRT_VARIANTS + 4))},
                {"tile": ASH_TILES, "variants": list(range(ASH_VARIANTS, ASH_VARIANTS + 4))}]
    rules = (joined_rules("dirt", DIRT_TILES, DIRT_CORNERS) + joined_rules("ash", ASH_TILES, ASH_CORNERS)
             + joined_rules("water", WATER_TILES))
    comment = ("The terrains of the Grim Hollow tileset (ADR-0320): the dirt and the ash, joined to each other and to "
               "the floors, take the tile of the sides where the grass lies, or round the first corner where it lies "
               "on a diagonal only, their full shape the plain tile, which a cell of an inner variant keeps; the "
               "floors are never shaped; the water takes a bank on each side where no water lies.")
    return {"format": "lionengine.autotile", "version": 2, "comment": comment, "terrains": terrains,
            "variants": variants, "rules": rules}


def level_picture(level, tileset):
    """The whole level drawn in one picture, to look at it while working on the script (not written by default)."""
    image = canvas(MAP_WIDTH * TILE, MAP_HEIGHT * TILE)
    for cells in (level.ground, level.things, level.tops):
        for row in range(MAP_HEIGHT):
            for column in range(MAP_WIDTH):
                tile = placed(cells[row][column])
                if tile >= 0:
                    left, top = tile % TILE_COLUMNS * TILE, tile // TILE_COLUMNS * TILE
                    drawn = tileset.crop((left, top, left + TILE, top + TILE))
                    if cells[row][column] & FLIP_HORIZONTAL:
                        drawn = drawn.transpose(Image.FLIP_LEFT_RIGHT)
                    image.alpha_composite(drawn, (column * TILE, row * TILE))
    pictures = {TREE: (tree(0, False), TREE_FOOT), DEAD_TREE: (tree(0, True), TREE_FOOT),
                BARREL_PROP: (barrel(False), 26), FIRE_PROP: (fire(0), FIRE_FOOT)}
    for (column, row), kind in sorted(level.props.items(), key=lambda entry: (entry[0][1], entry[0][0])):
        picture, foot = pictures[kind]
        left = column * TILE + TILE // 2 - picture.width // 2
        top = row * TILE + TILE // 2 + 6 - foot
        visible = picture.crop((max(0, -left), max(0, -top), picture.width, picture.height))
        image.alpha_composite(visible, (max(0, left), max(0, top)))
    return image


# --- Items and panels -------------------------------------------------------------------------------------------------

def item(identifier, name, category, width, height, quality, attributes, description, stack=1):
    """An item of the catalog; its texts are in capitals, the font having no small letters."""
    result = {"id": identifier, "name": name.upper(), "category": category, "width": width, "height": height}
    if stack > 1:
        result["maxStack"] = stack
    result["quality"] = quality
    if attributes:
        result["attributes"] = attributes
    result["description"] = [description.upper()]
    result["icon"] = "inventory/" + identifier + ".png"
    return result


def catalog():
    """The item catalog: what the soldier wears, drinks and gathers."""
    return {"format": "lionengine.items", "version": 1,
            "comment": "Items of Grim Hollow: damage is dealt by a blow or a shot, effort is the endurance a swing "
                       "costs, swing is its duration in seconds, reload is the rest after a shot in seconds, ammo "
                       "is the id of the item a bow or a crossbow shoots, armor weakens the blows taken, heal and "
                       "vigor are given back by a flask.",
            "qualities": [{"id": "common", "name": "COMMON", "color": hexa(BONE)},
                          {"id": "fine", "name": "FINE", "color": "#78AAFF"},
                          {"id": "rare", "name": "RARE", "color": hexa(GOLD)}],
            "attributes": [{"id": "damage", "label": "DAMAGE", "color": "#FF8A50"},
                           {"id": "effort", "label": "EFFORT", "color": hexa(DRAUGHT_LIGHT)},
                           {"id": "swing", "label": "SWING TIME", "color": "#E4DCC4"},
                           {"id": "reload", "label": "RELOAD", "color": "#E4DCC4"},
                           {"id": "ammo", "label": "SHOOTS", "color": hexa(GOLD)},
                           {"id": "armor", "label": "ARMOR", "color": "#8CC4FF"},
                           {"id": "heal", "label": "HEALTH", "color": hexa(POTION_LIGHT)},
                           {"id": "vigor", "label": "ENDURANCE", "color": hexa(DRAUGHT_LIGHT)}],
            "descriptionColor": "#9A9488",
            "items": [
                item(RUSTY_SWORD, "Rusty sword", "weapon", 1, 3, "common",
                     {"damage": 12, "effort": 10, "swing": 0.3}, "Pitted by years in the mud, it still bites."),
                item(IRON_SWORD, "Iron sword", "weapon", 1, 3, "fine", {"damage": 18, "effort": 12, "swing": 0.26},
                     "A soldier's blade, kept keen."),
                item(BATTLE_AXE, "Battle axe", "weapon", 2, 3, "fine", {"damage": 30, "effort": 20, "swing": 0.5},
                     "It cleaves bone, and tires the arm."),
                item(WOODEN_SHIELD, "Wooden shield", "shield", 2, 2, "common", {"armor": 2},
                     "Split boards bound with iron."),
                item(IRON_SHIELD, "Iron shield", "shield", 2, 2, "fine", {"armor": 4},
                     "It bears the arms of a fallen house."),
                item(LEATHER_ARMOR, "Leather armor", "armor", 2, 3, "common", {"armor": 3},
                     "Boiled hide, stiff with old sweat."),
                item(CHAIN_MAIL, "Chain mail", "armor", 2, 3, "rare", {"armor": 6},
                     "Ten thousand rings against the dark."),
                item(IRON_HELM, "Iron helm", "head", 2, 2, "fine", {"armor": 2},
                     "Dented, yet it holds."),
                item(HEALTH_POTION, "Health potion", "potion", 1, 1, "common", {"heal": 40},
                     "Bitter red, it closes wounds.", 5),
                item(STAMINA_DRAUGHT, "Stamina draught", "potion", 1, 1, "common", {"vigor": 70},
                     "Green and sharp, it gives breath back.", 5),
                item(GOLD_ITEM, "Gold", "treasure", 1, 1, "common", None, "Coins of a dead kingdom.", 999),
                item(BONE_ITEM, "Old bone", "junk", 1, 1, "common", None, "Someone's. Of no use to anyone now.", 10),
                item(HATCHET, "Hatchet", "weapon", 1, 3, "common", {"damage": 22, "effort": 15, "swing": 0.44},
                     "A woodcutter's tool, heavy enough for skulls."),
                item(GREAT_AXE, "Great axe", "weapon", 2, 3, "rare", {"damage": 42, "effort": 26, "swing": 0.58},
                     "Slow as a falling tree, and as final."),
                item(SHORT_BOW, "Short bow", "weapon", 1, 3, "fine",
                     {"damage": 13, "effort": 6, "swing": 0.24, "reload": 0.2, "ammo": ARROW},
                     "Quick to draw. It stings from afar."),
                item(CROSSBOW, "Crossbow", "weapon", 2, 2, "rare",
                     {"damage": 34, "effort": 9, "swing": 0.2, "reload": 1.2, "ammo": BOLT},
                     "Long to span. Its bolt goes through mail."),
                item(ARROW, "Arrow", "ammo", 1, 1, "common", None, "Ash shafts, grey goose feathers.", 40),
                item(BOLT, "Bolt", "ammo", 1, 1, "common", None, "Short, thick and square-headed.", 30)]}


def panels():
    """The panel layouts: the backpack with its equipment slots, the belt and the bag button."""
    def area(identifier, box):
        return {"id": identifier, "x": box[0], "y": box[1], "width": box[2], "height": box[3]}
    def grid(identifier, x, y):
        return {"id": identifier, "x": x, "y": y, "cellWidth": SLOT, "cellHeight": SLOT, "cell": "inventory/cell.png"}
    backpack = {"format": "lionengine.panel", "version": 1,
                "comment": "Backpack of Grim Hollow: four equipment slots, 8 by 5 cells of 24 pixels, two buttons.",
                "width": BACKPACK_WIDTH, "height": BACKPACK_HEIGHT, "background": "inventory/backpack_panel.png",
                "grids": [grid("backpack", *BACKPACK_GRID)],
                "slots": [area(name, box) for name, box in SLOTS.items()],
                "buttons": [area(name, box) for name, box in BUTTONS.items()]}
    belt = {"format": "lionengine.panel", "version": 1,
            "comment": "Belt of Grim Hollow: four cells for the flasks, always shown.",
            "width": BELT_WIDTH, "height": BELT_HEIGHT, "background": "inventory/belt_panel.png",
            "grids": [grid("belt", 8, 8)]}
    button_panel = {"format": "lionengine.panel", "version": 1,
                    "comment": "The button that opens and closes the backpack.",
                    "width": 28, "height": 28, "background": "inventory/bag_panel.png",
                    "buttons": [area("bag", (0, 0, 28, 28))]}
    return {"backpack_panel.json": backpack, "belt_panel.json": belt, "bag_panel.json": button_panel}


def plain_sheet(image, cell_width, cell_height, comment):
    """The definition of a sheet without animation."""
    return {"format": "lionengine.sheet", "version": 1, "comment": comment, "image": "images/" + image,
            "cellWidth": cell_width, "cellHeight": cell_height}


def write_json(folder, name, value):
    """Writes a definition file."""
    with open(os.path.join(folder, name), "w", encoding="utf-8", newline="\n") as out:
        json.dump(value, out, indent=2)
        out.write("\n")


def provenance(folder, comment, music=False, lit=False, date=None):
    """Writes the provenance record of a folder. lit: its files hold pictures lit by shading.py, or the shades of
    such pictures (the templates of the sheet definitions), last drawn at the date of the lit art. date: the date of
    the last change of the files of the folder, when later than that."""
    tool = "Python 3 with Pillow 13.0.0"
    if music:
        tool += ", and ffmpeg 6.1.1 with libvorbis for music.ogg"
    tool += ": lionengine-showcase/src/assets/generate-hollow-assets.py"
    if lit:
        tool += " with shading.py of the same folder"
    write_json(folder, "provenance.json", {
        "format": "lionengine.provenance", "version": 1, "source": "generated", "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": tool + ", deterministic (fixed seeds)",
        "model": "none: drawn, laid out and synthesized by the script, no generative image or audio model, no "
                 "third-party material; the script itself was written with an AI coding agent",
        "date": date or ("2026-12-06" if lit else "2026-12-05"),
        "comment": comment + " Run the script again to regenerate everything."})


# --- Sounds -----------------------------------------------------------------------------------------------------------

def write_wav(name, samples):
    """Writes mono 16-bit PCM at 22.05 kHz."""
    with wave.open(os.path.join(SOUNDS, name), "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(b"".join(struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32000)) for s in samples))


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


def sounds():
    """Effects: swing, blow, hurt, death of a monster, item dropped, picked up, gold, equip, drink, backpack opened and
    closed, out of breath, refusal, growl, start, victory, defeat, menu, shot, barrel broken and burn."""
    write_wav("swing.wav", smooth(mix((0.0, note(0, 0.16, "noise", 5.0, 0.6, attack=0.03)),
                                      (0.0, sweep(700, 220, 0.16, "sine", 4.0, 0.12))), 0.55))
    write_wav("hit.wav", mix((0.0, sweep(190, 60, 0.14, "square", 5.0, 0.6)),
                             (0.0, smooth(note(0, 0.1, "noise", 9.0, 0.6), 0.4)),
                             (0.01, note(1400, 0.05, "square", 12.0, 0.1, duty=0.25))))
    write_wav("hurt.wav", mix((0.0, sweep(320, 110, 0.3, "square", 3.0, 0.5, wobble=0.1)),
                              (0.0, smooth(note(0, 0.12, "noise", 8.0, 0.4), 0.5))))
    write_wav("slain.wav", mix((0.0, sweep(240, 50, 0.45, "square", 3.0, 0.45, wobble=0.06)),
                               (0.05, smooth(note(0, 0.35, "noise", 5.0, 0.35), 0.7)),
                               (0.18, note(hertz(-17), 0.3, "triangle", 4.0, 0.35))))
    write_wav("drop.wav", mix((0.0, sweep(260, 120, 0.09, "sine", 6.0, 0.6)),
                              (0.07, smooth(note(0, 0.06, "noise", 10.0, 0.35), 0.5)),
                              (0.1, sweep(180, 90, 0.07, "sine", 8.0, 0.35))))
    write_wav("pickup.wav", mix(*melody([(-5, 1), (2, 1), (7, 2)], 0.05, "triangle", 3.0, 0.5)))
    write_wav("gold.wav", mix(*melody([(19, 1), (26, 1), (24, 1), (31, 3)], 0.04, "square", 5.0, 0.22, duty=0.25),
                              (0.0, note(hertz(31) * 2.76, 0.2, "sine", 8.0, 0.08))))
    write_wav("equip.wav", mix((0.0, smooth(note(0, 0.08, "noise", 8.0, 0.5), 0.3)),
                               (0.02, note(2100, 0.18, "sine", 9.0, 0.2)),
                               (0.02, note(3170, 0.14, "sine", 11.0, 0.1)),
                               (0.06, sweep(150, 90, 0.08, "sine", 7.0, 0.4))))
    write_wav("drink.wav", mix(*[(0.09 * index, sweep(260 + 60 * index, 520 + 90 * index, 0.07, "sine", 4.0, 0.45))
                                 for index in range(3)],
                               (0.3, note(hertz(7), 0.25, "triangle", 5.0, 0.3))))
    write_wav("open.wav", mix((0.0, smooth(note(0, 0.12, "noise", 4.0, 0.5, attack=0.04), 0.75)),
                              (0.06, sweep(180, 300, 0.1, "sine", 5.0, 0.3))))
    write_wav("close.wav", mix((0.0, smooth(note(0, 0.1, "noise", 6.0, 0.5, attack=0.02), 0.75)),
                               (0.03, sweep(280, 150, 0.1, "sine", 6.0, 0.35))))
    write_wav("tired.wav", mix((0.0, smooth(note(0, 0.3, "noise", 3.0, 0.5, attack=0.1), 0.85)),
                               (0.0, sweep(200, 140, 0.3, "sine", 3.0, 0.2))))
    write_wav("refuse.wav", mix(*melody([(-14, 1), (-15, 2)], 0.07, "square", 4.0, 0.3, duty=0.5)))
    write_wav("growl.wav", smooth(mix((0.0, sweep(110, 70, 0.4, "square", 2.0, 0.6, wobble=0.25)),
                                      (0.0, note(0, 0.4, "noise", 3.0, 0.25, attack=0.05))), 0.6))
    start = [(-19, 2), (-12, 2), (-7, 2), (-4, 6)]
    write_wav("start.wav", mix(*melody(start, 0.11, "triangle", 2.0, 0.5),
                               *melody([(-31, 12)], 0.11, "square", 1.0, 0.18, duty=0.5)))
    victory = [(-7, 2), (-4, 2), (0, 2), (5, 3), (3, 1), (5, 8)]
    write_wav("victory.wav", mix(*melody(victory, 0.12, "triangle", 1.6, 0.5),
                                 *melody([(-19, 6), (-14, 4), (-19, 8)], 0.12, "square", 1.0, 0.16, duty=0.5),
                                 (0.84, note(hertz(17), 1.2, "sine", 3.0, 0.15))))
    defeat = [(5, 3), (3, 3), (0, 3), (-2, 3), (-7, 4), (-19, 10)]
    write_wav("defeat.wav", mix(*melody(defeat, 0.15, "triangle", 1.4, 0.5),
                                *melody([(-31, 12), (-33, 14)], 0.15, "square", 0.9, 0.2, duty=0.5),
                                (1.9, smooth(note(0, 1.6, "noise", 2.5, 0.3, attack=0.3), 0.9))))
    write_wav("menu.wav", mix((0.0, note(hertz(-7), 0.05, "triangle", 8.0, 0.5)),
                              (0.0, note(2400, 0.03, "sine", 14.0, 0.12))))
    write_wav("shoot.wav", mix((0.0, sweep(520, 190, 0.14, "triangle", 7.0, 0.55)),
                               (0.0, smooth(note(0, 0.05, "noise", 14.0, 0.4), 0.3)),
                               (0.03, smooth(note(0, 0.16, "noise", 6.0, 0.25, attack=0.02), 0.6))))
    write_wav("break.wav", mix((0.0, smooth(note(0, 0.22, "noise", 5.0, 0.7), 0.55)),
                               (0.0, sweep(160, 55, 0.2, "square", 5.0, 0.4)),
                               (0.07, smooth(note(0, 0.12, "noise", 9.0, 0.5), 0.35)),
                               (0.16, smooth(note(0, 0.2, "noise", 6.0, 0.35), 0.7)),
                               (0.2, note(1900, 0.12, "sine", 12.0, 0.08))))
    write_wav("burn.wav", mix((0.0, note(0, 0.3, "noise", 4.0, 0.4, attack=0.03)),
                              (0.0, sweep(900, 300, 0.25, "sine", 5.0, 0.12)),
                              (0.02, sweep(260, 120, 0.22, "square", 4.0, 0.25, wobble=0.1))))
    ambience()


def ambience():
    """The sounds of the weather and of the fires: each a few seconds long, fading in and out so that the game can
    play it again over its own end."""
    def faded(samples, edge):
        count = int(edge * RATE)
        for i in range(count):
            samples[i] *= i / count
            samples[len(samples) - 1 - i] *= i / count
        return samples

    rng = random.Random(505)
    rain, low = [], 0.0
    for i in range(int(3.2 * RATE)):
        white = rng.uniform(-1.0, 1.0)
        low = low * 0.72 + white * 0.28
        patter = 0.6 + 0.4 * math.sin(math.tau * 0.9 * i / RATE) * math.sin(math.tau * 2.3 * i / RATE)
        rain.append((white - low) * 0.2 * patter + low * 0.06)
    write_wav("rain.wav", faded(rain, 0.5))

    thunder, low, lower = [], 0.0, 0.0
    for i in range(int(2.8 * RATE)):
        t = i / RATE
        white = rng.uniform(-1.0, 1.0)
        low = low * 0.96 + white * 0.04
        lower = lower * 0.992 + white * 0.008
        crack = math.exp(-18.0 * t) * white * 0.5
        roll = (0.6 + 0.4 * math.sin(math.tau * 3.1 * t + 1.0)) * math.exp(-1.3 * t)
        thunder.append(crack + low * 3.2 * roll + lower * 9.0 * math.exp(-0.9 * t))
    peak = max(abs(value) for value in thunder)
    write_wav("thunder.wav", faded([value / peak * 0.95 for value in thunder], 0.02))

    wind, low = [], 0.0
    for i in range(int(2.6 * RATE)):
        t = i / RATE
        white = rng.uniform(-1.0, 1.0)
        weight = 0.93 + 0.05 * math.sin(math.tau * 0.4 * t)
        low = low * weight + white * (1.0 - weight)
        wind.append(low * 1.6 * math.sin(math.pi * t / 2.6) ** 2)
    write_wav("wind.wav", faded(wind, 0.1))

    fire, low = [], 0.0
    pops = sorted(rng.uniform(0.05, 1.5) for _ in range(14))
    for i in range(int(1.7 * RATE)):
        t = i / RATE
        white = rng.uniform(-1.0, 1.0)
        low = low * 0.9 + white * 0.1
        value = low * 0.5 * (0.7 + 0.3 * math.sin(math.tau * 5.0 * t))
        for pop in pops:
            if 0.0 <= t - pop < 0.03:
                value += white * 0.8 * math.exp(-160.0 * (t - pop))
        fire.append(value)
    write_wav("fire.wav", faded(fire, 0.2))


# Each bar: the root of its chord in semitones from A4, minor or major third, and the notes of the bell as
# (beat, semitone) pairs.
BARS = [(-31, 3, [(0.0, 5), (2.5, 8)]),
        (-31, 3, [(1.0, 0), (3.0, -2)]),
        (-35, 4, [(0.0, 1), (2.0, 5)]),
        (-36, 4, [(0.5, 4), (3.0, 1)]),
        (-31, 3, [(0.0, 5), (1.5, 8), (3.0, 12)]),
        (-28, 4, [(1.0, 8), (2.5, 5)]),
        (-38, 3, [(0.0, 3), (2.0, 7)]),
        (-36, 4, [(0.0, 4), (3.5, 1)]),
        (-31, 3, [(1.0, 12), (2.0, 8), (3.0, 5)]),
        (-35, 4, [(0.0, 10), (2.5, 5)]),
        (-38, 3, [(0.5, 7), (2.0, 3)]),
        (-36, 4, [(0.0, 1), (2.0, -3)])]


def music():
    """A slow loop in D minor at 66 beats per minute: a drone, dark chords swelling under a sparse bell, a far drum
    and the wind. 12 bars, Dm Dm Bb A, Dm F Gm A, Dm Bb Gm A; the tails of the last bar ring over the first, so the
    loop has no seam. Written to WAV, then encoded to OGG Vorbis by ffmpeg."""
    beat = 60.0 / 66.0
    bar = 4 * beat
    total = int(len(BARS) * bar * RATE)
    out = [0.0] * total

    def add(start, samples):
        offset = int(start * RATE)
        for i, value in enumerate(samples):
            out[(offset + i) % total] += value

    def swell(frequency, seconds, volume, detune=0.0):
        count = int(seconds * RATE)
        rise, fall = int(0.9 * RATE), int(1.4 * RATE)
        samples = []
        for i in range(count):
            envelope = min(1.0, i / rise, (count - i) / fall)
            t = i / RATE
            value = (math.sin(math.tau * frequency * t) + math.sin(math.tau * frequency * (1.0 + detune) * t)
                     + 0.3 * math.sin(math.tau * frequency * 2.0 * t))
            samples.append(value * envelope * envelope * volume)
        return samples

    def bell(frequency, volume):
        count = int(3.2 * RATE)
        samples = []
        for i in range(count):
            t = i / RATE
            value = (math.sin(math.tau * frequency * t) * math.exp(-1.6 * t)
                     + 0.5 * math.sin(math.tau * frequency * 2.76 * t) * math.exp(-3.5 * t)
                     + 0.25 * math.sin(math.tau * frequency * 5.4 * t) * math.exp(-6.0 * t))
            samples.append(value * min(1.0, i / 40.0) * volume)
        return samples

    for index, (root, third, bells) in enumerate(BARS):
        start = index * bar
        add(start, swell(hertz(root), bar + 1.4, 0.2, 0.004))
        add(start, swell(hertz(root + 7), bar + 1.4, 0.09, 0.003))
        for interval in (12, 12 + third, 19):
            add(start + 0.2, swell(hertz(root + interval), bar + 1.2, 0.055, 0.006))
        add(start, sweep(78, 38, 0.5, "sine", 5.0, 0.55))
        add(start + 0.02, smooth(note(0, 0.25, "noise", 7.0, 0.25), 0.9))
        if index % 2 == 1:
            add(start + 2.5 * beat, sweep(64, 36, 0.4, "sine", 6.0, 0.3))
            add(start + 3.0 * beat, sweep(64, 36, 0.4, "sine", 6.0, 0.22))
        for when, semitone in bells:
            add(start + when * beat, bell(hertz(semitone), 0.16))
            add(start + when * beat + 0.75 * beat, bell(hertz(semitone), 0.05))
    rng = random.Random(77)
    wind, value = [], 0.0
    for i in range(total):
        value = value * 0.985 + rng.uniform(-1.0, 1.0) * 0.015
        gust = 0.55 + 0.45 * math.sin(math.tau * 3 * i / total) * math.sin(math.tau * 7 * i / total)
        wind.append(value * gust * 2.2)
    edge = int(0.5 * RATE)
    for i in range(edge):
        wind[i] *= i / edge
        wind[total - 1 - i] *= i / edge
    add(0.0, wind)
    peak = max(abs(value) for value in out)
    out = [value / peak * 0.9 for value in out]
    temporary = os.path.join(SOUNDS, "music-source.wav")
    write_wav("music-source.wav", out)
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", temporary, "-c:a", "libvorbis", "-q:a", "3",
                    "-bitexact", "-map_metadata", "-1", os.path.join(SOUNDS, "music.ogg")], check=True)
    os.remove(temporary)


def main():
    for folder in (IMAGES, SHEETS, LEVELS, INVENTORY, SOUNDS):
        os.makedirs(folder, exist_ok=True)
    tileset = tiles()
    tileset.save(os.path.join(IMAGES, "tiles.png"))
    font().save(os.path.join(IMAGES, "font.png"))
    character(SOLDIER, BODY).save(os.path.join(IMAGES, "soldier.png"))
    for part, styles in WORN:
        for style in styles:
            character(SOLDIER, part, style).save(os.path.join(IMAGES, "worn_" + style + ".png"))
    for kind in (SKELETON, GOBLIN_KIND):
        character(kind).save(os.path.join(IMAGES, kind + ".png"))
    troll_image().save(os.path.join(IMAGES, "troll.png"))
    trees().save(os.path.join(IMAGES, "trees.png"))
    props().save(os.path.join(IMAGES, "props.png"))
    fires().save(os.path.join(IMAGES, "fire.png"))
    shadows().save(os.path.join(IMAGES, "shadows.png"))
    effects().save(os.path.join(IMAGES, "effects.png"))
    item_images = item_icons()
    loot(item_images).save(os.path.join(IMAGES, "loot.png"))
    icons().save(os.path.join(IMAGES, "icons.png"))
    cursor().save(os.path.join(IMAGES, "cursor.png"))
    bars().save(os.path.join(IMAGES, "gauge.png"))
    title().save(os.path.join(IMAGES, "title.png"))
    backdrop().convert("RGB").save(os.path.join(IMAGES, "backdrop.png"))
    canvas(4, color=WHITE).save(os.path.join(IMAGES, "white.png"))
    provenance(IMAGES, "Images of the Grim Hollow showcase game (ADR-0183, ADR-0188): tiles (each water tile in the "
                       "four frames of its shimmer, ADR-0268; the variants of the grounds and the upright parts of "
                       "the props, ADR-0313), the soldier and what it wears (one sheet per item, laid out as the "
                       "soldier), skeleton, goblin, troll, trees, barrel, fire, shadows, effects, items on the "
                       "ground, display icons, cursor, title, menu picture and font, drawn part by part and lit "
                       "from the top left, each part dropping its shadow. The font reuses the 5 by 7 glyphs of the "
                       "Neon Rally script with a dark outline.",
               lit=True, date="2026-12-10")

    write_json(SHEETS, "soldier.json", character_sheet(
        SOLDIER, "The soldier, bare: eight views in 48 by 48 cells, then one row for the fall. The "
                 "images worn_<item>.png share this layout and are drawn over or under it."))
    write_json(SHEETS, "troll.json", character_sheet(
        TROLL_KIND, "The troll, laid out as the soldier in cells of 64 by 64 pixels.", None, BIG,
        (BIG_CENTER, BIG_FEET), 0.16))
    for name, definition in prop_sheets().items():
        write_json(SHEETS, name, definition)
    write_json(SHEETS, "skeleton.json", character_sheet(
        SKELETON, "The skeleton, laid out as the soldier; the template knight maps its rags and bones to armor.",
        SKELETON_TEMPLATES))
    write_json(SHEETS, "goblin.json", character_sheet(
        GOBLIN_KIND, "The goblin, laid out as the soldier; the template brute maps its three skin colors.",
        GOBLIN_TEMPLATES))
    write_json(SHEETS, "effects.json", effects_sheet())
    write_json(SHEETS, "loot.json", plain_sheet("loot.png", LOOT, LOOT,
                                                "The items on the ground, in the order of the catalog."))
    write_json(SHEETS, "icons.json", plain_sheet("icons.png", 16, 16,
                                                 "Display icons: heart, bolt, clock, skull, coin, bag."))
    write_json(SHEETS, "cursor.json", plain_sheet("cursor.png", 16, 16,
                                                  "The cursor: the steel arrow, then the sight over a monster."))
    write_json(SHEETS, "font.json", plain_sheet("font.png", 8, 10,
                                                "The font: 16 columns by 6 rows of 8 by 10 pixels, the characters "
                                                "of GameText.CHARACTERS in order."))
    provenance(SHEETS, "Sheet definitions of the Grim Hollow showcase game (ADR-0183, ADR-0188); the templates of "
                       "the skeleton and the goblin list every light level of the colors they map.", lit=True,
               date="2026-12-10")

    level = build_level()
    write_json(LEVELS, "hollow.tmj", level_map(level))
    write_json(LEVELS, "hollow.tsj", level_tileset())
    write_json(LEVELS, RULES_FILE, level_rules())
    provenance(LEVELS, "The level of the Grim Hollow showcase game (ADR-0182, ADR-0183, ADR-0188): a hollow of 80 by "
                       "60 tiles ringed by mountains, in three tile layers (ground, things, tops) and one object "
                       "layer (start, monsters, lairs, and the props: trees, barrels and fires), openable in Tiled "
                       "1.10 and later; the water tiles of its tileset are animated and half of the crests of the "
                       "cliffs are placed mirrored by the flip flag of Tiled (ADR-0268); its grounds mix the "
                       "variants of their tiles (ADR-0313); the script checks that every monster and lair can be "
                       "reached from the start. The tileset names the auto-tiling rules of its terrains, "
                       "hollow.autotile, which shape the banks of the water and the borders of the dirt and the ash "
                       "(ADR-0320).", date="2026-12-10")
    if "--picture" in sys.argv:
        level_picture(level, tileset).save(sys.argv[sys.argv.index("--picture") + 1])

    for name, image in item_images.items():
        image.save(os.path.join(INVENTORY, name + ".png"))
    backpack_panel().save(os.path.join(INVENTORY, "backpack_panel.png"))
    belt_panel().save(os.path.join(INVENTORY, "belt_panel.png"))
    bag_panel().save(os.path.join(INVENTORY, "bag_panel.png"))
    cell().save(os.path.join(INVENTORY, "cell.png"))
    write_json(INVENTORY, "items.json", catalog())
    for name, layout in panels().items():
        write_json(INVENTORY, name, layout)
    provenance(INVENTORY, "Item catalog, panel layouts, item icons and panel pictures of the Grim Hollow showcase "
                          "game (ADR-0183, ADR-0188); the icons and the panels are lit from the top left as the "
                          "sprites are.", lit=True)

    sounds()
    music()
    provenance(SOUNDS, "Sound effects, weather and fire sounds and music of the Grim Hollow showcase game (ADR-0183, "
                       "ADR-0188). The tone shapes come from the Pearl Puff script.", True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
