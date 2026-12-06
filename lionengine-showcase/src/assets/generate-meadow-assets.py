#!/usr/bin/env python3
"""Generates the assets of the Fox Hop showcase game (images, sounds and music), deterministically.

Usage (from the repository root, Python 3 with Pillow, and ffmpeg with libvorbis for the music):
    python3 -I lionengine-showcase/src/assets/generate-meadow-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/meadow/: images/*.png,
sounds/*.wav and sounds/music.ogg. Everything is drawn or synthesized here, without third-party material and without
AI model, so the assets share the license of the repository. The sheets have cells of 32 by 32 pixels (one meter of
the game); the fox faces right, the monsters face left. The clouds are a strip that repeats side by side. The 5 by 7 glyphs of the font come from the Neon Rally script
of the same folder, given a dark outline here; the tone shapes come from the Pearl Puff script. The level itself,
levels/meadow.tmj with its tileset levels/meadow.tsj, is edited in Tiled.
"""
import importlib.util
import math
import os
import random
import struct
import subprocess
import sys
import wave

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "meadow")
IMAGES = os.path.join(ROOT, "images")
SOUNDS = os.path.join(ROOT, "sounds")

WIDTH, HEIGHT = 640, 360
CELL = 32
RATE = 22050

OUTLINE = (40, 26, 20, 255)
GRASS = (98, 196, 72, 255)
GRASS_LIGHT = (150, 228, 104, 255)
GRASS_DARK = (52, 140, 52, 255)
DIRT = (150, 96, 52, 255)
DIRT_DARK = (112, 68, 36, 255)
DIRT_LIGHT = (184, 128, 74, 255)
FOX = (240, 128, 36, 255)
FOX_DARK = (186, 84, 22, 255)
CREAM = (255, 244, 220, 255)
BLACK = (24, 20, 24, 255)


def load(name):
    """Loads another generator script of this folder as a module."""
    spec = importlib.util.spec_from_file_location(name.replace("-", "_"), os.path.join(HERE, name))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


RALLY = load("generate-assets.py")
REEF = load("generate-reef-assets.py")
note, sweep, mix, melody = REEF.note, REEF.sweep, REEF.mix, REEF.melody


def sheet(columns, rows, width=CELL, height=CELL):
    """A transparent sheet."""
    return Image.new("RGBA", (columns * width, rows * height), (0, 0, 0, 0))


