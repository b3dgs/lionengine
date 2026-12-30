#!/usr/bin/env python3
"""Generates the assets of the Pearl Puff showcase game (images, sounds and music), deterministically.

Usage (from the repository root, Python 3 with Pillow, and ffmpeg with libvorbis for the music):
    python3 -I lionengine-showcase/src/assets/generate-reef-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/reef/: images/*.png, sounds/*.wav
and sounds/music.ogg. Everything is drawn or synthesized here, without third-party material and without AI model, so
the assets share the license of the repository. Images are white or gray where the game tints them (jellies, font,
flash), colored where they keep their own colors. The 5 by 7 glyphs of the font come from the Neon Rally script of
the same folder, made bold with a drop shadow here.

The sprites and the tiles are drawn part by part and lit from the top left by shading.py of the same folder: each part
is a small volume that drops a shadow on the parts below it. A tinted image is lit in grays, so the tint of the game
keeps its light and its shadow.
"""
import importlib.util
import math
import os
import random
import struct
import subprocess
import sys
import wave

from PIL import Image, ImageDraw, ImageFilter

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "reef")
IMAGES = os.path.join(ROOT, "images")
SOUNDS = os.path.join(ROOT, "sounds")

WIDTH, HEIGHT = 640, 360
MAZE_WIDTH, MAZE_HEIGHT = 35, 21
TILE = 16
RATE = 22050


def load(name):
    """Loads another generator script of this folder as a module."""
    spec = importlib.util.spec_from_file_location(name.replace("-", "_"), os.path.join(HERE, name))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


SHADING = load("shading.py")
Lit, blend = SHADING.Lit, SHADING.mix

# The light of the reef falls from the surface, on the left: pale and cold, its shadows a deep blue. The jellies are
# lit in grays, which their tint colors.
SURFACE = SHADING.Light(glow=(226, 252, 255), dusk=(0.62, 0.72, 0.92))
DEEP = SHADING.Light(glow=(150, 214, 232), dusk=(0.66, 0.74, 0.90), gains=(0.18, 0.34, 0.5), falls=(1.0, 1.6, 2.2))
PALE = SHADING.Light(glow=(255, 255, 255), dusk=(0.74, 0.78, 0.88), gains=(0.4, 0.7, 0.9))


def rally_module():
    """Returns the Neon Rally script, whose 5 by 7 glyph table and character order the font takes."""
    return load("generate-assets.py")


