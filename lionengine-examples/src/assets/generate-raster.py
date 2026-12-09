#!/usr/bin/env python3
"""Writes the images and the palettes of the raster effects example (RasterEffectsExample, ADR-0245, ADR-0249): a
tileset, a hero, a heads-up display and the two palette images that replace their colors line by line, with their
provenance record.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-raster.py

Deterministic: the same files on every run (every value comes from the constants below and from whole-number
arithmetic, no clock and no random source). Needs Pillow (13.0.0 used). The files are packaged with the classes of
lionengine-examples.

A palette image is read by RasterPaletteLoader: its width is the number of source colors, its first row the source
colors as they appear in the art, each next row one replacement row. The rows of the tiles are 12 bands of a sky
gradient, then 4 bands of water that darken with the depth; the hero has one row, his colors under water.
"""
import json
import os

from PIL import Image, ImageDraw

OUTPUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "main", "resources", "com", "b3dgs",
                      "lionengine", "examples", "raster")
CLEAR = (0, 0, 0, 0)
TILE = 16

# Source colors of the tileset, in the order of the columns of its palette image.
SKY = (104, 136, 216)
ROCK_LIGHT = (176, 160, 144)
ROCK = (136, 120, 112)
ROCK_DARK = (88, 76, 80)
GRASS = (96, 176, 72)
GRASS_DARK = (56, 120, 56)
SAND = (224, 200, 136)
SAND_DARK = (184, 152, 96)
TILE_COLORS = (SKY, ROCK_LIGHT, ROCK, ROCK_DARK, GRASS, GRASS_DARK, SAND, SAND_DARK)

# Source colors of the hero, in the order of the columns of his palette image.
OUTLINE = (40, 32, 48)
HAIR = (120, 72, 40)
SKIN = (240, 192, 152)
SHIRT = (208, 56, 56)
TROUSERS = (64, 80, 168)
BOOTS = (96, 64, 48)
HERO_COLORS = (OUTLINE, HAIR, SKIN, SHIRT, TROUSERS, BOOTS)

# Colors of the heads-up display: it has no raster, so the source colors it shares with the art keep their look.
PANEL = (24, 24, 40)
PANEL_EDGE = (200, 200, 216)
GAUGE_EMPTY = (64, 64, 88)

SKY_BANDS = 12
SKY_TOP = (24, 32, 112)
SKY_MIDDLE = (96, 152, 232)
SKY_HORIZON = (248, 184, 136)
WATER_BANDS = 4
WATER_SURFACE = (40, 120, 184)
WATER_DEEP = (8, 40, 104)


