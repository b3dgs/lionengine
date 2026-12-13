#!/usr/bin/env python3
"""Generates the assets of the Fox Hop showcase game (images, sounds and music), deterministically.

Usage (from the repository root, Python 3 with Pillow, and ffmpeg with libvorbis for the music):
    python3 -I lionengine-showcase/src/assets/generate-meadow-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/meadow/: images/*.png,
sounds/*.wav and sounds/music.ogg. Everything is drawn or synthesized here, without third-party material and without
AI model, so the assets share the license of the repository. The sheets have cells of 32 by 32 pixels (one meter of
the game); the fox faces right, the monsters face left. The clouds and the plain are drawn in perspective, one
image row per screen row, and repeat side by side; the palette of the tiles holds their colors band by band.

The sprites and the tiles are drawn part by part and lit from the top left by shading.py of the same folder: each part
is a small volume that drops a shadow on the parts below it. The 5 by 7 glyphs of the font come from the Neon Rally
script of the same folder, given a dark outline here; the tone shapes come from the Pearl Puff script. The level
itself, levels/meadow.json with its tileset file levels/meadow-tiles.json, is edited with the editor of the engine.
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

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "meadow")
IMAGES = os.path.join(ROOT, "images")
SOUNDS = os.path.join(ROOT, "sounds")

WIDTH, HEIGHT = 640, 360
CELL = 32
RATE = 22050

# The planes in perspective of the background (Backdrop.java): the texels of a row, which repeat side by side, the
# scale of the far and of the near edge in frame pixels per texel, and the rows of each plane, one per screen row.
PLANE = 512
PLANE_FAR, PLANE_NEAR = 0.5, 2.0
PLAIN_ROWS = 144
RIVER_ROW = 66
CLOUD_ROWS = 104

# The bands of the palette of the tiles (Raster.java): the air above the ground, the earth under the grass, the water.
AIR_BANDS = 18
EARTH_BANDS = 4
WATER_BANDS = 6

OUTLINE = (40, 26, 20, 255)
GRASS = (98, 196, 72, 255)
GRASS_LIGHT = (150, 228, 104, 255)
GRASS_DARK = (52, 140, 52, 255)
DIRT = (150, 96, 52, 255)
FOX = (240, 128, 36, 255)
FOX_DARK = (186, 84, 22, 255)
CREAM = (255, 244, 220, 255)
BLACK = (24, 20, 24, 255)
WHITE = (255, 255, 255, 255)
SOCK = (92, 50, 30, 255)
LEAF_EDGE = (30, 90, 40, 255)
WOOD = (196, 140, 80, 255)
WOOD_DARK = (120, 76, 40, 255)
BARK = (140, 96, 58, 255)
GOLD = (250, 200, 40, 255)

# The sun stands in the upper left of the sky: every picture is lit from there.
SUN_X, SUN_Y = 96, 74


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
Lit, blend = SHADING.Lit, SHADING.mix

# The light of the meadow: a warm sun, shadows turning to violet blue; a softer one for the far layers.
DAY = SHADING.Light(glow=(255, 246, 200), dusk=(0.72, 0.68, 0.88))
HAZE = SHADING.Light(glow=(236, 250, 226), dusk=(0.80, 0.82, 0.94), gains=(0.20, 0.38, 0.6), falls=(1.0, 1.7, 2.4))
VAPOR = SHADING.Light(glow=(255, 253, 240), dusk=(0.84, 0.90, 0.98), gains=(0.5, 0.8, 1.0), falls=(1.0, 2.0, 3.2))


def sheet(columns, rows, width=CELL, height=CELL):
    """A transparent sheet."""
    return Image.new("RGBA", (columns * width, rows * height), (0, 0, 0, 0))


def paste(target, cell, image, columns, width=CELL, height=CELL):
    """Pastes an image into a cell of a sheet."""
    target.alpha_composite(image, ((cell % columns) * width, (cell // columns) * height))


def lit(width=CELL, height=None, **options):
    """A canvas lit by the sun of the meadow, with the dark brown outline of its sprites."""
    return Lit(width, height or width, DAY, OUTLINE, **options)


def font():
    """Font sheet: 16 columns by 6 rows of 8 by 10 cells, the characters of the Neon Rally script: glyphs of the 5 by
    7 table, white with a warm shade toward their foot and toward the right, on a dark brown outline that is darker
    under the glyph, as its shadow."""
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
                        under = any(spot in lit_pixels for spot in ((px, py - 1), (px, py - 2), (px - 1, py - 1)))
                        pixels[left + px, top + py] = (38, 18, 8, 255) if under else (72, 38, 16, 255)
        for x, y in lit_pixels:
            level = 255 - (y - 1) * 6
            if (x + 1, y) not in lit_pixels and (x, y + 1) not in lit_pixels:
                level -= 22
            elif (x - 1, y) not in lit_pixels and (x, y - 1) not in lit_pixels:
                level = 255
            pixels[left + x, top + y] = (255, level, int(level * 0.86), 255)
    return image


def periodic(x, waves):
    """A sum of sines that repeats every WIDTH pixels: waves are (period count, amplitude, phase)."""
    return sum(amplitude * math.sin(2 * math.pi * count * x / WIDTH + phase) for count, amplitude, phase in waves)


def sky():
    """The sky: a blue gradient, lighter near the horizon, and a warm sun in the upper left, with its halo and long
    faint beams across the sky."""
    image = Image.new("RGBA", (WIDTH, HEIGHT))
    pixels = image.load()
    rays = 14
    for y in range(HEIGHT):
        t = y / (HEIGHT - 1)
        for x in range(WIDTH):
            red, green, blue = 70 + 138 * t ** 0.9, 150 + 90 * t ** 0.9, 244 + 10 * t
            dx, dy = x - SUN_X, y - SUN_Y
            reach = math.hypot(dx, dy)
            glow = max(0.0, 1.0 - reach / 300.0) ** 2.2
            beam = 0.0
            if reach > 40:
                angle = math.atan2(dy, dx)
                wave = math.sin(angle * rays + 0.6) * 0.6 + math.sin(angle * rays * 2.3 + 1.9) * 0.4
                beam = max(0.0, wave) * max(0.0, 1.0 - reach / 520.0) * 0.16
            warm = min(1.0, glow * 0.75 + beam)
            pixels[x, y] = (int(red + (255 - red) * warm), int(green + (248 - green) * warm),
                            int(blue + (214 - blue) * warm * 0.8), 255)
    for radius, color in ((52, (255, 250, 200, 46)), (42, (255, 248, 190, 70)), (34, (255, 244, 170, 110)),
                          (28, (255, 246, 176, 255)), (24, (255, 250, 204, 255)), (17, (255, 253, 230, 255))):
        ring = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0))
        ImageDraw.Draw(ring).ellipse([SUN_X - radius, SUN_Y - radius, SUN_X + radius, SUN_Y + radius], fill=color)
        image.alpha_composite(ring)
    return image


def ridge_line(waves, base):
    """The top of a ridge at each column, from a periodic wave."""
    return [base + periodic(x, waves) for x in range(WIDTH)]


def facet(tops, x, depth, lean, reach):
    """Which side of a ridge a pixel under it lies on: below 0 on a slope facing the sun (it climbs to the right),
    above 0 on a slope turned away. The side changes under each peak along a line leaning to the right."""
    column = x - depth * lean + 2.5 * math.sin(depth / 6.0 + x / 37.0)
    return tops[int(column + reach) % WIDTH] - tops[int(column - reach) % WIDTH]


def mountain(height, waves, base, rock, snow=None, seed=1):
    """A layer of mountains: a ridge line from a periodic wave, its slopes lit on the side of the sun and shaded on
    the other, streaked with scree, paler toward its foot in the haze, its peaks snowy; it repeats side by side."""
    rng = random.Random(seed)
    image = Image.new("RGBA", (WIDTH, height), (0, 0, 0, 0))
    pixels = image.load()
    tops = ridge_line(waves, base)
    light, dark, haze = HAZE.ramp(rock, 1), HAZE.ramp(rock, -1), (190, 206, 238, 255)
    deep = HAZE.ramp(rock, -2)
    for x in range(WIDTH):
        top = int(tops[x])
        for y in range(max(0, top), height):
            depth = y - top
            side = facet(tops, x, depth, 0.55, 4)
            color = light if side < -1.6 else dark if side > 1.6 else rock
            streak = (x * 3 + depth * 5 + int(6 * math.sin(x / 9.0))) % 17
            if color == dark and streak < 2:
                color = deep
            elif color == light and streak == 5 and depth > 4:
                color = rock
            elif rng.random() < 0.035:
                color = dark if color == rock else rock
            if depth < 2 and side <= 1.6:
                color = HAZE.ramp(rock, 2)
            if snow is not None and top < snow[0]:
                cover = (snow[0] - top) * snow[1] + 3.0 * abs(((x + depth) % 10) / 5.0 - 1.0) - 2.0
                if depth < cover:
                    color = (250, 252, 255, 255) if side <= 1.6 else (198, 212, 244, 255)
                    if side <= 1.6 and depth >= cover - 1.5:
                        color = (226, 236, 252, 255)
            fade = min(1.0, depth / 150.0) ** 1.4
            steps = int(fade * 5) / 5.0
            pixels[x, y] = blend(color, haze, steps * 0.55)
    return image


def mountains():
    """Far mountains, blue and purple, their peaks snowy, the nearer range darker."""
    image = mountain(210, [(3, 34, 0.4), (7, 18, 1.9), (13, 7, 0.3)], 80, (132, 146, 212, 255), snow=(74, 0.75), seed=3)
    image.alpha_composite(mountain(210, [(5, 22, 2.6), (11, 10, 0.8), (23, 3, 1.1)], 130, (104, 118, 190, 255), seed=4))
    return image


def hill(height, waves, base, color, seed):
    """A layer of hills: a rolling ridge, its crest bright, its slopes lit or shaded by their side, darker toward the
    foot, strewn with tufts and flowers."""
    rng = random.Random(seed)
    image = Image.new("RGBA", (WIDTH, height), (0, 0, 0, 0))
    pixels = image.load()
    tops = ridge_line(waves, base)
    light, bright, dark = HAZE.ramp(color, 1), HAZE.ramp(color, 2), HAZE.ramp(color, -1)
    for x in range(WIDTH):
        top = int(tops[x])
        for y in range(max(0, top), height):
            depth = y - top
            side = facet(tops, x, depth, 0.8, 9)
            shade = light if side < -2.2 else dark if side > 2.2 else color
            if depth < 2:
                shade = bright
            elif depth < 4:
                shade = light if shade != dark else color
            elif depth > 34 + 6 * math.sin(x / 21.0) and shade != dark and (x + y) % 2 == 0:
                shade = dark if shade == color else color
            elif depth > 52:
                shade = dark
            pixels[x, y] = shade
    for _ in range(170):
        x = rng.randrange(WIDTH)
        y = int(tops[x]) + rng.randrange(6, 60)
        if y >= height - 1:
            continue
        kind = rng.random()
        if kind < 0.7:
            for dx, dy in ((0, 0), (-1, 1), (1, 1)):
                pixels[(x + dx) % WIDTH, y + dy] = dark if dx <= 0 else HAZE.ramp(color, -2)
            pixels[x, y - 1] = light
        elif kind < 0.85:
            pixels[x, y] = (255, 244, 150, 255)
            pixels[x, y + 1] = dark
        else:
            pixels[x, y] = (255, 250, 250, 255)
            pixels[x, y + 1] = dark
    return image


def hills():
    """Rolling green hills with bright crests, bushes that throw their shade, and a nearer, darker row."""
    image = hill(160, [(4, 26, 1.2), (9, 10, 0.2)], 60, (112, 200, 96, 255), 5)
    bushes = Lit(WIDTH, 160, HAZE, None, wrap=True)
    rng = random.Random(5)
    shadow = Image.new("RGBA", (WIDTH, 160), (0, 0, 0, 0))
    draw_shadow = ImageDraw.Draw(shadow)
    for _ in range(14):
        x, y = rng.randrange(WIDTH), rng.randrange(80, 150)
        for shift in (-WIDTH, 0, WIDTH):
            draw_shadow.ellipse([x + shift - 6, y + 2, x + shift + 16, y + 9], fill=(40, 110, 70, 90))
            draw = bushes.part(cast=1)
            draw.ellipse([x + shift - 9, y - 6, x + shift + 9, y + 6], fill=(78, 168, 80, 255))
            draw = bushes.part(cast=1)
            draw.ellipse([x + shift - 7, y - 9, x + shift + 2, y - 1], fill=(78, 168, 80, 255))
            draw = bushes.part(cast=1)
            draw.ellipse([x + shift, y - 8, x + shift + 8, y], fill=(78, 168, 80, 255))
    bushes.grain(6, 0.10, down=2, up=1)
    image.alpha_composite(shadow)
    image.alpha_composite(bushes.image())
    image.alpha_composite(hill(160, [(6, 16, 0.7), (14, 6, 2.0)], 110, (84, 178, 84, 255), 7))
    return image


def grove():
    """A line of far trees along the horizon, between the hills and the plain: small round crowns over a hedge, on a
    strip the width of the frame and 30 pixels high that repeats side by side. No crown crosses the side of the
    image, and the hedge goes on through it (its waves repeat with the image, and its part is not closed by the
    sides): a part lit across the side would show an edge there."""
    height = 30
    canvas = Lit(WIDTH, height, HAZE, None, wrap=True)
    rng = random.Random(17)
    draw = canvas.part(cast=0, depth=2, closed=False)
    for x in range(-6, WIDTH + 6, 6):
        lift = int(periodic(x, [(9, 1.5, 0.0), (25, 1.0, 0.0)]))
        draw.ellipse([x - 6, height - 9 + lift, x + 6, height + 3 + lift], fill=(58, 146, 82, 255))
    draw.rectangle([0, height - 4, WIDTH, height], fill=(58, 146, 82, 255))
    for index in range(46):
        x = index * 14 + rng.randrange(-4, 5)
        radius = rng.randrange(4, 9)
        if rng.random() < 0.25 or x - radius < 2 or x + radius > WIDTH - 3:
            continue
        middle = height - 6 - radius + rng.randrange(-1, 3)
        color = (66, 156, 88, 255) if index % 3 else (52, 134, 78, 255)
        draw = canvas.part(cast=1)
        draw.ellipse([x - radius, middle - radius, x + radius, middle + radius], fill=color)
    canvas.grain(18, 0.08, down=1, up=1)
    return canvas.image()


def plane_scale(row, rows):
    """The horizontal scale of a row of a plane in perspective, as Backdrop sets it (PerspectiveLayer): frame pixels
    per texel, from PLANE_FAR at the far edge, the first row, to PLANE_NEAR at the near edge."""
    return PLANE_FAR + (PLANE_NEAR - PLANE_FAR) * (row + 0.5) / rows


def plain():
    """The plain behind the level, drawn in perspective for a PerspectiveLayer: one image row per screen row, the
    first one the far edge; it repeats side by side. A meadow mown in squares, paler in the haze far away, strewn
    with flowers, then a sandy bank and a river down to the near edge, deeper blue the nearer, with the glints of
    its ripples. The squares are of equal depth, the depth of a row being the inverse of its scale. A flower, its
    stem and the grass between two flowers are at least as wide as the texels a far row skips, so that none is lost
    between two positions of the scroll: checked here once the plain is drawn."""
    rng = random.Random(21)
    image = Image.new("RGBA", (PLANE, PLAIN_ROWS))
    pixels = image.load()
    far, near = (176, 222, 150, 255), (104, 196, 84, 255)
    shallow, deep = (120, 196, 236, 255), (44, 120, 204, 255)
    for row in range(PLAIN_ROWS):
        if row < RIVER_ROW:
            t = row / (RIVER_ROW - 1)
            base = blend(far, near, min(5, int(t * 6)) / 5.0)
            square = int(1.0 / plane_scale(row, PLAIN_ROWS) / 0.11)
            contrast = 0.07 * min(1.0, 0.35 + t)
        else:
            t = (row - RIVER_ROW) / (PLAIN_ROWS - RIVER_ROW - 1)
            base = blend(shallow, deep, min(4, int(t * 5)) / 4.0)
        for x in range(PLANE):
            if row < RIVER_ROW:
                gain = 1.0 + contrast if (x // 32 + square) % 2 else 1.0 - contrast
                pixels[x, row] = tuple(min(255, int(value * gain)) for value in base[:3]) + (255,)
            else:
                pixels[x, row] = base
    bank = ((226, 208, 150, 255), (236, 220, 166, 255), (206, 184, 128, 255), (70, 150, 200, 255))
    for index, color in enumerate(bank):
        for x in range(PLANE):
            pixels[x, RIVER_ROW - 3 + index] = color
    petals = ((255, 244, 150, 255), (255, 250, 250, 255), (244, 96, 96, 255), (255, 244, 150, 255))
    taken = set()
    for _ in range(320):
        row = rng.randrange(6, RIVER_ROW - 5)
        width = max(1, math.ceil(1.6 / plane_scale(row, PLAIN_ROWS)))
        x = rng.randrange(PLANE)
        petal = rng.choice(petals)
        around = {((x + dx) % PLANE, row + dy) for dx in range(-width, 2 * width) for dy in (-1, 0, 1, 2)}
        if around & taken:
            continue
        for dx in range(width):
            taken.add(((x + dx) % PLANE, row))
            taken.add(((x + dx) % PLANE, row + 1))
            pixels[(x + dx) % PLANE, row] = petal
            pixels[(x + dx) % PLANE, row + 1] = (72, 150, 70, 255)
    for row in range(RIVER_ROW - 3):
        # Every run of flower or stem, and of grass between two of them, around the row: none narrower than the
        # texels a pixel of the row skips. The walk starts where a run starts, so that none is cut by the side.
        least = math.ceil(1.0 / plane_scale(row, PLAIN_ROWS))
        marks = [(x, row) in taken for x in range(PLANE)]
        starts = [x for x in range(PLANE) if marks[x] != marks[x - 1]]
        for index, start in enumerate(starts):
            run = (starts[(index + 1) % len(starts)] - start - 1) % PLANE + 1
            if run < least:
                raise ValueError("plain: a run of %d texels on row %d, narrower than the %d a pixel skips"
                                 % (run, row, least))
    for _ in range(190):
        row = rng.randrange(RIVER_ROW + 2, PLAIN_ROWS)
        length = rng.randrange(6, 22)
        x = rng.randrange(PLANE)
        glint = (214, 240, 252, 255) if rng.random() < 0.6 else (150, 212, 244, 255)
        for dx in range(length):
            pixels[(x + dx) % PLANE, row] = glint
    return image


def clouds():
    """The clouds, drawn in perspective for a PerspectiveLayer used as a ceiling: the first row of the image is the far
    edge, shown lowest in the sky, the last row the near edge at the top of the frame; they repeat side by side. Each
    cloud is a heap of puffs, as wide in texels wherever it is and the flatter the farther. They are drawn as the
    frame shows them, the near edge at the top, so that they are lit from the upper left and shaded underneath as
    everything else, then turned upside down for the layer. No cloud crosses the side of the image: a part lit
    across it would show its edge there."""
    canvas = Lit(PLANE, CLOUD_ROWS, VAPOR, None)
    rng = random.Random(8)
    shapes = [[(0, 0, 13), (15, -4, 16), (31, 1, 12), (44, 3, 9)],
              [(0, 2, 10), (13, -3, 14), (29, -5, 15), (45, 0, 12), (58, 3, 8)],
              [(0, 1, 12), (17, -3, 15), (33, 2, 11)]]
    places = []
    for index in range(13):
        row = 10 + int((index * 37 % 13) / 13.0 * (CLOUD_ROWS - 30))
        left = 20 + (index * 149 + rng.randrange(40)) % (PLANE - 110)
        places.append((CLOUD_ROWS - 1 - row, left, shapes[index % len(shapes)]))
    for top, left, puffs in sorted(places, reverse=True):
        flat = (plane_scale(CLOUD_ROWS - 1 - top, CLOUD_ROWS) / PLANE_NEAR) ** 0.8
        draw = canvas.part(cast=0, depth=3, shift=-1)
        for x, y, r in puffs:
            ry = max(2, int(r * flat))
            draw.ellipse([left + x - r, top + int(y * flat) - ry + 2, left + x + r, top + int(y * flat) + ry + 2],
                         fill=(232, 240, 252, 255))
        for x, y, r in sorted(puffs, key=lambda puff: -puff[1]):
            ry = max(2, int(r * flat))
            draw = canvas.part(cast=0, soft=True)
            draw.ellipse([left + x - r, top + int(y * flat) - ry, left + x + r, top + int(y * flat) + ry - 1],
                         fill=WHITE)
    return canvas.image().transpose(Image.FLIP_TOP_BOTTOM)


def earth(tile, dirt, left=0, top=0):
    """The earth of a ground tile, in the cell of a canvas whose corner is given: layers with pebbles and roots, over
    the whole cell (dirt) or under the grass. The rest of the canvas is plain earth."""
    draw = tile.part(cast=0, closed=False)
    draw.rectangle([0, 0, tile.width - 1, tile.height - 1], fill=DIRT)
    rng = random.Random(3)
    tile.grain(31, 0.12, down=2, up=1, box=(left, top, left + CELL, top + CELL))
    for band, lift in ((13, 0.0), (21, 1.7), (28, 0.6)):
        if dirt or band > 13:
            tile.shift([(left + x, top + band + int(1.5 * math.sin(x * math.pi / 8 + lift))) for x in range(CELL)], -1)
            tile.shift([(left + x, top + band + 1 + int(1.5 * math.sin(x * math.pi / 8 + lift)))
                        for x in range(0, CELL, 3)], 1)
    for _ in range(5):
        x, y = left + rng.randrange(3, 28), top + rng.randrange(5 if dirt else 14, 29)
        draw = tile.part(cast=1, depth=1.5)
        draw.rectangle([x, y, x + 2, y + 1], fill=(160, 124, 92, 255))
        draw.point([(x, y), (x + 2, y + 1)], fill=DIRT)


def ground_grass(draw, top=0):
    """The grass of a ground tile whose top is at a row of the canvas, from the left side of the canvas: a strip of
    nine rows, with its blades under it."""
    draw.rectangle([0, top, CELL - 1, top + 8], fill=GRASS)
    for x in range(0, CELL, 4):
        draw.polygon([(x, top + 8), (x + 2, top + 12), (x + 4, top + 8)], fill=GRASS)


def ground_tile(dirt, open_left, open_right):
    """A ground tile: grass on top (unless dirt) throwing its shade on the earth, earth in layers with pebbles and
    roots, a lit rounded edge on an open left side and a shaded one on an open right side."""
    tile = lit(wrap=not (open_left or open_right))
    earth(tile, dirt)
    if not dirt:
        draw = tile.part(cast=3, closed=False, depth=4)
        ground_grass(draw)
        tile.shift([(x, 0) for x in range(32)], 2)
        tile.shift([(x, 1) for x in range(32)], 1)
        tile.shift([(x, 2) for x in range(1, 32, 4)], 1)
        tile.shift([(x, y) for y in (7, 8) for x in range(32)], -1)
        tile.shift([(x + 3, y) for x in range(0, 32, 4) for y in (9, 10)], -1)
        tile.shift([(x, 4 + (x * 7) % 3) for x in range(2, 32, 5)], -1)
        tile.shift([(x, 3 + (x * 5) % 3) for x in range(0, 32, 7)], 1)
    top = 0 if dirt else 2
    if open_left:
        tile.shade(lambda x, y: x in (1, 2) and y >= top, 1)
        draw = tile.flat()
        draw.line([(0, top), (0, 31)], fill=OUTLINE)
        if not dirt:
            draw.point((1, 1), fill=OUTLINE)
            tile.commit()
            tile.base.paste((0, 0, 0, 0), (0, 0, 2, 2))
            tile.base.putpixel((1, 1), OUTLINE)
    if open_right:
        tile.shade(lambda x, y: x in (28, 29, 30) and y >= top, -1)
        tile.shade(lambda x, y: x == 30 and y >= top, -1)
        draw = tile.flat()
        draw.line([(31, top), (31, 31)], fill=OUTLINE)
        if not dirt:
            draw.point((30, 1), fill=OUTLINE)
            tile.commit()
            tile.base.paste((0, 0, 0, 0), (30, 0, 32, 2))
            tile.base.putpixel((30, 1), OUTLINE)
    return tile.image()


def surface(left, right, x):
    """The row of the surface of a hill tile at a column, from the top of the tile: a straight line from the height
    left at its left side to the height right at its right side, fractions of the tile from its bottom."""
    return round(CELL - (left + (right - left) * x / (CELL - 1)) * CELL)


def slope_grass(draw, tops, column=0):
    """The grass of a slope tile whose left side is at a column of the canvas: a band of nine rows under its surface,
    with its blades under it."""
    draw.polygon([(column, tops[0]), (column + CELL - 1, tops[-1]), (column + CELL - 1, tops[-1] + 8),
                  (column, tops[0] + 8)], fill=GRASS)
    for x in range(0, CELL, 4):
        tip, end = tops[min(x + 2, CELL - 1)] + 12, tops[min(x + 3, CELL - 1)] + 8
        draw.polygon([(column + x, tops[x] + 8), (column + x + 2, tip), (column + x + 4, end)], fill=GRASS)


def slope_light(tile, tops, column=0):
    """The light on the surface of the grass of a slope tile and the crease at the bottom of its band."""
    tile.shift([(column + x, tops[x]) for x in range(CELL)], 2)
    tile.shift([(column + x, tops[x] + 1) for x in range(CELL)], 1)
    tile.shift([(column + x, tops[x] + y) for y in (7, 8) for x in range(CELL)], -1)


def hill_tile(left, right):
    """A slope tile of a hill (ADR-0268): earth under a straight surface, grass along the surface throwing its shade
    on the earth, as a ground tile is drawn. Drawn rising to the right: a hill descends by the same tile placed
    mirrored left to right, which swaps its heights. The canvas goes on under the cell as far as the blades of the
    grass reach, so that the grass cut by the bottom of the cell is lit as the whole band the foot tile under it
    continues (ADR-0298); no earth is left above the grass."""
    below = CELL + 12
    tile = lit(CELL, below)
    tops = [surface(left, right, x) for x in range(CELL)]
    draw = tile.part(cast=0, closed=False)
    draw.polygon([(0, tops[0]), (CELL - 1, tops[-1]), (CELL - 1, below - 1), (0, below - 1)], fill=DIRT)
    tile.grain(37, 0.12, down=2, up=1, box=(0, 0, CELL, CELL))
    rng = random.Random(5)
    for band, lift in ((13, 0.0), (21, 1.7)):
        tile.shift([(x, tops[x] + band + int(1.5 * math.sin(x * math.pi / 8 + lift))) for x in range(CELL)], -1)
    for _ in range(3):
        x = rng.randrange(3, 28)
        y = rng.randrange(min(CELL - 3, tops[x] + 12), CELL - 2)
        draw = tile.part(cast=1, depth=1.5)
        draw.rectangle([x, y, x + 2, y + 1], fill=(160, 124, 92, 255))
    draw = tile.part(cast=3, closed=False, depth=4)
    slope_grass(draw, tops)
    grass = tile.layer().copy().load()
    slope_light(tile, tops)
    # The bottom side of the earth reaches the columns the surface has not entered yet.
    for x in range(CELL):
        top = next((y for y in range(CELL) if grass[x, y][3]), CELL)
        tile.base.paste((0, 0, 0, 0), (x, 0, x + 1, top))
    return tile.image().crop((0, 0, CELL, CELL))


def foot_tile(left, right, before=None):
    """The earth under the low end of a slope tile (ADR-0298): the dirt of the ground and, in its upper corner, the
    grass of the slope coming down to the grass on its left. Drawn on four cells with its neighbors, the grass on its
    left and the slope above it, so that the grass, its light and its shade go on from one tile to the next, then cut
    out. The grass on its left is the grass of the ground, or, given the heights before of the slope tile on its left,
    the band of that slope reaching down into its own foot tile (ADR-0311): the second foot of a ramp of one tile over
    four. Rising to the right as the slope is: placed mirrored under a descent."""
    tile = lit(2 * CELL, 2 * CELL)
    earth(tile, True, CELL, CELL)
    tops = [surface(left, right, x) for x in range(CELL)]
    draw = tile.part(cast=3, closed=False, depth=4)
    if before is None:
        ground_grass(draw, CELL)
    else:
        slope_grass(draw, [surface(before[0], before[1], x) for x in range(CELL)])
    slope_grass(draw, tops, CELL)
    if before is not None:
        slope_light(tile, [surface(before[0], before[1], x) for x in range(CELL)])
    slope_light(tile, tops, CELL)
    return tile.image().crop((CELL, CELL, 2 * CELL, 2 * CELL))


def stone():
    """A grey stone block, bevelled, cracked and worn."""
    tile = lit()
    draw = tile.part(depth=3)
    draw.rectangle([0, 0, 31, 31], fill=(150, 150, 160, 255), outline=OUTLINE)
    tile.grain(21, 0.10, down=1, up=1)
    cracks = [[(8, 6), (12, 12), (10, 18), (13, 23)], [(22, 20), (26, 26)], [(19, 4), (23, 8), (22, 12)]]
    draw = tile.paint()
    for crack in cracks:
        draw.line(crack, fill=(104, 104, 118, 255))
    tile.commit()
    for crack in cracks:
        for (x0, y0), (x1, y1) in zip(crack, crack[1:]):
            steps = max(abs(x1 - x0), abs(y1 - y0))
            tile.shift([(x0 + (x1 - x0) * i // steps + 1, y0 + (y1 - y0) * i // steps + 1) for i in range(steps)], 1)
    tile.shift([(5, 25), (6, 25), (5, 26), (25, 5), (26, 5), (26, 6)], -1)
    return tile.image()


def brick():
    """Red bricks in staggered rows, each lit on its top and left and throwing its shade on the light mortar."""
    tile = lit(wrap=True)
    draw = tile.part(cast=0, closed=False)
    draw.rectangle([0, 0, 31, 31], fill=(230, 214, 186, 255))
    tints = ((196, 84, 52, 255), (206, 96, 58, 255), (184, 74, 50, 255), (200, 88, 60, 255))
    for row in range(4):
        offset = 0 if row % 2 == 0 else 8
        for column in range(-1, 3):
            x = column * 16 + offset
            draw = tile.part(cast=1, depth=2, closed=False)
            draw.rectangle([x + 1, row * 8 + 1, x + 15, row * 8 + 7], fill=tints[(row * 3 + column) % 4])
    tile.grain(22, 0.07, down=2, up=1)
    tile.shift([(5, 4), (6, 4), (22, 12), (12, 20), (13, 21), (27, 27), (3, 28)], -1)
    draw = tile.flat()
    draw.rectangle([0, 0, 31, 31], outline=OUTLINE)
    return tile.image()


def bonus(used):
    """A bonus block: polished gold with rivets and an acorn emblem, a glint across it; or brown and dented once
    used."""
    tile = lit()
    if used:
        draw = tile.part(depth=3)
        draw.rectangle([0, 0, 31, 31], fill=(140, 98, 60, 255), outline=OUTLINE)
        tile.grain(23, 0.08, down=2, up=1)
        for x, y in ((5, 5), (25, 5), (5, 25), (25, 25)):
            draw = tile.flat()
            draw.rectangle([x, y, x + 1, y + 1], fill=(80, 52, 30, 255))
            tile.shift([(x + 2, y + 2), (x + 1, y + 2), (x + 2, y + 1)], 1)
        tile.shade(lambda x, y: 9 <= x <= 22 and 10 <= y <= 21 and (x - 16) ** 2 + (y - 16) ** 2 < 36, -1)
        tile.shade(lambda x, y: (x - 17) ** 2 + (y - 17) ** 2 < 30 and (x - 16) ** 2 + (y - 16) ** 2 >= 36, 1)
        return tile.image()
    draw = tile.part(depth=3)
    draw.rectangle([0, 0, 31, 31], fill=(246, 190, 52, 255), outline=OUTLINE)
    tile.shade(lambda x, y: 2 < x < 29 and 2 < y < 29 and (x + y) in (17, 18, 19, 23), 1)
    for x, y in ((4, 4), (26, 4), (4, 26), (26, 26)):
        draw = tile.part(cast=1, depth=1.5)
        draw.rectangle([x, y, x + 1, y + 1], fill=(186, 124, 28, 255))
    draw = tile.part(cast=2)
    draw.ellipse([10, 13, 21, 25], fill=(170, 100, 40, 255), outline=OUTLINE)
    draw = tile.part(cast=1)
    draw.chord([9, 8, 22, 18], 180, 360, fill=(110, 66, 30, 255), outline=OUTLINE)
    draw = tile.paint()
    for x in range(11, 21, 3):
        draw.point((x, 10 + (x % 2)), fill=(84, 48, 22, 255))
    draw = tile.flat()
    draw.line([(15, 5), (15, 8)], fill=OUTLINE, width=2)
    draw.point((13, 16), fill=(255, 226, 170, 255))
    draw.point((13, 17), fill=(232, 176, 110, 255))
    return tile.image()


def plank(left, right):
    """A wooden plank across the top of the tile, its grain and nails showing, lit along its top and shading the
    posts that hold its ends."""
    tile = lit(wrap=not (left or right))
    x0 = 2 if left else 0
    x1 = 29 if right else 31
    if left:
        draw = tile.part(cast=0, depth=1.5)
        draw.rectangle([5, 9, 9, 19], fill=WOOD_DARK, outline=OUTLINE)
    if right:
        draw = tile.part(cast=0, depth=1.5)
        draw.rectangle([22, 9, 26, 19], fill=WOOD_DARK, outline=OUTLINE)
    draw = tile.part(cast=3, depth=2.5, closed=False)
    draw.rectangle([x0, 0, x1, 9], fill=WOOD)
    tile.shift([(x, 0) for x in range(x0, x1 + 1)], 1)
    tile.shift([(x, 9) for x in range(x0, x1 + 1)], -1)
    tile.shift([(x, 4) for x in range(x0, x1 + 1)], -2)
    tile.shift([(x, 5) for x in range(x0, x1 + 1)], 1)
    grain = [(x, y) for y, start, step in ((2, 3, 9), (7, 8, 11), (6, 1, 13)) for x0g in range(start, 32, step)
             for x in range(x0g, min(x0g + 4, 32))]
    tile.shift([(x, y) for x, y in grain if x0 < x < x1], -1)
    for x in (6, 26):
        for y in (2, 7):
            draw = tile.flat()
            draw.point((x, y), fill=(64, 56, 60, 255))
            tile.shift([(x - 1, y - 1)], 1)
    draw = tile.flat()
    if left:
        draw.line([(2, 0), (2, 9)], fill=OUTLINE)
    if right:
        draw.line([(29, 0), (29, 9)], fill=OUTLINE)
    return tile.image()


def flower(petal):
    """A flower on its stem, standing on the ground of the tile under it: four round petals around a golden heart."""
    tile = lit()
    draw = tile.part(cast=0, depth=1.5)
    draw.line([(16, 31), (16, 18)], fill=GRASS_DARK, width=2)
    draw = tile.part(cast=1)
    draw.ellipse([17, 24, 23, 28], fill=GRASS)
    draw = tile.part(cast=1)
    draw.ellipse([9, 26, 15, 29], fill=GRASS)
    for dx, dy in ((0, 4), (4, 0), (-4, 0), (0, -4)):
        draw = tile.part(cast=1)
        draw.ellipse([14 + dx, 14 + dy, 19 + dx, 19 + dy], fill=petal, outline=OUTLINE)
    draw = tile.part(cast=1)
    draw.ellipse([14, 14, 19, 19], fill=(255, 220, 60, 255), outline=OUTLINE)
    draw = tile.flat()
    draw.point((16, 16), fill=(255, 250, 200, 255))
    draw.point((17, 17), fill=(214, 150, 30, 255))
    return tile.image()


def grass():
    """A tuft of tall grass: blades leaning apart, each lit on its side toward the sun."""
    tile = Lit(CELL, CELL, DAY, None)
    for x, top, lean in ((24, 18, 4), (8, 16, -3), (20, 14, 3), (12, 12, -1), (16, 10, 1), (5, 22, -4), (27, 23, 3)):
        draw = tile.part(cast=1, depth=1.5)
        draw.polygon([(x - 2, 31), (x + lean, top), (x + 2, 31)], fill=GRASS_DARK if x % 8 else GRASS)
    return tile.image()


def bush():
    """A round bush of three leaf masses with red berries."""
    tile = Lit(CELL, CELL, DAY, LEAF_EDGE)
    for x, y, r in ((9, 22, 8), (23, 22, 8), (16, 16, 10)):
        draw = tile.part(cast=2)
        draw.ellipse([x - r, y - r, x + r, y + r], fill=GRASS_DARK, outline=LEAF_EDGE)
    draw = tile.part(cast=0, soft=True)
    draw.ellipse([8, 12, 24, 26], fill=GRASS)
    draw = tile.part(cast=1, soft=True)
    draw.ellipse([9, 11, 17, 18], fill=GRASS)
    tile.grain(24, 0.12, down=2, up=1)
    for x, y in ((12, 18), (20, 15), (18, 23), (7, 24), (25, 25)):
        draw = tile.part(cast=1, depth=1.5)
        draw.ellipse([x, y, x + 2, y + 2], fill=(220, 40, 60, 255))
        draw = tile.flat()
        draw.point((x, y), fill=(255, 170, 170, 255))
    draw = tile.part(cast=0, depth=1.5)
    draw.rectangle([2, 30, 29, 31], fill=GRASS_DARK)
    return tile.image()


def sign():
    """A wooden sign with an arrow to the right: a board of two planks nailed on a post it shades."""
    tile = lit()
    draw = tile.part(cast=0, depth=2)
    draw.rectangle([14, 14, 17, 31], fill=WOOD_DARK, outline=OUTLINE)
    draw = tile.part(cast=3, depth=2)
    draw.rectangle([4, 4, 27, 16], fill=(206, 152, 90, 255), outline=OUTLINE)
    tile.shift([(x, 10) for x in range(5, 27)], -1)
    tile.shift([(x, y) for x, y in ((7, 6), (8, 6), (9, 6), (20, 14), (21, 14), (22, 14), (11, 13), (12, 13))], -1)
    tile.shift([(x, y) for x in range(9, 20) for y in (12,)] + [(20, 13), (21, 12), (22, 11)], -1)
    draw = tile.flat()
    draw.polygon([(9, 9), (19, 9), (19, 7), (23, 10), (19, 13), (19, 11), (9, 11)], fill=(255, 250, 240, 255))
    draw.point([(6, 6), (25, 6), (6, 14), (25, 14)], fill=(92, 60, 40, 255))
    return tile.image()


def crate():
    """A wooden crate: a dark frame of planks around a lighter panel, a diagonal brace and four nails."""
    tile = lit()
    draw = tile.part(depth=3)
    draw.rectangle([0, 0, 31, 31], fill=WOOD, outline=OUTLINE)
    tile.grain(23, 0.08, down=1, up=1)
    draw = tile.part(cast=0, depth=1.5, closed=False)
    draw.rectangle([4, 4, 27, 27], fill=(214, 164, 100, 255))
    draw = tile.part(cast=1, depth=2, closed=False)
    draw.line([(5, 5), (26, 26)], fill=WOOD_DARK, width=4)
    draw.line([(5, 26), (26, 5)], fill=WOOD_DARK, width=1)
    for x, y in ((2, 2), (29, 2), (2, 29), (29, 29)):
        draw = tile.flat()
        draw.point((x, y), fill=(64, 56, 60, 255))
    draw = tile.flat()
    draw.rectangle([0, 0, 31, 31], outline=OUTLINE)
    return tile.image()


def tiles():
    """The tileset: 8 by 5 cells (see Tiles.java); the fourth row holds the tiles of the hills, slopes rising to the
    right (ADR-0268): 45 degrees, the low and the high half of a rise of one tile over two, and the flat top of a
    hill, drawn as the ground; then the earth under the low end of the 45-degree slope and of the low half
    (ADR-0298). The fifth row holds the four quarters of a ramp rising one tile over four, then the earth under the
    first two, whose grass goes below their cell (ADR-0311)."""
    image = sheet(8, 5)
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
    paste(image, 22, crate(), 8)
    paste(image, 24, hill_tile(0.0, 1.0), 8)
    paste(image, 25, hill_tile(0.0, 0.5), 8)
    paste(image, 26, hill_tile(0.5, 1.0), 8)
    paste(image, 27, ground_tile(False, False, False), 8)
    paste(image, 28, foot_tile(0.0, 1.0), 8)
    paste(image, 29, foot_tile(0.0, 0.5), 8)
    for quarter in range(4):
        paste(image, 32 + quarter, hill_tile(quarter / 4.0, (quarter + 1) / 4.0), 8)
    paste(image, 36, foot_tile(0.0, 0.25), 8)
    paste(image, 37, foot_tile(0.25, 0.5, (0.0, 0.25)), 8)
    return image


def sunlit(color, band):
    """A color of the tiles in the light of the sun, for a band of lines above the ground: the higher, the more
    golden (more red, less blue), without washing the color out."""
    weight = (AIR_BANDS - band) / AIR_BANDS
    red, green, blue = color[:3]
    return (min(255, int(round(red * (1.0 + 0.14 * weight)))), min(255, int(round(green * (1.0 + 0.07 * weight)))),
            int(round(blue * (1.0 - 0.22 * weight))), 255)


def buried(color, band):
    """A color of the tiles in the earth, for a band of lines under the grass: the deeper, the darker and bluer."""
    fall = 0.30 * (band + 1)
    return tuple(int(round(value * factor ** fall)) for value, factor in zip(color[:3], (0.80, 0.74, 0.92))) + (255,)


def sunk(color, band):
    """A color of the tiles under water, for a band of lines under its surface: as seen through the water, which
    takes more of its red than of its green, then veiled by the blue of the water, the whole darker with
    the depth. A dark color so turns blue and a pale one stays pale: the grain of the art is kept."""
    dark = 1.0 - 0.035 * band
    red, green, blue = color[0] * 0.62, color[1] * 0.80, color[2] * 0.92
    return tuple(int(round((value + (water - value) * 0.22) * dark))
                 for value, water in zip((red, green, blue), (40, 112, 196))) + (255,)


def tiles_palette(tileset):
    """The palette image of the tileset (RasterPaletteLoader): its first row holds every color of the tiles, in the
    order of their first pixel, and each next row the colors that replace them on a band of lines: the bands of the
    air from the highest, then the bands of the earth from the grass down, then the bands of the water from its
    surface down (see Raster.java)."""
    colors = []
    pixels = tileset.load()
    for y in range(tileset.height):
        for x in range(tileset.width):
            if pixels[x, y][3] == 255 and pixels[x, y] not in colors:
                colors.append(pixels[x, y])
    rows = [colors]
    for count, shift in ((AIR_BANDS, sunlit), (EARTH_BANDS, buried), (WATER_BANDS, sunk)):
        rows += [[shift(color, band) for color in colors] for band in range(count)]
    image = Image.new("RGBA", (len(colors), len(rows)))
    for y, row in enumerate(rows):
        for x, color in enumerate(row):
            image.putpixel((x, y), color)
    return image


def actor_palette(sheet):
    """The palette image of a sheet of actors (RasterPaletteLoader): its first row holds every color of the sheet, in
    the order of their first pixel, whatever its alpha, and each next row the colors that replace them under water,
    one row per band of lines under the surface: the same function of the colors as the tiles take, so that an actor
    and the tiles beside it change together (see Raster.java)."""
    colors = []
    pixels = sheet.load()
    for y in range(sheet.height):
        for x in range(sheet.width):
            color = pixels[x, y][:3] + (255,)
            if pixels[x, y][3] > 0 and color not in colors:
                colors.append(color)
    if len(colors) > 255:
        raise SystemExit("A sheet of actors has more than 255 colors: %d" % len(colors))
    rows = [colors] + [[sunk(color, band) for color in colors] for band in range(WATER_BANDS)]
    image = Image.new("RGBA", (len(colors), len(rows)))
    for y, row in enumerate(rows):
        for x, color in enumerate(row):
            image.putpixel((x, y), color)
    return image


def fox(pose, frame):
    """The fox, facing right, standing on the bottom of the cell. Poses: stand, run, jump, fall, hurt, thrown. Its
    tail, legs, body and head are lit one by one, each shading the one behind it."""
    cell = lit()
    bob = (0, 0, 1, 1)[frame] if pose == "stand" else (0, 1, 0, 1)[frame] if pose == "run" else 0
    tail_up = pose in ("jump", "fall", "thrown")
    tail = [(1, 10 + bob), (13, 22 + bob)] if tail_up else [(0, 15 + bob), (12, 25 + bob)]
    draw = cell.part()
    draw.ellipse(tail, fill=FOX, outline=OUTLINE)
    tx, ty = tail[0]
    draw = cell.paint()
    draw.ellipse((tx + 1, ty + 1, tx + 6, ty + 6), fill=CREAM)
    draw.point([(tx + 7, ty + 3), (tx + 6, ty + 6), (tx + 7, ty + 5)], fill=CREAM)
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
        draw = cell.part(cast=0)
        draw.rectangle([x0, y0, x1, y1], fill=FOX_DARK, outline=OUTLINE)
        draw = cell.paint()
        draw.line([(x0 + 1, y1 - 2), (x0 + 1, y1 - 1)], fill=SOCK)
    draw = cell.part(cast=1)
    draw.ellipse([8, 15 + bob, 24, 28 + bob], fill=FOX, outline=OUTLINE)
    draw = cell.paint()
    draw.ellipse([13, 20 + bob, 21, 27 + bob], fill=CREAM)
    draw.point([(12, 23 + bob), (22, 23 + bob), (14, 20 + bob)], fill=CREAM)
    head = 4 + bob - (1 if pose == "jump" else 0)
    draw = cell.part(cast=0)
    draw.polygon([(17, head + 2), (19, head - 4), (22, head + 1)], fill=FOX, outline=OUTLINE)
    draw.polygon([(24, head + 1), (27, head - 4), (28, head + 3)], fill=FOX, outline=OUTLINE)
    draw = cell.paint()
    draw.point([(19, head - 2), (19, head - 1), (20, head - 1), (27, head - 2), (27, head - 1), (26, head - 1)],
               fill=SOCK)
    draw = cell.part(cast=2)
    draw.ellipse([16, head, 29, head + 12], fill=FOX, outline=OUTLINE)
    draw.polygon([(25, head + 6), (31, head + 8), (25, head + 11)], fill=CREAM, outline=OUTLINE)
    draw = cell.paint()
    draw.ellipse([18, head + 7, 24, head + 12], fill=CREAM)
    draw = cell.flat()
    draw.point((31, head + 8), fill=BLACK)
    if pose == "hurt" or pose == "thrown":
        draw.line([(22, head + 3), (25, head + 6)], fill=BLACK)
        draw.line([(25, head + 3), (22, head + 6)], fill=BLACK)
    elif pose == "stand" and frame == 3:
        draw.line([(22, head + 5), (25, head + 5)], fill=BLACK)
    else:
        draw.rectangle([23, head + 3, 24, head + 5], fill=BLACK)
        draw.point((24, head + 3), fill=WHITE)
    return cell.image()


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
    """A hedgehog facing left: a brown dome bristling with quills, a cream face, a black nose; flat once stomped."""
    cell = lit()
    coat, quill = (120, 82, 56, 255), (98, 64, 44, 255)
    if flat:
        draw = cell.part()
        draw.ellipse([3, 24, 29, 31], fill=coat, outline=OUTLINE)
        cell.shift([(x, 26 + (x % 2)) for x in range(13, 27, 3)], -1)
        draw = cell.flat()
        draw.line([(8, 27), (11, 26)], fill=BLACK)
        draw.line([(8, 26), (11, 27)], fill=BLACK)
        return cell.image()
    step = (0, 1, 0, -1)[frame]
    for x in range(8, 28, 4):
        draw = cell.part(cast=0)
        draw.polygon([(x - 3, 16), (x + 1, 7 + (x % 8) // 4), (x + 3, 16)], fill=quill, outline=OUTLINE)
    for x in (10 + step, 20 - step):
        draw = cell.part(cast=0)
        draw.rectangle([x, 28, x + 3, 31], fill=(70, 46, 32, 255))
    draw = cell.part(cast=1)
    draw.ellipse([6, 11, 29, 29], fill=coat, outline=OUTLINE)
    marks = [(x, y) for y in range(14, 27, 3) for x in range(15 + (y % 2) * 2, 28, 4)
             if (x - 17.5) ** 2 / 110.0 + (y - 20) ** 2 / 64.0 < 1.0]
    draw = cell.paint()
    for x, y in marks:
        draw.line([(x, y), (x + 1, y - 2)], fill=quill)
    cell.shift([(x + 1, y) for x, y in marks], 1)
    draw = cell.part(cast=1)
    draw.ellipse([2, 17, 15, 28], fill=(240, 214, 170, 255), outline=OUTLINE)
    draw = cell.paint()
    draw.point([(11, 24), (12, 23), (10, 25)], fill=(244, 168, 150, 255))
    draw = cell.flat()
    draw.ellipse([1, 20, 4, 23], fill=BLACK)
    draw.point((2, 21), fill=(150, 150, 170, 255))
    draw.rectangle([8, 19, 9, 21], fill=BLACK)
    draw.point((8, 19), fill=WHITE)
    return cell.image()


def beetle(frame, flat=False):
    """A beetle facing left: a shiny violet shell in two halves and a black head; on its back once stomped."""
    cell = lit()
    shell = (126, 82, 196, 255)
    if flat:
        draw = cell.part()
        draw.chord([5, 18, 27, 34], 180, 360, fill=(110, 70, 170, 255), outline=OUTLINE)
        draw = cell.flat()
        for x in (9, 15, 21):
            draw.line([(x, 20), (x - 2, 15)], fill=BLACK)
        return cell.image()
    step = frame % 2
    draw = cell.flat()
    for x in (10, 16, 22):
        draw.line([(x, 26), (x - 3 + step * 2, 31)], fill=BLACK, width=2)
    draw = cell.part(cast=1)
    draw.chord([7, 10, 29, 34], 180, 360, fill=shell, outline=OUTLINE)
    draw = cell.paint()
    draw.line([(18, 11), (18, 22)], fill=(80, 50, 140, 255))
    draw.ellipse([22, 16, 25, 19], fill=(94, 58, 160, 255))
    draw.ellipse([11, 18, 13, 20], fill=(94, 58, 160, 255))
    cell.shift([(19, y) for y in range(12, 22)], 1)
    draw = cell.flat()
    draw.ellipse([11, 13, 16, 16], fill=(214, 196, 255, 255))
    draw.point([(12, 13), (13, 13)], fill=WHITE)
    draw.point((21, 13), fill=(214, 196, 255, 255))
    draw = cell.part(cast=1)
    draw.ellipse([1, 16, 11, 27], fill=(52, 44, 66, 255), outline=OUTLINE)
    draw = cell.flat()
    draw.rectangle([3, 19, 4, 21], fill=WHITE)
    draw.point((3, 21), fill=BLACK)
    draw.line([(4, 17), (1, 12)], fill=BLACK)
    draw.point((1, 12), fill=(126, 82, 196, 255))
    return cell.image()


def bee(frame, dazed=False):
    """A bee facing left: a striped yellow body, a stinger at the back, a veined wing flapping."""
    cell = lit()
    wing = (2, 6, 10, 6)[frame] if not dazed else 6
    draw = cell.flat()
    draw.ellipse([12, wing, 22, wing + 10], fill=(220, 240, 255, 200), outline=(120, 150, 190, 255))
    draw.line([(17, wing + 2), (17, wing + 8)], fill=(170, 200, 232, 230))
    draw.line([(14, wing + 4), (17, wing + 7)], fill=(170, 200, 232, 230))
    draw.point([(15, wing + 2), (16, wing + 1)], fill=(255, 255, 255, 240))
    draw.polygon([(26, 18), (31, 20), (26, 22)], fill=BLACK)
    draw = cell.part(cast=1)
    draw.ellipse([6, 12, 28, 27], fill=(255, 210, 40, 255), outline=OUTLINE)
    draw = cell.paint()
    for x in (14, 20):
        draw.rectangle([x, 13, x + 2, 26], fill=(46, 36, 40, 255))
    draw = cell.part(cast=1)
    draw.ellipse([2, 13, 12, 24], fill=(255, 210, 40, 255), outline=OUTLINE)
    draw = cell.flat()
    if dazed:
        draw.line([(4, 16), (7, 19)], fill=BLACK)
        draw.line([(7, 16), (4, 19)], fill=BLACK)
    else:
        draw.rectangle([4, 16, 5, 18], fill=BLACK)
        draw.point((4, 16), fill=WHITE)
    draw.line([(5, 13), (3, 8)], fill=BLACK)
    draw.point((3, 21), fill=(232, 120, 60, 255))
    return cell.image()


def bat(frame, dazed=False):
    """A bat, its ribbed wings up, level, down and level."""
    cell = lit()
    tip = (6, 14, 22, 14)[frame] if not dazed else 22
    color = (96, 70, 120, 255)
    rib = (70, 48, 92, 255)
    draw = cell.part(cast=0)
    draw.polygon([(13, 16), (1, tip), (4, 20), (8, 18), (11, 22)], fill=color, outline=OUTLINE)
    draw = cell.part(cast=0)
    draw.polygon([(19, 16), (31, tip), (28, 20), (24, 18), (21, 22)], fill=color, outline=OUTLINE)
    draw = cell.paint()
    draw.line([(12, 17), (5, (tip + 20) // 2 + (1 if tip < 20 else -1))], fill=rib)
    draw.line([(20, 17), (27, (tip + 20) // 2 + (1 if tip < 20 else -1))], fill=rib)
    draw = cell.part(cast=0)
    draw.polygon([(11, 13), (12, 7), (15, 12)], fill=color, outline=OUTLINE)
    draw.polygon([(17, 12), (20, 7), (21, 13)], fill=color, outline=OUTLINE)
    draw = cell.part(cast=1)
    draw.ellipse([10, 11, 22, 25], fill=(120, 92, 146, 255), outline=OUTLINE)
    draw = cell.paint()
    draw.ellipse([13, 19, 19, 24], fill=(146, 118, 170, 255))
    draw = cell.flat()
    if dazed:
        for x in (12, 17):
            draw.line([(x, 15), (x + 3, 18)], fill=WHITE)
            draw.line([(x + 3, 15), (x, 18)], fill=WHITE)
    else:
        draw.rectangle([13, 16, 14, 17], fill=(255, 230, 80, 255))
        draw.rectangle([18, 16, 19, 17], fill=(255, 230, 80, 255))
        draw.point([(14, 17), (19, 17)], fill=(232, 150, 40, 255))
        draw.point([(13, 16), (18, 16)], fill=(255, 252, 200, 255))
        draw.point((15, 21), fill=WHITE)
        draw.point((17, 21), fill=WHITE)
    return cell.image()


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
    """A gold coin turning: full, narrow, edge, narrow; its rim raised, a glint sliding over it as it turns."""
    cell = lit(size)
    scale = size / CELL
    half = (9, 6, 2, 6)[frame] * scale
    center, top, bottom = size / 2, 6 * scale, 26 * scale
    draw = cell.part(depth=2 if size == CELL else 1.5)
    draw.ellipse([center - half, top, center + half, bottom], fill=GOLD, outline=OUTLINE)
    if half > 3:
        draw = cell.paint()
        draw.ellipse([center - half + 3 * scale, top + 3 * scale, center + half - 3 * scale, bottom - 3 * scale],
                     outline=(255, 240, 150, 255))
        draw.line([(center, top + 6 * scale), (center, bottom - 6 * scale)], fill=(200, 140, 20, 255),
                  width=max(1, int(2 * scale)))
        if size == CELL:
            draw = cell.flat()
            glint = ((center - half + 4, top + 5), (center - 2, top + 4), None, (center + 1, top + 5))[frame]
            draw.line([glint, (glint[0] + 1, glint[1] - 1)], fill=(255, 255, 236, 255))
            draw.point((glint[0], glint[1] + 1), fill=(255, 250, 200, 255))
    elif size == CELL:
        cell.shift([(int(center) - 1, y) for y in range(int(top) + 2, int(bottom) - 1)], 1)
    return cell.image()


def heart(size, color=(236, 52, 76, 255), outline=OUTLINE, cell_size=CELL):
    """A heart of a given width, centered in its cell, glossy: lit on its upper left, shaded under."""
    cell = Lit(cell_size, cell_size, DAY, outline)
    draw = cell.part(depth=2 if size < 14 else 3)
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
        draw = cell.flat()
        draw.ellipse([c - 1.5 * r, top + r * 0.5, c - r * 0.7, top + r * 1.2], fill=blend(color, WHITE, 0.72))
    return cell.image()


def mark(frame):
    """The mark of a hit: a star burst growing and fading, white at its heart, yellow, then orange at its points."""
    cell = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    draw = ImageDraw.Draw(cell)
    radius = (6, 10, 13, 15)[frame]
    alpha = (255, 230, 170, 100)[frame]
    for scale, fill, edge in ((1.0, (255, 196, 70, alpha), (255, 140, 40, alpha)),
                              (0.72, (255, 240, 150, alpha), None), (0.42, (255, 255, 236, alpha), None)):
        points = []
        for i in range(16):
            angle = math.pi * i / 8
            r = radius * scale if i % 2 == 0 else radius * scale * 0.45
            points.append((16 + r * math.cos(angle), 16 + r * math.sin(angle)))
        draw.polygon(points, fill=fill, outline=edge)
    if frame >= 2:
        for i in range(8):
            angle = math.pi * i / 4 + 0.39
            x, y = 16 + (radius - 2) * math.cos(angle), 16 + (radius - 2) * math.sin(angle)
            draw.point((x, y), fill=(255, 250, 220, alpha))
    return cell


def splash(frame):
    """A splash where something enters the water: a crown of drops that rises from a ring on the surface, spreads
    and falls back, white at its heart and pale blue at its edge, fading. Its base is the last row of its cell,
    which the game puts on the surface."""
    cell = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    draw = ImageDraw.Draw(cell)
    alpha = (255, 240, 190, 110)[frame]
    height = (6, 13, 10, 4)[frame]
    spread = (5, 9, 13, 15)[frame]
    foam, edge = (236, 250, 255, alpha), (140, 205, 248, alpha)
    base = CELL - 1
    draw.ellipse([16 - spread, base - 2, 16 + spread, base], outline=edge)
    draw.polygon([(14, base - 1), (18, base - 1), (17, base - height), (15, base - height)], fill=foam)
    for side in (-1, 1):
        for reach, rise in ((0.4, 0.55), (0.75, 1.0), (1.0, 0.45)):
            x, y = 16 + side * spread * reach, base - 1 - (height - 1) * rise
            draw.ellipse([x - 1.5, y - 1.5, x + 1.5, y + 1.5], fill=foam, outline=edge)
    return cell


def sparkles():
    """The sparkles of a coin taken (ADR-0311): four frames of 8 by 8 pixels, played over the life of a particle, a
    star of four points that twinkles out: a white heart, pale gold arms and gold tips, then shorter arms, a small
    cross and a last speck."""
    image = Image.new("RGBA", (32, 8), (0, 0, 0, 0))
    pale = (255, 240, 150, 255)
    for frame, reach in enumerate((3, 2, 1, 0)):
        left = frame * 8
        for step in range(1, reach + 1):
            color = GOLD if step == reach and reach > 1 else pale
            for dx, dy in ((step, 0), (-step, 0), (0, step), (0, -step)):
                image.putpixel((left + 3 + dx, 3 + dy), color)
        if frame == 1:
            for dx, dy in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
                image.putpixel((left + 3 + dx, 3 + dy), GOLD)
        image.putpixel((left + 3, 3), WHITE if frame < 3 else pale)
    return image


def items():
    """The items sheet: the coin turning, the heart beating, the hit mark, the splash."""
    image = sheet(4, 4)
    for frame in range(4):
        paste(image, frame, coin(frame), 4)
        paste(image, 4 + frame, heart((16, 18, 20, 18)[frame]), 4)
        paste(image, 8 + frame, mark(frame), 4)
        paste(image, 12 + frame, splash(frame), 4)
    return image


def den(inside):
    """The den: an old hollow stump with ribbed bark and roots, heaps of leaves on top and a deep round door; the fox
    peeks out once home, in a warm light."""
    cell = Lit(64, 96, DAY, OUTLINE)
    cell.outlines.add(LEAF_EDGE)
    draw = cell.part(depth=5)
    draw.rectangle([10, 36, 54, 95], fill=BARK, outline=OUTLINE)
    draw.polygon([(10, 95), (2, 95), (10, 82)], fill=BARK, outline=OUTLINE)
    draw.polygon([(54, 95), (62, 95), (54, 80)], fill=BARK, outline=OUTLINE)
    draw = cell.paint()
    draw.line([(10, 83), (10, 94)], fill=BARK)
    draw.line([(54, 81), (54, 94)], fill=BARK)
    for x, wobble in ((18, 0.0), (24, 1.4), (30, 2.3), (37, 0.7), (44, 3.1), (49, 1.9)):
        ridge = [(x + int(1.4 * math.sin(y / 7.0 + wobble)), y) for y in range(40, 93)]
        cell.shift(ridge, -1)
        cell.shift([(px + 1, py) for px, py in ridge if py % 3], 1)
    cell.grain(41, 0.05, down=2, up=1, box=(11, 37, 54, 95))
    draw = cell.flat()
    draw.ellipse([40, 46, 45, 50], fill=(96, 62, 38, 255), outline=(70, 44, 28, 255))
    for x, y, r in ((14, 22, 14), (50, 22, 14), (32, 30, 16), (32, 14, 17)):
        draw = cell.part(cast=3)
        draw.ellipse([x - r, y - r, x + r, y + r], fill=GRASS_DARK, outline=LEAF_EDGE)
    for x, y, r in ((10, 16, 7), (26, 8, 8), (42, 12, 8), (24, 26, 8), (40, 28, 7), (52, 18, 6)):
        draw = cell.part(cast=1, soft=True)
        draw.ellipse([x - r, y - r, x + r, y + r], fill=GRASS_DARK)
    cell.grain(42, 0.10, down=1, up=1, box=(0, 0, 64, 47))
    for x, y in ((22, 12), (40, 10), (30, 24), (46, 26), (10, 20)):
        draw = cell.part(cast=1, depth=2)
        draw.ellipse([x, y, x + 6, y + 5], fill=GRASS_LIGHT)
    draw = cell.flat()
    hollow, deep = (46, 28, 20, 255), (30, 18, 14, 255)
    draw.chord([18, 56, 46, 96], 180, 360, fill=hollow, outline=OUTLINE)
    draw.rectangle([18, 76, 46, 95], fill=hollow)
    draw.line([(18, 76), (18, 95)], fill=OUTLINE)
    draw.line([(46, 76), (46, 95)], fill=OUTLINE)
    draw.chord([20, 58, 42, 92], 180, 360, fill=deep)
    draw.rectangle([20, 75, 38, 95], fill=deep)
    if inside:
        draw.chord([22, 66, 44, 100], 180, 360, fill=(112, 64, 30, 255))
        draw.rectangle([22, 83, 44, 95], fill=(112, 64, 30, 255))
        draw.chord([25, 72, 43, 104], 180, 360, fill=(170, 102, 40, 255))
        draw.rectangle([25, 88, 43, 95], fill=(170, 102, 40, 255))
    cell.commit()
    picture = cell.image()
    if inside:
        face = fox("stand", 0).crop((14, 0, 32, 18))
        picture.alpha_composite(face, (23, 70))
        draw = ImageDraw.Draw(picture)
        for x, y in ((8, 48), (52, 54), (30, 40)):
            draw.polygon([(x, y - 4), (x + 1, y - 1), (x + 4, y), (x + 1, y + 1), (x, y + 4), (x - 1, y + 1),
                          (x - 4, y), (x - 1, y - 1)], fill=(255, 250, 200, 255))
            draw.point((x, y), fill=WHITE)
    return picture


def dens():
    """The den sheet: empty, then with the fox inside."""
    image = sheet(2, 1, 64, 96)
    paste(image, 0, den(False), 2, 64, 96)
    paste(image, 1, den(True), 2, 64, 96)
    return image


LOOP_WIDTH, LOOP_HEIGHT = 128, 120
LOOP_CENTER = (64, 64)
LOOP_INNER = 56
LOOP_GRASS = 59
LOOP_OUTER = 62


def loop_ring():
    """A loop (ADR-0312): a ring of earth under a lining of grass, the grass on its inside where the fox runs, its
    blades into the earth, pebbles in the earth, lit from the top left as one rounded band. The inner edge of the grass
    is the track, a circle of 56 pixels (1.75 m) around the center, 64 pixels above the bottom of the picture; the
    ring stands on the bottom, the ground line, and nothing is drawn under it. The outer edge, 63 pixels from the
    center, stays inside the picture."""
    cx, cy = LOOP_CENTER
    ring = lit(LOOP_WIDTH, LOOP_HEIGHT)

    def ring_pixels(low, high):
        return [(x, y) for y in range(LOOP_HEIGHT) for x in range(LOOP_WIDTH)
                if low <= math.hypot(x + 0.5 - cx, y + 0.5 - cy) < high]

    draw = ring.part(cast=0, depth=3, closed=False)
    draw.point(ring_pixels(LOOP_INNER - 0.5, LOOP_OUTER + 1), fill=DIRT)
    ring.grain(51, 0.12, down=2, up=1)
    rng = random.Random(52)
    for _ in range(14):
        angle = rng.uniform(0.0, 2.0 * math.pi)
        radius = rng.uniform(LOOP_GRASS + 1.0, LOOP_OUTER - 1.0)
        x, y = int(cx + radius * math.cos(angle)), int(cy + radius * math.sin(angle))
        if y < LOOP_HEIGHT - 2:
            draw = ring.part(cast=1, depth=1.5)
            draw.rectangle([x, y, x + 1, y + 1], fill=(160, 124, 92, 255))
    draw = ring.part(cast=2, depth=2, closed=False)
    draw.point(ring_pixels(LOOP_INNER - 0.5, LOOP_GRASS), fill=GRASS)
    for step in range(48):
        angle = step * 2.0 * math.pi / 48
        tip = [(cx + (LOOP_GRASS + 2.5) * math.cos(angle), cy + (LOOP_GRASS + 2.5) * math.sin(angle))]
        for side in (-1, 1):
            spread = angle + side * 0.045
            tip.append((cx + (LOOP_GRASS - 0.5) * math.cos(spread), cy + (LOOP_GRASS - 0.5) * math.sin(spread)))
        draw.polygon([tip[1], tip[0], tip[2]], fill=GRASS)
    ring.shift(ring_pixels(LOOP_INNER + 0.5, LOOP_INNER + 1.5), 1)
    ring.shift([(x, y) for x, y in ring_pixels(LOOP_INNER + 1.5, LOOP_INNER + 2.5) if (x * 7 + y * 3) % 5 == 0], -1)
    draw = ring.flat()
    draw.point(ring_pixels(LOOP_INNER - 1.5, LOOP_INNER - 0.5), fill=OUTLINE)
    draw.point(ring_pixels(LOOP_OUTER + 1, LOOP_OUTER + 2), fill=OUTLINE)
    return ring.image()


def loops():
    """The loop sheet: its back, the ring but its lower left quarter, then its front, that quarter, drawn over the
    fox, which passes behind it where it enters and in front of the rest (ADR-0312)."""
    picture = loop_ring()
    cx, cy = LOOP_CENTER
    back = picture.copy()
    front = Image.new("RGBA", picture.size, (0, 0, 0, 0))
    source = picture.load()
    for y in range(cy, LOOP_HEIGHT):
        for x in range(0, cx):
            front.putpixel((x, y), source[x, y])
            back.putpixel((x, y), (0, 0, 0, 0))
    image = sheet(2, 1, LOOP_WIDTH, LOOP_HEIGHT)
    paste(image, 0, back, 2, LOOP_WIDTH, LOOP_HEIGHT)
    paste(image, 1, front, 2, LOOP_WIDTH, LOOP_HEIGHT)
    return image


def icons():
    """The display icons, 16 by 16: full heart, empty heart, fox head, coin, clock."""
    image = sheet(5, 1, 16, 16)
    paste(image, 0, heart(12, cell_size=16), 5, 16, 16)
    paste(image, 1, heart(12, (70, 40, 50, 255), (30, 20, 24, 255), 16), 5, 16, 16)
    paste(image, 2, fox("stand", 0).crop((14, 0, 32, 18)).resize((16, 16), Image.NEAREST), 5, 16, 16)
    paste(image, 3, coin(0, 16), 5, 16, 16)
    clock = lit(16)
    draw = clock.part(depth=2)
    draw.ellipse([1, 1, 14, 14], fill=(244, 244, 250, 255), outline=OUTLINE)
    draw = clock.flat()
    draw.line([(8, 8), (8, 4)], fill=BLACK)
    draw.line([(8, 8), (11, 8)], fill=BLACK)
    draw.point((8, 8), fill=(214, 60, 60, 255))
    draw.point([(8, 2), (13, 8), (8, 13), (2, 8)], fill=(150, 150, 170, 255))
    paste(image, 4, clock.image(), 5, 16, 16)
    return image


def write_wav(name, samples):
    """Writes mono 16-bit PCM at 22.05 kHz."""
    with wave.open(os.path.join(SOUNDS, name), "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(b"".join(struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32000)) for s in samples))


def sounds():
    """Effects: jump, coin, stomp, hurt, bump, heart, extra life, life lost, level cleared, game over, menu and splash."""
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
    write_wav("splash.wav", mix((0.0, note(0, 0.22, "noise", 5.0, 0.3)), (0.03, sweep(900, 300, 0.12, "sine", 6.0, 0.3))))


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
    grove().save(os.path.join(IMAGES, "grove.png"))
    clouds().save(os.path.join(IMAGES, "clouds.png"))
    plain().convert("RGB").save(os.path.join(IMAGES, "plain.png"))
    tileset = tiles()
    tileset.save(os.path.join(IMAGES, "tiles.png"))
    tiles_palette(tileset).convert("RGB").save(os.path.join(IMAGES, "tiles-palette.png"))
    fox_sheet, monster_sheet = foxes(), monsters()
    fox_sheet.save(os.path.join(IMAGES, "fox.png"))
    monster_sheet.save(os.path.join(IMAGES, "monsters.png"))
    actor_palette(fox_sheet).convert("RGB").save(os.path.join(IMAGES, "fox-palette.png"))
    actor_palette(monster_sheet).convert("RGB").save(os.path.join(IMAGES, "monsters-palette.png"))
    items().save(os.path.join(IMAGES, "items.png"))
    sparkles().save(os.path.join(IMAGES, "sparkles.png"))
    dens().save(os.path.join(IMAGES, "den.png"))
    loops().save(os.path.join(IMAGES, "loop.png"))
    icons().save(os.path.join(IMAGES, "icons.png"))
    Image.new("RGBA", (4, 4), (255, 255, 255, 255)).save(os.path.join(IMAGES, "white.png"))
    sounds()
    music()
    return 0


if __name__ == "__main__":
    sys.exit(main())
