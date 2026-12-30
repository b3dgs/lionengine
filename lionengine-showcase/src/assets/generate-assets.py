#!/usr/bin/env python3
"""Generates the assets of the Neon Rally showcase game (images and sounds), deterministically.

Usage (from the repository root, Python 3 with Pillow):
    python3 -I lionengine-showcase/src/assets/generate-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/rally/: images/*.png and
sounds/*.wav. Everything is drawn or synthesized here, without third-party material and without AI model, so the
assets share the license of the repository. Images are white or gray where the game tints them (paddles, font),
colored where they keep their own colors (background, court, ball). The neon is its own light: the paddles and the
ball are shaded as tubes around a white heart, and the court and the grid spill their glow on the floor.
"""
import math
import os
import random
import struct
import sys
import wave

from PIL import Image, ImageChops, ImageDraw, ImageFilter

sys.dont_write_bytecode = True

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "main", "resources",
                    "com", "b3dgs", "lionengine", "showcase", "rally")
IMAGES = os.path.join(ROOT, "images")
SOUNDS = os.path.join(ROOT, "sounds")

WIDTH, HEIGHT = 640, 360
COURT_LENGTH, COURT_WIDTH = 320, 240

# 5x7 glyphs of the characters 32 to 95, one string of 7 rows of 5 columns per glyph.
FONT = {
    " ": "..... ..... ..... ..... ..... ..... .....",
    "!": "..#.. ..#.. ..#.. ..#.. ..#.. ..... ..#..",
    "\"": ".#.#. .#.#. ..... ..... ..... ..... .....",
    "#": ".#.#. ##### .#.#. .#.#. .#.#. ##### .#.#.",
    "$": "..#.. .#### #.#.. .###. ..#.# ####. ..#..",
    "%": "##... ##..# ...#. ..#.. .#... #..## ...##",
    "&": ".##.. #..#. #.#.. .#... #.#.# #..#. .##.#",
    "'": "..#.. ..#.. ..... ..... ..... ..... .....",
    "(": "...#. ..#.. .#... .#... .#... ..#.. ...#.",
    ")": ".#... ..#.. ...#. ...#. ...#. ..#.. .#...",
    "*": "..... ..#.. #.#.# .###. #.#.# ..#.. .....",
    "+": "..... ..#.. ..#.. ##### ..#.. ..#.. .....",
    ",": "..... ..... ..... ..... .##.. ..#.. .#...",
    "-": "..... ..... ..... ##### ..... ..... .....",
    ".": "..... ..... ..... ..... ..... .##.. .##..",
    "/": "....# ...#. ...#. ..#.. .#... .#... #....",
    "0": ".###. #...# #..## #.#.# ##..# #...# .###.",
    "1": "..#.. .##.. ..#.. ..#.. ..#.. ..#.. .###.",
    "2": ".###. #...# ....# ...#. ..#.. .#... #####",
    "3": "##### ...#. ..#.. ...#. ....# #...# .###.",
    "4": "...#. ..##. .#.#. #..#. ##### ...#. ...#.",
    "5": "##### #.... ####. ....# ....# #...# .###.",
    "6": "..##. .#... #.... ####. #...# #...# .###.",
    "7": "##### ....# ...#. ..#.. .#... .#... .#...",
    "8": ".###. #...# #...# .###. #...# #...# .###.",
    "9": ".###. #...# #...# .#### ....# ...#. .##..",
    ":": "..... .##.. .##.. ..... .##.. .##.. .....",
    ";": "..... .##.. .##.. ..... .##.. ..#.. .#...",
    "<": "...#. ..#.. .#... #.... .#... ..#.. ...#.",
    "=": "..... ..... ##### ..... ##### ..... .....",
    ">": ".#... ..#.. ...#. ....# ...#. ..#.. .#...",
    "?": ".###. #...# ....# ...#. ..#.. ..... ..#..",
    "@": ".###. #...# ....# .##.# #.#.# #.#.# .###.",
    "A": ".###. #...# #...# ##### #...# #...# #...#",
    "B": "####. #...# #...# ####. #...# #...# ####.",
    "C": ".###. #...# #.... #.... #.... #...# .###.",
    "D": "###.. #..#. #...# #...# #...# #..#. ###..",
    "E": "##### #.... #.... ####. #.... #.... #####",
    "F": "##### #.... #.... ####. #.... #.... #....",
    "G": ".###. #...# #.... #.### #...# #...# .####",
    "H": "#...# #...# #...# ##### #...# #...# #...#",
    "I": ".###. ..#.. ..#.. ..#.. ..#.. ..#.. .###.",
    "J": "..### ...#. ...#. ...#. ...#. #..#. .##..",
    "K": "#...# #..#. #.#.. ##... #.#.. #..#. #...#",
    "L": "#.... #.... #.... #.... #.... #.... #####",
    "M": "#...# ##.## #.#.# #.#.# #...# #...# #...#",
    "N": "#...# #...# ##..# #.#.# #..## #...# #...#",
    "O": ".###. #...# #...# #...# #...# #...# .###.",
    "P": "####. #...# #...# ####. #.... #.... #....",
    "Q": ".###. #...# #...# #...# #.#.# #..#. .##.#",
    "R": "####. #...# #...# ####. #.#.. #..#. #...#",
    "S": ".#### #.... #.... .###. ....# ....# ####.",
    "T": "##### ..#.. ..#.. ..#.. ..#.. ..#.. ..#..",
    "U": "#...# #...# #...# #...# #...# #...# .###.",
    "V": "#...# #...# #...# #...# #...# .#.#. ..#..",
    "W": "#...# #...# #...# #.#.# #.#.# #.#.# .#.#.",
    "X": "#...# #...# .#.#. ..#.. .#.#. #...# #...#",
    "Y": "#...# #...# .#.#. ..#.. ..#.. ..#.. ..#..",
    "Z": "##### ....# ...#. ..#.. .#... #.... #####",
    "[": ".###. .#... .#... .#... .#... .#... .###.",
    "\\": "#.... .#... .#... ..#.. ...#. ...#. ....#",
    "]": ".###. ...#. ...#. ...#. ...#. ...#. .###.",
    "^": "..#.. .#.#. #...# ..... ..... ..... .....",
    "_": "..... ..... ..... ..... ..... ..... #####",
}

