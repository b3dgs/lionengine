#!/usr/bin/env python3
"""Generates the assets of the Star Moth showcase game (images, sheet definitions, sounds and music), deterministically.

Usage (from the repository root, Python 3 with Pillow, and ffmpeg with libvorbis for the music):
    python3 -I lionengine-showcase/src/assets/generate-nebula-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/nebula/: images/*.png,
sheets/*.json, sounds/*.wav and sounds/music.ogg. Everything is drawn or synthesized here, without third-party
material and without generative image or audio model, so the assets share the license of the repository. The moth
faces right, the drones face left. The three background images repeat side by side. The 5 by 7 glyphs of the font come
from the Neon Rally script of the same folder, given a dark outline here; the tone shapes come from the Pearl Puff
script.

The sprites are drawn part by part and lit from the top left by shading.py of the same folder: each part is a small
volume that drops a shadow on the parts below it, in whole light levels. The drone is drawn with three exact body
colors, which the template "wasp" of its sheet definition maps to the colors of the wasp: the template lists every
light level of each of them, and no anti-aliasing may blend them.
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
ROOT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "nebula")
IMAGES = os.path.join(ROOT, "images")
SHEETS = os.path.join(ROOT, "sheets")
SOUNDS = os.path.join(ROOT, "sounds")

WIDTH, HEIGHT = 640, 360
CELL = 32
RATE = 22050

CLEAR = (0, 0, 0, 0)
OUTLINE = (22, 14, 48, 255)
CREAM = (255, 240, 204, 255)
GOLD = (255, 200, 84, 255)
AMBER = (236, 140, 40, 255)
WING = (176, 108, 240, 255)
WING_LIGHT = (232, 180, 255, 255)
WING_DARK = (104, 56, 176, 255)
CYAN = (120, 236, 255, 255)
WHITE = (255, 255, 255, 255)
TEAL = (64, 200, 190, 255)
TEAL_DARK = (28, 120, 130, 255)
TEAL_LIGHT = (170, 244, 230, 255)
WASP = (232, 72, 84, 255)
WASP_DARK = (140, 32, 56, 255)
WASP_LIGHT = (255, 170, 160, 255)
STONE = (126, 112, 150, 255)
STONE_DARK = (80, 66, 108, 255)
STONE_LIGHT = (176, 164, 196, 255)
MAGENTA = (255, 84, 196, 255)


def load(name):
    """Loads another generator script of this folder as a module."""
    spec = importlib.util.spec_from_file_location(name.replace("-", "_"), os.path.join(HERE, name))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


RALLY = load("generate-assets.py")
REEF = load("generate-reef-assets.py")
SHADING = load("shading.py")
note, sweep, mix, melody = REEF.note, REEF.sweep, REEF.mix, REEF.melody
Lit = SHADING.Lit

# The light of the nebula: pale and pink from the upper left, its shadows a deep violet.
GLOW = SHADING.Light(glow=(255, 240, 255), dusk=(0.62, 0.56, 0.86))


def sheet(columns, rows, width=CELL, height=CELL):
    """A transparent sheet."""
    return Image.new("RGBA", (columns * width, rows * height), CLEAR)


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


def haloed(image, color, reach=2, strength=0.5):
    """Adds the light a bright thing throws around itself: a fading ring of a color on the transparent pixels within
    a few pixels of the opaque ones."""
    source = image.load()
    result = image.copy()
    pixels = result.load()
    for y in range(image.height):
        for x in range(image.width):
            if source[x, y][3] != 0:
                continue
            nearest = None
            for dy in range(-reach, reach + 1):
                for dx in range(-reach, reach + 1):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < image.width and 0 <= ny < image.height and source[nx, ny][3] != 0:
                        distance = math.hypot(dx, dy)
                        if nearest is None or distance < nearest:
                            nearest = distance
            if nearest is not None and nearest <= reach + 0.5:
                pixels[x, y] = tuple(color[:3]) + (int(255 * strength * (1.0 - (nearest - 1.0) / (reach + 0.5))),)
    return result


def font():
    """Font sheet: 16 columns by 6 rows of 8 by 10 cells, the characters of the Neon Rally script: white glyphs fading
    to a pale violet, deeper on their lower right edge, with a dark indigo outline that is darker under the glyph."""
    glyphs = RALLY.FONT
    image = sheet(16, RALLY.FONT_ROWS, 8, 10)
    pixels = image.load()
    for index, character in enumerate(RALLY.CHARACTERS):
        rows = glyphs[character].split(" ")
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
                        under = (px, py - 1) in lit or (px, py - 2) in lit or (px - 1, py - 1) in lit
                        pixels[left + px, top + py] = (12, 6, 30, 255) if under else (36, 24, 72, 255)
        for x, y in lit:
            level = 255 - (y - 1) * 7
            if (x + 1, y) not in lit and (x, y + 1) not in lit:
                level -= 24
            elif (x - 1, y) not in lit and (x, y - 1) not in lit:
                level = 255
            pixels[left + x, top + y] = (level, level, 255, 255)
    return image


def nebula():
    """Background: a deep violet sky with clouds of gas in violet, rose and teal, an amber one, their sides toward the
    upper left bright as if lit from there and the others dim, with dark lanes of dust; it repeats side by side."""
    rng = random.Random(11)
    image = Image.new("RGB", (WIDTH, HEIGHT))
    pixels = image.load()
    clouds = [(rng.randint(1, 3), rng.uniform(0, 2 * math.pi), rng.uniform(0.008, 0.02), rng.uniform(0, 2 * math.pi))
              for _ in range(5)]

    def density(x, y):
        depth = y / HEIGHT
        gas = 0.0
        for waves, phase, pitch, shift in clouds:
            gas += math.sin(2 * math.pi * waves * x / WIDTH + phase + 1.6 * math.sin(y * pitch + shift))
        gas = gas / len(clouds) + 0.25 * math.sin(math.pi * depth) - 0.1
        wisp = math.sin(2 * math.pi * 7 * x / WIDTH + 3.0 * math.sin(y / 17.0)) * \
            math.sin(2 * math.pi * 4 * x / WIDTH - y / 23.0 + 1.3 * math.sin(2 * math.pi * 3 * x / WIDTH))
        fine = math.sin(2 * math.pi * 19 * x / WIDTH + y / 6.0) * math.sin(y / 9.0 + 2 * math.pi * 5 * x / WIDTH)
        return max(0.0, gas * (1.0 + 0.45 * wisp + 0.12 * fine))

    field = [[density(x, y) for x in range(WIDTH)] for y in range(-4, HEIGHT)]
    for y in range(HEIGHT):
        depth = y / HEIGHT
        for x in range(WIDTH):
            gas = field[y + 4][x]
            slope = gas - field[y][(x - 4) % WIDTH]
            lit = max(0.0, slope) * 2.4
            dim = max(0.0, -slope) * 1.3
            teal = max(0.0, math.sin(2 * math.pi * x / WIDTH + 4.0 * depth + 1.0)) * gas
            amber = max(0.0, math.sin(2 * math.pi * x / WIDTH - 2.6 * depth + 3.6)) ** 3 * gas
            dust = max(0.0, math.sin(2 * math.pi * 2 * x / WIDTH + 5.0 * depth + 0.7 * math.sin(y / 14.0)) - 0.86) * 5.0
            dither = ((x * 7 + y * 13) % 5 - 2) * 0.6
            red = 10 + 22 * depth + 104 * gas + 150 * lit * gas + 110 * amber - 60 * dim * gas + dither
            green = 8 + 6 * depth + 30 * gas + 70 * teal + 120 * lit * gas + 50 * amber - 20 * dim * gas + dither
            blue = 30 + 26 * depth + 124 * gas + 40 * teal + 110 * lit * gas - 30 * amber - 40 * dim * gas + dither
            shade = 1.0 - min(0.55, dust * gas)
            pixels[x, y] = (int(max(0, min(255, red * shade))), int(max(0, min(255, green * shade))),
                            int(max(0, min(255, blue * shade))))
    return image


def stars(seed, count, bright):
    """A layer of stars on a transparent image, repeating side by side: dots, crosses for the bright ones, and for a
    few of those a larger star with long rays and a faint ring of its own color."""
    rng = random.Random(seed)
    image = Image.new("RGBA", (WIDTH, HEIGHT), CLEAR)
    pixels = image.load()
    for _ in range(count):
        x, y = rng.randrange(WIDTH), rng.randrange(HEIGHT)
        level = rng.randint(150, 255) if bright else rng.randint(70, 150)
        tint = rng.choice(((255, 255, 255), (200, 220, 255), (255, 226, 200)))
        color = tuple(channel * level // 255 for channel in tint) + (255,)
        pixels[x, y] = color
        if bright and rng.random() < 0.5:
            faint = color[:3] + (130,)
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                pixels[(x + dx) % WIDTH, (y + dy) % HEIGHT] = faint
    for _ in range(7 if bright else 10):
        x, y = rng.randrange(WIDTH), rng.randrange(4, HEIGHT - 4)
        tint = rng.choice(((255, 240, 220), (190, 220, 255), (255, 200, 240), (200, 255, 240)))
        if not bright:
            pixels[x, y] = tint + (200,)
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                pixels[(x + dx) % WIDTH, y + dy] = tint + (70,)
            continue
        pixels[x, y] = (255, 255, 255, 255)
        for step, alpha in ((1, 220), (2, 130), (3, 60)):
            for dx, dy in ((-step, 0), (step, 0), (0, -step), (0, step)):
                pixels[(x + dx) % WIDTH, y + dy] = tint + (alpha,)
        for dx, dy in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
            pixels[(x + dx) % WIDTH, y + dy] = tint + (70,)
    return image


def moth(frame):
    """The moth, 48 by 32, facing right: a furry cream body in rings, a golden head, two violet wings flapping, lit
    from the upper left, each with its veins and a golden eye spot, feathered antennae and a cyan flame that lights
    the air behind it."""
    cell = Lit(48, 32, GLOW, None)
    middle = 16
    spread = (13, 10, 6, 10)[frame]
    for side in (1, -1):
        tip = middle + side * spread
        draw = cell.part(cast=0, shift=-1 if side == 1 else 0, depth=3)
        draw.polygon([(31, middle + side * 2), (20, tip), (11, tip - side * 2), (14, middle + side * 2)], fill=WING)
        draw = cell.paint()
        draw.polygon([(29, middle + side * 3), (21, tip - side * 2), (15, tip - side * 3), (17, middle + side * 3)],
                     fill=WING_LIGHT)
        draw.line([(14, middle + side * 2), (11, tip - side * 2)], fill=WING_DARK)
        draw.line([(26, middle + side * 3), (19, tip - side * 2)], fill=WING)
        draw.line([(22, middle + side * 3), (16, tip - side * 3)], fill=WING)
        draw = cell.flat()
        draw.point((20, tip - side * 3), fill=GOLD)
        draw.point((19, tip - side * 3), fill=AMBER)
        draw.point((20, tip - side * 4), fill=WING_DARK)
    draw = cell.part(cast=1)
    draw.ellipse([13, middle - 4, 36, middle + 3], fill=CREAM)
    draw = cell.paint()
    draw.line([(16, middle + 2), (30, middle + 2)], fill=AMBER)
    cell.shift([(x, y) for x in (18, 22, 26) for y in range(middle - 3, middle + 2)], -1)
    draw = cell.part(cast=1)
    draw.ellipse([30, middle - 5, 40, middle + 4], fill=GOLD)
    draw = cell.flat()
    draw.rectangle([36, middle - 2, 37, middle - 1], fill=OUTLINE)
    draw.point((37, middle - 2), fill=WHITE)
    draw.line([(38, middle - 4), (43, middle - 8)], fill=CREAM)
    draw.line([(38, middle + 3), (43, middle + 7)], fill=CREAM)
    draw.point([(41, middle - 8), (42, middle - 9), (41, middle + 7), (42, middle + 8)], fill=GOLD)
    cell.outline(OUTLINE)
    image = cell.image()
    flame = Image.new("RGBA", (48, 32), CLEAR)
    draw = ImageDraw.Draw(flame)
    length = (9, 12, 9, 6)[frame]
    draw.polygon([(12, middle - 2), (12 - length, middle), (12, middle + 1)], fill=CYAN)
    draw.line([(12, middle - 1), (12 - length // 2, middle - 1)], fill=WHITE)
    draw.point((12 - length + 1, middle), fill=(60, 150, 240, 255))
    flame = haloed(flame, (90, 190, 255), 2, 0.42)
    flame.alpha_composite(image)
    return flame


def drone(frame):
    """A drone, 32 by 32, facing left: a round shell lit from the upper left, a glowing eye and two fins beating. Its
    shell has three colors, each in the shades of the light: the template of the sheet maps every one of them."""
    cell = Lit(CELL, CELL, GLOW, None, selout=0)
    lift = (6, 4, 2, 4)[frame]
    for side in (1, -1):
        draw = cell.part(cast=0, depth=2, shift=-1 if side == 1 else 0)
        draw.polygon([(17, 16 + side * 5), (27, 16 + side * (6 + lift)), (22, 16 + side * 4)], fill=TEAL_DARK)
    draw = cell.part(cast=0, depth=1.5)
    draw.rectangle([24, 15, 27, 16], fill=TEAL_DARK)
    draw = cell.part(cast=1)
    draw.ellipse([6, 8, 25, 23], fill=TEAL)
    draw = cell.paint()
    draw.chord([6, 8, 25, 23], 20, 160, fill=TEAL_DARK)
    draw.arc([8, 9, 23, 20], 190, 300, fill=TEAL_LIGHT)
    draw.line([(10, 12), (14, 10)], fill=TEAL_LIGHT)
    draw.line([(18, 9), (18, 22)], fill=TEAL_DARK)
    draw.point([(21, 12), (21, 19)], fill=TEAL_LIGHT)
    draw = cell.flat()
    draw.ellipse([8, 13, 14, 19], fill=OUTLINE)
    draw.ellipse([9, 14, 13, 18], fill=GOLD)
    draw.point([(12, 17), (13, 16), (12, 18)], fill=AMBER)
    draw.point((10, 15), fill=WHITE)
    cell.outline(OUTLINE)
    return cell.image()


def rock(radius, seed):
    """A rock in a cell of 64 by 64: an uneven outline, a rough face lit from the upper left and dark on the other
    side, with a ridge, cracks and craters whose far rim catches the light."""
    rng = random.Random(seed)
    cell = Lit(64, 64, GLOW, None)
    corners = 11
    points, lights = [], []
    for i in range(corners):
        angle = 2 * math.pi * i / corners
        reach = radius * rng.uniform(0.78, 1.0)
        points.append((32 + reach * math.cos(angle), 32 + reach * math.sin(angle)))
        lights.append((30 + reach * 0.72 * math.cos(angle), 29 + reach * 0.72 * math.sin(angle)))
    draw = cell.part(cast=0, depth=max(3.0, radius * 0.5))
    draw.polygon(points, fill=STONE)
    mask = Image.new("L", (64, 64), 0)
    ImageDraw.Draw(mask).polygon(lights, fill=255)
    ImageDraw.Draw(mask).polygon([(30 + (x - 30) * 0.5 - radius * 0.2, 29 + (y - 29) * 0.5 - radius * 0.2)
                                  for x, y in lights], fill=128)
    plateau = mask.load()
    cell.shade(lambda x, y: plateau[x, y] == 128, 1)
    cell.shade(lambda x, y: plateau[x, y] == 0 and x + y > 66, -1)
    cell.grain(seed * 31, 0.10, down=3, up=2)
    for _ in range(max(2, int(radius / 5))):
        angle, reach = rng.uniform(0, 2 * math.pi), rng.uniform(0.1, 0.6) * radius
        x, y = 32 + reach * math.cos(angle), 32 + reach * math.sin(angle)
        size = rng.uniform(1.0, radius / 7)
        draw = cell.paint()
        draw.ellipse([x - size, y - size, x + size, y + size], fill=STONE_DARK)
        draw.arc([x - size, y - size, x + size, y + size], 20, 160, fill=STONE_LIGHT)
        cell.shift([(int(x - size * 0.7), int(y - size * 0.7))], -1)
    if radius > 20:
        for crack in ([(22, 40), (27, 44), (26, 50), (30, 53)], [(40, 16), (43, 21), (48, 22)]):
            draw = cell.paint()
            draw.line(crack, fill=STONE_DARK)
            cell.shift([(x + 1, y + 1) for x, y in crack], 1)
    cell.outline(OUTLINE)
    return cell.image()


def blob(draw, x, y, size, color, light):
    """A ball of fire or smoke: its color, lighter on its upper left."""
    draw.ellipse([x - size, y - size, x + size, y + size], fill=color)
    if size >= 1.5:
        draw.ellipse([x - size, y - size, x + size * 0.2, y + size * 0.2], fill=light)
    else:
        draw.point((x - 1, y - 1), fill=light)


def burst(frame):
    """A frame of an explosion: a white flash with rays, growing into rings of yellow and orange fire, then into a
    ring of embers and smoke that breaks up."""
    image = Image.new("RGBA", (CELL, CELL), CLEAR)
    draw = ImageDraw.Draw(image)
    rng = random.Random(40 + frame)
    radius = (4, 8, 11, 13, 14, 15)[frame]
    red, smoke = (216, 84, 56, 255), (120, 80, 120, 255)
    if frame < 3:
        rim = (GOLD, AMBER, red)[frame]
        draw.ellipse([16 - radius, 16 - radius, 15 + radius, 15 + radius], fill=rim)
        middle = radius * (0.9, 0.86, 0.8)[frame]
        draw.ellipse([16 - middle, 16 - middle, 15 + middle, 15 + middle], fill=(AMBER, GOLD, AMBER)[frame])
        inner = radius * (0.8, 0.7, 0.5)[frame]
        draw.ellipse([16 - inner, 16 - inner, 15 + inner, 15 + inner], fill=(WHITE, WHITE, GOLD)[frame])
        if frame > 0:
            core = radius * (0.0, 0.42, 0.26)[frame]
            draw.ellipse([16 - core - 1, 16 - core - 1, 14 + core, 14 + core], fill=(WHITE, (255, 255, 230, 255),
                                                                                     (255, 244, 190, 255))[frame])
            for i in range(8):
                angle = math.pi * i / 4 + 0.3 * frame
                reach = radius + (2, 3, 4)[frame] * (1 if i % 2 else 0.5)
                draw.line([(15.5 + (radius - 1) * math.cos(angle), 15.5 + (radius - 1) * math.sin(angle)),
                           (15.5 + reach * math.cos(angle), 15.5 + reach * math.sin(angle))],
                          fill=(GOLD, GOLD, AMBER)[frame])
    else:
        color = (AMBER, red, smoke)[frame - 3]
        light = (GOLD, AMBER, (160, 116, 150, 255))[frame - 3]
        if frame == 3:
            for i in range(9):
                angle = 2 * math.pi * i / 9 + 0.5
                blob(draw, 16 + 6 * math.cos(angle), 16 + 6 * math.sin(angle), 2.5, red, AMBER)
            blob(draw, 15, 15, 3, (150, 96, 130, 255), (190, 140, 160, 255))
        elif frame == 4:
            for i in range(6):
                angle = 2 * math.pi * i / 6 + 1.1
                blob(draw, 16 + 6 * math.cos(angle), 16 + 6 * math.sin(angle), 2, smoke, (160, 116, 150, 255))
        for i in range((14, 10, 6)[frame - 3]):
            angle = 2 * math.pi * i / (14, 10, 6)[frame - 3] + rng.uniform(-0.2, 0.2)
            reach = radius * rng.uniform(0.75, 1.0)
            size = (2, 1.5, 1)[frame - 3]
            blob(draw, 16 + reach * math.cos(angle), 16 + reach * math.sin(angle), size, color, light)
        for i in range(5):
            angle = 2 * math.pi * i / 5 + frame
            draw.point((16 + (radius - 4) * math.cos(angle), 16 + (radius - 4) * math.sin(angle)),
                       fill=(255, 240, 200, (230, 170, 110)[frame - 3]))
    return image


def orb(frame):
    """A shot of a wasp: a magenta ball lit from the upper left, with a white core, pulsing, in a magenta light."""
    cell = Lit(CELL, CELL, SHADING.Light(glow=(255, 220, 250), dusk=(0.70, 0.50, 0.80)), None, selout=0)
    radius = 5 + frame
    draw = cell.part(cast=0, depth=3)
    draw.ellipse([16 - radius, 16 - radius, 15 + radius, 15 + radius], fill=MAGENTA)
    draw = cell.flat()
    draw.ellipse([13, 13, 18, 18], fill=(255, 190, 236, 255))
    draw.ellipse([14, 14, 17, 17], fill=WHITE)
    draw.point((16 - radius + 2, 16 - radius + 3), fill=(255, 214, 244, 255))
    cell.outline((96, 16, 88, 255))
    return haloed(cell.image(), MAGENTA, 2, 0.34)


def spark(frame):
    """A spark to take: a golden star of four points with a pale cross in it, twinkling, in a golden light."""
    image = Image.new("RGBA", (CELL, CELL), CLEAR)
    draw = ImageDraw.Draw(image)
    reach = 7 + 2 * frame
    waist = 2
    draw.polygon([(16, 16 - reach), (16 + waist, 16 - waist), (16 + reach, 16), (16 + waist, 16 + waist),
                  (16, 16 + reach), (16 - waist, 16 + waist), (16 - reach, 16), (16 - waist, 16 - waist)], fill=GOLD)
    draw.line([(16, 16 - reach + 2), (16, 16 + reach - 3)], fill=(255, 236, 160, 255))
    draw.line([(16 - reach + 2, 16), (16 + reach - 3, 16)], fill=(255, 236, 160, 255))
    draw.line([(17, 17), (16 + reach - 2, 17)], fill=AMBER)
    draw.line([(17, 17), (17, 16 + reach - 2)], fill=AMBER)
    draw.ellipse([13, 13, 18, 18], fill=WHITE)
    draw.point([(18, 18), (17, 18), (18, 17)], fill=(255, 236, 160, 255))
    if frame % 2:
        for dx, dy in ((-4, -4), (4, -4), (-4, 4), (4, 4)):
            draw.point((16 + dx, 16 + dy), fill=(255, 236, 160, 255))
    return haloed(outlined(image, AMBER), GOLD, 2, 0.3)


def bolt():
    """A shot of the moth: a short cyan beam with a white core, pointed ahead, in a blue light."""
    image = Image.new("RGBA", (CELL, CELL), CLEAR)
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle([8, 14, 24, 17], radius=2, fill=CYAN)
    draw.line([(9, 17), (22, 17)], fill=(70, 170, 240, 255))
    draw.line([(11, 15), (22, 15)], fill=WHITE)
    draw.line([(11, 16), (22, 16)], fill=WHITE)
    draw.point([(23, 15), (23, 16)], fill=(214, 250, 255, 255))
    return haloed(image, (80, 180, 255), 2, 0.4)


LIME = (120, 232, 110, 255)
LIME_DARK = (50, 150, 70, 255)
ORANGE = (255, 156, 48, 255)
ORANGE_DARK = (206, 96, 24, 255)
BADGE = (40, 24, 84, 255)


def bullet_spread():
    """A short bullet of the spread: an orange beam with a white core, pointed ahead, in an orange light."""
    image = Image.new("RGBA", (CELL, CELL), CLEAR)
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle([10, 14, 22, 17], radius=2, fill=ORANGE)
    draw.line([(11, 17), (21, 17)], fill=ORANGE_DARK)
    draw.line([(12, 15), (21, 15)], fill=(255, 244, 200, 255))
    draw.line([(12, 16), (21, 16)], fill=WHITE)
    draw.point([(22, 15), (22, 16)], fill=(255, 250, 224, 255))
    return haloed(image, ORANGE, 2, 0.4)


def bullet_around():
    """A bullet of the all-round: a green plasma drop with a white core, in a green light; it is shot every way."""
    image = Image.new("RGBA", (CELL, CELL), CLEAR)
    draw = ImageDraw.Draw(image)
    draw.ellipse([10, 12, 22, 19], fill=LIME)
    draw.arc([10, 12, 22, 19], 20, 160, fill=LIME_DARK)
    draw.ellipse([13, 14, 20, 17], fill=(210, 255, 200, 255))
    draw.ellipse([15, 15, 18, 16], fill=WHITE)
    return haloed(image, LIME, 2, 0.4)


def icon(kind):
    """The icon of a weapon, a round badge with a colored ring and the pattern of its shots: the bolts (a cyan beam), the
    spread (five orange rays in a fan) and the all-round (four green rays, ahead, up, down and behind). It is the
    pickup in the sky and the sign of the weapon in the display."""
    ring, ray, core = {"bolt": (CYAN, CYAN, WHITE), "spread": (ORANGE, ORANGE, (255, 244, 200, 255)),
                       "around": (LIME, LIME, (220, 255, 210, 255))}[kind]
    image = Image.new("RGBA", (CELL, CELL), CLEAR)
    draw = ImageDraw.Draw(image)
    draw.ellipse([3, 3, 28, 28], fill=BADGE, outline=ring, width=2)
    draw.arc([5, 5, 26, 26], 200, 250, fill=WHITE)
    if kind == "bolt":
        draw.rounded_rectangle([8, 14, 24, 17], radius=1, fill=ray)
        draw.line([(10, 15), (23, 15)], fill=core)
        draw.line([(10, 16), (23, 16)], fill=core)
        draw.polygon([(24, 12), (24, 19), (27, 15)], fill=ray)
    elif kind == "spread":
        for angle in (-24, -12, 0, 12, 24):
            radians = math.radians(angle)
            end = (9 + 15 * math.cos(radians), 16 - 15 * math.sin(radians))
            draw.line([(9, 16), end], fill=ray, width=2)
            draw.point([(round(end[0]), round(end[1]))], fill=core)
        draw.ellipse([7, 14, 11, 18], fill=core)
    else:
        for angle in (0, 45, -45, 180):
            radians = math.radians(angle)
            end = (16 + 9 * math.cos(radians), 16 - 9 * math.sin(radians))
            draw.line([(16, 16), end], fill=ray, width=2)
            draw.ellipse([round(end[0]) - 1, round(end[1]) - 1, round(end[0]) + 1, round(end[1]) + 1], fill=core)
        draw.ellipse([14, 14, 18, 18], fill=core)
    return haloed(image, ring, 2, 0.35)


def shield(full):
    """A shield of the display: a small pair of wings, bright and lit when held, dim when lost."""
    cell = Lit(CELL, CELL, GLOW, None, selout=0)
    color = WING_LIGHT if full else (70, 60, 110, 255)
    draw = cell.part(cast=0, depth=3)
    draw.polygon([(16, 12), (7, 8), (9, 20), (16, 23)], fill=color)
    draw = cell.part(cast=0, depth=3, shift=-1)
    draw.polygon([(16, 12), (25, 8), (23, 20), (16, 23)], fill=color)
    draw = cell.paint()
    for start, end in (((15, 14), (9, 11)), ((15, 18), (10, 17)), ((17, 14), (23, 11)), ((17, 18), (22, 17))):
        draw.line([start, end], fill=WING if full else (56, 48, 92, 255))
    draw = cell.flat()
    draw.line([(16, 10), (16, 24)], fill=GOLD if full else (110, 100, 140, 255))
    if full:
        draw.point((16, 11), fill=(255, 244, 190, 255))
    cell.outline(OUTLINE)
    return cell.image()


def effects():
    """Effects sheet, 8 columns by 3 rows: six frames of explosion and two of orb, then four of spark, the bolt, a
    held shield and a lost one, the bullets of the spread and of the all-round, and the icons of the three weapons."""
    image = sheet(8, 3)
    cells = [burst(frame) for frame in range(6)] + [orb(0), orb(1)]
    cells += [spark(frame) for frame in range(4)] + [bolt(), shield(True), shield(False)]
    cells += [bullet_spread(), bullet_around(), icon("bolt"), icon("spread"), icon("around")]
    for index, cell in enumerate(cells):
        paste(image, index, cell, 8)
    return image


def hex_color(color):
    """Writes a color as #RRGGBB."""
    return "#%02X%02X%02X" % color[:3]


