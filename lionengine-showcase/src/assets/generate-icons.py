#!/usr/bin/env python3
"""Generates the icon of each game of the showcase, deterministically, from the sprites of the game.

Usage (from the repository root, Python 3 with Pillow):
    python3 -I lionengine-showcase/src/assets/generate-icons.py

Run it after the asset script of a game, whose sprites it reads. Writes, for each game:
- lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/<game>/images/icon.png, 64 by 64 pixels: the
  icon of the desktop window, set by the game through the WindowAppearance capability;
- android/showcase/src/main/res/mipmap-xxxhdpi/showcase_<game>.png, 192 by 192 pixels: the launcher icon of the game's
  activity on Android.

Each icon is a rounded tile in the colors of the game, lit from the top left like the sprites (a light veil on its
upper part, a border lighter toward the light), with its hero drawn on it over a soft shadow, scaled by whole factors
so that its pixels stay sharp: the fox of Fox Hop, the moth of Star Moth, the puffer fish of Pearl Puff, the soldier
of Grim Hollow in its leather armor with its sword and shield, the paddles and ball of Neon Rally, a goblin raider
of Bog and Bone in the crimson of side 1 before the azure banner of a crypt, the roadster of Copper Coast from
behind, on the road toward the copper sun of the dusk (its asset script draws the car small for it, 144 by 96 being
too large for the tile), the plumed helm of Crimson Fell before two crossed swords, over the colors of its two armies,
and a cart of Windfall Ridge with its scarecrow on a hill, an apple in flight and a windmill behind. Nothing
third-party: the sprites come from the asset scripts of the same folder, so the icons share the license of the
repository.
"""
import importlib.util
import json
import os
import sys

from PIL import Image, ImageChops, ImageDraw

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
SHOWCASE = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase")
ANDROID = os.path.join(HERE, "..", "..", "..", "android", "showcase", "src", "main", "res", "mipmap-xxxhdpi")

# The icon is designed on a grid of 64 units; a unit is one pixel on the desktop, three on Android.
GRID = 64
DESKTOP = 64
LAUNCHER = 192
RADIUS = 12
BORDER = 2
SUPERSAMPLE = 4


def gradient(size, top, bottom):
    """Returns a vertical gradient of the given size."""
    image = Image.new("RGBA", (size, size))
    draw = ImageDraw.Draw(image)
    for y in range(size):
        t = y / max(1, size - 1)
        color = tuple(round(a + (b - a) * t) for a, b in zip(top, bottom)) + (255,)
        draw.line([(0, y), (size - 1, y)], fill=color)
    return image


def mask(size):
    """Returns the anti-aliased mask of the rounded tile."""
    big = size * SUPERSAMPLE
    image = Image.new("L", (big, big), 0)
    radius = RADIUS * big // GRID
    ImageDraw.Draw(image).rounded_rectangle([0, 0, big - 1, big - 1], radius=radius, fill=255)
    return image.resize((size, size), Image.LANCZOS)


def ring(size, color):
    """Returns the border of the tile, anti-aliased: lighter toward the top left, where the light comes from, and
    darker toward the bottom right."""
    big = size * SUPERSAMPLE
    box = [0, 0, big - 1, big - 1]
    radius = RADIUS * big // GRID
    width = BORDER * big // GRID

    def outline(shade):
        layer = Image.new("RGBA", (big, big), (0, 0, 0, 0))
        ImageDraw.Draw(layer).rounded_rectangle(box, radius=radius, outline=shade + (255,), width=width)
        return layer

    result = outline(tuple(round(value * 0.62) for value in color))
    lit = outline(tuple(min(255, value + 70) for value in color))
    # The lit border fades from the top-left corner to nothing at the bottom-right one.
    fade = Image.new("L", (2, 2))
    fade.putdata([255, 128, 128, 0])
    lit.putalpha(ImageChops.multiply(lit.getchannel("A"), fade.resize((big, big), Image.BILINEAR)))
    result.alpha_composite(lit)
    return result.resize((size, size), Image.LANCZOS)


def sprite(game, name, box, folder="images"):
    """Returns a cell of a sprite sheet of a game."""
    return Image.open(os.path.join(SHOWCASE, game, folder, name)).convert("RGBA").crop(box)


