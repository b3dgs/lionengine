#!/usr/bin/env python3
"""Generates the assets of the Windfall Ridge showcase game (and runs the script of its sounds), deterministically.

Usage (from the repository root, Python 3 with Pillow; ridge_audio.py needs numpy, and ffmpeg with libvorbis):
    python3 -I lionengine-showcase/src/assets/generate-ridge-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/ridge/, with the provenance.json of
each folder:
- tiles/: the ground of each landscape (fields.png, isles.png, bluffs.png) with its tileset file, and the auto-tiling
  rules they share (ground.autotile);
- items/: the catalog of the crops the carts throw (crops.json);
- images/, sheets/, fonts/: the backdrops, the sprites, the display and the fonts, with the definition of each sheet;
- sounds/: written by ridge_audio.py of the same folder, whose main() is called at the end.

The art is a harvest storybook in the pixel art of the 16-bit machines: ramps of three or four tones for each material,
the light from the upper left, a dark line of one pixel around every sprite, flat bands in place of smooth gradients.
Each landscape has its hour: the fields at midday, the isles in the evening, the bluffs at night; the backdrops are
seen through the air of their hour, paler than the ground of the game, so that the carts stand out. The world is drawn
at 32 pixels a meter. The carts are drawn in the colors of the first crew; the color templates of their sheet give each
crew its own. No picture holds letters or words, but the fonts.

Everything is drawn or written here, without third-party material and without generative model, so the assets share
the license of the repository. Two runs give the same files: every random choice comes from a fixed seed and nothing
reads a clock. Each family of files has its functions, called by main(). The 5 by 7 glyphs of the font sheet come from
the Neon Rally script of the same folder; the proportional font is written by the font script of the examples.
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
ROOT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "ridge")
TILES = os.path.join(ROOT, "tiles")
ITEMS = os.path.join(ROOT, "items")
IMAGES = os.path.join(ROOT, "images")
SHEETS = os.path.join(ROOT, "sheets")
FONTS = os.path.join(ROOT, "fonts")
PARTICLES = os.path.join(ROOT, "particles")
FONT_SCRIPT = os.path.join(HERE, "..", "..", "..", "lionengine-examples", "src", "assets", "generate-font-assets.py")
AUDIO_SCRIPT = "ridge_audio.py"

# The frame, and the heights of the far and of the near line of a backdrop, which repeat over its width.
WIDTH, HEIGHT = 640, 360
FAR, NEAR = 160, 150

CLEAR = (0, 0, 0, 0)

# The tilesets: 8 columns by 4 rows of 8 by 8 pixels, the 16 shapes of the soil, then those of the rock. The number
# of a shape tells its neighbors: north 1, east 2, south 4, west 8, set when the neighbor is ground.
TILE = 8
COLUMNS, ROWS = 8, 4
SHAPES = 16
NORTH, EAST, SOUTH, WEST = 1, 2, 4, 8
RULES = "tiles/ground.autotile"
# The bits of the same neighbors in the masks of the engine, which go clockwise from the north, corners included.
MASK = {NORTH: 1, EAST: 4, SOUTH: 16, WEST: 64}

# The colors of the ground of each landscape.
PALETTES = {
    # Midday: warm brown soil under a fresh green grass, pale stone.
    "fields": {
        "soil": (150, 98, 60), "soil_dark": (130, 82, 54), "soil_light": (170, 118, 74), "edge": (70, 40, 40),
        "grass": (92, 184, 62), "grass_light": (170, 230, 88), "grass_dark": (44, 126, 58), "grass_edge": (24, 78, 52),
        "rock": (150, 148, 152), "rock_dark": (140, 137, 144), "rock_light": (174, 172, 170),
        "rock_joint": (122, 118, 130), "rock_edge": (62, 54, 74),
    },
    # Golden evening: red soil under a dry golden grass, stone warmed by the low sun.
    "isles": {
        "soil": (152, 78, 62), "soil_dark": (130, 62, 60), "soil_light": (178, 98, 68), "edge": (70, 28, 48),
        "grass": (232, 174, 58), "grass_light": (255, 228, 124), "grass_dark": (178, 106, 46),
        "grass_edge": (110, 52, 50),
        "rock": (164, 126, 130), "rock_dark": (152, 114, 122), "rock_light": (194, 152, 142),
        "rock_joint": (134, 98, 114), "rock_edge": (70, 40, 70),
    },
    # Blue night: slate soil under a teal grass, stone lit by the moon.
    "bluffs": {
        "soil": (72, 74, 112), "soil_dark": (60, 60, 98), "soil_light": (90, 94, 134), "edge": (22, 20, 48),
        "grass": (46, 142, 138), "grass_light": (138, 226, 198), "grass_dark": (30, 92, 108),
        "grass_edge": (16, 44, 70),
        "rock": (112, 124, 164), "rock_dark": (102, 113, 154), "rock_light": (138, 152, 190),
        "rock_joint": (88, 96, 140), "rock_edge": (30, 30, 66),
    },
}

# The dark line around every sprite, and the ramps of the materials, from the darkest tone to the lightest.
OUTLINE = (46, 26, 40)
DARK = (70, 42, 48)
WOOD = ((112, 62, 42), (158, 98, 56), (202, 142, 80), (238, 192, 122))
IRON = ((52, 54, 78), (84, 90, 120), (136, 146, 176), (206, 214, 232))
BRASS = ((150, 90, 38), (216, 156, 60), (252, 218, 116))
FELT = ((92, 54, 50), (130, 82, 60), (176, 118, 78))
SACK = ((178, 130, 92), (226, 186, 132), (250, 224, 176))
STRAW = ((214, 158, 62), (250, 216, 112))
COAT = ((74, 86, 54), (108, 124, 70), (150, 166, 94))
CREAM = ((184, 164, 150), (230, 212, 184), (252, 242, 218))
GOLD = ((190, 86, 40), (232, 128, 48), (252, 178, 80))
LEAF = ((44, 108, 62), (88, 166, 70), (160, 216, 92))
APPLE = ((132, 24, 44), (206, 40, 44), (240, 86, 62), (255, 160, 118))
GRAPE = ((66, 28, 92), (112, 52, 146), (156, 90, 190), (220, 170, 240))
BURR = ((70, 98, 48), (128, 160, 62), (196, 214, 96))
NUT = ((92, 40, 34), (150, 72, 44), (212, 124, 70), (246, 214, 164))
CARROT = ((168, 70, 34), (222, 104, 36), (250, 146, 48), (255, 196, 98))
EARTH = ((78, 48, 42), (112, 70, 50), (150, 98, 62), (184, 130, 82))
# The colors of the crews, tone by tone: the sheet of the carts holds the first ones, its color templates give each
# crew its own.
CREWS = {
    "russets": ((122, 26, 38), (196, 46, 42), (236, 98, 62), (255, 164, 112)),
    "damsons": ((56, 42, 138), (92, 86, 214), (142, 148, 246), (206, 214, 255)),
}
CREW = CREWS["russets"]
# The water of each landscape: its foam, the back of its crest, its body with its opacity.
WATERS = {
    "fields": ((240, 252, 255), (150, 214, 244), (46, 124, 204, 208)),
    "isles": ((255, 232, 190), (240, 150, 124), (112, 58, 122, 212)),
    "bluffs": ((196, 218, 255), (104, 134, 208), (34, 46, 112, 216)),
}
# The colors of the characters of the pictures drawn in rows.
COLORS = {
    "K": OUTLINE, "t": FELT[2], "T": FELT[1], "e": FELT[0], "c": CREW[2], "C": CREW[1], "D": CREW[0],
    "y": STRAW[1], "s": STRAW[0], "f": SACK[2], "F": SACK[1], "g": SACK[0], "o": COAT[2], "O": COAT[1], "p": COAT[0],
    "v": WOOD[3], "V": WOOD[2], "w": WOOD[1], "x": WOOD[0], "h": IRON[3], "i": IRON[2], "j": IRON[1], "k": IRON[0],
    "b": BRASS[2], "B": BRASS[1], "l": LEAF[2], "L": LEAF[1], "m": LEAF[0], "n": NUT[1], "N": NUT[2],
    "W": CREAM[2], "u": CREAM[1], "U": CREAM[0],
}

# The crops, in the order of the bar: every number of the rules is an attribute. A crop without "stock" is never used
# up. Angles are degrees, lengths meters, times seconds, speeds meters per second.
ATTRIBUTES = [
    ("kind", "Kind"), ("stock", "Stock"), ("speed", "Speed"), ("radius", "Radius"), ("damage", "Damage"),
    ("push", "Push"), ("wind", "Wind"), ("berries", "Berries"), ("berryRadius", "Berry radius"),
    ("berryDamage", "Berry damage"), ("berryPush", "Berry push"), ("restitution", "Bounce"), ("fuse", "Fuse"),
    ("boreLength", "Bore length"), ("boreSpeed", "Bore speed"), ("boreRadius", "Bore radius"),
]
CROPS = [
    ("apple", "Apple", {"kind": "shell", "speed": 1.0, "radius": 1.5, "damage": 40, "push": 5, "wind": 1.0}),
    ("grapes", "Grapes", {"kind": "cluster", "stock": 3, "speed": 1.0, "radius": 0.75, "damage": 12, "push": 2,
                          "wind": 1.0, "berries": 6, "berryRadius": 0.9, "berryDamage": 16, "berryPush": 3}),
    ("chestnut", "Chestnut", {"kind": "bouncer", "stock": 3, "speed": 0.9, "radius": 1.75, "damage": 50, "push": 6,
                              "wind": 0.6, "restitution": 0.55, "fuse": 3.0}),
    ("carrot", "Carrot", {"kind": "drill", "stock": 2, "speed": 1.1, "radius": 1.25, "damage": 45, "push": 4.5,
                          "wind": 0.5, "boreLength": 3.5, "boreSpeed": 9.0, "boreRadius": 0.3}),
    ("pumpkin", "Pumpkin", {"kind": "shell", "stock": 1, "speed": 0.75, "radius": 3.0, "damage": 80, "push": 7.5,
                            "wind": 0.4}),
    ("clod", "Clod", {"kind": "earth", "stock": 2, "speed": 0.9, "radius": 1.75, "damage": 0, "push": 0,
                      "wind": 0.8}),
    ("bean", "Bean", {"kind": "leap", "stock": 2, "speed": 0.55, "wind": 0}),
]
# The most of a crop a crew holds, and the icons: cells of a sheet, one per crop in the order above.
MAX_STACK = 9
ICONS = "images/crops.png"
ICON = 24


def write_text(path, text):
    """Writes a text file with Unix line ends."""
    with open(path, "w", encoding="utf-8", newline="\n") as handle:
        handle.write(text)


def write_json(path, value):
    """Writes a JSON document in the layout of the JSON writer of the engine."""
    write_text(path, json.dumps(value, indent=2) + "\n")


def load(name, folder=HERE):
    """Loads another generator script as a module."""
    spec = importlib.util.spec_from_file_location(os.path.basename(name)[:-3].replace("-", "_"),
                                                  os.path.join(folder, name))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def provenance(folder, comment, tool="lionengine-showcase/src/assets/generate-ridge-assets.py"):
    """Writes the provenance of a folder."""
    write_json(os.path.join(folder, "provenance.json"), {
        "format": "lionengine.provenance",
        "version": 1,
        "source": "generated",
        "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with Pillow 13.0.0: " + tool + ", deterministic (fixed seeds)",
        "model": "none: drawn and written by the script, no generative model, no third-party material; the script "
                 "itself was written with an AI coding agent",
        "date": "2026-12-28",
        "comment": comment,
    })


# --- Pixel drawing ----------------------------------------------------------------------------------------------------

def solid(color):
    """An opaque color from three channels."""
    return tuple(color[:3]) + (255,)


def blend(first, second, weight):
    """A color between two colors: the first at 0, the second at 1."""
    return tuple(int(round(a + (b - a) * weight)) for a, b in zip(first[:3], second[:3]))


def blank(width, height):
    """A transparent image."""
    return Image.new("RGBA", (width, height), CLEAR)


def stamp(rows, colors=None):
    """An image from its rows of characters, each the color of its key; a point is transparent."""
    width = len(rows[0])
    if any(len(row) != width for row in rows):
        raise ValueError("Rows of different lengths: %s" % (rows,))
    keys = COLORS if colors is None else {**COLORS, **colors}
    image = blank(width, len(rows))
    for y, row in enumerate(rows):
        for x, key in enumerate(row):
            if key != ".":
                image.putpixel((x, y), solid(keys[key]))
    return image


def outlined(image, color=None):
    """The image with a dark line of one pixel around its shape, inside the same size."""
    line = solid(OUTLINE if color is None else color)
    result = image.copy()
    source, target = image.load(), result.load()
    for y in range(image.height):
        for x in range(image.width):
            if source[x, y][3] == 0 and any(
                    0 <= x + dx < image.width and 0 <= y + dy < image.height and source[x + dx, y + dy][3] == 255
                    for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1))):
                target[x, y] = line
    return result


def lay(target, part, x, y, line=True):
    """Lays a part on a picture, its top left at (x, y), with its dark line when asked."""
    if line:
        wide = blank(part.width + 2, part.height + 2)
        wide.paste(part, (1, 1))
        part, x, y = outlined(wide), x - 1, y - 1
    layer = blank(*target.size)
    layer.paste(part, (x, y))
    target.alpha_composite(layer)


def disc(image, center_x, center_y, radius, color):
    """Fills the pixels whose center is within a radius of a point."""
    pixels = image.load()
    for y in range(max(0, int(center_y - radius)), min(image.height, int(center_y + radius) + 2)):
        for x in range(max(0, int(center_x - radius)), min(image.width, int(center_x + radius) + 2)):
            if math.hypot(x - center_x, y - center_y) <= radius:
                pixels[x, y] = solid(color)


def ball(image, box, ramp, power=2.0):
    """A round volume over an ellipse, in the tones of a ramp from the darkest to the lightest, lit from the upper
    left; the light spot is small and the shaded side a crescent, each with a clean edge."""
    left, top, right, bottom = box
    center_x, center_y = (left + right) / 2.0, (top + bottom) / 2.0
    half_x, half_y = (right - left + 1) / 2.0, (bottom - top + 1) / 2.0
    pixels = image.load()
    for y in range(top, bottom + 1):
        for x in range(left, right + 1):
            u, v = (x - center_x) / half_x, (y - center_y) / half_y
            if abs(u) ** power + abs(v) ** power <= 1.0:
                facing = -0.55 * u - 0.70 * v + 0.45 * math.sqrt(max(0.0, 1.0 - min(1.0, u * u + v * v)))
                steps = (-0.20, 0.42, 0.86) if len(ramp) == 4 else (-0.05, 0.72)
                pixels[x, y] = solid(ramp[sum(facing > step for step in steps)])


# --- The ground -------------------------------------------------------------------------------------------------------

# The plain matter of the ground, that repeats without showing its grid: short flecks a knight's move apart in the
# soil, three stones of different sizes that go around the sides in the rock.
SOIL = (
    "........",
    ".dd.....",
    "......l.",
    "........",
    "....dd..",
    ".l......",
    "........",
    "........")
ROCK = (
    "jllrrjlr",
    "jlrrrjrr",
    "jrrrsjrs",
    "rjssjrjj",
    "rrjjllrr",
    "rrjlrrrr",
    "rsjrrrrs",
    "jjrjssjj")


def matter(palette, rows, plain):
    """The colors of a plain tile, from its rows."""
    base = palette[plain]
    tones = {".": base, "r": base, "d": blend(base, palette["soil_dark"], 0.7),
             "l": blend(base, palette[plain + "_light"], 0.5), "s": blend(base, palette["rock_dark"], 0.7),
             "j": palette["rock_joint"]}
    return [[tones[key] for key in row] for row in rows]


def carved(pixels, shape, lit, shaded, edge):
    """Ends a tile on its open sides, but the top, which each terrain ends its way: a dark line, and inside it a lit
    row on the side of the light, a shaded one on the others."""
    last = TILE - 1
    for i in range(TILE):
        if not shape & WEST:
            pixels[i][1] = lit
        if not shape & EAST:
            pixels[i][last - 1] = shaded
        if not shape & SOUTH:
            pixels[last - 1][i] = shaded
    for i in range(TILE):
        if not shape & WEST:
            pixels[i][0] = edge
        if not shape & EAST:
            pixels[i][last] = edge
        if not shape & SOUTH:
            pixels[last][i] = edge
    return pixels


def rounded(pixels, shape, edge, top):
    """Cuts the corners open on both of their sides, so that a crater and a slope read as curves."""
    last = TILE - 1
    for vertical, horizontal, y, x in ((NORTH, WEST, 0, 0), (NORTH, EAST, 0, last), (SOUTH, WEST, last, 0),
                                       (SOUTH, EAST, last, last)):
        if not shape & vertical and not shape & horizontal:
            down, right = 1 if y == 0 else -1, 1 if x == 0 else -1
            line = top if vertical == NORTH else edge
            for step in range(3):
                for side in range(3 - step):
                    pixels[y + down * step][x + right * side] = None
            pixels[y + down][x + right] = pixels[y + down * 2][x] = pixels[y][x + right * 2] = line
    return pixels


def grown(palette, pixels, shape):
    """Grows grass on a tile of soil open to the north: a dark line, a lit row, blades that hang over the soil."""
    blades = (5, 4, 6, 5, 4, 6, 5, 3)
    for x in range(TILE):
        pixels[0][x] = palette["grass_edge"]
        pixels[1][x] = palette["grass_light"]
        for y in range(2, blades[x]):
            pixels[y][x] = palette["grass_light" if y == 2 and x % 3 != 1 else "grass"]
        pixels[blades[x]][x] = palette["grass_dark"]
    last = TILE - 1
    for side, x, inner in ((WEST, 0, 1), (EAST, last, last - 1)):
        if not shape & side:
            for y in range(1, 7):
                pixels[y][x] = palette["grass_edge"]
            for y in range(2, 6):
                pixels[y][inner] = palette["grass_light" if side == WEST else "grass_dark"]
    return pixels


def soil_tile(palette, shape):
    """A tile of soil: grass over a side open to the north, the other open sides darker."""
    pixels = carved(matter(palette, SOIL, "soil"), shape, palette["soil_light"], palette["soil_dark"], palette["edge"])
    if shape & NORTH:
        return rounded(pixels, shape, palette["edge"], palette["edge"])
    return rounded(grown(palette, pixels, shape), shape, palette["edge"], palette["grass_edge"])


def rock_tile(palette, shape):
    """A tile of rock: a dark line on every open side, a lit row under the one open to the north."""
    pixels = carved(matter(palette, ROCK, "rock"), shape, palette["rock_light"], palette["rock_dark"],
                    palette["rock_edge"])
    if not shape & NORTH:
        for x in range(TILE):
            pixels[0][x] = palette["rock_edge"]
            pixels[1][x] = palette["rock_light"]
        for side, x in ((WEST, 0), (EAST, TILE - 1)):
            if not shape & side:
                pixels[1][x] = palette["rock_edge"]
    return rounded(pixels, shape, palette["rock_edge"], palette["rock_edge"])


def tileset_image(name):
    """The image of the ground of a landscape."""
    palette = PALETTES[name]
    image = Image.new("RGBA", (COLUMNS * TILE, ROWS * TILE), CLEAR)
    for tile in range(COLUMNS * ROWS):
        pixels = (soil_tile if tile < SHAPES else rock_tile)(palette, tile % SHAPES)
        for y in range(TILE):
            for x in range(TILE):
                if pixels[y][x] is not None:
                    image.putpixel(((tile % COLUMNS) * TILE + x, (tile // COLUMNS) * TILE + y), pixels[y][x] + (255,))
    return image


def tileset_file(name):
    """The tileset file of a landscape: every tile solid, the rules shared."""
    return {
        "format": "lionengine.tileset",
        "version": 1,
        "image": f"tiles/{name}.png",
        "cellWidth": TILE,
        "cellHeight": TILE,
        "columns": COLUMNS,
        "rows": ROWS,
        "autoTileRules": RULES,
        "tiles": [{"tile": tile, "collision": "solid"} for tile in range(COLUMNS * ROWS)],
    }


def rules_file():
    """The auto-tiling rules: the 16 shapes of the soil and of the rock, each counting the other as its own."""
    care = sum(MASK.values())
    rules = []
    for index, terrain in enumerate(("soil", "rock")):
        for shape in range(SHAPES):
            rules.append({
                "terrain": terrain,
                "neighbors": sum(mask for bit, mask in MASK.items() if shape & bit),
                "care": care,
                "tile": index * SHAPES + shape,
            })
    return {
        "format": "lionengine.autotile",
        "version": 2,
        "comment": "The ground of Windfall Ridge by terrains: the soil, dug by the blasts, and the rock, each counting "
                   "the other as its own; the 16 shapes of each by its neighbors to the north (1), the east (2), the "
                   "south (4) and the west (8).",
        "terrains": [
            {"name": "soil", "tiles": [{"first": 0, "last": SHAPES - 1}], "joins": ["rock"]},
            {"name": "rock", "tiles": [{"first": SHAPES, "last": 2 * SHAPES - 1}], "joins": ["soil"]},
        ],
        "rules": rules,
    }


def tiles():
    """The ground of each landscape: its image, its tileset file and the rules they share."""
    for name in PALETTES:
        tileset_image(name).save(os.path.join(TILES, f"{name}.png"))
        write_json(os.path.join(TILES, f"{name}.json"), tileset_file(name))
    write_json(os.path.join(ROOT, RULES), rules_file())
    provenance(TILES, "The ground of the three landscapes of the Windfall Ridge showcase game: the fields at midday, "
                      "the isles in a golden evening and the bluffs by night, each 32 tiles of 8 by 8 pixels, the 16 "
                      "shapes of the soil then those of the rock, with its tileset file (every tile solid), and the "
                      "auto-tiling rules they share. Run the script again to regenerate everything.")


# --- The backdrops ----------------------------------------------------------------------------------------------------

class Strip:
    """A picture that repeats sideways: what leaves by a side comes back by the other one."""

    def __init__(self, width, height):
        self.width, self.height = width, height
        self.image = blank(width, height)
        self.draw = ImageDraw.Draw(self.image)
        self.pixels = self.image.load()

    def put(self, x, y, color):
        """One pixel."""
        if 0 <= y < self.height:
            self.pixels[x % self.width, y] = solid(color)

    def shape(self, points, color):
        """A polygon."""
        for shift in (-self.width, 0, self.width):
            self.draw.polygon([(x + shift, y) for x, y in points], fill=solid(color))

    def box(self, left, top, right, bottom, color):
        """A rectangle, its last column and its last row included."""
        for shift in (-self.width, 0, self.width):
            self.draw.rectangle((left + shift, top, right + shift, bottom), fill=solid(color))

    def round(self, x, y, radius, color, floor=None):
        """A disc, cut under a row when asked."""
        for py in range(math.floor(y - radius), math.ceil(y + radius) + 1):
            if floor is not None and py > floor:
                break
            for px in range(math.floor(x - radius), math.ceil(x + radius) + 1):
                if math.hypot(px - x, py - y) <= radius:
                    self.put(px, py, color)


def at(stops, position):
    """The color of a gradient at a position: stops are (position, color), in order."""
    for (start, first), (end, second) in zip(stops, stops[1:]):
        if position <= end:
            return blend(first, second, max(0.0, (position - start) / float(end - start)))
    return stops[-1][1]


def banded_sky(stops, band=8):
    """A sky of flat bands, as a gradient of the 16-bit machines, each band of the color of its middle row."""
    image = blank(WIDTH, HEIGHT)
    draw = ImageDraw.Draw(image)
    for top in range(0, HEIGHT, band):
        color = at(stops, min(HEIGHT - 1, top + band // 2))
        draw.rectangle((0, top, WIDTH, top + band - 1), fill=solid(color))
    return image


def halo(image, x, y, rings):
    """Rings of light around a point: (radius, color, weight), the widest first, each a flat veil over what is drawn;
    the picture repeats sideways."""
    pixels = image.load()
    for radius, color, weight in rings:
        for py in range(max(0, y - radius), min(image.height, y + radius + 1)):
            for px in range(x - radius, x + radius + 1):
                under = pixels[px % image.width, py]
                if under[3] and (px - x) ** 2 + (py - y) ** 2 <= radius * radius + radius:
                    pixels[px % image.width, py] = solid(blend(under, color, weight))


def sky_fields():
    """Midday: an azure sky and a high sun."""
    image = banded_sky(((0, (52, 128, 220)), (120, (96, 176, 242)), (230, (164, 216, 250)), (300, (208, 236, 250))))
    halo(image, 132, 84, ((58, (255, 255, 255), 0.12), (42, (255, 255, 250), 0.18), (30, (255, 252, 236), 0.40),
                          (21, (255, 236, 130), 1.0), (18, (255, 248, 196), 1.0)))
    return image


def sky_isles():
    """Evening: from violet to gold, a low sun half way in the sea."""
    image = banded_sky(((0, (72, 46, 116)), (70, (134, 62, 132)), (125, (214, 88, 116)), (170, (248, 138, 96)),
                        (212, (255, 200, 118)), (300, (255, 222, 150))))
    halo(image, 176, 188, ((86, (255, 214, 130), 0.14), (64, (255, 220, 140), 0.20), (46, (255, 226, 150), 0.34),
                           (33, (255, 240, 176), 1.0), (30, (255, 252, 222), 1.0)))
    return image


def sky_bluffs():
    """Night: an indigo sky, a large moon and its stars."""
    image = banded_sky(((0, (18, 16, 54)), (100, (32, 34, 92)), (200, (56, 66, 138)), (290, (92, 108, 176))))
    pixels = image.load()
    rng = random.Random(5)
    for index in range(120):
        x, y = rng.randrange(WIDTH), int(rng.random() ** 1.4 * 230)
        if math.hypot(x - 140, y - 86) < 62:
            continue
        tone = ((108, 116, 190), (158, 170, 226), (232, 238, 255))[index % 3]
        pixels[x, y] = solid(tone)
        if index % 15 == 2 and 1 < x < WIDTH - 2 and y > 1:
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                pixels[x + dx, y + dy] = solid((128, 142, 212))
    halo(image, 140, 86, ((64, (150, 170, 240), 0.10), (48, (160, 180, 244), 0.14), (36, (180, 196, 248), 0.20),
                          (27, (226, 226, 220), 1.0)))
    moon = blank(WIDTH, HEIGHT)
    disc(moon, 137, 83, 24, (252, 250, 232))
    for x, y, radius in ((130, 76, 5), (146, 90, 6), (133, 96, 3), (149, 74, 3), (124, 88, 2), (140, 70, 2)):
        disc(moon, x, y, radius, (222, 220, 212))
        disc(moon, x + 1, y + 1, radius - 1, (236, 234, 222))
    image.alpha_composite(moon)
    return image


HEAPS = (
    ((-1.55, 0.28, 0.42), (-0.95, 0.55, 0.62), (-0.15, 0.95, 0.82), (0.62, 0.62, 0.66), (1.25, 0.30, 0.45),
     (-0.55, 0.20, 0.55), (0.30, 0.20, 0.60), (1.75, 0.10, 0.28), (-2.0, 0.08, 0.26)),
    ((-1.75, 0.18, 0.46), (-0.90, 0.42, 0.58), (-0.05, 0.50, 0.56), (0.80, 0.78, 0.74), (1.60, 0.32, 0.50),
     (0.30, 0.18, 0.55), (-1.30, 0.12, 0.46), (2.20, 0.10, 0.30), (-2.40, 0.06, 0.24)),
    ((-1.20, 0.62, 0.70), (-0.40, 0.44, 0.56), (0.35, 0.68, 0.62), (1.15, 0.36, 0.52), (-1.90, 0.24, 0.42),
     (-0.60, 0.16, 0.56), (0.50, 0.14, 0.52), (1.85, 0.12, 0.34), (2.35, 0.04, 0.20)),
)


def cloud(strip, x, floor, size, tones, form=0, below=False):
    """A cloud on a flat base, of one of three forms: its shaded body, its light, its brightest tops; or, lit from
    below, its bright foot."""
    heaps = HEAPS[form]
    discs = [(x + u * size, floor - v * size * 0.8, r * size) for u, v, r in heaps]
    dark, middle, light = tones
    for cx, cy, radius in discs:
        strip.round(cx, cy, radius, dark, floor)
    step = max(1.0, size * 0.10)
    if below:
        for cx, cy, radius in discs:
            strip.round(cx + step, cy + radius * 0.42, radius * 0.72, middle, floor)
        for cx, cy, radius in discs:
            strip.round(cx + step, cy + radius * 0.80, radius * 0.46, blend(middle, light, 0.55), floor)
        for px in range(int(x - 2.8 * size), int(x + 2.8 * size)):
            if strip.pixels[px % strip.width, floor][3]:
                strip.put(px, floor, light)
        return
    for cx, cy, radius in discs:
        strip.round(cx - step, cy - step, radius - step * 0.9, middle, floor - 2)
    for cx, cy, radius in discs[:5]:
        strip.round(cx - step * 1.6, cy - step * 2.0, radius * 0.72, light, floor - 4)


def streak(strip, x, y, length, thick, color):
    """A long thin cloud with rounded ends."""
    for row in range(thick):
        inset = abs(row - thick // 2) * 6
        strip.box(x + inset, y + row, x + length - inset // 2, y + row, color)


def clouds(land):
    """The clouds of a landscape, 640 by 96, repeating sideways."""
    strip = Strip(WIDTH, 96)
    if land == "fields":
        tones = ((176, 208, 240), (220, 236, 252), (255, 255, 255))
        for x, floor, size, form in ((70, 74, 25, 1), (208, 42, 13, 2), (318, 86, 19, 2), (440, 52, 29, 0),
                                     (562, 82, 15, 1), (604, 34, 9, 0)):
            cloud(strip, x, floor, size, tones, form)
    elif land == "isles":
        for x, y, length, thick in ((20, 28, 120, 3), (180, 60, 90, 3), (300, 22, 150, 3), (500, 70, 110, 3)):
            streak(strip, x, y, length, thick, (196, 88, 134))
            streak(strip, x + 10, y + thick, length - 24, 1, (255, 176, 120))
        tones = ((108, 58, 122), (158, 78, 134), (255, 176, 118))
        for x, floor, size, form in ((84, 82, 20, 2), (250, 50, 13, 0), (404, 82, 25, 1), (566, 46, 16, 2)):
            cloud(strip, x, floor, size, tones, form, True)
    else:
        tones = ((48, 54, 112), (66, 76, 142), (128, 146, 206))
        for x, floor, size, form in ((86, 74, 18, 1), (230, 38, 9, 0), (330, 56, 15, 2), (500, 84, 23, 1),
                                     (612, 40, 10, 2)):
            cloud(strip, x, floor, size, tones, form)
    return strip.image


def hazed(ramp, haze, weight):
    """The tones of a ramp seen through the air."""
    return tuple(blend(color, haze, weight) for color in ramp)


def crown(strip, x, y, size, ramp):
    """The leaves of a round tree or of a bush: three heaps, each with its shade, its body and its light."""
    for part, (dx, dy) in ((0, (0.0, 0.0)), (1, (-0.18, -0.20)), (2, (-0.36, -0.42))):
        for u, v, radius in ((-0.62, 0.22, 0.60), (0.58, 0.26, 0.58), (0.0, -0.32, 0.78)):
            reach = radius * (1.0, 0.80, 0.42)[part]
            strip.round(x + (u + dx) * size, y + (v + dy) * size, reach * size, ramp[part])


def tree(strip, x, foot, size, ramp, trunk):
    """A round tree standing on a row."""
    strip.box(x - max(0, size // 7), foot - size, x + max(0, size // 7), foot, trunk)
    crown(strip, x, foot - round(size * 1.5), size, ramp)


def pine(strip, x, foot, height, ramp):
    """A pointed tree of three skirts: its lit side, its body, its shaded side."""
    for part in range(3):
        top = foot - height + part * height // 4
        base = foot - (2 - part) * height // 4
        half = height * (0.16 + 0.07 * part)
        for y in range(top, base + 1):
            reach = half * (y - top + 1) / float(base - top + 1)
            for px in range(round(x - reach), round(x + reach) + 1):
                side = (px - x) / max(1.0, reach)
                strip.put(px, y, ramp[2] if side < -0.35 and y < base else ramp[1] if side < 0.35 else ramp[0])


def cypress(strip, x, foot, height, ramp):
    """A tall narrow tree."""
    for y in range(foot - height, foot + 1):
        share = (y - foot + height) / float(height)
        reach = height * 0.13 * math.sin(math.pi * min(1.0, 0.12 + share * 0.82)) ** 0.7
        for px in range(round(x - reach), round(x + reach) + 1):
            side = (px - x) / max(1.0, reach)
            strip.put(px, y, ramp[2] if side < -0.4 else ramp[1] if side < 0.4 else ramp[0])


def crest_of(x, half, top, base):
    """The row of the ground of a hill at a column."""
    return lambda column: round(base - (base - top) * swell((column - x) / float(half)))


def swell(u):
    """The profile of a hill: 1 at its top, 0 at its foot."""
    return 0.5 + 0.5 * math.cos(math.pi * min(1.0, abs(u)))


def hill(strip, x, half, top, base, tones, crops=(), floor=None):
    """A round hill: its body, a lit edge on the side of the light, a shaded flank, and crops on it. The tones: shade,
    body, light. crops: (from, to, first depth, last depth, dark color, light color, width of a furrow) in shares of
    the width of the hill, the furrows running down from its top."""
    shade, body, light = tones
    last = strip.height - 1 if floor is None else floor
    for column in range(math.ceil(x - half), math.floor(x + half) + 1):
        u = (column - x) / float(half)
        crest = base - (base - top) * swell(u)
        for y in range(round(crest), last + 1):
            depth = y - round(crest)
            flank = u > 0.10 + 0.34 * (1.0 - math.exp(-depth / 34.0))
            color = body
            spread = u / (1.0 + depth / (1.6 * (base - top)))
            for start, end, first, final, dark, pale, width in crops:
                if start <= spread < end and first <= depth < final:
                    if depth == first or spread - start < 1.4 / half:
                        color = shade
                    else:
                        color = dark if int((spread - start) * half) % (2 * width) < width else pale
            if flank:
                color = blend(color, shade, 0.55)
            elif depth < 2 and u < 0.12:
                color = light
            strip.put(column, y, color)
    return crest_of(x, half, top, base)


def bulge(strip, x, half, top, base, tones, seed, snow=None, floor=None):
    """A mountain: jagged edges, a lit face and a shaded one parted by a broken line from its top, and its snow."""
    rng = random.Random(seed)
    shade, body, light = tones
    last = strip.height - 1 if floor is None else floor
    steps = [rng.uniform(-1.0, 1.0) for _ in range(64)]
    part = 0.0
    parting = []
    for y in range(base - top + 1):
        if y % 7 == 0:
            slant = rng.choice((-0.9, 0.2, 0.7, 1.1))
        part += slant
        parting.append(x + part)
    for column in range(math.ceil(x - half), math.floor(x + half) + 1):
        u = abs(column - x) / float(half)
        place = (column - x + half) / 5.0
        jag = steps[int(place)] * (1.0 - place % 1.0) + steps[int(place) + 1] * (place % 1.0)
        crest = round(base - (base - top) * (1.0 - u) ** 1.12 + jag * 3.2 * min(1.0, u * 5.0, (1.0 - u) * 4.0))
        for y in range(max(0, crest), last + 1):
            edge = parting[min(len(parting) - 1, max(0, y - top))]
            lit = column < edge
            if snow and y < top + snow[2] + steps[column // 3 % 40] * 4.0 - u * snow[2]:
                color = snow[1] if lit else snow[0]
            elif lit:
                color = light if y - crest < 2 else body
            else:
                color = shade
            strip.put(column, y, color)


def far_fields():
    """The far line of the fields: blue mountains, then pale hills with their woods."""
    strip = Strip(WIDTH, FAR)
    haze = (178, 218, 246)
    rock = hazed(((86, 116, 176), (112, 146, 200), (150, 184, 226)), haze, 0.42)
    snow = hazed(((178, 204, 236), (244, 250, 255)), haze, 0.18)
    for x, half, top, seed in ((60, 120, 34, 1), (190, 100, 52, 2), (350, 130, 20, 3), (470, 90, 48, 4),
                               (585, 110, 38, 5)):
        bulge(strip, x, half, top, 130, rock, seed, (snow[0], snow[1], 16))
        bulge(strip, x - half // 3, half // 2, top + 34, 130, rock, seed + 50)
    green = hazed(((60, 130, 110), (92, 168, 120), (140, 204, 140)), haze, 0.46)
    for x, half, top in ((130, 170, 84), (420, 190, 78), (610, 150, 90), (280, 150, 98), (520, 130, 104)):
        hill(strip, x, half, top, 150, green)
    wood = hazed(((44, 106, 104), (64, 136, 110), (96, 168, 124)), haze, 0.40)
    for x, y, size in ((96, 88, 7), (108, 86, 9), (122, 86, 7), (398, 82, 8), (412, 80, 10), (428, 81, 8), (440, 84, 6),
                       (284, 100, 7), (296, 101, 6), (600, 93, 7), (614, 92, 9), (536, 107, 6)):
        crown(strip, x, y, size, wood)
    return strip.image


def barn(strip, x, foot, haze, weight, night=False):
    """A farm: a red barn with its white frame, a silo and a hay loft."""
    red = hazed(((120, 34, 44), (176, 56, 52), (214, 88, 66)), haze, weight)
    roof = hazed(((78, 58, 78), (108, 82, 98), (150, 118, 122)), haze, weight)
    pale = hazed(((178, 170, 178), (222, 216, 210), (250, 246, 232)), haze, weight)
    dark = blend((60, 36, 48), haze, weight) if not night else (255, 206, 104)
    strip.box(x + 27, foot - 34, x + 36, foot, pale[1])
    strip.box(x + 34, foot - 34, x + 36, foot, pale[0])
    strip.box(x + 27, foot - 34, x + 27, foot, pale[2])
    for row in (24, 14, 4):
        strip.box(x + 27, foot - row, x + 36, foot - row, pale[0])
    strip.shape([(x + 26, foot - 34), (x + 31, foot - 40), (x + 32, foot - 40), (x + 37, foot - 34)], roof[1])
    strip.shape([(x + 26, foot - 34), (x + 31, foot - 40), (x + 29, foot - 34)], roof[2])
    strip.box(x, foot - 17, x + 25, foot, red[1])
    strip.box(x + 20, foot - 17, x + 25, foot, red[0])
    strip.shape([(x, foot - 17), (x + 4, foot - 25), (x + 12, foot - 30), (x + 20, foot - 25), (x + 25, foot - 17)],
                red[1])
    strip.shape([(x - 2, foot - 16), (x + 3, foot - 25), (x + 12, foot - 31), (x + 13, foot - 31), (x + 13, foot - 28),
                 (x + 5, foot - 23), (x + 1, foot - 15)], roof[2])
    strip.shape([(x + 27, foot - 16), (x + 22, foot - 25), (x + 13, foot - 31), (x + 13, foot - 28),
                 (x + 20, foot - 23), (x + 24, foot - 15)], roof[1])
    strip.box(x + 8, foot - 11, x + 17, foot, pale[2])
    strip.box(x + 9, foot - 10, x + 16, foot, red[2] if not night else dark)
    for step in range(8):
        strip.put(x + 9 + step, foot - 10 + step * 10 // 7, pale[2])
        strip.put(x + 16 - step, foot - 10 + step * 10 // 7, pale[2])
    strip.box(x + 10, foot - 22, x + 15, foot - 17, pale[2])
    strip.box(x + 11, foot - 21, x + 14, foot - 17, dark)


def cottage(strip, x, foot, wall, roof, window):
    """A small house of 20 by 18 pixels: its walls, its tiled roof lit on the left, a door, a window, a chimney."""
    strip.box(x + 14, foot - 19, x + 16, foot - 13, wall[0])
    strip.box(x, foot - 9, x + 19, foot, wall[1])
    strip.box(x + 15, foot - 9, x + 19, foot, wall[0])
    strip.shape([(x - 2, foot - 9), (x + 5, foot - 17), (x + 15, foot - 17), (x + 21, foot - 9)], roof[1])
    strip.shape([(x - 2, foot - 9), (x + 5, foot - 17), (x + 8, foot - 17), (x + 3, foot - 9)], roof[2])
    strip.box(x - 2, foot - 9, x + 21, foot - 9, roof[0])
    strip.box(x + 4, foot - 6, x + 7, foot - 3, window)
    strip.box(x + 11, foot - 6, x + 14, foot, roof[0])


def hay(strip, x, foot, ramp):
    """A round bale of hay."""
    strip.round(x, foot - 4, 4.4, ramp[0])
    strip.round(x - 0.6, foot - 4.6, 3.5, ramp[1])
    strip.round(x - 1.2, foot - 5.4, 1.6, ramp[2])


def near_fields():
    """The nearer hills of the fields: wheat, green rows and ploughed land between the hedges, woods, a farm."""
    strip = Strip(WIDTH, NEAR)
    haze = (190, 224, 236)
    wheat, straw = (222, 176, 84), (240, 204, 112)
    leaf, sprout = (104, 170, 88), (140, 196, 100)
    earth, clay = (164, 118, 90), (184, 138, 104)
    back = hazed(((66, 134, 96), (110, 178, 108), (166, 216, 134)), haze, 0.32)
    front = hazed(((52, 122, 84), (98, 170, 88), (166, 218, 112)), haze, 0.20)

    def crops(weight, *parts):
        return [(start, end, first, final, blend(dark, haze, weight), blend(pale, haze, weight), width)
                for start, end, first, final, dark, pale, width in parts]

    for x, half, top in ((250, 200, 34), (600, 200, 30)):
        hill(strip, x, half, top, 46, hazed(back, haze, 0.30))
    left = hill(strip, 90, 190, 30, 150, back, crops(0.34, (-0.52, -0.22, 16, 60, wheat, straw, 3),
                                              (-0.20, 0.10, 12, 50, leaf, sprout, 3), (0.12, 0.5, 18, 64, wheat, straw,
                                                                                      4)))
    right = hill(strip, 400, 210, 38, 150, back, crops(0.34, (-0.50, -0.24, 26, 70, leaf, sprout, 3),
                                               (-0.22, 0.06, 14, 54, wheat, straw, 3),
                                               (0.08, 0.40, 18, 60, earth, clay, 3)))
    wood = hazed(((36, 96, 76), (58, 132, 78), (104, 176, 92)), haze, 0.26)
    trunk = blend((104, 72, 60), haze, 0.26)
    for x, size, ground in ((24, 9, left), (38, 11, left), (54, 8, left), (150, 9, left), (318, 8, right),
                            (333, 11, right), (349, 8, right), (478, 10, right), (494, 8, right)):
        tree(strip, x, ground(x) + 2, size, wood, trunk)
    barn(strip, 382, right(396) + 3, haze, 0.20)
    left = hill(strip, 250, 190, 54, 150, front, crops(0.20, (-0.50, -0.20, 14, 90, wheat, straw, 4),
                                                (-0.18, 0.12, 10, 70, earth, clay, 4),
                                                (0.14, 0.50, 16, 90, leaf, sprout, 4)))
    right = hill(strip, 560, 210, 46, 150, front, crops(0.20, (-0.52, -0.26, 18, 90, leaf, sprout, 4),
                                                (-0.24, 0.10, 12, 80, wheat, straw, 4),
                                                (0.12, 0.46, 16, 90, leaf, sprout, 4)))
    wood = hazed(((30, 88, 66), (54, 130, 66), (110, 182, 80)), haze, 0.14)
    trunk = blend((96, 64, 54), haze, 0.14)
    for x, size, ground in ((204, 10, left), (221, 13, left), (334, 10, left), (492, 9, right), (507, 12, right),
                            (626, 11, right), (642, 9, right)):
        tree(strip, x, ground(x) + 2, size, wood, trunk)
    straw_ramp = hazed(((190, 138, 66), (234, 188, 92), (250, 224, 140)), haze, 0.12)
    for x, ground in ((262, left), (277, left), (546, right), (560, right), (574, right)):
        hay(strip, x, ground(x) + 2, straw_ramp)
    meadow = hazed(((44, 112, 74), (78, 152, 76), (150, 208, 96)), haze, 0.12)
    for x, half, top in ((100, 230, 104), (430, 250, 98)):
        hill(strip, x, half, top, 150, meadow)
    strip.box(0, NEAR - 12, WIDTH, NEAR - 1, meadow[1])
    for x in range(8, WIDTH, 34):
        crown(strip, x, NEAR - 14 - (x * 7) % 9, 6 + x % 4, wood)
    strip.box(0, NEAR - 10, WIDTH, NEAR - 1, wood[0])
    return strip.image


def sea(strip, top, tones, glints, seed):
    """The sea from a row down to the foot of a picture, in flat bands, and the light it throws back in dashes."""
    bands = len(tones)
    for index, tone in enumerate(tones):
        first = top + (strip.height - top) * index // bands
        strip.box(0, first, strip.width, strip.height - 1, tone)
    rng = random.Random(seed)
    for index in range(glints[1]):
        y = top + 2 + int(rng.random() ** 1.3 * (strip.height - top - 4))
        length = 3 + (y - top) // 7 + rng.randrange(6)
        x = rng.randrange(strip.width)
        strip.box(x, y, x + length, y, glints[0])


def far_isles():
    """The far line of the isles: violet mountains in the sea, their feet in the light of the evening."""
    strip = Strip(WIDTH, FAR)
    sea(strip, 110, ((250, 178, 112), (236, 142, 112), (206, 112, 120), (168, 90, 126)), ((255, 220, 150), 70), 21)
    for x, half, top, seed, weight in ((330, 96, 52, 11, 0.50), (40, 80, 64, 12, 0.50), (520, 120, 34, 13, 0.34),
                                       (232, 70, 78, 14, 0.30), (430, 56, 84, 15, 0.24)):
        tones = hazed(((98, 52, 120), (138, 70, 130), (222, 118, 112)), (255, 176, 124), weight)
        bulge(strip, x, half, top, 114, tones, seed, None, 111)
        bulge(strip, x - half // 3, half // 2, top + (110 - top) // 3, 114, tones, seed + 50, None, 111)
        for step, y in enumerate((113, 116, 120)):
            strip.box(x - half + 12 + step * 14, y, x + half - 20 - step * 16, y, tones[1])
    return strip.image


def near_isles():
    """The nearer isles: round hills of golden grass over the sea, cypresses, white houses, a sail."""
    strip = Strip(WIDTH, NEAR)
    haze = (246, 160, 122)
    sea(strip, 48, ((190, 102, 122), (150, 84, 128), (116, 70, 128), (90, 60, 122)), ((255, 196, 136), 80), 22)
    grass = hazed(((136, 72, 78), (198, 124, 76), (252, 200, 112)), haze, 0.22)
    rock = hazed(((92, 48, 82), (134, 72, 88), (206, 122, 100)), haze, 0.18)
    leaf = hazed(((52, 52, 74), (84, 76, 70), (168, 126, 72)), haze, 0.12)
    wheat = blend((222, 150, 70), haze, 0.16), blend((248, 190, 96), haze, 0.16)
    vine = blend((130, 104, 72), haze, 0.16), blend((170, 128, 80), haze, 0.16)
    trunk = leaf[0]

    def isle(x, half, top, shore, crops):
        ground = hill(strip, x, half, top, shore + 6, grass, crops, shore)
        rng = random.Random(x)
        for column in range(x - half, x + half + 1):
            first = max(ground(column), shore - 5 - (column * 7 // 5) % 3)
            for y in range(first, shore + 1):
                strip.put(column, y, rock[2 if column < x - half // 2 and y == first else 1 if column < x else 0])
            if first <= shore and rng.random() < 0.7:
                strip.put(column, shore + 1, (255, 218, 166))
        for step in range(4):
            strip.box(x - half + 14 + step * 13, shore + 4 + step * 4, x + half - 26 - step * 12, shore + 4 + step * 4,
                      blend(rock[1], (100, 62, 120), 0.45))
        return ground

    west = isle(120, 116, 30, 76, ((-0.42, -0.12, 14, 60, *wheat, 3), (0.02, 0.34, 12, 60, *vine, 3)))
    east = isle(430, 140, 28, 84, ((-0.46, -0.20, 14, 60, *vine, 3), (-0.16, 0.12, 12, 60, *wheat, 3),
                            (0.14, 0.40, 16, 60, *vine, 3)))
    wall = hazed(((206, 146, 142), (252, 214, 176), (255, 240, 214)), haze, 0.10)
    roof = hazed(((120, 48, 66), (186, 78, 70), (240, 128, 84)), haze, 0.10)
    window = (120, 62, 84)
    for x, ground in ((122, west), (426, east), (454, east)):
        cottage(strip, x, ground(x + 14) + 1, wall, roof, window)
    for x, height, ground in ((100, 22, west), (109, 28, west), (152, 20, west), (396, 22, east), (406, 28, east),
                              (486, 20, east), (496, 25, east)):
        cypress(strip, x, ground(x) + 2, height, leaf)
    for x, size, ground in ((72, 8, west), (170, 8, west), (358, 9, east), (518, 8, east)):
        tree(strip, x, ground(x) + 2, size, leaf, trunk)
    west = isle(275, 70, 84, 122, ((-0.3, 0.1, 10, 40, *wheat, 3),))
    east = isle(620, 96, 72, 124, ((-0.36, -0.04, 12, 40, *vine, 3), (0.0, 0.3, 12, 40, *wheat, 3)))
    for x, height, ground in ((264, 22, west), (628, 26, east), (637, 20, east)):
        cypress(strip, x, ground(x) + 2, height, leaf)
    tree(strip, 286, west(286) + 2, 8, leaf, trunk)
    for x, y in ((232, 66), (530, 112)):
        strip.shape([(x, y - 18), (x, y - 2), (x + 11, y - 2)], (255, 236, 206))
        strip.shape([(x - 2, y - 14), (x - 2, y - 2), (x - 8, y - 2)], (244, 176, 138))
        strip.shape([(x - 9, y), (x + 12, y), (x + 8, y + 3), (x - 6, y + 3)], (92, 44, 70))
    return strip.image


def far_bluffs():
    """The far line of the bluffs: mountains under the moon, mist at their feet."""
    strip = Strip(WIDTH, FAR)
    haze = (74, 88, 160)
    rock = hazed(((38, 42, 98), (62, 72, 138), (128, 146, 208)), haze, 0.30)
    snow = hazed(((104, 122, 188), (198, 212, 246)), haze, 0.16)
    for x, half, top, seed in ((40, 110, 40, 31), (176, 96, 62, 32), (300, 126, 22, 33), (452, 104, 50, 34),
                               (560, 110, 30, 35)):
        bulge(strip, x, half, top, 134, rock, seed, (snow[0], snow[1], 14))
        bulge(strip, x - half // 3, half // 2, top + 34, 134, rock, seed + 50)
    for step, (y, tone) in enumerate(((104, 0.45), (116, 0.62), (130, 0.80))):
        color = blend(rock[1], (84, 100, 168), tone)
        for column in range(WIDTH):
            crest = y + 4.0 * math.sin(math.tau * (column * (2 + step) / WIDTH + step * 0.3)) + 2.0 * math.sin(
                math.tau * column * 5 / WIDTH + step)
            for row in range(round(crest), FAR):
                strip.put(column, row, color)
    return strip.image


def near_bluffs():
    """The nearer bluffs: flat hills with their pines, a village with its windows lit, lanterns, pumpkins."""
    strip = Strip(WIDTH, NEAR)
    haze = (64, 78, 148)
    back = hazed(((30, 34, 82), (46, 56, 112), (98, 124, 184)), haze, 0.30)
    front = hazed(((22, 26, 66), (34, 46, 94), (78, 118, 164)), haze, 0.16)
    dim, faint = blend((40, 60, 108), haze, 0.2), blend((52, 74, 122), haze, 0.2)
    for x, half, top in ((310, 200, 32), (640, 200, 34)):
        hill(strip, x, half, top, 46, hazed(back, haze, 0.30))
    west = hill(strip, 150, 200, 28, 150, back, ((-0.4, -0.1, 16, 60, dim, faint, 3),
                                                 (0.1, 0.42, 18, 60, dim, faint, 3)))
    east = hill(strip, 470, 220, 24, 150, back, ((-0.44, -0.16, 18, 60, dim, faint, 3),
                                                 (0.12, 0.4, 16, 60, dim, faint, 3)))
    leaf = hazed(((18, 24, 62), (30, 44, 88), (66, 100, 146)), haze, 0.20)
    for x, height, ground in ((68, 26, west), (82, 34, west), (97, 26, west), (232, 26, west), (246, 30, west),
                              (368, 26, east), (382, 34, east), (398, 28, east), (558, 28, east), (572, 34, east),
                              (588, 24, east)):
        pine(strip, x, ground(x) + 2, height, leaf)
    wall = hazed(((40, 42, 88), (66, 72, 126), (110, 124, 180)), haze, 0.10)
    roof = hazed(((26, 24, 62), (52, 44, 92), (112, 112, 170)), haze, 0.10)
    window = (255, 206, 104)
    for x, ground in ((122, west), (150, west), (434, east), (460, east), (490, east)):
        foot = ground(x + 10 + (6 if x > 460 else 0)) + 2
        halo(strip.image, x + 6, foot - 4, ((13, (255, 190, 100), 0.12), (8, (255, 200, 110), 0.18)))
        cottage(strip, x, foot, wall, roof, window)
    front_dim, front_faint = (34, 54, 98), (44, 68, 110)
    west = hill(strip, 320, 200, 56, 150, front, ((-0.42, -0.1, 14, 80, front_dim, front_faint, 4),
                                           (0.08, 0.4, 14, 80, front_dim, front_faint, 4)))
    east = hill(strip, 630, 210, 50, 150, front, ((-0.42, -0.14, 14, 80, front_dim, front_faint, 4),
                                           (0.06, 0.4, 14, 80, front_dim, front_faint, 4)))
    leaf = hazed(((12, 18, 50), (24, 38, 78), (62, 104, 146)), haze, 0.08)
    for x, height, ground in ((250, 32, west), (268, 40, west), (284, 28, west), (398, 34, west), (414, 28, west),
                              (556, 32, east), (572, 42, east), (690, 34, east), (706, 28, east)):
        pine(strip, x, ground(x) + 2, height, leaf)
    for x, ground in ((318, west), (334, west), (350, west), (612, east), (628, east), (644, east)):
        y = ground(x) + 2
        halo(strip.image, x % WIDTH, y - 4, ((11, (255, 170, 80), 0.14), (6, (255, 190, 90), 0.26)))
        strip.round(x, y - 3, 3.2, (206, 98, 44))
        strip.round(x - 0.6, y - 3.6, 2.0, (250, 164, 70))
        strip.box(x, y - 7, x, y - 6, (60, 78, 96))
        strip.box(x - 1, y - 4, x - 1, y - 4, (255, 240, 170))
        strip.box(x + 1, y - 4, x + 1, y - 4, (255, 240, 170))
    foot = hazed(((14, 20, 54), (26, 38, 80), (58, 92, 136)), haze, 0.04)
    for x, half, top in ((130, 230, 106), (460, 250, 98)):
        hill(strip, x, half, top, 150, foot)
    strip.box(0, NEAR - 12, WIDTH, NEAR - 1, foot[1])
    for x in range(10, WIDTH, 30):
        crown(strip, x, NEAR - 12 - (x * 7) % 9, 6 + x % 4, (foot[0], (20, 30, 68), foot[1]))
    strip.box(0, NEAR - 9, WIDTH, NEAR - 1, foot[0])
    return strip.image


# --- The carts --------------------------------------------------------------------------------------------------------

HAT = (
    "..tT.........",
    "..ttTe.......",
    "...ttTTe.....",
    "...tTTTTe....",
    "..ccccCCD....",
    "..cCCCCCD....",
    ".ttTTTTTTTee.")
FACE = (
    "yggggggggg",
    "ysffFKFFK.",
    ".yfFFKFFK.",
    "ysfFFFFFF.",
    "ysFFKFKFK.",
    "..gFFFFFg.")
FACES = {
    "back": {3: "ysfFFFKKF.", 4: "ysFFFFKKF."},
    "hurt": {1: "ysfKFKFKF.", 2: ".yfFKFFKF.", 4: "ysFFKKKKF."},
    "cheer": {3: "ysfFKFFFK.", 4: "ysFFFKKKF."},
}
SCARF = (
    "..ccccCCD.",
    ".cccCCCCCD",
    "cCCCCCCDDD",
    "DCD.......")


def wheel(turn):
    """A wheel of 9 by 9 pixels: a wooden rim and four spokes at an angle, in degrees, about a brass hub."""
    image = blank(9, 9)
    pixels = image.load()
    for y in range(9):
        for x in range(9):
            reach = math.hypot(x - 4, y - 4)
            if reach <= 3.0:
                pixels[x, y] = solid(DARK)
            elif reach <= 4.5:
                pixels[x, y] = solid(WOOD[3] if x + y < 7 else WOOD[2] if x + y < 11 else WOOD[1])
    for spoke in range(4):
        angle = math.radians(turn + 90.0 * spoke)
        for step in range(1, 7):
            pixels[round(4 + step * 0.5 * math.cos(angle)), round(4 + step * 0.5 * math.sin(angle))] = solid(WOOD[2])
    pixels[4, 4] = solid(BRASS[2])
    return image


def chassis():
    """The box of the cart, 32 by 9: a rail, a wide band painted in the color of the crew, a wooden floor."""
    image = blank(32, 9)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 31, 1), fill=solid(WOOD[2]))
    draw.rectangle((0, 0, 30, 0), fill=solid(WOOD[3]))
    draw.rectangle((1, 2, 30, 6), fill=solid(CREW[1]))
    draw.rectangle((1, 2, 30, 2), fill=solid(CREW[0]))
    draw.rectangle((1, 3, 30, 4), fill=solid(CREW[2]))
    draw.rectangle((2, 7, 29, 8), fill=solid(WOOD[1]))
    draw.rectangle((2, 8, 29, 8), fill=solid(WOOD[0]))
    return image


def mount():
    """The cheek that holds the barrel, 8 by 5: dark wood, higher in its middle."""
    return stamp((
        "..Vwwx..",
        "..Vwwx..",
        ".VVwwwx.",
        ".VVwwwx.",
        "VVwwwwxx"))


ARMS = {
    # The hands and the sleeves, left then right, from the place of the hat: they hold the pole and the breech.
    "idle": ((-2, 13), (0, 14), (10, 14), (12, 13)),
    "back": ((-3, 11), (-1, 12), (9, 11), (12, 9)),
    "hurt": ((-2, 15), (0, 14), (10, 14), (13, 15)),
    "cheer": ((-2, 8), (-1, 11), (11, 11), (13, 7)),
}


def scarecrow(cart, x, y, pose):
    """Draws the gunner in its cart, its hat at (x, y): at work, thrown back, hurt or cheering."""
    lean = {"back": -2, "hurt": 1}.get(pose, 0)
    left_hand, left_sleeve, right_sleeve, right_hand = ARMS[pose]
    lay(cart, stamp(("oOOOOOp",) * 5), x + 3, y + 13)
    for part, place in (("sy", left_hand), ("oO", left_sleeve), ("oOp", right_sleeve), ("ys", right_hand)):
        lay(cart, stamp((part, part)), x + place[0], y + place[1])
    face = list(FACE)
    for row, text in FACES.get(pose, {}).items():
        face[row] = text
    lay(cart, stamp(SCARF), x + 1, y + 13)
    lay(cart, stamp(HAT), x + lean, y - 1 if pose == "hurt" else y)
    lay(cart, stamp(face), x + 2 + lean, y + 7)
    lay(cart, stamp(HAT[-1:]), x + lean, y + 5 if pose == "hurt" else y + 6, line=False)


def cart_cell(turn=0.0, pose="idle"):
    """A cell of the carts, 40 by 32: the pennant, the gunner, the box, the cheek of the barrel, the wheels."""
    cell = blank(40, 32)
    back = -1 if pose == "back" else 0
    lay(cell, stamp(("v",) * 15), 6 + back, 2)
    lay(cell, stamp(("...cC", ".cccC", "ccCCC", ".CCCD", "...CD")), 1 + back, 2)
    scarecrow(cell, 8 + back, 1, pose)
    lay(cell, chassis(), 4 + back, 17)
    lay(cell, mount(), 16 + back, 12)
    for x in (6, 25):
        lay(cell, wheel(turn), x, 22)
    return cell


def wreck():
    """A cart blown apart: the box broken in two, a wheel lying aside, the hat on the heap, charred planks."""
    cell = blank(40, 32)
    char = {tone: blend(tone, OUTLINE, 0.45) for tone in WOOD + CREW}
    halves = chassis()
    pixels = halves.load()
    for y in range(9):
        for x in range(32):
            if pixels[x, y][3] and (12 < x < 21 or y > 6):
                pixels[x, y] = solid(char.get(pixels[x, y][:3], pixels[x, y][:3]))
    for part, angle, place in ((halves.crop((0, 0, 17, 9)), -24, (2, 17)), (halves.crop((16, 0, 32, 9)), 17, (18, 16))):
        wide = blank(24, 20)
        wide.paste(part, (3, 6))
        lay(cell, wide.rotate(angle, Image.NEAREST), place[0] - 3, place[1] - 5)
    lay(cell, stamp(("...vV", "..vV.", ".vV..", "vV...", "V....")), 28, 12)
    lay(cell, stamp(("wx...", ".wx..", ".wxx.", "..wx.")), 4, 14)
    lay(cell, stamp(("ys.y.ys", ".ysyys.", "ssysys.")), 14, 25)
    lay(cell, stamp(HAT), 13, 11)
    lay(cell, wheel(20.0), 29, 22)
    flat = wheel(45.0).resize((9, 4), Image.NEAREST)
    lay(cell, flat, 5, 27)
    return cell


def barrel():
    """The air cannon, 24 by 8, pointing right, its breech about the pivot (4, 4): iron, two brass hoops, a flared
    muzzle."""
    image = blank(24, 8)
    lay(image, stamp((
        "..hhh.........bb....bbb",
        ".hhihhhhhhhhhhbhhhhhbyb",
        "hiiiiiiiiiiiiibiiiiibbb",
        "iiijjiiiiiiiiibiiiiibbB",
        "iijjjjjjjjjjjjBjjjjjBBB",
        ".jjj..........BB....BBB")), 1, 1)
    return image


# --- The crops, the crate, the mill -----------------------------------------------------------------------------------

def centered(part, width, height):
    """A cell with a part and its dark line in its middle."""
    cell = blank(width, height)
    lay(cell, part, (width - part.width) // 2, (height - part.height) // 2)
    return cell


def apple():
    """An apple of 10 by 11 pixels, its stalk and its leaf."""
    image = blank(10, 11)
    ball(image, (0, 2, 9, 10), APPLE, 2.6)
    for x, y, color in ((4, 2, APPLE[0]), (5, 2, APPLE[0]), (4, 10, CLEAR), (5, 10, CLEAR), (4, 1, WOOD[0]),
                        (5, 0, WOOD[0]), (6, 1, LEAF[2]), (7, 0, LEAF[2]), (7, 1, LEAF[1]), (8, 0, LEAF[1]),
                        (2, 4, (255, 236, 214))):
        image.putpixel((x, y), color if color == CLEAR else solid(color))
    return image


def grapes():
    """A bunch of grapes, 13 by 14 pixels, with its leaf."""
    image = blank(13, 14)
    for x, y in ((4, 10), (6, 8), (2, 7), (8, 6), (0, 4), (4, 5), (8, 3), (4, 2)):
        ball(image, (x, y, x + 4, y + 4 if y < 10 else 13), GRAPE)
        image.putpixel((x + 1, y + 1), solid(GRAPE[3]))
    lay(image, stamp(("..lLL..", "lLLmmL.", ".mm.m..")), 4, 1)
    image.putpixel((6, 0), solid(WOOD[1]))
    return image


def chestnut():
    """A chestnut in its open burr, 14 by 13 pixels: the green spines around the brown fruit."""
    image = blank(15, 15)
    for index in range(14):
        angle = math.tau * index / 14.0
        for step in range(4, 8):
            x, y = round(7 + step * math.cos(angle)), round(7 + step * math.sin(angle))
            image.putpixel((x, y), solid(BURR[2] if x + y < 14 else BURR[1]))
    ball(image, (2, 2, 12, 12), (BURR[0], BURR[1], BURR[1], BURR[2]))
    nut = blank(8, 7)
    ball(nut, (0, 0, 7, 6), (NUT[0], NUT[1], NUT[2], NUT[3]))
    lay(image, nut, 4, 4)
    return image


def carrot():
    """A carrot pointing right, 20 by 8 pixels: its leaves behind, its point in front."""
    return stamp((
        ".lL.................",
        "lLLm.aabbbbb........",
        ".LLLaaabbbqbbb......",
        "lLLmabbqbbbbbbbbb...",
        "LLLmbbbbbbbbqbbccccc",
        ".mLLbbbbqbbbccccc...",
        ".lLmcbbbccccc.......",
        "..mm.ccccc.........."), {"a": CARROT[3], "b": CARROT[2], "c": CARROT[1], "q": CARROT[0]})


def pumpkin():
    """A pumpkin, 20 by 17 pixels: five ribs and a twisted stalk."""
    image = blank(20, 17)
    for left, right in ((0, 8), (11, 19), (3, 11), (8, 16), (5, 14)):
        ball(image, (left, 4, right, 16), CARROT, 2.4)
    draw = ImageDraw.Draw(image)
    for column in ((4, 6, 14), (15, 6, 14)):
        draw.line((column[0], column[1], column[0], column[2]), fill=solid(CARROT[0]))
    image.putpixel((7, 6), solid((255, 240, 190)))
    image.putpixel((7, 7), solid((255, 240, 190)))
    lay(image, stamp((".mL.", "..mL", ".mLL", "mLLL")), 8, 0)
    return image


def clod():
    """A clod of earth, 15 by 12 pixels, with a tuft of grass."""
    return stamp((
        "....l...L......",
        "...lL.lLL.L....",
        "..lLLLLLLLLm...",
        ".sLLLmLLmLLmd..",
        ".sssmddmdmddde.",
        "sssdddddsdddde.",
        "ssddedddddddee.",
        "sdddddddeddddee",
        ".ddddsddddddee.",
        ".edddddddeddee.",
        "..eedddddeeee..",
        "....eeeeee....."), {"s": EARTH[3], "d": EARTH[2], "e": EARTH[1]})


def bean():
    """A bean pod pointing right, 18 by 9 pixels, its beans showing."""
    return stamp((
        ".............lL...",
        "l............LLLm.",
        "LL.........lLLLm..",
        "mLLL...lLLLLlLm...",
        ".LlLLLLLlLLllLm...",
        ".mLllLLllLLLLm....",
        "..mLLLLLLLLmm.....",
        "...mmLLLmmm.......",
        ".....mmm.........."), {"l": (206, 246, 132), "L": (118, 202, 78), "m": (54, 136, 70)})


def crops_image():
    """The sheet of the crops, 8 cells of 24 by 24: the seven crops in the order of the catalog, then one berry."""
    image = blank((len(CROPS) + 1) * ICON, ICON)
    for index, draw in enumerate((apple, grapes, chestnut, carrot, pumpkin, clod, bean)):
        image.paste(centered(draw(), ICON, ICON), (index * ICON, 0))
    berry = blank(4, 4)
    ball(berry, (0, 0, 3, 3), GRAPE)
    berry.putpixel((1, 1), solid(GRAPE[3]))
    image.paste(centered(berry, ICON, ICON), (len(CROPS) * ICON, 0))
    return image


def crate():
    """A supply crate, 16 by 16: planks, a frame, and a red cross-tie."""
    image = blank(16, 16)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 15, 15), fill=solid(OUTLINE))
    draw.rectangle((1, 1, 14, 14), fill=solid(WOOD[1]))
    for x in (4, 7, 10):
        draw.line((x, 3, x, 12), fill=solid(WOOD[0]))
    for step in range(9):
        draw.point(((3 + step, 12 - step), (4 + step, 12 - step)), fill=solid(WOOD[3]))
        draw.point((4 + step, 13 - step), fill=solid(WOOD[0]))
    draw.rectangle((1, 1, 14, 2), fill=solid(WOOD[2]))
    draw.rectangle((1, 1, 2, 14), fill=solid(WOOD[2]))
    draw.rectangle((13, 1, 14, 14), fill=solid(WOOD[2]))
    draw.rectangle((1, 13, 14, 14), fill=solid(WOOD[2]))
    draw.line((1, 1, 14, 1), fill=solid(WOOD[3]))
    draw.line((1, 1, 1, 14), fill=solid(WOOD[3]))
    draw.line((3, 3, 12, 3), fill=solid(WOOD[0]))
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        image.putpixel((x, y), solid(BRASS[2]))
    return image


def parachute():
    """A parachute, 24 by 18: a canopy of five gores, orange and cream, its cords joined over the crate."""
    image = blank(24, 18)
    canopy = blank(22, 10)
    tones = ((GOLD[1], GOLD[2]), (CREAM[1], CREAM[2]))
    for y in range(10):
        reach = 11.0 * math.sqrt(max(0.0, 1.0 - ((9.6 - y) / 10.0) ** 2))
        for x in range(22):
            offset = x - 10.5
            if abs(offset) > reach:
                continue
            gore = sum(offset / max(1.0, reach) > edge for edge in (-0.68, -0.26, 0.26, 0.68))
            if y == 9 and abs(abs(offset / max(1.0, reach)) - (0.0, 0.47, 0.84)[abs(gore - 2)]) < 0.09:
                continue
            canopy.putpixel((x, y), solid(tones[gore % 2][1 if offset < 1 + y * 0.3 and y < 8 else 0]))
    draw = ImageDraw.Draw(image)
    for x in (1, 6, 17, 22):
        draw.line((x, 10, 11 if x < 12 else 12, 17), fill=solid(OUTLINE))
    lay(image, canopy, 1, 1)
    return image


def mill():
    """The tower of the windmill, 28 by 44, its axle at (14, 13): stone in courses, a wooden cap, a door."""
    image = blank(28, 44)
    tower = blank(28, 44)
    pixels = tower.load()
    for y in range(14, 43):
        half = 6.0 + (y - 14) * 0.17
        for x in range(28):
            offset = x - 13.5
            if abs(offset) <= half:
                share = offset / half
                pixels[x, y] = solid(CREAM[2] if share < -0.45 else CREAM[1] if share < 0.35 else CREAM[0])
                if y % 6 == 1 and (x + y // 6 * 3) % 7 < 3:
                    pixels[x, y] = solid(blend(pixels[x, y], CREAM[0], 0.6))
    draw = ImageDraw.Draw(tower)
    draw.rectangle((11, 34, 16, 42), fill=solid(WOOD[1]))
    draw.rectangle((11, 34, 11, 42), fill=solid(WOOD[2]))
    draw.rectangle((12, 33, 15, 33), fill=solid(WOOD[1]))
    draw.rectangle((12, 22, 15, 26), fill=solid(DARK))
    draw.rectangle((12, 24, 15, 24), fill=solid(CREAM[1]))
    lay(image, tower, 0, 0)
    lay(image, stamp((
        ".......tt.......",
        "......tTTT......",
        ".....ttTTTe.....",
        "....ttTTTTee....",
        "...ttTTTTTTee...",
        "..tttTTTTTTTee..",
        ".tttTTTTTTTTeee.",
        "tttTTTTTTTTTTeee",
        ".TTTTTTTTTTTeee.")), 6, 5)
    lay(image, stamp((".b.", "bbB", ".B.")), 12, 11)
    return image


def sails():
    """The four sails of the windmill, 44 by 44, turning about its center: a beam, a lattice and its canvas."""
    image = blank(44, 44)
    pixels = image.load()
    for y in range(44):
        for x in range(44):
            u, v = x - 21.5, y - 21.5
            for _ in range(4):
                u, v = v, -u
                if 1.0 < u < 21.0 and -1.0 <= v < 1.0:
                    pixels[x, y] = solid(WOOD[1] if v < 0 else WOOD[0])
                    break
                if 5.0 < u < 20.0 and 1.0 <= v < 7.0:
                    ribs = int(u - 5) % 5 == 4 or v >= 6.0
                    pixels[x, y] = solid(WOOD[2] if ribs else CREAM[2] if v < 4.0 else CREAM[1])
                    break
    result = outlined(image)
    lay(result, stamp((".bb.", "bbbB", "bBBB", ".BB.")), 20, 20)
    return result


def water():
    """The surface of the water, 12 cells of 64 by 12 in one column: four frames of a rolling crest for the fields,
    then for the isles and for the bluffs. The body has the color and the opacity of the water under the strip."""
    image = blank(64, 12 * 12)
    pixels = image.load()
    for land, (foam, crest, body) in enumerate(WATERS.values()):
        for frame in range(4):
            top = (land * 4 + frame) * 12
            for x in range(64):
                turn = x / 64.0 + frame / 16.0
                level = 3.0 + 1.6 * math.sin(math.tau * 4 * turn) + 0.7 * math.sin(math.tau * 2 * (x / 64.0) + 1.0)
                first = round(level)
                slope = math.cos(math.tau * 4 * turn)
                for y in range(first, 12):
                    pixels[x, top + y] = body
                pixels[x, top + first] = solid(foam)
                if slope < 0.1:
                    pixels[x, top + first + 1] = solid(foam if slope < -0.75 else crest)
                row = {0: 8, 1: 8, 2: 8, 8: 10, 9: 10}.get((x + frame * 8) % 32 // 2)
                if row:
                    pixels[x, top + row] = blend(body, crest, 0.55) + (body[3],)
    return image


def glow():
    """A white round light for additive drawing, 64 by 64: full at its center, nothing at its edge."""
    image = blank(64, 64)
    pixels = image.load()
    for y in range(64):
        for x in range(64):
            reach = max(0.0, 1.0 - math.hypot(x - 31.5, y - 31.5) / 32.0)
            pixels[x, y] = (255, 255, 255, min(255, int(280 * reach * reach)))
    return image


# The bits the particles are drawn with, in shades of grey that their colors tint: "W" the light, "u" the middle, "U" the
# shade, "K" the line, each picture in the middle of a cell of 16 by 16 pixels.
BIT = 16
BIT_COLORS = {"W": (255, 255, 255), "u": (214, 214, 214), "U": (158, 158, 158), "K": (74, 74, 74)}
BITS = [
    # 4 to 6: three clods, or lumps of juice
    ["..KKK..", ".KWuuK.", "KWuuuUK", "KuuuUUK", ".KUUUK.", "..KKK.."],
    [".KKK.", "KWuuK", "KuuUK", ".KKK."],
    [".KK.", "KWuK", "KuUK", ".KK."],
    # 7: a drop
    [".W.", "WuW", "uuU", ".U."],
    # 8: a splinter of a board
    ["KKKKKKKKK..", "KWWWuuuuuKK", "KuuuuuUUUUK", ".KKKKKKKKKK"],
    # 9: a seed
    [".KKK..", "KWWuKK", "KWuuuK", ".KKKK."],
    # 10 to 12: a leaf that turns
    ["....KK.", "..KKWuK", ".KWuuK.", "KWuuUK.", "KuUKK..", "KKK...."],
    [".......", "KKKKKK.", "KWWuuUK", ".KKKKK."],
    ["KK.....", "KWKKK..", ".KWuuK.", ".KuuUUK", "..KKUUK", "....KK."],
]


def puff(radius, seed, holes=0):
    """A round puff of smoke with a bumpy edge, light at its top left, with holes where it dissolves."""
    dice = random.Random(seed)
    image = blank(BIT, BIT)
    middle = BIT / 2.0 - 0.5
    lumps = [(middle, middle, radius * 0.72)]
    for index in range(6):
        angle = math.tau * index / 6.0 + dice.uniform(-0.3, 0.3)
        lumps.append((middle + math.cos(angle) * radius * 0.5, middle + math.sin(angle) * radius * 0.5,
                      radius * dice.uniform(0.38, 0.52)))
    for x, y, size in lumps:
        disc(image, x, y, size, BIT_COLORS["U"])
    for x, y, size in lumps:
        disc(image, x - radius * 0.12, y - radius * 0.14, size * 0.82, BIT_COLORS["u"])
    for x, y, size in lumps:
        disc(image, x - radius * 0.24, y - radius * 0.28, size * 0.55, BIT_COLORS["W"])
    for _ in range(holes):
        x, y = dice.randrange(BIT), dice.randrange(BIT)
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            image.putpixel((min(BIT - 1, x + dx), min(BIT - 1, y + dy)), CLEAR)
    return image


def bits():
    """The bits of the particles, in cells of 16 by 16 pixels: 0 to 3 a puff that dissolves, then the pictures above,
    13 a small disc, 14 a dash of light."""
    strip = blank(BIT * 8, BIT * 2)
    cells = [puff(7.6, 5), puff(7.4, 6, 4), puff(6.4, 7, 9), puff(4.6, 8, 12)]
    for rows in BITS:
        cell = blank(BIT, BIT)
        cell.paste(stamp(rows, BIT_COLORS), ((BIT - len(rows[0])) // 2, (BIT - len(rows)) // 2))
        cells.append(cell)
    round_one = blank(BIT, BIT)
    disc(round_one, BIT / 2.0 - 0.5, BIT / 2.0 - 0.5, 7.5, BIT_COLORS["W"])
    dash = blank(BIT, BIT)
    ImageDraw.Draw(dash).line((3, 7, 12, 7), fill=solid(BIT_COLORS["W"]), width=2)
    cells += [round_one, dash]
    for index, cell in enumerate(cells):
        strip.paste(cell, (index % 8 * BIT, index // 8 * BIT))
    return strip


def lights():
    """The flash of a blast and the ring it pushes out, white, in two cells of 64 by 64 pixels."""
    strip = blank(128, 64)
    disc(strip, 31.5, 31.5, 31.5, BIT_COLORS["W"])
    ring = blank(64, 64)
    disc(ring, 31.5, 31.5, 31.5, BIT_COLORS["W"])
    pixels = ring.load()
    for y in range(64):
        for x in range(64):
            if math.hypot(x - 31.5, y - 31.5) <= 28.0:
                pixels[x, y] = CLEAR
    strip.paste(ring, (64, 0))
    return strip


# The three sizes of a blast: the radius it is drawn for, its sparks and its puffs.
BLASTS = {"small": (0.75, 7, 4), "medium": (1.5, 16, 8), "big": (3.0, 34, 16)}
# The juice of each crop, from its color to the one it ends with; a clod throws earth.
JUICES = {"apple": ("#F0563E", "#A81C2C"), "grapes": ("#A65CC4", "#5C2A80"), "chestnut": ("#C2743E", "#6E3626"),
          "carrot": ("#FF9A34", "#C85C1E"), "pumpkin": ("#FFA63C", "#C4581C"), "clod": ("#96643E", "#5E3A2A")}


def write_particles(name, comment, **members):
    """Writes the definition file of particles."""
    write_json(os.path.join(PARTICLES, name + ".json"),
               {"format": "lionengine.particles", "version": 1, "comment": comment, **members})


def disc_area(size):
    """The members of an area, round."""
    return {"shape": "CIRCLE", "width": size, "height": size}


def frames(first, last, choice="RANDOM"):
    """The members of the frames of particles."""
    return {"first": first, "last": last, "choice": choice}


def blast_particles():
    """The parts of a blast in its three sizes, then the effects that hold them."""
    for size, (radius, sparks, puffs) in BLASTS.items():
        write_particles("flash-" + size, "The flash of a %s blast: one white disc, gone at once." % size,
                        life=0.075, size={"start": radius * 0.9, "end": radius * 1.6},
                        color={"start": "#FFFFFF", "end": "#FFE48A"}, opacity={"start": 1, "end": 0.35},
                        frames=frames(0, 0))
        write_particles("ring-" + size, "The ring a %s blast pushes out to its whole radius." % size,
                        life=0.22, size={"start": radius * 0.8, "end": radius * 2.5},
                        color={"start": "#FFF6D0", "end": "#FFB04A"}, opacity={"start": 0.85, "end": 0},
                        easing="QUAD_OUT", frames=frames(1, 1), blend="ADDITIVE")
        write_particles("sparks-" + size, "The sparks of a %s blast, thrown all around, that fall." % size,
                        area=disc_area(radius * 0.4), direction={"angle": 90, "spread": 300},
                        speed=[3.0 + radius * 1.5, 7.0 + radius * 3.0], life=[0.25, 0.55], gravity=[0, -14],
                        drag=1.2, size={"start": [0.45, 0.6], "end": 0.2},
                        color={"start": "#FFF2B0", "end": "#FF7A2A"}, opacity={"start": 1, "end": 0.2},
                        rotation={"aligned": True}, frames=frames(14, 14), blend="ADDITIVE")
        write_particles("smoke-" + size, "The smoke of a %s blast: puffs that slow down, rise and drift with the "
                                         "wind." % size,
                        area=disc_area(radius * 0.9), direction={"angle": 90, "spread": 360},
                        speed=[0.6, 1.4 + radius * 1.2], life=[0.4, 0.75 + radius * 0.12], gravity=[0, 2.0], drag=3.5,
                        size={"start": [0.4 + radius * 0.2, 0.55 + radius * 0.3], "end": 0.7 + radius * 0.35},
                        color={"start": "#FFF0D8", "end": "#8C7E88"}, opacity={"start": 0.85, "end": 0.15},
                        rotation={"start": [-20, 20], "spin": [-40, 40]}, frames=frames(0, 3, "LIFE"))
        write_json(os.path.join(PARTICLES, "blast-" + size + ".json"), {
            "format": "lionengine.particle-effect", "version": 1,
            "comment": "A blast of about %s m of radius: its smoke, its sparks, its ring and its flash." % radius,
            "parts": [
                {"particles": "particles/smoke-%s.json" % size, "sheet": "sheets/bits.json", "capacity": puffs * 4,
                 "burst": puffs, "delay": 0.04},
                {"particles": "particles/sparks-%s.json" % size, "sheet": "sheets/bits.json", "capacity": sparks * 4,
                 "burst": sparks},
                {"particles": "particles/ring-%s.json" % size, "sheet": "sheets/lights.json", "capacity": 8, "burst": 1},
                {"particles": "particles/flash-%s.json" % size, "sheet": "sheets/lights.json", "capacity": 8, "burst": 1}]})


def lump_particles():
    """What falls on the ground: the clods of a dig, the juice of each crop, its seeds, the splinters."""
    ground = {"contact": "DIE", "bounces": 1, "restitution": 0.25, "friction": 0.5}
    write_particles("clods", "The clods a dig throws, tinted as the soil of the landscape: they fall, bounce once and "
                             "break on the ground.",
                    area=disc_area(1.2), direction={"angle": 90, "spread": 130}, speed=[2.5, 8.0], life=[0.9, 1.6],
                    gravity=[0, -16], drag=0.2, ground=ground, size={"start": [0.4, 0.55], "end": [0.35, 0.45]},
                    rotation={"start": [0, 360], "spin": [-360, 360]}, frames=frames(4, 6))
    for name, (start, end) in JUICES.items():
        write_particles("juice-" + name, "The bits of the crop %s, that stay a moment where they fall." % name,
                        area=disc_area(0.5), direction={"angle": 90, "spread": 200}, speed=[2.0, 7.0],
                        life=[0.7, 1.2], gravity=[0, -15], drag=0.3,
                        ground={"contact": "STAY", "bounces": 0, "restitution": 0, "friction": 1},
                        size={"start": [0.4, 0.6], "end": 0.3}, color={"start": start, "end": end},
                        opacity={"start": 1, "end": 0.6}, rotation={"start": [0, 360], "spin": [-200, 200]},
                        frames=frames(5, 7))
    write_particles("seeds", "The seeds of a pumpkin: they bounce and lie on the ground for a moment.",
                    area=disc_area(0.6), direction={"angle": 90, "spread": 170}, speed=[3.0, 9.0], life=[1.0, 1.7],
                    gravity=[0, -15], drag=0.2,
                    ground={"contact": "STAY", "bounces": 2, "restitution": 0.4, "friction": 0.4},
                    size={"start": 0.5, "end": 0.4}, color={"start": "#FFF2C8", "end": "#E8CC90"},
                    rotation={"start": [0, 360], "spin": [-500, 500]}, frames=frames(9, 9))
    write_particles("splinters", "The boards of a wreck or of a crate: they spin, bounce and lie on the ground for a "
                                 "moment.",
                    area=disc_area(0.6), direction={"angle": 90, "spread": 170}, speed=[2.5, 8.0], life=[0.9, 1.6],
                    gravity=[0, -14], drag=0.3,
                    ground={"contact": "STAY", "bounces": 2, "restitution": 0.35, "friction": 0.5},
                    size={"start": [0.4, 0.6], "end": [0.35, 0.5]}, color={"start": "#EEBC78", "end": "#9E623A"},
                    rotation={"start": [0, 360], "spin": [-600, 600]}, frames=frames(8, 8))


def air_particles():
    """What hangs in the air: the smoke of a shot, its trail, the dust of the wheels, a splash, the leaves."""
    puffs = frames(0, 3, "LIFE")
    write_particles("muzzle", "The smoke at the mouth of a barrel, thrown to the side it points at.",
                    area=disc_area(0.15), direction={"angle": 90, "spread": 360}, speed=[0.3, 1.8], life=[0.3, 0.6],
                    gravity=[0, 1.5], drag=4.0, size={"start": [0.25, 0.4], "end": 0.6},
                    color={"start": "#FFF6E0", "end": "#B4A8AC"}, opacity={"start": 0.9, "end": 0.1},
                    rotation={"spin": [-60, 60]}, frames=puffs)
    write_particles("trail", "The thin trail behind a crop in flight.",
                    rate=45, area=disc_area(0.08), direction={"angle": 90, "spread": 360}, speed=[0.0, 0.25],
                    life=[0.25, 0.45], drag=3.0, size={"start": [0.2, 0.28], "end": 0.08},
                    color={"start": "#FFF6E0", "end": "#D8CCC8"}, opacity={"start": 0.55, "end": 0},
                    frames=frames(13, 13))
    write_particles("dust", "The dust under wheels that turn, tinted as the soil of the landscape.",
                    rate=22, area={"shape": "RECTANGLE", "width": 0.9, "height": 0.08},
                    direction={"angle": 90, "spread": 120}, speed=[0.2, 0.9], life=[0.3, 0.6], gravity=[0, 0.6],
                    drag=2.5, size={"start": [0.2, 0.32], "end": 0.5}, opacity={"start": 0.65, "end": 0},
                    rotation={"spin": [-50, 50]}, frames=puffs)
    write_particles("splash", "The drops of a splash, that fall back in the water.",
                    area={"shape": "RECTANGLE", "width": 0.9, "height": 0.1}, direction={"angle": 90, "spread": 60},
                    speed=[3.0, 9.0], life=[0.5, 0.95], gravity=[0, -16], drag=0.4,
                    size={"start": [0.45, 0.7], "end": 0.3}, color={"start": "#FFFFFF", "end": "#A4DCF8"},
                    opacity={"start": 0.95, "end": 0.4}, frames=frames(5, 7))
    write_particles("leaves", "Leaves carried over the whole ridge: the wind drives them, their rate and their speed "
                              "with it; they fade before they end.",
                    rate=15, area={"shape": "RECTANGLE", "width": 56, "height": 22},
                    direction={"angle": 270, "spread": 60}, speed=[0.2, 0.8], life=[4.0, 7.0], gravity=[0, -0.9],
                    drag=1.6, size={"start": [0.35, 0.55], "end": [0.35, 0.5]}, opacity={"start": 0.95, "end": 0},
                    easing="QUAD_IN", rotation={"start": [0, 360], "spin": [-160, 160]},
                    ground={"contact": "STAY", "bounces": 0, "restitution": 0, "friction": 1}, frames=frames(10, 12))


def particles():
    """The definition file of every particle, and of the effects made of several."""
    blast_particles()
    lump_particles()
    air_particles()
    provenance(PARTICLES, "The particles of the Windfall Ridge showcase game: the parts and the effects of a blast in "
                          "three sizes, clods, the juice and the seeds of the crops, splinters, smoke, a trail, dust, "
                          "a splash and leaves. Run the script again to regenerate everything.")


def crops():
    """The catalog of the crops the carts throw."""
    items = []
    for index, (key, name, attributes) in enumerate(CROPS):
        items.append({
            "id": key,
            "name": name,
            "category": "crop",
            "maxStack": MAX_STACK,
            "quality": "harvest",
            "attributes": attributes,
            "icon": {"image": ICONS, "x": index * ICON, "y": 0, "width": ICON, "height": ICON},
        })
    write_json(os.path.join(ITEMS, "crops.json"), {
        "format": "lionengine.items",
        "version": 1,
        "comment": "The crops of Windfall Ridge, in the order of the bar: every number of a shot is an attribute read "
                   "by the rules, in meters, seconds and meters per second, the damage in points of health, the speed "
                   "and the wind factors of the shot. A crop without stock is never used up.",
        "qualities": [{"id": "harvest", "name": "Harvest", "color": "#FFFFFF"}],
        "attributes": [{"id": key, "label": label, "color": "#FFFFFF"} for key, label in ATTRIBUTES],
        "descriptionColor": "#A0A0A0",
        "items": items,
    })
    provenance(ITEMS, "The catalog of the seven crops of the Windfall Ridge showcase game (lionengine.items), written "
                      "by the script from its table: the numbers of the shots, and the cell of the icon of each crop. "
                      "Run the script again to regenerate it.")


# --- The heads-up display ---------------------------------------------------------------------------------------------

def board(width, height, ramp, fill, rim=2):
    """A wooden board: its dark line with cut corners, a rim lit on the upper left, a sunk field."""
    image = blank(width, height)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, width - 1, height - 1), fill=solid(OUTLINE))
    draw.rectangle((1, 1, width - 2, height - 2), fill=solid(ramp[1]))
    draw.line((1, 1, width - 2, 1), fill=solid(ramp[2]))
    draw.line((1, 1, 1, height - 2), fill=solid(ramp[2]))
    draw.line((2, height - 2, width - 2, height - 2), fill=solid(ramp[0]))
    draw.line((width - 2, 2, width - 2, height - 2), fill=solid(ramp[0]))
    draw.rectangle((rim + 1, rim + 1, width - rim - 2, height - rim - 2), fill=solid(OUTLINE))
    draw.rectangle((rim + 2, rim + 2, width - rim - 3, height - rim - 3), fill=tuple(fill))
    for x in (0, width - 1):
        for y in (0, height - 1):
            image.putpixel((x, y), CLEAR)
    return image


FIELD = (72, 46, 52, 255)
FIELD_LIT = (120, 76, 60, 255)


def slot(selected):
    """The place of a crop in the bar, 22 by 22, or the 24 by 24 one of the crop chosen, framed in brass."""
    if not selected:
        cell = blank(24, 24)
        cell.paste(board(22, 22, WOOD[:3], FIELD, 1), (1, 1))
        return cell
    cell = board(24, 24, BRASS, FIELD_LIT, 2)
    for x, y in ((2, 2), (21, 2), (2, 21), (21, 21)):
        cell.putpixel((x, y), solid((255, 244, 190)))
    return cell


def clock():
    """The frame of the clock, 24 by 24: a round brass case, a dark face for the digits, twelve marks."""
    image = blank(24, 24)
    for radius, color in ((11.9, OUTLINE), (10.9, BRASS[1]), (9.0, OUTLINE), (8.4, FIELD)):
        disc(image, 11.5, 11.5, radius, color)
    pixels = image.load()
    for y in range(24):
        for x in range(24):
            if 9.0 < math.hypot(x - 11.5, y - 11.5) <= 10.9:
                pixels[x, y] = solid(BRASS[2] if x + y < 20 else BRASS[1] if x + y < 28 else BRASS[0])
    return image


def flag(tones):
    """The pennant of a crew, 12 by 12: its pole and a pointed flag."""
    keys = {"a": tones[2], "b": tones[1], "d": tones[0]}
    image = blank(12, 12)
    lay(image, stamp(("v", "v", "v", "v", "v", "v", "v", "v", "V", "V")), 1, 1)
    lay(image, stamp(("aabb....", "aaabbb..", "abbbbbbb", "bbbbdd..", "bddd...."), keys), 3, 1)
    return image


HEART = (
    ".aa...bb.",
    "aAab.bbbb",
    "aabbbbbbb",
    "abbbbbbbd",
    ".bbbbbbd.",
    "..bbbbd..",
    "...bbd...",
    "....d....")
ENDLESS = (
    "..aa...aa..",
    ".a..a.a..b.",
    "a....a....b",
    "a....b....b",
    ".a..b.b..b.",
    "..bb...bb..")
ARROW = (
    "........a.....",
    "........aa....",
    "aaaaaaaaaaa...",
    "aaaaaaaaaaaa..",
    "bbbbbbbbbbbbb.",
    "bbbbbbbbbbbb..",
    "bbbbbbbbbbb...",
    "........bb....",
    "........b.....")
TOUCH = (
    ".......aa",
    ".....aaaa",
    "...aaaaaa",
    ".aaaaaaaa",
    "aaaaaaaaa",
    "bbbbbbbbb",
    ".bbbbbbbb",
    "...bbbbbb",
    ".....bbbb",
    ".......bb")
POINTER = (
    "aaaaaaaaa",
    ".aabbbbd.",
    "..abbbd..",
    "...abd...",
    "....d....")


def hud():
    """The cells of the display, 8 by 2 of 24 by 24 pixels, each picture in the middle of its cell."""
    brass = {"a": BRASS[2], "b": BRASS[1], "d": BRASS[0]}
    pale = {"a": (255, 250, 236), "b": (222, 208, 196)}
    red = {"a": APPLE[2], "A": (255, 226, 206), "b": APPLE[1], "d": APPLE[0]}
    arrow = stamp(TOUCH, pale)
    pause = stamp(("aaa..aaa",) * 5 + ("bbb..bbb",) * 5, pale)
    dot = blank(5, 5)
    disc(dot, 2, 2, 2.3, (255, 250, 236))
    small = blank(3, 3)
    disc(small, 1, 1, 1.2, (255, 250, 236))
    cross = stamp(("bbb......bbb", "b..........b", "b..........b", "............", "............", ".....bb.....",
                   ".....bb.....", "............", "............", "b..........b", "b..........b", "bbb......bbb"),
                  {"b": (255, 236, 150)})
    cells = [slot(False), slot(True), clock(),
             centered(flag(CREWS["russets"]), 24, 24), centered(flag(CREWS["damsons"]), 24, 24),
             centered(stamp(HEART, red), 24, 24), centered(wheel(0.0), 24, 24), centered(stamp(ENDLESS, pale), 24, 24),
             centered(stamp(ARROW, brass), 24, 24), centered(arrow, 24, 24),
             centered(arrow.transpose(Image.FLIP_LEFT_RIGHT), 24, 24), centered(pause, 24, 24),
             centered(dot, 24, 24), centered(small, 24, 24), centered(stamp(POINTER, brass), 24, 24),
             centered(cross, 24, 24)]
    image = blank(8 * 24, 2 * 24)
    for index, cell in enumerate(cells):
        image.paste(cell, (index % 8 * 24, index // 8 * 24))
    return image


def gauges():
    """The gauges, 6 cells of 96 by 12 in one column: the frame of the wind and its fill, the frame of the power and
    its fill, the frame of the fuel and its fill. A fill has the place of its frame, for a part of it to be drawn."""
    image = blank(96, 6 * 12)
    draw = ImageDraw.Draw(image)
    wind = board(96, 10, WOOD[:3], FIELD, 1)
    image.paste(wind, (0, 1))
    for level in range(-10, 11):
        x = 47 + level * 4
        if level % 5 == 0 and level:
            draw.rectangle((x, 5, x + 1, 7), fill=solid(WOOD[1]))
    draw.rectangle((46, 1, 49, 10), fill=solid(OUTLINE))
    draw.rectangle((47, 0, 48, 11), fill=solid(BRASS[2]))
    image.putpixel((48, 11), solid(BRASS[1]))
    for x in range(3, 93):
        if 46 <= x <= 49:
            continue
        reach = abs(x - 47.5) / 45.0
        tone = (128, 214, 236) if reach < 0.4 else (250, 206, 92) if reach < 0.75 else (240, 104, 62)
        draw.line((x, 12 + 4, x, 12 + 7), fill=solid(tone))
        draw.point((x, 12 + 4), fill=solid(blend(tone, (255, 255, 255), 0.5)))
        draw.point((x, 12 + 7), fill=solid(blend(tone, OUTLINE, 0.25)))
    for row, tones in ((2, ((104, 200, 84), (250, 206, 76), (236, 72, 52))),
                       (4, ((236, 160, 62), (244, 178, 74), (250, 196, 88)))):
        image.paste(board(64, 10, WOOD[:3], FIELD, 1), (0, row * 12 + 1))
        for x in range(3, 61):
            tone = tones[(x - 3) * 3 // 58]
            top = (row + 1) * 12 + 4
            draw.line((x, top, x, top + 2), fill=solid(tone))
            draw.point((x, top + 3), fill=solid(blend(tone, OUTLINE, 0.25)))
            draw.point((x, top), fill=solid(blend(tone, (255, 255, 255), 0.42)))
    return image


def panel():
    """The board of the menu, of the pause and of the lists, a nine-slice of 24 by 24 with borders of 8: a wooden
    frame with a nail in each corner, a dark field that lets a little of the picture through."""
    image = board(24, 24, WOOD[:3], (52, 32, 44, 236), 3)
    for x, y in ((3, 3), (20, 3), (3, 20), (20, 20)):
        image.putpixel((x, y), solid(BRASS[2]))
    return image


def map_frame():
    """The frame of the small map, a nine-slice of 24 by 24 with borders of 6, its center empty."""
    image = board(24, 24, WOOD[:3], (0, 0, 0, 0), 2)
    for x, y in ((2, 2), (21, 2), (2, 21), (21, 21)):
        image.putpixel((x, y), solid(BRASS[2]))
    return image


def banner():
    """The ribbon of the banners, cells of 16 by 16 in 3 columns: its left end, its middle that repeats, its right
    end; a row in wheat gold, one in the color of each crew."""
    image = blank(48, 48)
    ramps = [(GOLD[0], (214, 118, 48), GOLD[2])] + [tones[:3] for tones in CREWS.values()]
    for row, (dark, middle, light) in enumerate(ramps):
        top = row * 16
        for x in range(48):
            for y in range(16):
                tail = x < 12 or x >= 36
                side = x if x < 24 else 47 - x
                if tail:
                    notch = 5 - abs(y - 9) if 3 < y < 15 else -1
                    if 4 <= y <= 14 and side >= max(0, notch) and side <= 11:
                        edge = y in (4, 14) or side == max(0, notch)
                        image.putpixel((x, top + y), solid(OUTLINE if edge else dark))
                if 7 <= side and 1 <= y <= 12:
                    edge = y in (1, 12) or side == 7
                    tone = OUTLINE if edge else light if y == 2 else dark if y == 11 else middle
                    image.putpixel((x, top + y), solid(tone))
        for side in (7, 8, 9):
            for x in (side, 47 - side):
                image.putpixel((x, top + 13), solid(OUTLINE))
    return image


# --- The files --------------------------------------------------------------------------------------------------------

def font():
    """The font sheet: 16 columns by 6 rows of 8 by 10 pixels, the characters of the Neon Rally script: glyphs of a
    warm white, creamier toward their foot, with the dark line of the game, thicker under them."""
    rally = load("generate-assets.py")
    image = blank(16 * 8, rally.FONT_ROWS * 10)
    pixels = image.load()
    for index, character in enumerate(rally.CHARACTERS):
        left, top = index % 16 * 8, index // 16 * 10
        lit = {(x + 1, y + 1) for y, row in enumerate(rally.FONT[character].split(" "))
               for x, value in enumerate(row) if value == "#"}
        for x, y in lit:
            for dx in (-1, 0, 1):
                for dy in (-1, 0, 1, 2):
                    if (x + dx, y + dy) not in lit and 0 <= x + dx < 8 and 0 <= y + dy < 10:
                        pixels[left + x + dx, top + y + dy] = solid(OUTLINE)
        for x, y in lit:
            pixels[left + x, top + y] = solid((255, 255, 250) if y < 5 else (248, 240, 224))
    return image


def write_sheet(name, comment, image, width, height, **others):
    """Writes the definition file of a sheet."""
    write_json(os.path.join(SHEETS, name + ".json"), {
        "format": "lionengine.sheet", "version": 1, "comment": comment, "image": "images/" + image,
        "cellWidth": width, "cellHeight": height, **others})


def hexadecimal(color):
    """A color as the definition files write it."""
    return "#%02X%02X%02X" % tuple(color[:3])


def sheets():
    """The definition file of each sheet: its cells, its pivot, its animations, its color templates."""
    write_sheet("bits", "The bits of the particles in cells of 16 by 16 pixels, in shades of grey that their colors "
                        "tint: 0 to 3 a puff that dissolves, 4 to 6 clods, 7 a drop, 8 a splinter, 9 a seed, 10 to 12 "
                        "a leaf that turns, 13 a small disc, 14 a dash.", "bits.png", BIT, BIT)
    write_sheet("lights", "The lights of a blast, white, in cells of 64 by 64 pixels: 0 its flash, 1 its ring.",
                "lights.png", 64, 64)
    write_sheet("carts", "The cart of a crew and its gunner, facing right, in cells of 40 by 32 pixels, the pivot "
                         "between the wheels on the ground: 0 to 3 the wheels turning a quarter of a spoke, 4 thrown "
                         "back by the shot, 5 hurt, 6 the wreck, 7 cheering. The barrel turns about (20, 13.6) of the "
                         "cell. The templates give the colors of each crew.", "carts.png", 40, 32, pivotX=20, pivotY=32,
                animations={"roll": {"frames": [0, 1, 2, 3], "frameDuration": 0.1, "loop": "loop"}},
                templates={crew: {hexadecimal(key): hexadecimal(tone) for key, tone in zip(CREW, tones)}
                           for crew, tones in CREWS.items()})
    write_sheet("barrel", "The barrel of a cart, pointing right, its breech about the pivot.", "barrel.png", 24, 8,
                pivotX=4, pivotY=4)
    write_sheet("crops", "The crops in cells of 24 by 24 pixels, in the order of the catalog, each at its size in "
                         "flight: apple, grapes, chestnut, carrot, pumpkin, clod, bean, then one berry of the grapes.",
                "crops.png", ICON, ICON)
    write_sheet("hud", "The display in cells of 24 by 24 pixels: 0 the place of a crop (22 by 22), 1 the one of the "
                       "crop chosen, 2 the case of the clock, 3 and 4 the pennants of the two crews, 5 a heart, 6 a "
                       "wheel for the fuel, 7 a crop never used up, 8 the arrow of the wind, 9 and 10 the touch arrows "
                       "to the left and to the right, 11 pause, 12 and 13 a large and a small dot of the aim, 14 the "
                       "mark over the cart that plays, 15 the sight.", "hud.png", 24, 24)
    write_sheet("gauges", "The gauges in cells of 96 by 12 pixels, a frame then its fill, which has the place of its "
                          "frame for a part of it to be drawn: 0 and 1 the wind (96 by 10, filled from its middle), 2 "
                          "and 3 the power (64 by 10), 4 and 5 the fuel (64 by 10).", "gauges.png", 96, 12)
    write_sheet("banner", "The ribbon of the banners in cells of 16 by 16 pixels: the left end, the middle that "
                          "repeats, the right end; the first row in gold, then a row in the color of each crew.",
                "banner.png", 16, 16)
    write_sheet("water", "The crest of the water in cells of 64 by 12 pixels that repeat sideways: four frames for "
                         "the fields, four for the isles, four for the bluffs.", "water.png", 64, 12,
                animations={land: {"frames": [index * 4 + frame for frame in range(4)], "frameDuration": 0.16,
                                   "loop": "loop"} for index, land in enumerate(WATERS)})
    write_sheet("font", "The font: 16 columns by 6 rows of 8 by 10 pixels, the characters of GameText.CHARACTERS in "
                        "order.", "font.png", 8, 10)
    provenance(SHEETS, "The definitions of the sheets of the Windfall Ridge showcase game: the carts with the colors "
                       "of the two crews, their barrel, the crops, the display, the gauges, the banner, the water and "
                       "the font. Run the script again to regenerate everything.")


def carts():
    """The sheet of the carts, 8 cells of 40 by 32."""
    cells = [cart_cell(22.5 * step) for step in range(4)]
    cells += [cart_cell(0.0, "back"), cart_cell(0.0, "hurt"), wreck(), cart_cell(0.0, "cheer")]
    image = blank(8 * 40, 32)
    for index, cell in enumerate(cells):
        image.paste(cell, (index * 40, 0))
    return image


def images():
    """Every image of the game, but the icon, which generate-icons.py makes from these."""
    pictures = {"mill": mill(), "sails": sails(), "water": water(), "carts": carts(), "barrel": barrel(),
                "crops": crops_image(), "crate": crate(), "parachute": parachute(), "glow": glow(),
                "bits": bits(), "lights": lights(),
                "white": Image.new("RGBA", (1, 1), (255, 255, 255, 255)), "hud": hud(), "gauges": gauges(),
                "panel": panel(), "map": map_frame(), "banner": banner(), "font": font()}
    for land, sky, far, near in (("fields", sky_fields, far_fields, near_fields),
                                 ("isles", sky_isles, far_isles, near_isles),
                                 ("bluffs", sky_bluffs, far_bluffs, near_bluffs)):
        pictures.update({"sky-" + land: sky(), "clouds-" + land: clouds(land), "far-" + land: far(),
                         "near-" + land: near()})
    for name, picture in pictures.items():
        picture.save(os.path.join(IMAGES, name + ".png"))
    provenance(IMAGES, "The images of the Windfall Ridge showcase game: for each landscape its sky, its clouds and "
                       "its far and near lines, which repeat sideways; the windmill and its sails, the crest of the "
                       "water; the cart with its scarecrow, its barrel, the crops, the supply crate and its "
                       "parachute; a round light, the bits of the particles, a white pixel; the display, its gauges, its frames and its banner; "
                       "the font sheet, whose 5 by 7 glyphs come from the Neon Rally script. No picture holds letters "
                       "or words but the font. Run the script again to regenerate everything.")


def fonts():
    """The proportional font of the showcase games: the font of the example ProportionalFontExample, written by the
    font script of the examples."""
    script = load(os.path.basename(FONT_SCRIPT), os.path.dirname(FONT_SCRIPT))
    script.build()
    script.check()
    places = script.pack()
    script.page(places).save(os.path.join(FONTS, "proportional.png"), "PNG", optimize=False)
    write_text(os.path.join(FONTS, "proportional.fnt"), script.font(places))
    provenance(FONTS, "The proportional pixel font of the Windfall Ridge showcase game (ADR-0195 decision 8), the font "
                      "of the other games: the font of the example ProportionalFontExample (the 95 printable ASCII "
                      "characters and the 26 accented capitals and inverted marks of the showcase), its page image and "
                      "its BMFont text file. Run the script again to regenerate everything.",
               "lionengine-examples/src/assets/generate-font-assets.py, run by "
               "lionengine-showcase/src/assets/generate-ridge-assets.py")


def main():
    """Writes every file, then the sounds."""
    for folder in (TILES, ITEMS, IMAGES, SHEETS, FONTS, PARTICLES):
        os.makedirs(folder, exist_ok=True)
    tiles()
    crops()
    images()
    sheets()
    particles()
    fonts()
    load(AUDIO_SCRIPT).main()
    return 0


if __name__ == "__main__":
    sys.exit(main())
