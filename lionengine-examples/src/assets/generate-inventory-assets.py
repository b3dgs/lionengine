#!/usr/bin/env python3
"""Writes the images of the example InventoryDesktop (ADR-0179): the panels, the cell, the item icons and a text font.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-inventory-assets.py

Deterministic: the same files on every run. Needs Pillow (13.0.0 used). Everything is drawn by this script: plain
shapes for the panels and the icons, and a 5 by 7 pixel font typed below. The files are packaged with the classes of
lionengine-examples, under the folder inventory/desktop, which the example serves before the other files of the
examples, so that the keys of the catalog and of the layouts (inventory/short_sword.png, ...) find them.
"""
import os

from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "main", "resources", "com", "b3dgs",
                    "lionengine", "examples", "inventory", "desktop")
IMAGES = os.path.join(ROOT, "inventory")
FONTS = os.path.join(ROOT, "fonts")

CLEAR = (0, 0, 0, 0)
BLACK = (0, 0, 0, 255)
WHITE = (255, 255, 255, 255)
PANEL = (96, 68, 44, 255)
PANEL_LIGHT = (140, 104, 70, 255)
PANEL_DARK = (58, 40, 26, 255)
INSET = (36, 26, 18, 255)
INSET_EDGE = (74, 54, 36, 255)
BUTTON = (122, 90, 58, 255)
STEEL = (200, 208, 216, 255)
STEEL_DARK = (120, 128, 140, 255)
GOLD = (220, 180, 60, 255)
WOOD = (150, 96, 48, 255)
WOOD_DARK = (104, 64, 30, 255)
LEATHER = (138, 84, 44, 255)
LEATHER_DARK = (92, 54, 28, 255)
RED = (210, 40, 48, 255)
GLASS = (210, 230, 240, 255)
PAPER = (232, 216, 170, 255)
PAPER_DARK = (180, 160, 110, 255)

CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789:.,'!?-"
GLYPHS = {
    "A": [".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "B": ["####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."],
    "C": [".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."],
    "D": ["####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."],
    "E": ["#####", "#....", "#....", "####.", "#....", "#....", "#####"],
    "F": ["#####", "#....", "#....", "####.", "#....", "#....", "#...."],
    "G": [".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".####"],
    "H": ["#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "I": [".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###."],
    "J": ["..###", "...#.", "...#.", "...#.", "...#.", "#..#.", ".##.."],
    "K": ["#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"],
    "L": ["#....", "#....", "#....", "#....", "#....", "#....", "#####"],
    "M": ["#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"],
    "N": ["#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"],
    "O": [".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "P": ["####.", "#...#", "#...#", "####.", "#....", "#....", "#...."],
    "Q": [".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#"],
    "R": ["####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"],
    "S": [".####", "#....", "#....", ".###.", "....#", "....#", "####."],
    "T": ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."],
    "U": ["#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "V": ["#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."],
    "W": ["#...#", "#...#", "#...#", "#.#.#", "#.#.#", "#.#.#", ".#.#."],
    "X": ["#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#"],
    "Y": ["#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#.."],
    "Z": ["#####", "....#", "...#.", "..#..", ".#...", "#....", "#####"],
    "0": [".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###."],
    "1": ["..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."],
    "2": [".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"],
    "3": ["#####", "...#.", "..#..", "...#.", "....#", "#...#", ".###."],
    "4": ["...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."],
    "5": ["#####", "#....", "####.", "....#", "....#", "#...#", ".###."],
    "6": ["..##.", ".#...", "#....", "####.", "#...#", "#...#", ".###."],
    "7": ["#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."],
    "8": [".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."],
    "9": [".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##.."],
    ":": [".....", "..#..", "..#..", ".....", "..#..", "..#..", "....."],
    ".": [".....", ".....", ".....", ".....", ".....", "..#..", "..#.."],
    ",": [".....", ".....", ".....", ".....", "..#..", "..#..", ".#..."],
    "'": ["..#..", "..#..", ".#...", ".....", ".....", ".....", "....."],
    "!": ["..#..", "..#..", "..#..", "..#..", "..#..", ".....", "..#.."],
    "?": [".###.", "#...#", "....#", "...#.", "..#..", ".....", "..#.."],
    "-": [".....", ".....", ".....", ".###.", ".....", ".....", "....."],
}
GLYPH = 8


def font():
    """One row of 8 by 8 cells, a white glyph with a black shadow one pixel right and down."""
    image = Image.new("RGBA", (GLYPH * len(CHARACTERS), GLYPH), CLEAR)
    pixels = image.load()
    for index, character in enumerate(CHARACTERS):
        rows = GLYPHS[character]
        for layer, color in ((1, BLACK), (0, WHITE)):
            for y, row in enumerate(rows):
                for x, cell in enumerate(row):
                    if cell == "#":
                        pixels[index * GLYPH + x + layer, y + layer] = color
    return image


def text(draw, image, left, top, value):
    """Writes a text with the font, as the engine draws it: 6 pixels per character."""
    glyphs = font()
    for i, character in enumerate(value):
        if character != " ":
            cell = CHARACTERS.index(character)
            glyph = glyphs.crop((cell * GLYPH, 0, cell * GLYPH + GLYPH, GLYPH))
            image.alpha_composite(glyph, (left + i * 6, top))


def bevel(draw, box, fill, light, dark):
    """A rectangle with a light top-left edge and a dark bottom-right edge."""
    left, top, right, bottom = box
    draw.rectangle(box, fill=fill)
    draw.line((left, top, right, top), fill=light)
    draw.line((left, top, left, bottom), fill=light)
    draw.line((left, bottom, right, bottom), fill=dark)
    draw.line((right, top, right, bottom), fill=dark)


def inset(draw, x, y, width, height):
    """A dark area sunk into the panel."""
    bevel(draw, (x, y, x + width - 1, y + height - 1), INSET, PANEL_DARK, INSET_EDGE)


def panel(width, height):
    """A plain panel with a raised border."""
    image = Image.new("RGBA", (width, height), CLEAR)
    draw = ImageDraw.Draw(image)
    bevel(draw, (0, 0, width - 1, height - 1), PANEL, PANEL_LIGHT, PANEL_DARK)
    bevel(draw, (1, 1, width - 2, height - 2), PANEL, PANEL_LIGHT, PANEL_DARK)
    return image, draw


def button(draw, image, x, y, width, height, label):
    """A raised button with a centered label."""
    bevel(draw, (x, y, x + width - 1, y + height - 1), BUTTON, PANEL_LIGHT, PANEL_DARK)
    text(draw, image, x + (width - len(label) * 6 + 1) // 2, y + (height - 7) // 2, label)


def backpack_panel():
    """176 by 152: three slots, the 10 by 4 grid, the buttons sort and close (backpack_panel.json)."""
    image, draw = panel(176, 152)
    for x in (8, 72, 136):
        inset(draw, x, 8, 32, 48)
    inset(draw, 7, 63, 162, 66)
    button(draw, image, 8, 132, 32, 16, "SORT")
    button(draw, image, 136, 132, 32, 16, "CLOSE")
    text(draw, image, 58, 136, "BACKPACK")
    return image


def pouch_panel():
    """72 by 40: the 4 by 2 grid at (4, 4) (pouch_panel.json)."""
    image, draw = panel(72, 40)
    inset(draw, 3, 3, 66, 34)
    return image


def hud_panel():
    """24 by 24: one button, a bag drawn on it (hud_panel.json)."""
    image = Image.new("RGBA", (24, 24), CLEAR)
    draw = ImageDraw.Draw(image)
    bevel(draw, (0, 0, 23, 23), BUTTON, PANEL_LIGHT, PANEL_DARK)
    draw.rounded_rectangle((5, 8, 18, 20), radius=3, fill=LEATHER, outline=LEATHER_DARK)
    draw.rectangle((9, 4, 14, 8), outline=LEATHER_DARK)
    draw.rectangle((6, 11, 17, 13), fill=LEATHER_DARK)
    draw.point((11, 12), fill=GOLD)
    draw.point((12, 12), fill=GOLD)
    return image


def cell():
    """16 by 16: one cell of a grid."""
    image = Image.new("RGBA", (16, 16), CLEAR)
    draw = ImageDraw.Draw(image)
    bevel(draw, (0, 0, 15, 15), INSET, PANEL_DARK, INSET_EDGE)
    return image


def short_sword():
    """16 by 48: a blade, a guard, a grip and a pommel."""
    image = Image.new("RGBA", (16, 48), CLEAR)
    draw = ImageDraw.Draw(image)
    draw.polygon([(7, 2), (9, 2), (9, 32), (6, 32), (6, 4)], fill=STEEL)
    draw.line((8, 4, 8, 31), fill=STEEL_DARK)
    draw.rectangle((2, 33, 13, 35), fill=GOLD)
    draw.rectangle((6, 36, 9, 42), fill=LEATHER_DARK)
    draw.ellipse((5, 42, 10, 46), fill=GOLD)
    return image


def round_shield():
    """32 by 32: a wooden disc with an iron rim and boss."""
    image = Image.new("RGBA", (32, 32), CLEAR)
    draw = ImageDraw.Draw(image)
    draw.ellipse((1, 1, 30, 30), fill=STEEL_DARK)
    draw.ellipse((3, 3, 28, 28), fill=WOOD)
    for x in (10, 16, 22):
        draw.line((x, 5, x, 26), fill=WOOD_DARK)
    draw.ellipse((12, 12, 19, 19), fill=STEEL)
    return image


def leather_armor():
    """32 by 48: a leather vest."""
    image = Image.new("RGBA", (32, 48), CLEAR)
    draw = ImageDraw.Draw(image)
    draw.polygon([(6, 4), (12, 4), (16, 10), (20, 4), (26, 4), (30, 12), (26, 16), (26, 44), (6, 44), (6, 16),
                  (2, 12)], fill=LEATHER, outline=LEATHER_DARK)
    draw.line((16, 10, 16, 43), fill=LEATHER_DARK)
    for y in (18, 26, 34):
        draw.line((8, y, 24, y), fill=LEATHER_DARK)
    draw.rectangle((7, 38, 25, 40), fill=WOOD_DARK)
    draw.point((16, 39), fill=GOLD)
    return image


def health_potion():
    """16 by 16: a red flask."""
    image = Image.new("RGBA", (16, 16), CLEAR)
    draw = ImageDraw.Draw(image)
    draw.rectangle((6, 1, 9, 2), fill=WOOD)
    draw.rectangle((6, 3, 9, 5), fill=GLASS)
    draw.ellipse((2, 4, 13, 15), fill=GLASS)
    draw.ellipse((3, 7, 12, 14), fill=RED)
    draw.point((5, 9), fill=WHITE)
    return image


def arrow():
    """16 by 16: an arrow across the cell."""
    image = Image.new("RGBA", (16, 16), CLEAR)
    draw = ImageDraw.Draw(image)
    draw.line((3, 12, 12, 3), fill=WOOD)
    draw.polygon([(14, 1), (9, 3), (12, 6)], fill=STEEL)
    draw.line((1, 12, 4, 12), fill=RED)
    draw.line((3, 14, 3, 11), fill=RED)
    draw.line((2, 13, 5, 13), fill=WHITE)
    return image


def scroll():
    """16 by 32: a parchment rolled at both ends."""
    image = Image.new("RGBA", (16, 32), CLEAR)
    draw = ImageDraw.Draw(image)
    draw.rectangle((3, 4, 12, 27), fill=PAPER)
    draw.rounded_rectangle((2, 1, 13, 5), radius=2, fill=PAPER_DARK)
    draw.rounded_rectangle((2, 26, 13, 30), radius=2, fill=PAPER_DARK)
    for y in (9, 13, 17, 21):
        draw.line((5, y, 10, y), fill=PAPER_DARK)
    return image


def belt_pouch():
    """32 by 32: a pouch with its flap and its strap."""
    image = Image.new("RGBA", (32, 32), CLEAR)
    draw = ImageDraw.Draw(image)
    draw.rectangle((10, 2, 21, 6), outline=LEATHER_DARK)
    draw.rounded_rectangle((4, 7, 27, 29), radius=5, fill=LEATHER, outline=LEATHER_DARK)
    draw.polygon([(4, 9), (27, 9), (23, 17), (8, 17)], fill=LEATHER_DARK)
    draw.rectangle((14, 15, 17, 18), fill=GOLD)
    return image


if __name__ == "__main__":
    os.makedirs(IMAGES, exist_ok=True)
    os.makedirs(FONTS, exist_ok=True)
    outputs = {
        os.path.join(FONTS, "text.png"): font(),
        os.path.join(IMAGES, "backpack_panel.png"): backpack_panel(),
        os.path.join(IMAGES, "pouch_panel.png"): pouch_panel(),
        os.path.join(IMAGES, "hud_panel.png"): hud_panel(),
        os.path.join(IMAGES, "cell.png"): cell(),
        os.path.join(IMAGES, "short_sword.png"): short_sword(),
        os.path.join(IMAGES, "round_shield.png"): round_shield(),
        os.path.join(IMAGES, "leather_armor.png"): leather_armor(),
        os.path.join(IMAGES, "health_potion.png"): health_potion(),
        os.path.join(IMAGES, "arrow.png"): arrow(),
        os.path.join(IMAGES, "scroll.png"): scroll(),
        os.path.join(IMAGES, "belt_pouch.png"): belt_pouch(),
    }
    for path, image in outputs.items():
        image.save(path, "PNG", optimize=False)