def font():
    """Font sheet: 16 columns by 6 rows of 8 by 10 cells, the characters of the Neon Rally script: bold glyphs, white
    to light gray from top to bottom and darker on their lower right edge, with a dark blue drop shadow."""
    rally = rally_module()
    glyphs = rally.FONT
    sheet = Image.new("RGBA", (16 * 8, rally.FONT_ROWS * 10), (0, 0, 0, 0))
    pixels = sheet.load()
    for index, character in enumerate(rally.CHARACTERS):
        rows = glyphs[character].split(" ")
        bold = set()
        for y, row in enumerate(rows):
            for x, cell in enumerate(row):
                if cell == "#":
                    bold.add((x + 1, y + 1))
                    bold.add((x + 2, y + 1))
        left, top = (index % 16) * 8, (index // 16) * 10
        for x, y in bold:
            if (x + 1, y + 1) not in bold:
                pixels[left + x + 1, top + y + 1] = (6, 20, 48, 220)
        for x, y in bold:
            level = 255 - (y - 1) * 9
            if (x + 1, y) not in bold and (x, y + 1) not in bold:
                level -= 26
            elif (x - 1, y) not in bold and (x, y - 1) not in bold:
                level = 255
            pixels[left + x, top + y] = (level, level, level, 255)
    return sheet


def branch(draw, x, y, angle, length, width, color, rng, depth):
    """A branch of coral growing from a point, forking as it thins."""
    end = (x + length * math.cos(angle), y - length * math.sin(angle))
    draw.line([(x, y), end], fill=color, width=width)
    if width > 1:
        draw.ellipse([end[0] - width / 2, end[1] - width / 2, end[0] + width / 2, end[1] + width / 2], fill=color)
    if depth > 0:
        for turn in (-0.5, 0.45):
            branch(draw, end[0], end[1], angle + turn + rng.uniform(-0.2, 0.2), length * rng.uniform(0.62, 0.8),
                   max(1, width - 1), color, rng, depth - 1)


def background():
    """Deep water: a blue gradient with the light of the surface falling from the upper left, distant reef
    silhouettes, then a nearer reef lit from above (domes of brain coral, branching coral, sponges, kelp and rocks,
    mostly at the sides, where the maze leaves them in sight), a rippled sandy floor and drifting specks."""
    rng = random.Random(2611)
    image = Image.new("RGBA", (WIDTH, HEIGHT))
    pixels = image.load()
    for y in range(HEIGHT):
        t = y / (HEIGHT - 1)
        for x in range(WIDTH):
            shaft = math.sin((x + y * 0.55) / 23.0) * 0.6 + math.sin((x + y * 0.55) / 57.0 + 1.3) * 0.4
            light = max(0.0, 1.0 - math.hypot(x - 110, y + 60) / 420.0) ** 1.6 * (0.75 + 0.25 * max(0.0, shaft))
            pixels[x, y] = (int(20 - 14 * t + 34 * light), int(78 - 58 * t + 78 * light),
                            int(128 - 84 * t + 70 * light), 255)
    far = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0))
    shapes = ImageDraw.Draw(far)
    for _ in range(26):
        x, w, h = rng.randrange(-40, WIDTH), rng.randrange(40, 120), rng.randrange(40, 130)
        shapes.ellipse([x, HEIGHT - h, x + w, HEIGHT + h // 2], fill=(22, 52, 96, 230))
    for _ in range(14):
        x = rng.randrange(0, WIDTH)
        height = rng.randrange(90, 220)
        sway = rng.uniform(-14, 14)
        for i in range(height):
            px = x + sway * math.sin(i / 23.0) * i / height
            shapes.ellipse([px - 2, HEIGHT - i - 2, px + 2, HEIGHT - i + 2], fill=(24, 96, 92, 230))
    image = Image.alpha_composite(image, far.filter(ImageFilter.GaussianBlur(2.5)))
    reef = Lit(WIDTH, HEIGHT, DEEP, None)
    rng = random.Random(77)
    sides = [x for x in range(4, 44, 13)] + [x for x in range(600, 640, 13)] + [90, 170, 300, 410, 520]
    for x in sides:
        edge = x < 44 or x >= 600
        kind = rng.randrange(4)
        base = HEIGHT - rng.randrange(8, 22)
        if kind == 0:
            radius = rng.randrange(14, 24) if edge else rng.randrange(8, 14)
            draw = reef.part(cast=2)
            draw.ellipse([x - radius, base - radius, x + radius, base + radius], fill=(96, 70, 128, 255))
            draw = reef.paint()
            for ring in range(3, radius, 4):
                draw.arc([x - ring, base - ring, x + ring, base + ring], 200 + ring * 9, 330 + ring * 5,
                         fill=(70, 50, 104, 255))
        elif kind == 1:
            draw = reef.part(cast=1, depth=2)
            branch(draw, x, base, math.pi / 2 + rng.uniform(-0.2, 0.2), 20 if edge else 12, 4, (150, 70, 96, 255),
                   rng, 3)
        elif kind == 2:
            for tube in range(3):
                tx, height = x - 9 + tube * 9, rng.randrange(16, 40) if edge else rng.randrange(10, 20)
                draw = reef.part(cast=2, depth=3)
                draw.rounded_rectangle([tx - 4, base - height, tx + 4, base + 6], radius=3, fill=(140, 126, 70, 255))
                draw = reef.flat()
                draw.ellipse([tx - 2, base - height + 1, tx + 2, base - height + 3], fill=(40, 44, 50, 255))
        else:
            draw = reef.part(cast=2)
            draw.polygon([(x - 18, base + 10), (x - 12, base - 8), (x - 2, base - 14), (x + 12, base - 9),
                          (x + 18, base + 10)], fill=(52, 72, 104, 255))
    for x in (12, 30, 612, 628, 140, 480):
        height = rng.randrange(120, 250) if x < 44 or x >= 600 else rng.randrange(40, 80)
        sway = rng.uniform(-9, 9)
        draw = reef.part(cast=1, depth=2)
        for i in range(0, height, 2):
            px = x + sway * math.sin(i / 21.0) * i / height
            draw.ellipse([px - 2, HEIGHT - i - 3, px + 2, HEIGHT - i + 2], fill=(26, 120, 102, 255))
            if i % 14 == 6:
                side = 1 if (i // 14) % 2 else -1
                draw.ellipse([px + min(side, side * 8), HEIGHT - i - 3, px + max(side, side * 8), HEIGHT - i + 1],
                             fill=(26, 120, 102, 255))
    reef.grain(78, 0.07, down=1, up=1)
    image.alpha_composite(reef.image())
    pixels = image.load()
    for y in range(HEIGHT - 26, HEIGHT):
        t = (y - (HEIGHT - 26)) / 26
        for x in range(WIDTH):
            crest = math.sin(x / 9.0 + y * 0.7 + 1.8 * math.sin(x / 41.0))
            ripple = crest * 6 + (7 if crest > 0.82 else -5 if crest < -0.86 else 0)
            patch = max(0.0, math.sin(x / 31.0 + 0.4) * math.sin(x / 13.0 + y / 4.0)) * 14 * t
            under = pixels[x, y]
            sand = (int(74 + 54 * t + ripple + patch), int(68 + 40 * t + ripple + patch),
                    int(64 + 18 * t + patch * 0.6))
            keep = 0.0 if y > HEIGHT - 23 else (HEIGHT - 23 - y) / 4.0
            pixels[x, y] = blend(sand, under, min(1.0, keep) * 0.7)[:3] + (255,)
    draw = ImageDraw.Draw(image)
    for _ in range(26):
        x, y = rng.randrange(WIDTH), rng.randrange(HEIGHT - 18, HEIGHT - 2)
        draw.point((x, y), fill=(60, 56, 60, 255))
        draw.point((x, y - 1), fill=(196, 176, 140, 255))
    for x, y, color in ((22, 349, (208, 96, 84)), (618, 351, (220, 170, 90)), (250, 353, (200, 110, 140))):
        for i in range(5):
            angle = -math.pi / 2 + i * 2 * math.pi / 5
            draw.line([(x, y), (x + 4 * math.cos(angle), y + 3 * math.sin(angle))], fill=color + (255,))
        draw.point((x, y), fill=(255, 226, 190, 255))
    for _ in range(220):
        x, y = rng.randrange(WIDTH), rng.randrange(HEIGHT - 30)
        level = rng.randrange(60, 150)
        image.putpixel((x, y), (level // 2, level, min(255, level + 40), 255))
    return image


def ray():
    """A light beam: white, strongest at the top, fading down, with soft sides and brighter threads inside it."""
    width, height = 48, HEIGHT
    image = Image.new("RGBA", (width, height), (255, 255, 255, 0))
    pixels = image.load()
    for y in range(height):
        fade = (1.0 - y / height) ** 1.6
        for x in range(width):
            side = math.exp(-((x - width / 2) / (width / 4.2)) ** 2)
            thread = 0.78 + 0.22 * math.sin(x * 0.9 + 0.5) * math.sin(x * 0.37 + 2.0)
            pixels[x, y] = (255, 255, 255, int(255 * fade * side * thread))
    return image


def bubbles():
    """Bubble sheet: 2 cells of 8 by 8, small and large: a ring lit on its upper left and dim on its lower right, a
    glint, and the light that gathers at the far side of a bubble."""
    sheet = Image.new("RGBA", (16, 8), (0, 0, 0, 0))
    draw = ImageDraw.Draw(sheet)
    draw.ellipse([2, 2, 5, 5], outline=(200, 240, 255, 220))
    draw.point([(5, 4), (4, 5)], fill=(120, 190, 230, 200))
    draw.point((3, 3), fill=(255, 255, 255, 255))
    draw.ellipse([8, 0, 15, 7], outline=(200, 240, 255, 220))
    draw.ellipse([9, 1, 14, 6], fill=(180, 230, 255, 50))
    draw.arc([8, 0, 15, 7], 350, 100, fill=(120, 190, 230, 210))
    draw.point((10, 2), fill=(255, 255, 255, 255))
    draw.point((11, 2), fill=(255, 255, 255, 200))
    draw.point((10, 3), fill=(255, 255, 255, 170))
    draw.point([(13, 5), (12, 6)], fill=(226, 250, 255, 120))
    return sheet


def floor():
    """Floor of the maze: dark translucent water, with two nets of caustic light, a bright thin one and a wide dim
    one."""
    width, height = MAZE_WIDTH * TILE, MAZE_HEIGHT * TILE
    image = Image.new("RGBA", (width, height))
    pixels = image.load()
    for y in range(height):
        for x in range(width):
            caustic = abs(math.sin(x / 13.0 + math.sin(y / 19.0) * 2.2) + math.sin(y / 15.0 - x / 31.0))
            streak = max(0.0, 0.35 - caustic) / 0.35
            wide = abs(math.sin(x / 29.0 - math.sin(y / 23.0) * 1.7 + 0.8) + math.sin(y / 37.0 + x / 53.0))
            soft = max(0.0, 0.5 - wide) / 0.5 * 0.45
            glint = 1.0 if streak > 0.86 else 0.0
            pixels[x, y] = (int(4 + 30 * streak + 6 * soft + 40 * glint),
                            int(12 + 60 * streak + 26 * soft + 40 * glint),
                            int(30 + 70 * streak + 40 * soft + 30 * glint), int(150 + 40 * streak + 12 * soft))
    return image


CORAL = (176, 60, 124, 255)


def coral_color(x, y, reach, lit_edge, dark_edge):
    """Color of a coral wall pixel, periodic over a tile so that walls join seamlessly: a rim bright toward the light
    and dark away from it, then knobs lit on their upper left, with pale polyps."""
    if reach == 0:
        if lit_edge:
            return SURFACE.ramp(CORAL, 3)
        return SURFACE.ramp(CORAL, -2) if dark_edge else SURFACE.ramp(CORAL, 2)
    level = 0
    if reach == 1:
        level = 1 if lit_edge else -1 if dark_edge else 0
    knob_x, knob_y = (x + 2) % 8 - 3.5, (y + 2 + 4 * ((x + 2) // 8 % 2)) % 8 - 3.5
    if knob_x * knob_x + knob_y * knob_y < 10:
        level += 1 if knob_x + knob_y < -1.5 else -1 if knob_x + knob_y > 2.5 else 0
    else:
        level -= 1
    polyp = (x * 7 + y * 5) % 16 in (0, 1) and (x + y) % 2 == 0
    if polyp and reach > 0:
        return (250, 150, 196, 255)
    return SURFACE.ramp(CORAL, max(-3, min(2, level)))


def wall_tile(mask):
    """A coral wall tile joined to its neighbors: bit 1 north, 2 east, 4 south, 8 west. The wall stands over the
    floor: it is lit from the upper left and drops a shadow on the water along its lower and right sides."""
    inset, radius = 2, 5
    tile = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    inside = [[True] * TILE for _ in range(TILE)]
    north, east, south, west = mask & 1, mask & 2, mask & 4, mask & 8
    for i in range(TILE):
        for j in range(inset):
            if not north:
                inside[j][i] = False
            if not south:
                inside[TILE - 1 - j][i] = False
            if not west:
                inside[i][j] = False
            if not east:
                inside[i][TILE - 1 - j] = False
    corners = [(not north and not west, inset + radius, inset + radius, lambda x, y: x < inset + radius and y < inset + radius),
               (not north and not east, TILE - 1 - inset - radius, inset + radius,
                lambda x, y: x > TILE - 1 - inset - radius and y < inset + radius),
               (not south and not west, inset + radius, TILE - 1 - inset - radius,
                lambda x, y: x < inset + radius and y > TILE - 1 - inset - radius),
               (not south and not east, TILE - 1 - inset - radius, TILE - 1 - inset - radius,
                lambda x, y: x > TILE - 1 - inset - radius and y > TILE - 1 - inset - radius)]
    for exposed, cx, cy, region in corners:
        if exposed:
            for y in range(TILE):
                for x in range(TILE):
                    if region(x, y) and (x - cx) ** 2 + (y - cy) ** 2 > radius * radius:
                        inside[y][x] = False

    def solid(x, y):
        """Whether a pixel belongs to the wall; beyond the tile, the wall goes on where a neighbor joins it."""
        if x < 0:
            return bool(west) and 0 <= y < TILE and inside[y][0]
        if x >= TILE:
            return bool(east) and 0 <= y < TILE and inside[y][TILE - 1]
        if y < 0:
            return bool(north) and inside[0][x]
        if y >= TILE:
            return bool(south) and inside[TILE - 1][x]
        return inside[y][x]

    pixels = tile.load()
    for y in range(TILE):
        for x in range(TILE):
            if inside[y][x]:
                open_up, open_left = not solid(x, y - 1), not solid(x - 1, y)
                open_down, open_right = not solid(x, y + 1), not solid(x + 1, y)
                if open_up or open_left or open_down or open_right:
                    pixels[x, y] = coral_color(x, y, 0, open_up or open_left, open_down or open_right)
                else:
                    near_lit = not solid(x, y - 2) or not solid(x - 2, y) or not solid(x - 1, y - 1)
                    near_dark = not solid(x, y + 2) or not solid(x + 2, y) or not solid(x + 1, y + 1)
                    reach = 1 if near_lit or near_dark else 2
                    pixels[x, y] = coral_color(x, y, reach, near_lit, near_dark and not near_lit)
            elif solid(x - 1, y - 1) or solid(x - 1, y) and solid(x, y - 1):
                pixels[x, y] = (2, 8, 30, 130)
            elif solid(x - 2, y - 2) and not solid(x, y - 1) and not solid(x - 1, y):
                pixels[x, y] = (2, 8, 30, 70)
    return tile


def door_tile():
    """The door of the jelly house: a translucent strand of kelp across the tile, bright along its top."""
    tile = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(tile)
    for x in range(TILE):
        y = 7 + round(math.sin(x / 2.5))
        draw.point((x, y), fill=(196, 255, 226, 220))
        draw.point((x, y + 1), fill=(120, 255, 190, 200))
        draw.point((x, y + 2), fill=(60, 176, 150, 190))
        if x % 5 == 2:
            draw.point((x, y - 1), fill=(120, 255, 190, 150))
            draw.point((x, y + 3), fill=(60, 176, 150, 120))
    return tile


def walls():
    """Tileset: 8 columns by 3 rows of 16 by 16 cells: the 16 wall tiles by neighbor mask, then the door."""
    sheet = Image.new("RGBA", (8 * TILE, 3 * TILE), (0, 0, 0, 0))
    for mask in range(16):
        sheet.paste(wall_tile(mask), ((mask % 8) * TILE, (mask // 8) * TILE))
    sheet.paste(door_tile(), (0, 2 * TILE))
    return sheet


ISO_WIDTH, ISO_HEIGHT, ISO_RISE = 20, 10, 6


def iso_inside(x, y):
    """Whether a pixel belongs to the diamond of a tile seen from a corner; the diamonds of neighbors fill the plane."""
    row = y if y < ISO_HEIGHT // 2 else ISO_HEIGHT - 1 - y
    return ISO_WIDTH // 2 - 2 * (row + 1) <= x < ISO_WIDTH // 2 + 2 * (row + 1)


def iso_floor():
    """Floor of the maze seen from a corner: the floor seen from above, each pixel read at its place in the maze."""
    source = floor().load()
    width = (MAZE_WIDTH + MAZE_HEIGHT) * ISO_WIDTH // 2
    height = (MAZE_WIDTH + MAZE_HEIGHT) * ISO_HEIGHT // 2
    image = Image.new("RGBA", (width, height))
    pixels = image.load()
    for y in range(height):
        for x in range(width):
            along = (x + 0.5) / ISO_WIDTH
            up = (height - y - 0.5) / ISO_HEIGHT - MAZE_WIDTH / 2.0
            column, row = along - up, along + up
            if 0 <= column < MAZE_WIDTH and 0 <= row < MAZE_HEIGHT:
                pixels[x, y] = source[int(column * TILE), int((MAZE_HEIGHT - row) * TILE)]
    return image


def iso_wall(turn):
    """A block of coral seen from a corner: its top lit by the surface, its left face in half light, its right face in
    the shade, with knobs and pale polyps placed by the turn of the tile."""
    tile = Image.new("RGBA", (ISO_WIDTH, ISO_HEIGHT + ISO_RISE), (0, 0, 0, 0))
    pixels = tile.load()
    rng = random.Random(40 + turn)
    for rise in range(ISO_RISE + 1):
        for y in range(ISO_HEIGHT):
            for x in range(ISO_WIDTH):
                if iso_inside(x, y):
                    top = rise == ISO_RISE
                    left = x < ISO_WIDTH // 2
                    level = 1 if top else -1 if left else -3
                    if top and not iso_inside(x, y + 1 if y < ISO_HEIGHT - 1 else -9):
                        level = 3
                    elif not top and rise < 2:
                        level = max(-3, level - 1)
                    pixels[x, y + ISO_RISE - rise] = SURFACE.ramp(CORAL, level)
    for _ in range(5):
        x, y = rng.randrange(3, ISO_WIDTH - 3), rng.randrange(2, ISO_HEIGHT - 2)
        if iso_inside(x, y) and iso_inside(x + 1, y) and iso_inside(x, y + 1):
            pixels[x, y] = SURFACE.ramp(CORAL, 3)
            pixels[x + 1, y + 1] = SURFACE.ramp(CORAL, -1)
    x = rng.randrange(6, ISO_WIDTH - 6)
    pixels[x, ISO_HEIGHT // 2] = (250, 150, 196, 255)
    return tile


def iso_door():
    """The door of the jelly house seen from a corner: a low translucent diamond of kelp."""
    tile = Image.new("RGBA", (ISO_WIDTH, ISO_HEIGHT + ISO_RISE), (0, 0, 0, 0))
    pixels = tile.load()
    for y in range(ISO_HEIGHT):
        for x in range(ISO_WIDTH):
            if iso_inside(x, y):
                pixels[x, y + ISO_RISE] = (120, 255, 190, 150 if (x + 2 * y) % 5 == 0 else 80)
    return tile


def iso_walls():
    """Tileset seen from a corner: four blocks of coral, then the door."""
    sheet = Image.new("RGBA", (5 * ISO_WIDTH, ISO_HEIGHT + ISO_RISE), (0, 0, 0, 0))
    for turn in range(4):
        sheet.paste(iso_wall(turn), (turn * ISO_WIDTH, 0))
    sheet.paste(iso_door(), (4 * ISO_WIDTH, 0))
    return sheet


PUFF_COLORS = [
    {"body": (255, 204, 64, 255), "belly": (255, 242, 186, 255), "spot": (206, 128, 30, 255),
     "fin": (255, 150, 70, 255)},
    {"body": (120, 228, 120, 255), "belly": (222, 255, 210, 255), "spot": (40, 150, 76, 255),
     "fin": (80, 204, 170, 255)},
]
MOUTH = (120, 30, 40, 255)
PUPIL = (20, 20, 40, 255)
EYE = (255, 255, 255, 255)


def puff_swim(colors, frame):
    """The pufferfish facing right, its mouth opening and its tail beating with the frame: a round body lit from
    above, a pale belly, fins with their rays."""
    cell = Lit(TILE, TILE, SURFACE, None)
    tail = (0, -1, 0, 1)[frame]
    draw = cell.part(cast=0, depth=2)
    draw.polygon([(1, 5 + tail), (5, 8), (1, 11 + tail)], fill=colors["fin"])
    draw.polygon([(7, 3), (9, 1), (11, 3)], fill=colors["fin"])
    cell.shift([(1, 8 + tail), (2, 8)], -1)
    draw = cell.part(cast=1)
    draw.ellipse([3, 3, 14, 13], fill=colors["body"])
    draw = cell.paint()
    draw.ellipse([5, 8, 13, 13], fill=colors["belly"])
    for x, y in ((6, 5), (9, 4), (8, 7), (5, 7)):
        draw.point((x, y), fill=colors["spot"])
    draw = cell.part(cast=1, depth=1.5)
    draw.polygon([(7, 9), (10, 11), (6, 12)], fill=colors["fin"])
    draw = cell.flat()
    draw.ellipse([9, 4, 12, 7], fill=EYE)
    draw.point((12, 7), fill=(204, 214, 232, 255))
    draw.point((11, 5), fill=PUPIL)
    draw.point((11, 6), fill=PUPIL)
    mouth = (0, 1, 2, 1)[frame]
    draw.ellipse([13 - mouth, 8 - mouth // 2, 15, 9 + (mouth + 1) // 2], fill=MOUTH)
    draw.point((14, 8), fill=(206, 84, 96, 255))
    return cell.image()


def puff_puffed(colors, frame):
    """The pufferfish puffed up by a sea star: a round spiky ball, its spikes pulsing with the frame."""
    cell = Lit(TILE, TILE, SURFACE, None)
    length = 7.5 + (0.0, 0.5, 1.0, 0.5)[frame]
    draw = cell.flat()
    for i in range(12):
        angle = i * math.pi / 6 + frame * 0.06
        lit_side = math.cos(angle) + math.sin(angle) < -0.3
        draw.line([(7.5 + 4 * math.cos(angle), 7.5 + 4 * math.sin(angle)),
                   (7.5 + length * math.cos(angle), 7.5 + length * math.sin(angle))],
                  fill=SURFACE.ramp(colors["spot"], 1 if lit_side else -1))
    draw = cell.part(cast=0)
    draw.ellipse([2, 2, 13, 13], fill=colors["body"])
    draw = cell.paint()
    draw.ellipse([4, 7, 12, 13], fill=colors["belly"])
    for x, y in ((5, 4), (8, 3), (4, 7), (7, 6)):
        draw.point((x, y), fill=colors["spot"])
    draw = cell.flat()
    draw.ellipse([9, 3, 12, 6], fill=EYE)
    draw.point((12, 6), fill=(204, 214, 232, 255))
    draw.point((11, 4), fill=PUPIL)
    draw.ellipse([12, 7, 14, 10], fill=MOUTH)
    draw.point((13, 8), fill=(206, 84, 96, 255))
    draw.point((4, 4), fill=EYE)
    return cell.image()


def puff_pop(colors, frame):
    """The pufferfish caught: it shrinks into a burst of bubbles."""
    cell = Lit(TILE, TILE, SURFACE, None)
    size = (5, 3, 1, 0)[frame]
    if size:
        draw = cell.part(cast=0)
        draw.ellipse([7.5 - size, 7.5 - size, 7.5 + size, 7.5 + size], fill=colors["body"])
    image = cell.image()
    draw = ImageDraw.Draw(image)
    spread = 2 + frame * 2
    for i in range(6):
        angle = i * math.pi / 3 + 0.4
        x, y = 7.5 + spread * math.cos(angle), 7.5 + spread * math.sin(angle)
        draw.ellipse([x - 1, y - 1, x + 1, y + 1], outline=(210, 240, 255, 230 - frame * 40))
        draw.point((x - 1, y - 1), fill=(255, 255, 255, 250 - frame * 40))
    return image


def puffs():
    """Puffer sheet: 4 columns by 6 rows: per player, a row of swimming, a row puffed up and a row caught."""
    sheet = Image.new("RGBA", (4 * TILE, 6 * TILE), (0, 0, 0, 0))
    for player, colors in enumerate(PUFF_COLORS):
        for frame in range(4):
            sheet.paste(puff_swim(colors, frame), (frame * TILE, (player * 3) * TILE))
            sheet.paste(puff_puffed(colors, frame), (frame * TILE, (player * 3 + 1) * TILE))
            sheet.paste(puff_pop(colors, frame), (frame * TILE, (player * 3 + 2) * TILE))
    return sheet


def jelly(frame, scared):
    """A jellyfish, in grays to be tinted: a pulsing bell lit from above, with a frilled rim and waving tentacles
    lighter and darker in turn; a worried face when scared."""
    cell = Lit(TILE, TILE, PALE, None)
    squash = (0, 1, 2, 1)[frame]
    top, bottom = 1 + squash, 9
    draw = cell.flat()
    for i, x in enumerate((4, 7, 10, 13)):
        for y in range(bottom, 16):
            wave = math.sin((y + frame * 2 + i * 1.7) / 1.6) * 0.9
            level = 232 if i % 2 == 0 else 196
            draw.point((x - 1 + wave, y), fill=(level, level, min(255, level + 10), 190 - (y - bottom) * 8))
    draw = cell.part(cast=0, depth=4)
    draw.chord([1 - squash // 2, top, 14 + squash // 2, bottom * 2 - top], 180, 360, fill=(226, 226, 236, 255))
    image = cell.image()
    pixels = image.load()
    for y in range(TILE):
        for x in range(TILE):
            if pixels[x, y][3] == 255:
                pixels[x, y] = pixels[x, y][:3] + (232,)
    draw = ImageDraw.Draw(image)
    for x in range(1 - squash // 2, 15 + squash // 2, 2):
        draw.point((x, bottom), fill=(255, 255, 255, 255))
    for x in range(2 - squash // 2, 15 + squash // 2, 2):
        draw.point((x, bottom), fill=(176, 180, 200, 240))
    overlay = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    ImageDraw.Draw(overlay).chord([4, top + 2, 9, top + 7], 180, 300, fill=(255, 255, 255, 150))
    image.alpha_composite(overlay)
    draw = ImageDraw.Draw(image)
    draw.point((4, top + 3), fill=(255, 255, 255, 255))
    if scared:
        draw.point((5, 6), fill=(255, 255, 255))
        draw.point((10, 6), fill=(255, 255, 255))
        for x in range(4, 12):
            draw.point((x, 8 + (x % 2)), fill=(255, 255, 255))
    return image


def eyes(direction):
    """The eyes of a jelly, looking up, right, down or left: white balls shaded under, dark blue pupils with a
    glint."""
    image = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    dx, dy = ((0, -1), (1, 0), (0, 1), (-1, 0))[direction]
    for cx in (5, 10):
        draw.ellipse([cx - 2, 3, cx + 1, 7], fill=(255, 255, 255))
        draw.line([(cx - 1, 7), (cx, 7)], fill=(196, 208, 236))
        draw.point((cx + 1, 6), fill=(196, 208, 236))
        draw.rectangle([cx - 1 + dx, 4 + dy + 1, cx + dx, 5 + dy + 1], fill=(20, 30, 90))
        draw.point((cx - 1 + dx, 4 + dy + 1), fill=(90, 120, 220))
    return image


def jellies():
    """Jelly sheet: 4 columns by 3 rows: the pulsing jelly, the scared jelly, and the eyes in 4 directions."""
    sheet = Image.new("RGBA", (4 * TILE, 3 * TILE), (0, 0, 0, 0))
    for frame in range(4):
        sheet.paste(jelly(frame, False), (frame * TILE, 0))
        sheet.paste(jelly(frame, True), (frame * TILE, TILE))
        sheet.paste(eyes(frame), (frame * TILE, 2 * TILE))
    return sheet


PEARL = ((0, 2, 2, 2, 2, 0),
         (2, 4, 4, 3, 2, 2),
         (2, 4, 3, 2, 2, 1),
         (2, 3, 2, 2, 1, 1),
         (2, 2, 2, 1, 1, 0),
         (0, 2, 1, 1, 0, 0))
PEARL_COLORS = (None, (206, 184, 234, 255), (240, 230, 252, 255), (250, 244, 255, 255), (255, 255, 255, 255))


def pearl(frame):
    """A pearl: a pale ball lit from the upper left, rose violet in its shade, with a glint turning around it."""
    image = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    pixels = image.load()
    for y, row in enumerate(PEARL):
        for x, value in enumerate(row):
            if value:
                pixels[5 + x, 5 + y] = PEARL_COLORS[value]
    pixels[10, 9] = (176, 150, 214, 255)
    pixels[9, 10] = (176, 150, 214, 255)
    draw = ImageDraw.Draw(image)
    draw.point((6 + (0, 1, 2, 1)[frame], 6 + (0, 0, 1, 1)[frame]), fill=(255, 255, 255))
    if frame in (1, 2):
        draw.point((7 + frame, 6), fill=(255, 255, 255))
    return image


def star(frame):
    """A glowing sea star: five arms with a pale ridge and dots, lit from above, the glow pulsing with the frame."""
    glow_size = (2.0, 2.6, 3.2, 2.6)[frame]
    cell = Lit(TILE, TILE, SHADING.Light(glow=(255, 250, 200), dusk=(0.86, 0.62, 0.62)), None)
    draw = cell.part(cast=0, depth=2.5)
    points = []
    for i in range(10):
        radius = 7.0 if i % 2 == 0 else 3.0
        angle = -math.pi / 2 + i * math.pi / 5
        points.append((7.5 + radius * math.cos(angle), 8 + radius * math.sin(angle)))
    draw.polygon(points, fill=(255, 170, 60, 255))
    draw = cell.paint()
    for i in range(5):
        angle = -math.pi / 2 + i * 2 * math.pi / 5
        draw.line([(7.5, 8), (7.5 + 4.6 * math.cos(angle), 8 + 4.6 * math.sin(angle))], fill=(255, 208, 110, 255))
    draw = cell.flat()
    draw.ellipse([6, 6, 9, 9], fill=(255, 230, 150, 255))
    draw.point((7, 7), fill=(255, 252, 226, 255))
    core = cell.image()
    halo = core.filter(ImageFilter.GaussianBlur(glow_size))
    halo.putalpha(halo.getchannel("A").point(lambda a: min(255, int(a * 1.8))))
    return Image.alpha_composite(halo, core)


def items():
    """Item sheet: 4 columns by 2 rows: the shining pearl, then the glowing sea star."""
    sheet = Image.new("RGBA", (4 * TILE, 2 * TILE), (0, 0, 0, 0))
    for frame in range(4):
        sheet.paste(pearl(frame), (frame * TILE, 0))
        sheet.paste(star(frame), (frame * TILE, TILE))
    return sheet


def write_wav(name, samples, rate=RATE):
    """Writes mono 16-bit PCM."""
    with wave.open(os.path.join(SOUNDS, name), "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(rate)
        out.writeframes(b"".join(struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32000)) for s in samples))


def note(frequency, seconds, shape="sine", decay=3.0, volume=0.7, attack=0.004, duty=0.5):
    """A tone of one frequency: sine, square (with a duty cycle), triangle or noise, with an attack and a decay."""
    rng = random.Random(int(frequency * 1000) + int(seconds * 1000))
    count = int(seconds * RATE)
    phase, samples = 0.0, []
    for i in range(count):
        t = i / count
        phase = (phase + frequency / RATE) % 1.0
        if shape == "square":
            value = 1.0 if phase < duty else -1.0
        elif shape == "triangle":
            value = 4.0 * abs(phase - 0.5) - 1.0
        elif shape == "noise":
            value = rng.uniform(-1.0, 1.0)
        else:
            value = math.sin(2 * math.pi * phase)
        envelope = min(1.0, i / (attack * RATE)) * math.exp(-decay * t)
        samples.append(value * envelope * volume)
    return samples


def sweep(start, end, seconds, shape="sine", decay=3.0, volume=0.7, wobble=0.0):
    """A pitch sweep from start to end Hz, with an optional wobble of the pitch."""
    count = int(seconds * RATE)
    phase, samples = 0.0, []
    for i in range(count):
        t = i / count
        frequency = (start + (end - start) * t) * (1.0 + wobble * math.sin(2 * math.pi * 9 * t))
        phase = (phase + frequency / RATE) % 1.0
        value = (1.0 if phase < 0.5 else -1.0) * 0.5 if shape == "square" else math.sin(2 * math.pi * phase)
        samples.append(value * min(1.0, i / (0.003 * RATE)) * math.exp(-decay * t) * volume)
    return samples


def mix(*tracks):
    """Adds tracks starting at given times: each argument is (start seconds, samples)."""
    length = max(int(start * RATE) + len(samples) for start, samples in tracks)
    out = [0.0] * length
    for start, samples in tracks:
        offset = int(start * RATE)
        for i, value in enumerate(samples):
            out[offset + i] += value
    return out


def melody(notes, step, shape="square", decay=4.0, volume=0.4, duty=0.5):
    """A sequence of (semitone from A4 or None, steps) played on a shape."""
    tracks, time = [], 0.0
    for semitone, steps in notes:
        if semitone is not None:
            frequency = 440.0 * 2 ** (semitone / 12)
            tracks.append((time, note(frequency, step * steps * 0.95, shape, decay, volume, duty=duty)))
        time += step * steps
    return tracks


def sounds():
    """Effects: pearl (two pitches), sea star, gulp, caught, start, clear and menu."""
    write_wav("pearl.wav", sweep(880, 1250, 0.05, volume=0.45, decay=4.0))
    write_wav("pearl2.wav", sweep(700, 1000, 0.05, volume=0.45, decay=4.0))
    write_wav("star.wav", mix(*melody([(3, 1), (7, 1), (10, 1), (15, 2)], 0.06, "triangle", 2.5, 0.6)))
    write_wav("gulp.wav", mix((0.0, sweep(520, 110, 0.28, "square", 3.0, 0.5)),
                              (0.08, sweep(300, 600, 0.12, "sine", 4.0, 0.4))))
    write_wav("caught.wav", mix((0.0, sweep(900, 120, 1.1, "square", 1.6, 0.5, wobble=0.06)),
                                (0.15, note(0, 0.8, "noise", 5.0, 0.12))))
    start = [(5, 1), (8, 1), (12, 1), (8, 1), (5, 1), (12, 1), (17, 2), (15, 1), (12, 1), (10, 1), (8, 1),
             (12, 4)]
    bass = [(-19, 2), (-24, 2), (-16, 2), (-19, 2), (-14, 4), (-19, 4)]
    write_wav("start.wav", mix(*melody(start, 0.11, "square", 3.0, 0.32, duty=0.25),
                               *melody(bass, 0.11, "triangle", 1.5, 0.5)))
    clear = [(12, 1), (16, 1), (19, 1), (24, 3), (19, 1), (24, 4)]
    write_wav("clear.wav", mix(*melody(clear, 0.1, "square", 2.5, 0.32, duty=0.25),
                               *melody([(0, 3), (4, 3), (7, 6)], 0.1, "triangle", 1.2, 0.5)))
    write_wav("menu.wav", sweep(1300, 1500, 0.035, volume=0.35, decay=5.0))


def music():
    """A tense loop at 140 beats per minute in D minor: driving bass, arpeggios, a lead in the second half and drums.
    16 bars, Dm Bb C A twice per 8 bars; written to WAV, then encoded to OGG Vorbis by ffmpeg."""
    beat = 60.0 / 140.0
    eighth = beat / 2
    bars = 16
    total = int(bars * 4 * beat * RATE)
    out = [0.0] * total
    roots = [-7, -11, -9, -12]
    thirds = [3, 4, 4, 4]

    def add(start, samples):
        offset = int(start * RATE)
        for i, value in enumerate(samples):
            if offset + i < total:
                out[offset + i] += value

    lead = [(17, 2), (15, 1), (12, 1), (10, 2), (12, 2), (15, 3), (17, 1), (19, 2), (17, 2),
            (15, 2), (12, 1), (10, 1), (12, 2), (8, 2), (10, 3), (12, 1), (15, 4)]
    for bar in range(bars):
        chord = (bar // 2) % 4
        root = roots[chord]
        bar_start = bar * 4 * beat
        for i in range(8):
            semitone = root - 12 + (12 if i % 4 == 3 else 0)
            add(bar_start + i * eighth, note(440.0 * 2 ** (semitone / 12), eighth * 0.9, "square", 5.0, 0.22,
                                             duty=0.3))
            arp = (0, thirds[chord], 7, 12)[i % 4]
            add(bar_start + i * eighth, note(440.0 * 2 ** ((root + 12 + arp) / 12), eighth * 0.8, "triangle",
                                             6.0, 0.10))
        for i in range(4):
            if i % 2 == 0:
                add(bar_start + i * beat, sweep(140, 45, 0.16, "sine", 6.0, 0.55))
            else:
                add(bar_start + i * beat, note(0, 0.12, "noise", 9.0, 0.16))
        for i in range(8):
            add(bar_start + i * eighth, note(0, 0.03, "noise", 12.0, 0.05 if i % 2 else 0.08))
    time = 8 * 4 * beat
    for repeat in range(2):
        for semitone, steps in lead:
            add(time, note(440.0 * 2 ** (semitone / 12), eighth * steps * 0.92, "square", 2.0, 0.13, duty=0.25))
            time += eighth * steps
        time = 8 * 4 * beat + 16 * beat * (repeat + 1)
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
    background().convert("RGB").save(os.path.join(IMAGES, "background.png"))
    ray().save(os.path.join(IMAGES, "ray.png"))
    bubbles().save(os.path.join(IMAGES, "bubbles.png"))
    floor().save(os.path.join(IMAGES, "floor.png"))
    walls().save(os.path.join(IMAGES, "walls.png"))
    iso_floor().save(os.path.join(IMAGES, "isometric-floor.png"))
    iso_walls().save(os.path.join(IMAGES, "isometric-walls.png"))
    puffs().save(os.path.join(IMAGES, "puffs.png"))
    jellies().save(os.path.join(IMAGES, "jellies.png"))
    items().save(os.path.join(IMAGES, "items.png"))
    Image.new("RGBA", (4, 4), (255, 255, 255, 255)).save(os.path.join(IMAGES, "white.png"))
    sounds()
    music()
    return 0


if __name__ == "__main__":
    sys.exit(main())