# Accented capitals and the inverted marks of French, Spanish, German, Portuguese and Italian, after the characters 32
# to 95, in the order of the font sheets (and of GameText.CHARACTERS): each letter is its 5 by 7 glyph squeezed to 5
# rows under an accent row and an empty row, the cedilla under a C squeezed to 6 rows, the inverted marks turned upside
# down.
ACCENTS = {
    "acute": "...#.",
    "grave": ".#...",
    "circumflex": ".###.",
    "diaeresis": ".#.#.",
    "tilde": ".##.#",
}
EXTRA = [
    ("\u00c0", "A", "grave"), ("\u00c1", "A", "acute"), ("\u00c2", "A", "circumflex"), ("\u00c3", "A", "tilde"),
    ("\u00c4", "A", "diaeresis"), ("\u00c7", "C", "cedilla"), ("\u00c8", "E", "grave"), ("\u00c9", "E", "acute"),
    ("\u00ca", "E", "circumflex"), ("\u00cb", "E", "diaeresis"), ("\u00cc", "I", "grave"), ("\u00cd", "I", "acute"),
    ("\u00ce", "I", "circumflex"), ("\u00cf", "I", "diaeresis"), ("\u00d1", "N", "tilde"), ("\u00d2", "O", "grave"),
    ("\u00d3", "O", "acute"), ("\u00d4", "O", "circumflex"), ("\u00d5", "O", "tilde"), ("\u00d6", "O", "diaeresis"),
    ("\u00d9", "U", "grave"), ("\u00da", "U", "acute"), ("\u00db", "U", "circumflex"), ("\u00dc", "U", "diaeresis"),
    ("\u00a1", "!", "inverted"), ("\u00bf", "?", "inverted"),
]