def paste(tile, cell, scale, x, y):
    """Draws a sprite cell on the tile, scaled by a whole factor, its top left at (x, y) in grid units."""
    unit = tile.width // GRID
    factor = scale * unit
    big = cell.resize((cell.width * factor, cell.height * factor), Image.NEAREST)
    layer = Image.new("RGBA", tile.size, (0, 0, 0, 0))
    layer.paste(big, (x * unit, y * unit))
    tile.alpha_composite(layer)


def dots(tile, points, color, side):
    """Draws square dots (stars, bubbles) at grid positions."""
    unit = tile.width // GRID
    draw = ImageDraw.Draw(tile)
    for x, y in points:
        draw.rectangle([x * unit, y * unit, (x + side) * unit - 1, (y + side) * unit - 1], fill=color)


def veil(tile, shapes):
    """Lays translucent shapes over the tile, one after the other so that they add up: ("ellipse" or "polygon",
    grid coordinates, color with its alpha). Used for the glow of a light, its rays and the shadows on the ground."""
    unit = tile.width // GRID
    for kind, points, color in shapes:
        layer = Image.new("RGBA", tile.size, (0, 0, 0, 0))
        draw = ImageDraw.Draw(layer)
        if kind == "ellipse":
            left, top, right, bottom = points
            draw.ellipse([left * unit, top * unit, right * unit - 1, bottom * unit - 1], fill=color)
        else:
            draw.polygon([(x * unit, y * unit) for x, y in points], fill=color)
        tile.alpha_composite(layer)


def glow(tile, x, y, radii, color):
    """A light on the tile: rings of the same color around a grid position, each with its alpha."""
    veil(tile, [("ellipse", (x - radius, y - radius, x + radius, y + radius), color + (alpha,))
                for radius, alpha in radii])


def meadow(size):
    """Fox Hop: the fox on a spring sky over the grass, the sun behind it on the left, its shadow on the ground."""
    tile = gradient(size, (112, 190, 240), (204, 236, 250))
    glow(tile, 11, 11, ((26, 26), (18, 40), (11, 70)), (255, 246, 196))
    glow(tile, 11, 11, ((6, 255),), (255, 250, 214))
    veil(tile, [("polygon", [(0, 46), (14, 38), (26, 44), (40, 34), (54, 42), (64, 38), (64, 56), (0, 56)],
                 (150, 196, 208, 255)),
                ("polygon", [(0, 46), (14, 38), (18, 40), (8, 48), (0, 50)], (176, 214, 220, 255)),
                ("polygon", [(26, 44), (40, 34), (44, 37), (34, 46)], (176, 214, 220, 255)),
                ("ellipse", (-10, 46, 30, 66), (112, 186, 104, 255)),
                ("ellipse", (24, 48, 74, 70), (104, 178, 96, 255))])
    unit = size // GRID
    draw = ImageDraw.Draw(tile)
    draw.rectangle([0, 54 * unit, size, size], fill=(86, 162, 68, 255))
    draw.rectangle([0, 54 * unit, size, 55 * unit - 1], fill=(160, 220, 108, 255))
    draw.rectangle([0, 55 * unit, size, 56 * unit - 1], fill=(124, 194, 88, 255))
    dots(tile, [(6, 58), (20, 60), (46, 59), (56, 57), (34, 61)], (60, 130, 52, 255), 1)
    dots(tile, [(12, 57), (50, 61)], (250, 236, 150, 255), 1)
    veil(tile, [("ellipse", (14, 53, 58, 60), (30, 70, 40, 70)), ("ellipse", (20, 54, 54, 59), (30, 70, 40, 90))])
    paste(tile, sprite("meadow", "fox.png", (0, 0, 32, 32)), 2, 0, -3)
    return tile, (52, 120, 40)


def nebula(size):
    """Star Moth: the moth in a nebula of purple and teal gas, lit from the top left, with stars."""
    tile = gradient(size, (38, 16, 66), (10, 8, 30))
    glow(tile, 14, 14, ((30, 24), (20, 34), (11, 44)), (190, 90, 220))
    glow(tile, 50, 46, ((22, 22), (13, 34)), (40, 150, 190))
    glow(tile, 46, 12, ((12, 26),), (240, 130, 120))
    dots(tile, [(6, 8), (50, 6), (12, 50), (56, 44), (30, 4), (40, 56), (4, 30), (58, 26), (22, 58)],
         (236, 228, 255, 255), 1)
    dots(tile, [(46, 18), (20, 54)], (150, 220, 255, 255), 2)
    dots(tile, [(45, 19), (48, 19), (47, 17), (47, 20), (19, 55), (22, 55), (21, 53), (21, 56)],
         (110, 160, 220, 255), 1)
    paste(tile, sprite("nebula", "moth.png", (10, 2, 45, 31)), 2, -7, 3)
    return tile, (160, 96, 230)


