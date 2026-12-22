#!/usr/bin/env python3
"""Generates the images of the Copper Coast showcase game (and runs the script of its sounds), deterministically.

Usage (from the repository root, Python 3 with Pillow; coast_audio.py needs numpy, and ffmpeg with libvorbis):
    python3 -I lionengine-showcase/src/assets/generate-coast-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/coast/: images/*.png, sheets/*.json,
fonts/proportional.* and the provenance records of these three folders; then, when coast_audio.py of the same folder
is there, calls its main(), which writes the sounds and the music. Everything is drawn here, without third-party
material and without generative image model, so the images share the license of the repository. Every random choice
comes from a fixed seed and nothing reads the clock: two runs give the same files.

The game is a road racer drawn line by line. The road is a top-down strip of 256 by 144 texels, 8 texels a meter
across and half a meter a row, in three blocks of 48 rows (seaside, canyon, harbor): a period of 32 rows, the
checker of the start and goal lines, and the rows shown far away. The skies have their horizon on the row 174; the far
sceneries and the clouds repeat side by side; the clouds are drawn in perspective for a PerspectiveLayer in the
CEILING orientation, whose first row is the far edge. The roadster (144 by 96 cells, 62.5 pixels a meter) and the
traffic (128 by 128 cells, 48 pixels a meter) are seen from behind, the roadside objects are drawn at 32 pixels a
meter; each stands on the middle of the bottom edge of its cell or image.

The sprites are drawn part by part and lit from the top left by shading.py of the same folder, in whole light levels,
with a dark outline and no blended edge (the alpha is 0 or 255, but for the soft shadows, the glow, the beam and the
glow of the night skyline). The 5 by 7 glyphs of the font sheet come from the Neon Rally script of the same folder;
the proportional font is written by the font script of the examples. No picture holds letters or words.
"""
import importlib.util
import json
import math
import os
import random
import sys

from PIL import Image, ImageChops, ImageDraw, ImageOps

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "coast")
IMAGES = os.path.join(ROOT, "images")
SHEETS = os.path.join(ROOT, "sheets")
FONTS = os.path.join(ROOT, "fonts")
FONT_SCRIPT = os.path.join(HERE, "..", "..", "..", "lionengine-examples", "src", "assets", "generate-font-assets.py")
AUDIO_SCRIPT = "coast_audio.py"
DATE = "2026-12-21"

WIDTH, HEIGHT = 640, 360
HORIZON = 174
CLEAR = (0, 0, 0, 0)
WHITE = (255, 255, 255, 255)
OUTLINE = (34, 22, 40, 255)
NIGHT_OUTLINE = (8, 10, 28, 255)

# The roadster and the things of the seaside.
COPPER = (204, 112, 58, 255)
COPPER_DEEP = (150, 70, 40, 255)
CREAM = (246, 232, 198, 255)
CHROME = (206, 214, 226, 255)
STEEL = (128, 138, 156, 255)
TYRE = (44, 42, 54, 255)
RUBBER = (26, 24, 34, 255)
GLASS = (64, 110, 150, 255)
GLASS_LIGHT = (150, 208, 232, 255)
GLASS_DARK = (34, 58, 92, 255)
RED = (222, 48, 44, 255)
RED_DARK = (150, 26, 38, 255)
AMBER = (255, 168, 40, 255)
YELLOW = (250, 206, 54, 255)
TEAL = (34, 164, 162, 255)
PINK = (255, 128, 176, 255)
LEAF = (56, 150, 76, 255)
LEAF_DARK = (30, 104, 70, 255)
LEAF_LIGHT = (128, 204, 84, 255)
TRUNK = (158, 116, 76, 255)
TRUNK_DARK = (110, 76, 56, 255)
WOOD = (190, 140, 84, 255)

# The stone and the wood of the canyon, under the light of the sunset.
SANDSTONE = (214, 112, 66, 255)
SANDSTONE_PALE = (240, 168, 108, 255)
SANDSTONE_DEEP = (168, 70, 52, 255)
SANDSTONE_DARK = (122, 48, 50, 255)
CACTUS = (72, 150, 92, 255)
CACTUS_DARK = (42, 104, 76, 255)
BARK = (134, 100, 90, 255)
BARK_DARK = (92, 64, 66, 255)

# The harbor at night.
IRON = (44, 56, 92, 255)
IRON_DARK = (28, 36, 68, 255)
WALL = (58, 56, 104, 255)
WALL_DARK = (42, 40, 82, 255)
ROOF = (104, 52, 84, 255)
LAMP = (255, 232, 150, 255)
LAMP_WARM = (255, 196, 96, 255)
WINDOW = (255, 214, 118, 255)
WINDOW_PALE = (255, 240, 184, 255)
WINDOW_DARK = (26, 30, 66, 255)
NEON = (110, 236, 255, 255)
NEON_PINK = (255, 110, 196, 255)
WARNING = (255, 72, 64, 255)


def load(name, folder=HERE):
    """Loads another generator script as a module."""
    spec = importlib.util.spec_from_file_location(os.path.basename(name)[:-3].replace("-", "_"),
                                                  os.path.join(folder, name))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


RALLY = load("generate-assets.py")
SHADING = load("shading.py")
Lit = SHADING.Lit

# The lights of the three stretches, all from the upper left: the afternoon sun, the copper sun of the dusk (violet
# shadows) and the moon over the harbor (a cold, weak light).
DAY = SHADING.Light(glow=(255, 248, 214), dusk=(0.72, 0.67, 0.84))
SUNSET = SHADING.Light(glow=(255, 210, 140), dusk=(0.70, 0.54, 0.70))
NIGHT = SHADING.Light(glow=(150, 186, 250), dusk=(0.62, 0.64, 0.86), gains=(0.20, 0.38, 0.60))


# --- Helpers ----------------------------------------------------------------------------------------------------------

def blend(first, second, weight):
    """A color between two colors: the first at 0, the second at 1."""
    return tuple(int(round(a + (b - a) * weight)) for a, b in zip(first[:3], second[:3]))


def solid(color):
    """An opaque color from three channels."""
    return tuple(color[:3]) + (255,)


def clamp(value, low=0.0, high=1.0):
    """A value kept inside a range."""
    return max(low, min(high, value))


def at(stops, position):
    """The color of a gradient at a position: stops are (position, color), in order."""
    if position <= stops[0][0]:
        return stops[0][1]
    for (start, first), (end, second) in zip(stops, stops[1:]):
        if position <= end:
            return blend(first, second, (position - start) / float(end - start))
    return stops[-1][1]


