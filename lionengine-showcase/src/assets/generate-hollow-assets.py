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
soldier, the skeleton and the goblin face down, right and up; the skeleton and the goblin are drawn with exact body
colors, which the templates "knight" and "brute" of their sheet definitions map to other colors: no anti-aliasing may
blend them. The 5 by 7 glyphs of the font come from the Neon Rally script of the same folder, given a dark outline
here; the tone shapes come from the Pearl Puff script.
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


def load(name):
    """Loads another generator script of this folder as a module."""
    spec = importlib.util.spec_from_file_location(name.replace("-", "_"), os.path.join(HERE, name))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


RALLY = load("generate-assets.py")
REEF = load("generate-reef-assets.py")
note, sweep, mix, melody = REEF.note, REEF.sweep, REEF.mix, REEF.melody


def canvas(width, height=None, color=CLEAR):
    """A new image, transparent by default."""
    return Image.new("RGBA", (width, height or width), color)


def sheet(columns, rows, width=CELL, height=None):
    """A transparent sheet."""
    return canvas(columns * width, rows * (height or width))


def paste(target, cell, image, columns):
    """Pastes an image into a cell of a sheet."""
    target.alpha_composite(image, ((cell % columns) * image.width, (cell // columns) * image.height))


def outlined(image, color=OUTLINE):
    """Adds a one-pixel outline around the opaque pixels of an image."""
    source = image.load()
    result = image.copy()
    pixels = result.load()
    for y in range(image.height):
        for x in range(image.width):
            if source[x, y][3] == 0:
                for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < image.width and 0 <= ny < image.height and source[nx, ny][3] != 0:
                        pixels[x, y] = color
                        break
    return result


def speckle(image, seed, colors, density, box=None):
    """Scatters single pixels of given colors over the opaque pixels of an image."""
    rng = random.Random(seed)
    pixels = image.load()
    left, top, right, bottom = box or (0, 0, image.width, image.height)
    for y in range(top, bottom):
        for x in range(left, right):
            if pixels[x, y][3] != 0 and rng.random() < density:
                pixels[x, y] = rng.choice(colors)
    return image


def shade(color, factor):
    """A color made darker (below 1) or lighter (above 1)."""
    return tuple(max(0, min(255, int(c * factor))) for c in color[:3]) + (color[3],)


def font():
    """Font sheet: 16 columns by 4 rows of 8 by 10 cells, characters 32 to 95: white glyphs fading to a pale bone
    color, with a near-black outline; tinted by the game."""
    glyphs = RALLY.FONT
    image = sheet(16, 4, 8, 10)
    pixels = image.load()
    for index in range(64):
        rows = glyphs[chr(32 + index)].split(" ")
        lit = set()
        for y, row in enumerate(rows):
            for x, value in enumerate(row):
                if value == "#":
                    lit.add((x + 1, y + 1))
        left, top = (index % 16) * 8, (index // 16) * 10
        for x, y in lit:
            for dx in (-1, 0, 1):
                for dy in (-1, 0, 1, 2):
                    px, py = x + dx, y + dy
                    if (px, py) not in lit and 0 <= px < 8 and 0 <= py < 10:
                        pixels[left + px, top + py] = OUTLINE
        for x, y in lit:
            level = 255 - (y - 1) * 6
            pixels[left + x, top + y] = (255, level, level - 14, 255)
    return image


# --- Tiles ----------------------------------------------------------------------------------------------------------

def grass_tile(seed):
    """Grass: dark moss with darker and lighter specks and a few blades."""
    image = canvas(TILE, color=GRASS)
    speckle(image, seed, [GRASS_DARK, GRASS_DARK, GRASS_LIGHT], 0.22)
    rng = random.Random(seed * 7 + 1)
    pixels = image.load()
    for _ in range(5 + seed % 3):
        x, y = rng.randrange(1, TILE - 1), rng.randrange(3, TILE - 1)
        blade = GRASS_DRY if rng.random() < 0.25 else GRASS_LIGHT
        pixels[x, y] = blade
        pixels[x, y - 1] = blade
        if rng.random() < 0.5:
            pixels[x + 1, y - 2] = blade
    return image


def dirt_tile(seed):
    """Dirt: brown earth with pebbles."""
    image = canvas(TILE, color=DIRT)
    speckle(image, seed, [DIRT_DARK, DIRT_DARK, DIRT_LIGHT], 0.2)
    rng = random.Random(seed * 13 + 5)
    draw = ImageDraw.Draw(image)
    for _ in range(3):
        x, y = rng.randrange(2, TILE - 4), rng.randrange(2, TILE - 4)
        draw.rectangle([x, y, x + 1, y + 1], fill=STONE_DARK)
        draw.point((x, y), fill=STONE)
    return image


def ash_tile(seed):
    """Scorched earth: ash with rare embers."""
    image = canvas(TILE, color=ASH)
    speckle(image, seed, [ASH_DARK, ASH_DARK, ASH_LIGHT], 0.24)
    speckle(image, seed + 99, [EMBER], 0.006)
    return image


def edged(base, mask, seed):
    """A ground tile whose sides join the grass: bit 0 north, 1 east, 2 south, 3 west set when grass lies there."""
    image = base.copy()
    grass = grass_tile(seed % 4).load()
    pixels = image.load()
    rng = random.Random(seed)
    depth = [[3 + rng.randrange(4) for _ in range(TILE)] for _ in range(4)]
    for y in range(TILE):
        for x in range(TILE):
            near = ((mask & 1 and y < depth[0][x]) or (mask & 2 and TILE - 1 - x < depth[1][y])
                    or (mask & 4 and TILE - 1 - y < depth[2][x]) or (mask & 8 and x < depth[3][y]))
            if near:
                pixels[x, y] = grass[x, y]
    return image


def planks_tile():
    """A floor of old boards, one of them broken."""
    image = canvas(TILE, color=WOOD)
    draw = ImageDraw.Draw(image)
    speckle(image, 31, [WOOD_DARK, WOOD_LIGHT], 0.12)
    for y in (0, 8, 16, 24):
        draw.line([(0, y), (TILE - 1, y)], fill=WOOD_DARK)
        draw.line([(0, y + 1), (TILE - 1, y + 1)], fill=WOOD_LIGHT)
    for x, y in ((10, 1), (22, 9), (6, 17), (27, 25)):
        draw.line([(x, y), (x, y + 6)], fill=WOOD_DARK)
        draw.point((x + 2, y + 3), fill=BARK_DARK)
    draw.polygon([(14, 18), (20, 17), (22, 22), (16, 23)], fill=ASH_DARK)
    return image


def furrows_tile():
    """A burnt field: dark soil in ridges."""
    image = canvas(TILE, color=(60, 50, 44, 255))
    draw = ImageDraw.Draw(image)
    for y in range(2, TILE, 8):
        draw.rectangle([0, y, TILE - 1, y + 2], fill=(44, 38, 38, 255))
        draw.line([(0, y + 4), (TILE - 1, y + 4)], fill=(78, 64, 52, 255))
    speckle(image, 77, [ASH_DARK, ASH_LIGHT, (70, 58, 48, 255)], 0.14)
    return image


def cobble_tile():
    """Old paving stones in the dirt."""
    image = dirt_tile(3)
    draw = ImageDraw.Draw(image)
    rng = random.Random(41)
    for y in range(1, TILE - 6, 10):
        for x in range(1 + (y // 10 % 2) * 5, TILE - 8, 11):
            w, h = 7 + rng.randrange(3), 6 + rng.randrange(2)
            draw.rectangle([x, y, x + w, y + h], fill=STONE_DARK)
            draw.rectangle([x, y, x + w - 1, y + h - 1], fill=STONE)
            draw.line([(x, y), (x + w - 2, y)], fill=STONE_LIGHT)
    return image


def trunk_tile(dead):
    """The foot of a tree: its trunk and roots, and the bottom of its top when alive."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    draw.ellipse([5, 22, 27, 31], fill=(24, 30, 26, 110))
    draw.rectangle([13, 4, 19, 27], fill=BARK)
    draw.rectangle([13, 4, 14, 27], fill=BARK_DARK)
    draw.line([(17, 6), (17, 24)], fill=WOOD)
    draw.polygon([(13, 24), (9, 29), (13, 28)], fill=BARK_DARK)
    draw.polygon([(19, 24), (23, 29), (19, 28)], fill=BARK)
    draw.point([(15, 10), (16, 17), (15, 22)], fill=BARK_DARK)
    if dead:
        draw.line([(13, 8), (7, 2)], fill=BARK_DARK, width=2)
        draw.line([(19, 10), (26, 3)], fill=BARK, width=2)
    else:
        draw.ellipse([2, -12, 29, 9], fill=LEAF_DARK)
        draw.ellipse([5, -10, 26, 6], fill=LEAF)
        speckle(image, 5, [LEAF_LIGHT, LEAF_DARK], 0.12, (2, 0, 30, 9))
    return image


def canopy_tile(dead):
    """The top of a tree, drawn over the walkers: leaves, or bare branches."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    if dead:
        draw.line([(16, 31), (16, 14)], fill=BARK, width=3)
        draw.line([(15, 31), (15, 14)], fill=BARK_DARK)
        for start, end in (((16, 24), (6, 15)), ((16, 20), (27, 12)), ((16, 15), (10, 5)), ((16, 14), (22, 3)),
                           ((8, 17), (3, 16)), ((25, 14), (29, 16)), ((11, 7), (7, 3))):
            draw.line([start, end], fill=BARK_DARK, width=1)
        draw.line([(7, 31), (13, 26)], fill=BARK_DARK, width=2)
        draw.line([(26, 31), (19, 27)], fill=BARK, width=2)
    else:
        draw.ellipse([1, 4, 30, 40], fill=LEAF_DARK)
        draw.ellipse([3, 5, 28, 34], fill=LEAF)
        draw.ellipse([7, 7, 20, 18], fill=LEAF_LIGHT)
        draw.ellipse([10, 9, 22, 22], fill=LEAF)
        speckle(image, 9, [LEAF_LIGHT, LEAF_DARK, LEAF_DARK], 0.16)
    return image


def rock_tile(seed):
    """A rock, or two smaller ones."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    draw.ellipse([3, 20, 29, 31], fill=(20, 22, 26, 100))
    if seed == 0:
        draw.polygon([(5, 26), (7, 12), (14, 6), (23, 8), (27, 17), (26, 27), (14, 29)], fill=ROCK)
        draw.polygon([(7, 12), (14, 6), (23, 8), (18, 13), (10, 15)], fill=ROCK_LIGHT)
        draw.polygon([(18, 13), (23, 8), (27, 17), (26, 27), (20, 28)], fill=ROCK_DARK)
        draw.line([(10, 15), (12, 26)], fill=ROCK_DARK)
    else:
        draw.polygon([(3, 27), (5, 17), (11, 14), (16, 18), (16, 28)], fill=ROCK)
        draw.polygon([(5, 17), (11, 14), (16, 18), (10, 20)], fill=ROCK_LIGHT)
        draw.polygon([(16, 29), (18, 21), (24, 19), (29, 23), (28, 29)], fill=ROCK_DARK)
        draw.polygon([(18, 21), (24, 19), (29, 23), (23, 24)], fill=ROCK)
    speckle(image, 60 + seed, [ROCK_DARK, STONE], 0.06)
    return outlined(image)


def bush_tile():
    """A thorn bush."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    draw.ellipse([3, 21, 28, 31], fill=(20, 26, 22, 100))
    draw.ellipse([4, 10, 27, 29], fill=LEAF_DARK)
    draw.ellipse([7, 12, 24, 25], fill=(48, 60, 40, 255))
    rng = random.Random(15)
    for _ in range(9):
        x, y = rng.randrange(7, 25), rng.randrange(12, 26)
        draw.line([(x, y), (x + rng.choice((-2, 2)), y - 2)], fill=GRASS_DRY)
    for x, y in ((10, 16), (20, 14), (16, 22), (22, 21)):
        draw.point((x, y), fill=BLOOD)
    return image


def stump_tile():
    """A stump."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    draw.ellipse([6, 22, 26, 31], fill=(20, 24, 22, 100))
    draw.rectangle([10, 16, 22, 27], fill=BARK)
    draw.rectangle([10, 16, 12, 27], fill=BARK_DARK)
    draw.ellipse([9, 11, 23, 20], fill=WOOD_LIGHT)
    draw.ellipse([12, 13, 20, 18], fill=WOOD)
    draw.point((16, 15), fill=WOOD_DARK)
    return outlined(image)


def grave_tile(cross):
    """A gravestone, or a wooden cross."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    draw.ellipse([5, 23, 27, 31], fill=(34, 30, 30, 140))
    if cross:
        draw.rectangle([14, 6, 17, 28], fill=WOOD)
        draw.rectangle([8, 11, 23, 14], fill=WOOD)
        draw.line([(14, 6), (14, 28)], fill=WOOD_DARK)
        draw.line([(8, 14), (23, 14)], fill=WOOD_DARK)
    else:
        draw.rounded_rectangle([8, 6, 23, 28], radius=6, fill=STONE)
        draw.rectangle([8, 18, 23, 28], fill=STONE)
        draw.line([(9, 9), (9, 28)], fill=STONE_DARK)
        draw.line([(13, 13), (19, 13)], fill=STONE_DARK)
        draw.line([(16, 10), (16, 19)], fill=STONE_DARK)
        draw.line([(12, 23), (20, 23)], fill=STONE_DARK)
        draw.point([(20, 8), (21, 16), (11, 26)], fill=LEAF)
    return outlined(image)


def bricks(image, box, seed, light=STONE_LIGHT, base=STONE, dark=STONE_DARK):
    """Fills a box with stone bricks."""
    draw = ImageDraw.Draw(image)
    left, top, right, bottom = box
    draw.rectangle([left, top, right, bottom], fill=dark)
    rng = random.Random(seed)
    for row, y in enumerate(range(top, bottom + 1, 8)):
        x = left - (row % 2) * 6
        while x <= right:
            w = 10 + rng.randrange(3)
            x0, x1, y1 = max(left, x), min(right, x + w - 1), min(bottom, y + 6)
            if x1 >= x0:
                draw.rectangle([x0, y, x1, y1], fill=base)
                draw.line([(x0, y), (x1, y)], fill=light)
            x += w + 1
    return image


def wall_tile(kind):
    """A ruined wall seen from the front: whole, crumbled low, or a broken pillar."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    if kind == "whole":
        bricks(image, (0, 0, TILE - 1, TILE - 1), 21)
        speckle(image, 22, [STONE_DARK, LEAF], 0.03)
    elif kind == "low":
        bricks(image, (0, 12, TILE - 1, TILE - 1), 23)
        pixels = image.load()
        for x in range(TILE):
            for y in range(12, 12 + (3, 0, 5, 2, 6, 1, 4, 0)[x // 4]):
                pixels[x, y] = CLEAR
    else:
        draw.ellipse([4, 24, 28, 31], fill=(24, 22, 26, 110))
        bricks(image, (9, 4, 22, 29), 27)
        pixels = image.load()
        for x in range(9, 23):
            for y in range(4, 4 + (4, 1, 0, 3, 5, 2, 0)[(x - 9) // 2]):
                pixels[x, y] = CLEAR
        image = outlined(image)
    return image


def wall_top_tile(full):
    """The top of a wall, drawn over the walkers behind it: the whole cell, or its broken upper edge."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    top = 0 if full else 16
    draw.rectangle([0, top, TILE - 1, TILE - 1], fill=STONE_LIGHT)
    for y in range(top + 3, TILE, 9):
        draw.line([(0, y), (TILE - 1, y)], fill=STONE)
    for x in range(5, TILE, 11):
        draw.line([(x, top), (x, TILE - 1)], fill=STONE)
    speckle(image, 35 + top, [STONE, STONE_DARK, LEAF], 0.07)
    draw.line([(0, TILE - 1), (TILE - 1, TILE - 1)], fill=STONE_DARK)
    if not full:
        pixels = image.load()
        for x in range(TILE):
            for y in range(top, top + (2, 5, 1, 0, 4, 6, 3, 1)[x // 4]):
                pixels[x, y] = CLEAR
    return image


def fence_tile(broken):
    """A fence of stakes and rails, or its remains."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    if broken:
        draw.rectangle([4, 16, 6, 28], fill=WOOD)
        draw.line([(7, 24), (20, 28)], fill=WOOD_DARK, width=2)
        draw.line([(22, 27), (29, 26)], fill=WOOD, width=2)
    else:
        for x in (4, 15, 26):
            draw.rectangle([x, 9, x + 2, 28], fill=WOOD)
            draw.line([(x, 9), (x, 28)], fill=WOOD_DARK)
            draw.point((x + 1, 8), fill=WOOD)
        draw.rectangle([0, 13, TILE - 1, 15], fill=WOOD_LIGHT)
        draw.rectangle([0, 21, TILE - 1, 23], fill=WOOD)
        draw.line([(0, 15), (TILE - 1, 15)], fill=WOOD_DARK)
        draw.line([(0, 23), (TILE - 1, 23)], fill=WOOD_DARK)
    return outlined(image)


def rubble_tile():
    """Fallen stones, walked over."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    for x, y, w, h in ((4, 18, 7, 5), (14, 22, 6, 4), (21, 15, 6, 5), (9, 9, 5, 4), (24, 25, 4, 3), (17, 11, 3, 3)):
        draw.rectangle([x, y, x + w, y + h], fill=STONE_DARK)
        draw.rectangle([x, y, x + w - 1, y + h - 1], fill=STONE)
        draw.line([(x, y), (x + w - 2, y)], fill=STONE_LIGHT)
    return image


def bones_tile():
    """Old bones and a skull on the ground."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    draw.line([(5, 22), (15, 17)], fill=BONE_DARK, width=2)
    draw.line([(12, 25), (22, 24)], fill=BONE, width=2)
    draw.line([(18, 13), (25, 19)], fill=BONE_DARK, width=1)
    draw.ellipse([7, 8, 14, 14], fill=BONE)
    draw.rectangle([9, 13, 12, 15], fill=BONE_DARK)
    draw.point([(9, 10), (12, 10)], fill=CAVITY)
    return image


def well_tile():
    """A stone well."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    draw.ellipse([2, 22, 29, 31], fill=(22, 22, 26, 110))
    draw.ellipse([4, 8, 27, 28], fill=STONE_DARK)
    draw.ellipse([4, 6, 27, 22], fill=STONE)
    draw.ellipse([8, 9, 23, 19], fill=(22, 26, 40, 255))
    draw.arc([4, 6, 27, 22], 180, 360, fill=STONE_LIGHT)
    for x in (9, 16, 22):
        draw.line([(x, 22), (x, 27)], fill=STONE_DARK)
    return outlined(image)


def barrel_tile():
    """A barrel."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    draw.ellipse([6, 23, 26, 31], fill=(22, 22, 24, 110))
    draw.rounded_rectangle([8, 8, 23, 28], radius=4, fill=WOOD)
    draw.rectangle([8, 12, 23, 13], fill=STEEL_DARK)
    draw.rectangle([8, 22, 23, 23], fill=STEEL_DARK)
    draw.line([(12, 9), (12, 27)], fill=WOOD_DARK)
    draw.line([(19, 9), (19, 27)], fill=WOOD_DARK)
    draw.ellipse([9, 6, 22, 12], fill=WOOD_LIGHT)
    draw.ellipse([11, 7, 20, 11], fill=WOOD_DARK)
    return outlined(image)


def cart_tile():
    """A wrecked cart: a tilted bed and a wheel."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    draw.ellipse([2, 23, 29, 31], fill=(22, 22, 24, 110))
    draw.polygon([(3, 12), (27, 17), (27, 23), (3, 20)], fill=WOOD)
    draw.line([(3, 12), (27, 17)], fill=WOOD_LIGHT)
    draw.line([(3, 16), (27, 20)], fill=WOOD_DARK)
    draw.ellipse([15, 16, 28, 29], fill=WOOD_DARK)
    draw.ellipse([18, 19, 25, 26], fill=WOOD)
    draw.point((21, 22), fill=STEEL_DARK)
    draw.line([(3, 20), (1, 27)], fill=WOOD_DARK, width=2)
    return outlined(image)


def scarecrow_tile(top):
    """A scarecrow: its post, or, drawn over the walkers, its ragged arms and sack head."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    if top:
        draw.rectangle([15, 12, 17, 31], fill=WOOD)
        draw.rectangle([4, 20, 28, 22], fill=WOOD_DARK)
        draw.polygon([(9, 20), (23, 20), (22, 31), (10, 31)], fill=CRIMSON_DARK)
        draw.polygon([(4, 22), (9, 22), (6, 29)], fill=CRIMSON_DARK)
        draw.polygon([(23, 22), (28, 22), (26, 30)], fill=CRIMSON_DARK)
        draw.ellipse([11, 6, 21, 18], fill=GRASS_DRY)
        draw.point([(14, 11), (18, 11)], fill=CAVITY)
        draw.line([(14, 15), (18, 15)], fill=CAVITY)
        draw.polygon([(9, 8), (16, 1), (23, 8)], fill=WOOD_DARK)
    else:
        draw.ellipse([9, 24, 23, 31], fill=(22, 22, 24, 110))
        draw.rectangle([15, 0, 17, 28], fill=WOOD)
        draw.line([(15, 0), (15, 28)], fill=WOOD_DARK)
        draw.polygon([(10, 0), (22, 0), (21, 10), (18, 7), (15, 11), (12, 8)], fill=CRIMSON_DARK)
    return outlined(image)


def pumpkin_tile():
    """Rotten crops."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    for x, y, r, color in ((9, 20, 5, (150, 84, 36, 255)), (22, 13, 4, (112, 70, 40, 255)), (21, 25, 3, (90, 62, 40, 255))):
        draw.ellipse([x - r, y - r + 1, x + r, y + r], fill=color)
        draw.line([(x, y - r + 1), (x, y + r)], fill=shade(color, 0.7))
        draw.point((x, y - r), fill=LEAF)
    return outlined(image)


def campfire_tile():
    """The remains of a campfire."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    draw.ellipse([6, 12, 26, 28], fill=ASH_DARK)
    for x, y in ((6, 18), (10, 11), (20, 10), (25, 17), (22, 26), (11, 27)):
        draw.rectangle([x, y, x + 3, y + 3], fill=STONE)
        draw.point((x, y), fill=STONE_LIGHT)
    draw.line([(11, 22), (21, 16)], fill=BARK_DARK, width=2)
    draw.line([(12, 16), (20, 23)], fill=BARK, width=2)
    draw.point([(15, 19), (17, 20), (16, 18)], fill=EMBER)
    return image


def cliff_tile(face):
    """The rock of the mountains: its top, or its face on the south side."""
    image = canvas(TILE, color=ROCK)
    draw = ImageDraw.Draw(image)
    if face:
        draw.rectangle([0, 0, TILE - 1, 9], fill=ROCK_LIGHT)
        for x in range(0, TILE, 8):
            draw.polygon([(x, 10), (x + 4, 14 + x % 5), (x + 8, 10)], fill=ROCK_LIGHT)
            draw.line([(x + 2, 16), (x + 1, 30)], fill=ROCK_DARK)
            draw.line([(x + 6, 14), (x + 7, 31)], fill=ROCK_DARK)
        draw.rectangle([0, 27, TILE - 1, TILE - 1], fill=ROCK_DARK)
        speckle(image, 51, [ROCK_DARK, ROCK, STONE_DARK], 0.14)
    else:
        draw.rectangle([0, 0, TILE - 1, TILE - 1], fill=ROCK_LIGHT)
        draw.polygon([(0, 20), (9, 11), (17, 19), (25, 9), (31, 15), (31, 31), (0, 31)], fill=ROCK)
        draw.polygon([(9, 11), (17, 19), (12, 31), (5, 31)], fill=ROCK_DARK)
        draw.polygon([(25, 9), (31, 15), (31, 31), (24, 31)], fill=ROCK_DARK)
        draw.polygon([(7, 13), (9, 11), (11, 13)], fill=WHITE)
        draw.polygon([(23, 11), (25, 9), (27, 11)], fill=WHITE)
        speckle(image, 52, [ROCK_DARK, ROCK, STONE], 0.12)
    return image


def peak_tile():
    """The upper edge of the mountains, drawn over the walkers behind them."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    draw.polygon([(0, 31), (0, 22), (6, 13), (12, 21), (19, 9), (26, 20), (31, 16), (31, 31)], fill=ROCK_LIGHT)
    draw.polygon([(6, 13), (12, 21), (10, 31), (4, 31)], fill=ROCK)
    draw.polygon([(19, 9), (26, 20), (24, 31), (16, 31)], fill=ROCK)
    draw.polygon([(17, 12), (19, 9), (21, 12)], fill=WHITE)
    speckle(image, 53, [ROCK, ROCK_DARK], 0.1)
    return outlined(image, ROCK_DARK)


def beam_tile():
    """A fallen roof beam, drawn over the walkers under it."""
    image = canvas(TILE)
    draw = ImageDraw.Draw(image)
    draw.polygon([(0, 8), (31, 18), (31, 24), (0, 14)], fill=WOOD_DARK)
    draw.line([(0, 8), (31, 18)], fill=WOOD)
    draw.line([(0, 11), (31, 21)], fill=BARK_DARK)
    for x in (6, 17, 27):
        draw.point((x, 11 + x // 3), fill=ASH_DARK)
    return image


TILE_COLUMNS = 8
GRASS_TILES = 0
PLANKS, FURROWS, COBBLE = 4, 5, 6
DIRT_TILES = 8
ASH_TILES = 24
TRUNK, DEAD_TRUNK, ROCK_TILE, STONES, BUSH, STUMP, GRAVE, CROSS = 40, 41, 42, 43, 44, 45, 46, 47
WALL, WALL_LOW, PILLAR, FENCE, FENCE_BROKEN, RUBBLE, BONES, WELL = 48, 49, 50, 51, 52, 53, 54, 55
BARREL, CART, SCARECROW, PUMPKIN, CAMPFIRE, CLIFF, CLIFF_TOP, CLIFF_TOP_2 = 56, 57, 58, 59, 60, 61, 62, 63
CANOPY, DEAD_CANOPY, PEAK, WALL_TOP, WALL_TOP_EDGE, SCARECROW_TOP, BEAM = 64, 65, 66, 67, 68, 69, 70
TILE_COUNT = 72
SOLID = (TRUNK, DEAD_TRUNK, ROCK_TILE, STONES, BUSH, STUMP, GRAVE, CROSS, WALL, WALL_LOW, PILLAR, FENCE, WELL, BARREL,
         CART, SCARECROW, CLIFF, CLIFF_TOP, CLIFF_TOP_2, WALL_TOP)


def tiles():
    """The tileset: 8 columns by 9 rows of 32 by 32 tiles."""
    image = sheet(TILE_COLUMNS, TILE_COUNT // TILE_COLUMNS, TILE)
    drawn = {PLANKS: planks_tile(), FURROWS: furrows_tile(), COBBLE: cobble_tile(),
             TRUNK: trunk_tile(False), DEAD_TRUNK: trunk_tile(True), ROCK_TILE: rock_tile(0), STONES: rock_tile(1),
             BUSH: bush_tile(), STUMP: stump_tile(), GRAVE: grave_tile(False), CROSS: grave_tile(True),
             WALL: wall_tile("whole"), WALL_LOW: wall_tile("low"), PILLAR: wall_tile("pillar"),
             FENCE: fence_tile(False), FENCE_BROKEN: fence_tile(True), RUBBLE: rubble_tile(), BONES: bones_tile(),
             WELL: well_tile(), BARREL: barrel_tile(), CART: cart_tile(), SCARECROW: scarecrow_tile(False),
             PUMPKIN: pumpkin_tile(), CAMPFIRE: campfire_tile(), CLIFF: cliff_tile(True),
             CLIFF_TOP: cliff_tile(False), CLIFF_TOP_2: cliff_tile(False).transpose(Image.FLIP_LEFT_RIGHT),
             CANOPY: canopy_tile(False), DEAD_CANOPY: canopy_tile(True), PEAK: peak_tile(),
             WALL_TOP: wall_top_tile(True), WALL_TOP_EDGE: wall_top_tile(False),
             SCARECROW_TOP: scarecrow_tile(True), BEAM: beam_tile()}
    for variant in range(4):
        drawn[GRASS_TILES + variant] = grass_tile(variant)
    for mask in range(16):
        drawn[DIRT_TILES + mask] = edged(dirt_tile(mask), mask, 100 + mask)
        drawn[ASH_TILES + mask] = edged(ash_tile(mask), mask, 200 + mask)
    for index, tile in drawn.items():
        paste(image, index, tile, TILE_COLUMNS)
    return image


# --- Characters -----------------------------------------------------------------------------------------------------

FEET = 38
CENTER = 24
SHADOW = (14, 12, 16, 96)
DOWN, SIDE, UP = "down", "side", "up"
FACINGS = (DOWN, SIDE, UP)
SOLDIER, SKELETON, GOBLIN_KIND = "soldier", "skeleton", "goblin"
HEIGHTS = {SOLDIER: 30, SKELETON: 30, GOBLIN_KIND: 24}
# Weapon angle in degrees (0 right, 90 up) of each facing: at rest, then for the three frames of an attack.
REST = {DOWN: 105, SIDE: 32, UP: 75}
SWING = {DOWN: (150, 255, 310), SIDE: (125, 8, -42), UP: (10, 60, 112)}


def weapon(draw, kind, hand, angle, length):
    """A weapon held in a hand: a blade with its guard, or the club of the goblin."""
    radians = math.radians(angle)
    dx, dy = math.cos(radians), -math.sin(radians)
    tip = (hand[0] + dx * length, hand[1] + dy * length)
    if kind == GOBLIN_KIND:
        draw.line([hand, tip], fill=WOOD_DARK, width=2)
        head = (hand[0] + dx * (length - 2), hand[1] + dy * (length - 2))
        draw.ellipse([head[0] - 3, head[1] - 3, head[0] + 3, head[1] + 3], fill=WOOD)
        draw.point((head[0] - 1, head[1] - 1), fill=WOOD_LIGHT)
        draw.point((head[0] + 2, head[1] + 1), fill=STEEL)
    else:
        blade, edge = (STEEL_LIGHT, STEEL) if kind == SOLDIER else (STONE_LIGHT, STONE_DARK)
        draw.line([hand, tip], fill=edge, width=3)
        draw.line([hand, tip], fill=blade, width=1)
        guard = (hand[0] + dx * 3, hand[1] + dy * 3)
        draw.line([(guard[0] - dy * 3, guard[1] + dx * 3), (guard[0] + dy * 3, guard[1] - dx * 3)],
                  fill=GOLD_DARK if kind == SOLDIER else STONE_DARK, width=2)


def head(draw, kind, facing, x, top):
    """The head of a figure, its top-left corner given: a helmet, a skull, or a goblin face with its ears."""
    if kind == SOLDIER:
        draw.ellipse([x, top, x + 12, top + 11], fill=SKIN)
        draw.chord([x, top - 1, x + 12, top + 10], 180, 360, fill=STEEL)
        draw.rectangle([x, top + 4, x + 12, top + 5], fill=STEEL_DARK)
        draw.line([(x + 3, top + 1), (x + 8, top + 1)], fill=STEEL_LIGHT)
        if facing == UP:
            draw.ellipse([x, top, x + 12, top + 11], fill=STEEL)
            draw.line([(x + 6, top), (x + 6, top + 10)], fill=STEEL_DARK)
            draw.line([(x + 3, top + 2), (x + 3, top + 6)], fill=STEEL_LIGHT)
        elif facing == DOWN:
            draw.rectangle([x + 5, top + 4, x + 7, top + 8], fill=STEEL_DARK)
            draw.point([(x + 3, top + 7), (x + 9, top + 7)], fill=OUTLINE)
            draw.line([(x + 4, top + 10), (x + 8, top + 10)], fill=SKIN_DARK)
        else:
            draw.rectangle([x + 9, top + 4, x + 10, top + 8], fill=STEEL_DARK)
            draw.point((x + 8, top + 7), fill=OUTLINE)
            draw.line([(x + 7, top + 10), (x + 10, top + 10)], fill=SKIN_DARK)
    elif kind == SKELETON:
        draw.ellipse([x, top, x + 12, top + 10], fill=BONE)
        draw.rectangle([x + 3, top + 8, x + 9, top + 12], fill=BONE)
        draw.line([(x + 2, top + 1), (x + 7, top + 1)], fill=BONE_LIGHT)
        if facing == UP:
            draw.line([(x + 6, top + 2), (x + 6, top + 8)], fill=BONE_DARK)
        elif facing == DOWN:
            draw.rectangle([x + 2, top + 4, x + 4, top + 6], fill=CAVITY)
            draw.rectangle([x + 8, top + 4, x + 10, top + 6], fill=CAVITY)
            draw.point((x + 6, top + 8), fill=CAVITY)
            draw.point([(x + 4, top + 11), (x + 6, top + 11), (x + 8, top + 11)], fill=CAVITY)
        else:
            draw.rectangle([x + 7, top + 4, x + 9, top + 6], fill=CAVITY)
            draw.point((x + 11, top + 8), fill=CAVITY)
            draw.point([(x + 7, top + 11), (x + 9, top + 11)], fill=CAVITY)
    else:
        if facing == SIDE:
            draw.polygon([(x + 2, top + 4), (x - 4, top + 1), (x + 3, top + 8)], fill=GOBLIN_DARK)
        else:
            draw.polygon([(x + 1, top + 4), (x - 5, top + 1), (x + 1, top + 8)], fill=GOBLIN_DARK)
            draw.polygon([(x + 11, top + 4), (x + 17, top + 1), (x + 11, top + 8)], fill=GOBLIN_DARK)
        draw.ellipse([x, top, x + 12, top + 10], fill=GOBLIN)
        draw.line([(x + 3, top + 1), (x + 8, top + 1)], fill=GOBLIN_LIGHT)
        if facing == DOWN:
            draw.rectangle([x + 2, top + 4, x + 4, top + 5], fill=YELLOW)
            draw.rectangle([x + 8, top + 4, x + 10, top + 5], fill=YELLOW)
            draw.point([(x + 3, top + 5), (x + 9, top + 5)], fill=OUTLINE)
            draw.line([(x + 4, top + 8), (x + 8, top + 8)], fill=OUTLINE)
            draw.point([(x + 4, top + 9), (x + 8, top + 9)], fill=BONE_LIGHT)
        elif facing == SIDE:
            draw.rectangle([x + 8, top + 4, x + 10, top + 5], fill=YELLOW)
            draw.point((x + 10, top + 5), fill=OUTLINE)
            draw.polygon([(x + 12, top + 5), (x + 15, top + 7), (x + 12, top + 8)], fill=GOBLIN_DARK)
            draw.line([(x + 8, top + 8), (x + 11, top + 8)], fill=OUTLINE)
            draw.point((x + 9, top + 9), fill=BONE_LIGHT)
        else:
            draw.line([(x + 4, top + 3), (x + 8, top + 3)], fill=GOBLIN_DARK)


def torso(draw, kind, facing, box):
    """The body of a figure: a surcoat over mail, ribs under rags, or a hide."""
    left, top, right, bottom = box
    if kind == SOLDIER:
        draw.rectangle(box, fill=CRIMSON)
        draw.rectangle([left, top, left + 1, bottom], fill=CRIMSON_DARK)
        draw.rectangle([left, bottom - 2, right, bottom - 1], fill=LEATHER_DARK)
        draw.rectangle([left, top, right, top + 1], fill=STEEL)
        if facing == DOWN:
            draw.point(((left + right) // 2, bottom - 2), fill=GOLD)
            draw.line([((left + right) // 2, top + 3), ((left + right) // 2, bottom - 4)], fill=CRIMSON_DARK)
    elif kind == SKELETON:
        draw.rectangle(box, fill=RUST_DARK)
        middle = (left + right) // 2
        if facing != SIDE:
            draw.line([(middle, top), (middle, bottom)], fill=BONE)
            for y in range(top + 1, bottom - 2, 3):
                draw.line([(left + 1, y), (right - 1, y)], fill=BONE)
        else:
            for y in range(top + 1, bottom - 2, 3):
                draw.line([(left + 1, y), (right, y)], fill=BONE)
        draw.rectangle([left, bottom - 3, right, bottom], fill=RUST)
        draw.point([(left + 1, bottom), (right - 2, bottom)], fill=RUST_DARK)
        draw.rectangle([left, top, left, top + 2], fill=RUST)
        draw.rectangle([right, top, right, top + 2], fill=RUST)
    else:
        draw.rectangle(box, fill=GOBLIN)
        draw.rectangle([left, top, left + 1, bottom], fill=GOBLIN_DARK)
        draw.polygon([(left, top + 3), (right, top), (right, bottom), (left, bottom)], fill=HIDE)
        draw.rectangle([left, bottom - 1, right, bottom], fill=HIDE_DARK)
        draw.point([(left + 3, top + 5), (right - 2, top + 4)], fill=HIDE_DARK)


def limb_colors(kind):
    """The colors of the arms, the hands, the legs and the feet of a figure."""
    if kind == SOLDIER:
        return STEEL, SKIN, STEEL_DARK, BOOT
    if kind == SKELETON:
        return BONE_DARK, BONE, BONE_DARK, BONE
    return GOBLIN_DARK, GOBLIN, GOBLIN_DARK, HIDE_DARK


def shield(draw, kind, facing, x, y):
    """The shield of the soldier, on its arm."""
    if kind != SOLDIER:
        return
    if facing == SIDE:
        draw.rectangle([x - 1, y - 4, x + 1, y + 5], fill=WOOD_DARK)
        draw.line([(x + 1, y - 4), (x + 1, y + 5)], fill=STEEL)
    else:
        draw.rounded_rectangle([x - 4, y - 5, x + 4, y + 5], radius=3, fill=WOOD if facing == DOWN else WOOD_DARK)
        draw.rounded_rectangle([x - 4, y - 5, x + 4, y + 5], radius=3, outline=STEEL)
        if facing == DOWN:
            draw.rectangle([x - 1, y - 1, x + 1, y + 1], fill=GOLD_DARK)


def figure(kind, facing, pose, frame):
    """One frame of a figure standing on the bottom middle of its cell, facing down, right or up."""
    body = canvas(CELL)
    draw = ImageDraw.Draw(body)
    height = HEIGHTS[kind]
    arm, hand_color, leg, foot = limb_colors(kind)
    bob = 1 if (pose == "idle" and frame == 1) or (pose == "walk" and frame % 2 == 1) else 0
    lean = {"attack": (-1, 2, 1)[frame] if pose == "attack" else 0, "hurt": -2}.get(pose, 0)
    dx = lean if facing == SIDE else 0
    dy = lean if facing == DOWN else -lean if facing == UP else 0
    cx = CENTER + dx
    top = FEET - height + bob + dy
    hips = FEET - 9 + min(0, dy)
    lift_left = 3 if pose == "walk" and frame == 0 else 0
    lift_right = 3 if pose == "walk" and frame == 2 else 0
    angle = REST[facing] + (25 if pose == "hurt" else 0)
    length = 13 if kind != GOBLIN_KIND else 11
    raised = 0
    if pose == "attack":
        angle = SWING[facing][frame]
        length += 2 if frame == 1 else 0
        raised = (-5, -1, 2)[frame] if facing != UP else (-3, -7, -9)[frame]

    if facing == SIDE:
        stride = {0: 4, 2: -4}.get(frame, 0) if pose == "walk" else 0
        draw.rectangle([cx - 2 - stride, hips, cx + 1 - stride, FEET - 1 - (2 if stride > 0 else 0)], fill=leg)
        draw.rectangle([cx - 2 - stride, FEET - 2 - (2 if stride > 0 else 0), cx + 2 - stride,
                        FEET - 1 - (2 if stride > 0 else 0)], fill=foot)
        shield(draw, kind, facing, cx + 4, top + 16)
        draw.rectangle([cx - 2 + stride, hips, cx + 1 + stride, FEET - 1 - (2 if stride < 0 else 0)],
                       fill=shade(leg, 1.2))
        draw.rectangle([cx - 2 + stride, FEET - 2 - (2 if stride < 0 else 0), cx + 2 + stride,
                        FEET - 1 - (2 if stride < 0 else 0)], fill=foot)
        torso(draw, kind, facing, (cx - 4, top + 11, cx + 3, hips))
        head(draw, kind, facing, cx - 6, top)
        reach = 5 if pose == "attack" and frame > 0 else 1
        hand = (cx + reach + 1, top + 17 + raised)
        weapon(draw, kind, hand, angle, length)
        draw.line([(cx, top + 13), hand], fill=arm, width=3)
        draw.rectangle([hand[0] - 1, hand[1] - 1, hand[0] + 1, hand[1] + 1], fill=hand_color)
    else:
        mirror = 1 if facing == DOWN else -1
        draw.rectangle([cx - 5, hips, cx - 2, FEET - 1 - lift_left], fill=leg)
        draw.rectangle([cx + 1, hips, cx + 4, FEET - 1 - lift_right], fill=leg)
        draw.rectangle([cx - 5, FEET - 2 - lift_left, cx - 2, FEET - 1 - lift_left], fill=foot)
        draw.rectangle([cx + 1, FEET - 2 - lift_right, cx + 4, FEET - 1 - lift_right], fill=foot)
        swing = {0: 2, 2: -2}.get(frame, 0) if pose == "walk" else 0
        hand = (cx - 8 * mirror, top + 18 + raised + swing)
        other = (cx + 8 * mirror, top + 18 - swing)
        if facing == UP:
            weapon(draw, kind, hand, angle, length)
        draw.line([(cx - 6 * mirror, top + 13), hand], fill=arm, width=3)
        draw.line([(cx + 6 * mirror, top + 13), other], fill=arm, width=3)
        torso(draw, kind, facing, (cx - 6, top + 11, cx + 5, hips))
        head(draw, kind, facing, cx - 6, top)
        if facing == DOWN:
            shield(draw, kind, facing, other[0], other[1] - 1)
            weapon(draw, kind, hand, angle, length)
        else:
            shield(draw, kind, facing, other[0], other[1] - 1)
        draw.rectangle([hand[0] - 1, hand[1] - 1, hand[0] + 1, hand[1] + 1], fill=hand_color)
        if kind != SOLDIER:
            draw.rectangle([other[0] - 1, other[1] - 1, other[0] + 1, other[1] + 1], fill=hand_color)
    body = outlined(body)
    if pose == "hurt":
        pixels = body.load()
        for y in range(CELL):
            for x in range(CELL):
                if pixels[x, y][3] != 0 and pixels[x, y] != OUTLINE and (x + y) % 3 == 0:
                    pixels[x, y] = WHITE
    image = canvas(CELL)
    ImageDraw.Draw(image).ellipse([CENTER - 9, FEET - 4, CENTER + 9, FEET + 2], fill=SHADOW)
    image.alpha_composite(body)
    return image


def fallen(kind, frame):
    """One frame of a figure falling on its back: the standing figure turned by steps, then lying, then fading into
    the ground."""
    body = figure(kind, DOWN, "hurt" if frame == 0 else "idle", 0)
    clear = canvas(CELL)
    ImageDraw.Draw(clear).ellipse([CENTER - 9, FEET - 4, CENTER + 9, FEET + 2], fill=CLEAR)
    standing = canvas(CELL)
    standing.paste(body.crop((0, 0, CELL, FEET - 4)), (0, 0))
    angle = (20, 55, 90, 90)[frame]
    turned = standing.rotate(angle, resample=Image.NEAREST, center=(CENTER, FEET - 6))
    image = canvas(CELL)
    draw = ImageDraw.Draw(image)
    width = (10, 13, 16, 17)[frame]
    draw.ellipse([CENTER - width, FEET - 5, CENTER + width - 6, FEET + 2], fill=SHADOW)
    if frame == 3:
        blood = BLOOD if kind != SKELETON else BONE_DARK
        draw.ellipse([CENTER - 13, FEET - 6, CENTER + 6, FEET + 2], fill=blood[:3] + (150,))
        pixels = turned.load()
        for y in range(CELL):
            for x in range(CELL):
                if pixels[x, y][3] != 0 and pixels[x, y] != OUTLINE:
                    pixels[x, y] = shade(pixels[x, y], 0.72)
    image.alpha_composite(turned, (0, (0, 2, 4, 4)[frame]))
    return image


CHARACTER_COLUMNS = 10
POSES = (("idle", 2), ("walk", 4), ("attack", 3), ("hurt", 1))


def character(kind):
    """The sheet of a figure: 10 columns by 4 rows of 48 by 48 cells. Rows 0 to 2 face down, right and up, each with
    two idle frames, four walking, three attacking and one hurt; row 3 holds the four frames of the fall."""
    image = sheet(CHARACTER_COLUMNS, 4)
    for row, facing in enumerate(FACINGS):
        column = 0
        for pose, count in POSES:
            for frame in range(count):
                paste(image, row * CHARACTER_COLUMNS + column, figure(kind, facing, pose, frame), CHARACTER_COLUMNS)
                column += 1
    for frame in range(4):
        paste(image, 3 * CHARACTER_COLUMNS + frame, fallen(kind, frame), CHARACTER_COLUMNS)
    return image


def hexa(color):
    """A color as #RRGGBB."""
    return "#%02X%02X%02X" % color[:3]


def character_sheet(kind, comment, templates=None):
    """The sheet definition of a figure: its animations by pose and facing, and its color templates."""
    animations = {}
    durations = {"idle": 0.45, "walk": 0.12, "attack": 0.1, "hurt": 0.2}
    for row, facing in enumerate(FACINGS):
        column = 0
        for pose, count in POSES:
            frames = [row * CHARACTER_COLUMNS + column + frame for frame in range(count)]
            animations[pose + "-" + facing] = {"frames": frames, "frameDuration": durations[pose],
                                               "loop": "loop" if pose in ("idle", "walk") else "once"}
            column += count
    animations["die"] = {"frames": [3 * CHARACTER_COLUMNS + frame for frame in range(4)], "frameDuration": 0.14,
                         "loop": "once"}
    definition = {"format": "lionengine.sheet", "version": 1, "comment": comment,
                  "image": "images/" + kind + ".png", "cellWidth": CELL, "cellHeight": CELL,
                  "pivotX": CENTER, "pivotY": FEET, "animations": animations}
    if templates:
        definition["templates"] = templates
    return definition


SKELETON_TEMPLATES = {"knight": {hexa(RUST): hexa(KNIGHT), hexa(RUST_DARK): hexa(KNIGHT_DARK),
                                 hexa(BONE): hexa(KNIGHT_LIGHT), hexa(BONE_DARK): hexa(STEEL_DARK)}}
GOBLIN_TEMPLATES = {"brute": {hexa(GOBLIN): hexa(BRUTE), hexa(GOBLIN_DARK): hexa(BRUTE_DARK),
                              hexa(GOBLIN_LIGHT): hexa(BRUTE_LIGHT)}}


# --- Effects, items and display ---------------------------------------------------------------------------------------

EFFECT = 32


def slash(frame):
    """The trail of a swing toward the right: an arc opening, then fading."""
    image = canvas(EFFECT)
    draw = ImageDraw.Draw(image)
    start, end = ((-70, -10), (-60, 50), (10, 70))[frame]
    alpha = (230, 255, 130)[frame]
    for width, color in ((5, (150, 160, 180, alpha // 2)), (3, (226, 232, 240, alpha)), (1, (255, 255, 255, alpha))):
        draw.arc([-6, 2, 28, 30], start, end, fill=color, width=width)
    return image


def puff(frame, color):
    """The mark of a blow: shards flying apart."""
    image = canvas(EFFECT)
    draw = ImageDraw.Draw(image)
    radius = (4, 8, 11, 13)[frame]
    alpha = (255, 235, 180, 110)[frame]
    for index in range(7):
        angle = math.tau * index / 7 + 0.4
        x, y = 16 + radius * math.cos(angle), 16 + radius * math.sin(angle) + frame
        size = 2 if frame < 2 else 1
        draw.rectangle([x - size, y - size, x + size - 1, y + size - 1], fill=color[:3] + (alpha,))
    if frame == 0:
        draw.ellipse([12, 12, 20, 20], fill=(255, 255, 255, 230))
    return image


def glint(frame):
    """The glint of an item on the ground: a star growing and shrinking."""
    image = canvas(EFFECT)
    draw = ImageDraw.Draw(image)
    size = (2, 5, 7, 4)[frame]
    draw.line([(16 - size, 16), (16 + size, 16)], fill=(255, 250, 210, 255))
    draw.line([(16, 16 - size), (16, 16 + size)], fill=(255, 250, 210, 255))
    draw.point((16, 16), fill=WHITE)
    return image


def effects():
    """The effects sheet, 4 columns by 4 rows of 32 by 32: the swing trail, blood, bone shards and the glint."""
    image = sheet(4, 4, EFFECT)
    for frame in range(3):
        paste(image, frame, slash(frame), 4)
    for frame in range(4):
        paste(image, 4 + frame, puff(frame, BLOOD), 4)
        paste(image, 8 + frame, puff(frame, BONE), 4)
        paste(image, 12 + frame, glint(frame), 4)
    return image


def effects_sheet():
    """The sheet definition of the effects."""
    def once(first, count, duration):
        return {"frames": [first + frame for frame in range(count)], "frameDuration": duration, "loop": "once"}
    return {"format": "lionengine.sheet", "version": 1,
            "comment": "Swing trail, blood, bone shards and item glint, in cells of 32 by 32 pixels.",
            "image": "images/effects.png", "cellWidth": EFFECT, "cellHeight": EFFECT,
            "animations": {"slash": once(0, 3, 0.06), "blood": once(4, 4, 0.07), "bones": once(8, 4, 0.07),
                           "glint": {"frames": [12, 13, 14, 15], "frameDuration": 0.14, "loop": "loop"}}}


def blade_icon(width, height, blade, edge, guard, length, broad=False):
    """A sword standing in its cells, the point up."""
    image = canvas(width, height)
    draw = ImageDraw.Draw(image)
    cx = width // 2
    top = height - 14 - length
    half = 3 if broad else 2
    draw.polygon([(cx, top), (cx + half, top + 5), (cx + half, height - 15), (cx - half, height - 15),
                  (cx - half, top + 5)], fill=blade)
    draw.line([(cx, top + 2), (cx, height - 16)], fill=edge)
    draw.line([(cx - half, top + 5), (cx - half, height - 15)], fill=edge)
    draw.rectangle([cx - 7, height - 15, cx + 7, height - 13], fill=guard)
    draw.rectangle([cx - 1, height - 13, cx + 1, height - 6], fill=LEATHER)
    draw.point([(cx, height - 11), (cx, height - 8)], fill=LEATHER_DARK)
    draw.ellipse([cx - 2, height - 6, cx + 2, height - 2], fill=guard)
    return outlined(image)


def axe_icon():
    """The battle axe: 2 by 3 cells."""
    image = canvas(2 * SLOT, 3 * SLOT)
    draw = ImageDraw.Draw(image)
    draw.rectangle([22, 6, 25, 66], fill=WOOD)
    draw.line([(22, 6), (22, 66)], fill=WOOD_DARK)
    draw.rectangle([21, 50, 26, 60], fill=LEATHER)
    draw.pieslice([4, 4, 40, 40], 110, 250, fill=STEEL)
    draw.pieslice([8, 4, 44, 40], -70, 70, fill=STEEL)
    draw.arc([4, 4, 40, 40], 110, 250, fill=STEEL_LIGHT, width=2)
    draw.arc([8, 4, 44, 40], -70, 70, fill=STEEL_LIGHT, width=2)
    draw.rectangle([20, 14, 27, 30], fill=STEEL_DARK)
    draw.point([(23, 18), (23, 26)], fill=STEEL_LIGHT)
    return outlined(image)


def shield_icon(iron):
    """A shield: 2 by 2 cells, wood or iron."""
    image = canvas(2 * SLOT)
    draw = ImageDraw.Draw(image)
    base, dark, rim = (STEEL, STEEL_DARK, STEEL_LIGHT) if iron else (WOOD, WOOD_DARK, STEEL)
    draw.polygon([(6, 6), (41, 6), (41, 26), (24, 43), (6, 26)], fill=base)
    draw.polygon([(24, 6), (41, 6), (41, 26), (24, 43)], fill=dark)
    draw.line([(6, 6), (41, 6), (41, 26), (24, 43), (6, 26), (6, 6)], fill=rim, width=2)
    if iron:
        draw.polygon([(24, 12), (31, 20), (24, 34), (17, 20)], fill=CRIMSON)
        draw.polygon([(24, 12), (31, 20), (24, 34)], fill=CRIMSON_DARK)
    else:
        for x in (15, 32):
            draw.line([(x, 8), (x, 32)], fill=WOOD_DARK if x < 24 else BARK_DARK)
        draw.ellipse([20, 17, 28, 25], fill=STEEL_DARK)
        draw.point((23, 20), fill=STEEL_LIGHT)
    return outlined(image)


def armor_icon(mail):
    """A body armor: 2 by 3 cells, leather or mail."""
    image = canvas(2 * SLOT, 3 * SLOT)
    draw = ImageDraw.Draw(image)
    base, dark, light = (STEEL, STEEL_DARK, STEEL_LIGHT) if mail else (LEATHER, LEATHER_DARK, LEATHER_LIGHT)
    draw.polygon([(12, 10), (19, 6), (29, 6), (36, 10), (44, 16), (40, 28), (36, 26), (36, 62), (12, 62), (12, 26),
                  (8, 28), (4, 16)], fill=base)
    draw.polygon([(24, 6), (29, 6), (36, 10), (44, 16), (40, 28), (36, 26), (36, 62), (24, 62)], fill=dark)
    draw.chord([18, 0, 30, 12], 0, 180, fill=CLEAR)
    draw.line([(12, 26), (12, 62)], fill=light)
    if mail:
        pixels = image.load()
        for y in range(12, 60, 2):
            for x in range(13 + (y // 2) % 2 * 2, 36, 4):
                if pixels[x, y][3] != 0:
                    pixels[x, y] = STEEL_LIGHT
        draw.rectangle([12, 44, 36, 47], fill=LEATHER_DARK)
        draw.rectangle([22, 43, 26, 48], fill=GOLD_DARK)
    else:
        draw.rectangle([12, 44, 36, 47], fill=BARK_DARK)
        draw.rectangle([22, 43, 26, 48], fill=STEEL)
        for y in (18, 26, 34):
            draw.point([(22, y), (26, y)], fill=LEATHER_LIGHT)
            draw.line([(22, y + 1), (26, y + 3)], fill=BARK_DARK)
    return outlined(image)


def helm_icon():
    """The iron helm: 2 by 2 cells."""
    image = canvas(2 * SLOT)
    draw = ImageDraw.Draw(image)
    draw.chord([8, 6, 40, 46], 180, 360, fill=STEEL)
    draw.rectangle([8, 26, 40, 34], fill=STEEL)
    draw.chord([24, 6, 40, 46], 270, 360, fill=STEEL_DARK)
    draw.rectangle([28, 26, 40, 34], fill=STEEL_DARK)
    draw.rectangle([6, 24, 42, 27], fill=STEEL_LIGHT)
    draw.rectangle([22, 24, 26, 40], fill=STEEL_LIGHT)
    draw.rectangle([12, 29, 20, 31], fill=CAVITY)
    draw.rectangle([28, 29, 36, 31], fill=CAVITY)
    draw.polygon([(22, 6), (26, 6), (25, 1), (23, 1)], fill=CRIMSON)
    draw.rectangle([8, 34, 14, 40], fill=STEEL_DARK)
    draw.rectangle([34, 34, 40, 40], fill=STEEL_DARK)
    return outlined(image)


def flask_icon(liquid, light):
    """A flask: one cell."""
    image = canvas(SLOT)
    draw = ImageDraw.Draw(image)
    draw.rectangle([10, 3, 13, 5], fill=WOOD_LIGHT)
    draw.rectangle([10, 6, 13, 10], fill=GLASS)
    draw.ellipse([5, 8, 18, 21], fill=GLASS)
    draw.chord([6, 9, 17, 20], -20, 200, fill=liquid)
    draw.rectangle([7, 13, 16, 14], fill=liquid)
    draw.point([(8, 12), (9, 11)], fill=WHITE)
    draw.point([(12, 16), (14, 15)], fill=light)
    return outlined(image)


def gold_icon():
    """Gold coins: one cell."""
    image = canvas(SLOT)
    draw = ImageDraw.Draw(image)
    for x, y in ((5, 13), (12, 14), (8, 8)):
        draw.ellipse([x, y, x + 8, y + 6], fill=GOLD_DARK)
        draw.ellipse([x, y - 1, x + 8, y + 5], fill=GOLD)
        draw.line([(x + 2, y + 1), (x + 5, y + 1)], fill=GOLD_LIGHT)
    return outlined(image)


def bone_icon():
    """An old bone: one cell."""
    image = canvas(SLOT)
    draw = ImageDraw.Draw(image)
    draw.line([(7, 16), (16, 7)], fill=BONE, width=3)
    for x, y in ((5, 15), (7, 18), (15, 5), (18, 7)):
        draw.ellipse([x - 2, y - 2, x + 2, y + 2], fill=BONE)
    draw.line([(8, 17), (17, 8)], fill=BONE_DARK)
    return outlined(image)


RUSTY_SWORD, IRON_SWORD, BATTLE_AXE = "rusty_sword", "iron_sword", "battle_axe"
WOODEN_SHIELD, IRON_SHIELD, LEATHER_ARMOR, CHAIN_MAIL, IRON_HELM = ("wooden_shield", "iron_shield", "leather_armor",
                                                                    "chain_mail", "iron_helm")
HEALTH_POTION, STAMINA_DRAUGHT, GOLD_ITEM, BONE_ITEM = "health_potion", "stamina_draught", "gold", "bone"
ITEM_ORDER = (RUSTY_SWORD, IRON_SWORD, BATTLE_AXE, WOODEN_SHIELD, IRON_SHIELD, LEATHER_ARMOR, CHAIN_MAIL, IRON_HELM,
              HEALTH_POTION, STAMINA_DRAUGHT, GOLD_ITEM, BONE_ITEM)


def item_icons():
    """The icon of each item, of the size of its cells in the backpack (24 by 24 pixels a cell)."""
    return {RUSTY_SWORD: blade_icon(SLOT, 3 * SLOT, RUST, RUST_DARK, STONE_DARK, 40),
            IRON_SWORD: blade_icon(SLOT, 3 * SLOT, STEEL_LIGHT, STEEL, GOLD_DARK, 46, True),
            BATTLE_AXE: axe_icon(), WOODEN_SHIELD: shield_icon(False), IRON_SHIELD: shield_icon(True),
            LEATHER_ARMOR: armor_icon(False), CHAIN_MAIL: armor_icon(True), IRON_HELM: helm_icon(),
            HEALTH_POTION: flask_icon(POTION, POTION_LIGHT), STAMINA_DRAUGHT: flask_icon(DRAUGHT, DRAUGHT_LIGHT),
            GOLD_ITEM: gold_icon(), BONE_ITEM: bone_icon()}


LOOT = 20


def loot(icons):
    """The items lying on the ground, one cell of 20 by 20 each in the order of the catalog: the icon of the item
    made smaller, the long ones laid on their side."""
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
        ImageDraw.Draw(cell).ellipse([2, LOOT - 6, LOOT - 3, LOOT - 1], fill=SHADOW)
        cell.alpha_composite(small, ((LOOT - small.width) // 2, LOOT - 2 - small.height))
        paste(image, index, cell, len(ITEM_ORDER))
    return image


def icons():
    """The display icons, 16 by 16: heart, bolt, clock, skull, coin, bag."""
    image = sheet(6, 1, 16)
    heart = canvas(16)
    draw = ImageDraw.Draw(heart)
    draw.polygon([(2, 6), (4, 3), (7, 4), (8, 6), (9, 4), (12, 3), (14, 6), (13, 9), (8, 14), (3, 9)], fill=POTION)
    draw.point([(4, 5), (5, 4)], fill=POTION_LIGHT)
    paste(image, 0, outlined(heart), 6)
    bolt = canvas(16)
    ImageDraw.Draw(bolt).polygon([(9, 1), (4, 9), (7, 9), (6, 14), (12, 6), (9, 6)], fill=DRAUGHT_LIGHT)
    paste(image, 1, outlined(bolt), 6)
    clock = canvas(16)
    draw = ImageDraw.Draw(clock)
    draw.ellipse([2, 2, 13, 13], fill=BONE)
    draw.line([(8, 8), (8, 4)], fill=OUTLINE)
    draw.line([(8, 8), (10, 9)], fill=OUTLINE)
    paste(image, 2, outlined(clock), 6)
    skull = canvas(16)
    draw = ImageDraw.Draw(skull)
    draw.ellipse([2, 2, 13, 11], fill=BONE)
    draw.rectangle([5, 10, 10, 13], fill=BONE)
    draw.rectangle([4, 6, 6, 8], fill=CAVITY)
    draw.rectangle([9, 6, 11, 8], fill=CAVITY)
    draw.point([(6, 12), (8, 12)], fill=CAVITY)
    paste(image, 3, outlined(skull), 6)
    coin = canvas(16)
    draw = ImageDraw.Draw(coin)
    draw.ellipse([3, 3, 12, 12], fill=GOLD)
    draw.arc([3, 3, 12, 12], 20, 200, fill=GOLD_DARK)
    draw.line([(7, 5), (7, 10)], fill=GOLD_DARK)
    draw.point((5, 5), fill=GOLD_LIGHT)
    paste(image, 4, outlined(coin), 6)
    paste(image, 5, bag(16), 6)
    return image


def bag(size):
    """A leather bag."""
    image = canvas(size)
    draw = ImageDraw.Draw(image)
    k = size / 16.0
    draw.rounded_rectangle([2 * k, 5 * k, 13 * k, 14 * k], radius=int(3 * k), fill=LEATHER)
    draw.rectangle([2 * k, 5 * k, 13 * k, 8 * k], fill=LEATHER_LIGHT)
    draw.arc([5 * k, 1 * k, 10 * k, 8 * k], 180, 360, fill=LEATHER_DARK, width=max(1, int(k)))
    draw.rectangle([7 * k, 7 * k, 8 * k, 10 * k], fill=GOLD)
    draw.line([(2 * k, 8 * k), (13 * k, 8 * k)], fill=LEATHER_DARK)
    return outlined(image)


def frame(width, height, light=PANEL_EDGE, base=PANEL, dark=PANEL_DARK):
    """A panel: a dark board in a worn frame."""
    image = canvas(width, height, dark)
    draw = ImageDraw.Draw(image)
    draw.rectangle([1, 1, width - 2, height - 2], fill=light)
    draw.rectangle([2, 2, width - 3, height - 3], fill=PANEL_LIGHT)
    draw.rectangle([3, 3, width - 4, height - 4], fill=base)
    speckle(image, width * 31 + height, [PANEL_DARK, shade(base, 1.12)], 0.05, (3, 3, width - 3, height - 3))
    for x, y in ((3, 3), (width - 5, 3), (3, height - 5), (width - 5, height - 5)):
        draw.rectangle([x, y, x + 1, y + 1], fill=GOLD_DARK)
    return image


def recess(image, box):
    """A hollow in a panel, for a slot."""
    draw = ImageDraw.Draw(image)
    left, top, right, bottom = box
    draw.rectangle([left - 1, top - 1, right + 1, bottom + 1], fill=PANEL_LIGHT)
    draw.rectangle([left - 1, top - 1, right, bottom], fill=OUTLINE)
    draw.rectangle([left, top, right, bottom], fill=PANEL_DARK)


def label(image, text, x, y, color=PANEL_EDGE):
    """Writes a small label with the glyphs of the font, without outline."""
    pixels = image.load()
    for character in text:
        rows = RALLY.FONT[character].split(" ")
        for row, line in enumerate(rows):
            for column, value in enumerate(line):
                if value == "#":
                    pixels[x + column, y + row] = color
        x += 6


def button(image, box, text):
    """A button drawn on a panel."""
    draw = ImageDraw.Draw(image)
    left, top, right, bottom = box
    draw.rectangle([left, top, right, bottom], fill=OUTLINE)
    draw.rectangle([left + 1, top + 1, right - 1, bottom - 1], fill=PANEL_LIGHT)
    draw.rectangle([left + 2, top + 2, right - 1, bottom - 1], fill=shade(PANEL_LIGHT, 0.8))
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
    """The backpack panel: the four equipment slots, the grid of 8 by 5 cells and two buttons."""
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
                    pixels[px, py] = shade(PANEL, 1.25)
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
    """A cell of a grid."""
    image = canvas(SLOT, color=PANEL_DARK)
    draw = ImageDraw.Draw(image)
    draw.rectangle([0, 0, SLOT - 1, SLOT - 1], outline=(52, 42, 44, 255))
    draw.point([(1, 1), (SLOT - 2, SLOT - 2)], fill=(60, 50, 50, 255))
    return image


def bars():
    """The frame of a gauge of the display, 104 by 12: the game fills it with a tinted bar."""
    image = canvas(104, 12, OUTLINE)
    draw = ImageDraw.Draw(image)
    draw.rectangle([1, 1, 102, 10], fill=PANEL_EDGE)
    draw.rectangle([2, 2, 101, 9], fill=PANEL_DARK)
    return image


def big_text(text, scale, top_color, bottom_color):
    """A line of large letters from the glyphs of the font, with a vertical gradient and an outline."""
    width = len(text) * 6 * scale
    image = canvas(width + 4, 7 * scale + 4)
    draw = ImageDraw.Draw(image)
    for index, character in enumerate(text):
        rows = RALLY.FONT[character].split(" ")
        for row, line in enumerate(rows):
            ratio = row / 6.0
            color = tuple(int(top_color[i] * (1 - ratio) + bottom_color[i] * ratio) for i in range(3)) + (255,)
            for column, value in enumerate(line):
                if value == "#":
                    x, y = 2 + (index * 6 + column) * scale, 2 + row * scale
                    draw.rectangle([x, y, x + scale - 1, y + scale - 1], fill=color)
    image = outlined(outlined(image))
    return image


def title():
    """The title: GRIM HOLLOW in bone letters stained at the bottom."""
    return big_text("GRIM HOLLOW", 6, BONE_LIGHT, (150, 60, 60, 255))


def backdrop():
    """The picture behind the menu: a pale moon over the hills, dead trees and a ruined chapel, in the fog."""
    image = canvas(WIDTH, HEIGHT, (10, 10, 18, 255))
    draw = ImageDraw.Draw(image)
    for y in range(HEIGHT):
        ratio = y / HEIGHT
        draw.line([(0, y), (WIDTH, y)], fill=(int(12 + 34 * ratio), int(12 + 22 * ratio), int(24 + 26 * ratio), 255))
    rng = random.Random(1313)
    for _ in range(90):
        x, y = rng.randrange(WIDTH), rng.randrange(HEIGHT // 2)
        draw.point((x, y), fill=(150, 150, 170, 255) if rng.random() < 0.7 else (220, 220, 230, 255))
    draw.ellipse([452, 34, 532, 114], fill=(60, 56, 70, 255))
    draw.ellipse([458, 40, 526, 108], fill=(206, 200, 184, 255))
    for x, y, r in ((478, 62, 7), (502, 84, 9), (496, 54, 4), (474, 88, 5)):
        draw.ellipse([x - r, y - r, x + r, y + r], fill=(184, 178, 164, 255))
    points = [(0, HEIGHT)]
    for x in range(0, WIDTH + 16, 16):
        points.append((x, 200 + int(26 * math.sin(x / 70.0) + 14 * math.sin(x / 23.0 + 1.0))))
    points.append((WIDTH, HEIGHT))
    draw.polygon(points, fill=(30, 28, 44, 255))
    points = [(0, HEIGHT)]
    for x in range(0, WIDTH + 16, 16):
        points.append((x, 252 + int(16 * math.sin(x / 50.0 + 2.0) + 8 * math.sin(x / 17.0))))
    points.append((WIDTH, HEIGHT))
    draw.polygon(points, fill=(20, 20, 30, 255))
    dark = (10, 10, 16, 255)
    draw.rectangle([96, 196, 150, 270], fill=dark)
    draw.polygon([(96, 196), (104, 176), (112, 196)], fill=dark)
    draw.polygon([(124, 196), (150, 150), (150, 196)], fill=dark)
    draw.rectangle([146, 120, 150, 196], fill=dark)
    draw.rectangle([140, 132, 156, 136], fill=dark)
    draw.chord([110, 220, 130, 256], 180, 360, fill=(46, 34, 50, 255))
    draw.rectangle([110, 238, 130, 270], fill=(46, 34, 50, 255))
    for x, height, lean in ((40, 90, -6), (230, 110, 8), (330, 70, -4), (560, 120, 6), (610, 80, -8)):
        base = 270 + (x % 7)
        draw.line([(x, base), (x + lean, base - height)], fill=dark, width=5)
        for step in range(4):
            y = base - height * (0.45 + 0.14 * step)
            side = 1 if step % 2 == 0 else -1
            sx = x + lean * (0.45 + 0.14 * step)
            draw.line([(sx, y), (sx + side * (26 - step * 4), y - 18)], fill=dark, width=2)
            draw.line([(sx + side * (14 - step * 2), y - 10), (sx + side * (20 - step * 2), y - 24)], fill=dark)
    for x in (270, 292, 380, 404, 424):
        draw.rounded_rectangle([x, 266, x + 10, 286], radius=4, fill=dark)
    fog = canvas(WIDTH, HEIGHT)
    fog_draw = ImageDraw.Draw(fog)
    for y in range(230, HEIGHT):
        alpha = int(70 * (y - 230) / (HEIGHT - 230))
        fog_draw.line([(0, y), (WIDTH, y)], fill=(120, 120, 140, alpha))
    image.alpha_composite(fog)
    return image


# --- Level ------------------------------------------------------------------------------------------------------------

MAP_WIDTH, MAP_HEIGHT = 48, 36
GRASS_KIND, DIRT_KIND, ASH_KIND, PLANKS_KIND, FURROWS_KIND, COBBLE_KIND = range(6)
START = (24, 17)
MONSTERS = (("skeleton", 33, 6), ("skeleton", 33, 10), ("skeleton", 40, 12), ("knight", 39, 6), ("skeleton", 12, 16),
            ("skeleton", 16, 15), ("skeleton", 11, 8), ("skeleton", 28, 5), ("skeleton", 44, 17), ("skeleton", 5, 9),
            ("goblin", 37, 26), ("brute", 40, 28), ("goblin", 36, 29), ("goblin", 10, 27), ("goblin", 11, 28),
            ("goblin", 27, 30), ("goblin", 21, 27))
LAIRS = (("skeleton", 33, 8), ("skeleton", 39, 5), ("skeleton", 12, 17), ("goblin", 38, 28), ("goblin", 10, 27))


class Level:
    """The three tile layers of the level under construction, rows counted from the top as in the map file."""

    def __init__(self):
        self.rng = random.Random(4242)
        self.kind = [[GRASS_KIND] * MAP_WIDTH for _ in range(MAP_HEIGHT)]
        self.things = [[-1] * MAP_WIDTH for _ in range(MAP_HEIGHT)]
        self.tops = [[-1] * MAP_WIDTH for _ in range(MAP_HEIGHT)]
        self.mountain = [[False] * MAP_WIDTH for _ in range(MAP_HEIGHT)]
        self.walls = set()
        self.reserved = set()

    def fill(self, left, top, right, bottom, kind):
        """Sets the ground of a rectangle and keeps the scattered things out of it."""
        for row in range(top, bottom + 1):
            for column in range(left, right + 1):
                self.kind[row][column] = kind
                self.reserved.add((column, row))

    def reserve(self, left, top, right, bottom):
        """Keeps the scattered things out of a rectangle."""
        for row in range(top, bottom + 1):
            for column in range(left, right + 1):
                self.reserved.add((column, row))

    def road(self, points):
        """A dirt road two tiles wide along the straight segments between points."""
        for (c0, r0), (c1, r1) in zip(points, points[1:]):
            for column in range(min(c0, c1), max(c0, c1) + 2):
                for row in range(min(r0, r1), max(r0, r1) + 2):
                    if self.kind[row][column] == GRASS_KIND:
                        self.kind[row][column] = DIRT_KIND
                    self.reserved.add((column, row))

    def put(self, column, row, tile, top=-1):
        """Places a thing, and what stands over the cell above it."""
        self.things[row][column] = tile
        self.reserved.add((column, row))
        if top >= 0:
            self.tops[row - 1][column] = top

    def wall(self, cells):
        """Marks wall cells."""
        for cell in cells:
            self.walls.add(cell)
            self.reserved.add(cell)

    def free(self, column, row):
        """Tells whether a scattered thing may stand on a cell."""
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
            corner = min(column, MAP_WIDTH - 1 - column) + min(row, MAP_HEIGHT - 1 - row) < 6
            level.mountain[row][column] = (row < north[column] or row >= MAP_HEIGHT - south[column]
                                           or column < west[row] or column >= MAP_WIDTH - east[row] or corner)


def structures(level):
    """The roads and the ruins: farmhouse, barn, burnt field, well, chapel and graveyard, goblin camp."""
    level.road([(3, 21), (44, 21)])
    level.road([(20, 21), (20, 11), (11, 11)])
    level.road([(24, 14), (24, 21)])
    level.road([(30, 21), (30, 15), (38, 15), (38, 9)])
    level.road([(38, 22), (38, 24)])
    level.reserve(START[0] - 2, START[1] - 2, START[0] + 2, START[1] + 2)

    # Farmhouse: a board floor inside broken walls, the door to the south, a breach to the east.
    level.fill(9, 6, 13, 9, PLANKS_KIND)
    level.fill(11, 10, 11, 10, PLANKS_KIND)
    level.fill(14, 7, 15, 8, DIRT_KIND)
    level.wall(run(8, 5, 9, 5) + run(12, 5, 14, 5) + run(8, 6, 8, 10) + run(14, 6, 14, 6) + run(14, 9, 14, 10)
               + run(9, 10, 10, 10) + run(12, 10, 13, 10))
    level.put(10, 5, WALL_LOW)
    level.put(11, 5, WALL_LOW)
    level.put(9, 6, BARREL)
    level.put(12, 6, BONES)
    level.put(13, 9, RUBBLE)
    level.put(15, 8, RUBBLE)
    level.tops[7][12] = BEAM
    level.tops[8][10] = BEAM

    # Barn: two walls left, pillars, a wrecked cart.
    level.fill(18, 6, 21, 8, DIRT_KIND)
    level.wall(run(17, 5, 19, 5) + run(17, 6, 17, 9))
    level.put(20, 5, WALL_LOW)
    level.put(22, 5, PILLAR)
    level.put(22, 9, PILLAR)
    level.put(20, 7, CART)
    level.put(18, 6, BARREL)
    level.put(21, 6, RUBBLE)
    level.tops[7][19] = BEAM
    level.reserve(17, 5, 22, 9)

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
    level.put(17, 18, DEAD_TRUNK, DEAD_CANOPY)

    # Well: old paving around it.
    level.fill(23, 11, 26, 14, COBBLE_KIND)
    level.put(24, 12, WELL)
    level.put(26, 11, BARREL)

    # Chapel: paved, the door to the south, the east wall fallen.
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
    level.tops[6][38] = BEAM
    level.reserve(36, 3, 43, 9)

    # Graveyard: rows of stones and crosses west and south of the chapel, behind a broken fence.
    level.fill(31, 5, 34, 9, ASH_KIND)
    graves = [(column, row) for column in (31, 33, 35) for row in (5, 7, 9)]
    graves += [(column, row) for column in (34, 36, 41, 43) for row in (11, 13)]
    for index, (column, row) in enumerate(graves):
        if (column, row) not in level.reserved or level.kind[row][column] == ASH_KIND:
            level.put(column, row, GRAVE if index % 3 else CROSS)
    for column, row in run(29, 4, 29, 10) + run(31, 14, 36, 14) + run(40, 14, 44, 14):
        if (column, row) not in level.reserved and level.rng.random() < 0.7:
            level.put(column, row, FENCE if level.rng.random() < 0.6 else FENCE_BROKEN)
    for column, row in ((30, 4), (32, 11), (44, 10), (35, 4)):
        level.put(column, row, DEAD_TRUNK, DEAD_CANOPY)
    level.reserve(30, 3, 44, 13)

    # Goblin camp: a fire in the ash, barrels and bones, behind a palisade open to the north.
    for row in range(24, 31):
        for column in range(35, 42):
            if (column - 38) ** 2 + (row - 27) ** 2 <= 7:
                level.kind[row][column] = ASH_KIND
    palisade = (run(34, 23, 37, 23) + run(40, 23, 42, 23) + run(33, 24, 33, 26) + run(33, 29, 33, 30)
                + run(34, 31, 36, 31) + run(39, 31, 42, 31) + run(43, 24, 43, 25) + run(43, 28, 43, 30))
    for column, row in palisade:
        level.put(column, row, FENCE if level.rng.random() < 0.8 else FENCE_BROKEN)
    level.put(38, 27, CAMPFIRE)
    for column, row, tile in ((35, 25, BARREL), (36, 25, BARREL), (41, 29, BARREL), (40, 25, BONES), (36, 29, BONES),
                              (36, 27, STUMP), (40, 27, STUMP), (41, 26, RUBBLE)):
        level.put(column, row, tile)
    level.reserve(33, 23, 43, 31)

    # A clearing in the forest, where goblins gather.
    level.reserve(9, 26, 12, 29)
    level.put(9, 26, STUMP)
    level.put(12, 29, BONES)
    for kind, column, row in MONSTERS + LAIRS:
        level.reserved.add((column, row))


def scatter(level):
    """Trees, rocks and bushes over the free grass: a forest in the south-west, dead trees near the graves."""
    rng = level.rng
    for row in range(2, MAP_HEIGHT - 1):
        for column in range(1, MAP_WIDTH - 1):
            if not level.free(column, row):
                continue
            forest = 3 <= column <= 18 and 24 <= row <= 33
            bleak = column >= 27 and row <= 16
            value = rng.random()
            if forest:
                choices = ((0.36, TRUNK), (0.41, BUSH), (0.43, STUMP), (0.45, ROCK_TILE))
            elif bleak:
                choices = ((0.06, DEAD_TRUNK), (0.08, ROCK_TILE), (0.1, STONES), (0.12, BONES), (0.13, STUMP))
            else:
                choices = ((0.035, TRUNK), (0.06, DEAD_TRUNK), (0.08, ROCK_TILE), (0.095, STONES), (0.115, BUSH),
                           (0.125, STUMP), (0.132, BONES))
            for limit, tile in choices:
                if value < limit:
                    canopy = {TRUNK: CANOPY, DEAD_TRUNK: DEAD_CANOPY}.get(tile, -1)
                    if canopy < 0 or level.things[row - 1][column] not in (TRUNK, DEAD_TRUNK):
                        level.things[row][column] = tile
                        if canopy >= 0 and level.tops[row - 1][column] < 0:
                            level.tops[row - 1][column] = canopy
                    break


def raise_walls(level):
    """Turns the wall cells and the mountains into tiles: a face where the ground lies to the south, a top
    elsewhere, and an upper edge drawn over what walks behind."""
    for column, row in level.walls:
        below = (column, row + 1) in level.walls
        level.things[row][column] = WALL_TOP if below else WALL
        if (column, row - 1) not in level.walls and level.tops[row - 1][column] < 0:
            level.tops[row - 1][column] = WALL_TOP_EDGE
    for row in range(MAP_HEIGHT):
        for column in range(MAP_WIDTH):
            if level.mountain[row][column]:
                south = row + 1 < MAP_HEIGHT and not level.mountain[row + 1][column]
                level.things[row][column] = CLIFF if south else (CLIFF_TOP, CLIFF_TOP_2)[(row + column) % 2]
                level.tops[row][column] = -1
            elif row + 1 < MAP_HEIGHT and level.mountain[row + 1][column]:
                level.tops[row][column] = PEAK


def blocked(level, column, row):
    """Tells whether a cell stops the walkers."""
    return level.things[row][column] in SOLID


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
    for kind, column, row in MONSTERS + LAIRS:
        if (column, row) not in seen:
            raise ValueError("No path to the %s at %d, %d" % (kind, column, row))
    if len(seen) < MAP_WIDTH * MAP_HEIGHT * 0.5:
        raise ValueError("The hollow is too closed: %d cells" % len(seen))


def ground_tile(level, column, row):
    """The ground tile of a cell: its kind, joined to the grass around it."""
    kind = level.kind[row][column]
    if kind == GRASS_KIND:
        return GRASS_TILES + level.rng.choice((0, 0, 0, 0, 1, 1, 2, 2, 3))
    if kind in (DIRT_KIND, ASH_KIND):
        mask = 0
        for bit, (dc, dr) in enumerate(((0, -1), (1, 0), (0, 1), (-1, 0))):
            c, r = column + dc, row + dr
            if 0 <= c < MAP_WIDTH and 0 <= r < MAP_HEIGHT and level.kind[r][c] == GRASS_KIND:
                mask |= 1 << bit
        return (DIRT_TILES if kind == DIRT_KIND else ASH_TILES) + mask
    return {PLANKS_KIND: PLANKS, FURROWS_KIND: FURROWS, COBBLE_KIND: COBBLE}[kind]


def build_level():
    """Builds the level: the mountains, the ruins and the roads, the scattered things, then the walls."""
    level = Level()
    mountains(level)
    structures(level)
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
    data = [tile + 1 for row in cells for tile in row]
    return {"id": identifier, "name": name, "type": "tilelayer", "x": 0, "y": 0, "width": MAP_WIDTH,
            "height": MAP_HEIGHT, "opacity": 1, "visible": True, "data": data}


def level_map(level):
    """The Tiled map: three tile layers and the object layer."""
    objects = [point(1, "start", START[0], START[1])]
    for kind, column, row in MONSTERS:
        objects.append(point(len(objects) + 1, "monster", column, row, kind))
    for kind, column, row in LAIRS:
        objects.append(point(len(objects) + 1, "lair", column, row, kind))
    return {"compressionlevel": -1, "type": "map", "version": "1.10", "tiledversion": "1.11.0",
            "orientation": "orthogonal", "renderorder": "right-down", "infinite": False, "width": MAP_WIDTH,
            "height": MAP_HEIGHT, "tilewidth": TILE, "tileheight": TILE, "nextlayerid": 5,
            "nextobjectid": len(objects) + 1, "tilesets": [{"firstgid": 1, "source": "hollow.tsj"}],
            "layers": [tile_layer(1, "ground", level.ground), tile_layer(2, "things", level.things),
                       tile_layer(3, "tops", level.tops),
                       {"id": 4, "name": "objects", "type": "objectgroup", "draworder": "topdown", "x": 0, "y": 0,
                        "opacity": 1, "visible": True, "objects": objects}]}


def level_tileset():
    """The Tiled tileset: the tiles that stop the walkers are solid."""
    solid = [{"id": tile, "properties": [{"name": "collision", "type": "string", "value": "solid"}]}
             for tile in sorted(SOLID)]
    return {"type": "tileset", "version": "1.10", "tiledversion": "1.11.0", "name": "hollow",
            "image": "../images/tiles.png", "imagewidth": TILE_COLUMNS * TILE,
            "imageheight": TILE_COUNT // TILE_COLUMNS * TILE, "tilewidth": TILE, "tileheight": TILE,
            "columns": TILE_COLUMNS, "tilecount": TILE_COUNT, "margin": 0, "spacing": 0, "tiles": solid}


def level_picture(level, tileset):
    """The whole level drawn in one picture, to look at it while working on the script (not written by default)."""
    image = canvas(MAP_WIDTH * TILE, MAP_HEIGHT * TILE)
    for cells in (level.ground, level.things, level.tops):
        for row in range(MAP_HEIGHT):
            for column in range(MAP_WIDTH):
                tile = cells[row][column]
                if tile >= 0:
                    left, top = tile % TILE_COLUMNS * TILE, tile // TILE_COLUMNS * TILE
                    image.alpha_composite(tileset.crop((left, top, left + TILE, top + TILE)),
                                          (column * TILE, row * TILE))
    return image


# --- Items and panels ---------------------------------------------------------------------------------------------------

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
            "comment": "Items of Grim Hollow: damage is dealt by a blow, effort is the endurance a swing costs, armor "
                       "weakens the blows taken, heal and vigor are given back by a flask.",
            "qualities": [{"id": "common", "name": "COMMON", "color": hexa(BONE)},
                          {"id": "fine", "name": "FINE", "color": "#78AAFF"},
                          {"id": "rare", "name": "RARE", "color": hexa(GOLD)}],
            "attributes": [{"id": "damage", "label": "DAMAGE", "color": "#FF8A50"},
                           {"id": "effort", "label": "EFFORT", "color": hexa(DRAUGHT_LIGHT)},
                           {"id": "armor", "label": "ARMOR", "color": "#8CC4FF"},
                           {"id": "heal", "label": "HEALTH", "color": hexa(POTION_LIGHT)},
                           {"id": "vigor", "label": "ENDURANCE", "color": hexa(DRAUGHT_LIGHT)}],
            "descriptionColor": "#9A9488",
            "items": [
                item(RUSTY_SWORD, "Rusty sword", "weapon", 1, 3, "common", {"damage": 12, "effort": 10},
                     "Pitted by years in the mud, it still bites."),
                item(IRON_SWORD, "Iron sword", "weapon", 1, 3, "fine", {"damage": 18, "effort": 12},
                     "A soldier's blade, kept keen."),
                item(BATTLE_AXE, "Battle axe", "weapon", 2, 3, "rare", {"damage": 30, "effort": 20},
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
                item(BONE_ITEM, "Old bone", "junk", 1, 1, "common", None, "Someone's. Of no use to anyone now.", 10)]}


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


def provenance(folder, comment, music=False):
    """Writes the provenance record of a folder."""
    tool = "Python 3 with Pillow 13.0.0"
    if music:
        tool += ", and ffmpeg 6.1.1 with libvorbis for music.ogg"
    write_json(folder, "provenance.json", {
        "format": "lionengine.provenance", "version": 1, "source": "generated", "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": tool + ": lionengine-showcase/src/assets/generate-hollow-assets.py, deterministic (fixed seeds)",
        "model": "none: drawn, laid out and synthesized by the script, no generative image or audio model, no "
                 "third-party material; the script itself was written with an AI coding agent",
        "date": "2026-12-05",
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
    closed, out of breath, refusal, growl, start, victory, defeat and menu."""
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
    for kind in (SOLDIER, SKELETON, GOBLIN_KIND):
        character(kind).save(os.path.join(IMAGES, kind + ".png"))
    effects().save(os.path.join(IMAGES, "effects.png"))
    item_images = item_icons()
    loot(item_images).save(os.path.join(IMAGES, "loot.png"))
    icons().save(os.path.join(IMAGES, "icons.png"))
    bars().save(os.path.join(IMAGES, "gauge.png"))
    title().save(os.path.join(IMAGES, "title.png"))
    backdrop().convert("RGB").save(os.path.join(IMAGES, "backdrop.png"))
    canvas(4, color=WHITE).save(os.path.join(IMAGES, "white.png"))
    provenance(IMAGES, "Images of the Grim Hollow showcase game (ADR-0183): tiles, soldier, skeleton, goblin, effects, "
                       "items on the ground, display icons, title, menu picture and font. The font reuses the 5 by 7 "
                       "glyphs of the Neon Rally script with a dark outline.")

    write_json(SHEETS, "soldier.json", character_sheet(
        SOLDIER, "The soldier: 10 columns by 4 rows of 48 by 48 pixels; rows face down, right and up."))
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
    write_json(SHEETS, "font.json", plain_sheet("font.png", 8, 10,
                                                "The font: 16 columns by 4 rows of 8 by 10 pixels, characters 32 "
                                                "to 95."))
    provenance(SHEETS, "Sheet definitions of the Grim Hollow showcase game (ADR-0183).")

    level = build_level()
    write_json(LEVELS, "hollow.tmj", level_map(level))
    write_json(LEVELS, "hollow.tsj", level_tileset())
    provenance(LEVELS, "The level of the Grim Hollow showcase game (ADR-0182, ADR-0183): a hollow of 48 by 36 tiles "
                       "ringed by mountains, in three tile layers (ground, things, tops) and one object layer (start, "
                       "monsters, lairs), openable in Tiled 1.10 and later; the script checks that every monster "
                       "and lair can be reached from the start.")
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
                          "game (ADR-0183).")

    sounds()
    music()
    provenance(SOUNDS, "Sound effects and music of the Grim Hollow showcase game (ADR-0183). The tone shapes come "
                       "from the Pearl Puff script.", True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