def reef(size):
    """Pearl Puff: the puffed-up fish in the sea, in the rays that come down from the surface, with bubbles."""
    tile = gradient(size, (52, 168, 206), (10, 46, 96))
    veil(tile, [("polygon", [(0, 0), (16, 0), (44, 64), (22, 64)], (170, 236, 250, 26)),
                ("polygon", [(22, 0), (30, 0), (64, 56), (64, 64), (56, 64)], (170, 236, 250, 20)),
                ("polygon", [(0, 12), (0, 26), (16, 64), (8, 64)], (170, 236, 250, 22)),
                ("ellipse", (-20, -24, 44, 14), (214, 250, 255, 60))])
    veil(tile, [("ellipse", (-6, 54, 40, 72), (196, 170, 110, 255)), ("ellipse", (30, 56, 76, 74), (170, 146, 98, 255)),
                ("ellipse", (12, 52, 54, 60), (8, 30, 60, 70))])
    dots(tile, [(8, 10), (52, 46), (54, 12), (6, 44)], (196, 240, 255, 255), 2)
    dots(tile, [(8, 10), (52, 46), (54, 12), (6, 44)], (255, 255, 255, 255), 1)
    dots(tile, [(14, 6), (48, 52), (58, 20), (4, 36), (57, 40)], (196, 240, 255, 255), 1)
    paste(tile, sprite("reef", "puffs.png", (0, 16, 16, 32)), 3, 8, 8)
    return tile, (250, 210, 80)


def hollow(size):
    """Grim Hollow: the soldier with sword and shield, in the dark of the hollow, under a pale light from the top
    left, its shadow on the ground."""
    tile = gradient(size, (64, 52, 66), (20, 14, 22))
    glow(tile, 10, 8, ((30, 18), (20, 26), (12, 36)), (150, 150, 190))
    glow(tile, 10, 8, ((5, 255),), (214, 208, 192))
    dots(tile, [(8, 6), (12, 9)], (184, 178, 164, 255), 2)
    dots(tile, [(40, 6), (54, 14), (30, 12), (58, 30), (48, 4)], (150, 150, 176, 255), 1)
    veil(tile, [("ellipse", (-14, 50, 40, 78), (40, 50, 40, 255)), ("ellipse", (26, 52, 80, 80), (32, 40, 34, 255)),
                ("ellipse", (-14, 50, 40, 56), (58, 72, 52, 255)),
                ("ellipse", (14, 55, 54, 63), (8, 6, 10, 110)), ("ellipse", (20, 56, 50, 62), (8, 6, 10, 130))])
    cell = sprite("hollow", "soldier.png", (10, 6, 38, 38))
    for worn in ("leather_armor", "wooden_shield", "iron_sword"):
        cell.alpha_composite(sprite("hollow", "worn_" + worn + ".png", (10, 6, 38, 38)))
    paste(tile, cell, 2, 4, 2)
    return tile, (150, 40, 44)


def recolor(cell, key):
    """Maps every light level of the key color of a sheet of Bog and Bone to the same level of a team color, as the
    templates of its sheet definitions do."""
    with open(os.path.join(SHOWCASE, "bog", "sheets", "goblin_raider.json"), encoding="utf-8") as source:
        mapping = json.load(source)["templates"][key]
    pixels = cell.load()
    for y in range(cell.height):
        for x in range(cell.width):
            red, green, blue, alpha = pixels[x, y]
            hexa = "#%02X%02X%02X" % (red, green, blue)
            if alpha and hexa in mapping:
                value = mapping[hexa]
                pixels[x, y] = (int(value[1:3], 16), int(value[3:5], 16), int(value[5:7], 16), alpha)
    return cell