def write_sheet(name, definition):
    """Writes a sheet definition file of the engine."""
    document = {"format": "lionengine.sheet", "version": 1}
    document.update(definition)
    with open(os.path.join(SHEETS, name), "w", encoding="utf-8", newline="\n") as out:
        json.dump(document, out, indent=2)
        out.write("\n")


def wasp_template():
    """The template of the wasp: each shade of the three shell colors of the drone to the same shade of its own."""
    entries = SHADING.template(GLOW, {TEAL: WASP, TEAL_DARK: WASP_DARK, TEAL_LIGHT: WASP_LIGHT})
    return {hex_color(source): hex_color(target) for source, target in entries.items()}


def sheets():
    """Sheet definitions: the grid of each image, its named animations and, for the foes, the colors of the wasp."""
    write_sheet("font.json", {
        "comment": "The font: 16 columns by 6 rows of 8 by 10 pixels, the characters of GameText.CHARACTERS in order.",
        "image": "images/font.png", "cellWidth": 8, "cellHeight": 10})
    write_sheet("moth.json", {
        "comment": "The moth: four frames of 48 by 32 pixels, its wings beating.",
        "image": "images/moth.png", "cellWidth": 48, "cellHeight": 32,
        "animations": {"fly": {"frames": [0, 1, 2, 3], "frameDuration": 0.07, "loop": "loop"}}})
    write_sheet("foes.json", {
        "comment": "The drone: four frames of 32 by 32 pixels; the template wasp maps the shades of its three shell "
                   "colors.",
        "image": "images/foes.png", "cellWidth": CELL, "cellHeight": CELL,
        "animations": {"drone": {"frames": [0, 1, 2, 3], "frameDuration": 0.09, "loop": "loop"}},
        "templates": {"wasp": wasp_template()}})
    write_sheet("rocks.json", {
        "comment": "The rock and the pebble, each in a cell of 64 by 64 pixels.",
        "image": "images/rocks.png", "cellWidth": 64, "cellHeight": 64})
    write_sheet("effects.json", {
        "comment": "Explosion, orb, spark, bolt, shields, the bullets of the weapons found and the icons of the weapons, "
                   "in cells of 32 by 32 pixels.",
        "image": "images/effects.png", "cellWidth": CELL, "cellHeight": CELL,
        "animations": {
            "burst": {"frames": [0, 1, 2, 3, 4, 5], "frameDuration": 0.05,
                      "frameDurations": [0.04, 0.04, 0.05, 0.06, 0.07, 0.09], "loop": "once"},
            "orb": {"frames": [6, 7], "frameDuration": 0.1, "loop": "loop"},
            "spark": {"frames": [8, 9, 10, 11], "frameDuration": 0.08, "loop": "ping-pong"}}})


