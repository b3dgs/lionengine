#!/usr/bin/env python3
"""Generates the stage of the Crimson Fell showcase game, deterministically: its pictures, the palette of its hours, its
four theme files, its background file and its sheets.

Usage (from the repository root, Python 3 with Pillow and numpy):
    python3 -I lionengine-showcase/src/assets/generate-fell-stage.py [--preview <folder>]

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/fell/stage/. Everything is drawn here,
without third-party material and without generative image model. Every random choice comes from a fixed seed and nothing
reads the clock: two runs give the same files. With --preview, writes in that folder, outside the repository, the whole
stage composed at each hour, and each picture enlarged.

How the hours change the pictures. Every picture of the landscape is drawn with the materials of one palette of less
than 255 colors: a material is a matter (grass, rock, bark) on a face turned one way (to the left, up, to the viewer, to
the right, under). The picture holds the colors of the day, and each theme file gives every material its color at its
hour, computed from one light (the ambient light, the light of the sun or of the moon and the faces it reaches, the haze
of the distance): at dawn the faces turned to the left catch the sun, at dusk those turned to the right. The colors go
by lines of the frame, so the haze thickens toward the foot of the mountains, and the stars take the color of the sky
behind them by day: they are there at every hour, and seen at night. The ground is a floor drawn by a projection,
without raster palette: a tint of its group, multiplied, gives it the light of the hour, and its materials take the
same tint in the palette, so that the grass at the foot of the forest, that at the foot of the things and the ground
are one.
A tint is a light: its color multiplies the picture, as the tint of a sprite does, and is not a mask laid on it.

The camera of the stage. The frame is 640 by 360, 64 pixels a meter at the distance of 10 m, where the soldiers fight
(z = 0). The horizon is the line 196 and the eye 102 / 64 m above the ground: a point of the ground at the distance d
is on the line 196 + 1020 / d, the line 298 under the soldiers. The view opens by moving the camera back, from 10 m to
more than 16 m: the near things shrink and the far ones hardly do.

Each picture is drawn at the size it shows at the closest view, the camera at 10 m:

    picture       size        distance   place at the closest view             light                 repeats
    ------------  ----------  ---------  ------------------------------------  --------------------  -------
    stars          640 x 196  infinite   top on the line 0                     palette               sideways
    clouds        1024 x 120  640 m      top on the line 24, drifts            palette               sideways
    overcast      1024 x 206  infinite   top on the line 0, under a cover      palette               sideways
    mountains      768 x 150  160 m      foot on the line 206                  palette               sideways
    hills          768 x 100  80 m       foot on the line 212                  palette               sideways
    forest         768 x 84   45 m       foot on the line 224                  palette               sideways
    ground        1536 x 730  floor      seen from above, see ground()         tint `ground`         sideways
    things        see PROPS   PROPS      standing on the ground                palette               no
    foreground    see PROPS   7 to 7.5   standing on the ground                palette               no
    sun, moon     44, 46      infinite   placed by the game on their arc       tint `sun`, `moon`    no
    glows         see lights  as shown   behind the sun, on the torches        tint, additive        no
    leaves        see SHEETS  as shown   placed by the game                    tint `particles`      no
    rises          460 x 16    42 m       their foot on the line 220            palette               no
    armies         see SHEETS  31 to 42 m  placed by the game, never scaled     palette               no

The flame, the embers and the fireflies keep their colors at every hour. The middle of the bottom edge of the picture of
a thing is on the ground.
"""
import importlib.util
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
STAGE = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "fell", "stage")
KEY = "stage/"
DATE = "2026-12-24"

WIDTH, HEIGHT = 640, 360
HORIZON = 196
METER = 64
FIGHT = 10.0
EYE = 102
FLOOR = EYE * FIGHT
STRIP = 1024
SHOWN = 768
BAND = 6
STEPS = 40
HOURS = ("dawn", "day", "dusk", "night")


# --- The light of the hours -------------------------------------------------------------------------------------------

def rgb(text):
    """The channels of a color written #RRGGBB."""
    return tuple(int(text[index:index + 2], 16) for index in (1, 3, 5))


SKY = {
    "dawn": ((0, "#26356E"), (48, "#4F5796"), (92, "#9C79B0"), (126, "#E09AA8"), (158, "#FFBE96"), (196, "#FFE3AE")),
    "day": ((0, "#2A6CC4"), (60, "#4F93DE"), (120, "#86BFEE"), (196, "#D6EEFA")),
    "dusk": ((0, "#241C55"), (44, "#51286E"), (86, "#A03C70"), (122, "#E05F50"), (156, "#FA9A3E"), (196, "#FFD270")),
    "night": ((0, "#050A20"), (70, "#0B1638"), (140, "#162B5C"), (196, "#2C4C86")),
}


class Hour:
    """The light of an hour: the ambient light and the light of the sun or of the moon, as factors of the red, the
    green and the blue; how much of the second reaches the faces turned to the left, up, to the viewer, to the right
    and down; the color of the haze of the distance and its strength."""

    def __init__(self, ambient, key, faces, haze, thick):
        self.ambient = np.array(ambient)
        self.key = np.array(key)
        self.faces = faces
        self.haze = np.array(rgb(haze), float)
        self.thick = thick


LIGHT = {
    "dawn": Hour((0.42, 0.47, 0.76), (0.72, 0.42, 0.12), (1.0, 0.60, 0.30, 0.02, 0.0), "#E2A8B4", 0.80),
    "day": Hour((0.55, 0.67, 0.87), (0.46, 0.36, 0.17), (0.94, 1.0, 0.66, 0.30, 0.0), "#B4D4F0", 1.0),
    "dusk": Hour((0.38, 0.32, 0.60), (0.82, 0.40, 0.08), (0.02, 0.50, 0.28, 1.0, 0.0), "#B8606E", 0.80),
    "night": Hour((0.10, 0.18, 0.41), (0.20, 0.30, 0.44), (0.30, 1.0, 0.45, 0.85, 0.0), "#1C3266", 1.05),
}

# The tint of each group, at each hour: the factor of the red, of the green and of the blue of what is drawn, for what
# no raster palette recolors.
TINTS = {
    "ground": {"dawn": (0.95, 0.84, 0.94), "day": (1.0, 1.0, 1.0), "dusk": (1.0, 0.68, 0.56),
               "night": (0.26, 0.40, 0.84)},
    "figures": {"dawn": (1.0, 0.90, 0.90), "day": (1.0, 1.0, 1.0), "dusk": (1.0, 0.80, 0.76),
                "night": (0.52, 0.62, 0.88)},
    "particles": {"dawn": (1.0, 0.90, 0.92), "day": (1.0, 1.0, 1.0), "dusk": (1.0, 0.82, 0.80),
                  "night": (0.60, 0.72, 0.96)},
    "fog": {"dawn": (0.90, 0.78, 0.82), "day": (0.84, 0.88, 0.91), "dusk": (0.70, 0.53, 0.54),
            "night": (0.17, 0.23, 0.38)},
    "dust": {"dawn": (0.80, 0.62, 0.50), "day": (0.83, 0.70, 0.50), "dusk": (0.74, 0.44, 0.27),
             "night": (0.28, 0.25, 0.29)},
    "gust": {"dawn": (1.0, 0.84, 0.70), "day": (1.0, 0.91, 0.70), "dusk": (1.0, 0.68, 0.42),
             "night": (0.50, 0.46, 0.50)},
    "sun": {"dawn": (1.0, 0.80, 0.52), "day": (1.0, 0.98, 0.86), "dusk": (1.0, 0.62, 0.28), "night": (1.0, 0.44, 0.24)},
    "moon": {"dawn": (0.96, 0.86, 0.90), "day": (0.90, 0.96, 1.0), "dusk": (1.0, 0.84, 0.76),
             "night": (0.88, 0.94, 1.0)},
}

FACES = ("left", "up", "front", "right", "under")
LEFT, UP, FRONT, RIGHT, UNDER = range(5)


class Material:
    """A color of the palette: its color by day in the pictures, and its color at each hour, from the top of the frame
    to its bottom ([line, color] stops)."""

    def __init__(self, name, source, stops):
        self.name = name
        self.source = source
        self.stops = stops


