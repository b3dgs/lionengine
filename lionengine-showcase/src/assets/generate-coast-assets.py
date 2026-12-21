#!/usr/bin/env python3
"""Generates the images of the Copper Coast showcase game (and runs the script of its sounds), deterministically.

Usage (from the repository root, Python 3 with Pillow):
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

from PIL import Image, ImageDraw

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
SAND = (238, 220, 170, 255)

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
SUNSET = SHADING.Light(glow=(255, 210, 140), dusk=(0.68, 0.52, 0.76))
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


def grounded(cell, box, alpha=80, outline=OUTLINE):
    """Ends a lit sprite: its outline, then the picture over its soft shadow on the ground."""
    cell.outline(outline)
    image = soft_shadow(cell.width, cell.height, box, alpha)
    image.alpha_composite(cell.image())
    return image


def sheet(columns, rows, width, height):
    """A transparent sheet."""
    return Image.new("RGBA", (columns * width, rows * height), CLEAR)


def paste(target, index, image, columns):
    """Pastes an image into a cell of a sheet."""
    target.alpha_composite(image, ((index % columns) * image.width, (index // columns) * image.height))


class Pose:
    """Maps the design of a vehicle to its cell: x from its axis to the right, y from the ground up, in pixels of the
    full size; the parts above `start` lean toward a turn, up to `lean` pixels at `start + reach`."""

    def __init__(self, cx, base, scale=1.0, lean=0.0, start=36.0, reach=36.0):
        self.cx, self.base, self.scale = cx, base, scale
        self.lean, self.start, self.reach = lean, start, reach

    def point(self, x, y):
        """A point of the design in the cell."""
        shift = self.lean * clamp((y - self.start) / self.reach, 0.0, 1.4)
        return (self.cx + (x + shift) * self.scale, self.base - y * self.scale)

    def points(self, points):
        """Points of the design in the cell."""
        return [self.point(x, y) for x, y in points]

    def both(self, draw, points, fill):
        """Draws a polygon of the design and its mirror about the axis."""
        draw.polygon(self.points(points), fill=fill)
        draw.polygon(self.points([(-x, y) for x, y in points]), fill=fill)

    def poly(self, draw, points, fill):
        """Draws a polygon of the design."""
        draw.polygon(self.points(points), fill=fill)

    def line(self, draw, points, fill, width=1):
        """Draws a line of the design."""
        draw.line(self.points(points), fill=fill, width=max(1, int(round(width * self.scale))))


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
        grass = clamp((reach - 7.0) / 8.0) ** 1.4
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
                    if grain < 0.035:
                        color = blend(color, (0, 0, 0), 0.10)
                    elif grain > 0.975:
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
    for x, width, height in ((66, 104, 46), (236, 54, 60), (296, 14, 50), (424, 132, 40), (566, 40, 54), (606, 10, 42)):
        mesa(draw, x, 95, width, height, far, far_light, far_dark)
    ridge(pixels, 95, lambda x: 5 + 2.5 * math.sin(4 * turn * x + 3.0) + 1.5 * math.sin(9 * turn * x + 1.0),
          near, near_light)
    for x, width, height in ((8, 84, 24), (156, 34, 36), (192, 9, 28), (352, 112, 22), (498, 22, 32), (530, 60, 18)):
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
# The depth of the ceiling the clouds are drawn for: the scale of its near edge over the scale of its far edge.
CLOUD_DEPTH = 2.8


def cloud_mask(x, y, width, height, rng, puffs):
    """The shape of a cloud as a mask that repeats side by side: a slab with puffs on it (a heap) or without (a
    streak), its foot flat."""
    mask = Image.new("L", (CLOUD_WIDTH, CLOUD_ROWS), 0)
    draw = ImageDraw.Draw(mask)
    foot = y + height * 0.5
    for shift in (-CLOUD_WIDTH, 0, CLOUD_WIDTH):
        cx = x + shift
        draw.ellipse([cx - width / 2.0, foot - height * 0.5, cx + width / 2.0, foot + height * 0.2], fill=255)
    state = rng.getstate()
    for shift in (-CLOUD_WIDTH, 0, CLOUD_WIDTH):
        rng.setstate(state)
        cx = x + shift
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
    return clouds(11, 9, 5, (44, 74, 20), ((150, 182, 222), (192, 214, 240), (236, 243, 252), (255, 255, 255)), False)


def clouds_canyon():
    """Streaks of the sunset: orange and pink on the side of the sun, violet above."""
    return clouds(12, 13, 0, (70, 150, 9), ((255, 206, 124), (255, 150, 96), (236, 104, 128), (168, 76, 150),
                                           (116, 58, 146)), True)


def clouds_harbor():
    """A few thin clouds of the night, barely lighter than the sky."""
    return clouds(13, 7, 0, (60, 120, 7), ((46, 48, 100), (34, 38, 82), (24, 28, 66)), True)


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
    """Writes an image of the game."""
    image.save(os.path.join(IMAGES, name))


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
    save("glow.png", glow())
    save("beam.png", beam())
    save("white.png", Image.new("RGBA", (8, 8), WHITE))
    save("hud.png", hud())
    save("font.png", font())
    sheets()
    fonts()


def main():
    """Writes the images and their files, then the sounds."""
    images()
    audio()
    return 0


if __name__ == "__main__":
    sys.exit(main())