def squeeze(rows):
    """Drops one row of a 7-row glyph: the first one equal to the next, else the second one."""
    for index in range(len(rows) - 1):
        if rows[index] == rows[index + 1]:
            return rows[:index] + rows[index + 1:]
    return rows[:1] + rows[2:]


def accented(base, mark):
    """The glyph of an accented capital or an inverted mark, from its base glyph."""
    rows = FONT[base].split(" ")
    if mark == "inverted":
        rows = [row[::-1] for row in reversed(rows)]
    elif mark == "cedilla":
        rows = squeeze(rows) + ["..#.."]
    else:
        rows = [ACCENTS[mark], "....."] + squeeze(squeeze(rows))
    return " ".join(rows)


for _character, _base, _mark in EXTRA:
    FONT[_character] = accented(_base, _mark)

# Every character of the font sheets, in sheet order: 32 to 95, then the accented capitals and the inverted marks.
CHARACTERS = [chr(code) for code in range(32, 96)] + [character for character, _, _ in EXTRA]
# Rows of 16 characters of the font sheets.
FONT_ROWS = (len(CHARACTERS) + 15) // 16


def glow(size, draw_core, blur, strength):
    """Draws a white core on a transparent image and adds a soft glow around it."""
    core = Image.new("RGBA", size, (0, 0, 0, 0))
    draw_core(ImageDraw.Draw(core))
    halo = core.filter(ImageFilter.GaussianBlur(blur))
    alpha = halo.getchannel("A").point(lambda a: min(255, int(a * strength)))
    halo.putalpha(alpha)
    return Image.alpha_composite(halo, core)