def write_wav(name, samples):
    """Writes mono 16-bit PCM at 22.05 kHz."""
    with wave.open(os.path.join(SOUNDS, name), "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(b"".join(struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32000)) for s in samples))


def sounds():
    """Effects: shot, hit, burst, hurt, spark, start, clear, game over and menu."""
    write_wav("shot.wav", sweep(1500, 520, 0.09, "square", 5.0, 0.3))
    write_wav("hit.wav", mix((0.0, note(0, 0.06, "noise", 9.0, 0.3)), (0.0, sweep(420, 300, 0.06, "square", 6.0, 0.25))))
    write_wav("burst.wav", mix((0.0, note(0, 0.34, "noise", 5.0, 0.55)), (0.0, sweep(220, 50, 0.3, "sine", 4.0, 0.6))))
    write_wav("hurt.wav", mix((0.0, sweep(600, 90, 0.5, "square", 2.5, 0.5, wobble=0.08)),
                              (0.0, note(0, 0.4, "noise", 4.0, 0.35))))
    write_wav("spark.wav", mix(*melody([(7, 1), (12, 1), (16, 1), (19, 2)], 0.05, "triangle", 2.5, 0.6)))
    write_wav("start.wav", mix(*melody([(0, 1), (4, 1), (7, 1), (12, 3)], 0.09, "square", 3.0, 0.3, duty=0.25),
                               *melody([(-24, 3), (-17, 3)], 0.09, "triangle", 1.5, 0.5)))
    clear = [(7, 1), (12, 1), (16, 1), (19, 2), (16, 1), (19, 1), (24, 5)]
    write_wav("clear.wav", mix(*melody(clear, 0.11, "square", 2.2, 0.3, duty=0.25),
                               *melody([(-17, 4), (-12, 3), (-5, 5)], 0.11, "triangle", 1.2, 0.5)))
    over = [(12, 2), (8, 2), (5, 2), (3, 2), (0, 6)]
    write_wav("over.wav", mix(*melody(over, 0.14, "square", 1.8, 0.3, duty=0.3),
                              (0.0, note(0, 0.9, "noise", 3.0, 0.4)),
                              (0.0, sweep(180, 36, 0.9, "sine", 2.0, 0.6))))
    write_wav("menu.wav", sweep(980, 1320, 0.04, volume=0.35, decay=5.0))


LEAD = [(12, 3), (15, 1), (19, 2), (17, 2), (15, 3), (12, 1), (10, 4),
        (8, 3), (12, 1), (15, 2), (17, 2), (19, 3), (20, 1), (19, 4),
        (24, 3), (22, 1), (19, 2), (15, 2), (17, 3), (15, 1), (12, 4),
        (10, 2), (12, 2), (15, 2), (10, 2), (12, 8)]


def music():
    """A floating loop at 126 beats per minute in A minor: a pulsing bass, a rising arpeggio, soft chords, an original
    lead in the second half and light drums. 16 bars, Am F C G four times; written to WAV, then encoded to OGG Vorbis
    by ffmpeg."""
    beat = 60.0 / 126.0
    eighth = beat / 2
    bars = 16
    total = int(bars * 4 * beat * RATE)
    out = [0.0] * total
    roots = [0, -4, 3, -2]
    thirds = [3, 4, 4, 4]

    def add(start, samples):
        offset = int(start * RATE)
        for i, value in enumerate(samples):
            out[(offset + i) % total] += value

    def pitch(semitone):
        return 440.0 * 2 ** (semitone / 12)

    for bar in range(bars):
        chord = bar % 4
        root = roots[chord]
        bar_start = bar * 4 * beat
        for tone in (0, thirds[chord], 7):
            add(bar_start, note(pitch(root - 12 + tone), 4 * beat, "sine", 1.2, 0.07, attack=0.08))
        for i in range(8):
            add(bar_start + i * eighth, note(pitch(root - 24), eighth * 0.8, "triangle", 4.0, 0.3))
            if bar >= 2:
                arp = (0, 7, 12, thirds[chord] + 12, 19, 12, thirds[chord] + 12, 7)[i]
                add(bar_start + i * eighth, note(pitch(root + arp), eighth * 0.9, "square", 6.0, 0.07, duty=0.2))
        if bar >= 4:
            for i in range(4):
                add(bar_start + i * beat, sweep(130, 44, 0.15, "sine", 6.0, 0.5))
                add(bar_start + i * beat + eighth, note(0, 0.04, "noise", 12.0, 0.07))
            add(bar_start + 2 * beat, note(0, 0.12, "noise", 9.0, 0.12))
    time = 8 * 4 * beat
    for semitone, steps in LEAD:
        add(time, note(pitch(semitone), eighth * steps * 0.95, "triangle", 1.6, 0.2))
        time += eighth * steps
    peak = max(abs(value) for value in out)
    out = [value / peak * 0.9 for value in out]
    temporary = os.path.join(SOUNDS, "music-source.wav")
    write_wav("music-source.wav", out)
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", temporary, "-c:a", "libvorbis", "-q:a", "3",
                    "-bitexact", "-map_metadata", "-1", os.path.join(SOUNDS, "music.ogg")], check=True)
    os.remove(temporary)