def paste(target, cell, image, columns, width=CELL, height=CELL):
    """Pastes an image into a cell of a sheet."""
    target.alpha_composite(image, ((cell % columns) * width, (cell // columns) * height))


def font():
    """Font sheet: 16 columns by 6 rows of 8 by 10 cells, the characters of the Neon Rally script: white glyphs, two pixels wide per
    column of the 5 by 7 glyphs only where room allows, with a dark brown outline."""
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
                        pixels[left + px, top + py] = (60, 30, 12, 255)
        for x, y in lit:
            level = 255 - (y - 1) * 6
            pixels[left + x, top + y] = (255, level, int(level * 0.86), 255)
    return image


def periodic(x, waves):
    """A sum of sines that repeats every WIDTH pixels: waves are (period count, amplitude, phase)."""
    return sum(amplitude * math.sin(2 * math.pi * count * x / WIDTH + phase) for count, amplitude, phase in waves)


def sky():
    """The sky: a blue gradient, lighter near the horizon, and a warm sun with a halo."""
    image = Image.new("RGBA", (WIDTH, HEIGHT))
    draw = ImageDraw.Draw(image)
    for y in range(HEIGHT):
        t = y / (HEIGHT - 1)
        draw.line([(0, y), (WIDTH, y)], fill=(int(84 + 120 * t), int(164 + 72 * t), int(246 + 6 * t), 255))
    for radius, alpha in ((46, 40), (36, 70), (28, 255)):
        halo = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0))
        ImageDraw.Draw(halo).ellipse([540 - radius, 60 - radius, 540 + radius, 60 + radius],
                                     fill=(255, 246, 170, alpha))
        image.alpha_composite(halo)
    return image


def ridge(height, waves, base, color, light=None, snow=None):
    """A layer of the background: a ridge line from a periodic wave, filled under it, repeating horizontally."""
    image = Image.new("RGBA", (WIDTH, height), (0, 0, 0, 0))
    pixels = image.load()
    for x in range(WIDTH):
        top = int(base + periodic(x, waves))
        for y in range(max(0, top), height):
            shade = color
            if light is not None and y - top < 3:
                shade = light
            if snow is not None and top < snow[0] and y - top < snow[1]:
                shade = (240, 246, 255, 255)
            pixels[x, y] = shade
    return image


def mountains():
    """Far mountains, blue and purple, their peaks snowy."""
    image = ridge(210, [(3, 34, 0.4), (7, 18, 1.9), (13, 7, 0.3)], 80, (126, 140, 206, 255), snow=(70, 12))
    image.alpha_composite(ridge(210, [(5, 22, 2.6), (11, 10, 0.8)], 130, (104, 118, 186, 255)))
    return image


def hills():
    """Rolling green hills with lighter crests and a few darker bushes."""
    image = ridge(160, [(4, 26, 1.2), (9, 10, 0.2)], 60, (112, 200, 96, 255), light=(156, 226, 128, 255))
    draw = ImageDraw.Draw(image)
    rng = random.Random(5)
    for _ in range(14):
        x, y = rng.randrange(WIDTH), rng.randrange(80, 150)
        draw.ellipse([x - 9, y - 6, x + 9, y + 6], fill=(78, 168, 80, 255))
    image.alpha_composite(ridge(160, [(6, 16, 0.7), (14, 6, 2.0)], 110, (84, 178, 84, 255),
                                light=(128, 210, 110, 255)))
    return image


def trees():
    """The edge of a forest: rows of round crowns on trunks, repeating horizontally."""
    image = Image.new("RGBA", (WIDTH, 110), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    rng = random.Random(11)
    for row, (base, color, light) in enumerate(((44, (48, 132, 72, 255), (70, 160, 86, 255)),
                                                 (64, (36, 112, 62, 255), (56, 140, 74, 255)))):
        for index in range(20):
            x = index * 32 + row * 16 + rng.randrange(-6, 6)
            radius = rng.randrange(14, 22)
            top = base - radius + rng.randrange(-6, 6)
            for shift in (-WIDTH, 0, WIDTH):
                cx = x + shift
                draw.rectangle([cx - 2, top + radius, cx + 2, 110], fill=(92, 60, 40, 255))
                draw.ellipse([cx - radius, top, cx + radius, top + radius * 2], fill=color)
                draw.ellipse([cx - radius + 4, top + 3, cx + radius - 8, top + radius], fill=light)
    draw.rectangle([0, 84, WIDTH, 110], fill=(36, 112, 62, 255))
    return image


def clouds():
    """Puffy clouds, white with a soft blue shade under them, on a strip the width of the frame and 140 pixels high
    that repeats side by side (the game scrolls and drifts it as a parallax layer)."""
    image = Image.new("RGBA", (WIDTH, 140), (0, 0, 0, 0))
    shapes = [[(30, 28, 18), (50, 22, 20), (70, 28, 15)],
              [(24, 30, 14), (44, 24, 18), (62, 20, 16), (78, 30, 12)],
              [(36, 28, 16), (58, 26, 18)]]
    places = [(20, 20), (190, 70), (330, 5), (470, 50), (590, 85)]
    for index, (left, top) in enumerate(places):
        cloud = Image.new("RGBA", (96, 48), (0, 0, 0, 0))
        draw = ImageDraw.Draw(cloud)
        puffs = shapes[index % len(shapes)]
        for x, y, r in puffs:
            draw.ellipse([x - r, y - r + 3, x + r, y + r + 3], fill=(196, 222, 248, 255))
        for x, y, r in puffs:
            draw.ellipse([x - r, y - r, x + r, y + r - 2], fill=(255, 255, 255, 255))
        for shift in (0, -WIDTH):
            image.paste(cloud, (left + shift, top), cloud)
    return image


def ground_tile(dirt, open_left, open_right):
    """A ground tile: grass on top (unless dirt), dirt with pebbles, a dark rounded edge on an open side."""
    tile = Image.new("RGBA", (CELL, CELL), DIRT)
    draw = ImageDraw.Draw(tile)
    rng = random.Random(3)
    for _ in range(9):
        x, y = rng.randrange(2, 30), rng.randrange(4 if dirt else 12, 30)
        draw.rectangle([x, y, x + 1, y + 1], fill=DIRT_DARK)
        draw.point((x, y), fill=DIRT_LIGHT)
    if not dirt:
        draw.rectangle([0, 0, 31, 8], fill=GRASS)
        draw.line([(0, 0), (31, 0)], fill=GRASS_LIGHT)
        for x in range(0, 32, 4):
            draw.polygon([(x, 8), (x + 2, 12), (x + 4, 8)], fill=GRASS)
            draw.point((x + 1, 2), fill=GRASS_LIGHT)
        draw.line([(0, 9), (31, 9)], fill=GRASS_DARK)
    if open_left:
        draw.line([(0, 0 if dirt else 2), (0, 31)], fill=OUTLINE)
        draw.line([(1, 0 if dirt else 2), (1, 31)], fill=DIRT_DARK)
        if not dirt:
            draw.rectangle([0, 0, 1, 1], fill=(0, 0, 0, 0))
    if open_right:
        draw.line([(31, 0 if dirt else 2), (31, 31)], fill=OUTLINE)
        draw.line([(30, 0 if dirt else 2), (30, 31)], fill=DIRT_DARK)
        if not dirt:
            draw.rectangle([30, 0, 31, 1], fill=(0, 0, 0, 0))
    return tile


def block(face, light, dark, outline=OUTLINE):
    """A bevelled block."""
    tile = Image.new("RGBA", (CELL, CELL), face)
    draw = ImageDraw.Draw(tile)
    draw.rectangle([0, 0, 31, 31], outline=outline)
    draw.line([(1, 1), (30, 1)], fill=light)
    draw.line([(1, 1), (1, 30)], fill=light)
    draw.line([(1, 30), (30, 30)], fill=dark)
    draw.line([(30, 1), (30, 30)], fill=dark)
    return tile


def stone():
    """A grey stone block with cracks."""
    tile = block((150, 150, 160, 255), (200, 200, 210, 255), (100, 100, 112, 255))
    draw = ImageDraw.Draw(tile)
    draw.line([(8, 6), (12, 12), (10, 18)], fill=(110, 110, 122, 255))
    draw.line([(22, 20), (26, 26)], fill=(110, 110, 122, 255))
    return tile


def brick():
    """Red bricks in staggered rows, light mortar."""
    tile = Image.new("RGBA", (CELL, CELL), (230, 214, 186, 255))
    draw = ImageDraw.Draw(tile)
    for row in range(4):
        offset = 0 if row % 2 == 0 else 8
        for column in range(-1, 3):
            x = column * 16 + offset
            draw.rectangle([x + 1, row * 8 + 1, x + 15, row * 8 + 7], fill=(196, 84, 52, 255))
            draw.line([(x + 1, row * 8 + 1), (x + 14, row * 8 + 1)], fill=(232, 128, 88, 255))
    draw.rectangle([0, 0, 31, 31], outline=OUTLINE)
    return tile


def bonus(used):
    """A bonus block: gold with an acorn emblem, or brown and dented once used."""
    if used:
        tile = block((140, 98, 60, 255), (170, 124, 80, 255), (100, 66, 40, 255))
        draw = ImageDraw.Draw(tile)
        for x, y in ((5, 5), (25, 5), (5, 25), (25, 25)):
            draw.rectangle([x, y, x + 1, y + 1], fill=(80, 52, 30, 255))
        return tile
    tile = block((246, 190, 52, 255), (255, 236, 140, 255), (196, 132, 24, 255))
    draw = ImageDraw.Draw(tile)
    for x, y in ((4, 4), (26, 4), (4, 26), (26, 26)):
        draw.rectangle([x, y, x + 1, y + 1], fill=(150, 96, 20, 255))
    draw.ellipse([10, 13, 21, 25], fill=(170, 100, 40, 255), outline=OUTLINE)
    draw.chord([9, 8, 22, 18], 180, 360, fill=(110, 66, 30, 255), outline=OUTLINE)
    draw.line([(15, 5), (15, 8)], fill=OUTLINE, width=2)
    draw.point((13, 16), fill=(220, 160, 90, 255))
    return tile


def plank(left, right):
    """A wooden plank across the top of the tile, nailed, its ends rounded."""
    tile = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    draw = ImageDraw.Draw(tile)
    x0 = 2 if left else 0
    x1 = 29 if right else 31
    draw.rectangle([x0, 0, x1, 9], fill=(196, 140, 80, 255))
    draw.line([(x0, 0), (x1, 0)], fill=(232, 186, 120, 255))
    draw.line([(x0, 9), (x1, 9)], fill=(120, 76, 40, 255))
    draw.line([(x0, 4), (x1, 4)], fill=(168, 112, 62, 255))
    for x in (6, 26):
        draw.point((x, 2), fill=(70, 60, 60, 255))
        draw.point((x, 7), fill=(70, 60, 60, 255))
    if left:
        draw.line([(2, 0), (2, 9)], fill=OUTLINE)
        draw.rectangle([6, 10, 8, 18], fill=(120, 76, 40, 255))
    if right:
        draw.line([(29, 0), (29, 9)], fill=OUTLINE)
        draw.rectangle([23, 10, 25, 18], fill=(120, 76, 40, 255))
    return tile


def flower(petal):
    """A flower on its stem, standing on the ground of the tile under it."""
    tile = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    draw = ImageDraw.Draw(tile)
    draw.line([(16, 31), (16, 18)], fill=GRASS_DARK, width=2)
    draw.ellipse([17, 24, 23, 28], fill=GRASS)
    for dx, dy in ((-4, 0), (4, 0), (0, -4), (0, 4)):
        draw.ellipse([14 + dx, 14 + dy, 19 + dx, 19 + dy], fill=petal, outline=OUTLINE)
    draw.ellipse([14, 14, 19, 19], fill=(255, 220, 60, 255), outline=OUTLINE)
    return tile


def grass():
    """A tuft of tall grass."""
    tile = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    draw = ImageDraw.Draw(tile)
    for x, top, lean in ((8, 16, -3), (12, 12, -1), (16, 10, 1), (20, 14, 3), (24, 18, 4)):
        draw.polygon([(x - 2, 31), (x + lean, top), (x + 2, 31)], fill=GRASS_DARK if x % 8 else GRASS)
    return tile


def bush():
    """A round bush with berries."""
    tile = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    draw = ImageDraw.Draw(tile)
    for x, y, r in ((9, 22, 8), (23, 22, 8), (16, 16, 10)):
        draw.ellipse([x - r, y - r, x + r, y + r], fill=GRASS_DARK, outline=(30, 90, 40, 255))
    draw.ellipse([8, 12, 24, 26], fill=GRASS)
    for x, y in ((12, 18), (20, 15), (18, 23)):
        draw.ellipse([x, y, x + 2, y + 2], fill=(220, 40, 60, 255))
    draw.rectangle([2, 30, 29, 31], fill=GRASS_DARK)
    return tile


def sign():
    """A wooden sign with an arrow to the right."""
    tile = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    draw = ImageDraw.Draw(tile)
    draw.rectangle([14, 14, 17, 31], fill=(120, 76, 40, 255), outline=OUTLINE)
    draw.rectangle([4, 4, 27, 16], fill=(206, 152, 90, 255), outline=OUTLINE)
    draw.polygon([(9, 9), (19, 9), (19, 7), (23, 10), (19, 13), (19, 11), (9, 11)], fill=(255, 250, 240, 255))
    return tile


def tiles():
    """The tileset: 8 by 3 cells (see Tiles.java)."""
    image = sheet(8, 3)
    for index in range(8):
        paste(image, index, ground_tile(index >= 4, index & 1, index & 2), 8)
    paste(image, 8, stone(), 8)
    paste(image, 9, brick(), 8)
    paste(image, 10, bonus(False), 8)
    paste(image, 11, bonus(True), 8)
    paste(image, 12, plank(True, False), 8)
    paste(image, 13, plank(False, False), 8)
    paste(image, 14, plank(False, True), 8)
    paste(image, 16, flower((236, 64, 72, 255)), 8)
    paste(image, 17, flower((255, 236, 90, 255)), 8)
    paste(image, 18, grass(), 8)
    paste(image, 19, bush(), 8)
    paste(image, 20, sign(), 8)
    paste(image, 21, plank(True, True), 8)
    return image


def fox(pose, frame):
    """The fox, facing right, standing on the bottom of the cell. Poses: stand, run, jump, fall, hurt, thrown."""
    cell = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    draw = ImageDraw.Draw(cell)
    bob = (0, 0, 1, 1)[frame] if pose == "stand" else (0, 1, 0, 1)[frame] if pose == "run" else 0
    tail_up = pose in ("jump", "fall", "thrown")
    tail = [(1, 10 + bob), (13, 22 + bob)] if tail_up else [(0, 15 + bob), (12, 25 + bob)]
    draw.ellipse(tail, fill=FOX, outline=OUTLINE)
    tip = (tail[0][0] + 1, tail[0][1] + 1, tail[0][0] + 6, tail[0][1] + 6)
    draw.ellipse(tip, fill=CREAM)
    legs = {
        "stand": ((11, 26, 13, 31), (19, 26, 21, 31)),
        "run": (((8, 25, 10, 30), (21, 26, 23, 31)), ((11, 26, 13, 31), (18, 25, 20, 30)),
                ((14, 26, 16, 31), (15, 26, 17, 31)), ((10, 26, 12, 31), (22, 25, 24, 29)))[frame],
        "jump": ((9, 23, 11, 27), (20, 24, 22, 28)),
        "fall": ((10, 26, 12, 31), (20, 26, 22, 31)),
        "hurt": ((10, 26, 12, 31), (19, 26, 21, 31)),
        "thrown": ((9, 22, 11, 26), (21, 22, 23, 26)),
    }[pose]
    for x0, y0, x1, y1 in legs:
        draw.rectangle([x0, y0, x1, y1], fill=FOX_DARK, outline=OUTLINE)
    draw.ellipse([8, 15 + bob, 24, 28 + bob], fill=FOX, outline=OUTLINE)
    draw.ellipse([13, 20 + bob, 21, 27 + bob], fill=CREAM)
    head = 4 + bob - (1 if pose == "jump" else 0)
    draw.polygon([(17, head + 2), (19, head - 4), (22, head + 1)], fill=FOX, outline=OUTLINE)
    draw.polygon([(24, head + 1), (27, head - 4), (28, head + 3)], fill=FOX, outline=OUTLINE)
    draw.ellipse([16, head, 29, head + 12], fill=FOX, outline=OUTLINE)
    draw.polygon([(25, head + 6), (31, head + 8), (25, head + 11)], fill=CREAM, outline=OUTLINE)
    draw.point((31, head + 8), fill=BLACK)
    draw.ellipse([18, head + 7, 24, head + 12], fill=CREAM)
    if pose == "hurt" or pose == "thrown":
        draw.line([(22, head + 3), (25, head + 6)], fill=BLACK)
        draw.line([(25, head + 3), (22, head + 6)], fill=BLACK)
    elif pose == "stand" and frame == 3:
        draw.line([(22, head + 5), (25, head + 5)], fill=BLACK)
    else:
        draw.rectangle([23, head + 3, 24, head + 5], fill=BLACK)
    return cell


def foxes():
    """The fox sheet: a row standing, a row running, then jump, fall, hurt and thrown."""
    image = sheet(4, 3)
    for frame in range(4):
        paste(image, frame, fox("stand", frame), 4)
        paste(image, 4 + frame, fox("run", frame), 4)
    for index, pose in enumerate(("jump", "fall", "hurt", "thrown")):
        paste(image, 8 + index, fox(pose, 0), 4)
    return image


def hedgehog(frame, flat=False):
    """A hedgehog facing left: a brown spiky dome, a cream face, a black nose; flat once stomped."""
    cell = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    draw = ImageDraw.Draw(cell)
    if flat:
        draw.ellipse([3, 24, 29, 31], fill=(120, 82, 56, 255), outline=OUTLINE)
        draw.line([(8, 27), (11, 26)], fill=BLACK)
        draw.line([(8, 26), (11, 27)], fill=BLACK)
        return cell
    step = (0, 1, 0, -1)[frame]
    for x in range(8, 28, 4):
        draw.polygon([(x - 3, 16), (x + 1, 7 + (x % 8) // 4), (x + 3, 16)], fill=(98, 64, 44, 255), outline=OUTLINE)
    draw.ellipse([6, 11, 29, 29], fill=(120, 82, 56, 255), outline=OUTLINE)
    draw.ellipse([2, 17, 15, 28], fill=(240, 214, 170, 255), outline=OUTLINE)
    draw.ellipse([1, 20, 4, 23], fill=BLACK)
    draw.rectangle([8, 19, 9, 21], fill=BLACK)
    draw.rectangle([10 + step, 28, 13 + step, 31], fill=(70, 46, 32, 255))
    draw.rectangle([20 - step, 28, 23 - step, 31], fill=(70, 46, 32, 255))
    return cell


def beetle(frame, flat=False):
    """A beetle facing left: a shiny violet shell and a black head; on its back once stomped."""
    cell = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    draw = ImageDraw.Draw(cell)
    if flat:
        draw.chord([5, 18, 27, 34], 180, 360, fill=(110, 70, 170, 255), outline=OUTLINE)
        for x in (9, 15, 21):
            draw.line([(x, 20), (x - 2, 15)], fill=BLACK)
        return cell
    step = frame % 2
    for x in (10, 16, 22):
        draw.line([(x, 26), (x - 3 + step * 2, 31)], fill=BLACK, width=2)
    draw.chord([7, 10, 29, 34], 180, 360, fill=(126, 82, 196, 255), outline=OUTLINE)
    draw.line([(18, 11), (18, 22)], fill=(80, 50, 140, 255))
    draw.ellipse([11, 13, 16, 17], fill=(210, 190, 255, 255))
    draw.ellipse([1, 16, 11, 27], fill=(40, 34, 48, 255), outline=OUTLINE)
    draw.rectangle([3, 19, 4, 21], fill=(255, 255, 255, 255))
    draw.line([(4, 17), (1, 12)], fill=BLACK)
    return cell


def bee(frame, dazed=False):
    """A bee facing left: a striped yellow body, a stinger at the back, wings flapping."""
    cell = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    draw = ImageDraw.Draw(cell)
    wing = (2, 6, 10, 6)[frame] if not dazed else 6
    draw.ellipse([12, wing, 22, wing + 10], fill=(220, 240, 255, 200), outline=(120, 150, 190, 255))
    draw.polygon([(26, 18), (31, 20), (26, 22)], fill=BLACK)
    draw.ellipse([6, 12, 28, 27], fill=(255, 210, 40, 255), outline=OUTLINE)
    for x in (14, 20):
        draw.rectangle([x, 13, x + 2, 26], fill=BLACK)
    draw.ellipse([2, 13, 12, 24], fill=(255, 210, 40, 255), outline=OUTLINE)
    if dazed:
        draw.line([(4, 16), (7, 19)], fill=BLACK)
        draw.line([(7, 16), (4, 19)], fill=BLACK)
    else:
        draw.rectangle([4, 16, 5, 18], fill=BLACK)
    draw.line([(5, 13), (3, 8)], fill=BLACK)
    return cell


def bat(frame, dazed=False):
    """A bat, its wings up, level, down and level."""
    cell = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    draw = ImageDraw.Draw(cell)
    tip = (6, 14, 22, 14)[frame] if not dazed else 22
    color = (96, 70, 120, 255)
    draw.polygon([(13, 16), (1, tip), (4, 20), (8, 18), (11, 22)], fill=color, outline=OUTLINE)
    draw.polygon([(19, 16), (31, tip), (28, 20), (24, 18), (21, 22)], fill=color, outline=OUTLINE)
    draw.ellipse([10, 11, 22, 25], fill=(120, 92, 146, 255), outline=OUTLINE)
    draw.polygon([(11, 13), (12, 7), (15, 12)], fill=color, outline=OUTLINE)
    draw.polygon([(17, 12), (20, 7), (21, 13)], fill=color, outline=OUTLINE)
    if dazed:
        for x in (12, 17):
            draw.line([(x, 15), (x + 3, 18)], fill=(255, 255, 255, 255))
            draw.line([(x + 3, 15), (x, 18)], fill=(255, 255, 255, 255))
    else:
        draw.rectangle([13, 16, 14, 17], fill=(255, 230, 80, 255))
        draw.rectangle([18, 16, 19, 17], fill=(255, 230, 80, 255))
        draw.point((15, 21), fill=(255, 255, 255, 255))
        draw.point((17, 21), fill=(255, 255, 255, 255))
    return cell


def monsters():
    """The monsters sheet: four frames per kind (hedgehog, beetle, bee, bat), then the defeated ones."""
    image = sheet(4, 5)
    for frame in range(4):
        paste(image, frame, hedgehog(frame), 4)
        paste(image, 4 + frame, beetle(frame), 4)
        paste(image, 8 + frame, bee(frame), 4)
        paste(image, 12 + frame, bat(frame), 4)
    paste(image, 16, hedgehog(0, True), 4)
    paste(image, 17, beetle(0, True), 4)
    paste(image, 18, bee(1, True), 4)
    paste(image, 19, bat(1, True), 4)
    return image


def coin(frame, size=CELL):
    """A gold coin turning: full, narrow, edge, narrow."""
    cell = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(cell)
    scale = size / CELL
    half = (9, 6, 2, 6)[frame] * scale
    center, top, bottom = size / 2, 6 * scale, 26 * scale
    draw.ellipse([center - half, top, center + half, bottom], fill=(250, 200, 40, 255), outline=OUTLINE)
    if half > 3:
        draw.ellipse([center - half + 3 * scale, top + 3 * scale, center + half - 3 * scale, bottom - 3 * scale],
                     outline=(255, 240, 150, 255))
        draw.line([(center, top + 6 * scale), (center, bottom - 6 * scale)], fill=(200, 140, 20, 255),
                  width=max(1, int(2 * scale)))
    return cell


def heart(size, color=(236, 52, 76, 255), outline=OUTLINE, cell_size=CELL):
    """A heart of a given width, centered in its cell."""
    cell = Image.new("RGBA", (cell_size, cell_size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(cell)
    c = cell_size / 2
    r = size / 4
    top = c - size / 3
    draw.ellipse([c - 2 * r, top, c, top + 2 * r], fill=color, outline=outline)
    draw.ellipse([c, top, c + 2 * r, top + 2 * r], fill=color, outline=outline)
    draw.polygon([(c - 2 * r + 0.5, top + r + 1), (c + 2 * r - 0.5, top + r + 1), (c, top + size)], fill=color,
                 outline=outline)
    draw.ellipse([c - 2 * r + 1, top + 1, c - 1, top + 2 * r - 1], fill=color)
    draw.ellipse([c + 1, top + 1, c + 2 * r - 1, top + 2 * r - 1], fill=color)
    if size > 8:
        draw.ellipse([c - 1.5 * r, top + r * 0.5, c - r * 0.7, top + r * 1.2], fill=(255, 190, 200, 255))
    return cell


def mark(frame):
    """The mark of a hit: a star burst growing and fading."""
    cell = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    draw = ImageDraw.Draw(cell)
    radius = (6, 10, 13, 15)[frame]
    alpha = (255, 230, 170, 100)[frame]
    points = []
    for i in range(16):
        angle = math.pi * i / 8
        r = radius if i % 2 == 0 else radius * 0.45
        points.append((16 + r * math.cos(angle), 16 + r * math.sin(angle)))
    draw.polygon(points, fill=(255, 250, 200, alpha), outline=(255, 170, 40, alpha))
    return cell


def items():
    """The items sheet: the coin turning, the heart beating, the hit mark."""
    image = sheet(4, 3)
    for frame in range(4):
        paste(image, frame, coin(frame), 4)
        paste(image, 4 + frame, heart((16, 18, 20, 18)[frame]), 4)
        paste(image, 8 + frame, mark(frame), 4)
    return image


def den(inside):
    """The den: an old hollow stump with roots, leaves on top and a round door; the fox peeks out once home."""
    cell = Image.new("RGBA", (64, 96), (0, 0, 0, 0))
    draw = ImageDraw.Draw(cell)
    for x, y, r in ((14, 22, 14), (32, 14, 17), (50, 22, 14), (32, 30, 16)):
        draw.ellipse([x - r, y - r, x + r, y + r], fill=GRASS_DARK, outline=(30, 90, 40, 255))
    for x, y in ((22, 12), (40, 10), (30, 24), (46, 26)):
        draw.ellipse([x, y, x + 6, y + 5], fill=GRASS_LIGHT)
    draw.rectangle([10, 36, 54, 95], fill=(140, 96, 58, 255), outline=OUTLINE)
    for x in (18, 30, 44):
        draw.line([(x, 40), (x, 92)], fill=(112, 74, 44, 255))
    draw.polygon([(10, 95), (2, 95), (10, 82)], fill=(140, 96, 58, 255), outline=OUTLINE)
    draw.polygon([(54, 95), (62, 95), (54, 80)], fill=(140, 96, 58, 255), outline=OUTLINE)
    draw.chord([18, 56, 46, 96], 180, 360, fill=(46, 28, 20, 255), outline=OUTLINE)
    draw.rectangle([18, 76, 46, 95], fill=(46, 28, 20, 255))
    if inside:
        face = fox("stand", 0).crop((14, 0, 32, 18))
        cell.alpha_composite(face, (23, 70))
        for x, y in ((8, 48), (52, 54), (30, 40)):
            draw.polygon([(x, y - 4), (x + 1, y - 1), (x + 4, y), (x + 1, y + 1), (x, y + 4), (x - 1, y + 1),
                          (x - 4, y), (x - 1, y - 1)], fill=(255, 250, 200, 255))
    return cell


def dens():
    """The den sheet: empty, then with the fox inside."""
    image = sheet(2, 1, 64, 96)
    paste(image, 0, den(False), 2, 64, 96)
    paste(image, 1, den(True), 2, 64, 96)
    return image


def icons():
    """The display icons, 16 by 16: full heart, empty heart, fox head, coin, clock."""
    image = sheet(5, 1, 16, 16)
    paste(image, 0, heart(12, cell_size=16), 5, 16, 16)
    paste(image, 1, heart(12, (70, 40, 50, 255), (30, 20, 24, 255), 16), 5, 16, 16)
    paste(image, 2, fox("stand", 0).crop((14, 0, 32, 18)).resize((16, 16), Image.NEAREST), 5, 16, 16)
    paste(image, 3, coin(0, 16), 5, 16, 16)
    clock = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(clock)
    draw.ellipse([1, 1, 14, 14], fill=(255, 255, 255, 255), outline=OUTLINE)
    draw.line([(8, 8), (8, 4)], fill=BLACK)
    draw.line([(8, 8), (11, 8)], fill=BLACK)
    paste(image, 4, clock, 5, 16, 16)
    return image


def write_wav(name, samples):
    """Writes mono 16-bit PCM at 22.05 kHz."""
    with wave.open(os.path.join(SOUNDS, name), "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(b"".join(struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32000)) for s in samples))


def sounds():
    """Effects: jump, coin, stomp, hurt, bump, heart, extra life, life lost, level cleared, game over and menu."""
    write_wav("jump.wav", sweep(260, 720, 0.16, "square", 3.0, 0.35))
    write_wav("coin.wav", mix(*melody([(27, 1), (31, 1), (34, 3)], 0.045, "triangle", 2.0, 0.5)))
    write_wav("stomp.wav", mix((0.0, sweep(420, 90, 0.14, "square", 3.5, 0.45)),
                               (0.0, note(0, 0.08, "noise", 8.0, 0.25))))
    write_wav("hurt.wav", mix((0.0, sweep(700, 160, 0.4, "square", 2.0, 0.45, wobble=0.12)),
                              (0.02, note(0, 0.2, "noise", 7.0, 0.15))))
    write_wav("bump.wav", mix((0.0, sweep(170, 70, 0.1, "sine", 4.0, 0.7)), (0.0, note(0, 0.05, "noise", 9.0, 0.2))))
    write_wav("heart.wav", mix(*melody([(3, 1), (7, 1), (10, 1), (15, 1), (19, 3)], 0.06, "triangle", 2.0, 0.55)))
    write_wav("life.wav", mix(*melody([(10, 1), (15, 1), (19, 1), (22, 1), (19, 1), (27, 4)], 0.08, "square", 2.5,
                                      0.3, duty=0.25)))
    write_wav("die.wav", mix(*melody([(10, 1), (9, 1), (8, 1), (7, 2), (3, 2), (-2, 4)], 0.11, "square", 2.0, 0.35,
                                     duty=0.5)))
    clear = [(3, 1), (7, 1), (10, 1), (15, 2), (10, 1), (15, 1), (19, 2), (22, 4), (27, 6)]
    write_wav("clear.wav", mix(*melody(clear, 0.1, "square", 2.0, 0.3, duty=0.25),
                               *melody([(-9, 4), (-5, 4), (-2, 4), (-9, 7)], 0.1, "triangle", 1.0, 0.5)))
    over = [(7, 3), (6, 3), (5, 3), (3, 4), (-2, 3), (-5, 8)]
    write_wav("over.wav", mix(*melody(over, 0.13, "triangle", 1.5, 0.55),
                              *melody([(-21, 7), (-24, 7), (-26, 10)], 0.13, "square", 1.2, 0.2, duty=0.5)))
    write_wav("menu.wav", sweep(1100, 1400, 0.035, volume=0.35, decay=5.0))


MELODY = [
    [(7, 2), (10, 1), (15, 1), (14, 1), (10, 1), (7, 2)],
    [(12, 2), (10, 1), (7, 1), (3, 2), (5, 2)],
    [(8, 1), (12, 1), (15, 2), (12, 1), (8, 1), (12, 2)],
    [(10, 3), (8, 1), (7, 1), (5, 1), (2, 2)],
    [(7, 1), (7, 1), (10, 2), (15, 2), (10, 2)],
    [(12, 1), (15, 1), (19, 2), (17, 1), (15, 1), (12, 2)],
    [(8, 2), (12, 2), (10, 1), (8, 1), (7, 1), (5, 1)],
    [(3, 4), (None, 2), (-2, 2)],
    [(12, 1), (12, 1), (12, 2), (10, 1), (12, 1), (15, 2)],
    [(14, 2), (10, 2), (5, 2), (10, 2)],
    [(7, 2), (10, 2), (14, 2), (10, 2)],
    [(12, 3), (10, 1), (7, 2), (3, 2)],
    [(8, 1), (10, 1), (12, 2), (15, 2), (12, 2)],
    [(10, 1), (12, 1), (14, 2), (17, 2), (14, 2)],
    [(15, 3), (10, 1), (7, 2), (10, 2)],
    [(15, 4), (None, 4)],
]
CHORDS = [(-21, 4), (-24, 3), (-28, 4), (-26, 4), (-21, 4), (-24, 3), (-28, 4), (-26, 4),
          (-28, 4), (-26, 4), (-29, 3), (-24, 3), (-28, 4), (-26, 4), (-21, 4), (-21, 4)]


def music():
    """A cheerful loop at 150 beats per minute in C major: a bouncing bass, chord stabs on the off-beats, a melody
    and drums. 16 bars, C Am F G twice, then F G Em Am F G C C; written to WAV, then encoded to OGG Vorbis by ffmpeg."""
    beat = 60.0 / 150.0
    eighth = beat / 2
    total = int(len(MELODY) * 4 * beat * RATE)
    out = [0.0] * total

    def add(start, samples):
        offset = int(start * RATE)
        for i, value in enumerate(samples):
            if offset + i < total:
                out[offset + i] += value

    for bar, ((root, third), line) in enumerate(zip(CHORDS, MELODY)):
        start = bar * 4 * beat
        for i in range(8):
            semitone = root + (7 if i % 2 else 0) + (12 if i in (3, 7) else 0)
            add(start + i * eighth, note(440.0 * 2 ** (semitone / 12), eighth * 0.85, "triangle", 3.0, 0.42))
            if i % 2 == 1:
                for interval in (0, third, 7):
                    add(start + i * eighth, note(440.0 * 2 ** ((root + 24 + interval) / 12), eighth * 0.5, "square",
                                                 9.0, 0.045, duty=0.25))
        for i in range(4):
            if i % 2 == 0:
                add(start + i * beat, sweep(150, 50, 0.14, "sine", 6.0, 0.5))
            else:
                add(start + i * beat, note(0, 0.1, "noise", 10.0, 0.14))
        for i in range(8):
            add(start + i * eighth, note(0, 0.025, "noise", 14.0, 0.04 if i % 2 else 0.06))
        time = start
        for semitone, steps in line:
            if semitone is not None:
                add(time, note(440.0 * 2 ** (semitone / 12), eighth * steps * 0.9, "square", 1.8, 0.16, duty=0.5))
            time += eighth * steps
    peak = max(abs(value) for value in out)
    out = [value / peak * 0.9 for value in out]
    temporary = os.path.join(SOUNDS, "music-source.wav")
    write_wav("music-source.wav", out)
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", temporary, "-c:a", "libvorbis", "-q:a", "3",
                    "-bitexact", "-map_metadata", "-1", os.path.join(SOUNDS, "music.ogg")], check=True)
    os.remove(temporary)


def main():
    os.makedirs(IMAGES, exist_ok=True)
    os.makedirs(SOUNDS, exist_ok=True)
    font().save(os.path.join(IMAGES, "font.png"))
    sky().convert("RGB").save(os.path.join(IMAGES, "sky.png"))
    mountains().save(os.path.join(IMAGES, "mountains.png"))
    hills().save(os.path.join(IMAGES, "hills.png"))
    trees().save(os.path.join(IMAGES, "trees.png"))
    clouds().save(os.path.join(IMAGES, "clouds.png"))
    tiles().save(os.path.join(IMAGES, "tiles.png"))
    foxes().save(os.path.join(IMAGES, "fox.png"))
    monsters().save(os.path.join(IMAGES, "monsters.png"))
    items().save(os.path.join(IMAGES, "items.png"))
    dens().save(os.path.join(IMAGES, "den.png"))
    icons().save(os.path.join(IMAGES, "icons.png"))
    Image.new("RGBA", (4, 4), (255, 255, 255, 255)).save(os.path.join(IMAGES, "white.png"))
    sounds()
    music()
    return 0


if __name__ == "__main__":
    sys.exit(main())