def font():
    """Font sheet: 16 columns by 6 rows of 8 by 8 cells, the characters of CHARACTERS; white glyphs, a little gray
    toward their foot and on their lower right edge so that a tint keeps a shade, with a dark shadow."""
    sheet = Image.new("RGBA", (16 * 8, FONT_ROWS * 8), (0, 0, 0, 0))
    pixels = sheet.load()
    for index, character in enumerate(CHARACTERS):
        rows = FONT[character].split(" ")
        left, top = (index % 16) * 8 + 1, (index // 16) * 8
        lit = {(x, y) for y, row in enumerate(rows) for x, cell in enumerate(row) if cell == "#"}
        for x, y in lit:
            pixels[left + x + 1, top + y + 1] = (10, 4, 30, 200)
        for x, y in lit:
            level = 255 - y * 5
            if (x + 1, y) not in lit and (x, y + 1) not in lit:
                level -= 20
            elif (x - 1, y) not in lit and (x, y - 1) not in lit:
                level = 255
            pixels[left + x, top + y] = (level, level, level, 255)
    return sheet


HORIZON = 210
GRID_FRAMES = 8
SUN_RADIUS = 56


def skyline(rng):
    """The height of the far mountains above the horizon at each column: jagged ranges at both sides, none in the
    middle, where the sun sets."""
    peaks, x = [], -20
    while x < WIDTH + 40:
        peaks.append((x, rng.uniform(0.35, 1.0)))
        x += rng.randrange(14, 34)
    heights = []
    for x in range(WIDTH):
        for (x0, h0), (x1, h1) in zip(peaks, peaks[1:]):
            if x0 <= x < x1:
                t = (x - x0) / (x1 - x0)
                # a peak, then a pass half way to the next one
                jag = h0 + (h1 - h0) * t - 0.45 * (1.0 - abs(2.0 * t - 1.0))
                reach = min(1.0, max(0.0, (abs(x - WIDTH / 2) - 84) / 150.0))
                heights.append(max(0.0, jag) * reach ** 0.8 * 58.0)
                break
    return heights


def background():
    """Synthwave night sky: a purple gradient with stars, a striped sun setting behind the horizon and lighting the
    haze above it, dark mountains at both sides with their slopes toward the sun lit and a neon edge, the glowing
    horizon line, and under it the ground, lighter where the sun is mirrored; the grid below is animated."""
    rng = random.Random(2026)
    image = Image.new("RGBA", (WIDTH, HEIGHT))
    pixels = image.load()
    for y in range(HEIGHT):
        t = y / HORIZON if y < HORIZON else 1.0 - (y - HORIZON) / (HEIGHT - HORIZON) * 0.6
        for x in range(WIDTH):
            reach = math.hypot(x - WIDTH / 2, (y - HORIZON) * 1.6)
            haze = max(0.0, 1.0 - reach / 330.0) ** 2.4
            if y >= HORIZON:
                haze *= 0.5
            pixels[x, y] = (int(8 + 52 * t + 150 * haze), int(6 + 10 * t + 34 * haze), int(24 + 50 * t + 70 * haze),
                            255)
    for _ in range(140):
        x, y = rng.randrange(WIDTH), rng.randrange(HORIZON - 20)
        level = rng.randrange(90, 230)
        image.putpixel((x, y), (level, level, min(255, level + 25), 255))
    for _ in range(12):
        x, y = rng.randrange(4, WIDTH - 4), rng.randrange(4, HORIZON - 80)
        tint = rng.choice(((255, 255, 255), (150, 240, 255), (255, 170, 230)))
        image.putpixel((x, y), (255, 255, 255, 255))
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            image.putpixel((x + dx, y + dy), tuple(int(c * 0.62) for c in tint) + (255,))
        for dx, dy in ((-2, 0), (2, 0), (0, -2), (0, 2)):
            image.putpixel((x + dx, y + dy), tuple(int(c * 0.3) + 20 for c in tint) + (255,))
    halo = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0))
    ImageDraw.Draw(halo).ellipse([WIDTH // 2 - SUN_RADIUS - 6, HORIZON - SUN_RADIUS - 6, WIDTH // 2 + SUN_RADIUS + 6,
                                  HORIZON + SUN_RADIUS + 6], fill=(255, 90, 170, 130))
    halo = halo.filter(ImageFilter.GaussianBlur(14))
    halo.paste((0, 0, 0, 0), (0, HORIZON, WIDTH, HEIGHT))
    image = Image.alpha_composite(image, halo)
    pixels = image.load()
    for y in range(HORIZON - SUN_RADIUS, HORIZON):
        height = HORIZON - y
        gap = height < 40 and (height + 2) % 8 < max(1, 5 - height // 8)
        if gap:
            continue
        t = height / SUN_RADIUS
        color = (255, int(74 + 160 * t ** 0.8), int(170 - 84 * t))
        for x in range(WIDTH // 2 - SUN_RADIUS, WIDTH // 2 + SUN_RADIUS + 1):
            reach = math.hypot(x - WIDTH / 2, height)
            if reach <= SUN_RADIUS:
                rim = 0.82 if reach > SUN_RADIUS - 1.5 else 1.0
                pixels[x, y] = tuple(int(c * rim) for c in color) + (255,)
    heights = skyline(random.Random(7))
    for x in range(WIDTH):
        height = int(heights[x])
        if height <= 0:
            continue
        toward = heights[min(WIDTH - 1, x + 2)] - heights[max(0, x - 2)]
        facing = toward < -0.6 if x < WIDTH / 2 else toward > 0.6
        for y in range(HORIZON - height, HORIZON):
            depth = y - (HORIZON - height)
            if depth == 0:
                pixels[x, y] = (255, 120, 210, 255) if facing else (150, 70, 190, 255)
            elif facing and depth < height * 0.7:
                band = (x + depth * 2) % 7 == 0
                pixels[x, y] = (84, 28, 104, 255) if not band else (110, 40, 124, 255)
            else:
                pixels[x, y] = (26, 12, 52, 255) if (x * 3 + depth) % 11 else (36, 16, 66, 255)
    for y in range(HORIZON + 2, HORIZON + 70):
        depth = y - HORIZON
        half = int(SUN_RADIUS * (1.0 - depth / 90.0))
        if depth % 4 == 3:
            continue
        for x in range(WIDTH // 2 - half, WIDTH // 2 + half + 1):
            wobble = math.sin(depth * 0.9 + x * 0.21) > -0.2
            if wobble:
                red, green, blue, _ = pixels[x, y]
                weight = 0.34 * (1.0 - depth / 70.0)
                pixels[x, y] = (int(red + (255 - red) * weight), int(green + (120 - green) * weight),
                                int(blue + (160 - blue) * weight), 255)
    line = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0))
    ImageDraw.Draw(line).line([(0, HORIZON), (WIDTH, HORIZON)], fill=(255, 120, 200, 220), width=2)
    image = Image.alpha_composite(image, line.filter(ImageFilter.GaussianBlur(2)))
    return Image.alpha_composite(image, line)


def grid_lean(i, height):
    """Strength of the line {i} of the grid going to the horizon, from 0 to 1: whole while it leans less than three
    pixels sideways per row, none from six, so the lines nearly level at the borders near the horizon fade out."""
    lean = abs(i) * 64 / height
    return max(0.0, min(1.0, (6.0 - lean) / 3.0))


def grid_rays(height):
    """Lines of the grid going to the horizon, drawn four times larger then reduced, so the slanted ones are smooth
    instead of stairs of pixels; the more a line leans toward the sides, the fainter it is, so the lines nearly level
    near the horizon at the borders fade out and the lines across stay whole and clear there."""
    over = 4
    rays = Image.new("RGBA", (WIDTH * over, height * over), (0, 0, 0, 0))
    draw = ImageDraw.Draw(rays)
    for i in range(-24, 25):
        alpha = int(150 * grid_lean(i, height))
        if alpha > 0:
            draw.line([((WIDTH / 2 + i * 6) * over, 0), ((WIDTH / 2 + i * 70) * over, height * over)],
                      fill=(255, 60, 170, alpha), width=over)
    return rays.resize((WIDTH, height), Image.BOX)


def grid():
    """Perspective grid below the horizon, one frame per eighth of a line spacing, so it scrolls toward the player:
    its lines are faint in the haze of the horizon and bright near the player, with a spot of light where they cross,
    and the ground takes the glow of the horizon."""
    height = HEIGHT - HORIZON
    sheet = Image.new("RGBA", (WIDTH, height * GRID_FRAMES), (0, 0, 0, 0))
    fade = Image.new("L", (WIDTH, height))
    fade_pixels = fade.load()
    for y in range(height):
        for x in range(WIDTH):
            fade_pixels[x, y] = int(255 * min(1.0, 0.42 + 0.58 * (y / height) ** 0.7))
    floor = Image.new("RGBA", (WIDTH, height), (0, 0, 0, 0))
    floor_pixels = floor.load()
    for y in range(26):
        for x in range(WIDTH):
            floor_pixels[x, y] = (255, 70, 180, int(64 * (1.0 - y / 26.0) ** 1.5))
    rays = grid_rays(height)
    for frame in range(GRID_FRAMES):
        lines = Image.new("RGBA", (WIDTH, height), (0, 0, 0, 0))
        lines.alpha_composite(rays)
        draw = ImageDraw.Draw(lines)
        # horizontal lines on an exponential scale, shifted by a fraction of a step per frame
        phase = frame / GRID_FRAMES
        k = -1.0
        depths = []
        while True:
            depth = 1.45 ** (k + phase)
            if depth >= height + 3:
                break
            if depth >= -3.0:
                # a little beyond the visible edges, so the lines at the borders are drawn whole
                draw.line([(-3, depth), (WIDTH + 3, depth)], fill=(255, 60, 170, 160))
                depths.append(depth)
            k += 1.0
        for depth in depths:
            if depth < 6 or depth >= height:
                continue
            for i in range(-24, 25):
                x = WIDTH / 2 + i * 6 + i * 64 * depth / height
                strength = grid_lean(i, height)
                if 0 <= x < WIDTH and strength > 0.0:
                    draw.point((x, depth), fill=(255, 190, 235, int(230 * strength)))
        lines = Image.alpha_composite(lines.filter(ImageFilter.GaussianBlur(1.2)), lines)
        lines.putalpha(ImageChops.multiply(lines.getchannel("A"), fade))
        sheet.paste(Image.alpha_composite(floor, lines), (0, frame * height))
    return sheet


def court():
    """Court of the horizontal view: a dark translucent floor, lighter toward its middle and dotted, a glowing
    border with a second dim line inside it and bright corners, the dashed center line and the center circle; the
    lines throw their light on the floor."""
    def lines(draw):
        draw.rectangle([3, 3, COURT_LENGTH - 4, COURT_WIDTH - 4], outline=(200, 190, 255, 255), width=2)
        for y in range(10, COURT_WIDTH - 10, 16):
            draw.rectangle([COURT_LENGTH // 2 - 1, y, COURT_LENGTH // 2, y + 7], fill=(200, 190, 255, 255))
        draw.ellipse([COURT_LENGTH // 2 - 28, COURT_WIDTH // 2 - 28, COURT_LENGTH // 2 + 28, COURT_WIDTH // 2 + 28],
                     outline=(200, 190, 255, 160), width=1)
    floor = Image.new("RGBA", (COURT_LENGTH, COURT_WIDTH), (6, 4, 20, 190))
    pixels = floor.load()
    for y in range(COURT_WIDTH):
        for x in range(COURT_LENGTH):
            reach = math.hypot((x - COURT_LENGTH / 2) / (COURT_LENGTH / 2), (y - COURT_WIDTH / 2) / (COURT_WIDTH / 2))
            lift = max(0.0, 1.0 - reach) ** 1.3
            dot = x % 16 == 8 and y % 16 == 8
            pixels[x, y] = (int(6 + 22 * lift + (26 if dot else 0)), int(4 + 8 * lift + (16 if dot else 0)),
                            int(20 + 44 * lift + (44 if dot else 0)), int(190 + 22 * (1.0 - lift)))
    wide = glow((COURT_LENGTH, COURT_WIDTH), lines, 7, 0.9)
    wide.putalpha(wide.getchannel("A").point(lambda a: int(a * 0.5)))
    floor = Image.alpha_composite(floor, wide)
    draw = ImageDraw.Draw(floor)
    draw.rectangle([8, 8, COURT_LENGTH - 9, COURT_WIDTH - 9], outline=(120, 100, 200, 70))
    picture = Image.alpha_composite(floor, glow((COURT_LENGTH, COURT_WIDTH), lines, 3, 1.6))
    draw = ImageDraw.Draw(picture)
    for x, y, dx, dy in ((3, 3, 1, 1), (COURT_LENGTH - 4, 3, -1, 1), (3, COURT_WIDTH - 4, 1, -1),
                         (COURT_LENGTH - 4, COURT_WIDTH - 4, -1, -1)):
        draw.line([(x, y), (x + dx * 10, y)], fill=(255, 255, 255, 255))
        draw.line([(x, y), (x, y + dy * 10)], fill=(255, 255, 255, 255))
    draw.ellipse([COURT_LENGTH // 2 - 2, COURT_WIDTH // 2 - 2, COURT_LENGTH // 2 + 1, COURT_WIDTH // 2 + 1],
                 fill=(230, 224, 255, 255))
    return picture


GLOW_FRAMES = 6


def pulse(size, draw_core, blur, shade=None):
    """Frames of a core whose neon glow breathes gently, for a ping-pong animation; shade repaints the core over
    its glow, to give it a volume."""
    width, height = size
    sheet = Image.new("RGBA", (width * GLOW_FRAMES, height), (0, 0, 0, 0))
    for frame in range(GLOW_FRAMES):
        strength = 1.3 + 0.9 * frame / (GLOW_FRAMES - 1)
        picture = glow(size, draw_core, blur, strength)
        if shade is not None:
            shade(picture)
        sheet.paste(picture, (frame * width, 0))
    return sheet


def paddle():
    """Paddle of the horizontal view: a rounded bar with a breathing glow, tinted by the game, white along its lit
    left side and graying to the right and at its foot, with three grooves across its middle."""
    def volume(picture):
        pixels = picture.load()
        for y in range(6, 50):
            for x in range(6, 12):
                if pixels[x, y][3] < 255:
                    continue
                level = (236, 255, 255, 244, 222, 196)[x - 6]
                if y < 8:
                    level = min(255, level + 12)
                elif y > 47:
                    level -= 30
                if y in (24, 28, 32) and 7 <= x <= 10:
                    level -= 44
                elif y in (25, 29, 33) and 7 <= x <= 10:
                    level = min(255, level + 10)
                pixels[x, y] = (level, level, level, 255)
    return pulse((18, 56), lambda d: d.rounded_rectangle([6, 6, 11, 49], radius=2, fill=(255, 255, 255, 255)), 2.5,
                 volume)


def ball():
    """Ball: a warm white ball lit from the upper left, amber in its shade, with a breathing yellow glow."""
    def core(draw):
        draw.ellipse([4, 4, 11, 11], fill=(255, 240, 150, 255))
        draw.ellipse([5, 5, 10, 10], fill=(255, 255, 235, 255))

    def volume(picture):
        draw = ImageDraw.Draw(picture)
        draw.ellipse([4, 4, 11, 11], fill=(250, 196, 96, 255))
        draw.ellipse([4, 4, 10, 10], fill=(255, 240, 150, 255))
        draw.ellipse([5, 5, 9, 9], fill=(255, 255, 235, 255))
        draw.point([(6, 6), (7, 6), (6, 7)], fill=(255, 255, 255, 255))
        draw.point([(10, 10), (9, 11), (11, 9)], fill=(236, 150, 70, 255))
    return pulse((16, 16), core, 2.0, volume)


def write_wav(name, samples, rate=44100):
    """Writes mono 16-bit PCM."""
    with wave.open(os.path.join(SOUNDS, name), "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(rate)
        out.writeframes(b"".join(struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32000)) for s in samples))


def tone(start, end, seconds, square, decay, rate=44100):
    """A pitch sweep from start to end Hz, square or sine, with an exponential decay and a 2 ms attack."""
    phase, samples = 0.0, []
    count = int(seconds * rate)
    for i in range(count):
        t = i / count
        frequency = start + (end - start) * t
        phase += 2 * math.pi * frequency / rate
        value = (1.0 if math.sin(phase) >= 0 else -1.0) * 0.6 if square else math.sin(phase)
        attack = min(1.0, i / (0.002 * rate))
        samples.append(value * attack * math.exp(-decay * t) * 0.8)
    return samples


MUSIC_RATE = 22050
BPM = 118
BARS = 16


def music():
    """A 16-bar synthwave loop: four-on-the-floor kick, claps, hats, a pulsing bass and an echoing arpeggio over
    Am - F - C - G, seamless when looped; written as WAV, then encoded to MP3 with ffmpeg (ADR-0621)."""
    import numpy as np
    rate = MUSIC_RATE
    beat = 60.0 / BPM
    sixteenth = beat / 4
    total = int(round(BARS * 4 * beat * rate))
    out = np.zeros(total)
    rng = np.random.default_rng(7)

    def add(start, signal):
        index = (int(round(start * rate)) + np.arange(len(signal))) % total
        np.add.at(out, index, signal)

    def env(seconds, decay):
        t = np.arange(int(seconds * rate)) / rate
        return t, np.exp(-decay * t)

    chords = [(220.0, (0, 3, 7)), (174.61, (0, 4, 7)), (261.63, (0, 4, 7)), (196.0, (0, 4, 7))]
    for bar in range(BARS):
        root, intervals = chords[bar % 4]
        base = bar * 4 * beat
        for b in range(4):
            t, e = env(0.22, 18)
            add(base + b * beat, 0.9 * np.sin(2 * np.pi * (45 + 110 * np.exp(-30 * t)) * t) * e)
            t, e = env(0.03, 120)
            for h in (0.5,):
                add(base + (b + h) * beat, 0.12 * rng.uniform(-1, 1, len(t)) * e)
            if b in (1, 3) and bar >= 2:
                t, e = env(0.18, 25)
                add(base + b * beat, 0.35 * rng.uniform(-1, 1, len(t)) * e)
        for step in range(16):
            t, e = env(sixteenth * 0.9, 9)
            f = root / 2
            saw = 2 * ((f * t) % 1.0) - 1
            add(base + step * sixteenth, 0.28 * saw * e * (0.6 if step % 4 else 1.0))
            if bar >= 4:
                note = root * 2 * 2 ** (intervals[step % 3] / 12.0) * (2 if step % 6 == 5 else 1)
                t, e = env(sixteenth * 0.8, 14)
                square = np.sign(np.sin(2 * np.pi * note * t))
                for echo, gain in ((0.0, 0.11), (3 * sixteenth, 0.05), (6 * sixteenth, 0.025)):
                    add(base + step * sixteenth + echo, gain * square * e)
        t = np.arange(int(4 * beat * rate)) / rate
        pad = sum(np.sin(2 * np.pi * root * 2 ** (i / 12.0) * t * d) for i in intervals for d in (0.997, 1.003))
        add(base, 0.025 * pad * np.minimum(1, t * 4) * np.minimum(1, (4 * beat - t) * 4))
    smooth = np.copy(out)
    for i in range(1, total):
        smooth[i] = smooth[i - 1] + 0.55 * (out[i] - smooth[i - 1])
    smooth *= 0.8 / np.max(np.abs(smooth))
    path = os.path.join(SOUNDS, "music.wav")
    write_wav("music.wav", smooth.tolist(), rate)
    import subprocess
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", path, "-c:a", "libmp3lame", "-b:a", "56k",
                    "-map_metadata", "-1",
                    os.path.join(SOUNDS, "music.mp3")], check=True)
    os.remove(path)


def main():
    os.makedirs(IMAGES, exist_ok=True)
    os.makedirs(SOUNDS, exist_ok=True)
    font().save(os.path.join(IMAGES, "font.png"))
    background().convert("RGB").save(os.path.join(IMAGES, "background.png"))
    court().save(os.path.join(IMAGES, "court.png"))
    paddle().save(os.path.join(IMAGES, "paddle.png"))
    Image.new("RGBA", (4, 4), (255, 255, 255, 255)).save(os.path.join(IMAGES, "white.png"))
    ball().save(os.path.join(IMAGES, "ball.png"))
    write_wav("hit.wav", tone(880, 1320, 0.07, True, 5.0))
    write_wav("wall.wav", tone(520, 480, 0.05, True, 6.0))
    write_wav("goal.wav", tone(660, 160, 0.45, False, 2.5) )
    write_wav("menu.wav", tone(1200, 1200, 0.03, False, 4.0))
    grid().save(os.path.join(IMAGES, "grid.png"))
    music()
    return 0


if __name__ == "__main__":
    sys.exit(main())