def main():
    for folder in (IMAGES, SHEETS, SOUNDS):
        os.makedirs(folder, exist_ok=True)
    font().save(os.path.join(IMAGES, "font.png"))
    nebula().save(os.path.join(IMAGES, "nebula.png"))
    stars(21, 260, False).save(os.path.join(IMAGES, "stars-far.png"))
    stars(22, 70, True).save(os.path.join(IMAGES, "stars-near.png"))
    moths = sheet(4, 1, 48, 32)
    foes = sheet(4, 1)
    for frame in range(4):
        paste(moths, frame, moth(frame), 4)
        paste(foes, frame, drone(frame), 4)
    moths.save(os.path.join(IMAGES, "moth.png"))
    foes.save(os.path.join(IMAGES, "foes.png"))
    rocks = sheet(2, 1, 64, 64)
    paste(rocks, 0, rock(27, 5), 2)
    paste(rocks, 1, rock(13, 6), 2)
    rocks.save(os.path.join(IMAGES, "rocks.png"))
    effects().save(os.path.join(IMAGES, "effects.png"))
    Image.new("RGBA", (4, 4), WHITE).save(os.path.join(IMAGES, "white.png"))
    sheets()
    sounds()
    music()
    return 0


if __name__ == "__main__":
    sys.exit(main())