def bog(size):
    """Bog and Bone: a goblin raider in the crimson of side 1, its cleaver raised, on the marsh at dusk under a pale
    moon, the azure banner of a crypt behind it and black water at its feet."""
    tile = gradient(size, (44, 30, 60), (150, 86, 66))
    glow(tile, 48, 12, ((12, 30), (8, 60)), (230, 214, 190))
    glow(tile, 48, 12, ((4, 255),), (236, 226, 204))
    veil(tile, [("polygon", [(0, 44), (10, 40), (22, 43), (34, 39), (46, 42), (64, 38), (64, 64), (0, 64)],
                 (30, 26, 36, 255)),
                ("polygon", [(40, 22), (50, 16), (60, 22), (60, 44), (40, 44)], (36, 36, 46, 255)),
                ("polygon", [(46, 26), (54, 26), (54, 34), (50, 37), (46, 34)], (48, 112, 200, 255)),
                ("ellipse", (-6, 50, 70, 70), (20, 28, 32, 255)),
                ("ellipse", (12, 52, 48, 60), (8, 6, 10, 120))])
    cell = recolor(sprite("bog", "goblin_raider.png", (0, 48, 24, 72)), "side1")
    paste(tile, cell, 2, 2, 12)
    return tile, (176, 36, 36)


def rally(size):
    """Neon Rally: two neon paddles and the ball on the dark court, each with its glow and a white heart."""
    big = size * SUPERSAMPLE
    unit = big / GRID
    image = gradient(big, (8, 6, 26), (44, 14, 62))
    draw = ImageDraw.Draw(image)
    for line in range(8, GRID, 8):
        draw.line([(line * unit, 0), (line * unit, big)], fill=(58, 26, 92, 255), width=max(1, round(unit / 2)))
        draw.line([(0, line * unit), (big, line * unit)], fill=(58, 26, 92, 255), width=max(1, round(unit / 2)))
    for y in range(4, GRID, 8):
        draw.rectangle([31 * unit, y * unit, 33 * unit, (y + 4) * unit], fill=(140, 130, 190, 255))
    layer = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    for glow_width, alpha in ((5, 36), (3, 70), (1.5, 140), (0, 255)):
        draw.rounded_rectangle([(8 - glow_width) * unit, (14 - glow_width) * unit, (14 + glow_width) * unit,
                                (40 + glow_width) * unit], radius=3 * unit, fill=(0, 230, 255, alpha))
        draw.rounded_rectangle([(50 - glow_width) * unit, (26 - glow_width) * unit, (56 + glow_width) * unit,
                                (52 + glow_width) * unit], radius=3 * unit, fill=(255, 40, 200, alpha))
        draw.ellipse([(36 - glow_width) * unit, (20 - glow_width) * unit, (44 + glow_width) * unit,
                      (28 + glow_width) * unit], fill=(255, 240, 120, alpha))
    draw.rounded_rectangle([9.5 * unit, 16 * unit, 11.5 * unit, 38 * unit], radius=unit, fill=(214, 252, 255, 255))
    draw.rounded_rectangle([51.5 * unit, 28 * unit, 53.5 * unit, 50 * unit], radius=unit, fill=(255, 210, 244, 255))
    draw.ellipse([37.5 * unit, 21.5 * unit, 41 * unit, 25 * unit], fill=(255, 255, 236, 255))
    for step in range(1, 5):
        draw.ellipse([(36 - step * 3.4) * unit, (21 + step * 1.3) * unit, (39 - step * 3.4) * unit,
                      (24 + step * 1.3) * unit], fill=(255, 240, 120, 90 - step * 18))
    image.alpha_composite(layer)
    return image.resize((size, size), Image.LANCZOS), (255, 40, 200)