class Palette:
    """The materials of every picture, numbered from 1; 0 is the empty pixel."""

    def __init__(self):
        self.materials = []
        self.numbers = {}
        self.sources = set()
        self.shown = []

    def add(self, name, source, stops):
        """Adds a material; its color in the pictures is moved by a unit while another one has it."""
        red, green, blue = (int(min(255, max(0, round(value)))) for value in source)
        step = 0
        found = (red, green, blue)
        while found in self.sources:
            step += 1
            found = (max(0, red - step // 3 - (step % 3 > 0)), max(0, green - step // 3 - (step % 3 > 1)),
                     max(0, blue - step // 3))
        self.sources.add(found)
        self.numbers[name] = len(self.materials) + 1
        self.materials.append(Material(name, found, stops))

    def matter(self, name, albedo, haze=0.0, foot=None, glow=1.0, faces=FACES, shade=1.0):
        """Adds a matter: one material per face. haze: how much of the haze covers it, at the line 40; foot: the same
        at the horizon, the same amount when not given. glow: how strongly the sun of the dawn and of the dusk reaches
        it. shade: the factor of the matter in the light."""
        base = np.array(rgb(albedo), float) * shade
        for face, label in enumerate(faces):
            if label is None:
                continue
            stops = {}
            for hour in HOURS:
                light = LIGHT[hour]
                strength = glow if hour in ("dawn", "dusk") else 1.0
                lit = np.minimum(255.0, base * (light.ambient + light.key * light.faces[face] * strength))
                near = haze if foot is None else foot
                lines = ((0, haze),) if foot is None else ((40, haze), (HORIZON + 14, near))
                stops[hour] = [(line, mixed(lit, light.haze, min(1.0, amount * light.thick)))
                               for line, amount in lines]
            day = stops["day"]
            self.add(name + "." + label, tuple(np.mean([np.array(color) for _, color in day], axis=0)), stops)

    def tinted(self, name, color, group):
        """Adds a material whose color at each hour is the tint of a group on its color by day."""
        base = np.array(rgb(color), float)
        self.add(name, base, {hour: [(0, whole(base * np.array(TINTS[group][hour])))] for hour in HOURS})

    def fixed(self, name, source, colors):
        """Adds a material whose color at each hour is written."""
        self.add(name, rgb(source), {hour: [(0, rgb(color))] for hour, color in zip(HOURS, colors)})

    def star(self, name, source, strength):
        """Adds a star: the very color of the sky by day, brighter than it at the other hours."""
        stops = {}
        for hour in HOURS:
            weight = {"dawn": 0.45, "day": 0.0, "dusk": 0.35, "night": 1.0}[hour] * strength
            row = []
            for line, color in SKY[hour]:
                # The stars of the dawn and of the dusk are those of the top of the sky.
                seen = weight if hour == "night" else weight * max(0.0, 1.0 - line / 86.0)
                row.append((line, mixed(rgb(color), (236, 242, 255), seen)))
            stops[hour] = row
        self.add(name, rgb(source), stops)

    def show(self, pictures):
        """Keeps in the files the materials that the pictures drawn with the palette show: every fade of the cycle
        computes each of them for each band and each step."""
        found = set()
        for cells in pictures:
            found.update(np.unique(cells).tolist())
        self.shown = [material for index, material in enumerate(self.materials) if index + 1 in found]

    def color(self, hour, number, line):
        """The color of a material on a line, as the engine computes it: that of the first line of its band."""
        stops = self.materials[number - 1].stops[hour]
        return at(stops, line // BAND * BAND)


def whole(color):
    """A color in whole numbers."""
    return tuple(int(min(255, max(0, math.floor(value + 0.5)))) for value in color)


def mixed(first, second, weight):
    """A color between two others."""
    return whole([a + (b - a) * weight for a, b in zip(first, second)])


def at(stops, line):
    """The color of a line between stops."""
    if line <= stops[0][0]:
        return tuple(stops[0][1])
    for (start, first), (end, second) in zip(stops, stops[1:]):
        if line <= end:
            return mixed(first, second, (line - start) / (end - start))
    return tuple(stops[-1][1])


def palette():
    """Every material of the stage."""
    result = Palette()
    for name, source, strength in (("star.bright", "#FFFFFF", 1.0), ("star.clear", "#C8D8FF", 0.62),
                                   ("star.faint", "#90A8E0", 0.34)):
        result.star(name, source, strength)
    result.fixed("cloud.rim", "#FDFEFF", ("#FFDCC0", "#FFFFFF", "#FFC27A", "#33497E"))
    result.fixed("cloud.top", "#EEF5FD", ("#F6B4AC", "#EEF6FE", "#F28A5C", "#27396C"))
    result.fixed("cloud.body", "#D8E7F7", ("#C48CAE", "#D6E8F8", "#BE5266", "#1B2A58"))
    result.fixed("cloud.base", "#BCD3EC", ("#8C6CA2", "#B8D2EE", "#803264", "#121E46"))
    # The low clouds of a bad weather are gray at every hour: they leave little of the colors of the sky.
    result.fixed("cover.top", "#DCE4EE", ("#B9A9BC", "#DCE4EE", "#A67C86", "#2A3554"))
    result.fixed("cover.body", "#C8D2E0", ("#A596B0", "#C8D2E0", "#8E6979", "#222C4A"))
    result.fixed("cover.base", "#B4C0D2", ("#9084A2", "#B4C0D2", "#77596C", "#1A243F"))
    result.fixed("cover.dark", "#A0ADC2", ("#7C7293", "#A0ADC2", "#624B60", "#131B33"))
    for name, albedo, glow in (("peak.snow", "#FAFCFF", 1.12), ("peak.rock", "#7C80A0", 1.0)):
        result.matter(name, albedo, haze=0.10, foot=0.62, glow=glow, faces=("left", "up", "front", "right", "under"))
    for name, albedo in (("hill.turf", "#8A9A52"), ("hill.heath", "#8C6A74"), ("hill.rock", "#74747E"),
                         ("keep.wall", "#76727E")):
        result.matter(name, albedo, haze=0.10, foot=0.34)
    result.fixed("keep.window", "#3E4666", ("#E8B070", "#4A587C", "#FFC060", "#FFD468"))
    result.fixed("keep.fire", "#3E4460", ("#E88850", "#46547A", "#FF9840", "#FFA83C"))
    for name, albedo, haze in (("wood.far", "#4C7466", 0.26), ("wood.near", "#335C44", 0.05)):
        result.matter(name, albedo, haze=haze, faces=("left", "up", "front", "right", "under"))
    for name, color in (("turf.mist", "#A3AC76"), ("turf.light", "#A2AA58"), ("turf.plain", "#8A994C"),
                        ("turf.hollow", "#748546"), ("turf.shade", "#5F7140"), ("bracken.light", "#ADA052"),
                        ("bracken.dark", "#969048"), ("heath.light", "#A07A86"), ("heath.dark", "#75605E"),
                        ("dirt.light", "#C2A47A"), ("dirt.plain", "#AC8E67"), ("dirt.dark", "#927654"),
                        ("earth.light", "#7F664C"), ("earth.dark", "#665040"), ("pebble.light", "#B9B4A8"),
                        ("pebble.dark", "#7C7874")):
        result.tinted(name, color, "ground")
    for name, albedo in (("moss", "#7E8C46"), ("stone", "#92929A"), ("timber", "#94704E"), ("bark", "#6C5A58"),
                         ("canvas", "#E4D8BE"), ("crimson", "#CC2A36"), ("azure", "#2F6CD0"), ("cream", "#F2E6C4"),
                         ("iron", "#7E8AA2"), ("straw", "#B4AC5E"), ("crow", "#3A3C50")):
        result.matter(name, albedo)
    for name, albedo, shade in (("near.moss", "#76823E", 0.80), ("near.stone", "#74747E", 0.76),
                                ("near.bark", "#6C5A60", 0.80), ("near.timber", "#86664A", 0.74),
                                ("near.straw", "#8E9048", 0.80), ("near.iron", "#747E94", 0.80),
                                ("near.azure", "#2F64BC", 0.80)):
        result.matter(name, albedo, shade=shade)
    # The two far armies: the haze of the distance takes their colors down, more on the rise than on the moor.
    for row, haze in (("rise", 0.32), ("moor", 0.20)):
        for name, albedo in (("crimson", "#B8262A"), ("azure", "#35599E"), ("steel", "#949CA8"), ("hide", "#5E4C44")):
            result.matter("war.%s.%s" % (row, name), albedo, haze=haze, faces=(None, "up", "front", None, "under"))
    result.matter("war.horse", "#6E5444", haze=0.30, faces=(None, "up", "front", None, "under"))
    result.matter("war.cream", "#E8DCC0", haze=0.30, faces=(None, "up", None, None, None))
    result.matter("war.dust", "#C0AE8C", haze=0.40, faces=(None, "up", "front", None, None))
    result.fixed("war.glint", "#F0F4F6", ("#FFE6CC", "#F6FAFC", "#FFDCA0", "#A8C0EC"))
    # What burns in the hands of the far men is wood by day.
    result.fixed("war.fire", "#6C5444", ("#E09A5C", "#6C5648", "#FFA04C", "#FFB850"))
    if len(result.materials) > 255:
        raise ValueError("a palette holds at most 255 colors")
    return result


PALETTE = palette()


def number(name):
    """The number of a material."""
    return PALETTE.numbers[name]


def picture(cells):
    """The picture of an array of materials, in the colors of the day of the palette."""
    table = np.zeros((len(PALETTE.materials) + 1, 4), np.uint8)
    for index, material in enumerate(PALETTE.materials):
        table[index + 1] = material.source + (255,)
    return Image.fromarray(table[cells], "RGBA")


# --- Noise ------------------------------------------------------------------------------------------------------------

def noise(x, y, size, period, seed, stretch=1.0):
    """A smooth noise in [0, 1] that repeats every `period` along x. size: the width of a cell, stretch times its
    height."""
    columns = max(1, int(round(period / size)))
    grid = np.random.default_rng(seed).random((97, columns))
    u, v = np.asarray(x) / (period / columns), np.asarray(y) / (size / stretch)
    i, j = np.floor(u).astype(int), np.floor(v).astype(int)
    a, b = u - i, v - j
    a, b = a * a * (3 - 2 * a), b * b * (3 - 2 * b)
    i0, i1, j0, j1 = i % columns, (i + 1) % columns, j % 97, (j + 1) % 97
    top = grid[j0, i0] * (1 - a) + grid[j0, i1] * a
    low = grid[j1, i0] * (1 - a) + grid[j1, i1] * a
    return top * (1 - b) + low * b


def ridged(x, y, size, period, seed):
    """A noise whose highest places are sharp lines."""
    return 1 - np.abs(2 * noise(x, y, size, period, seed) - 1)


def cleaned(cells, times=1, wrap=True):
    """Takes for each cell the material most of its neighborhood has: no lone pixel is left to flicker."""
    for _ in range(times):
        found = np.unique(cells)
        best = np.zeros(cells.shape, int)
        result = cells.copy()
        for value in found:
            same = (cells == value).astype(int)
            count = np.zeros(cells.shape, int)
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    moved = np.roll(np.roll(same, dy, 0), dx, 1)
                    count += moved * (2 if dx == 0 and dy == 0 else 1)
            better = count > best
            best[better] = count[better]
            result[better] = value
        # The rows of the border have no neighborhood on the other side.
        result[0], result[-1] = cells[0], cells[-1]
        if not wrap:
            result[:, 0], result[:, -1] = cells[:, 0], cells[:, -1]
        cells = result
    return cells


# --- The far layers ---------------------------------------------------------------------------------------------------

def stars():
    """The stars, denser toward the top; the brightest have a small cross of light."""
    rng = np.random.default_rng(71)
    cells = np.zeros((HORIZON, STRIP), int)
    for _ in range(420):
        x, y = int(rng.integers(2, STRIP - 2)), int(HORIZON * rng.random() ** 1.5)
        kind = rng.random()
        cells[y, x] = number("star.faint" if kind < 0.55 else "star.clear" if kind < 0.86 else "star.bright")
        if kind > 0.965 and 1 < y < HORIZON - 2:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                cells[y + dy, x + dx] = number("star.faint")
    return cells


def clouds():
    """Long clouds drawn out by the wind: puffs over a flat base, lit along their upper edge, darker underneath; small
    ones low over the mountains, larger ones higher."""
    height = 120
    y, x = np.mgrid[0:height, 0:STRIP].astype(float)
    rng = np.random.default_rng(81)
    cells = np.zeros((height, STRIP), int)
    for cx, base, long, tall in ((60, 40, 200, 20), (236, 92, 120, 10), (330, 22, 90, 8), (452, 56, 150, 15),
                                 (560, 96, 100, 8), (640, 30, 230, 23), (790, 82, 170, 12), (900, 26, 90, 9),
                                 (985, 74, 110, 9)):
        away = (x - cx + STRIP / 2) % STRIP - STRIP / 2
        level = np.full(cells.shape, -1.0)
        for _ in range(int(long / 9)):
            place = (rng.random() + rng.random() - 1) * 0.5
            wide = long * (0.10 + 0.12 * rng.random()) * (1.15 - abs(place))
            high = tall * (0.45 + 0.75 * rng.random()) * (1.0 - 1.5 * abs(place)) + 2
            middle = base - high * 0.35 * rng.random()
            reach = 1 - ((away - place * long) / wide) ** 2
            top = middle - high * np.sqrt(np.clip(reach, 0, 1))
            inside = (reach > 0) & (y >= top) & (y <= base + 1.5 * np.sin(away / 13.0) * (reach > 0.3))
            # The height of the pixel in its puff: 1 on its upper edge, 0 on the base.
            level = np.where(inside, np.maximum(level * 0.86, (base - y) / np.maximum(base - top, 1.0)), level)
        body = level >= 0
        edge = body & ~np.roll(body, 1, 0)
        cells[body] = number("cloud.body")
        cells[body & (level > 0.50)] = number("cloud.top")
        cells[body & ((level > 0.86) | edge)] = number("cloud.rim")
        cells[body & (y > base - max(1.5, tall * 0.14))] = number("cloud.base")
    return cleaned(cells, 1)


def overcast():
    """The cover of the sky under a rain, a storm or a snow: low clouds from side to side, their rolls
    drawn out and closer together toward the horizon."""
    height = 206
    y, x = np.mgrid[0:height, 0:STRIP].astype(float)
    # The rolls are seen from under: the lower on the frame, the farther and the flatter.
    depth = 46 / (1.10 - y / height * 0.88)

    def roll(shift):
        far = depth + shift
        return 0.46 * noise(x, far * 2.4, 128, STRIP, 91, 3.4) + 0.32 * noise(x, far * 2.4, 54, STRIP, 92, 3.0) + \
            0.22 * noise(x, far * 2.4, 23, STRIP, 93, 2.4)

    body = roll(0.0)
    # Each roll is lit on its upper side and dark underneath.
    side = (body - roll(-2.6)) * 3.4 + (body - 0.5) * 0.9
    cells = np.select([side > 0.24, side > 0.04, side > -0.20],
                      [number("cover.top"), number("cover.body"), number("cover.base")], number("cover.dark"))
    return cleaned(cells, 2)


def relief(size, peaks, folds, seed):
    """A range of mountains seen from above: the height of each place, from peaks (x, z, height, reach) and folds
    (size, strength) of the ground."""
    x, z = size
    bend = (noise(x, z, 50, STRIP, seed) - 0.5) * 30, (noise(x, z, 50, STRIP, seed + 1) - 0.5) * 30
    field = np.zeros(x.shape)
    for px, pz, height, reach in peaks:
        dx = (x + bend[0] - px + STRIP / 2) % STRIP - STRIP / 2
        away = np.hypot(dx, z + bend[1] - pz) / reach
        field = np.maximum(field, height * np.clip(1 - away, 0, 1) ** 1.12)
    strength = np.clip(field / 60, 0.15, 1.0)
    for index, (width, amount) in enumerate(folds):
        field = field + strength * amount * (ridged(x, z, width, STRIP, seed + 2 + index) - 0.6)
    return field


def faces(field):
    """The face of each place of a relief, from the slope to the left or to the right."""
    slope = (np.roll(field, -1, 1) - np.roll(field, 1, 1)) / 2
    away = np.gradient(field, axis=0)
    side = (slope * 0.86 + away * 0.16) / np.sqrt(slope * slope + away * away + 1)
    return np.select([side > 0.44, side > 0.10, side > -0.16, side > -0.42], [LEFT, UP, FRONT, RIGHT], UNDER), \
        np.hypot(slope, away)


def seen(field, matter, height, foot, tilt):
    """A relief as seen from its front, the near places hiding the far ones: the materials of the picture."""
    cells = np.zeros((height, STRIP), int)
    filled = np.full(STRIP, height)
    for depth in range(field.shape[0]):
        tops = np.maximum(0, np.round(height + foot - field[depth] - depth * tilt)).astype(int)
        for column in np.nonzero(tops < filled)[0]:
            cells[tops[column]:filled[column], column] = matter[depth, column]
            filled[column] = tops[column]
    return cells


def mountains():
    """The far range: a high peak on the left, a broad one on the right, a pass between them; snow on their tops
    only, above a line that comes down a little in the hollows, rock under it."""
    z, x = np.mgrid[0:260, 0:STRIP].astype(float)
    peaks = [(30, 150, 74, 120), (150, 150, 96, 130), (285, 150, 126, 150), (384, 130, 82, 100), (486, 165, 66, 130),
             (580, 130, 74, 110), (706, 160, 112, 160), (812, 120, 82, 110), (915, 160, 100, 130)]
    field = relief((x, z), peaks, ((64, 30), (30, 16), (13, 5)), 1)
    face, steep = faces(field)
    line = 60 + 24 * (noise(x, z, 40, STRIP, 21) - 0.5) + 20 * (noise(x, z, 11, STRIP, 22) - 0.5)
    hollow = sum(np.roll(np.roll(field, dy, 0), dx, 1) for dx in (-7, 0, 7) for dy in (-7, 0, 7)) / 9 - field
    snow = field + 2.6 * np.clip(hollow, -8, 8) - 12 * np.clip(steep - 1.0, 0, 2) > line
    matter = np.where(snow, number("peak.snow.left"), number("peak.rock.left")) + face
    return cleaned(seen(field, matter, 150, 6, 0.12))


def keep(cells, x, foot):
    """A small ruined keep on a crest, its windows lit when it is dark: a high tower, a broken one and a wall."""
    first = number("keep.wall.left")

    def block(left, top, right, bottom):
        for column in range(left, right):
            place = (column - left) / max(1, right - left - 1)
            face = LEFT if place < 0.28 else FRONT if place < 0.62 else RIGHT if place < 0.86 else UNDER
            cells[foot - top:foot - bottom, x + column] = first + face

    block(-13, 9, 16, -6)
    block(-16, 26, -6, -8)
    for column in (-16, -13, -10, -7):
        cells[foot - 29:foot - 26, x + column:x + column + 2] = first + UP
    block(7, 17, 16, -8)
    for column, top in ((7, 21), (8, 20), (9, 19), (13, 18)):
        cells[foot - top:foot - 17, x + column] = first + FRONT
    cells[foot - 10:foot - 9, x - 6:x + 7] = number("hill.turf.up")
    for column, row in ((-12, 21), (-12, 14), (10, 13)):
        cells[foot - row:foot - row + 3, x + column] = number("keep.window")
    cells[foot - 4:foot, x + 1:x + 3] = number("keep.fire")


def hills():
    """Nearer hills of grass and heather, their rocks bare on the steep faces, spotted with far trees, and the ruined
    keep."""
    z, x = np.mgrid[0:200, 0:STRIP].astype(float)
    peaks = [(70, 110, 72, 170), (240, 100, 54, 140), (390, 90, 34, 130), (520, 120, 30, 160), (660, 100, 50, 130),
             (800, 110, 68, 170), (950, 100, 60, 150)]
    field = relief((x, z), peaks, ((80, 20), (34, 9), (15, 3)), 40)
    face, steep = faces(field * 1.25)
    heath = noise(x, z, 52, STRIP, 50) + 0.35 * noise(x, z, 13, STRIP, 51) > 0.86
    bare = steep * 1.25 + 0.9 * noise(x, z, 14, STRIP, 47) - field * 0.004 > 1.42
    matter = np.where(bare, number("hill.rock.left"),
                      np.where(heath, number("hill.heath.left"), number("hill.turf.left"))) + face
    cells = cleaned(seen(field, matter, 100, 2, 0.14), 2)
    tops = np.argmax(cells > 0, axis=0)
    rng = np.random.default_rng(48)
    for _ in range(170):
        column = int(rng.integers(3, STRIP - 3))
        row = int(tops[column] + 5 + (92 - tops[column]) * rng.random() ** 0.8)
        if row > 97 or noise(np.array([column]), np.array([row]), 60, STRIP, 49)[0] < 0.46:
            continue
        size = 3 + int(rng.integers(0, 4))
        for step in range(size):
            half = step // 2
            cells[row - size + step, column - half:column + half + 1] = number("wood.far.front")
            cells[row - size + step, column - half] = number("wood.far.left")
            cells[row - size + step, column + half] = number("wood.far.right")
    column = 634
    keep(cells, column, int(tops[column - 14:column + 14].max()) + 2)
    return cells


def fir(cells, x, foot, height, seed, row):
    """A dark fir: tiers of boughs wider toward its foot, lit on the side and on the shoulders of each."""
    rng = np.random.default_rng(seed)
    wood = number("wood." + row + ".left")
    tiers = max(3, int(round(height / 7.5)))
    reach = height * (0.24 + 0.05 * rng.random())
    lean = rng.integers(-1, 2)
    for line in range(height):
        part = line / height
        place = part ** 0.92 * tiers
        within = place - math.floor(place)
        half = reach * (0.14 + 0.86 * part) * (0.50 + 0.56 * within)
        left = half + rng.integers(-1, 2) * (part > 0.12)
        right = half + rng.integers(-1, 2) * (part > 0.12)
        y = foot - height + line
        center = x + (lean if part < 0.12 else 0)
        for column in range(int(round(center - left)), int(round(center + right)) + 1):
            if not 0 <= y < cells.shape[0]:
                continue
            side = (column - center) / max(1.0, half)
            face = LEFT if side < -0.48 else RIGHT if side > 0.52 else FRONT if side < 0.16 else UNDER
            shoulder = within < 0.42 and abs(side) > 0.30 + 0.5 * within
            if shoulder and rng.random() < 0.80:
                face = LEFT if side < -0.55 else RIGHT if side > 0.62 else UP
            elif within > 0.80 and abs(side) < 0.84:
                face = UNDER
            cells[y, column % STRIP] = wood + face


def forest():
    """The line of firs at the foot of the mountains, low before the pass in the middle and high at the sides, over a
    bank of grass whose colors are those of the ground."""
    height = 84
    cells = np.zeros((height, STRIP), int)
    rng = np.random.default_rng(60)
    middle = STRIP / 2

    def tall(x, low, high):
        away = min(1.0, abs(x - middle) / 330.0)
        return low + (high - low) * away ** 1.3

    x = 0.0
    index = 0
    while x < STRIP - 5:
        size = tall(x, 24, 50) * (0.62 + 0.62 * rng.random())
        fir(cells, int(x), 66, int(size), 1000 + index, "far")
        x += 6 + size * 0.13 + 4 * rng.random()
        index += 1
    trees = []
    x = 2.0
    while x < STRIP - 6:
        clump = noise(np.array([x]), np.array([3.0]), 74, STRIP, 65)[0]
        size = tall(x, 25, 60) * (0.46 + 0.62 * clump + 0.36 * rng.random())
        if rng.random() < 0.42 + 0.9 * clump:
            trees.append((72 + int(rng.integers(0, 5)), int(x), int(size)))
        x += 5 + size * 0.17 + 9 * rng.random()
    for order, (foot, column, size) in enumerate(sorted(trees)):
        fir(cells, column, foot, size, 3000 + order, "near")
    columns = np.arange(STRIP)
    bank = 70 + 4 * noise(columns, columns * 0, 90, STRIP, 61) + 3 * noise(columns, columns * 0, 23, STRIP, 62) - 3
    for column in range(STRIP):
        top = int(bank[column])
        cells[top:, column] = number("turf.hollow")
        cells[top:top + 1 + column * 7 % 3 // 2, column] = number("turf.plain")
        lower = 80 + int(3 * noise(np.array([column]), np.array([9.0]), 40, STRIP, 63)[0])
        if noise(np.array([column]), np.array([4.0]), 30, STRIP, 64)[0] > 0.5:
            cells[top + 5:, column] = number("turf.mist")
        cells[lower:, column] = 0
    return cells


# --- The ground -------------------------------------------------------------------------------------------------------

GROUND_WIDTH = 1536
GROUND_ROWS = 730
GROUND_DENSITY = 20
GROUND_NEAR = -11.5


def ground():
    """The ground, seen from above, for a floor drawn by the projection of the stage: 64 texels a meter along the arena,
    x = 0 on the column 768, and 20 texels a meter in depth, the bottom row at z = -11.5 m, the top one at z = 25 m,
    under the foot of the forest. Its last rows have one color, which goes on to the horizon. Rough grass in soft
    patches of green and ochre, heather, a strip of dirt trodden where the soldiers fight."""
    period = GROUND_WIDTH / METER
    z = (GROUND_NEAR + (GROUND_ROWS - np.arange(GROUND_ROWS) - 0.5) / GROUND_DENSITY)[:, None] * np.ones(GROUND_WIDTH)
    x = np.ones(GROUND_ROWS)[:, None] * ((np.arange(GROUND_WIDTH) + 0.5) / METER)
    drift = 0.55 * noise(x, z + 9, 3.0, period, 101, 1.3) + 0.30 * noise(x, z + 9, 1.2, period, 102, 1.6)
    drift += 0.15 * noise(x, z + 9, 0.5, period, 103, 2.0)
    # The short grass roughens the tones near the viewer; far away it is smooth, and paler in the haze.
    drift += 0.24 * (noise(x, z + 9, 0.10, period, 115, 0.6) - 0.5) * np.clip(1.5 - np.maximum(z, 0) / 8, 0, 1)
    far = np.clip((z - 14) / 40, 0, 1)
    drift += 0.22 * far
    cells = np.select([(drift > 0.62) & (z > 16), drift > 0.60, drift > 0.45, drift > 0.33],
                      [number("turf.mist"), number("turf.light"), number("turf.plain"), number("turf.hollow")],
                      number("turf.shade"))
    fern = noise(x, z + 9, 2.4, period, 116, 1.4) + 0.4 * noise(x, z + 9, 0.16, period, 117, 0.8)
    cells = np.where(fern > 0.98, number("bracken.light"), np.where(fern > 0.91, number("bracken.dark"), cells))
    # Heather lies in patches behind the strip; what stands up is a thing of its own, since a blade
    # drawn on the ground would lean away from the middle of the frame.
    patch = noise(x, z + 9, 2.1, period, 111, 1.5) + 0.25 * noise(x, z + 9, 0.6, period, 112, 1.5)
    # Near the viewer the ground stays plain, under the last things of the foreground.
    speck = noise(x, z + 9, 0.11, period, 113, 0.9) + 0.6 * np.clip(patch - 0.84, -0.2, 0.2)
    lying = (z > 1.6) & (z < 16.0) & (patch > 0.70) & (speck > 0.60)
    cells = np.where(lying, np.where(speck > 0.74, number("heath.light"), number("heath.dark")), cells)
    # The trodden strip: bare dirt, darker earth in patches, between the two camps, the grass torn along its sides.
    middle = np.abs(x - period / 2)
    ragged = 0.8 * (noise(x, z + 9, 0.9, period, 104, 1.4) - 0.5) + 0.35 * (noise(x, z + 9, 0.3, period, 105) - 0.5)
    strip = 1.45 - np.abs(z - 0.05) * np.where(z > 0, 0.80, 1.0) - np.clip(middle - 7.6, 0, 9) * 0.55 + ragged
    pack = 0.6 * noise(x, z + 9, 0.8, period, 106, 1.8) + 0.4 * noise(x, z + 9, 0.26, period, 107, 1.8)
    dirt = np.select([pack > 0.60, pack > 0.38], [number("dirt.light"), number("dirt.plain")], number("dirt.dark"))
    cells = np.where((strip > 0.10) & (strip <= 0.30), number("turf.shade"), cells)
    cells = np.where(strip > 0.30, dirt, cells)
    cells = np.where((strip > 0.30) & (strip <= 0.42), number("dirt.dark"), cells)
    soil = 0.65 * noise(x, z + 9, 1.1, period, 108, 2.0) + 0.35 * noise(x, z + 9, 0.3, period, 109, 2.0)
    soil += 0.10 * np.clip(strip - 0.8, 0, 1)
    cells = np.where((strip > 0.55) & (soil > 0.68),
                     np.where(soil > 0.75, number("earth.dark"), number("earth.light")), cells)
    cells = cleaned(cells, 1)
    pebbles(cells, period)
    cells[:3] = number("turf.mist")
    return cells


def pebbles(cells, period):
    """A few flat stones along the strip and in the grass, lit on their upper edge."""
    rng = np.random.default_rng(118)
    for _ in range(150):
        z = -2.6 + 6.5 * rng.random()
        row = int(GROUND_ROWS - (z - GROUND_NEAR) * GROUND_DENSITY)
        column = int(rng.random() * period * METER)
        wide = 3 + int(rng.integers(0, 6))
        tall = 2 + wide // 3
        for line in range(tall):
            inset = 1 if line in (0, tall - 1) and wide > 4 else 0
            for step in range(inset, wide - inset):
                cells[row + line, (column + step) % GROUND_WIDTH] = \
                    number("pebble.light" if line < tall - 1 else "pebble.dark")


# --- The things of the fell -------------------------------------------------------------------------------------------

class Thing:
    """A picture drawn part by part. A part is a volume of one matter: the face of each of its pixels is that of a
    rounded shape, and it drops a small shadow down and right on the parts under it."""

    def __init__(self, width, height, prefix="", seed=0):
        self.width, self.height = width, height
        self.prefix = prefix
        self.rng = np.random.default_rng(seed)
        self.matter = np.zeros((height, width), int)
        self.face = np.zeros((height, width), int)

    def mask(self, draw):
        """The pixels a drawing covers. draw: what draws on an ImageDraw, in the color 255."""
        image = Image.new("L", (self.width, self.height), 0)
        draw(ImageDraw.Draw(image))
        return np.asarray(image) > 127

    def polygon(self, points):
        """The pixels of a polygon."""
        return self.mask(lambda draw: draw.polygon([(round(x), round(y)) for x, y in points], fill=255, outline=255))

    def oval(self, left, top, right, bottom):
        """The pixels of an ellipse."""
        return self.mask(lambda draw: draw.ellipse([left, top, right, bottom], fill=255))

    def stroke(self, points, first, last):
        """The pixels of a line whose width goes from the first to the last."""
        def paint(draw):
            total = max(1, len(points) - 1)
            for index in range(total):
                (ax, ay), (bx, by) = points[index], points[index + 1]
                steps = int(max(abs(bx - ax), abs(by - ay)) * 2) + 1
                for step in range(steps + 1):
                    t = step / steps
                    half = (first + (last - first) * (index + t) / total) / 2
                    x, y = ax + (bx - ax) * t, ay + (by - ay) * t
                    if half <= 0.75:
                        draw.point((round(x), round(y)), fill=255)
                    else:
                        draw.ellipse([x - half, y - half, x + half, y + half], fill=255)
        return self.mask(paint)

    def part(self, mask, matter, depth=3, cast=1, rim=True):
        """Adds a volume. depth: the pixels over which its edge is round. rim: whether its lower right edge is dark."""
        for step in range(1, cast + 1):
            shade = np.zeros(mask.shape, bool)
            shade[step:, step:] = mask[:-step, :-step]
            shade &= ~mask & (self.matter > 0)
            self.face[shade] = np.where(self.face[shade] == FRONT, RIGHT, UNDER)
        padded = np.pad(mask, 1).astype(float)
        inner = np.zeros(padded.shape)
        left = padded.copy()
        for _ in range(depth):
            inner += left
            left = np.minimum.reduce([left, np.roll(left, 1, 0), np.roll(left, -1, 0), np.roll(left, 1, 1),
                                      np.roll(left, -1, 1)])
        round_top = depth * np.sqrt(np.clip(1 - (1 - inner / depth) ** 2, 0, 1))
        across = (np.roll(round_top, 1, 1) - np.roll(round_top, -1, 1))[1:-1, 1:-1] / 2
        down = (np.roll(round_top, 1, 0) - np.roll(round_top, -1, 0))[1:-1, 1:-1] / 2
        slope = np.hypot(across, down)
        face = np.full(mask.shape, FRONT)
        side = slope > 0.34
        face[side & (across < 0)] = LEFT
        face[side & (across > 0)] = RIGHT
        face[side & (-down > np.abs(across) * 0.9)] = UP
        face[side & (down > np.abs(across) * 1.1)] = UNDER
        if rim:
            edge = mask & ~np.pad(mask, 1)[2:, 2:]
            face[edge & (across >= 0) & (down >= 0)] = UNDER
        self.matter[mask] = number(self.prefix + matter + ".left")
        self.face[mask] = face[mask]

    def grain(self, mask, seed, size, stretch, low=0.30, high=0.72):
        """Moves the face of the pixels of a mask toward the dark or the light, in streaks."""
        y, x = np.mgrid[0:self.height, 0:self.width]
        value = noise(x, y, size, max(self.width, 64), seed, stretch)
        dark, light = mask & (value < low) & (self.matter > 0), mask & (value > high) & (self.matter > 0)
        self.face[dark] = np.select([self.face[dark] == LEFT, self.face[dark] == UP], [FRONT, FRONT],
                                    np.minimum(self.face[dark] + 1, UNDER))
        self.face[light & (self.face == FRONT)] = UP

    def mark(self, mask, face, matter=None):
        """Paints a face, and a matter, on what is drawn."""
        there = mask & (self.matter > 0)
        self.face[there] = face
        if matter:
            self.matter[there] = number(self.prefix + matter + ".left")

    def moss(self, thick, seed, box=None, slope=2):
        """Grows moss here and there on what looks up."""
        solid = self.matter > 0
        left, top, right, bottom = box or (0, 0, self.width, self.height)
        tops = np.where(solid.any(0), solid.argmax(0), self.height)
        for x in range(left, right):
            y = tops[x]
            near = [tops[k] for k in (x - 2, x + 2) if 0 <= k < self.width]
            if not top <= y < bottom or y >= self.height or min(abs(y - value) for value in near) > slope:
                continue
            if noise(np.array([x]), np.array([5.0]), 13, 256, seed + 1)[0] < 0.48:
                continue
            deep = max(1, int(round(thick * (0.55 + 0.9 * noise(np.array([x]), np.array([0]), 7, 256, seed)[0]))))
            for line in range(deep):
                if y + line < self.height and solid[y + line, x]:
                    self.matter[y + line, x] = number(self.prefix + "moss.left")
                    self.face[y + line, x] = UP if line < deep - 1 or deep < 2 else FRONT

    def turf(self, left, right, tall, seed):
        """The grass at the foot of what is drawn, in the materials of the ground: short blades of uneven heights over
        a low bank; nothing is left under it."""
        rng = np.random.default_rng(seed)
        for x in range(max(0, left), min(self.width, right)):
            part = (x - left) / (right - left)
            bank = tall * 0.45 * math.sin(math.pi * part) ** 0.7
            top = int(self.height - bank - tall * 0.75 * rng.random() ** 1.6 * (0.35 + math.sin(math.pi * part)))
            low = self.height - int(tall * 0.3 * (1 - math.sin(math.pi * part)))
            tone = ("turf.hollow", "turf.plain", "turf.hollow", "turf.shade", "turf.light")[int(rng.integers(0, 5))]
            self.matter[top:low, x] = number("turf.hollow") - FRONT
            self.matter[top:int(self.height - bank), x] = number(tone) - FRONT
            self.face[top:low, x] = FRONT
            self.matter[max(low, top):, x] = 0

    def cells(self):
        """The materials of the picture."""
        return np.where(self.matter > 0, self.matter + self.face, 0)


def arc(points, steps=16):
    """The points of a curve through three control points."""
    (ax, ay), (bx, by), (cx, cy) = points
    return [((1 - t) ** 2 * ax + 2 * t * (1 - t) * bx + t * t * cx,
             (1 - t) ** 2 * ay + 2 * t * (1 - t) * by + t * t * cy)
            for t in (index / steps for index in range(steps + 1))]


def boulder(thing, box, matter, seed, facets=9, depth=6):
    """A rock: an uneven outline, creases between its flat faces."""
    rng = np.random.default_rng(seed)
    left, top, right, bottom = box
    cx, cy, rx, ry = (left + right) / 2, bottom, (right - left) / 2, bottom - top
    points = []
    for index in range(facets + 1):
        angle = math.pi * index / facets
        reach = 0.84 + 0.22 * rng.random()
        points.append((cx - math.cos(angle) * rx * reach, cy - math.sin(angle) * ry * reach))
    mask = thing.polygon(points)
    thing.part(mask, matter, depth)
    peak = (cx + (rng.random() - 0.5) * rx * 0.5, top + ry * 0.12)
    turn = (peak[0] + rx * 0.10, top + ry * 0.55)
    split = thing.polygon([peak, (right + 2, top + ry * 0.25), (right + 2, bottom), (cx + rx * 0.30, bottom), turn])
    thing.mark(split & mask & (thing.face == FRONT), RIGHT)
    lit = thing.polygon([peak, (left - 2, top + ry * 0.4), (left - 2, bottom), (cx - rx * 0.42, bottom),
                         (cx - rx * 0.20, top + ry * 0.62)])
    thing.mark(lit & mask & (thing.face == FRONT), LEFT)
    thing.grain(mask, seed + 1, 9, 1.2, 0.20, 0.86)
    return mask


def standing_stone(width, height, seed, lean):
    """A standing stone of a lost age, worn, some moss on its head."""
    thing = Thing(width, height, seed=seed)
    rng = np.random.default_rng(seed)
    half = width * 0.30
    cx = width / 2
    left = [(cx - half * (0.80 + 0.35 * rng.random() - 0.22 * t) + lean * t, height - 1 - (height - 6) * t)
            for t in (0.0, 0.3, 0.6, 0.86)]
    right = [(cx + half * (0.80 + 0.35 * rng.random() - 0.22 * t) + lean * t, height - 1 - (height - 6) * t)
             for t in (0.94, 0.62, 0.3, 0.0)]
    mask = thing.polygon(left + [(cx + lean - half * 0.2, 4)] + right)
    thing.part(mask, "stone", 4)
    thing.grain(mask, seed + 3, 8, 0.7, 0.24, 0.80)
    thing.moss(4, seed)
    thing.turf(1, width - 1, 7, seed)
    return thing.cells()


def ring_stone():
    """The great stone of the fell, nearer, carved with worn rings."""
    width, height = 58, 104
    thing = Thing(width, height)
    mask = thing.polygon([(11, 103), (8, 66), (13, 28), (20, 9), (31, 5), (41, 14), (47, 44), (50, 76), (49, 103)])
    thing.part(mask, "stone", 7)
    thing.grain(mask, 230, 11, 0.7, 0.24, 0.80)
    for cx, cy, sizes in ((28, 34, (9, 5)), (33, 60, (6,)), (25, 74, (4,))):
        for size in sizes:
            ring = thing.oval(cx - size, cy - size, cx + size, cy + size)
            ring &= ~thing.oval(cx - size + 1, cy - size + 1, cx + size - 1, cy + size - 1)
            lit = np.zeros(ring.shape, bool)
            lit[1:, 1:] = ring[:-1, :-1]
            thing.mark(lit & mask & ~ring, LEFT)
            thing.mark(ring & mask, UNDER)
    thing.moss(6, 231)
    thing.turf(2, width - 2, 10, 232)
    return thing.cells()


def branch(thing, x, y, angle, length, width, matter, depth, rng, bend=0.32, split=2):
    """A branch and those it carries, down to the twigs."""
    turn = (rng.random() - 0.5) * bend * 2
    points = [(x, y)]
    for _ in range(4):
        x, y = x + math.cos(angle) * length / 4, y - math.sin(angle) * length / 4
        angle += turn / 3
        points.append((x, y))
    thing.part(thing.stroke(points, width, max(1.0, width * 0.62)), matter, 2, cast=0, rim=width > 3)
    if depth == 0:
        return
    for index in range(split):
        way = (-1) ** index
        start = points[-1] if index < 2 else points[2]
        branch(thing, start[0], start[1], angle + way * (0.32 + 0.38 * rng.random()),
               length * (0.62 + 0.22 * rng.random()), max(1.0, width * 0.62), matter, depth - 1, rng, bend, split)


def dead_tree():
    """A dead tree, bare, bent by the wind."""
    thing = Thing(130, 146)
    rng = np.random.default_rng(306)
    trunk = arc([(58, 143), (54, 108), (66, 78)])
    thing.part(thing.stroke(trunk, 14, 8), "bark", 4)
    thing.part(thing.stroke([(52, 144), (56, 132)], 5, 8), "bark", 3, cast=0)
    thing.part(thing.stroke([(69, 144), (61, 130)], 5, 8), "bark", 3, cast=0)
    branch(thing, 66, 80, 1.95, 30, 6, "bark", 4, rng)
    branch(thing, 65, 82, 0.85, 34, 6.5, "bark", 4, rng)
    branch(thing, 59, 102, 2.7, 24, 4, "bark", 2, rng)
    thing.grain(thing.matter > 0, 307, 5, 0.35, 0.26, 0.86)
    thing.turf(38, 84, 9, 309)
    return thing.cells()


def tent(army):
    """The tent of an army: a round pavilion striped in its color, its door open on the dark, a pennon on its pole."""
    width, height = 148, 134
    thing = Thing(width, height)
    cx, apex, eave, foot = 74, 24, 74, 128
    y, x = np.mgrid[0:height, 0:width].astype(float)
    down = np.clip((y - apex) / (eave - apex), 0, 1)
    half = 5 + 53 * down ** 1.22
    roof = (y >= apex) & (y <= eave) & (np.abs(x - cx) <= half)
    wide = 52 + 7 * np.clip((y - eave) / (foot - eave), 0, 1)
    wall = (y > eave) & (y <= foot - np.abs(x - cx) * 0.03) & (np.abs(x - cx) <= wide)
    thing.part(thing.stroke([(cx, 4), (cx, 30)], 3, 3), "timber", 2)
    for mask, reach in ((wall, wide), (roof, half)):
        place = np.clip((x - cx) / reach, -1, 1)
        stripe = np.floor((np.arcsin(place) / math.pi + 0.5) * 11).astype(int) % 2
        fold = np.sin(np.arcsin(place) * 22)
        face = np.select([place < -0.42, place < 0.22, place < 0.70],
                         [LEFT, UP if mask is roof else FRONT, RIGHT], UNDER)
        face = np.where((fold > 0.72) & (face < UNDER), np.minimum(face + 1, UNDER), face)
        thing.matter[mask] = np.where(stripe == 1, number(army + ".left"), number("canvas.left"))[mask]
        thing.face[mask] = face[mask]
    under = wall & (y < eave + 5)
    thing.face[under] = np.maximum(thing.face[under], RIGHT)
    for index in range(-7, 8):
        middle = cx + index * 7.8
        valance = thing.polygon([(middle - 4, eave - 1), (middle + 4, eave - 1), (middle, eave + 7)])
        thing.part(valance & (np.abs(x - cx) <= 60), "cream" if index % 2 else army, 2, cast=1)
    door = thing.polygon([(cx - 4, eave + 10), (cx + 7, foot + 3), (cx - 17, foot + 3)])
    thing.mark(door, UNDER, "bark")
    flap = thing.polygon([(cx - 3, eave + 9), (cx + 8, foot + 2), (cx + 17, foot + 1)])
    thing.part(flap, "canvas", 3)
    thing.part(thing.polygon([(cx + 2, 5), (cx + 27, 10), (cx + 2, 16)]), army, 2)
    thing.turf(4, width - 4, 9, 334)
    return thing.cells()


def palisade():
    """A stretch of palisade: pointed logs of uneven heights, tied by ropes."""
    width, height = 150, 84
    thing = Thing(width, height)
    rng = np.random.default_rng(340)
    thing.part(thing.polygon([(4, 40), (146, 36), (146, 42), (4, 46)]), "timber", 3)
    x = 6
    while x < width - 14:
        wide = 10 + int(rng.integers(0, 4))
        top = 12 + int(rng.integers(0, 13))
        log = thing.polygon([(x, height - 1), (x, top + 9), (x + wide / 2, top), (x + wide, top + 9),
                             (x + wide, height - 1)])
        thing.part(log, "timber", 4, cast=2)
        thing.grain(log, 341 + x, 5, 0.22, 0.30, 0.84)
        for line in (45, 64):
            rope = log & thing.polygon([(x, line), (x + wide, line - 1), (x + wide, line + 3), (x, line + 4)])
            thing.part(rope, "straw", 2, cast=1)
        x += wide + 1
    thing.turf(1, width - 1, 11, 343)
    return thing.cells()


def spears(army):
    """Spears planted in the ground, a round shield of the army against them."""
    width, height = 84, 132
    thing = Thing(width, height)
    for foot, head in (((26, 128), (14, 12)), ((40, 129), (44, 4)), ((54, 128), (70, 17))):
        dx, dy = head[0] - foot[0], head[1] - foot[1]
        size = math.hypot(dx, dy)
        dx, dy = dx / size, dy / size
        neck = (head[0] - dx * 14, head[1] - dy * 14)
        thing.part(thing.stroke([foot, neck], 3, 3), "timber", 2, cast=1)
        thing.part(thing.polygon([head, (neck[0] - dy * 4, neck[1] + dx * 4), (neck[0] - dx * 5, neck[1] - dy * 5),
                                  (neck[0] + dy * 4, neck[1] - dx * 4)]), "iron", 2)
    round_shield(thing, 42, 100, 20, army)
    thing.turf(8, 76, 9, 351)
    return thing.cells()


def round_shield(thing, cx, cy, size, army, squash=1.0):
    """A round wooden shield: an iron rim, quarters in the color of an army, an iron boss."""
    tall = size * squash
    full = thing.oval(cx - size, cy - tall, cx + size, cy + tall)
    thing.part(full, "iron", 3)
    inside = thing.oval(cx - size + 3, cy - tall + 3, cx + size - 3, cy + tall - 3)
    thing.part(inside, "cream", 2, cast=0, rim=False)
    y, x = np.mgrid[0:thing.height, 0:thing.width]
    quarter = inside & ((x < cx) ^ (y < cy))
    thing.part(quarter, army, 2, cast=0, rim=False)
    for line in range(int(cx - size), int(cx + size), 6):
        thing.mark(inside & (x == line) & (thing.face == FRONT), RIGHT)
    thing.part(thing.oval(cx - 5, cy - 5 * squash, cx + 5, cy + 5 * squash), "iron", 3)


def torch():
    """A torch planted in the ground: a pole and its iron basket. The flame is another picture."""
    thing = Thing(26, 104)
    thing.part(thing.stroke([(13, 102), (13, 18)], 5, 4), "timber", 2)
    thing.grain(thing.matter > 0, 361, 4, 0.3)
    for line in (30, 34):
        thing.part(thing.polygon([(10, line), (16, line), (16, line + 1), (10, line + 1)]), "iron", 1, cast=1)
    thing.part(thing.polygon([(5, 8), (21, 8), (17, 21), (9, 21)]), "iron", 3)
    for x in (8, 12, 16):
        thing.mark(thing.polygon([(x, 11), (x + 1, 11), (x + 1, 18), (x, 18)]), UNDER, "bark")
    thing.part(thing.polygon([(4, 7), (22, 7), (22, 9), (4, 9)]), "iron", 2)
    thing.turf(3, 24, 6, 362)
    return thing.cells()


BANNER = (76, 176)
BANNER_FRAMES = 8


def banner(army, frame):
    """The banner of an army: a high pole and a crossbar, a long cloth with two tails that the wind swells. Its sign is
    a plain shape: a peak between two bars for the crimson, a lozenge over a wave for the azure."""
    width, height = BANNER
    thing = Thing(width, height)
    thing.part(thing.stroke([(38, 173), (38, 10)], 4, 4), "timber", 2)
    thing.part(thing.polygon([(38, 0), (42, 7), (38, 13), (34, 7)]), "iron", 2)
    top, tall, half = 20, 88, 23
    cloth = np.zeros((height, width), bool)
    phase = 2 * math.pi * frame / BANNER_FRAMES
    for line in range(tall):
        part = line / tall
        sway = 7.0 * part ** 1.5 * math.sin(phase - part * 3.6) + 3.0 * part
        lift = int(round(1.6 * part * math.cos(phase - part * 3.0)))
        for column in range(-half, half + 1):
            notch = tall - 17 + abs(column) * 0.74
            if line > notch:
                continue
            swell = math.sin(column * 0.23 - part * 2.6 + phase) * (0.25 + 0.95 * part)
            face = LEFT if swell < -0.52 else UP if swell < -0.12 else FRONT if swell < 0.42 else RIGHT \
                if swell < 0.86 else UNDER
            y = top + line - lift
            x = int(round(38 + column + sway))
            if not (0 <= y < height and 0 <= x < width):
                continue
            edge = abs(column) > half - 4 or line > notch - 4
            inner = abs(column) == half - 5 and line < notch - 4
            if army == "crimson":
                mark = 24 <= line <= 48 and abs(column) <= (line - 24) * 0.62 and \
                    not (line > 37 and abs(column) <= (line - 37) * 0.62)
                mark = mark or line in (15, 16, 17, 55, 56, 57) and abs(column) < 14
            else:
                mark = abs(column) + abs(line - 30) * 0.80 <= 12 and abs(column) + abs(line - 30) * 0.80 >= 6
                mark = mark or abs(line - 53 - 3.0 * math.sin(column * 0.45)) <= 1.6 and abs(column) < 16
            matter = "cream" if (edge or mark) and not inner else army
            thing.matter[y, x] = number(matter + ".left")
            thing.face[y, x] = face
            cloth[y, x] = True
    # A shift of whole pixels leaves a line empty here and there: it takes the line above.
    for y in range(top + 1, top + tall - 20):
        gap = cloth[y - 1] & ~cloth[y]
        if gap.sum() > half:
            thing.matter[y, gap], thing.face[y, gap] = thing.matter[y - 1, gap], thing.face[y - 1, gap]
            cloth[y] |= gap
    thing.part(thing.stroke([(11, 19), (65, 19)], 4, 4), "timber", 2, cast=2)
    for x in (10, 66):
        thing.part(thing.oval(x - 2, 17, x + 2, 21), "iron", 2)
    thing.turf(26, 52, 7, 372)
    return thing.cells()


def rocks(width, height, prefix, seed, boxes):
    """A group of rocks half buried in the grass, moss on their tops."""
    thing = Thing(width, height, prefix)
    for index, box in enumerate(boxes):
        boulder(thing, box, "stone", seed + index * 5)
    thing.moss(6 if prefix else 4, seed + 1, slope=4)
    thing.turf(2, width - 2, height * 0.17, seed + 2)
    return thing.cells()


def grass(width, height, seed, blades, prefix="near."):
    """A tuft of high grass."""
    thing = Thing(width, height, prefix)
    rng = np.random.default_rng(seed)
    for index in range(blades):
        x = width * (0.22 + 0.56 * rng.random())
        lean = (x - width / 2) * (0.5 + 0.5 * rng.random()) + (rng.random() - 0.5) * 12
        tall = height * (0.50 + 0.46 * rng.random())
        points = arc([(x, height - 2), (x + lean * 0.25, height - tall * 0.7), (x + lean, height - tall)], 10)
        mask = thing.stroke(points, 2.6 if prefix else 1.6, 1.0)
        thing.matter[mask] = number(prefix + "straw.left")
        thing.face[mask] = (LEFT, FRONT, RIGHT, UNDER, UP)[index % 5]
    thing.turf(2, width - 2, 6 if prefix else 4, seed + 1)
    return thing.cells()


def wheel():
    """A broken cart wheel half buried, a piece of its rim and two of its spokes gone."""
    width, height = 96, 66
    thing = Thing(width, height, "near.")
    cx, cy, size = 46, 46, 40
    ring = thing.oval(cx - size, cy - size, cx + size, cy + size) & \
        ~thing.oval(cx - size + 7, cy - size + 7, cx + size - 7, cy + size - 7)
    gap = thing.polygon([(cx, cy), (cx + 60, cy - 62), (cx + 60, cy - 20)])
    for index in range(10):
        angle = math.pi * 2 * index / 10 + 0.2
        length = 0.42 if index in (8,) else 0.92
        end = (cx + math.cos(angle) * size * length, cy + math.sin(angle) * size * length)
        thing.part(thing.stroke([(cx, cy), end], 5, 4), "timber", 2)
    thing.part(ring & ~gap, "timber", 4)
    band = thing.oval(cx - size, cy - size, cx + size, cy + size) & \
        ~thing.oval(cx - size + 2, cy - size + 2, cx + size - 2, cy + size - 2) & ~gap
    thing.part(band, "iron", 1, cast=1)
    thing.part(thing.oval(cx - 8, cy - 8, cx + 8, cy + 8), "timber", 4)
    thing.part(thing.oval(cx - 3, cy - 3, cx + 3, cy + 3), "iron", 2)
    thing.turf(0, width, 15, 402)
    return thing.cells()


def lost_shield():
    """A shield left in the grass, tilted, a broken arrow in it."""
    width, height = 72, 50
    thing = Thing(width, height, "near.")
    y, x = np.mgrid[0:height, 0:width]
    full = thing.oval(10, 8, 60, 46)
    thing.part(full, "iron", 3)
    inside = thing.oval(13, 11, 57, 43)
    thing.part(inside, "azure", 3, cast=0)
    for line in range(16, 60, 7):
        thing.mark(inside & (x == line), UNDER)
    band = inside & (np.abs((x - 35) * 0.5 + (y - 27)) < 4)
    thing.part(band, "timber", 2, cast=1)
    thing.part(thing.oval(28, 20, 42, 33), "iron", 4)
    thing.part(thing.stroke([(48, 20), (60, 4)], 2, 2), "timber", 1)
    thing.turf(2, width - 2, 15, 412)
    return thing.cells()


def great_tree():
    """The great tree at the edge of the arena, very near: its trunk, which leaves the frame by the top at every view,
    and one long branch over the fell, bare but for a few twigs, with moss on its bark."""
    width, height = 300, 440
    thing = Thing(width, height, "near.")
    rng = np.random.default_rng(420)
    thing.part(thing.polygon([(30, -30), (28, 160), (32, 258), (28, 348), (8, 420), (2, 439), (132, 439), (112, 408),
                              (98, 348), (94, 258), (98, 160), (104, -30)]), "bark", 16)
    thing.part(thing.stroke(arc([(84, 186), (150, 164), (214, 130)]), 24, 9), "bark", 7, cast=3)
    branch(thing, 212, 131, 0.25, 44, 8, "bark", 3, rng, 0.4)
    branch(thing, 160, 158, -0.45, 38, 6, "bark", 2, rng, 0.3)
    branch(thing, 128, 170, 1.05, 40, 7, "bark", 2, rng, 0.3)
    whole_tree = thing.matter > 0
    thing.grain(whole_tree, 421, 12, 0.18, 0.34, 0.80)
    thing.grain(whole_tree, 422, 5, 0.14, 0.24, 0.90)
    thing.mark(thing.oval(50, 264, 72, 300), UNDER)
    thing.part(thing.oval(47, 260, 75, 304) & ~thing.oval(52, 266, 71, 298), "bark", 3, cast=0)
    y, x = np.mgrid[0:height, 0:width]
    crust = whole_tree & (x < 32 + 16 * noise(x, y, 18, 300, 426, 0.7)) & (noise(x, y, 24, 300, 423, 0.6) > 0.60)
    thing.matter[crust] = number("near.moss.left")
    thing.face[crust] = np.where(x[crust] < 36, LEFT, FRONT)
    thing.moss(5, 424, box=(98, 88, 300, 198), slope=3)
    thing.turf(0, 146, 20, 425)
    return thing.cells()


# --- The living things ------------------------------------------------------------------------------------------------

CROW = (32, 24)


def crow(kind, frame):
    """A crow, looking to the right: flying (six frames of a wing beat), standing, looking back, pecking."""
    width, height = CROW
    thing = Thing(width, height)
    if kind == "fly":
        # How high the tips of the wings are above the shoulder, and how far back.
        high, back = ((10, 5), (7, 1), (0, -2), (-8, 0), (-6, 4), (3, 7))[frame]
        body = 12 + (high < -2) - (high > 5)
        for shift, near in ((4, False), (0, True)):
            tip = body - high * (1.0 if near else 0.8)
            wrist = body - high * 0.55
            wing = thing.polygon([(19 + shift, body), (17 + shift, wrist - 1), (11 + shift - back, tip),
                                  (9 + shift - back, tip + 2), (8 + shift - back, tip + 1),
                                  (10 + shift - back / 2, wrist + 2),
                                  (11 + shift, body + 1)])
            if near:
                thing.part(thing.polygon([(1, body + 1), (8, body - 1), (19, body - 2), (24, body - 1), (21, body + 3),
                                          (12, body + 4), (7, body + 2)]), "crow", 2, cast=0)
                thing.part(thing.oval(20, body - 4, 26, body + 1), "crow", 2, cast=0)
                thing.part(thing.stroke([(26, body - 1), (29, body)], 1, 1), "iron", 1, cast=0, rim=False)
            thing.part(wing, "crow", 2, cast=0)
            thing.mark(wing & (thing.face == FRONT), LEFT if near else UNDER)
        return thing.cells()
    thing.part(thing.stroke([(14, 18), (14, 23)], 1, 1), "iron", 1, cast=0)
    thing.part(thing.stroke([(17, 18), (17, 23)], 1, 1), "iron", 1, cast=0)
    if kind == "peck":
        thing.part(thing.polygon([(4, 8), (10, 9), (20, 13), (22, 18), (15, 20), (9, 15)]), "crow", 3, cast=0)
        thing.part(thing.oval(20, 15, 26, 21), "crow", 2, cast=0)
        thing.part(thing.stroke([(26, 20), (27, 23)], 1, 1), "iron", 1, cast=0, rim=False)
        return thing.cells()
    thing.part(thing.polygon([(3, 19), (9, 12), (17, 9), (21, 12), (20, 18), (14, 20), (8, 18)]), "crow", 3, cast=0)
    thing.part(thing.polygon([(5, 18), (10, 12), (17, 12), (16, 16), (10, 18)]), "crow", 2, cast=0)
    thing.part(thing.oval(17, 4, 24, 11), "crow", 3, cast=0)
    beak = [(24, 8), (28, 9)] if kind == "stand" else [(17, 8), (13, 9)]
    thing.part(thing.stroke(beak, 2, 1), "iron", 1, cast=0, rim=False)
    return thing.cells()


FLAME = (28, 40)
FLAME_FRAMES = 8


def flame(frame):
    """A flame of the torches, eight frames that loop: three tongues that rise, in whole tones. It gives its own light:
    neither the palette nor a tint changes it."""
    width, height = FLAME
    y, x = np.mgrid[0:height, 0:width].astype(float)
    phase = frame / FLAME_FRAMES
    up = np.maximum(0.0, (height - 2 - y) / (height - 4))
    sway = 2.6 * up ** 1.4 * np.sin(2 * math.pi * (phase - up * 0.9)) + 1.2 * up * np.sin(4 * math.pi * phase - up * 7)
    rise = noise(x, y + phase * 32, 8, 32, 431, 0.8)
    # The noise climbs by one whole period of its cells in the loop, so that the last frame leads to the first.
    again = noise(x, y + phase * 32 - 32, 8, 32, 431, 0.8)
    flick = rise * (1 - phase) + again * phase
    half = 9.6 * np.clip(1 - up, 0, 1) ** 0.62 * np.clip(up * 6 + 0.45, 0, 1)
    body = half + 5.0 * (flick - 0.5) * np.clip(up * 2, 0, 1) - np.abs(x - width / 2 + 0.5 - sway)
    heat = body / 7.5 - up * 0.24
    image = np.zeros((height, width, 4), np.uint8)
    for limit, color in ((0.0, (176, 44, 24)), (0.12, (234, 96, 28)), (0.34, (255, 166, 44)), (0.62, (255, 224, 110)),
                         (0.92, (255, 250, 214))):
        image[(body > 0.4) & (heat > limit - 0.24) & (y < height - 2)] = color + (255,)
    return Image.fromarray(image, "RGBA")


def strip_of(frames):
    """Pictures side by side."""
    width, height = frames[0].size
    result = Image.new("RGBA", (width * len(frames), height))
    for index, frame in enumerate(frames):
        result.paste(frame, (index * width, 0))
    return result


def leaves():
    """The dry leaves the wind carries over the moor: six frames of a leaf that turns over, in cells of 8 pixels."""
    shapes = (("..DDL..", ".DMMLL.", "DMMLLL.", ".DMML.."), (".DDLL..", "DMMMLL.", ".DDDL.."), ("DDMMLL.", ".DDDL.."),
              ("DDDDMM.",), (".DDDM..", "DDMMMM.", "..DDD.."), ("..DMM..", ".DDMMM.", "DDDMMM.", "..DDM.."))
    colors = {"D": (126, 74, 38, 255), "M": (184, 114, 48, 255), "L": (222, 164, 74, 255)}
    cells = []
    for shape in shapes:
        cell = Image.new("RGBA", (8, 8))
        for y, row in enumerate(shape):
            for x, dot in enumerate(row):
                if dot in colors:
                    cell.putpixel((x, y + (8 - len(shape)) // 2), colors[dot])
        cells.append(cell)
    return strip_of(cells)


def fireflies():
    """A firefly of the night: four frames, from its faintest to its brightest, in cells of 9 pixels. It gives its own
    light."""
    cells = []
    for halo, core in ((0, 150), (36, 210), (78, 255), (120, 255)):
        cell = Image.new("RGBA", (9, 9))
        draw = ImageDraw.Draw(cell)
        if halo:
            draw.ellipse([1, 1, 7, 7], fill=(150, 214, 84, halo // 2))
            draw.ellipse([2, 2, 6, 6], fill=(182, 236, 104, halo))
        draw.rectangle([4, 3, 4, 5], fill=(214, 250, 132, core))
        draw.rectangle([3, 4, 5, 4], fill=(214, 250, 132, core))
        draw.point((4, 4), fill=(250, 255, 214, core))
        cells.append(cell)
    return strip_of(cells)


def embers():
    """The embers of the torches, from white hot to dark, in cells of 4 pixels."""
    cells = []
    for color, size in (((255, 246, 190), 2), ((255, 196, 84), 2), ((248, 120, 40), 2), ((170, 50, 30), 1)):
        cell = Image.new("RGBA", (4, 4))
        ImageDraw.Draw(cell).rectangle([1, 1, size, size], fill=color + (255,))
        cells.append(cell)
    return strip_of(cells)


# --- The weather ------------------------------------------------------------------------------------------------------

BOLT = (96, 176)


def bolt(seed):
    """A lightning in the far sky: a broken line that forks, white, in a thin blue light."""
    width, height = BOLT
    rng = np.random.default_rng(seed)
    image = Image.new("RGBA", BOLT)
    draw = ImageDraw.Draw(image)

    def broken(start, end, rough):
        points = [start, end]
        while rough > 1.2:
            middle = []
            for (ax, ay), (bx, by) in zip(points, points[1:]):
                middle += [(ax, ay), ((ax + bx) / 2 + (rng.random() - 0.5) * rough * 2, (ay + by) / 2
                                      + (rng.random() - 0.5) * rough * 0.5)]
            points = middle + [points[-1]]
            rough *= 0.60
        return points

    trunk = broken((width / 2 + (rng.random() - 0.5) * 20, 0), (width / 2 + (rng.random() - 0.5) * 36, height - 1), 15)
    forks = []
    for _ in range(3):
        spot = trunk[int(len(trunk) * (0.2 + 0.5 * rng.random()))]
        way = 1 if rng.random() < 0.5 else -1
        end = (spot[0] + way * (14 + 22 * rng.random()), min(height - 4, spot[1] + 28 + 34 * rng.random()))
        forks.append(broken(spot, end, 7))
    for wide, color in ((7, (92, 118, 236, 46)), (4, (150, 178, 255, 120))):
        layer = Image.new("RGBA", BOLT)
        pen = ImageDraw.Draw(layer)
        pen.line(trunk, fill=color, width=wide)
        for fork in forks:
            pen.line(fork, fill=color, width=max(1, wide - 3))
        image.alpha_composite(layer)
    for fork in forks:
        draw.line(fork, fill=(214, 226, 255, 255), width=1)
    draw.line(trunk, fill=(255, 255, 255, 255), width=2)
    return image


def raindrop():
    """A drop of rain drawn as a streak that points to the right, its head brighter."""
    image = Image.new("RGBA", (16, 1))
    for x in range(16):
        image.putpixel((x, 0), (206, 222, 244, int(60 + 13 * x)))
    return image


def snowflakes():
    """Three flakes of snow, in cells of 6 pixels."""
    cells = []
    for shape in (("..", "22", "22"), (".121.", "12221", "22222", "12221", ".121."),
                  ("..2..", ".121.", "21212", ".121.", "..2..")):
        cell = Image.new("RGBA", (6, 6))
        for y, row in enumerate(shape):
            for x, dot in enumerate(row):
                if dot in "12":
                    cell.putpixel((x + (6 - len(row)) // 2, y), (248, 251, 255, 255 if dot == "2" else 168))
        cells.append(cell)
    return strip_of(cells)


def splash():
    """The splash of a drop on the ground: a point, a crown, a ring that opens, in cells of 12 by 7 pixels, the middle
    of its bottom where the drop fell."""
    shapes = ((".....22.....",), ("....2..2....", "...2.22.2...", "....2222...."),
              ("..2......2..", ".2..1111..2.", "..11....11.."), ("..11111111..", ".1........1.", "..11111111.."))
    cells = []
    for shape in shapes:
        cell = Image.new("RGBA", (12, 7))
        for y, row in enumerate(shape):
            for x, dot in enumerate(row):
                if dot in "12":
                    cell.putpixel((x, 7 - len(shape) + y), (214, 228, 246, 210 if dot == "2" else 110))
        cells.append(cell)
    return strip_of(cells)


def veil(rows):
    """A veil of haze, white, repeated over the width of the frame, its opacity by line: (line, opacity) stops."""
    image = Image.new("RGBA", (128, rows[-1][0] + 1))
    for y in range(image.height):
        for (start, first), (end, second) in zip(rows, rows[1:]):
            if start <= y <= end:
                part = (y - start) / (end - start)
                opacity = round((first + (second - first) * part) * 48) / 48
        for x in range(image.width):
            image.putpixel((x, y), (255, 255, 255, int(opacity * 255 + 0.5)))
    return image


def mist():
    """Banks of mist or of dust, white, long and flat, thin on their upper and lower edges."""
    height = 80
    y, x = np.mgrid[0:height, 0:STRIP].astype(float)
    body = 0.55 * noise(x, y, 200, STRIP, 601, 5.0) + 0.30 * noise(x, y, 78, STRIP, 602, 3.6)
    body += 0.15 * noise(x, y, 30, STRIP, 603, 2.6)
    edge = np.sin(math.pi * (y + 0.5) / height) ** 0.8
    value = np.clip((body - 0.34) * 2.4, 0, 1) * edge
    image = np.full((height, STRIP, 4), 255, np.uint8)
    image[..., 3] = np.floor(np.floor(value * 18 + 0.5) / 18 * 255 + 0.5)
    return Image.fromarray(image, "RGBA")


def grit():
    """A grain the gale carries: a short streak that points to the right."""
    image = Image.new("RGBA", (10, 1))
    for x in range(10):
        image.putpixel((x, 0), (255, 242, 212, 70 + 18 * x))
    return image


def dust_puffs():
    """Rolling puffs of dust, three shapes, in cells of 40 by 24 pixels."""
    cells = []
    for seed in (611, 612, 613):
        rng = np.random.default_rng(seed)
        y, x = np.mgrid[0:24, 0:40].astype(float)
        body = np.zeros(x.shape)
        for _ in range(7):
            cx, cy, size = 9 + 22 * rng.random(), 10 + 6 * rng.random(), 5 + 4.5 * rng.random()
            body = np.maximum(body, 1 - np.hypot((x - cx) / 1.35, y - cy) / size)
        body -= 0.16 * noise(x, y, 6, 40, seed, 1.0)
        image = np.zeros((24, 40, 4), np.uint8)
        for limit, color, alpha in ((0.02, (226, 202, 164), 90), (0.18, (240, 220, 186), 150),
                                    (0.40, (255, 240, 210), 200)):
            image[body > limit] = color + (alpha,)
        cells.append(Image.fromarray(image, "RGBA"))
    return strip_of(cells)


def tumbleweed():
    """A dry tuft the gale rolls over the moor: a ball of crossed twigs."""
    size = 22
    image = Image.new("RGBA", (size, size))
    draw = ImageDraw.Draw(image)
    rng = np.random.default_rng(621)
    middle = size / 2 - 0.5
    for index in range(34):
        first, turn = rng.random() * 2 * math.pi, 1.2 + 1.8 * rng.random()
        reach = 1.5 + 8.4 * rng.random() ** 0.6
        points = [(middle + math.cos(first + turn * part / 5) * reach * (0.75 + 0.25 * math.sin(part)),
                   middle + math.sin(first + turn * part / 5) * reach) for part in range(6)]
        draw.line(points, fill=((96, 70, 40, 255), (146, 112, 62, 255), (184, 148, 88, 255))[index % 3], width=1)
    return image


# What the weather carries at each depth: what it is, how large (from, to, in meters) and how opaque.
FALLS = {
    "rain-far": ("far drops of the rain", 0.55, 0.62, 0.42), "rain-middle": ("drops of the rain behind the soldiers",
                                                                            0.52, 0.60, 0.46),
    "rain-near": ("drops of the rain nearer than the soldiers", 0.50, 0.60, 0.40),
    "snow-far": ("far flakes of the snow", 0.10, 0.17, 0.85), "snow-middle": ("flakes of the snow behind the soldiers",
                                                                             0.08, 0.13, 0.95),
    "snow-near": ("flakes of the snow nearer than the soldiers", 0.06, 0.10, 0.90),
    "grit-far": ("far grains of the dust", 0.25, 0.60, 0.70), "grit-middle": ("grains of the dust behind the soldiers",
                                                                            0.20, 0.50, 0.85),
    "grit-near": ("grains of the dust nearer than the soldiers", 0.18, 0.36, 0.80),
    "puffs-middle": ("puffs of the dust behind the soldiers", 1.3, 2.6, 0.55),
    "puffs-near": ("puffs of the dust nearer than the soldiers", 0.9, 1.5, 0.30),
}


def falls():
    """Writes the particle files of the rain with its splashes, of the snow and of the dust."""
    for name, (what, small, large, opacity) in FALLS.items():
        rain, grit_of, puffs = name.startswith("rain"), name.startswith("grit"), name.startswith("puffs")
        document = {"format": "lionengine.particles", "version": 1,
                    "comment": "The " + what + ": the stage gives the wind, the density and the place."}
        if rain:
            document.update({"direction": {"angle": -90, "spread": 4}, "speed": [11.0, 13.5], "life": 12})
            document.update({"gravity": [0, -9.8], "drag": 0.8})
        elif grit_of:
            document.update({"direction": {"angle": 0, "spread": 24}, "speed": [1.0, 4.0], "life": 12})
            document.update({"gravity": [0, -1.2], "drag": 2.5})
        elif puffs:
            document.update({"direction": {"angle": 0, "spread": 40}, "speed": [0.0, 1.6], "life": 14})
            document.update({"drag": 0.6})
        else:
            document.update({"direction": {"angle": 0, "spread": 360}, "speed": [0.0, 0.6], "life": 40})
            document.update({"gravity": [0, -9.8], "drag": 7})
        document.update({"size": {"start": [small, large], "end": [small, large]},
                         "opacity": {"start": opacity, "end": opacity}})
        if rain or grit_of:
            document["rotation"] = {"aligned": True}
        elif puffs:
            document["rotation"] = {"start": [-14, 14], "spin": [-16, -4]}
            document["frames"] = {"first": 0, "last": 2, "choice": "RANDOM"}
        else:
            document["frames"] = {"first": 0, "last": 2, "choice": "RANDOM"}
        write_json(name + ".json", document)
    write_json("splash.json", {
        "format": "lionengine.particles", "version": 1,
        "comment": "The splashes of the rain: the stage bursts one where each drop lands.",
        "speed": 0, "life": 0.28, "size": {"start": 0.225, "end": 0.225},
        "frames": {"first": 0, "last": 3, "choice": "LIFE"}})


# --- The sun, the moon and the glows ----------------------------------------------------------------------------------

def disc(size, tone):
    """A round picture. tone: the color of a pixel from its place in the disc, both in [-1, 1]."""
    image = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            u, v = (x + 0.5) / size * 2 - 1, (y + 0.5) / size * 2 - 1
            if u * u + v * v <= 1:
                image.putpixel((x, y), tone(u, v))
    return image


def sun():
    """The disc of the sun, white: the tint of the group `sun` gives it the color of the hour."""
    def tone(u, v):
        away = math.hypot(u, v)
        return (255, 255, 255, 255) if away < 0.86 else (236, 236, 236, 255)
    return disc(44, tone)


def moon():
    """The moon, three quarters full, its seas and its craters; the part in the night is empty."""
    seas = ((-0.18, -0.34, 0.34, 0.26), (0.16, -0.12, 0.26, 0.30), (-0.30, 0.10, 0.22, 0.18), (0.30, 0.34, 0.18, 0.14),
            (0.44, -0.44, 0.14, 0.12))
    craters = ((-0.06, 0.58, 0.13), (0.54, 0.06, 0.09), (-0.44, -0.10, 0.07), (0.20, 0.66, 0.07), (0.62, -0.20, 0.06))

    def tone(u, v):
        edge = -0.40 * math.sqrt(max(0.0, 1 - v * v))
        if u < edge:
            return (0, 0, 0, 0)
        value = 238 if u > edge + 0.20 else 206 if u > edge + 0.09 else 160
        for cx, cy, rx, ry in seas:
            if ((u - cx) / rx) ** 2 + ((v - cy) / ry) ** 2 < 1:
                value -= 32
                break
        for cx, cy, size in craters:
            away = math.hypot(u - cx, v - cy)
            if away < size:
                value = 252 if away < size * 0.6 else value - 24
        return (value, min(255, value + 4), min(255, value + 14), 255)
    return disc(46, tone)


def glow(width, height, power, steps, strength):
    """A soft light, white, in rings: strongest in the middle, none on the border. It is drawn with the additive blend
    or over the sky, tinted."""
    y, x = np.mgrid[0:height, 0:width].astype(float)
    away = np.hypot((x + 0.5) / width * 2 - 1, (y + 0.5) / height * 2 - 1)
    value = np.clip(1 - away, 0, 1) ** power
    value = np.floor(value * steps + 0.5) / steps
    image = np.full((height, width, 4), 255, np.uint8)
    image[..., 3] = np.floor(value * strength * 255 + 0.5)
    image[image[..., 3] == 0] = 0
    return Image.fromarray(image, "RGBA")


def shadow():
    """The shadow of a thing on the ground: a flat dark blue oval, softer at its border."""
    image = Image.new("RGBA", (96, 16))
    draw = ImageDraw.Draw(image)
    draw.ellipse([0, 0, 95, 15], fill=(16, 22, 44, 52))
    draw.ellipse([9, 2, 86, 13], fill=(16, 22, 44, 96))
    return image


# --- Where things stand ----------------------------------------------------------------------------------------------

# Every thing that stands on the ground: its picture, and the distance of the camera its size is drawn for. A sprite of
# a depth layer takes the scale distance / 10, so that it is drawn pixel for pixel at the closest view.
PROPS = {
    "banner-crimson": 12.5, "banner-azure": 12.5, "tent-crimson": 16.0, "tent-azure": 16.0, "palisade": 15.0,
    "spears-crimson": 13.0, "spears-azure": 13.0, "torch": 12.0, "stone-tall": 24.0, "stone-bent": 24.0,
    "stone-low": 24.0, "stone-ring": 17.0, "dead-tree": 18.0, "rocks": 14.0, "tuft": 14.0,
    "tuft-low": 14.0,
    "near-rocks": 7.5, "near-rock": 7.5, "near-grass": 7.5, "near-tuft": 7.5, "near-wheel": 7.5, "near-shield": 7.5,
    "near-tree": 7.0,
}

# The places the pictures were composed for: x in meters, 0 in the middle of the arena, to the right; z in meters, 0
# under the soldiers, away from the viewer. The foreground (z below 0) stays under the feet or at the sides; the last
# ones come into the frame when the camera goes back.
PLACES = (
    ("stone-low", -5.4, 15.0), ("stone-tall", -3.7, 14.0), ("stone-bent", 3.1, 14.0), ("stone-tall", 4.8, 14.6),
    ("stone-low", 6.5, 15.4), ("dead-tree", 5.6, 8.0), ("stone-ring", -4.8, 7.4),
    ("palisade", -11.2, 7.0), ("palisade", 11.2, 7.0), ("tent-crimson", -8.3, 6.0), ("tent-azure", 8.3, 6.0),
    ("rocks", -7.7, 4.4), ("rocks", 9.6, 4.0),
    ("tuft-low", -2.2, 9.5), ("tuft", -3.1, 8.6), ("tuft-low", 0.4, 11.0), ("tuft-low", 2.1, 8.4), ("tuft", 3.7, 6.8),
    ("tuft-low", 3.2, 6.4), ("tuft", -2.9, 4.6), ("tuft-low", -3.4, 4.2), ("tuft", 4.7, 3.4), ("tuft", -5.8, 5.2),
    ("tuft-low", 6.9, 4.8), ("tuft", 7.4, 5.4), ("tuft-low", 0.9, 5.2),
    ("spears-crimson", -6.6, 3.2), ("spears-azure", 6.6, 3.2),
    ("banner-crimson", -5.25, 2.5), ("banner-azure", 5.25, 2.5), ("torch", -4.2, 2.0), ("torch", 4.2, 2.0),
    ("near-rock", 6.9, -3.4), ("near-grass", 3.75, -2.5), ("near-tuft", 2.75, -2.5), ("near-wheel", -7.3, -3.6),
    ("near-tuft", -3.3, -2.5), ("near-shield", -2.9, -3.6), ("near-rock", -6.1, -2.5), ("near-grass", 6.4, -2.5),
    ("near-tree", -6.55, -3.0),
    ("near-rocks", -6.3, -5.2), ("near-rock", -3.2, -5.0), ("near-tuft", -1.3, -4.9), ("near-grass", 2.4, -4.8),
    ("near-rock", 3.7, -5.0),
    ("near-grass", -3.6, -7.6), ("near-rock", 2.7, -8.2), ("near-tuft", 0.2, -8.4),
    ("near-tuft", 5.6, -7.3), ("near-grass", 6.6, -8.6), ("near-rock", -7.0, -8.3),
)

# The far layers: the distance of each, its offset sideways (the column of the picture on the left side of the frame
# when the camera is in the middle), and the line of its foot, or of its top for the sky, at the closest view.
LAYERS = (("stars", None, 0, 0), ("clouds", 640.0, 150, 24), ("mountains", 160.0, 64, 206), ("hills", 80.0, 64, 212),
          ("forest", 45.0, 64, 224))
CLOUD_DRIFT = -3.0


def far_layers():
    """The pictures of the far layers. The camera only moves a little: of the land, 768 columns are all it ever shows,
    and of the stars, which do not move, the width of the frame. The clouds drift, and go round their whole picture."""
    first = (STRIP - SHOWN) // 2
    result = {"stars": stars()[:, :WIDTH], "clouds": clouds(), "overcast": overcast()}
    for name, cells in (("mountains", mountains()), ("hills", hills()), ("forest", forest())):
        result[name] = cells[:, first:first + SHOWN]
    return result


def things():
    """The pictures of the things that stand on the ground, in the materials of the palette; the banners as sheets."""
    result = {}
    for army in ("crimson", "azure"):
        result["banner-" + army] = np.concatenate([banner(army, frame) for frame in range(BANNER_FRAMES)], axis=1)
        result["tent-" + army] = tent(army)
        result["spears-" + army] = spears(army)
    result.update({
        "palisade": palisade(), "torch": torch(), "stone-tall": standing_stone(36, 62, 201, 2),
        "stone-bent": standing_stone(34, 50, 205, -3), "stone-low": standing_stone(30, 42, 209, 1),
        "stone-ring": ring_stone(), "dead-tree": dead_tree(),
        "rocks": rocks(70, 40, "", 501, [(6, 12, 40, 38), (34, 18, 62, 38)]),
        "tuft": grass(30, 24, 541, 13, ""), "tuft-low": grass(26, 16, 545, 10, ""),
        "near-rocks": rocks(150, 66, "near.", 511, [(12, 14, 76, 62), (66, 4, 128, 62), (104, 30, 142, 62)]),
        "near-rock": rocks(80, 40, "near.", 521, [(8, 8, 58, 38), (44, 18, 74, 38)]),
        "near-grass": grass(64, 46, 531, 26), "near-tuft": grass(44, 30, 535, 16), "near-wheel": wheel(),
        "near-shield": lost_shield(), "near-tree": great_tree(),
        "crow": np.concatenate([crow("fly", frame) for frame in range(6)]
                               + [crow(kind, 0) for kind in ("stand", "back", "peck")], axis=1),
    })
    return result


def lights():
    """The pictures that keep their colors, or take a tint: the sky lights, the fire, the particles."""
    return {"sun": sun(), "moon": moon(), "glow": glow(192, 192, 1.7, 18, 0.80),
            "horizon-glow": glow(640, 220, 1.4, 22, 0.72).crop((0, 0, 640, 126)),
            "flame": strip_of([flame(frame) for frame in range(FLAME_FRAMES)]), "leaves": leaves(),
            "fireflies": fireflies(),
            "bolt": strip_of([bolt(seed) for seed in (511, 514, 520)]), "raindrop": raindrop(),
            "snowflakes": snowflakes(), "splash": splash(), "mist": mist(),
            "veil-far": veil(((0, 0.58), (90, 0.76), (183, 0.96))),
            "veil-near": veil(((0, 0.10), (20, 0.56), (70, 0.82), (100, 0.78), (140, 0.18), (160, 0.0))),
            "grit": grit(), "dust-puffs": dust_puffs(), "tumbleweed": tumbleweed(),
            "embers": embers(), "shadow": shadow()}


# --- The far battle ---------------------------------------------------------------------------------------------------

# A company: some men of an army in one picture, who look to the enemy: the crimson ones to the right. The poses follow
# each other in a row, and the rows are two companies on the rise, then two on the moor, nearer and larger.
COMPANY = (42, 28)
POSES = (("stand", 2), ("march", 4), ("fight", 4), ("cheer", 2))
RIDERS = (56, 24)
TRACE = (14, 10)
# The rises the far row stands on: the middle of each from that of the picture, half its width and its height, in
# pixels. The game places the men with the same numbers.
RISES = ((-92, 137, 14), (107, 122, 11))
RISE = (460, 16)


class Troop:
    """A small picture in the materials of the far battle, drawn point by point."""

    def __init__(self, size, row):
        self.cells = np.zeros((size[1], size[0]), int)
        self.row = row

    def matter(self, name):
        """The number of a material: that of the row for the armies and what they bear."""
        head = name.split(".")[0]
        return number("war." + (self.row + "." if head in ("crimson", "azure", "steel", "hide") else "") + name)

    def box(self, x, y, width, height, name):
        """Fills a box, cut at the edges."""
        self.cells[max(0, y):max(0, y + height), max(0, x):max(0, x + width)] = self.matter(name)

    def line(self, start, end, name):
        """Draws a line one pixel wide."""
        steps = max(abs(end[0] - start[0]), abs(end[1] - start[1]), 1)
        for step in range(steps + 1):
            x = math.floor(start[0] + (end[0] - start[0]) * step / steps + 0.5)
            y = math.floor(start[1] + (end[1] - start[1]) * step / steps + 0.5)
            self.box(x, y, 1, 1, name)

    def ground(self, x, y, width):
        """Draws the shadow on the grass."""
        self.cells[y, max(0, x):x + width] = number("turf.shade")


def soldier(troop, x, foot, army, pose, frame, arm):
    """A man of a company, who looks to the right: his feet on the line `foot`, his body from the column x."""
    small = troop.row == "rise"
    wide, body, legs = (3, 4, 3) if small else (4, 5, 4)
    lift = {"march": (0, 0, 1, 0), "fight": (0, 0, 1, 0), "cheer": (0, 1), "stand": (0, 0)}[pose][frame]
    lean = 1 if pose == "fight" and frame in (1, 2) else 0
    steps = {"march": ((-1, wide), (0, wide - 1), (1, 1), (0, wide - 1)),
             "fight": ((0, wide - 1), (-1, wide), (-1, wide), (0, wide - 1))}
    troop.ground(x - 1, foot, wide + 3)
    for leg in steps.get(pose, ((0, wide - 1),) * 2)[frame]:
        troop.box(x + leg, foot - legs, 1, legs, "hide.under")
    top = foot - legs - body - lift
    x += lean
    troop.box(x, top, wide, body, army + ".front")
    troop.box(x, top, 1, body, army + ".under")
    troop.box(x + 1, top, wide - 1, 1, army + ".up")
    head = 2 if small else 3
    troop.box(x + 1, top - head, 2 if small else 3, head, "steel.front")
    troop.box(x + 1, top - head, 2 if small else 3, 1, "steel.up")
    hand = (x + wide, top + 2)
    tall = body + legs + head
    if arm == "flag":
        troop.line((x, foot - 1), (x, foot - tall - 9 - lift), "hide.front")
        for column in range(7):
            wave = (0, 0, 1, 1, 0, 0, 1)[(column + frame * 2) % 7]
            troop.box(x - 1 - column, foot - tall - 9 - lift + wave, 1, 5, army + (".up" if column < 5 else ".front"))
        troop.box(x - 4, foot - tall - 7 - lift, 2, 1, "cream.up")
    elif arm == "torch":
        troop.line(hand, (hand[0] + 1, top - head - 1), "hide.front")
        troop.box(hand[0] + 1, top - head - 3 + frame % 2, 1, 2, "fire")
        troop.box(hand[0] + frame % 2, top - head - 2, 1, 1, "fire")
    elif arm == "spear":
        tip = {"fight": ((5, 1), (8, 2), (6, 1), (4, 0)), "cheer": ((1, -10), (1, -12)),
               "march": ((3, -8),) * 4, "stand": ((1, -9),) * 2}[pose][frame]
        troop.line((hand[0] - tip[0] // 2, hand[1] - tip[1] // 2), (hand[0] + tip[0], hand[1] + tip[1]), "hide.front")
        troop.box(hand[0] + tip[0], hand[1] + tip[1], 1, 1, "steel.up")
    else:
        tip = {"fight": ((1, -5), (4, -3), (4, 1), (2, -3)), "cheer": ((0, -6), (1, -7)),
               "march": ((2, -4),) * 4, "stand": ((2, -3),) * 2}[pose][frame]
        troop.line(hand, (hand[0] + tip[0], hand[1] + tip[1]), "steel.up")
        if pose != "cheer":
            troop.box(x + wide - 1, top + 2, 2, 3 if small else 4, army + ".up")
            troop.box(x + wide - 1, top + 3, 1, 1, "cream.up")


def company(army, row, look):
    """The frames of a company, side by side."""
    arms = (("spear", "flag", "sword", "spear", "sword", "sword"),
            ("spear", "sword", "torch", "sword", "spear", "sword"))[look]
    frames = []
    for pose, count in POSES:
        for frame in range(count):
            troop = Troop(COMPANY, row)
            order = sorted(range(6), key=lambda man: man % 2 == look)
            for man in order:
                back = man % 2 != look
                x = 4 + man * 6 + (look * 7 + man * 5) % 3 - 1
                # Each man has his own beat, so that they do not all strike at once.
                own = (frame + man * (1 if pose in ("march", "cheer") else 3)) % count
                soldier(troop, x, COMPANY[1] - 1 - 2 * back, army, pose, own, arms[man])
            frames.append(troop.cells if army == "crimson" else troop.cells[:, ::-1])
    return np.concatenate(frames, axis=1)


def riders(army):
    """Three riders who charge, four frames of a gallop."""
    frames = []
    for frame in range(4):
        troop = Troop(RIDERS, "moor")
        for rank, (x, foot) in enumerate(((20, 21), (3, 22), (36, 23))):
            beat = (frame + rank) % 4
            lift = (0, 1, 2, 1)[beat]
            troop.ground(x - 1, foot, 14)
            back, front = (((0, 3), (9, 12)), ((1, 3), (8, 10)), ((3, 4), (7, 8)), ((2, 5), (8, 11)))[beat]
            for leg in back:
                troop.line((x + 2, foot - 4 - lift), (x + leg, foot - 1), "horse.under")
            for leg in front:
                troop.line((x + 9, foot - 4 - lift), (x + leg, foot - 1), "horse.under")
            troop.box(x + 1, foot - 7 - lift, 10, 4, "horse.front")
            troop.box(x + 1, foot - 7 - lift, 10, 1, "horse.up")
            troop.line((x, foot - 7 - lift), (x - 2, foot - 5 - lift), "horse.under")
            troop.line((x + 10, foot - 8 - lift), (x + 12, foot - 10 - lift), "horse.front")
            troop.box(x + 11, foot - 11 - lift, 4, 2, "horse.front")
            troop.box(x + 2, foot - 6 - lift, 6, 3, army + ".front")
            troop.box(x + 4, foot - 12 - lift, 4, 5, army + ".front")
            troop.box(x + 5, foot - 12 - lift, 3, 1, army + ".up")
            troop.box(x + 5, foot - 15 - lift, 3, 3, "steel.front")
            troop.box(x + 5, foot - 15 - lift, 3, 1, "steel.up")
            troop.line((x + 4, foot - 9 - lift), (x + 17, foot - 11 - lift), "hide.front")
            troop.box(x + 17, foot - 11 - lift, 2, 1, "steel.up")
        frames.append(troop.cells if army == "crimson" else troop.cells[:, ::-1])
    return np.concatenate(frames, axis=1)


def traces():
    """What a battle leaves and throws: two fallen men of each army; an arrow that climbs, flies and falls, five frames;
    a flash of steel, three frames; a puff of dust, four frames."""
    frames = []
    for army in ("crimson", "azure"):
        for side in range(2):
            troop = Troop(TRACE, "moor")
            troop.ground(1, 9, 12)
            troop.box(3, 7, 5, 2, army + ".under")
            troop.box(4, 7, 3, 1, army + ".front")
            troop.box(8, 7, 2, 2, "steel.front")
            troop.box(0, 8, 3, 1, "hide.under")
            if side:
                troop.line((9, 6), (12, 2), "hide.front")
                troop.cells = troop.cells[:, ::-1]
            else:
                troop.box(10, 8, 4, 1, "steel.up")
            frames.append(troop.cells)
    for rise in (2, 1, 0, -1, -2):
        troop = Troop(TRACE, "moor")
        reach = 3 - abs(rise) // 2
        troop.line((7 - reach, 5 + rise), (7 + reach, 5 - rise), "hide.under")
        troop.box(7 + reach, 5 - rise, 1, 1, "fire")
        frames.append(troop.cells)
    for reach in (1, 2, 1):
        troop = Troop(TRACE, "moor")
        troop.box(7 - reach, 5, 2 * reach + 1, 1, "glint")
        troop.box(7, 5 - reach, 1, 2 * reach + 1, "glint")
        frames.append(troop.cells)
    y, x = np.mgrid[0:TRACE[1], 0:TRACE[0]]
    for size in range(4):
        troop = Troop(TRACE, "moor")
        body = np.hypot((x - 6.5) / (2.6 + 1.3 * size), (y - 8.0 + 0.8 * size) / (1.6 + 0.8 * size))
        body += 0.35 * noise(x, y, 4, TRACE[0], 640 + size)
        thin = size > 1
        shown = (body < 1.15) & (~(((x + y) % 2 == 1) & (body > 0.55)) | (not thin))
        troop.cells[shown] = number("war.dust.front")
        troop.cells[shown & (y < 7 - size) & (body < 0.9)] = number("war.dust.up")
        frames.append(troop.cells)
    return np.concatenate(frames, axis=1)


def rises():
    """Two low rises of grass before the forest, for the far row: the bottom of the picture is on the moor."""
    width, height = RISE
    y, x = np.mgrid[0:height, 0:width].astype(float)
    tops = np.zeros(width)
    for middle, half, tall in RISES:
        away = np.clip((np.arange(width) + 0.5 - width / 2 - middle) / half, -1, 1)
        tops = np.maximum(tops, tall * np.cos(away * math.pi / 2) ** 2)
    depth = y - (height - np.floor(tops + 0.5))
    cells = np.full((height, width), number("turf.hollow"))
    cells[noise(x, y, 34, width, 651, 5.0) > 0.52] = number("turf.plain")
    cells[noise(x, y, 26, width, 652, 6.0) > 0.70] = number("bracken.dark")
    cells[depth == 0] = number("turf.light")
    cells[depth < 0] = 0
    return cells


def battle():
    """The pictures of the far battle, in the materials of the palette."""
    result = {"rises": rises(), "traces": traces()}
    for army in ("crimson", "azure"):
        result["company-" + army] = np.concatenate([company(army, row, look) for row in ("rise", "moor")
                                                    for look in range(2)], axis=0)
        result["riders-" + army] = riders(army)
    return result


# --- The files --------------------------------------------------------------------------------------------------------

def text(color):
    """A color as the files write it."""
    return "#%02X%02X%02X" % tuple(color[:3])


def save(name, image):
    """Writes a picture as a PNG file of one byte a pixel, with its colors in a table: four times less to read when the
    game loads than the four channels of each pixel."""
    pixels = np.asarray(image.convert("RGBA")).reshape(-1, 4).astype(np.uint32)
    packed = pixels[:, 3] << 24 | pixels[:, 0] << 16 | pixels[:, 1] << 8 | pixels[:, 2]
    packed[pixels[:, 3] == 0] = 0
    colors, cells = np.unique(packed, return_inverse=True)
    if len(colors) > 256:
        raise ValueError(name + " has more than 256 colors")
    result = Image.fromarray(cells.reshape(image.height, image.width).astype(np.uint8), "P")
    result.putpalette([int(color >> shift & 255) for color in colors for shift in (16, 8, 0)])
    result.save(os.path.join(STAGE, name + ".png"), transparency=bytes(int(color >> 24) for color in colors))


def write_json(name, document, lines=()):
    """Writes a JSON file of the engine; the elements of the lists named take one line each."""
    marks = {}

    def folded(value, key=None):
        if isinstance(value, dict):
            return {name: folded(item, name) for name, item in value.items()}
        if isinstance(value, list) and key in lines:
            result = []
            for item in value:
                mark = "@%d@" % len(marks)
                marks['"%s"' % mark] = json.dumps(item)
                result.append(mark)
            return result
        return value

    result = json.dumps(folded(document), indent=2)
    for mark, value in marks.items():
        result = result.replace(mark, value)
    with open(os.path.join(STAGE, name), "w", encoding="utf-8", newline="\n") as out:
        out.write(result + "\n")


def landscape_palette():
    """The palette image: the colors of the pictures, then those of each hour (dawn, day, dusk, night) on the line 120
    of the frame, to look at: the themes write their own rows from their stops."""
    image = Image.new("RGB", (len(PALETTE.shown), 1 + len(HOURS)))
    for index, material in enumerate(PALETTE.shown):
        image.putpixel((index, 0), material.source)
        for row, hour in enumerate(HOURS):
            image.putpixel((index, row + 1), at(material.stops[hour], 120))
    return image


def tint(hour, group):
    """The color of a tint: white where the light changes nothing. Its amount in the files is always 1, so that a fade
    goes from one light to the next in the straight line the palette follows."""
    return whole([255 * factor for factor in TINTS[group][hour]])


COMMENTS = {
    "dawn": "The dawn of Crimson Fell: gold and rose low on the horizon, cold dew on the grass, the "
            "faces turned to the left lit.",
    "day": "The day of Crimson Fell: a clear blue sky, the greens clear.",
    "dusk": "The dusk of Crimson Fell: orange and purple, the faces turned to the right lit, the grass burning.",
    "night": "The night of Crimson Fell: a deep blue-green moor under the moon, the stars, the windows of "
             "the keep lit.",
}


def theme(hour):
    """The theme file of an hour."""
    colors = []
    for material in PALETTE.shown:
        colors.append({"source": text(material.source),
                       "stops": [{"line": line, "color": text(color)} for line, color in material.stops[hour]]})
    tints = []
    for group in TINTS:
        tints.append({"group": group, "color": text(tint(hour, group)), "amount": 1.0})
    write_json(hour + ".json", {
        "format": "lionengine.theme", "version": 1,
        "comment": COMMENTS[hour] + " Written by generate-fell-stage.py. The gradation goes by lines of the frame (a "
                                    "camera line of 0), for the pictures drawn with landscape-palette.png; the tints "
                                    "are lights, whose color multiplies the pictures of the group.",
        "steps": STEPS,
        "sky": {"anchor": "TOP", "band": BAND,
                "stops": [{"line": line, "color": color} for line, color in SKY[hour]]},
        "gradation": {"palette": KEY + "landscape-palette.png", "band": BAND, "colors": colors},
        "tints": tints, "background": KEY + "background.json"}, ("stops", "colors", "tints"))


def background():
    """The background file: the far layers at the closest view, moved by the scroll of the camera."""
    parallax = []
    for index, (name, distance, shift, line) in enumerate(LAYERS):
        factor = 0.0 if distance is None else FIGHT / distance
        entry = {"name": name, "image": KEY + name + ".png",
                 "factor": {"x": round(factor, 6), "y": round(factor, 6)}, "x": -shift}
        if name in ("stars", "clouds"):
            entry["y"] = line
        else:
            entry.update({"y": line - HORIZON, "anchor": "HORIZON", "align": "BOTTOM"})
        if name == "clouds":
            entry["drift"] = {"x": -CLOUD_DRIFT}
        entry["layer"] = index
        parallax.append(entry)
    write_json("background.json", {
        "format": "lionengine.background", "version": 1,
        "comment": "The far layers of Crimson Fell, in the colors of the day: the game gives them the palette of the "
                   "hour and draws the ground between the hills and the forest. The scroll is the place of the camera "
                   "in pixels, 0 in the middle of the arena at the height of the eye.",
        "horizon": HORIZON, "parallax": parallax})


SHEETS = {
    "banner-crimson": (BANNER, "The banner of the crimson army in the wind, eight frames that loop."),
    "banner-azure": (BANNER, "The banner of the azure army in the wind, eight frames that loop."),
    "crow": (CROW, "A crow looking to the right: the frames 0 to 5 are a wing beat, 6 stands, 7 looks back, 8 pecks."),
    "flame": (FLAME, "The flame of a torch, eight frames that loop; the middle of its bottom is in the basket."),
    "leaves": ((8, 8), "A dry leaf the wind carries: six frames of a leaf that turns over."),
    "fireflies": ((9, 9), "A firefly of the night, four frames from its faintest to its brightest: play them there and "
                          "back; its color does not change with the hour."),
    "bolt": (BOLT, "Three lightnings of the far sky, from its top to behind the mountains."),
    "raindrop": ((16, 1), "A drop of rain, a streak that points to the right."),
    "snowflakes": ((6, 6), "Three flakes of snow."),
    "grit": ((10, 1), "A grain of dust, a short streak that points to the right."),
    "dust-puffs": ((40, 24), "Three rolling puffs of dust."),
    "splash": ((12, 7), "The splash of a drop on the ground, four frames; the drop fell at the middle of its bottom."),
    "embers": ((4, 4), "The embers of a torch, from the hottest to the coldest."),
    "company-crimson": (COMPANY, "Companies of the crimson army far away: in each row, two frames that stand, four "
                                 "that march, four that fight, two that cheer; two companies on the rises, then two "
                                 "on the moor."),
    "company-azure": (COMPANY, "Companies of the azure army far away, who look to the left, as company-crimson."),
    "riders-crimson": (RIDERS, "Three far riders of the crimson army, four frames of a gallop to the right."),
    "riders-azure": (RIDERS, "Three far riders of the azure army, four frames of a gallop to the left."),
    "traces": (TRACE, "The far battle: two fallen of the crimson army, two of the azure one, an arrow that climbs, "
                      "flies and falls to the right in five frames, a flash of steel in three, a puff of dust in "
                      "four."),
}


def provenance():
    """Writes the provenance record of the folder."""
    write_json("provenance.json", {
        "format": "lionengine.provenance", "version": 1, "source": "generated", "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with Pillow 13.0.0 and numpy: lionengine-showcase/src/assets/generate-fell-stage.py, "
                "deterministic (fixed seeds)",
        "model": "none: drawn by the script, no generative image model, no third-party material; the script itself was "
                 "written with an AI coding agent",
        "date": DATE,
        "comment": "The stage of the Crimson Fell showcase game: the stars, the clouds, the mountains, the hills with "
                   "their ruined keep, the firs, the ground in perspective, the two armies that fight far away, their "
                   "camps, the standing "
                   "stones, the dead tree, the foreground, the banners, the crow, the torches, the leaves, "
                   "the fireflies, the rain, the snow, the lightnings, the mist and the dust, "
                   "the sun, the moon and their glows; the palette of their colors, the theme of each hour, the "
                   "background file and the sheets. The signs of the two armies are plain shapes made up for the "
                   "game. No picture holds letters or words. Run the script again to regenerate everything."})


def main():
    """Writes the stage, and the previews when they are asked for."""
    os.makedirs(STAGE, exist_ok=True)
    cells = far_layers()
    cells["ground"] = ground()
    cells.update(things())
    cells.update(battle())
    pictures = {name: picture(value) for name, value in cells.items()}
    pictures.update(lights())
    for name, image in pictures.items():
        save(name, image)
    PALETTE.show([value for name, value in cells.items() if name != "ground"])
    landscape_palette().save(os.path.join(STAGE, "landscape-palette.png"))
    for hour in HOURS:
        theme(hour)
    background()
    for name, (cell, comment) in SHEETS.items():
        write_json(name + "-sheet.json", {"format": "lionengine.sheet", "version": 1, "comment": comment,
                                          "image": KEY + name + ".png", "cellWidth": cell[0], "cellHeight": cell[1]})
    falls()
    provenance()
    if "--preview" in sys.argv:
        previews(sys.argv[sys.argv.index("--preview") + 1], cells, pictures)
    return 0


# --- The previews -----------------------------------------------------------------------------------------------------

# The sky lights of the previews at each hour: the sun or the moon, its place, and the strength of the wide glow.
SKY_LIGHTS = {"dawn": ("sun", 214, 140, 0.95), "day": ("sun", 236, 62, 0.0), "dusk": ("sun", 398, 138, 1.0),
              "night": ("moon", 404, 66, 0.0)}


class Frame:
    """A frame of the stage drawn as the game does: the entries in order, the palette by lines, the tints."""

    def __init__(self, hour, cells, pictures):
        self.hour = hour
        self.cells = cells
        self.pictures = pictures
        self.pixels = np.zeros((HEIGHT, WIDTH, 3), float)
        stops = [(line, rgb(color)) for line, color in SKY[hour]]
        for line in range(HEIGHT):
            self.pixels[line] = at(stops, line // BAND * BAND)
        bands = HEIGHT // BAND
        self.table = np.zeros((bands, len(PALETTE.materials) + 1, 3))
        for index in range(1, len(PALETTE.materials) + 1):
            for band in range(bands):
                self.table[band, index] = PALETTE.color(hour, index, band * BAND)

    def light(self, group):
        """The factors of a tint, as they come out of the theme file."""
        return np.array(tint(self.hour, group)) / 255

    def raster(self, cells, left, top, scale=1.0, repeat=False):
        """Draws materials from a place of the frame, scaled, in the colors of the lines."""
        lines, columns, rows, spots = self.spread(cells.shape, left, top, scale, repeat)
        if len(lines) == 0 or len(columns) == 0:
            return
        found = cells[np.ix_(rows, spots)]
        colors = self.table[(lines // BAND)[:, None], found]
        area = self.pixels[np.ix_(lines, columns)]
        self.pixels[np.ix_(lines, columns)] = np.where((found > 0)[..., None], colors, area)

    @staticmethod
    def spread(shape, left, top, scale, repeat):
        """The pixels of the frame a picture covers, and the texel each shows."""
        lines = np.arange(HEIGHT)
        rows = np.floor((lines + 0.5 - top) / scale).astype(int)
        columns = np.arange(WIDTH)
        spots = np.floor((columns + 0.5 - left) / scale).astype(int)
        if repeat:
            spots %= shape[1]
        good, wide = (rows >= 0) & (rows < shape[0]), (spots >= 0) & (spots < shape[1])
        return lines[good], columns[wide], rows[good], spots[wide]

    def image(self, picture_of, left, top, scale=1.0, light=(1, 1, 1), alpha=1.0, add=False):
        """Draws a picture, tinted."""
        source = np.asarray(picture_of.convert("RGBA")).astype(float)
        lines, columns, rows, spots = self.spread(source.shape, left, top, scale, False)
        if len(lines) == 0 or len(columns) == 0:
            return
        found = source[np.ix_(rows, spots)]
        weight = found[..., 3:] / 255 * alpha
        color = found[..., :3] * np.array(light)
        place = np.ix_(lines, columns)
        under = self.pixels[place]
        self.pixels[place] = np.minimum(255, under + color * weight) if add else under + (color - under) * weight

    def ground(self, camera, back):
        """Draws the ground line by line, as the floor of the projection."""
        source = np.asarray(self.pictures["ground"].convert("RGB")).astype(float) * self.light("ground")
        for line in range(HORIZON, HEIGHT):
            away = FLOOR / (line - HORIZON + 0.5)
            row = GROUND_ROWS - 1 - math.floor((away - FIGHT - back - GROUND_NEAR) * GROUND_DENSITY)
            columns = np.floor(GROUND_WIDTH / 2 + camera * METER
                               + (np.arange(WIDTH) + 0.5 - WIDTH / 2) * away / FIGHT).astype(int)
            self.pixels[line] = source[min(max(row, 0), GROUND_ROWS - 1), columns % GROUND_WIDTH]

    def result(self):
        """The frame as an image."""
        return Image.fromarray(np.floor(np.clip(self.pixels, 0, 255) + 0.5).astype(np.uint8), "RGB")


def place_of(x, z, camera, back):
    """The place on the frame of a point of the ground, and the scale of the pixels there."""
    away = FIGHT + back + z
    return WIDTH / 2 + (x - camera) * METER * FIGHT / away, HORIZON + FLOOR / away, FIGHT / away


def dummy(frame, x, camera, back, color):
    """A soldier in gray, 115 pixels tall at the closest view."""
    image = Image.new("RGBA", (64, 116))
    draw = ImageDraw.Draw(image)
    draw.ellipse([23, 0, 41, 22], fill=color)
    draw.rounded_rectangle([16, 22, 48, 68], 8, fill=color)
    draw.rectangle([18, 66, 29, 115], fill=color)
    draw.rectangle([35, 66, 46, 115], fill=color)
    draw.rectangle([23, 9, 41, 12], fill=(50, 54, 64, 255))
    left, top, scale = place_of(x, 0.0, camera, back)
    frame.image(frame.pictures["shadow"], left - 48 * scale, top - 8 * scale, scale)
    frame.image(image, left - 32 * scale, top - 116 * scale, scale, frame.light("figures"))


def compose(hour, cells, pictures, camera, back, fighters=(-1.2, 1.2)):
    """The whole stage at an hour, the camera at x and gone back by some meters."""
    frame = Frame(hour, cells, pictures)
    kind, sky_x, sky_y, wide = SKY_LIGHTS[hour]
    sunlight = frame.light(kind)
    frame.raster(cells["stars"], 0, 0, repeat=True)
    if wide:
        glow_of = pictures["horizon-glow"]
        frame.image(glow_of, sky_x - glow_of.width / 2, 58, 1.0, sunlight, 0.62 * wide)
    if hour != "night":
        frame.image(pictures["glow"], sky_x - 96, sky_y - 96, 1.0, sunlight, 0.9)
    else:
        frame.image(pictures["glow"], sky_x - 96, sky_y - 96, 1.0, (0.50, 0.66, 1.0), 0.42)
    light = pictures[kind]
    frame.image(light, sky_x - light.width / 2, sky_y - light.height / 2, 1.0, sunlight)
    for name, distance, shift, line in LAYERS[1:]:
        if name == "forest":
            frame.ground(camera, back)
        height = cells[name].shape[0]
        away = distance + back
        left = -shift - camera * METER * FIGHT / away
        top = line if name == "clouds" else line - height - FLOOR / distance + FLOOR / away
        frame.raster(cells[name], math.floor(left), math.floor(top), repeat=True)
    drawn = False
    # The shadows lie away from the light, longer when it is low.
    stretch = {"dawn": 2.6, "day": 1.1, "dusk": -2.6, "night": -1.5}[hour]
    for name, x, z in sorted(PLACES, key=lambda entry: -entry[2]):
        if z < 0 and not drawn:
            drawn = True
            fight(frame, hour, camera, back, fighters)
        left, top, _ = place_of(x, z, camera, back)
        away = PROPS[name]
        scale = away / (FIGHT + back + z)
        array = cells[name]
        if name.startswith("banner"):
            start = int(2 + abs(x)) % BANNER_FRAMES * BANNER[0]
            array = array[:, start:start + BANNER[0]]
        height, width = array.shape
        if z >= 0:
            wide = min(width, 110) * scale * 0.8
            size = max(1, int(wide * abs(stretch))), max(4, int(14 * scale))
            shade = pictures["shadow"].resize(size, Image.NEAREST)
            shift = (abs(stretch) - 1) * wide / 2 * (1 if stretch > 0 else -1)
            frame.image(shade, left - shade.width / 2 + shift, top - shade.height / 2)
        frame.raster(array, left - width * scale / 2, top - height * scale + scale, scale)
        if name == "torch":
            blaze(frame, hour, (left, top), scale, int(3 + x) % FLAME_FRAMES)
    return frame.result()


def blaze(frame, hour, foot, scale, step):
    """The flame of a torch and its light, brighter when it is dark."""
    strength = {"dawn": 0.35, "day": 0.0, "dusk": 0.45, "night": 0.85}[hour]
    if strength == 0.0:
        return
    halo = frame.pictures["glow"]
    x, y = foot[0], foot[1] - 96 * scale
    pool = halo.resize((280, 44), Image.NEAREST)
    frame.image(pool, x - 140 * scale, foot[1] - 22 * scale, scale, (1.0, 0.50, 0.16), strength * 0.55, add=True)
    frame.image(halo, x - 96 * scale, y - 100 * scale, scale, (1.0, 0.56, 0.20), strength * 0.62, add=True)
    fire = frame.pictures["flame"].crop((step * FLAME[0], 0, (step + 1) * FLAME[0], FLAME[1]))
    frame.image(fire, x - FLAME[0] / 2 * scale, y - (FLAME[1] - 4) * scale, scale)


def fight(frame, hour, camera, back, fighters):
    """The soldiers of a preview, and the crows."""
    dummy(frame, fighters[0], camera, back, (142, 146, 158, 255))
    dummy(frame, fighters[1], camera, back, (142, 146, 158, 255))
    for step, (x, y) in enumerate(((452, 92), (478, 80), (130, 104))):
        frame.raster(frame.cells["crow"][:, (step * 2 + 1) * CROW[0]:(step * 2 + 2) * CROW[0]], x, y, 0.75)


def previews(folder, cells, pictures):
    """Writes the previews: each hour at the closest and at the farthest view, the four hours side by side, the two ends
    of the arena, and each picture enlarged."""
    os.makedirs(folder, exist_ok=True)
    board = Image.new("RGB", (WIDTH * 2, HEIGHT * 2))
    wide = Image.new("RGB", (WIDTH * 2, HEIGHT * 2))
    for index, hour in enumerate(HOURS):
        close = compose(hour, cells, pictures, 0.0, 0.0)
        far = compose(hour, cells, pictures, 0.0, 3.0, (-5.2, 5.2))
        close.save(os.path.join(folder, "stage-%s-close.png" % hour))
        far.save(os.path.join(folder, "stage-%s-far.png" % hour))
        spot = (index % 2 * WIDTH, index // 2 * HEIGHT)
        board.paste(close, spot)
        wide.paste(far, spot)
    board.save(os.path.join(folder, "hours-close.png"))
    wide.save(os.path.join(folder, "hours-far.png"))
    ends = Image.new("RGB", (WIDTH * 2, HEIGHT * 2))
    for index, (hour, camera, back) in enumerate((("dawn", -1.5, 0.0), ("day", 1.5, 0.0), ("dusk", -1.0, 1.0),
                                                  ("night", 1.5, 0.0))):
        ends.paste(compose(hour, cells, pictures, camera, back, (camera - 1.4, camera + 1.4)),
                   (index % 2 * WIDTH, index // 2 * HEIGHT))
    ends.save(os.path.join(folder, "ends.png"))
    for name, image in pictures.items():
        scale = max(1, min(4, 1280 // image.width))
        large = Image.new("RGBA", image.size, (104, 124, 164, 255))
        large.alpha_composite(image)
        large.resize((image.width * scale, image.height * scale), Image.NEAREST).convert("RGB").save(
            os.path.join(folder, "picture-%s.png" % name))


if __name__ == "__main__":
    sys.exit(main())