def mix(first, second, part, whole):
    """Returns the color at part / whole of the way from a color to another, each component rounded half up."""
    return tuple((a * (whole - part) * 2 + b * part * 2 + whole) // (whole * 2) for a, b in zip(first, second))


def opaque(color):
    """Returns a color with full alpha."""
    return color + (255,)


def tiles():
    """The tileset, 64 by 16: sky, rock, grass over rock and sand, 16 by 16 each."""
    image = Image.new("RGBA", (TILE * 4, TILE), opaque(SKY))
    draw = ImageDraw.Draw(image)
    # Rock: blocks of two rows of bricks, lit from the top left.
    for origin in (TILE, TILE * 2):
        draw.rectangle((origin, 0, origin + 15, 15), fill=opaque(ROCK))
        for top, shift in ((0, 0), (8, 4)):
            for left in (0, 8):
                x = origin + (left + shift) % TILE
                draw.line((origin, top + 7, origin + 15, top + 7), fill=opaque(ROCK_DARK))
                draw.line((x, top, x, top + 6), fill=opaque(ROCK_DARK))
                draw.point(((origin + (left + shift + 1) % TILE), top), fill=opaque(ROCK_LIGHT))
                draw.point(((origin + (left + shift + 2) % TILE), top), fill=opaque(ROCK_LIGHT))
                draw.point(((origin + (left + shift + 1) % TILE), top + 1), fill=opaque(ROCK_LIGHT))
    # Grass: five rows over the rock, with blades hanging down.
    origin = TILE * 2
    draw.rectangle((origin, 0, origin + 15, 3), fill=opaque(GRASS))
    draw.line((origin, 4, origin + 15, 4), fill=opaque(GRASS_DARK))
    for x in range(0, TILE, 4):
        draw.point((origin + x + 1, 5), fill=opaque(GRASS_DARK))
        draw.point((origin + x + 3, 1), fill=opaque(GRASS_DARK))
    # Sand: flat, with grains on a fixed pattern.
    origin = TILE * 3
    draw.rectangle((origin, 0, origin + 15, 15), fill=opaque(SAND))
    for index in range(24):
        draw.point((origin + index * 7 % TILE, index * 11 % TILE), fill=opaque(SAND_DARK))
    return image


def hero():
    """The hero, 16 by 24, facing right, standing on his last row."""
    rows = (
        "................",
        ".....oooooo.....",
        "....ohhhhhho....",
        "...ohhhhhhhho...",
        "...ohhsssssso...",
        "...ohsssossso...",
        "...ohsssossso...",
        "....osssssso....",
        ".....osssso.....",
        "....oorrrroo....",
        "...orrrrrrrro...",
        "..orrrrrrrrrro..",
        "..orsorrrrosro..",
        "..ossorrrrosso..",
        "...oootttooo....",
        "....otttttto....",
        "....otttttto....",
        "....ottoetto....",
        "....otto.otto...",
        "....otto.otto...",
        "....otto.otto...",
        "...oobbo.obboo..",
        "...obbbo.obbbo..",
        "...ooooo.ooooo..",
    )
    colors = {"o": OUTLINE, "h": HAIR, "s": SKIN, "r": SHIRT, "t": TROUSERS, "b": BOOTS, "e": TROUSERS}
    image = Image.new("RGBA", (16, 24), CLEAR)
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            if letter != ".":
                image.putpixel((x, y), opaque(colors[letter]))
    return image


def hud():
    """The heads-up display, 320 by 16: a panel with three hearts and a gauge, in colors the art uses too."""
    image = Image.new("RGBA", (320, 16), opaque(PANEL))
    draw = ImageDraw.Draw(image)
    draw.line((0, 0, 319, 0), fill=opaque(PANEL_EDGE))
    heart = ("0110110", "1111111", "1111111", "0111110", "0011100", "0001000")
    for index in range(3):
        for y, row in enumerate(heart):
            for x, bit in enumerate(row):
                if bit == "1":
                    image.putpixel((8 + index * 10 + x, 5 + y), opaque(SHIRT))
    # Gauge: two thirds full, in the sky color of the tiles, which no raster changes here.
    draw.rectangle((216, 5, 311, 10), fill=opaque(GAUGE_EMPTY), outline=opaque(PANEL_EDGE))
    draw.rectangle((217, 6, 280, 9), fill=opaque(SKY))
    return image


def tiles_palette():
    """The palette of the tiles: its source colors, 12 sky bands from the top down, 4 water bands from the surface."""
    rows = [TILE_COLORS]
    half = SKY_BANDS // 2
    for band in range(SKY_BANDS):
        if band < half:
            sky = mix(SKY_TOP, SKY_MIDDLE, band, half)
        else:
            sky = mix(SKY_MIDDLE, SKY_HORIZON, band - half, SKY_BANDS - 1 - half)
        # The land warms up with the sky near the horizon: a sixteenth of the sky color per band of the lower half.
        warm = max(0, band - half)
        rows.append((sky,) + tuple(mix(color, sky, warm, 16) for color in TILE_COLORS[1:]))
    for band in range(WATER_BANDS):
        water = mix(WATER_SURFACE, WATER_DEEP, band, WATER_BANDS - 1)
        rows.append((water,) + tuple(mix(color, water, 5 + band, 10) for color in TILE_COLORS[1:]))
    return palette(rows)


def hero_palette():
    """The palette of the hero: his source colors, then his colors under water."""
    return palette([HERO_COLORS, tuple(mix(color, WATER_SURFACE, 1, 2) for color in HERO_COLORS)])


def palette(rows):
    """A palette image: one pixel per color, one row per list of colors."""
    image = Image.new("RGBA", (len(rows[0]), len(rows)), CLEAR)
    for y, row in enumerate(rows):
        for x, color in enumerate(row):
            image.putpixel((x, y), opaque(color))
    return image


def main():
    """Writes the files."""
    os.makedirs(OUTPUT, exist_ok=True)
    images = {
        "tiles.png": tiles(),
        "tiles-palette.png": tiles_palette(),
        "hero.png": hero(),
        "hero-palette.png": hero_palette(),
        "hud.png": hud(),
    }
    for name, image in images.items():
        image.save(os.path.join(OUTPUT, name), optimize=False, compress_level=9)
    provenance = {
        "format": "lionengine.provenance",
        "version": 1,
        "source": "generated",
        "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with Pillow 13.0.0: lionengine-examples/src/assets/generate-raster.py, deterministic",
        "model": "none: drawn by the script, no AI model, no third-party material",
        "date": "2026-12-08",
        "comment": "Images of the raster effects example RasterEffectsExample (ADR-0245, ADR-0249), as PNG: a 64 by "
                   "16 tileset of four 16 by 16 tiles (sky, rock, grass, sand) in 8 colors, a 16 by 24 hero in 6 "
                   "colors, a 320 by 16 heads-up display, and two palette images read by RasterPaletteLoader, 8 by "
                   "17 for the tiles (their source colors, 12 bands of a sky gradient, 4 bands of water) and 6 by 2 "
                   "for the hero (his source colors, his colors under water).",
    }
    with open(os.path.join(OUTPUT, "provenance.json"), "w", encoding="utf-8", newline="\n") as file:
        json.dump(provenance, file, indent=2)
        file.write("\n")


if __name__ == "__main__":
    main()