def banded(rows, stops, top=6, bottom=2):
    """The colors of the rows of a vertical gradient cut into bands, as a palette gradient of a 16-bit machine: the
    bands are `top` rows high at the first row and `bottom` at the last, each of the color of its middle row."""
    colors = []
    row = 0
    while row < rows:
        size = max(1, int(round(top + (bottom - top) * row / float(rows))))
        colors.extend([at(stops, min(rows - 1, row + size // 2))] * min(size, rows - row))
        row += size
    return colors


def oval(x, y, rx, ry, count=28, start=0.0, end=360.0):
    """The points of an ellipse, or of an arc of it (degrees, clockwise on screen from the right)."""
    points = []
    for index in range(count + 1):
        angle = math.radians(start + (end - start) * index / count)
        points.append((x + rx * math.cos(angle), y + ry * math.sin(angle)))
    return points


def bezier(points, steps=24):
    """The points of a Bezier curve of any degree."""
    result = []
    for step in range(steps + 1):
        t = step / float(steps)
        work = list(points)
        while len(work) > 1:
            work = [(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t) for a, b in zip(work, work[1:])]
        result.append(work[0])
    return result


def limb(draw, points, start, end, fill):
    """A limb along a line of points, its width going from `start` to `end`: round joints and straight sides."""
    count = len(points) - 1
    for index, (x, y) in enumerate(points):
        radius = (start + (end - start) * index / float(max(1, count))) / 2.0
        draw.ellipse([x - radius, y - radius, x + radius, y + radius], fill=fill)
        if index < count:
            nx, ny = points[index + 1]
            length = math.hypot(nx - x, ny - y) or 1.0
            ox, oy = -(ny - y) / length * radius, (nx - x) / length * radius
            draw.polygon([(x + ox, y + oy), (nx + ox, ny + oy), (nx - ox, ny - oy), (x - ox, y - oy)], fill=fill)


def soft_shadow(width, height, box, alpha=90, color=(12, 8, 24)):
    """The soft shadow of a thing on the ground: an ellipse of the given box, the alpha falling to 0 at its edge."""
    image = Image.new("RGBA", (width, height), CLEAR)
    pixels = image.load()
    left, top, right, bottom = box
    cx, cy = (left + right) / 2.0, (top + bottom) / 2.0
    rx, ry = (right - left) / 2.0 + 0.5, (bottom - top) / 2.0 + 0.5
    for y in range(max(0, int(top)), min(height, int(bottom) + 1)):
        for x in range(max(0, int(left)), min(width, int(right) + 1)):
            reach = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2
            if reach < 1.0:
                pixels[x, y] = tuple(color) + (int(alpha * min(1.0, (1.0 - reach) / 0.5)),)
    return image


def grounded(cell, box, alpha=80, outline=OUTLINE, shift=0):
    """Ends a lit sprite: its outline, then the picture over its soft shadow on the ground; shift: the pixels the
    picture moves to the left, to stand on the middle of its image."""
    cell.outline(outline)
    image = soft_shadow(cell.width, cell.height, box, alpha)
    image.alpha_composite(cell.image().crop((shift, 0, cell.width, cell.height)))
    return image


def sheet(columns, rows, width, height):
    """A transparent sheet."""
    return Image.new("RGBA", (columns * width, rows * height), CLEAR)


def paste(target, index, image, columns):
    """Pastes an image into a cell of a sheet."""
    target.alpha_composite(image, ((index % columns) * image.width, (index // columns) * image.height))


# --- The road ---------------------------------------------------------------------------------------------------------

ROAD_WIDTH = 256
BLOCK = 48
PERIOD = 32
DASH_ROWS = 12
ASPHALT_HALF = 5.4
KERB_HALF = 6.4

SEASIDE_ROAD = {
    "asphalt": ((158, 150, 142), (142, 135, 130)), "edge": (244, 240, 230), "dash": (250, 247, 238),
    "kerb": ((222, 56, 46), (244, 240, 232)), "left": (40, 186, 184), "right": (134, 182, 96)}
CANYON_ROAD = {
    "asphalt": ((100, 84, 84), (86, 71, 74)), "edge": (238, 222, 190), "dash": (246, 232, 198),
    "kerb": ((176, 46, 42), (238, 220, 176)), "left": (208, 108, 60), "right": (208, 108, 60)}
HARBOR_ROAD = {
    "asphalt": ((46, 50, 78), (37, 41, 66)), "edge": (176, 184, 204), "dash": (248, 240, 180),
    "kerb": ((40, 58, 128), (230, 216, 140)), "left": (14, 26, 64), "right": (64, 62, 88)}


def seaside_verge(side, reach, row, light, noise, grain):
    """The seaside: on the left the sand, the wet sand, the foam and the sea with its waves; on the right the sand
    with more and more dune grass. reach: meters from the axis."""
    sand = (240, 222, 172) if light else (226, 205, 152)
    if side > 0:
        clump = 0.5 + 0.5 * math.sin(6.0 * math.pi * row / PERIOD + reach * 4.4) * math.sin(
            4.0 * math.pi * row / PERIOD - reach * 1.7 + 1.0)
        grass = clamp((reach - 7.0) / 8.0) ** 1.4 * (0.3 + 1.5 * clump)
        if reach > 15.3 or noise < grass:
            return (112, 160, 86) if reach < 15.3 and grain < 0.22 else SEASIDE_ROAD["right"]
        return (214, 190, 138) if grain < 0.05 else sand
    wave = math.sin(2.0 * math.pi * row / PERIOD)
    shore = 10.0 + 0.3 * wave
    foam = 11.0 + 0.45 * math.sin(2.0 * math.pi * (row + 5) / PERIOD)
    if reach < shore:
        if grain < 0.04:
            return (212, 188, 136)
        return (252, 244, 220) if grain > 0.985 else sand
    if reach < foam:
        return (204, 180, 126) if light else (192, 168, 118)
    if reach < foam + 0.26:
        return (240, 252, 246)
    if reach < foam + 1.1:
        return (112, 220, 206)
    for wave_row, start, end in ((3, 12.9, 14.3), (4, 13.3, 13.9), (11, 13.9, 15.4), (19, 12.7, 13.9), (20, 13.0, 13.5),
                                 (26, 14.2, 15.5)):
        if row == wave_row and start <= reach < end:
            return (150, 232, 220)
    return SEASIDE_ROAD["left"]


def canyon_verge(side, reach, row, light, noise, grain):
    """The canyon: orange dirt in clear bands, with cracks and pebbles, fading to its flat color far from the road."""
    if noise < (reach - 12.6) / 3.0:
        return CANYON_ROAD["left"]
    if grain < 0.05:
        return (150, 64, 46)
    if grain > 0.972:
        return (240, 156, 100)
    return (222, 122, 66) if light else (192, 94, 54)


def harbor_verge(side, reach, row, light, noise, grain):
    """The harbor: on the left a concrete quay with its joints and its pale edge, then the night water with a few
    ripples; on the right a sidewalk of dark pavers, fading to its flat color far from the road."""
    if side > 0:
        if noise < (reach - 12.6) / 3.0:
            return HARBOR_ROAD["right"]
        column = int(reach * 8.0)
        if row % 4 == 0 or (column + (4 if (row // 4) % 2 else 0)) % 8 == 0:
            return (44, 42, 66)
        return (76, 74, 102) if light else (60, 58, 84)
    if reach < 9.74:
        if row % 16 == 0 or 8.0 <= reach < 8.13:
            return (70, 76, 102)
        if grain < 0.04:
            return (84, 90, 116)
        return (108, 114, 138) if light else (94, 100, 124)
    if reach < 10.0:
        return (150, 156, 172) if light else (136, 142, 160)
    if reach < 10.26:
        return (8, 14, 40)
    for ripple_row, start, end, color in ((2, 10.8, 12.4, (40, 70, 128)), (9, 12.6, 14.6, (32, 56, 110)),
                                          (10, 11.0, 11.6, (120, 104, 96)), (17, 10.6, 11.8, (40, 70, 128)),
                                          (23, 13.2, 15.3, (32, 56, 110)), (24, 11.2, 12.2, (120, 104, 96)),
                                          (29, 11.8, 13.4, (40, 70, 128))):
        if row == ripple_row and start <= reach < end:
            return color
    return HARBOR_ROAD["left"]


def road_block(colors, verge, seed):
    """The 48 rows of a stretch: the period of 32 rows (a light half, then a dark half; the dashes on its first 12
    rows), the 8 rows of the checker painted across the road, and the 8 far rows, the average of the period."""
    rng = random.Random(seed)
    noise = [[(rng.random(), rng.random()) for _ in range(ROAD_WIDTH)] for _ in range(PERIOD)]
    rows = []
    for row in range(PERIOD + 8):
        checker = row >= PERIOD
        period_row = row - PERIOD if checker else row
        light = period_row < PERIOD // 2
        line = []
        for column in range(ROAD_WIDTH):
            x = (column - 127.5) / 8.0
            reach = abs(x)
            fade, grain = noise[period_row][column]
            if column in (0, ROAD_WIDTH - 1):
                color = colors["left" if x < 0 else "right"]
            elif reach > KERB_HALF:
                color = verge(-1 if x < 0 else 1, reach, period_row, light, fade, grain)
            elif reach > ASPHALT_HALF:
                color = colors["kerb"][0 if light else 1]
                if abs(reach - KERB_HALF) < 0.13:
                    color = blend(color, (0, 0, 0), 0.22)
            elif checker:
                square = (column - 128) // 8 + (row - PERIOD) // 2
                color = (240, 240, 236) if square % 2 == 0 else (24, 24, 34)
            elif abs(reach - 5.15) < 0.126:
                color = colors["edge"]
            elif abs(reach - 1.8) < 0.126 and period_row < DASH_ROWS:
                color = colors["dash"]
            else:
                color = colors["asphalt"][0 if light else 1]
                if abs(reach - 1.8) > 0.2 and abs(reach - 5.15) > 0.2:
                    if grain < 0.024:
                        color = blend(color, (0, 0, 0), 0.10)
                    elif grain > 0.984:
                        color = blend(color, (255, 255, 255), 0.09)
            line.append(color)
        rows.append(line)
    far = [tuple(int(round(sum(rows[row][column][channel] for row in range(PERIOD)) / float(PERIOD)))
                 for channel in range(3)) for column in range(ROAD_WIDTH)]
    return rows + [far] * (BLOCK - PERIOD - 8)


def road():
    """The road texture, 256 by 144: the blocks of the seaside, the canyon and the harbor."""
    image = Image.new("RGB", (ROAD_WIDTH, 3 * BLOCK))
    pixels = image.load()
    blocks = (road_block(SEASIDE_ROAD, seaside_verge, 301), road_block(CANYON_ROAD, canyon_verge, 302),
              road_block(HARBOR_ROAD, harbor_verge, 303))
    for block, rows in enumerate(blocks):
        for row, line in enumerate(rows):
            for column, color in enumerate(line):
                pixels[column, block * BLOCK + row] = color
    return image


# --- The skies --------------------------------------------------------------------------------------------------------

def sky(stops, haze):
    """A sky, 640 by 240: a banded gradient down to the horizon row, then the haze of the far ground."""
    image = Image.new("RGB", (WIDTH, 240))
    draw = ImageDraw.Draw(image)
    colors = banded(HORIZON + 1, stops) + banded(240 - HORIZON - 1, haze, 3, 5)
    for row, color in enumerate(colors):
        draw.line([(0, row), (WIDTH - 1, row)], fill=color)
    return image


def halo(image, cx, cy, radius, color, strength, steps, inner=0.0):
    """The light a sun or a moon throws on the sky around it: rings of its color, stronger toward it, above the
    horizon only."""
    pixels = image.load()
    for y in range(max(0, int(cy - radius)), min(HORIZON + 1, int(cy + radius) + 1)):
        for x in range(max(0, int(cx - radius)), min(image.width, int(cx + radius) + 1)):
            distance = math.hypot(x - cx, y - cy)
            if inner <= distance < radius:
                level = math.ceil((1.0 - (distance - inner) / (radius - inner)) * steps) / float(steps)
                pixels[x, y] = blend(pixels[x, y], color, strength * level * level)


def sky_seaside():
    """The afternoon sky of the seaside: azure down to a pale turquoise, a white sun high on the right in its
    glare."""
    image = sky([(0, (20, 98, 208)), (56, (40, 140, 232)), (112, (104, 196, 244)), (150, (170, 230, 242)),
                 (HORIZON, (222, 248, 236))],
                [(0, (196, 240, 232)), (20, (140, 222, 214)), (64, (70, 198, 192))])
    halo(image, 470, 46, 78, (255, 252, 226), 0.62, 7, 9.0)
    draw = ImageDraw.Draw(image)
    draw.ellipse([457, 33, 483, 59], fill=(255, 246, 190))
    draw.ellipse([459, 35, 481, 57], fill=(255, 253, 232))
    draw.ellipse([462, 37, 474, 49], fill=(255, 255, 250))
    return image


def sky_canyon():
    """The sunset sky of the canyon: violet through magenta and orange to yellow, and a large copper sun half sunk
    behind the horizon, its lower part cut by four gaps of sky."""
    image = sky([(0, (44, 22, 100)), (44, (96, 34, 132)), (88, (178, 48, 124)), (122, (236, 92, 78)),
                 (150, (255, 156, 64)), (HORIZON, (255, 224, 122))],
                [(0, (250, 176, 104)), (16, (232, 140, 84)), (64, (210, 110, 62))])
    cx, cy, radius = 320, 160, 46
    halo(image, cx, cy, 104, (255, 226, 140), 0.42, 6, radius - 2.0)
    pixels = image.load()
    disc = banded(2 * radius + 1, [(0, (255, 244, 170)), (36, (255, 206, 96)), (70, (250, 140, 60)),
                                   (92, (226, 92, 52))], 4, 3)
    gaps = set()
    for start, size in ((148, 1), (154, 2), (161, 2), (168, 3)):
        gaps.update(range(start, start + size))
    for y in range(cy - radius, HORIZON + 1):
        if y in gaps:
            continue
        reach = math.sqrt(max(0.0, (radius + 0.4) ** 2 - (y - cy) ** 2))
        for x in range(int(math.ceil(cx - reach)), int(cx + reach) + 1):
            pixels[x, y] = disc[y - (cy - radius)]
    return image


def sky_harbor():
    """The night sky of the harbor: near black to a deep violet blue, stars of several sizes, more of them toward
    the top, and a pale moon in a faint halo."""
    image = sky([(0, (5, 7, 26)), (64, (11, 15, 50)), (126, (27, 25, 84)), (HORIZON, (56, 42, 116))],
                [(0, (44, 36, 98)), (20, (28, 28, 76)), (64, (16, 24, 60))])
    pixels = image.load()
    rng = random.Random(77)
    mx, my, radius = 150, 52, 18
    for _ in range(230):
        x, y = rng.randrange(WIDTH), int((HORIZON - 6) * rng.random() ** 1.7)
        kind, tint = rng.random(), rng.choice(((255, 255, 255), (190, 214, 255), (255, 232, 200), (200, 190, 255)))
        if math.hypot(x - mx, y - my) < 30 or not 2 <= x < WIDTH - 2 or y < 2:
            continue
        if kind < 0.62:
            pixels[x, y] = blend(pixels[x, y], tint, rng.uniform(0.3, 0.55))
        elif kind < 0.9:
            pixels[x, y] = blend(pixels[x, y], tint, rng.uniform(0.75, 1.0))
        else:
            pixels[x, y] = (255, 255, 255)
            for step, weight in ((1, 0.55), (2, 0.2)) if kind > 0.97 else ((1, 0.4),):
                for dx, dy in ((-step, 0), (step, 0), (0, -step), (0, step)):
                    pixels[x + dx, y + dy] = blend(pixels[x + dx, y + dy], tint, weight)
    halo(image, mx, my, 50, (132, 150, 230), 0.34, 5, radius - 1.0)
    draw = ImageDraw.Draw(image)
    draw.ellipse([mx - radius, my - radius, mx + radius, my + radius], fill=(214, 218, 208))
    draw.ellipse([mx - radius, my - radius, mx + radius - 3, my + radius - 3], fill=(236, 238, 220))
    draw.ellipse([mx - radius + 2, my - radius + 2, mx + radius - 12, my + radius - 12], fill=(248, 249, 236))
    for left, top, right, bottom in ((143, 40, 152, 47), (153, 51, 163, 60), (139, 55, 146, 61), (156, 42, 160, 45),
                                     (146, 63, 151, 66)):
        draw.ellipse([left, top, right, bottom], fill=(204, 210, 206))
        draw.arc([left, top, right, bottom], 20, 150, fill=(224, 228, 214))
    return image


# --- The far scenery --------------------------------------------------------------------------------------------------

FAR_HEIGHT = 96


def ridge(pixels, base, height, color, lit=None, mist=None):
    """A ridge across a far scenery: height(x) rows above the base row, lighter on its slopes that face the light
    (rising to the right) and near the ground."""
    for x in range(WIDTH):
        top = int(round(height(x)))
        rising = height((x + 2) % WIDTH) > height((x - 2) % WIDTH) + 0.2
        for step in range(top):
            y = base - step
            if y < 0:
                break
            if lit is not None and rising and step >= top - 2:
                pixels[x, y] = solid(lit)
            elif mist is not None and step < 2:
                pixels[x, y] = solid(mist)
            else:
                pixels[x, y] = solid(color)


def far_seaside():
    """The far scenery of the seaside, 640 by 96, repeating side by side: two hazy lines of blue hills over a strip of
    deep sea, three small islands, one with a tiny lighthouse, and three sails."""
    image = Image.new("RGBA", (WIDTH, FAR_HEIGHT), CLEAR)
    pixels = image.load()
    draw = ImageDraw.Draw(image)
    turn = 2.0 * math.pi / WIDTH
    ridge(pixels, 91, lambda x: 17 + 9 * math.sin(2 * turn * x + 1.0) + 5 * math.sin(5 * turn * x + 2.2)
          + 2.5 * math.sin(11 * turn * x + 0.7), (164, 208, 236), (188, 224, 244), (190, 228, 240))
    ridge(pixels, 91, lambda x: 5 + 7 * math.sin(3 * turn * x + 4.0) + 4 * math.sin(7 * turn * x + 1.1)
          + 1.5 * math.sin(13 * turn * x), (118, 180, 220), (150, 204, 232), (160, 212, 232))
    draw.rectangle([0, 92, WIDTH - 1, 95], fill=(34, 150, 190, 255))
    draw.line([(0, 92), (WIDTH - 1, 92)], fill=(126, 214, 228, 255))
    draw.line([(0, 95), (WIDTH - 1, 95)], fill=(40, 170, 190, 255))
    for cx, half, height in ((112, 34, 10), (398, 52, 15), (566, 22, 7)):
        for x in range(cx - half, cx + half + 1):
            reach = (x - cx) / float(half)
            top = int(round(height * math.sqrt(max(0.0, 1.0 - reach * reach)) * (1.0 + 0.18 * math.sin(x * 0.7))))
            for step in range(top):
                lit = step >= top - 2 and reach < 0.35
                pixels[x, 93 - step] = (128, 190, 150, 255) if lit else ((84, 150, 146, 255) if step > 1
                                                                         else (58, 128, 150, 255))
        draw.line([(cx - half - 3, 94), (cx + half + 3, 94)], fill=(150, 226, 232, 255))
    # The lighthouse of the middle island: a white tower with a red band, a lamp under a red cap.
    draw.rectangle([408, 66, 411, 79], fill=(244, 246, 240, 255))
    draw.line([(411, 66), (411, 79)], fill=(190, 204, 216, 255))
    draw.rectangle([408, 71, 411, 73], fill=(222, 70, 60, 255))
    draw.rectangle([407, 63, 412, 65], fill=(255, 240, 160, 255))
    draw.polygon([(406, 62), (413, 62), (410, 59), (409, 59)], fill=(206, 60, 54, 255))
    for x, size, sail in ((58, 7, (255, 255, 255, 255)), (262, 5, (255, 250, 236, 255)), (486, 8, (255, 176, 96, 255))):
        draw.polygon([(x, 92 - size), (x, 92), (x - size * 0.6, 92)], fill=sail)
        draw.polygon([(x + 2, 92 - size + 2), (x + 2, 92), (x + 2 + size * 0.45, 92)], fill=(232, 240, 248, 255))
        draw.line([(x - size * 0.6, 93), (x + size * 0.5 + 1, 93)], fill=(44, 62, 110, 255))
    return image


def mesa(draw, x, base, width, height, color, light, dark):
    """A mesa or a butte in silhouette: a flat top over a cliff with ledges, and a slope of scree at its foot; its
    strata as thin lines, its top and left edge touched by the last light."""
    for shift in (-WIDTH, 0, WIDTH):
        cx = x + shift
        half = width / 2.0
        foot, knee = height * 0.42, height * 0.46
        draw.polygon([(cx - half - foot, base), (cx - half - 3, base - knee), (cx - half, base - knee - 2),
                      (cx - half + 1, base - height + 3), (cx - half + 3, base - height),
                      (cx + half - 3, base - height), (cx + half - 1, base - height + 3), (cx + half, base - knee - 2),
                      (cx + half + 3, base - knee), (cx + half + foot, base)], fill=color)
        for part in (0.62, 0.8):
            y = base - height * part
            draw.line([(cx - half + 2, y), (cx + half - 2, y)], fill=dark)
        draw.line([(cx - half + 3, base - height), (cx + half - 3, base - height)], fill=light)
        draw.line([(cx - half + 1, base - height + 3), (cx - half, base - knee - 2)], fill=light)
        draw.line([(cx - half - 3, base - knee), (cx - half - foot + 2, base - 2)], fill=light)


def far_canyon():
    """The far scenery of the canyon, 640 by 96, repeating side by side: two lines of mesas and buttes at dusk, the far
    one a light violet red, the near one a dark maroon."""
    image = Image.new("RGBA", (WIDTH, FAR_HEIGHT), CLEAR)
    pixels = image.load()
    draw = ImageDraw.Draw(image)
    turn = 2.0 * math.pi / WIDTH
    far, far_light, far_dark = (158, 72, 116, 255), (196, 96, 122, 255), (138, 58, 106, 255)
    near, near_light, near_dark = (86, 28, 54, 255), (150, 56, 62, 255), (66, 20, 46, 255)
    ridge(pixels, 95, lambda x: 9 + 3 * math.sin(3 * turn * x + 0.4) + 2 * math.sin(8 * turn * x + 2.0), far, far_light)
    for x, width, height in ((60, 100, 40), (226, 52, 50), (270, 12, 42), (452, 124, 34), (574, 38, 46), (612, 9, 36)):
        mesa(draw, x, 95, width, height, far, far_light, far_dark)
    ridge(pixels, 95, lambda x: 5 + 2.5 * math.sin(4 * turn * x + 3.0) + 1.5 * math.sin(9 * turn * x + 1.0),
          near, near_light)
    for x, width, height in ((8, 84, 22), (150, 32, 30), (184, 8, 24), (388, 96, 20), (506, 20, 28), (536, 56, 16)):
        mesa(draw, x, 95, width, height, near, near_light, near_dark)
    return image


def far_harbor():
    """The far scenery of the harbor, 640 by 96, repeating side by side: a night skyline of towers with lit windows in
    two depths, two cranes, a lighthouse with a bright lamp, and a soft glow along its foot."""
    image = Image.new("RGBA", (WIDTH, FAR_HEIGHT), CLEAR)
    pixels = image.load()
    for y in range(44, FAR_HEIGHT):
        level = (y - 44) / float(FAR_HEIGHT - 45)
        for x in range(WIDTH):
            pixels[x, y] = blend((150, 96, 210), (255, 150, 120), level * level) + (int(150 * level ** 1.6),)
    draw = ImageDraw.Draw(image)
    rng = random.Random(505)
    back, front = (30, 30, 78, 255), (13, 15, 42, 255)
    x = 0
    while x < WIDTH:
        width, height = rng.randint(14, 30), rng.randint(16, 44)
        right = min(WIDTH, x + width)
        draw.rectangle([x, 95 - height, right - 1, 95], fill=back)
        for wy in range(95 - height + 3, 92, 4):
            for wx in range(x + 2, right - 2, 3):
                if rng.random() < 0.22:
                    pixels[wx, wy] = (196, 150, 110, 255)
        x = right
    x = 0
    while x < WIDTH:
        width, height = rng.randint(16, 38), rng.choice((12, 18, 24, 30, 38, 46, 58))
        if 306 <= x + width // 2 <= 338:
            height = 14
        right = min(WIDTH, x + width)
        top = 95 - height
        draw.rectangle([x, top, right - 1, 95], fill=front)
        draw.line([(x, top), (x, 95)], fill=(30, 36, 80, 255))
        draw.line([(x, top), (right - 1, top)], fill=(30, 36, 80, 255))
        roof = rng.random()
        if roof < 0.3 and right - x > 20:
            draw.rectangle([x + 4, top - 5, right - 5, top], fill=front)
            draw.line([(x + 4, top - 5), (right - 5, top - 5)], fill=(30, 36, 80, 255))
        elif roof < 0.55:
            mast = x + (right - x) // 2
            draw.line([(mast, top - 9), (mast, top)], fill=front)
            pixels[mast, max(0, top - 10)] = WARNING
        elif roof < 0.7:
            draw.rectangle([x + 3, top - 4, x + 8, top], fill=front)
        tint = rng.random()
        for wy in range(top + 3, 92, 5):
            for wx in range(x + 3, right - 3, 4):
                if rng.random() < 0.42:
                    color = WINDOW if tint < 0.8 else (NEON if tint < 0.9 else NEON_PINK)
                    if rng.random() < 0.2:
                        color = WINDOW_PALE
                    draw.rectangle([wx, wy, wx + 1, wy + 1], fill=color)
        x = right + rng.choice((0, 0, 2, 6))
    for cx, reach in ((142, 1), (486, -1)):
        # A crane: a portal, a cabin, a boom with its lacing and its red light, a cable.
        draw.rectangle([cx - 7, 60, cx + 7, 66], fill=front)
        draw.line([(cx - 7, 95), (cx - 4, 66)], fill=front, width=2)
        draw.line([(cx + 7, 95), (cx + 4, 66)], fill=front, width=2)
        draw.line([(cx - 6, 82), (cx + 6, 82)], fill=front)
        draw.line([(cx - 6, 82), (cx + 5, 67)], fill=front)
        tip = (cx + reach * 44, 22)
        draw.line([(cx - reach * 4, 60), tip], fill=front, width=2)
        draw.line([(cx + reach * 5, 60), tip], fill=front)
        draw.line([(cx, 60), (cx, 44), tip], fill=front)
        draw.line([(cx, 44), (cx - reach * 14, 62)], fill=front)
        draw.rectangle([cx - reach * 16 - 2, 60, cx - reach * 16 + 4, 66], fill=front)
        draw.line([tip, (tip[0], 52)], fill=front)
        draw.rectangle([tip[0] - 1, 52, tip[0] + 1, 54], fill=front)
        pixels[cx, 43] = WARNING
        pixels[tip[0], tip[1] - 1] = WARNING
        pixels[cx - 4, 62] = WINDOW
    # The lighthouse: a striped tower, its lamp and the two beams of it.
    for step, alpha in ((0, 120), (1, 70), (2, 36)):
        draw.polygon([(322, 38), (322 - 46, 34 - step * 2 - 1), (322 - 46, 41 + step * 2)], fill=(255, 244, 190, alpha))
        draw.polygon([(322, 38), (322 + 46, 34 - step * 2 - 1), (322 + 46, 41 + step * 2)], fill=(255, 244, 190, alpha))
    draw.polygon([(316, 95), (318, 44), (326, 44), (328, 95)], fill=(40, 44, 92, 255))
    for top in (52, 68, 84):
        draw.polygon([(318 - (top - 44) // 26, top), (326 + (top - 44) // 26, top),
                      (326 + (top - 38) // 26, top + 6), (318 - (top - 38) // 26, top + 6)], fill=(20, 22, 58, 255))
    draw.line([(317, 95), (319, 44)], fill=(84, 92, 150, 255))
    draw.rectangle([317, 42, 327, 43], fill=front)
    draw.rectangle([319, 35, 325, 41], fill=(255, 248, 200, 255))
    draw.rectangle([321, 36, 323, 40], fill=(255, 255, 244, 255))
    draw.polygon([(318, 34), (326, 34), (322, 29)], fill=front)
    draw.line([(0, 95), (WIDTH - 1, 95)], fill=(10, 14, 40, 255))
    return image


# --- The clouds -------------------------------------------------------------------------------------------------------

CLOUD_WIDTH, CLOUD_ROWS = 256, 96
# The depth of the ceiling the clouds are drawn for: the scale of its near edge over the scale of its far edge (the
# game draws the far rows at 1 pixel a texel and the near rows at 3.5).
CLOUD_DEPTH = 3.5


def cloud_mask(x, y, width, height, rng, puffs):
    """The shape of a cloud as a mask that repeats side by side: a slab with puffs on it (a heap) or without (a
    streak), its foot flat."""
    mask = Image.new("L", (CLOUD_WIDTH, CLOUD_ROWS), 0)
    draw = ImageDraw.Draw(mask)
    foot = y + height * 0.5
    slabs = [(0.0, 0.0, 1.0)] if puffs else [(0.0, 0.0, 1.0), (rng.uniform(0.18, 0.3), -0.3, 0.62),
                                             (-rng.uniform(0.18, 0.3), 0.28, 0.56)]
    state = rng.getstate()
    for shift in (-CLOUD_WIDTH, 0, CLOUD_WIDTH):
        rng.setstate(state)
        cx = x + shift
        for offset, rise, part in slabs:
            sx, sy = cx + offset * width, foot + rise * height
            draw.ellipse([sx - width * part / 2.0, sy - height * 0.5, sx + width * part / 2.0, sy + height * 0.2],
                         fill=255)
        for index in range(puffs):
            spot = (index + 0.5) / puffs - 0.5
            px = cx + spot * width * 0.8 + rng.uniform(-0.05, 0.05) * width
            rx = width * rng.uniform(0.15, 0.24)
            ry = height * rng.uniform(0.5, 0.75) * (1.0 - 1.5 * spot * spot)
            draw.ellipse([px - rx, foot - height * 0.1 - 2 * ry, px + rx, foot], fill=255)
    if puffs:
        draw.rectangle([0, int(foot) + 1, CLOUD_WIDTH - 1, CLOUD_ROWS - 1], fill=0)
    return mask


def clouds(seed, count, puffs, sizes, tones, flat):
    """A layer of clouds seen from below, 256 by 96, repeating side by side, for a perspective plane used as a ceiling:
    every cloud is as wide in texels wherever it is, and its height falls with the square of its distance, so the far
    rows hold thin, tightly packed clouds. Drawn as seen on screen, the near edge on top, then turned upside down: the
    first row of the image is the far edge of the plane. tones: from the side of a cloud turned to the ground (or to
    the horizon, for a streak) to its top."""
    rng = random.Random(seed)
    image = Image.new("RGBA", (CLOUD_WIDTH, CLOUD_ROWS), CLEAR)
    pixels = image.load()
    plan = []
    for index in range(count):
        depth = 1.0 + (CLOUD_DEPTH - 1.0) * ((index + rng.random()) / count)
        plan.append((depth, rng.uniform(0, CLOUD_WIDTH), rng.uniform(sizes[0], sizes[1]), rng.uniform(0.8, 1.2)))
    for depth, x, width, tall in sorted(plan, reverse=True):
        scale = 1.0 / depth
        row = ((scale * CLOUD_DEPTH - 1.0) / (CLOUD_DEPTH - 1.0)) * CLOUD_ROWS
        height = max(2.0, sizes[2] * tall * scale * scale)
        y = CLOUD_ROWS - 1 - row + height * 0.5
        y = min(max(y, height * 0.6 + 1), CLOUD_ROWS - 2 - height * 0.2)
        mask = cloud_mask(x, y, width, height, rng, puffs).load()
        for cx in range(CLOUD_WIDTH):
            column = [cy for cy in range(CLOUD_ROWS) if mask[cx, cy]]
            if not column:
                continue
            bottom, top = column[-1], column[0]
            for cy in column:
                if flat:
                    level = (cy - top + 0.5) / float(max(1, bottom - top + 1))
                    tone = tones[min(len(tones) - 1, int((1.0 - level) * len(tones)))]
                else:
                    above = bottom - cy
                    edge = not mask[(cx - 1) % CLOUD_WIDTH, cy] or (cy > 0 and not mask[cx, cy - 1])
                    tone = tones[0] if above < max(1, height * 0.16) else (
                        tones[1] if above < height * 0.36 + 1.2 * math.sin(cx * 0.45) else (
                            tones[3] if edge or cy - top < height * 0.25 else tones[2]))
                pixels[cx, cy] = solid(tone)
    return image.transpose(Image.FLIP_TOP_BOTTOM)


def clouds_seaside():
    """Sparse fair-weather clouds: white heaps with light blue-gray bellies."""
    return clouds(11, 10, 5, (40, 68, 26), ((150, 182, 222), (192, 214, 240), (236, 243, 252), (255, 255, 255)), False)


def clouds_canyon():
    """Streaks of the sunset: orange and pink on the side of the sun, violet above."""
    return clouds(12, 11, 0, (64, 132, 15), ((255, 206, 124), (255, 150, 96), (236, 104, 128), (168, 76, 150),
                                           (116, 58, 146)), True)


def clouds_harbor():
    """A few thin clouds of the night, barely lighter than the sky."""
    return clouds(13, 6, 0, (70, 120, 13), ((46, 48, 100), (34, 38, 82), (24, 28, 66)), True)


# --- The vehicles -----------------------------------------------------------------------------------------------------

def sym(points):
    """A closed outline from its right half (from the bottom up): the half, then its mirror about the axis."""
    return list(points) + [(-x, y) for x, y in reversed(points)]


def mirrored(layer):
    """A layer completed by its mirror: both halves of a thing seen from behind then agree to the pixel."""
    result = ImageOps.mirror(layer)
    result.alpha_composite(layer)
    return result


def inside(cell, layer, kind="paint", even=False):
    """Lays marks on a lit sprite, only where something is drawn already."""
    cell.commit()
    if even:
        layer = mirrored(layer)
    alpha = cell.base.getchannel("A").point(lambda value: 255 if value else 0)
    opaque = layer.getchannel("A").point(lambda value: 255 if value == 255 else 0)
    layer.putalpha(Image.composite(opaque, Image.new("L", layer.size, 0), alpha))
    cell.stamp(layer, kind=kind)


def marks(cell):
    """A blank layer of the size of a lit sprite and its drawing tool, for inside()."""
    layer = Image.new("RGBA", (cell.width, cell.height), CLEAR)
    return layer, ImageDraw.Draw(layer)


def tone(cell, step, test, only=None):
    """Moves by a number of light levels the drawn pixels for which test(x, y) holds; only: those of this flat
    color."""
    cell.commit()
    base = cell.base.load()
    cell.shift([(x, y) for y in range(cell.height) for x in range(cell.width)
                if base[x, y][3] and (only is None or base[x, y] == only) and test(x, y)], step)


def glass(cell, outline, base=GLASS, light=GLASS_LIGHT, dark=GLASS_DARK, bands=((0.16, 0.30), (0.40, 0.46)),
          frame=(26, 24, 38, 255), even=False):
    """A pane in a dark seal: its color, darker toward its foot, crossed by the slanted reflections of the sky."""
    layer = Image.new("RGBA", (cell.width, cell.height), CLEAR)
    mask = Image.new("L", (cell.width, cell.height), 0)
    ImageDraw.Draw(mask).polygon(outline, fill=255)
    if even:
        mask = ImageChops.lighter(mask, ImageOps.mirror(mask))
    box = mask.getbbox()
    if box is None:
        return
    inner, pixels = mask.load(), layer.load()
    left, top, right, bottom = box
    for y in range(top, bottom):
        for x in range(left, right):
            if not inner[x, y]:
                continue
            u, v = (x - left) / float(max(1, right - left)), (y - top) / float(max(1, bottom - top))
            color = dark if v > 0.74 else base
            for start, end in bands:
                if start <= u + v * 0.4 < end:
                    color = light
            edge = any(not (0 <= x + dx < cell.width and 0 <= y + dy < cell.height and inner[x + dx, y + dy])
                       for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            pixels[x, y] = frame if edge else color
    cell.stamp(layer, kind="flat")


class Pose:
    """Maps the design of a vehicle to its cell: x from its axis to the right, y from the ground up, in pixels of the
    full size; the parts above `start` lean toward a turn, up to `lean` pixels at `start + reach`. A vehicle that
    does not lean is the same on both sides of its axis: its layers are completed by their mirror (even())."""

    def __init__(self, width, height, scale=1.0, lean=0.0, start=34.0, reach=36.0):
        self.cx, self.base, self.scale = (width - 1) / 2.0, height - 2.0, scale
        self.lean, self.start, self.reach = lean, start, reach

    def point(self, x, y):
        """A point of the design in the cell."""
        shift = self.lean * clamp((y - self.start) / self.reach, 0.0, 1.4)
        return (self.cx + (x + shift) * self.scale, self.base - y * self.scale)

    def points(self, points):
        """Points of the design in the cell."""
        return [self.point(x, y) for x, y in points]

    def poly(self, draw, points, fill):
        """Draws a polygon of the design."""
        draw.polygon(self.points(points), fill=fill)

    def both(self, draw, points, fill):
        """Draws a polygon of the design and its mirror about the axis."""
        draw.polygon(self.points(points), fill=fill)
        draw.polygon(self.points([(-x, y) for x, y in points]), fill=fill)

    def disc(self, draw, x, y, rx, ry, fill, both=True):
        """Draws a round thing of the design, and its mirror about the axis."""
        for sign in (1, -1) if both else (1,):
            cx, cy = self.point(sign * x, y)
            draw.ellipse([cx - rx * self.scale, cy - ry * self.scale, cx + rx * self.scale, cy + ry * self.scale],
                         fill=fill)

    def line(self, draw, points, fill, width=1):
        """Draws a line of the design."""
        draw.line(self.points(points), fill=fill, width=max(1, int(round(width * self.scale))))

    def even(self, cell):
        """Completes the layer being drawn by its mirror, unless the vehicle leans."""
        if self.lean == 0.0 and cell.pending is not None:
            layer = cell.layer()
            layer.paste(mirrored(layer))

    def solid(self, cell, half, fill, **options):
        """A volume of the vehicle from the right half of its outline."""
        draw = cell.part(**options)
        self.poly(draw, sym(half), fill)
        self.even(cell)

    def twin(self, cell, points, fill, **options):
        """A volume on each side of the vehicle."""
        draw = cell.part(**options)
        self.both(draw, points, fill)
        self.even(cell)

    def band(self, cell, low, high, step, only=None):
        """Moves by a number of light levels what is drawn between two heights of the design."""
        top, bottom = self.base - high * self.scale, self.base - low * self.scale
        tone(cell, step, lambda x, y: top < y <= bottom, only)

    def seams(self, cell, lines, fill, even=True):
        """Thin lines on the body: the edges of a lid, a door, a crease; even: the same on both sides."""
        layer, draw = marks(cell)
        for points in lines:
            self.line(draw, points, fill)
        inside(cell, layer, even=even and self.lean == 0.0)


def darker(color, weight=0.3):
    """The color of a seam on a body."""
    return blend(color, (30, 10, 40), weight) + (255,)


def tyres(cell, pose, inner, outer, top, dual=False):
    """The two rear tyres of a vehicle seen from behind, dark rubber with the grooves of their tread, and the dark
    under the body between them; dual: twin wheels."""
    draw = cell.part(depth=3, cast=0)
    pose.both(draw, [(inner, 2), (inner + 2, 0), (outer - 2, 0), (outer, 2), (outer, top), (inner, top)], TYRE)
    pose.even(cell)
    draw = cell.flat()
    for groove in range(inner + 3, outer - 1, 4 if outer - inner > 12 else 3):
        for sign in (1, -1):
            pose.line(draw, [(sign * groove, 1), (sign * groove, top - 4)], RUBBER)
    if dual:
        middle = (inner + outer) / 2.0
        pose.both(draw, [(middle - 1, 0), (middle + 1, 0), (middle + 1, top), (middle - 1, top)], (14, 12, 20, 255))
    pose.poly(draw, [(-inner, 5), (inner, 5), (inner, top - 2), (-inner, top - 2)], (22, 18, 28, 255))
    pose.even(cell)


def tail_light(draw, pose, x, y, rx, ry, color, shade, ring=CHROME, glint=(255, 236, 226, 255)):
    """A round tail light on each side, in its ring, darker on its lower right, with a glint on its upper left."""
    pose.disc(draw, x, y, rx + 1.5, ry + 1.5, ring)
    pose.disc(draw, x, y, rx, ry, shade)
    for sign in (1, -1):
        cx, cy = pose.point(sign * x, y)
        scale = pose.scale
        draw.ellipse([cx - rx * scale, cy - ry * scale, cx + (rx - 1.4) * scale, cy + (ry - 1.4) * scale], fill=color)
        if glint is not None and rx * scale >= 2.5:
            draw.rectangle([cx - rx * scale * 0.5, cy - ry * scale * 0.5, cx - rx * scale * 0.5 + max(0, scale - 0.6),
                            cy - ry * scale * 0.5 + max(0, scale - 0.6)], fill=glint)


def plate(draw, pose, y, half, height):
    """A number plate without a mark on it, on the axis: pale in a dark edge, two bolts."""
    pose.poly(draw, sym([(half + 1, y - 1), (half + 1, y + height + 1)]), (52, 50, 64, 255))
    pose.poly(draw, sym([(half, y), (half, y + height)]), (250, 246, 232, 255))
    pose.poly(draw, sym([(half, y), (half, y + 1.4)]), (206, 204, 198, 255))
    for sign in (1, -1):
        px, py = pose.point(sign * (half - 2.5), y + height / 2.0)
        draw.point((px, py), fill=(150, 152, 164, 255))


def exhaust(draw, pose, x, y, both=True):
    """The chrome tip of an exhaust pipe (one on each side)."""
    pose.disc(draw, x, y, 2.7, 2.4, CHROME, both)
    pose.disc(draw, x, y, 1.3, 1.1, (20, 16, 26, 255), both)


def roadster(turn=0, brake=False, scale=1.0):
    """The player's car in a cell of 144 by 96, seen from behind and a little above: a small open roadster in copper
    with two cream stripes, low cream seats and its driver, a chrome bumper and round tail lights. turn: -2 to 2, the
    car steering left (below 0) or right: its cockpit leans toward the turn, a front wheel shows on that side and the
    flank on the other. brake: the tail lights lit. scale: the size of the picture (the icon of the game uses a
    small one)."""
    width, height = int(round(144 * scale)), int(round(96 * scale))
    cell = Lit(width, height, DAY, None)
    pose = Pose(width, height, scale, lean=5.5 * turn)
    still = Pose(width, height, scale)
    if turn:
        side, hard = (1 if turn > 0 else -1), abs(turn)
        # The front wheel on the side of the turn, with the wing over it, and the flank on the other side.
        draw = cell.part(depth=2, cast=0, shift=-1)
        still.poly(draw, [(side * 46, 15), (side * (53 + 3 * hard), 17), (side * (54 + 3 * hard), 33),
                          (side * 46, 36)], TYRE)
        draw = cell.part(depth=3, cast=0)
        still.poly(draw, [(side * 44, 34), (side * (54 + 3 * hard), 32), (side * (55 + 3 * hard), 39),
                          (side * (50 + 2 * hard), 45), (side * 44, 46)], COPPER)
        draw = cell.part(depth=2, cast=0, shift=-1 if side < 0 else 1)
        draw.polygon([still.point(-side * 54, 30), still.point(-side * 52, 40), still.point(-side * 45, 55),
                      pose.point(-side * 43, 55), pose.point(-side * 47, 40)], fill=COPPER)
    tyres(cell, pose, 34, 52, 22)
    # The tail: its lower edge in the shade, then the panel, swelling over the wheels.
    pose.solid(cell, [(47, 9), (50, 11), (50, 15)], COPPER, depth=3, cast=0, shift=-1)
    draw = cell.flat()
    exhaust(draw, pose, 24, 6.4)
    pose.even(cell)
    pose.solid(cell, [(50, 12), (53, 15), (55, 22), (55, 31), (53, 37), (49, 40)], COPPER, depth=3, cast=0)
    pose.band(cell, 11, 19, -1, COPPER)
    pose.band(cell, 36, 40, 1, COPPER)
    # The deck of the trunk, toward the sky, with its lid, its two stripes, a gloss and its filler cap.
    pose.solid(cell, [(49, 39), (44, 55)], COPPER, depth=2, cast=0, shift=1)
    layer, draw = marks(cell)
    pose.both(draw, [(3, 30.5), (9, 30.5), (9, 55), (3, 55)], CREAM)
    inside(cell, layer, even=turn == 0)
    pose.seams(cell, ([(-31, 41), (-28, 53), (28, 53), (31, 41)], [(-52, 39.5), (52, 39.5)]), COPPER_DEEP)
    gloss = Image.new("L", (width, height), 0)
    for left, right in ((-42, -38), (-36, -35)):
        ImageDraw.Draw(gloss).polygon(pose.points([(left, 42), (right, 42), (right + 2.5, 53), (left + 2.5, 53)]),
                                      fill=255)
    shine = gloss.load()
    tone(cell, 1, lambda x, y: shine[x, y], COPPER)
    draw = cell.flat()
    pose.disc(draw, -38, 50, 2.2, 1.7, CHROME, False)
    pose.poly(draw, [(-3, 34), (0, 36.5), (3, 34), (0, 31.5)], CHROME)
    # The cockpit: its dark well, the dashboard and the wheel, the windshield in its chrome frame, the mirrors.
    draw = cell.flat()
    pose.poly(draw, sym([(41, 54), (38, 64)]), (48, 30, 42, 255))
    pose.poly(draw, sym([(38.5, 61), (38, 64.5)]), (28, 20, 32, 255))
    pose.even(cell)
    draw = cell.flat()
    pose.line(draw, oval(-19.5, 63, 7, 4.5, 10, 180, 360), (16, 14, 22, 255), 2)
    pose.solid(cell, [(40, 63), (35, 77)], CHROME, depth=2, cast=0)
    pose.twin(cell, [(41, 65), (48, 66), (48.5, 70), (42, 70)], CHROME, depth=2, cast=0)
    glass(cell, pose.points(sym([(37, 64.5), (33, 75)])), base=(132, 196, 226, 255), light=(226, 246, 252, 255),
          dark=(96, 156, 196, 255), bands=((0.2, 0.3), (0.36, 0.4), (0.78, 0.86)), frame=STEEL, even=turn == 0)
    # The seats, low and round, in cream with their piping.
    pose.twin(cell, [(10, 52), (29, 52), (30, 59), (28, 64), (24, 66.5), (15, 66.5), (11, 64), (9, 59)], CREAM,
              depth=3, cast=1)
    pose.seams(cell, tuple([(sign * pleat, 53), (sign * pleat, 64)] for sign in (1, -1) for pleat in (14.5, 19.5,
                                                                                                      24.5)),
               (206, 182, 142, 255))
    # The driver in the left seat: teal shoulders, the neck, dark hair.
    draw = cell.part(depth=3, cast=0)
    pose.poly(draw, [(-30, 61), (-9, 61), (-10.5, 66), (-15, 69), (-24, 69), (-28.5, 66)], TEAL)
    draw = cell.flat()
    pose.poly(draw, [(-22, 68), (-17, 68), (-17, 71), (-22, 71)], (226, 170, 132, 255))
    pose.poly(draw, [(-26.6, 71.5), (-12.4, 71.5), (-12.4, 75), (-26.6, 75)], (238, 184, 146, 255))
    draw = cell.part(depth=4, cast=0)
    pose.disc(draw, -19.5, 75, 6.6, 6.2, (98, 58, 40, 255), False)
    pose.poly(draw, [(-25.4, 70), (-13.6, 70), (-13, 74), (-26, 74)], (98, 58, 40, 255))
    # The tail lights (lit by the brakes), the plate, the bumper and its two guards.
    draw = cell.flat()
    if brake:
        tail_light(draw, pose, 41, 28, 5.0, 5.0, (255, 96, 64, 255), (255, 48, 44, 255), ring=(255, 170, 124, 255),
                   glint=None)
        pose.disc(draw, 41, 28, 2.4, 2.4, (255, 232, 180, 255))
    else:
        tail_light(draw, pose, 41, 28, 5.0, 5.0, (212, 44, 48, 255), RED_DARK)
    tail_light(draw, pose, 29.5, 28, 3.2, 3.2, AMBER, (214, 110, 30, 255))
    plate(draw, pose, 20.5, 11, 8)
    pose.even(cell)
    pose.solid(cell, [(53, 10), (56, 13), (56, 17), (53, 20)], CHROME, depth=3, cast=1)
    pose.twin(cell, [(14.5, 8), (19.5, 8), (19.5, 21), (14.5, 21)], CHROME, depth=2, cast=1)
    lines = [[(-55, 13.5), (55, 13.5)]]
    pose.seams(cell, lines, STEEL)
    if brake:
        pose.seams(cell, ([(36, 18.6), (47, 18.6)], [(-36, 18.6), (-47, 18.6)]), (255, 150, 130, 255))
    reach = 64 * scale
    return grounded(cell, (width / 2.0 - reach, height - 13 * scale, width / 2.0 + reach, height - 1), 96)


def car_cell():
    """A cell of the traffic sheet and the pose of its vehicle: 48 pixels a meter, the wheels on the bottom."""
    return Lit(128, 128, DAY, None), Pose(128, 128)


def parked(cell, half):
    """Ends a vehicle of the traffic over its shadow."""
    return grounded(cell, (63.5 - half - 8, 116, 63.5 + half + 8, 127), 92)


def hatchback(body):
    """A small rounded hatchback: a tall tailgate with a wide window, its wiper and the head rests behind it, lights
    at its corners, a dark bumper, an aerial."""
    cell, pose = car_cell()
    tyres(cell, pose, 25, 39, 17)
    pose.solid(cell, [(37, 9), (40, 12), (41, 22), (41, 38), (38, 45)], body, depth=3, cast=0)
    pose.band(cell, 9, 21, -1, body)
    pose.solid(cell, [(38, 44), (34, 62), (29, 68)], body, depth=3, cast=0)
    pose.solid(cell, [(29, 67), (25, 71)], body, depth=2, cast=0, shift=1)
    pose.band(cell, 41, 45, 1, body)
    glass(cell, pose.points(sym([(33.5, 47), (30.5, 61), (26, 64.5)])), even=True)
    draw = cell.flat()
    pose.both(draw, [(7, 47.5), (8, 54), (18, 54), (19, 47.5)], (30, 46, 74, 255))
    pose.both(draw, [(31, 29), (40, 29), (40, 43), (33, 43)], (70, 24, 36, 255))
    pose.both(draw, [(32.4, 35), (39, 35), (39, 42), (34, 42)], RED)
    pose.both(draw, [(32.4, 30), (39, 30), (39, 34), (32.4, 34)], AMBER)
    pose.both(draw, [(34.5, 39.5), (36.5, 39.5), (36.5, 41), (34.5, 41)], (255, 190, 180, 255))
    plate(draw, pose, 22, 10, 7)
    pose.poly(draw, sym([(8, 33), (8, 35.5)]), CHROME)
    pose.disc(draw, 0, 40, 2.2, 2.2, CHROME, False)
    pose.even(cell)
    draw = cell.flat()
    pose.line(draw, [(9, 48), (-13, 53)], (20, 18, 30, 255))
    pose.line(draw, [(12, 71), (17, 79)], (40, 38, 52, 255))
    pose.seams(cell, ([(-37, 44.5), (37, 44.5)], [(-29, 20), (-29, 43)], [(29, 20), (29, 43)]), darker(body))
    pose.solid(cell, [(40, 8), (42, 11), (42, 16), (40, 19)], (74, 78, 94, 255), depth=3, cast=1)
    draw = cell.flat()
    pose.both(draw, [(28, 12), (35, 12), (35, 15), (28, 15)], (200, 44, 44, 255))
    pose.even(cell)
    draw = cell.flat()
    exhaust(draw, pose, -21, 6.5, False)
    return parked(cell, 41)


def coupe(body):
    """A low, wide coupe: a sloping window, a wing on its deck, two light bars and twin exhausts."""
    cell, pose = car_cell()
    tyres(cell, pose, 24, 41, 16)
    pose.solid(cell, [(38, 7), (41, 9), (42, 14)], body, depth=3, cast=0, shift=-1)
    pose.solid(cell, [(41, 11), (43, 15), (43, 30), (40, 36)], body, depth=3, cast=0)
    pose.band(cell, 11, 21, -1, body)
    pose.solid(cell, [(40, 35), (35, 42)], body, depth=2, cast=0, shift=1)
    pose.solid(cell, [(33, 41), (26, 55), (21, 59)], body, depth=3, cast=0)
    pose.solid(cell, [(21, 58), (18, 61)], body, depth=2, cast=0, shift=1)
    glass(cell, pose.points(sym([(29, 43), (23.5, 53.5), (19, 56.5)])), bands=((0.14, 0.3), (0.42, 0.48)), even=True)
    draw = cell.flat()
    pose.both(draw, [(15, 38), (18, 38), (18, 44), (15, 44)], (30, 28, 40, 255))
    pose.even(cell)
    pose.solid(cell, [(40, 43), (40, 47.5)], body, depth=2, cast=2)
    pose.twin(cell, [(37, 39), (41, 39), (41, 49), (37, 49)], body, depth=2, cast=1)
    draw = cell.flat()
    pose.both(draw, [(13, 23), (40, 23), (41, 31), (13, 31)], (70, 24, 36, 255))
    pose.both(draw, [(14.4, 24.4), (39, 24.4), (39.6, 29.6), (14.4, 29.6)], RED)
    pose.both(draw, [(14.4, 27.6), (39.4, 27.6), (39.6, 29.6), (14.4, 29.6)], (255, 110, 96, 255))
    pose.both(draw, [(33, 24.4), (39, 24.4), (39.4, 27.4), (33, 27.4)], AMBER)
    pose.poly(draw, sym([(11, 23), (11, 31)]), (36, 34, 48, 255))
    pose.disc(draw, 0, 27, 2.6, 2.6, CHROME, False)
    plate(draw, pose, 13, 10, 6.5)
    pose.poly(draw, sym([(30, 5), (33, 10)]), (26, 24, 36, 255))
    for fin in (16, 20, 24):
        for sign in (1, -1):
            pose.line(draw, [(sign * fin, 5.5), (sign * (fin + 1), 9.5)], (60, 60, 76, 255))
    exhaust(draw, pose, 27.5, 7.5)
    pose.even(cell)
    pose.seams(cell, ([(-39, 36), (39, 36)], [(-42, 19), (42, 19)]), darker(body))
    return parked(cell, 43)


def van(body, camper):
    """A van: a camper, cream with an orange band, a wide window with its curtains and a surfboard on its roof
    bars; or a delivery van with two doors, their windows, a white band and a disc painted on a door."""
    cell, pose = car_cell()
    tyres(cell, pose, 30, 44, 17)
    if camper:
        draw = cell.flat()
        pose.both(draw, [(23, 98), (26, 98), (26, 104), (23, 104)], (40, 40, 54, 255))
        pose.poly(draw, sym([(29, 102), (29, 104)]), (60, 62, 80, 255))
        pose.even(cell)
        pose.solid(cell, [(24, 104), (21, 108), (10, 110.5)], YELLOW, depth=3, cast=0)
        layer, draw = marks(cell)
        pose.poly(draw, sym([(3, 104), (3, 111)]), RED)
        inside(cell, layer, even=True)
        draw = cell.part(depth=1.5, cast=0)
        for fin in (-9, 0, 9):
            pose.poly(draw, [(fin - 3, 110), (fin + 2, 110), (fin + 3, 116)], (30, 120, 130, 255))
        pose.solid(cell, [(42, 9), (45, 12), (46, 22), (46, 84), (43, 93), (35, 99)], body, depth=4, cast=0)
    else:
        pose.solid(cell, [(43, 9), (45, 12), (46, 20), (46, 92), (43, 98)], body, depth=3, cast=0)
        pose.solid(cell, [(43, 97), (39, 100.5)], body, depth=2, cast=0, shift=1)
    pose.band(cell, 9, 21, -1, body)
    layer, draw = marks(cell)
    if camper:
        pose.poly(draw, sym([(47, 40), (47, 55)]), (244, 132, 48, 255))
        pose.poly(draw, sym([(47, 55), (47, 57)]), (206, 214, 226, 255))
    else:
        pose.poly(draw, sym([(47, 43), (47, 53)]), (244, 248, 252, 255))
    inside(cell, layer, even=True)
    if camper:
        pose.seams(cell, ([(-38, 22), (-38, 90), (-33, 95), (33, 95), (38, 90), (38, 22), (-38, 22)],)
                   + tuple([(sign * 17, slat), (sign * 33, slat)] for sign in (1, -1)
                           for slat in (22.5, 25.5, 28.5, 31.5)), darker(body))
        glass(cell, pose.points(sym([(33, 61), (33, 83), (29, 88)])), bands=((0.12, 0.26), (0.36, 0.42)), even=True)
        draw = cell.flat()
        pose.both(draw, [(32, 87), (32, 64), (27, 70), (25, 80), (21, 87)], CREAM)
        pose.both(draw, [(32, 80), (32, 64), (28.5, 70), (29, 78)], (214, 190, 150, 255))
        tail_light(draw, pose, 39, 33, 3.6, 3.6, RED, RED_DARK)
        tail_light(draw, pose, 39, 24, 2.0, 2.0, AMBER, (214, 110, 30, 255), glint=None)
        plate(draw, pose, 26, 10, 7)
        pose.poly(draw, sym([(5, 37), (5, 39)]), CHROME)
        pose.even(cell)
        pose.solid(cell, [(44, 8), (47, 11), (47, 15), (44, 18)], CHROME, depth=3, cast=1)
        pose.seams(cell, ([(-46, 12.5), (46, 12.5)],), STEEL)
        exhaust(cell.flat(), pose, 21, 5.5, False)
    else:
        layer, draw = marks(cell)
        pose.disc(draw, -22, 48, 7.5, 7.5, (255, 150, 48, 255), False)
        pose.disc(draw, -22, 48, 4.4, 4.4, (255, 222, 110, 255), False)
        inside(cell, layer)
        pose.seams(cell, ([(0, 20), (0, 96)], [(-41, 20), (-41, 94), (41, 94), (41, 20), (-41, 20)]), darker(body))
        glass(cell, pose.points([(6, 64), (36, 64), (36, 85), (33, 89), (6, 89)]), bands=((0.2, 0.38), (0.5, 0.56)))
        glass(cell, pose.points([(-6, 64), (-36, 64), (-36, 85), (-33, 89), (-6, 89)]),
              bands=((0.2, 0.38), (0.5, 0.56)))
        draw = cell.flat()
        pose.poly(draw, sym([(2.5, 38), (2.5, 56)]), (60, 64, 80, 255))
        pose.poly(draw, sym([(1.5, 40), (1.5, 54)]), CHROME)
        for hinge in (28, 58, 90):
            pose.both(draw, [(42.5, hinge), (45, hinge), (45, hinge + 4), (42.5, hinge + 4)], (50, 60, 84, 255))
        pose.both(draw, [(36, 21), (43.6, 21), (43.6, 41), (36, 41)], (60, 30, 44, 255))
        pose.both(draw, [(37.2, 31), (42.4, 31), (42.4, 40), (37.2, 40)], RED)
        pose.both(draw, [(37.2, 26), (42.4, 26), (42.4, 30), (37.2, 30)], AMBER)
        pose.both(draw, [(37.2, 22), (42.4, 22), (42.4, 25), (37.2, 25)], (244, 244, 236, 255))
        for marker in (-8, 0, 8):
            pose.poly(draw, [(marker - 1.5, 95), (marker + 1.5, 95), (marker + 1.5, 97), (marker - 1.5, 97)], AMBER)
        plate(draw, pose, 22, 10, 7)
        pose.even(cell)
        pose.solid(cell, [(44, 7), (46.5, 9), (46.5, 16), (44, 18)], (70, 74, 92, 255), depth=3, cast=1)
        pose.seams(cell, tuple([(tread, 15.5), (tread + 2, 15.5)] for tread in range(-40, 41, 4)),
                   (120, 126, 146, 255))
        exhaust(cell.flat(), pose, -21, 5, False)
    return parked(cell, 46)


def pickup(body):
    """A pickup: its cab and rear window beyond an open bed loaded with crates of fruit, a tailgate with a pressed
    panel, a chrome bumper."""
    cell, pose = car_cell()
    tyres(cell, pose, 28, 45, 19)
    pose.solid(cell, [(37, 46), (34, 76), (29, 83)], body, depth=3, cast=0)
    pose.solid(cell, [(29, 82), (25, 85.5)], body, depth=2, cast=0, shift=1)
    glass(cell, pose.points(sym([(30.5, 58), (28.5, 74), (25, 77.5)])), bands=((0.14, 0.3), (0.42, 0.48)), even=True)
    draw = cell.flat()
    pose.poly(draw, sym([(41, 43), (37, 56)]), (38, 40, 50, 255))
    pose.even(cell)
    pose.twin(cell, [(40, 43), (46, 43), (41, 57), (36, 57)], body, depth=2, cast=0, shift=1)
    # The load: two wooden crates, a smaller one of oranges on the first, melons in the second.
    for left, right, bottom, top, color in ((-31, -6, 43, 62, WOOD), (-2, 24, 43, 57, (206, 160, 104, 255)),
                                            (-27, -10, 62, 73, (176, 124, 72, 255))):
        draw = cell.part(depth=2, cast=2)
        pose.poly(draw, [(left, bottom), (right, bottom), (right, top), (left, top)], color)
        pose.seams(cell, tuple([(left + 1, slat), (right - 1, slat)] for slat in range(bottom + 5, top - 1, 5))
                   + tuple([(post, bottom), (post, top)] for post in (left + 3, right - 3)),
                   blend(color, (60, 30, 20), 0.42) + (255,), even=False)
    draw = cell.part(depth=2, cast=1)
    for fruit in (-23.5, -18.5, -13.5):
        pose.disc(draw, fruit, 74, 3.0, 3.0, (255, 150, 40, 255), False)
    draw = cell.part(depth=2, cast=1)
    for fruit in (3, 9, 15, 20):
        pose.disc(draw, fruit, 58.5, 3.2, 3.0, (120, 190, 80, 255), False)
    pose.solid(cell, [(43, 13), (45, 16), (46, 24), (46, 40), (44, 45)], body, depth=3, cast=0)
    pose.band(cell, 13, 21, -1, body)
    pose.seams(cell, ([(-33, 22), (33, 22), (33, 38), (-33, 38), (-33, 22)],), darker(body))
    pose.seams(cell, ([(-32, 37), (32, 37)], [(-32, 23), (-32, 37)]), blend(body, (255, 255, 255), 0.35) + (255,))
    draw = cell.flat()
    pose.poly(draw, sym([(7, 39.5), (7, 42.5)]), (40, 40, 54, 255))
    pose.poly(draw, sym([(6, 40.3), (6, 41.8)]), CHROME)
    pose.both(draw, [(38, 19), (44.6, 19), (44.6, 39), (38, 39)], (70, 24, 36, 255))
    pose.both(draw, [(39.2, 26), (43.4, 26), (43.4, 38), (39.2, 38)], RED)
    pose.both(draw, [(39.2, 20), (43.4, 20), (43.4, 25), (39.2, 25)], (244, 244, 236, 255))
    pose.even(cell)
    pose.solid(cell, [(44, 8), (47, 10), (47, 15), (44, 17.5)], CHROME, depth=3, cast=1)
    draw = cell.flat()
    plate(draw, pose, 9.5, 10, 6)
    pose.disc(draw, 0, 5.5, 2.4, 2.4, STEEL, False)
    pose.even(cell)
    exhaust(cell.flat(), pose, 22, 5.5, False)
    return parked(cell, 46)


def box_truck():
    """A box truck: a white box with a roll door of slats under a red stripe, the red of its cab on the fairing over
    the box, on its mirrors and on its guard bar striped white, twin wheels and their flaps."""
    cell, pose = car_cell()
    tyres(cell, pose, 30, 56, 21, dual=True)
    draw = cell.flat()
    pose.both(draw, [(29, 15), (57, 15), (57, 26), (29, 26)], (34, 34, 46, 255))
    pose.even(cell)
    pose.solid(cell, [(22, 120), (17, 125)], RED, depth=2, cast=0)
    pose.twin(cell, [(56, 80), (61.5, 80), (61.5, 96), (56, 96)], RED, depth=2, cast=0)
    pose.solid(cell, [(57, 27), (57, 117), (54, 121.5)], (240, 242, 246, 255), depth=4, cast=0)
    layer, draw = marks(cell)
    pose.poly(draw, sym([(49, 31), (49, 113)]), (226, 230, 238, 255))
    for slat in range(38, 113, 7):
        pose.line(draw, [(-49, slat), (49, slat)], (184, 192, 208, 255))
        pose.line(draw, [(-49, slat - 1), (49, slat - 1)], (246, 248, 252, 255))
    pose.poly(draw, sym([(49, 95), (49, 105)]), RED)
    pose.line(draw, [(-49, 99.5), (49, 99.5)], (176, 36, 40, 255))
    pose.line(draw, [(-50, 30), (-50, 114), (50, 114), (50, 30), (-50, 30)], (150, 158, 176, 255))
    inside(cell, layer, even=True)
    draw = cell.flat()
    pose.poly(draw, sym([(6, 32.5), (6, 36.5)]), (60, 64, 80, 255))
    pose.poly(draw, sym([(4.5, 33.5), (4.5, 35.5)]), CHROME)
    for marker in (-44, -6, 0, 6, 44):
        pose.poly(draw, [(marker - 1.5, 117), (marker + 1.5, 117), (marker + 1.5, 119), (marker - 1.5, 119)], AMBER)
    pose.both(draw, [(57.4, 83), (60, 83), (60, 93), (57.4, 93)], GLASS_LIGHT)
    pose.even(cell)
    pose.solid(cell, [(52, 9), (52, 17)], RED, depth=2, cast=1)
    layer, draw = marks(cell)
    for stripe in range(-56, 56, 12):
        pose.poly(draw, [(stripe, 8), (stripe + 6, 8), (stripe + 12, 18), (stripe + 6, 18)], (246, 244, 236, 255))
    inside(cell, layer)
    draw = cell.flat()
    pose.both(draw, [(36, 18.5), (55, 18.5), (55, 26), (36, 26)], (44, 40, 56, 255))
    pose.both(draw, [(46, 20), (54, 20), (54, 25), (46, 25)], RED)
    pose.both(draw, [(41, 20), (45, 20), (45, 25), (41, 25)], AMBER)
    pose.both(draw, [(37, 20), (40, 20), (40, 25), (37, 25)], (244, 244, 236, 255))
    plate(draw, pose, 19.5, 10, 6)
    pose.even(cell)
    return parked(cell, 57)


def traffic():
    """The traffic sheet, 4 by 2 cells of 128 by 128: a teal and a yellow hatchback, a white and a magenta coupe, a
    camper van, a delivery van, a pickup and a box truck."""
    image = sheet(4, 2, 128, 128)
    cells = (hatchback((36, 170, 170, 255)), hatchback((246, 198, 52, 255)), coupe((236, 238, 246, 255)),
             coupe((226, 52, 156, 255)), van((246, 234, 206, 255), True), van((98, 178, 236, 255), False),
             pickup((62, 152, 88, 255)), box_truck())
    for index, cell in enumerate(cells):
        paste(image, index, cell, 4)
    return image


def roadsters():
    """The roadster sheet, 5 by 2 cells of 144 by 96: straight, left, hard left, right, hard right; then the same
    with the brake lights lit."""
    image = sheet(5, 2, 144, 96)
    for row, brake in enumerate((False, True)):
        for column, turn in enumerate((0, -1, -2, 1, 2)):
            paste(image, row * 5 + column, roadster(turn, brake), 5)
    return image


# --- The roadside -----------------------------------------------------------------------------------------------------

def standing(cell, half, alpha=72, outline=OUTLINE, shift=0):
    """Ends a roadside object over its shadow, an ellipse around the middle of its bottom edge."""
    cx = (cell.width - 1) / 2.0
    return grounded(cell, (cx - half, cell.height - 8, cx + half, cell.height - 1), alpha, outline, shift)


def trim(cell, draw):
    """Clears what a part drew under the ground line, so that its outline closes on the last row."""
    draw.rectangle([0, cell.height - 1, cell.width, cell.height], fill=CLEAR)


def frond(cell, x, y, angle, length, droop, color, shift):
    """A frond of a palm: a spine that leaves the crown at an angle and bends under its weight, with a row of
    leaflets on each side, longest at its middle, swept back and hanging."""
    steps = max(8, int(length / 4.5))
    spine = [(x + length * step / steps * math.cos(angle),
              y - length * step / steps * math.sin(angle) + droop * (step / float(steps)) ** 2)
             for step in range(steps + 1)]
    upper, lower, ribs = [], [], []
    for step in range(1, steps):
        (ax, ay), (bx, by), (px, py) = spine[step - 1], spine[step + 1], spine[step]
        norm = math.hypot(bx - ax, by - ay) or 1.0
        tx, ty = (bx - ax) / norm, (by - ay) / norm
        reach = length * 0.22 * math.sin(math.pi * (step / float(steps)) ** 0.7) + 1.5
        for side, edge in ((1, upper), (-1, lower)):
            tip = (px - side * ty * reach + tx * reach * 0.6, py + side * tx * reach + ty * reach * 0.6 + reach * 0.4)
            edge.extend([tip, (px - side * ty * reach * 0.25 + tx * 2, py + side * tx * reach * 0.25 + ty * 2)])
            if step % 2:
                ribs.append([(px, py), tip])
    draw = cell.part(depth=2, cast=1, shift=shift)
    draw.polygon([spine[0]] + upper + [spine[-1]] + lower[::-1], fill=color)
    layer, draw = marks(cell)
    for rib in ribs:
        draw.line(rib, fill=LEAF_DARK)
    draw.line(spine, fill=LEAF_LIGHT)
    inside(cell, layer)


def palm(width, height, top, length, girth):
    """A palm: a curved trunk ringed by the scars of its old fronds, a crown of fronds, the far ones darker, and a
    cluster of coconuts under it; tufts of grass at its foot."""
    cell = Lit(width, height, DAY, None)
    cx, ground = (width - 1) / 2.0, height - 2.0
    crown = (cx + width * 0.03, top)
    rise = ground - top
    trunk = bezier([(cx, ground), (cx - width * 0.13, ground - rise * 0.4), (cx + width * 0.12, ground - rise * 0.8),
                    crown], 40)
    for angle, reach, droop in ((118, 0.86, 0.14), (62, 0.9, 0.14), (152, 0.94, 0.34), (28, 0.94, 0.32),
                                (190, 0.7, 0.5), (-12, 0.7, 0.5)):
        frond(cell, crown[0], crown[1], math.radians(angle), length * reach, length * droop, LEAF_DARK, -1)
    draw = cell.part(depth=girth * 0.42, cast=0)
    limb(draw, trunk, girth, girth * 0.62, TRUNK)
    draw.polygon([(cx - girth * 0.85, ground), (cx - girth * 0.45, ground - girth), (cx + girth * 0.45, ground - girth),
                  (cx + girth * 0.85, ground)], fill=TRUNK)
    trim(cell, draw)
    layer, draw = marks(cell)
    for index in range(2, len(trunk) - 1, 2):
        x, y = trunk[index]
        half = girth * (1.0 - 0.38 * index / len(trunk)) / 2.0 + 1
        draw.line([(x - half, y - 1.5), (x, y + 1.5), (x + half, y - 1.5)], fill=TRUNK_DARK)
    inside(cell, layer)
    for angle, reach, droop in ((92, 0.72, 0.05), (136, 0.96, 0.26), (44, 0.96, 0.26), (172, 1.0, 0.5),
                                (8, 1.0, 0.5), (212, 0.74, 0.62), (-32, 0.74, 0.62)):
        frond(cell, crown[0], crown[1], math.radians(angle), length * reach, length * droop, LEAF, 0)
    draw = cell.part(depth=2, cast=0)
    draw.ellipse([crown[0] - girth * 0.5, crown[1] - girth * 0.4, crown[0] + girth * 0.5, crown[1] + girth * 0.4],
                 fill=LEAF)
    draw = cell.part(depth=2.5, cast=1)
    for dx, dy in ((-girth * 0.42, girth * 0.62), (girth * 0.3, girth * 0.72), (-girth * 0.05, girth * 1.08)):
        radius = girth * 0.3
        draw.ellipse([crown[0] + dx - radius, crown[1] + dy - radius, crown[0] + dx + radius, crown[1] + dy + radius],
                     fill=(134, 86, 54, 255))
    draw = cell.part(depth=1.5, cast=0)
    for dx, tall, lean in ((-girth * 1.1, 0.8, -3), (-girth * 0.8, 0.5, 1), (girth * 0.75, 0.6, -1),
                           (girth * 1.15, 0.85, 3)):
        draw.polygon([(cx + dx - 2, ground), (cx + dx + lean, ground - girth * tall), (cx + dx + 2, ground)],
                     fill=LEAF)
    return standing(cell, width * 0.2)


def umbrella():
    """A beach umbrella of red and white gores over a deck chair of striped cloth, a beach ball beside it."""
    cell = Lit(96, 88, DAY, None)
    ground = 86
    cx, top, half, tall = 42.0, 6.0, 38.0, 27.0
    draw = cell.part(depth=1.5, cast=0)
    limb(draw, [(40, ground), (42, top + 4)], 3, 3, (210, 204, 190, 255))
    trim(cell, draw)
    # The chair: two crossed wooden bars and the cloth that hangs between their ends.
    draw = cell.part(depth=1.5, cast=0)
    limb(draw, [(56, ground), (88, 46)], 3, 3, WOOD)
    limb(draw, [(90, ground), (62, 60)], 3, 3, WOOD)
    trim(cell, draw)
    cloth = bezier([(87, 47), (76, 62), (72, 68), (62, 61)], 16)
    draw = cell.part(depth=2, cast=1)
    limb(draw, cloth, 6, 6, (246, 244, 236, 255))
    layer, draw = marks(cell)
    for index in range(1, len(cloth) - 1, 4):
        limb(draw, cloth[index:index + 2], 6, 6, TEAL)
    inside(cell, layer)
    # The ball.
    draw = cell.part(depth=4, cast=0)
    draw.ellipse([8, ground - 14, 22, ground], fill=(248, 246, 240, 255))
    layer, draw = marks(cell)
    draw.pieslice([8, ground - 14, 22, ground], 200, 290, fill=RED)
    draw.pieslice([8, ground - 14, 22, ground], 20, 110, fill=(60, 130, 220, 255))
    draw.pieslice([8, ground - 14, 22, ground], 110, 200, fill=YELLOW)
    inside(cell, layer)
    # The canopy: a dome cut by its ribs into gores, its rim in scallops.
    rim = [(cx - half + 2 * half * index / 6.0, top + tall) for index in range(7)]
    foot = []
    for index in range(6):
        (ax, ay), bx = rim[index], rim[index + 1][0]
        foot.extend([(ax, ay), ((ax + bx) / 2.0, ay - 4)])
    foot.append(rim[-1])
    draw = cell.part(depth=9, cast=2)
    draw.polygon(oval(cx, top + tall, half, tall, 30, 180, 360) + foot[::-1], fill=(250, 248, 242, 255))
    layer, draw = marks(cell)
    for index in range(0, 6, 2):
        gore = []
        for edge in (index, index + 1):
            side = [(cx + (rim[edge][0] - cx) * math.sin(math.radians(angle)),
                     top + tall - tall * math.cos(math.radians(angle))) for angle in range(0, 91, 10)]
            gore.append(side)
        draw.polygon(gore[0] + [((rim[index][0] + rim[index + 1][0]) / 2.0, top + tall - 4)] + gore[1][::-1], fill=RED)
    inside(cell, layer)
    draw = cell.part(depth=1.5, cast=0)
    draw.ellipse([cx - 2.5, top - 4, cx + 2.5, top + 1], fill=YELLOW)
    return standing(cell, 42)


def bush():
    """A round bush in flower: heaps of leaves lit from the upper left, dotted with pink flowers."""
    cell = Lit(80, 48, DAY, None)
    rng = random.Random(41)
    for x, y, radius in ((23, 31, 15), (57, 31, 15), (40, 23, 18), (31, 35, 12), (50, 36, 12)):
        draw = cell.part(depth=radius * 0.55, cast=1)
        draw.ellipse([x - radius, y - radius, x + radius, min(46, y + radius)], fill=LEAF)
        trim(cell, draw)
    cell.grain(43, 0.16, down=3, up=2)
    draw = cell.flat()
    for _ in range(15):
        x, y = rng.randint(10, 68), rng.randint(9, 38)
        if cell.base.getpixel((x, y))[3] and cell.base.getpixel((x + 2, y + 2))[3]:
            draw.rectangle([x, y, x + 2, y + 2], fill=PINK)
            draw.rectangle([x, y, x + 1, y + 1], fill=(255, 196, 220, 255))
            draw.point((x + 1, y + 1), fill=YELLOW)
    return standing(cell, 36)


def sign(direction):
    """A bend warning on its post: a yellow panel in a black edge with three black chevrons, pointing left (-1) or
    right (1)."""
    cell = Lit(64, 72, DAY, None)
    draw = cell.part(depth=1.5, cast=0)
    draw.rectangle([30, 28, 33, 70], fill=STEEL)
    draw.rectangle([26, 67, 37, 70], fill=(176, 170, 160, 255))
    draw = cell.part(depth=2, cast=2)
    draw.rounded_rectangle([3, 2, 60, 31], radius=3, fill=(40, 36, 46, 255))
    draw = cell.part(depth=2, cast=0)
    draw.rounded_rectangle([5, 4, 58, 29], radius=2, fill=YELLOW)
    draw = cell.flat()
    for index in range(3):
        left = 9 + index * 16
        points = [(left + 8, 7), (left + 14, 7), (left + 7, 16.5), (left + 14, 26), (left + 8, 26), (left + 1, 16.5)]
        if direction > 0:
            points = [(63 - x, y) for x, y in points]
        draw.polygon(points, fill=(30, 26, 36, 255))
    draw.point([(31, 30), (32, 30)], fill=(90, 96, 112, 255))
    return standing(cell, 12)


def poster_sun():
    """The picture of a billboard: a sun with its rays going down behind three rows of waves, two gulls, on teal."""
    image = Image.new("RGBA", (206, 92), (40, 176, 180, 255))
    draw = ImageDraw.Draw(image)
    draw.rectangle([0, 0, 205, 22], fill=(74, 204, 198, 255))
    draw.rectangle([0, 23, 205, 44], fill=(56, 190, 190, 255))
    for index in range(11):
        angle = math.radians(180 + index * 18)
        wide = math.radians(4.5)
        draw.polygon([(103 + 33 * math.cos(angle - wide), 60 + 33 * math.sin(angle - wide)),
                      (103 + (47 if index % 2 == 0 else 41) * math.cos(angle), 60 + 47 * math.sin(angle)),
                      (103 + 33 * math.cos(angle + wide), 60 + 33 * math.sin(angle + wide))], fill=(255, 176, 66, 255))
    draw.ellipse([103 - 28, 60 - 28, 103 + 28, 60 + 28], fill=(255, 206, 78, 255))
    draw.ellipse([103 - 25, 60 - 27, 103 + 21, 60 + 19], fill=(255, 228, 120, 255))
    draw.ellipse([103 - 19, 60 - 22, 103 + 5, 60 + 2], fill=(255, 244, 176, 255))
    for base, color, phase in ((60, (88, 214, 214, 255), 0.0), (71, (36, 150, 196, 255), 2.0),
                               (82, (26, 104, 166, 255), 4.0)):
        for x in range(206):
            top = base + 3.5 * math.sin(2 * math.pi * x / 36.0 + phase)
            draw.line([(x, top), (x, 91)], fill=color)
            draw.line([(x, top), (x, top + 1)], fill=(246, 253, 255, 255))
    for x, y in ((36, 22), (164, 16), (150, 30)):
        draw.line([(x - 6, y - 2), (x - 3, y - 4), (x, y), (x + 3, y - 4), (x + 6, y - 2)], fill=WHITE, width=2)
    return image


def poster_cone():
    """The picture of a billboard: an ice-cream cone of three scoops with a cherry, in a burst of rays, on pink."""
    image = Image.new("RGBA", (206, 92), (255, 140, 186, 255))
    draw = ImageDraw.Draw(image)
    for index in range(0, 16, 2):
        first, second = math.radians(index * 22.5 + 8), math.radians(index * 22.5 + 30.5)
        draw.polygon([(103, 50), (103 + 240 * math.cos(first), 50 + 240 * math.sin(first)),
                      (103 + 240 * math.cos(second), 50 + 240 * math.sin(second))], fill=(255, 168, 204, 255))
    cone = [(103, 90), (86, 50), (120, 50)]
    mask = Image.new("L", image.size, 0)
    ImageDraw.Draw(mask).polygon(cone, fill=255)
    waffle = Image.new("RGBA", image.size, (232, 170, 96, 255))
    lines = ImageDraw.Draw(waffle)
    for offset in range(-100, 320, 7):
        lines.line([(offset, 40), (offset + 60, 100)], fill=(190, 122, 66, 255))
        lines.line([(offset, 40), (offset - 60, 100)], fill=(190, 122, 66, 255))
    lines.polygon([(103, 90), (112, 68), (120, 50), (116, 50)], fill=(206, 140, 78, 255))
    image.paste(waffle, (0, 0), mask)
    draw.line([(86, 50), (103, 90), (120, 50)], fill=(150, 90, 50, 255))
    for x, y, color, light, dark in ((91, 42, (255, 110, 150, 255), (255, 178, 200, 255), (214, 70, 120, 255)),
                                     (115, 42, (255, 240, 198, 255), (255, 253, 236, 255), (226, 196, 140, 255)),
                                     (103, 26, (128, 226, 188, 255), (200, 248, 224, 255), (80, 180, 150, 255))):
        draw.ellipse([x - 14, y - 14, x + 14, y + 14], fill=dark)
        draw.ellipse([x - 14, y - 14, x + 12, y + 12], fill=color)
        draw.ellipse([x - 10, y - 11, x - 1, y - 3], fill=light)
        for drip in (-8, 0, 7):
            draw.ellipse([x + drip - 3, y + 9, x + drip + 3, y + 17 + (drip % 3)], fill=color)
    draw.line([(105, 11), (110, 3), (114, 2)], fill=(90, 60, 40, 255), width=2)
    draw.ellipse([99, 7, 109, 17], fill=(206, 30, 56, 255))
    draw.ellipse([99, 7, 107, 15], fill=(236, 52, 70, 255))
    draw.rectangle([101, 9, 102, 10], fill=(255, 200, 200, 255))
    for x, y, size in ((38, 24, 7), (170, 30, 6), (154, 70, 5), (50, 70, 5), (22, 50, 3), (186, 56, 3)):
        waist = size * 0.28
        draw.polygon([(x, y - size), (x + waist, y - waist), (x + size, y), (x + waist, y + waist), (x, y + size),
                      (x - waist, y + waist), (x - size, y), (x - waist, y - waist)], fill=(255, 250, 240, 255))
    return image


def billboard(poster):
    """A billboard on two steel legs with their braces and a walkway, three lamps over its picture in a pale frame."""
    cell = Lit(224, 160, DAY, None)
    leg = (104, 112, 134, 255)
    draw = cell.part(depth=1.5, cast=0, shift=-1)
    limb(draw, [(52, 114), (171, 152)], 3, 3, leg)
    limb(draw, [(171, 114), (52, 152)], 3, 3, leg)
    draw = cell.part(depth=2, cast=0)
    for left in (46, 168):
        draw.rectangle([left, 106, left + 9, 158], fill=leg)
        draw.rectangle([left - 4, 154, left + 13, 158], fill=leg)
    draw = cell.part(depth=2, cast=2)
    draw.rectangle([6, 107, 217, 113], fill=(72, 78, 100, 255))
    draw = cell.part(depth=1.5, cast=1)
    for x in (56, 111, 166):
        draw.polygon([(x - 5, 1), (x + 6, 1), (x + 4, 7), (x - 3, 7)], fill=(58, 60, 78, 255))
    draw = cell.part(depth=3, cast=0)
    draw.rounded_rectangle([3, 6, 220, 107], radius=3, fill=(240, 232, 212, 255))
    cell.stamp(poster, kind="flat", offset=(9, 11))
    draw = cell.flat()
    draw.line([(9, 11), (214, 11)], fill=(120, 110, 104, 255))
    draw.line([(9, 11), (9, 102)], fill=(120, 110, 104, 255))
    for x in (56, 111, 166):
        draw.rectangle([x - 2, 7, x + 3, 8], fill=(255, 250, 210, 255))
    return standing(cell, 78)


def cactus():
    """A saguaro: a ribbed column with two bent arms, spines along its ribs, flowers on its heads, in the light of
    the sunset."""
    cell = Lit(72, 128, SUNSET, None)
    draw = cell.part(depth=5, cast=0)
    limb(draw, [(29, 84), (15, 84), (12, 80), (12, 52)], 11, 11, CACTUS)
    draw = cell.part(depth=5, cast=0)
    limb(draw, [(42, 66), (57, 66), (60, 62), (60, 36)], 11, 11, CACTUS)
    draw = cell.part(depth=8, cast=2)
    draw.rounded_rectangle([27, 12, 44, 130], radius=8, fill=CACTUS)
    trim(cell, draw)
    layer, draw = marks(cell)
    for x in (31, 36, 40):
        draw.line([(x, 16), (x, 126)], fill=CACTUS_DARK)
    for x, top, bottom in ((10, 54, 80), (14, 52, 82), (58, 38, 62), (62, 36, 64)):
        draw.line([(x, top), (x, bottom)], fill=CACTUS_DARK)
    draw.line([(16, 82), (27, 82)], fill=CACTUS_DARK)
    draw.line([(45, 64), (56, 64)], fill=CACTUS_DARK)
    inside(cell, layer)
    draw = cell.flat()
    for x, top, bottom in ((29, 18, 124), (34, 15, 126), (38, 17, 124), (42, 20, 122), (12, 54, 80), (60, 38, 62)):
        for y in range(top + (x % 3) * 2, bottom, 7):
            draw.point((x, y), fill=(250, 236, 190, 255))
    for x, y in ((35, 10), (60, 29), (12, 45)):
        draw.ellipse([x - 3, y - 2, x + 3, y + 3], fill=(255, 150, 170, 255))
        draw.rectangle([x - 1, y - 1, x, y], fill=(255, 236, 200, 255))
    draw = cell.part(depth=2, cast=0)
    draw.ellipse([17, 120, 55, 132], fill=SANDSTONE)
    draw.ellipse([50, 121, 60, 130], fill=SANDSTONE_DEEP)
    trim(cell, draw)
    return standing(cell, 24, outline=(46, 22, 44, 255))


def strata(cell, bands, seed):
    """Lays the layers of a sandstone on what is drawn: bands of color by height, their limits uneven. bands: (the
    first row of the band, its color), from the top."""
    cell.commit()
    rng = random.Random(seed)
    phases = [rng.uniform(0, 6.28) for _ in bands]
    layer = Image.new("RGBA", (cell.width, cell.height), CLEAR)
    pixels, base = layer.load(), cell.base.load()
    for y in range(cell.height):
        for x in range(cell.width):
            if not base[x, y][3]:
                continue
            color = None
            for (start, band), phase in zip(bands, phases):
                if y >= start + 1.6 * math.sin(x * 0.11 + phase) + 0.8 * math.sin(x * 0.37 + 2 * phase):
                    color = band
            if color is not None:
                pixels[x, y] = color
    cell.stamp(layer, kind="paint")


def crags(cell, rng, count, box, length):
    """Cuts cracks down a rock face: a dark line, the edge at its right catching the light."""
    cell.commit()
    base = cell.base.load()
    left, top, right, bottom = box
    for _ in range(count):
        x, y = rng.randint(left, right), rng.randint(top, bottom)
        dark, lit = [], []
        for _ in range(rng.randint(length // 2, length)):
            if not (0 < x < cell.width - 1 and y < cell.height and base[x, y][3]):
                break
            dark.append((x, y))
            lit.append((x + 1, y))
            y += 1
            x += rng.choice((-1, 0, 0, 0, 1))
        cell.shift(lit, 1)
        cell.shift(dark, -2)


def rock():
    """A boulder of red sandstone: a lit shoulder, a shaded side, layers and cracks, pebbles at its foot."""
    cell = Lit(96, 64, SUNSET, None)
    rng = random.Random(61)
    draw = cell.part(depth=11, cast=0)
    draw.polygon([(4, 62), (2, 50), (7, 37), (13, 26), (24, 15), (37, 8), (52, 5), (63, 11), (69, 9), (78, 20),
                  (83, 36), (86, 52), (84, 62)], fill=SANDSTONE)
    strata(cell, ((0, SANDSTONE_PALE), (21, SANDSTONE), (31, SANDSTONE_DEEP), (35, SANDSTONE), (47, SANDSTONE_DEEP),
                  (50, SANDSTONE_DARK), (54, SANDSTONE)), 62)
    face = Image.new("L", (96, 64), 0)
    ImageDraw.Draw(face).polygon([(16, 26), (27, 15), (44, 8), (58, 13), (48, 27), (30, 33)], fill=255)
    ImageDraw.Draw(face).polygon([(56, 30), (78, 22), (88, 62), (64, 62)], fill=128)
    shape = face.load()
    tone(cell, 1, lambda x, y: shape[x, y] == 255)
    tone(cell, -1, lambda x, y: shape[x, y] == 128)
    crags(cell, rng, 5, (12, 14, 74, 36), 18)
    draw = cell.part(depth=6, cast=0)
    draw.polygon([(62, 62), (64, 47), (72, 39), (84, 38), (91, 46), (94, 62)], fill=SANDSTONE)
    trim(cell, draw)
    strata(cell, ((0, SANDSTONE_PALE), (44, SANDSTONE), (52, SANDSTONE_DEEP), (56, SANDSTONE)), 64)
    cell.grain(63, 0.08, down=3, up=2)
    for box in ((1, 54, 13, 64), (38, 57, 50, 65)):
        draw = cell.part(depth=3, cast=0)
        draw.ellipse(box, fill=SANDSTONE_DEEP)
        trim(cell, draw)
    return standing(cell, 46, outline=(46, 22, 44, 255))


def butte():
    """A pillar of sandstone, 8 meters high: a cap rock over a column cut in ledges, its layers of pale, orange and
    deep red stone, cracks down its face, a slope of fallen rock and dry bushes at its foot."""
    cell = Lit(192, 256, SUNSET, None)
    rng = random.Random(71)
    profile = ((6, 72, 120), (12, 66, 126), (30, 62, 130), (35, 72, 121), (88, 67, 126), (94, 58, 134),
               (150, 52, 140), (157, 42, 150), (202, 36, 156), (210, 24, 168), (254, 4, 188))
    left, right = [], []
    for (y0, l0, r0), (y1, l1, r1) in zip(profile, profile[1:]):
        for step in range(0, y1 - y0, 6):
            t = step / float(y1 - y0)
            jag = 0 if step == 0 else 1
            left.append((l0 + (l1 - l0) * t + jag * rng.uniform(-2.5, 2.5), y0 + step))
            right.append((r0 + (r1 - r0) * t + jag * rng.uniform(-2.5, 2.5), y0 + step))
    left.append((4, 254))
    right.append((188, 254))
    draw = cell.part(depth=18, cast=0)
    draw.polygon(left + right[::-1], fill=SANDSTONE)
    strata(cell, ((0, SANDSTONE_PALE), (14, SANDSTONE), (27, SANDSTONE_DEEP), (33, SANDSTONE), (52, SANDSTONE_PALE),
                  (58, SANDSTONE), (84, SANDSTONE_DEEP), (93, SANDSTONE_DARK), (97, SANDSTONE), (120, SANDSTONE_PALE),
                  (128, SANDSTONE), (146, SANDSTONE_DEEP), (156, SANDSTONE_DARK), (160, SANDSTONE),
                  (186, SANDSTONE_DEEP), (192, SANDSTONE), (206, SANDSTONE_PALE), (214, SANDSTONE)), 72)
    tone(cell, -1, lambda x, y: x > 108 + (y - 128) * 0.12 and y < 206)
    tone(cell, -1, lambda x, y: 30 <= y < 40 or 94 <= y < 100 or 157 <= y < 163)
    tone(cell, 1, lambda x, y: x < 84 - (y - 128) * 0.1 and (36 < y < 90 or 100 < y < 150 or 163 < y < 204)
         and (x + y // 7) % 9 < 5)
    crags(cell, rng, 16, (60, 36, 138, 200), 44)
    cell.grain(73, 0.07, down=3, up=2)
    for x, y, radius in ((20, 246, 12), (52, 240, 16), (150, 242, 15), (174, 248, 10), (96, 248, 9), (122, 250, 8)):
        draw = cell.part(depth=radius * 0.5, cast=1)
        draw.polygon([(x - radius, y + radius * 0.6), (x - radius * 0.7, y - radius * 0.3),
                      (x - radius * 0.1, y - radius * 0.7), (x + radius * 0.7, y - radius * 0.4),
                      (x + radius, y + radius * 0.6)], fill=SANDSTONE)
        trim(cell, draw)
    for x in (36, 136):
        draw = cell.part(depth=3, cast=0)
        for dx, dy, radius in ((0, 0, 7), (-7, 3, 5), (7, 2, 6)):
            draw.ellipse([x + dx - radius, 247 + dy - radius, x + dx + radius, 247 + dy + radius],
                         fill=(122, 122, 70, 255))
        trim(cell, draw)
    cell.grain(74, 0.05, down=2, up=1, box=(0, 236, 192, 256))
    return standing(cell, 92, outline=(46, 22, 44, 255))


def dead_tree():
    """A bare, twisted tree: a leaning trunk with a hollow, forked branches down to twigs, a broken stub, roots."""
    cell = Lit(112, 144, SUNSET, None)
    draw = cell.part(depth=4, cast=0)
    for points, start, end in (
            ([(55, 142), (48, 112), (64, 92), (56, 64)], 15, 9),
            ([(57, 70), (40, 56), (30, 50), (18, 28)], 7.5, 2), ([(34, 50), (24, 53), (12, 46)], 3.5, 1.5),
            ([(25, 39), (30, 27), (25, 13)], 3, 1), ([(16, 26), (10, 22), (7, 14)], 2, 1),
            ([(56, 66), (62, 44), (75, 36), (81, 10)], 7.5, 2), ([(70, 39), (85, 37), (96, 24)], 3.5, 1.2),
            ([(78, 24), (69, 15), (71, 5)], 2.6, 1), ([(90, 31), (99, 32), (104, 26)], 2, 1),
            ([(60, 86), (78, 76), (90, 72), (103, 54)], 5.5, 1.5), ([(88, 72), (98, 77), (107, 73)], 2.6, 1),
            ([(97, 62), (95, 52), (99, 45)], 2, 1), ([(52, 104), (40, 96), (33, 98)], 4.5, 2.5)):
        limb(draw, bezier(points, 18), start, end, BARK)
    draw.polygon([(40, 142), (47, 126), (64, 126), (72, 142)], fill=BARK)
    draw.polygon([(30, 142), (44, 134), (48, 142)], fill=BARK)
    draw.polygon([(64, 142), (70, 134), (84, 142)], fill=BARK)
    trim(cell, draw)
    layer, draw = marks(cell)
    for offset in (-4, -1, 3):
        draw.line([(x + offset, y) for x, y in bezier([(55, 138), (48, 112), (64, 92), (56, 68)], 14)], fill=BARK_DARK)
    draw.line([(34, 98), (37, 97)], fill=BARK_DARK)
    inside(cell, layer)
    draw = cell.flat()
    draw.ellipse([52, 101, 59, 111], fill=(46, 30, 44, 255))
    draw.arc([51, 100, 60, 112], 200, 330, fill=(206, 160, 130, 255))
    draw.ellipse([31, 95, 35, 100], fill=(206, 160, 130, 255))
    return standing(cell, 30, outline=(46, 22, 44, 255))


def lamp(side):
    """A street lamp, 7 meters high: a post on a pedestal at the middle of the image, an arm reaching toward the road
    (to the right for the left side of the road, side 1), its head lit warm yellow."""
    cell = Lit(64, 224, NIGHT, None)
    draw = cell.part(depth=2, cast=0)
    limb(draw, bezier([(31.5, 28), (31.5, 6), (31.5 + side * 8, 3), (31.5 + side * 21, 7)], 14), 3, 2.5, IRON)
    draw = cell.part(depth=2, cast=0)
    draw.polygon([(29, 206), (30, 22), (33, 22), (34, 206)], fill=IRON)
    draw = cell.part(depth=3, cast=1)
    draw.polygon([(24, 222), (25, 210), (28, 204), (35, 204), (38, 210), (39, 222)], fill=IRON)
    draw.rectangle([27, 196, 36, 201], fill=IRON)
    draw.rectangle([28, 120, 35, 123], fill=IRON)
    draw.rectangle([28, 28, 35, 31], fill=IRON)
    trim(cell, draw)
    head = 31.5 + side * 21
    draw = cell.part(depth=2, cast=0)
    draw.polygon([(head - side * 10, 5), (head + side * 8, 4), (head + side * 10, 9), (head + side * 9, 12),
                  (head - side * 9, 12)], fill=IRON_DARK)
    draw = cell.flat()
    draw.polygon([(head - 8, 12), (head + 8, 12), (head + 6, 16), (head - 6, 16)], fill=LAMP)
    draw.polygon([(head - 5, 12), (head + 5, 12), (head + 3, 15), (head - 3, 15)], fill=(255, 252, 226, 255))
    draw.line([(head - side * 13, 8), (head - side * 18, 7)], fill=LAMP_WARM)
    draw.line([(30, 34), (30, 60)], fill=(120, 110, 110, 255))
    return standing(cell, 12, 60, NIGHT_OUTLINE)


def lit_window(draw, box, kind, bars=(1, 1)):
    """A window at night: lit warm behind its curtains (1), lit pale blue by a screen (2) or dark with a glint of
    the moon (0); bars: the number of its upright and level bars."""
    left, top, right, bottom = box
    if kind == 0:
        draw.rectangle(box, fill=WINDOW_DARK)
        draw.line([(left + 1, bottom - 2), (left + (right - left) // 2, top + 1)], fill=(52, 62, 110, 255))
    else:
        glow_color, pale = (WINDOW, WINDOW_PALE) if kind == 1 else ((120, 214, 236, 255), (200, 244, 250, 255))
        draw.rectangle(box, fill=glow_color)
        draw.rectangle([left, top, right, top + (bottom - top) // 3], fill=pale)
        if kind == 1 and right - left >= 10:
            shade = (240, 156, 84, 255)
            draw.polygon([(left, top), (left + (right - left) * 0.3, top), (left, bottom)], fill=shade)
            draw.polygon([(right, top), (right - (right - left) * 0.3, top), (right, bottom)], fill=shade)
    frame = (30, 26, 52, 255)
    for index in range(1, bars[0] + 1):
        x = left + (right - left) * index // (bars[0] + 1)
        draw.line([(x, top), (x, bottom)], fill=frame)
    for index in range(1, bars[1] + 1):
        y = top + (bottom - top) * index // (bars[1] + 1)
        draw.line([(left, y), (right, y)], fill=frame)
    draw.rectangle(box, outline=frame)


def house():
    """A house of the harbor at night: dark walls under a tiled roof with a chimney and a dormer, lit windows with
    shutters, a door under a lantern, a shop window under a striped awning, a flower box and a barrel."""
    cell = Lit(224, 192, NIGHT, None)
    rng = random.Random(81)
    stone = (92, 92, 142, 255)
    draw = cell.part(depth=3, cast=0)
    draw.rectangle([14, 72, 209, 190], fill=WALL)
    trim(cell, draw)
    layer, draw = marks(cell)
    for _ in range(46):
        x, y = rng.randint(18, 200), rng.randint(78, 176)
        draw.line([(x, y), (x + rng.randint(3, 7), y)], fill=WALL_DARK)
    # The light of the windows and of the lantern on the wall.
    for box in ((26, 86, 64, 124), (160, 86, 198, 124), (20, 130, 90, 180), (142, 134, 196, 174)):
        draw.rounded_rectangle(box, radius=5, fill=(104, 88, 132, 255))
    draw.ellipse([124, 128, 150, 160], fill=(118, 96, 128, 255))
    inside(cell, layer)
    draw = cell.part(depth=2, cast=0)
    draw.rectangle([12, 178, 211, 190], fill=WALL_DARK)
    draw.rectangle([92, 185, 132, 190], fill=stone)
    trim(cell, draw)
    draw = cell.part(depth=2, cast=1)
    draw.rectangle([160, 8, 177, 40], fill=stone)
    draw.rectangle([157, 5, 180, 10], fill=stone)
    draw = cell.part(depth=4, cast=4)
    draw.polygon([(3, 78), (27, 32), (196, 32), (220, 78)], fill=ROOF)
    layer, draw = marks(cell)
    for row, y in enumerate(range(38, 78, 6)):
        draw.line([(0, y), (223, y)], fill=(70, 34, 66, 255))
        for x in range(4 + (row % 2) * 5, 222, 10):
            draw.line([(x, y - 5), (x, y)], fill=(70, 34, 66, 255))
    inside(cell, layer)
    draw = cell.part(depth=2, cast=1)
    draw.rectangle([25, 28, 198, 33], fill=ROOF)
    draw = cell.part(depth=2, cast=1)
    draw.polygon([(94, 64), (94, 46), (112, 34), (130, 46), (130, 64)], fill=WALL)
    draw = cell.part(depth=2, cast=2)
    draw.polygon([(89, 48), (112, 29), (135, 48), (131, 51), (112, 36), (93, 51)], fill=ROOF)
    # The windows of the floor, between their shutters, over their sills.
    for index, left in enumerate((30, 97, 164)):
        draw = cell.part(depth=1.5, cast=1)
        draw.rectangle([left - 9, 90, left - 2, 120], fill=(40, 92, 104, 255))
        draw.rectangle([left + 32, 90, left + 39, 120], fill=(40, 92, 104, 255))
        draw.rectangle([left - 3, 121, left + 33, 123], fill=stone)
        layer, draw = marks(cell)
        for y in range(93, 120, 4):
            draw.line([(left - 8, y), (left - 3, y)], fill=(26, 62, 80, 255))
            draw.line([(left + 33, y), (left + 38, y)], fill=(26, 62, 80, 255))
        inside(cell, layer)
        draw = cell.flat()
        lit_window(draw, [left, 90, left + 30, 120], (1, 0, 1)[index], (1, 1))
    draw = cell.flat()
    lit_window(draw, [102, 46, 122, 60], 1, (1, 0))
    # The door, its fanlight and its lantern; the shop window under its awning; the window with its flower box.
    draw = cell.part(depth=2, cast=0)
    draw.rectangle([96, 124, 128, 186], fill=stone)
    draw = cell.part(depth=2, cast=0)
    draw.rectangle([100, 136, 124, 186], fill=(38, 112, 116, 255))
    layer, draw = marks(cell)
    for box in ((103, 140, 111, 158), (113, 140, 121, 158), (103, 162, 111, 182), (113, 162, 121, 182)):
        draw.rectangle(box, outline=(22, 72, 86, 255))
    inside(cell, layer)
    draw = cell.flat()
    lit_window(draw, [100, 127, 124, 133], 1, (2, 0))
    draw.rectangle([120, 160, 121, 162], fill=LAMP)
    draw.line([(132, 138), (137, 138)], fill=(30, 26, 52, 255))
    draw.rectangle([135, 139, 139, 146], fill=LAMP)
    draw.rectangle([136, 140, 138, 144], fill=(255, 252, 226, 255))
    draw.line([(134, 147), (140, 147)], fill=(30, 26, 52, 255))
    draw = cell.part(depth=2, cast=0)
    draw.rectangle([24, 140, 86, 176], fill=stone)
    draw = cell.flat()
    lit_window(draw, [27, 143, 83, 173], 1, (2, 0))
    for x, tall, wide in ((32, 12, 4), (39, 8, 5), (50, 14, 4), (58, 9, 6), (68, 12, 4), (75, 7, 5)):
        draw.rectangle([x, 172 - tall, x + wide, 172], fill=(198, 120, 70, 255))
        draw.rectangle([x + 1, 172 - tall - 3, x + wide - 1, 172 - tall], fill=(170, 96, 60, 255))
    draw.line([(27, 160), (83, 160)], fill=(150, 90, 60, 255))
    draw = cell.part(depth=3, cast=4)
    draw.polygon([(22, 124), (88, 124), (94, 140), (16, 140)], fill=(170, 62, 90, 255))
    for x in range(16, 94, 13):
        draw.ellipse([x, 137, x + 12, 145], fill=(170, 62, 90, 255))
    cloth = cell.layer().getchannel("A")
    layer, draw = marks(cell)
    for index in range(0, 6, 2):
        left, right = 22 + index * 11, 22 + (index + 1) * 11
        draw.polygon([(left, 124), (right, 124), (16 + (index + 1) * 13 - 1, 146), (16 + index * 13, 146)],
                     fill=(206, 196, 196, 255))
    layer.putalpha(ImageChops.multiply(layer.getchannel("A"), cloth))
    cell.stamp(layer, kind="paint")
    draw = cell.part(depth=2, cast=0)
    draw.rectangle([146, 138, 192, 170], fill=stone)
    draw = cell.flat()
    lit_window(draw, [149, 141, 189, 167], 2, (1, 1))
    draw = cell.part(depth=2, cast=1)
    draw.rectangle([144, 170, 194, 177], fill=(110, 66, 70, 255))
    draw = cell.part(depth=2, cast=0)
    for x in range(148, 192, 7):
        draw.ellipse([x - 4, 163, x + 4, 171], fill=(44, 110, 84, 255))
    draw = cell.flat()
    for index, x in enumerate(range(148, 192, 7)):
        draw.rectangle([x - 1, 164, x, 165], fill=(PINK, YELLOW, (255, 250, 240, 255))[index % 3])
    draw = cell.part(depth=4, cast=0)
    draw.rounded_rectangle([196, 162, 214, 190], radius=4, fill=(100, 72, 70, 255))
    trim(cell, draw)
    layer, draw = marks(cell)
    for y in (168, 182):
        draw.line([(196, y), (214, y)], fill=(54, 60, 92, 255))
    inside(cell, layer)
    return standing(cell, 104, 60, NIGHT_OUTLINE)


def anchor(draw, x, y, color, width):
    """The pictogram of an anchor, 34 pixels high from its ring down."""
    draw.ellipse([x - 4, y, x + 4, y + 8], outline=color, width=width)
    draw.line([(x, y + 8), (x, y + 34)], fill=color, width=width)
    draw.line([(x - 9, y + 13), (x + 9, y + 13)], fill=color, width=width)
    draw.arc([x - 13, y + 10, x + 13, y + 34], 0, 180, fill=color, width=width)
    for sign in (1, -1):
        draw.polygon([(x + sign * 16, y + 17), (x + sign * 9, y + 22), (x + sign * 15, y + 26)], fill=color)


def tower():
    """A tall building at night: rows of windows, some lit, a shaded side, a door of glass under a canopy, a tank and
    a mast with a red light on its roof, and a sign of light on its front: an anchor."""
    cell = Lit(160, 256, NIGHT, None)
    rng = random.Random(91)
    front, stone = (64, 68, 122, 255), (98, 100, 152, 255)
    draw = cell.flat()
    draw.line([(40, 2), (40, 28)], fill=(40, 44, 80, 255))
    draw.line([(37, 10), (43, 10)], fill=(40, 44, 80, 255))
    draw.rectangle([39, 1, 41, 3], fill=WARNING)
    for x in (86, 108):
        draw.line([(x, 20), (x, 28)], fill=(40, 44, 80, 255), width=2)
    draw = cell.part(depth=5, cast=0)
    draw.rectangle([84, 9, 111, 22], fill=(112, 84, 86, 255))
    layer, draw = marks(cell)
    for y in (13, 18):
        draw.line([(84, y), (111, y)], fill=(54, 60, 92, 255))
    inside(cell, layer)
    draw = cell.part(depth=2, cast=1)
    draw.polygon([(81, 9), (97, 2), (99, 2), (114, 9)], fill=(76, 70, 110, 255))
    draw = cell.part(depth=2, cast=0)
    draw.rectangle([50, 18, 68, 28], fill=IRON)
    draw = cell.part(depth=2, cast=0, shift=-1)
    draw.polygon([(137, 30), (151, 37), (151, 254), (137, 254)], fill=front)
    trim(cell, draw)
    draw = cell.part(depth=3, cast=0)
    draw.rectangle([15, 30, 137, 254], fill=front)
    trim(cell, draw)
    layer, draw = marks(cell)
    for x in (41, 64, 87, 110):
        draw.line([(x, 36), (x, 210)], fill=(50, 54, 104, 255))
    inside(cell, layer)
    draw = cell.part(depth=2, cast=2)
    draw.rectangle([11, 26, 141, 33], fill=stone)
    sign_box = (54, 104, 100, 174)
    for row in range(7):
        for column in range(5):
            left, top = 21 + column * 23, 42 + row * 25
            if left + 14 > sign_box[0] and left < sign_box[2] and top + 16 > sign_box[1] and top < sign_box[3]:
                continue
            pick = rng.random()
            draw = cell.flat()
            lit_window(draw, [left, top, left + 14, top + 16], 1 if pick < 0.46 else (2 if pick < 0.58 else 0), (1, 0))
            draw.line([(left - 1, top + 18), (left + 15, top + 18)], fill=stone)
    draw = cell.flat()
    for row in range(8):
        if rng.random() < 0.5:
            draw.rectangle([142, 48 + row * 25, 146, 60 + row * 25], fill=(214, 170, 96, 255))
        else:
            draw.rectangle([142, 48 + row * 25, 146, 60 + row * 25], fill=WINDOW_DARK)
    # The door and the shop fronts of the street.
    lit_window(draw, [21, 222, 47, 246], 1, (1, 0))
    lit_window(draw, [105, 222, 131, 246], 2, (1, 0))
    lit_window(draw, [58, 224, 94, 252], 1, (1, 0))
    draw.rectangle([74, 236, 78, 240], fill=(30, 26, 52, 255))
    draw = cell.part(depth=2, cast=3)
    draw.polygon([(50, 214), (102, 214), (106, 222), (46, 222)], fill=(170, 62, 90, 255))
    # The sign: a dark board, an anchor of pink light in a ring of blue light.
    draw = cell.part(depth=2, cast=3)
    draw.rounded_rectangle([sign_box[0], sign_box[1], sign_box[2], sign_box[3]], radius=4, fill=(20, 22, 52, 255))
    draw = cell.flat()
    draw.rounded_rectangle([sign_box[0] + 3, sign_box[1] + 3, sign_box[2] - 3, sign_box[3] - 3], radius=3,
                           outline=(46, 120, 170, 255), width=3)
    draw.rounded_rectangle([sign_box[0] + 4, sign_box[1] + 4, sign_box[2] - 4, sign_box[3] - 4], radius=2, outline=NEON)
    anchor(draw, 77, 120, (150, 50, 124, 255), 4)
    anchor(draw, 77, 120, NEON_PINK, 2)
    draw.line([(77, 130), (77, 152)], fill=(255, 226, 244, 255))
    return standing(cell, 72, 60, NIGHT_OUTLINE, 3)


def crane():
    """A crane of the harbor in dark steel, lit along its edges by the moon: a portal on its trucks, a machine house
    with a lit cab, a boom of lattice with its stays, a hook carrying a crate, and two red warning lights."""
    cell = Lit(256, 256, NIGHT, None)
    stay = (58, 74, 118, 255)
    draw = cell.flat()
    for points in ([(128, 50), (246, 20)], [(128, 50), (76, 110)], [(244, 22), (244, 150)]):
        draw.line(points, fill=stay)
    draw = cell.part(depth=2, cast=0, shift=-1)
    limb(draw, [(92, 246), (112, 152)], 3, 3, IRON)
    limb(draw, [(164, 246), (144, 152)], 3, 3, IRON)
    limb(draw, [(86, 214), (150, 160)], 2, 2, IRON)
    limb(draw, [(170, 214), (106, 160)], 2, 2, IRON)
    draw = cell.part(depth=2, cast=0)
    limb(draw, [(76, 246), (100, 152)], 6, 5, IRON)
    limb(draw, [(180, 246), (156, 152)], 6, 5, IRON)
    limb(draw, [(82, 222), (174, 222)], 3, 3, IRON)
    draw.rectangle([94, 146, 162, 158], fill=IRON)
    draw.rectangle([112, 140, 144, 146], fill=IRON)
    draw = cell.part(depth=2, cast=0)
    for left in (60, 164):
        draw.rounded_rectangle([left, 243, left + 32, 254], radius=2, fill=IRON)
    # The boom: two chords that meet at its head, laced; the frame that holds its stays; the counterweight.
    draw = cell.part(depth=1.5, cast=0)
    lower, upper, tip = (170, 112), (162, 98), (246, 20)
    limb(draw, [upper, tip], 3, 2, IRON)
    limb(draw, [lower, (246, 25)], 3, 2, IRON)
    for index in range(10):
        first, second = index / 10.0, (index + 0.5) / 10.0
        a = (upper[0] + (tip[0] - upper[0]) * first, upper[1] + (tip[1] - upper[1]) * first)
        b = (lower[0] + (tip[0] - lower[0]) * second, lower[1] + (25 - lower[1]) * second)
        c = (upper[0] + (tip[0] - upper[0]) * (first + 0.1), upper[1] + (tip[1] - upper[1]) * (first + 0.1))
        draw.line([a, b, c], fill=IRON)
    limb(draw, [(104, 106), (128, 50)], 3, 3, IRON)
    limb(draw, [(152, 106), (128, 50)], 3, 3, IRON)
    limb(draw, [(114, 82), (142, 82)], 2, 2, IRON)
    draw = cell.part(depth=3, cast=2)
    draw.rectangle([62, 106, 92, 134], fill=IRON_DARK)
    draw = cell.part(depth=3, cast=2)
    draw.rectangle([88, 102, 164, 140], fill=IRON)
    draw.polygon([(86, 104), (126, 96), (166, 104)], fill=IRON)
    draw.rectangle([156, 110, 180, 136], fill=IRON)
    layer, draw = marks(cell)
    for x in range(96, 150, 8):
        draw.line([(x, 108), (x, 138)], fill=IRON_DARK)
    for y in (112, 120, 128):
        draw.line([(63, y), (91, y)], fill=(18, 24, 50, 255))
    inside(cell, layer)
    draw = cell.flat()
    lit_window(draw, [162, 114, 176, 126], 1, (1, 0))
    draw.rectangle([120, 118, 128, 138], fill=IRON_DARK)
    for y in range(160, 240, 6):
        draw.line([(121, y), (127, y)], fill=stay)
    draw.line([(121, 158), (121, 242)], fill=stay)
    draw.line([(127, 158), (127, 242)], fill=stay)
    for left in (60, 164):
        for x in (left + 5, left + 14, left + 23):
            draw.ellipse([x, 248, x + 5, 254], fill=(14, 16, 36, 255))
    # The load: a hook block, its slings and a crate.
    draw = cell.part(depth=2, cast=0)
    draw.rectangle([240, 150, 248, 160], fill=IRON)
    draw = cell.flat()
    draw.line([(244, 160), (228, 174)], fill=stay)
    draw.line([(244, 160), (252, 174)], fill=stay)
    draw = cell.part(depth=3, cast=0)
    draw.rectangle([224, 174, 253, 192], fill=(150, 76, 70, 255))
    layer, draw = marks(cell)
    for x in range(228, 252, 5):
        draw.line([(x, 175), (x, 191)], fill=(104, 48, 56, 255))
    inside(cell, layer)
    draw = cell.flat()
    for x, y in ((128, 46), (246, 16)):
        draw.rectangle([x - 2, y - 2, x + 2, y + 2], fill=(150, 34, 60, 255))
        draw.rectangle([x - 1, y - 1, x + 1, y + 1], fill=WARNING)
        draw.point((x, y), fill=(255, 200, 180, 255))
    return standing(cell, 70, 56, NIGHT_OUTLINE)


def bollard():
    """A mooring bollard of dark iron with a pale band, on its plate."""
    cell = Lit(32, 40, NIGHT, None)
    draw = cell.part(depth=2, cast=0)
    draw.ellipse([4, 31, 27, 40], fill=IRON_DARK)
    trim(cell, draw)
    draw = cell.part(depth=4, cast=1)
    draw.polygon([(10, 35), (12, 13), (19, 13), (21, 35)], fill=IRON)
    layer, draw = marks(cell)
    draw.rectangle([8, 21, 23, 25], fill=(214, 212, 184, 255))
    inside(cell, layer)
    draw = cell.part(depth=4, cast=2)
    draw.ellipse([5, 3, 26, 16], fill=IRON)
    return standing(cell, 14, 60, NIGHT_OUTLINE)


def little_flag(draw, x, y, direction):
    """A small checkered flag on its staff, flying to the left (-1) or to the right (1) of its head at (x, y)."""
    for column in range(6):
        for row in range(4):
            left = x + direction * column * 4 - (4 if direction < 0 else 0)
            top = y + row * 4 + (column // 2)
            draw.rectangle([left, top, left + 3, top + 3],
                           fill=(244, 244, 240, 255) if (column + row) % 2 else (28, 28, 38, 255))


def gantry(kind):
    """A gantry over the road, 15 meters wide: two banded posts on their footings, 14 meters apart, carrying a beam
    in a steel frame. start: a black and white checker and five round green lamps, lit; check: an orange beam with a
    white clock between plus signs; goal: a checker with two crossed checkered flags, and bunting under the beam."""
    cell = Lit(480, 208, DAY, None)
    paint, band = {"start": ((236, 238, 244, 255), (40, 40, 52, 255)),
                   "check": ((255, 150, 48, 255), (246, 244, 236, 255)),
                   "goal": ((226, 56, 52, 255), (246, 244, 236, 255))}[kind]
    for left in (8, 456):
        draw = cell.part(depth=3, cast=0)
        draw.rectangle([left, 40, left + 16, 200], fill=paint)
        layer, draw = marks(cell)
        for y in range(72, 200, 40):
            draw.polygon([(left, y), (left + 16, y - 8), (left + 16, y + 12), (left, y + 20)], fill=band)
        inside(cell, layer)
        draw = cell.part(depth=3, cast=0)
        draw.polygon([(left - 5, 206), (left - 3, 196), (left + 19, 196), (left + 21, 206)], fill=(176, 174, 180, 255))
        draw = cell.part(depth=2, cast=0)
        inner = left + 16 if left < 240 else left
        reach = 22 if left < 240 else -22
        draw.polygon([(inner, 54), (inner + reach, 54), (inner, 78)], fill=(70, 76, 98, 255))
    if kind == "goal":
        draw = cell.flat()
        line = [(26 + 428 * index / 30.0, 57 + 44 * (index / 30.0) * (1 - index / 30.0)) for index in range(31)]
        draw.line(line, fill=(60, 56, 70, 255))
        for index, (x, y) in enumerate(line[1:-1]):
            draw = cell.part(depth=1.5, cast=0)
            draw.polygon([(x - 6, y), (x + 6, y), (x, y + 13)],
                         fill=(RED, YELLOW, TEAL, (250, 248, 240, 255), PINK)[index % 5])
    draw = cell.part(depth=3, cast=3)
    draw.rectangle([1, 2, 478, 54], fill=(70, 76, 98, 255))
    panel = Image.new("RGBA", (472, 44), CLEAR)
    draw = ImageDraw.Draw(panel)
    if kind == "check":
        draw.rectangle([0, 0, 471, 43], fill=(255, 150, 48, 255))
        draw.rectangle([0, 0, 471, 5], fill=(255, 196, 104, 255))
        draw.rectangle([0, 38, 471, 43], fill=(216, 108, 36, 255))
        for stripe in range(-44, 44, 16):
            for offset in (stripe, 428 + stripe):
                draw.polygon([(offset, 43), (offset + 8, 43), (offset + 52, 0), (offset + 44, 0)],
                             fill=(40, 36, 46, 255))
        draw.rectangle([44, 0, 427, 43], fill=(255, 150, 48, 255))
        draw.rectangle([44, 0, 427, 5], fill=(255, 196, 104, 255))
        draw.rectangle([44, 38, 427, 43], fill=(216, 108, 36, 255))
        for x in (76, 124, 172, 300, 348, 396):
            draw.rectangle([x - 9, 19, x + 9, 25], fill=(120, 60, 30, 255))
            draw.rectangle([x - 3, 13, x + 3, 31], fill=(120, 60, 30, 255))
            draw.rectangle([x - 9, 18, x + 8, 23], fill=(255, 252, 240, 255))
            draw.rectangle([x - 3, 12, x + 2, 29], fill=(255, 252, 240, 255))
        draw.ellipse([236 - 21, 22 - 21, 236 + 21, 22 + 21], fill=(60, 40, 44, 255))
        draw.ellipse([236 - 18, 22 - 18, 236 + 18, 22 + 18], fill=(226, 224, 214, 255))
        draw.ellipse([236 - 18, 22 - 18, 236 + 16, 22 + 16], fill=(255, 253, 244, 255))
        for angle in range(0, 360, 30):
            x, y = 236 + 15 * math.cos(math.radians(angle)), 22 + 15 * math.sin(math.radians(angle))
            draw.rectangle([x - 1, y - 1, x, y], fill=(60, 40, 44, 255))
        draw.line([(236, 22), (236, 9)], fill=(60, 40, 44, 255), width=3)
        draw.line([(236, 22), (246, 27)], fill=(60, 40, 44, 255), width=3)
        draw.ellipse([233, 19, 239, 25], fill=(222, 56, 46, 255))
    else:
        for column in range(43):
            for row in range(4):
                draw.rectangle([column * 472 // 43, row * 11, (column + 1) * 472 // 43 - 1, row * 11 + 10],
                               fill=(244, 244, 240, 255) if (column + row) % 2 else (28, 28, 38, 255))
    cell.stamp(panel, kind="flat", offset=(4, 6))
    if kind == "start":
        draw = cell.part(depth=2, cast=2)
        draw.rounded_rectangle([172, 3, 307, 53], radius=5, fill=(40, 42, 58, 255))
        draw = cell.flat()
        for index in range(5):
            x = 196 + index * 22
            draw.ellipse([x - 10, 18, x + 10, 38], fill=(16, 84, 50, 255))
            draw.ellipse([x - 8, 20, x + 8, 36], fill=(44, 206, 96, 255))
            draw.ellipse([x - 8, 20, x + 6, 34], fill=(96, 255, 140, 255))
            draw.ellipse([x - 5, 22, x + 1, 28], fill=(226, 255, 226, 255))
    elif kind == "goal":
        draw = cell.part(depth=2, cast=2)
        draw.rounded_rectangle([190, 3, 289, 53], radius=5, fill=(30, 122, 132, 255))
        draw = cell.flat()
        draw.line([(222, 50), (252, 7)], fill=(240, 214, 150, 255), width=3)
        draw.line([(257, 50), (227, 7)], fill=(240, 214, 150, 255), width=3)
        little_flag(draw, 254, 7, 1)
        little_flag(draw, 226, 7, -1)
    return standing(cell, 0, 0)


def props():
    """The roadside objects, each an image at 32 pixels a meter, standing on the middle of its bottom edge."""
    return {
        "palm": palm(160, 224, 70, 70, 15), "palm-small": palm(96, 144, 50, 42, 10), "umbrella": umbrella(),
        "bush": bush(), "sign-left": sign(-1), "sign-right": sign(1), "billboard-a": billboard(poster_sun()),
        "billboard-b": billboard(poster_cone()), "cactus": cactus(), "rock": rock(), "butte": butte(),
        "dead-tree": dead_tree(), "lamp-left": lamp(1), "lamp-right": lamp(-1), "house": house(), "tower": tower(),
        "crane": crane(), "bollard": bollard(), "gantry-start": gantry("start"), "gantry-check": gantry("check"),
        "gantry-goal": gantry("goal")}


# --- The small images -------------------------------------------------------------------------------------------------

def glow():
    """A white radial glow, 64 by 64: opaque at its center, falling smoothly to nothing at its edge."""
    image = Image.new("RGBA", (64, 64), CLEAR)
    pixels = image.load()
    for y in range(64):
        for x in range(64):
            reach = clamp(1.0 - math.hypot(x - 31.5, y - 31.5) / 32.0)
            pixels[x, y] = (255, 255, 255, min(255, int(280 * reach * reach)))
    return image


def beam():
    """The light of the headlights on the road ahead, 256 by 96, white: a soft trapezoid, wide at the top (far) and
    narrower at the bottom (the car), two lobes that join, fading to nothing at every edge."""
    image = Image.new("RGBA", (256, 96), CLEAR)
    pixels = image.load()
    for y in range(96):
        depth = y / 95.0
        half = 126.0 - 52.0 * depth
        rise = clamp(depth / 0.45) ** 1.3 * clamp((1.0 - depth) / 0.08)
        for x in range(256):
            offset = abs(x - 127.5)
            side = clamp((half - offset) / (half * 0.55))
            side = side * side * (3.0 - 2.0 * side)
            lobes = 0.82 + 0.18 * math.cos((offset / half) * 2.0 * math.pi - math.pi) * (1.0 - depth)
            pixels[x, y] = (255, 255, 255, int(110 * rise * side * lobes))
    return image


HUD_COLORS = {
    "K": (30, 20, 40, 255), "R": (236, 84, 36, 255), "O": (255, 150, 40, 255), "Y": (255, 220, 84, 255),
    "W": (255, 255, 244, 255), "G": (62, 64, 80, 255), "H": (96, 98, 116, 255), "C": COPPER,
    "L": (244, 164, 100, 255), "D": COPPER_DEEP, "T": RUBBER, "S": (150, 158, 172, 255), "B": (120, 204, 232, 255),
    "c": CREAM, "P": (160, 168, 184, 255), "w": (214, 220, 232, 255), "k": (44, 44, 60, 255), "r": (220, 60, 50, 255)}
HUD_FLAME = (
    "........K.......",
    ".......KRK......",
    ".......KRRK.....",
    "......KRORK.....",
    "......KROORK....",
    ".....KRROORK.K..",
    ".....KROYORRKRK.",
    "....KRROYYORKRK.",
    "....KROYYYOORRK.",
    "...KRROYWYYORRK.",
    "...KROOYWWYOORK.",
    "...KROYYWWYYORK.",
    "...KRROYWWYORRK.",
    "....KRROYYORRK..",
    ".....KKRRRRKK...",
    ".......KKKK.....")
HUD_CAR = (
    "................",
    "................",
    "................",
    ".......KKKK.....",
    "......KBBKcK....",
    "..KKKKKBWKcKKK..",
    ".KLLLLLLLLLLLLK.",
    "KLCCCCCCCCCCCCrK",
    "KCCKKKCCCCCKKKCK",
    "KDKTTTKDDDKTTTKK",
    ".KKTSTKKKKKTSTK.",
    "...KTK.....KTK..",
    "....K.......K...",
    "................",
    "................",
    "................")
HUD_FLAG = (
    "................",
    "..KK............",
    "..KPKKKKKKK.....",
    "..KPWWWWWWWKK...",
    "..KPWWWWWWWWWK..",
    "..KPWWWWWWWWwK..",
    "..KPWWWWWWWwwK..",
    "..KPwWWWWwwwK...",
    "..KPKwwwwKKK....",
    "..KPKKKKK.......",
    "..KPK...........",
    "..KPK...........",
    "..KPK...........",
    "..KPK...........",
    ".KKPKK..........",
    ".KKKKK..........")
HUD_GOAL = (
    "................",
    "..KK............",
    "..KPKKKKKKK.....",
    "..KPWWkkWWkKK...",
    "..KPWWkkWWkkWK..",
    "..KPkkWWkkWWkK..",
    "..KPkkWWkkWWkK..",
    "..KPWWkkWWkkK...",
    "..KPKWkkWKKK....",
    "..KPKKKKK.......",
    "..KPK...........",
    "..KPK...........",
    "..KPK...........",
    "..KPK...........",
    ".KKPKK..........",
    ".KKKKK..........")
HUD_CLOCK = (
    "......KKKK......",
    "......KrrK......",
    ".....KKKKKK.....",
    "...KKWWWWWWKK...",
    "..KWWWWKWWWWwK..",
    ".KWWWWWKWWWWWwK.",
    ".KWWWWWKWWWWWwK.",
    "KWWWWWWKWWWWWWwK",
    "KWWWWWWKKKKWWWwK",
    "KWWWWWWWWWWWWWwK",
    ".KWWWWWWWWWWWwK.",
    ".KWWWWWWWWWWwwK.",
    "..KWWWWWWWWwwK..",
    "...KKwwwwwwKK...",
    ".....KKKKKK.....",
    "................")


def hud():
    """The heads-up display sheet, 8 cells of 16 by 16: a turbo charge (a flame), the same spent, the marker of the car
    on the progress bar, the mark of a checkpoint (a white flag), the mark of the goal (a checkered flag), a clock;
    the last two cells are empty."""
    image = sheet(8, 1, 16, 16)
    pixels = image.load()
    spent = {"R": "G", "O": "G", "Y": "H", "W": "H"}
    for cell, (rows, swap) in enumerate(((HUD_FLAME, {}), (HUD_FLAME, spent), (HUD_CAR, {}), (HUD_FLAG, {}),
                                         (HUD_GOAL, {}), (HUD_CLOCK, {}))):
        if len(rows) != 16 or any(len(row) != 16 for row in rows):
            raise ValueError("a cell of the display is not 16 by 16: %d" % cell)
        for y, row in enumerate(rows):
            for x, key in enumerate(row):
                if key != ".":
                    pixels[cell * 16 + x, y] = HUD_COLORS[swap.get(key, key)]
    return image


def font():
    """Font sheet: 16 columns by 6 rows of 8 by 10 cells, the characters of the Neon Rally script as the Star Moth
    script draws them: white glyphs fading to a pale blue, deeper on their lower right edge, with the dark navy
    outline of this game, darker under the glyph."""
    glyphs = RALLY.FONT
    image = sheet(16, RALLY.FONT_ROWS, 8, 10)
    pixels = image.load()
    for index, character in enumerate(RALLY.CHARACTERS):
        lit = set()
        for y, row in enumerate(glyphs[character].split(" ")):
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
                        pixels[left + px, top + py] = (6, 10, 32, 255) if under else (18, 28, 70, 255)
        for x, y in lit:
            level = 255 - (y - 1) * 7
            if (x + 1, y) not in lit and (x, y + 1) not in lit:
                level -= 24
            elif (x - 1, y) not in lit and (x, y - 1) not in lit:
                level = 255
            pixels[left + x, top + y] = (level, level, 255, 255)
    return image


# --- The files --------------------------------------------------------------------------------------------------------

def write_json(folder, name, document):
    """Writes a JSON file."""
    with open(os.path.join(folder, name), "w", encoding="utf-8", newline="\n") as out:
        json.dump(document, out, indent=2)
        out.write("\n")


def write_sheet(name, comment, image, width, height):
    """Writes a sheet definition file of the engine."""
    write_json(SHEETS, name, {"format": "lionengine.sheet", "version": 1, "comment": comment,
                              "image": "images/" + image, "cellWidth": width, "cellHeight": height})


def sheets():
    """Sheet definitions: the grid of each sheet image."""
    write_sheet("font.json", "The font: 16 columns by 6 rows of 8 by 10 pixels, the characters of "
                             "GameText.CHARACTERS in order.", "font.png", 8, 10)
    write_sheet("roadster.json", "The roadster seen from behind, in cells of 144 by 96 pixels: straight, steering "
                                 "left, hard left, right, hard right; the second row is the same with the brake "
                                 "lights lit.", "roadster.png", 144, 96)
    write_sheet("traffic.json", "The traffic seen from behind, in cells of 128 by 128 pixels: two hatchbacks, two "
                                "coupes, a camper van, a delivery van, a pickup and a box truck.", "traffic.png",
                128, 128)
    write_sheet("hud.json", "The heads-up display, in cells of 16 by 16 pixels: a turbo charge, a spent one, the "
                            "marker of the car, the marks of a checkpoint and of the goal, a clock.", "hud.png",
                16, 16)


def provenance(folder, comment, tool=None):
    """Writes the provenance record of a folder."""
    used = "lionengine-showcase/src/assets/generate-coast-assets.py with shading.py of the same folder"
    write_json(folder, "provenance.json", {
        "format": "lionengine.provenance", "version": 1, "source": "generated", "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with Pillow 13.0.0: " + (tool or used) + ", deterministic (fixed seeds)",
        "model": "none: drawn and synthesized by the script, no generative image or audio model, no third-party "
                 "material; the script itself was written with an AI coding agent",
        "date": DATE,
        "comment": comment + " Run the script again to regenerate everything."})


def fonts():
    """The proportional font of the showcase games: the font of the example ProportionalFontExample, written by the
    font script of the examples."""
    script = load(os.path.basename(FONT_SCRIPT), os.path.dirname(FONT_SCRIPT))
    script.build()
    script.check()
    places = script.pack()
    script.page(places).save(os.path.join(FONTS, "proportional.png"), "PNG", optimize=False)
    with open(os.path.join(FONTS, "proportional.fnt"), "w", encoding="utf-8", newline="\n") as output:
        output.write(script.font(places))


def audio():
    """Runs the script of the sounds and the music of the game, when it is there."""
    if os.path.exists(os.path.join(HERE, AUDIO_SCRIPT)):
        load(AUDIO_SCRIPT).main()


def save(name, image):
    """Writes an image of the game, as an 8-bit RGBA PNG."""
    image.convert("RGBA").save(os.path.join(IMAGES, name))


def images():
    """Writes every image, sheet definition, font file and provenance record."""
    for folder in (IMAGES, SHEETS, FONTS):
        os.makedirs(folder, exist_ok=True)
    save("road.png", road())
    for name, draw in (("seaside", (sky_seaside, far_seaside, clouds_seaside)),
                       ("canyon", (sky_canyon, far_canyon, clouds_canyon)),
                       ("harbor", (sky_harbor, far_harbor, clouds_harbor))):
        for kind, function in zip(("sky", "far", "clouds"), draw):
            save("%s-%s.png" % (kind, name), function())
    save("roadster.png", roadsters())
    save("traffic.png", traffic())
    for name, image in props().items():
        save(name + ".png", image)
    save("glow.png", glow())
    save("beam.png", beam())
    save("white.png", Image.new("RGBA", (8, 8), WHITE))
    save("hud.png", hud())
    save("font.png", font())
    sheets()
    fonts()
    provenance(IMAGES, "Images of the Copper Coast showcase game (ADR-0455), a road racer drawn line by line: the "
                       "road texture (three blocks of 48 rows: seaside, canyon, harbor), the three skies, the far "
                       "sceneries and the clouds drawn in perspective for a ceiling, the roadster and the traffic seen "
                       "from behind, the roadside objects and the gantries at 32 pixels a meter, the glow, the beam of "
                       "the headlights, the heads-up display and the font sheet. The sprites are drawn part by part "
                       "and lit from the top left by shading.py, in whole light levels; the font sheet reuses the 5 "
                       "by 7 glyphs of the Neon Rally script with a dark outline. No picture holds letters or words.")
    provenance(SHEETS, "Sheet definitions of the Copper Coast showcase game (ADR-0455): the grids of the roadster, "
                       "the traffic, the heads-up display and the font sheet.")
    provenance(FONTS, "Proportional pixel font of the Copper Coast showcase game (ADR-0455, ADR-0195 decision 8), the "
                      "font of the other games: the font of the example ProportionalFontExample (the 95 printable "
                      "ASCII characters and the 26 accented capitals and inverted marks of the showcase), its page "
                      "image and its BMFont text file, written by lionengine-examples/src/assets/"
                      "generate-font-assets.py through this script.",
               "lionengine-examples/src/assets/generate-font-assets.py, run by lionengine-showcase/src/assets/"
               "generate-coast-assets.py")


def main():
    """Writes the images and their files, then the sounds."""
    images()
    audio()
    return 0


if __name__ == "__main__":
    sys.exit(main())