def script(name):
    """Loads an asset script of this folder as a module, for a sprite it draws at the size of the tile."""
    spec = importlib.util.spec_from_file_location(name[:-3].replace("-", "_"), os.path.join(HERE, name))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def coast(size):
    """Copper Coast: the copper roadster from behind, on the road that runs between two mesas toward the sun of the
    dusk, half sunk and cut by two gaps of sky; the kerbs and the dashes of the road lead to it."""
    tile = gradient(size, (56, 24, 110), (255, 132, 70))
    glow(tile, 32, 25, ((30, 26), (23, 40), (18, 60)), (255, 196, 110))
    veil(tile, [("ellipse", (19, 12, 45, 38), (255, 190, 80, 255)), ("ellipse", (20, 12, 42, 34), (255, 226, 124, 255)),
                ("polygon", [(19.2, 24.5), (44.8, 24.5), (44.8, 25.5), (19.2, 25.5)], (226, 112, 92, 255)),
                ("polygon", [(19.8, 27.5), (44.2, 27.5), (44.2, 29), (19.8, 29)], (236, 122, 84, 255)),
                ("polygon", [(0, 32), (0, 22), (10, 22), (14, 32)], (104, 40, 70, 255)),
                ("polygon", [(0, 22), (10, 22), (10, 23), (0, 23)], (196, 88, 84, 255)),
                ("polygon", [(46, 32), (49, 24), (59, 24), (64, 29), (64, 32)], (104, 40, 70, 255)),
                ("polygon", [(49, 24), (59, 24), (59, 25), (49, 25)], (196, 88, 84, 255)),
                ("polygon", [(0, 31), (64, 31), (64, 64), (0, 64)], (212, 112, 62, 255)),
                ("polygon", [(0, 36), (64, 36), (64, 42), (0, 42)], (194, 96, 54, 255)),
                ("polygon", [(0, 52), (64, 52), (64, 64), (0, 64)], (194, 96, 54, 255)),
                ("polygon", [(29, 31), (35, 31), (76, 64), (-12, 64)], (240, 222, 178, 255)),
                ("polygon", [(27.7, 33), (36.3, 33), (39, 35), (25, 35)], (180, 48, 44, 255)),
                ("polygon", [(21, 38), (43, 38), (48.5, 42), (15.5, 42)], (180, 48, 44, 255)),
                ("polygon", [(8, 47), (56, 47), (66, 54), (-2, 54)], (180, 48, 44, 255)),
                ("polygon", [(30, 31), (34, 31), (70, 64), (-6, 64)], (98, 82, 86, 255)),
                ("polygon", [(25.3, 36), (38.7, 36), (45, 42), (19, 42)], (84, 70, 74, 255)),
                ("polygon", [(8, 52), (56, 52), (70, 64), (-6, 64)], (84, 70, 74, 255))])
    cream = (246, 232, 198, 255)
    for side in (-1, 1):
        veil(tile, [("polygon", [(32 + side * 0.9, 33), (32 + side * 1.5, 33), (32 + side * 2.6, 36),
                                 (32 + side * 1.8, 36)], cream),
                    ("polygon", [(32 + side * 3.2, 39), (32 + side * 4.2, 39), (32 + side * 7.2, 45),
                                 (32 + side * 5.8, 45)], cream)])
    paste(tile, script("generate-coast-assets.py").roadster(0, False, 0.36), 1, 6, 27)
    return tile, (204, 112, 58)


def turned(tile, cell, angle, x, y):
    """Draws a sprite cell on the tile turned by an angle in degrees, counter-clockwise, its center at (x, y) in grid
    units, smoothed: a turned pixel has no whole place."""
    unit = tile.width // GRID
    factor = unit * SUPERSAMPLE
    side = GRID * factor
    big = cell.resize((cell.width * factor, cell.height * factor), Image.NEAREST)
    layer = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    layer.paste(big, (x * factor - big.width // 2, y * factor - big.height // 2))
    layer = layer.rotate(angle, Image.BICUBIC, center=(x * factor, y * factor))
    tile.alpha_composite(layer.resize(tile.size, Image.LANCZOS))


def fell(size):
    """Crimson Fell: the plumed helm of a soldier in plate before two crossed swords, on a tile parted between the
    crimson of the first army and the azure of the second one, a warm light behind the helm."""
    tile = gradient(size, (196, 44, 56), (104, 16, 34))
    unit = size // GRID
    azure = gradient(size, (52, 116, 206), (18, 46, 108))
    parting = Image.new("L", (size, size), 0)
    ImageDraw.Draw(parting).polygon([(40 * unit, 0), (size, 0), (size, size), (24 * unit, size)], fill=255)
    tile.paste(azure, (0, 0), parting)
    veil(tile, [("polygon", [(39.4, 0), (40.6, 0), (24.6, 64), (23.4, 64)], (244, 185, 66, 255))])
    glow(tile, 32, 32, ((28, 22), (22, 30), (16, 44)), (255, 226, 160))
    sword = sprite("fell", "weapons.png", (8, 28, 32, 102), "figures")
    turned(tile, sword, 42, 32, 33)
    turned(tile, sword.transpose(Image.FLIP_LEFT_RIGHT), -42, 32, 33)
    helm = sprite("fell", "heads.png", (112, 0, 168, 48), "figures")
    helm = helm.crop(helm.getbbox())
    shade = Image.new("RGBA", helm.size, (0, 0, 0, 0))
    shade.paste((16, 8, 20, 110), (0, 0), helm.getchannel("A"))
    left, top = (GRID - helm.width) // 2 - 2, (GRID - helm.height) // 2 - 1
    paste(tile, shade, 1, left + 2, top + 2)
    paste(tile, helm, 1, left, top)
    return tile, (186, 142, 62)


def ridge(size):
    """Windfall Ridge: a cart and its scarecrow on the grass of a hill at midday, its barrel raised, the apple it just
    threw at the end of a trail of air, and a small windmill on the next hill."""
    tile = gradient(size, (64, 140, 226), (196, 230, 250))
    glow(tile, 10, 11, ((17, 40), (12, 70), (7, 255)), (255, 250, 214))
    dark, cream, shade, felt = (46, 26, 40, 255), (252, 242, 218, 255), (206, 188, 170, 255), (130, 82, 60, 255)
    veil(tile, [("ellipse", (-24, 38, 40, 90), (134, 190, 190, 255)), ("ellipse", (26, 39, 90, 95), (116, 180, 140, 255)),
                ("polygon", [(48, 25), (56, 25), (59, 44), (45, 44)], dark),
                ("polygon", [(49, 26), (55, 26), (57.6, 44), (46.4, 44)], cream),
                ("polygon", [(53, 26), (55, 26), (57.6, 44), (54, 44)], shade),
                ("polygon", [(46, 26), (52, 17), (58, 26)], dark), ("polygon", [(48, 25), (52, 19), (56, 25)], felt)])
    for side in ((1, 0), (0, 1), (-1, 0), (0, -1)):
        # A sail: its edge, then its canvas, on the side of its beam that turns.
        for near, far, first, wide, color in ((0, 12, 0.0, 4.4, dark), (3, 11, 1.0, 3.4, cream)):
            along = side[0] * 0.94 - side[1] * 0.34, side[1] * 0.94 + side[0] * 0.34
            normal = -along[1], along[0]
            veil(tile, [("polygon", [(52 + along[0] * reach + normal[0] * out, 25 + along[1] * reach + normal[1] * out)
                                     for reach, out in ((near, first), (far, first), (far, wide),
                                                        (near, wide if near else 1.0))], color)])
    veil(tile, [("ellipse", (50, 23, 54, 27), dark), ("ellipse", (51, 24, 53, 26), (252, 218, 116, 255)),
                ("ellipse", (-18, 47, 82, 104), (24, 78, 52, 255)), ("ellipse", (-18, 48, 82, 105), (170, 230, 88, 255)),
                ("ellipse", (-18, 50, 82, 107), (92, 184, 62, 255)), ("ellipse", (-18, 54, 82, 111), (150, 98, 60, 255))])
    paste(tile, sprite("ridge", "carts.png", (0, 0, 40, 32)), 1, 3, 20)
    wide = Image.new("RGBA", (40, 40), (0, 0, 0, 0))
    wide.paste(sprite("ridge", "barrel.png", (0, 0, 24, 8)), (16, 16))
    turned(tile, wide, 52, 23, 34)
    for x, y, radius, alpha in ((37, 14, 1.6, 230), (34.5, 17, 1.1, 180)):
        glow(tile, x, y, ((radius, alpha),), (255, 255, 255))
    paste(tile, sprite("ridge", "crops.png", (5, 4, 19, 20)), 1, 37, 1)
    return tile, (196, 60, 44)


GAMES = {
    "meadow": meadow,
    "nebula": nebula,
    "reef": reef,
    "hollow": hollow,
    "rally": rally,
    "bog": bog,
    "coast": coast,
    "fell": fell,
    "ridge": ridge,
}


def icon(draw, size):
    """Returns the icon of a game at a size: its picture on the rounded tile, with a border in its color."""
    picture, border = draw(size)
    picture.alpha_composite(ring(size, border))
    result = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    result.paste(picture, (0, 0), mask(size))
    return result


def main():
    """Writes every icon."""
    os.makedirs(ANDROID, exist_ok=True)
    for game, draw in GAMES.items():
        icon(draw, DESKTOP).save(os.path.join(SHOWCASE, game, "images", "icon.png"), optimize=True)
        icon(draw, LAUNCHER).save(os.path.join(ANDROID, "showcase_" + game + ".png"), optimize=True)


if __name__ == "__main__":
    main()
