#!/usr/bin/env python3
"""Generates the icon of each game of the showcase, deterministically, from the sprites of the game.

Usage (from the repository root, Python 3 with Pillow):
    python3 -I lionengine-showcase/src/assets/generate-icons.py

Run it after the asset script of a game, whose sprites it reads. Writes, for each game:
- lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/<game>/images/icon.png, 64 by 64 pixels: the
  icon of the desktop window, set by the game through the WindowAppearance capability;
- android/showcase/src/main/res/mipmap-xxxhdpi/showcase_<game>.png, 192 by 192 pixels: the launcher icon of the game's
  activity on Android.

Each icon is a rounded tile in the colors of the game with its hero drawn on it, scaled by whole factors so that its
pixels stay sharp: the fox of Fox Hop, the moth of Star Moth, the puffer fish of Pearl Puff, the soldier of Grim
Hollow, and the paddles and ball of Neon Rally. Nothing third-party: the sprites come from the asset scripts of the same
folder, so the icons share the license of the repository.
"""
import os
import sys

from PIL import Image, ImageDraw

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
    """Returns the border of the tile, anti-aliased."""
    big = size * SUPERSAMPLE
    image = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    radius = RADIUS * big // GRID
    width = BORDER * big // GRID
    ImageDraw.Draw(image).rounded_rectangle([0, 0, big - 1, big - 1], radius=radius, outline=color + (255,),
                                            width=width)
    return image.resize((size, size), Image.LANCZOS)


def sprite(game, name, box):
    """Returns a cell of a sprite sheet of a game."""
    return Image.open(os.path.join(SHOWCASE, game, "images", name)).convert("RGBA").crop(box)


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


def meadow(size):
    """Fox Hop: the fox on a spring sky over the grass."""
    tile = gradient(size, (120, 196, 240), (196, 232, 250))
    unit = size // GRID
    ImageDraw.Draw(tile).rectangle([0, 54 * unit, size, size], fill=(92, 170, 72, 255))
    ImageDraw.Draw(tile).rectangle([0, 54 * unit, size, 56 * unit - 1], fill=(132, 200, 92, 255))
    paste(tile, sprite("meadow", "fox.png", (0, 0, 32, 32)), 2, 0, -3)
    return tile, (52, 120, 40)


def nebula(size):
    """Star Moth: the moth in a purple nebula with stars."""
    tile = gradient(size, (34, 14, 58), (12, 8, 30))
    dots(tile, [(6, 8), (50, 6), (12, 50), (56, 44), (30, 4), (40, 56), (4, 30)], (236, 228, 255, 255), 1)
    dots(tile, [(46, 18), (20, 54)], (150, 220, 255, 255), 2)
    paste(tile, sprite("nebula", "moth.png", (10, 2, 45, 31)), 2, -7, 3)
    return tile, (160, 96, 230)


def reef(size):
    """Pearl Puff: the puffed-up fish in the sea, with bubbles."""
    tile = gradient(size, (40, 150, 196), (12, 52, 100))
    dots(tile, [(8, 10), (52, 50), (54, 12), (10, 52)], (196, 240, 255, 255), 2)
    dots(tile, [(14, 6), (48, 56), (58, 20)], (196, 240, 255, 255), 1)
    paste(tile, sprite("reef", "puffs.png", (0, 16, 16, 32)), 3, 8, 8)
    return tile, (250, 210, 80)


def hollow(size):
    """Grim Hollow: the soldier with sword and shield, in the dark of the hollow."""
    tile = gradient(size, (70, 54, 58), (22, 16, 22))
    paste(tile, sprite("hollow", "soldier.png", (10, 6, 38, 38)), 2, 4, 2)
    return tile, (150, 40, 44)


def rally(size):
    """Neon Rally: two neon paddles and the ball on the dark court."""
    big = size * SUPERSAMPLE
    unit = big / GRID
    image = Image.new("RGBA", (big, big), (10, 6, 26, 255))
    draw = ImageDraw.Draw(image)
    for line in range(8, GRID, 8):
        draw.line([(line * unit, 0), (line * unit, big)], fill=(40, 22, 70, 255), width=max(1, round(unit / 2)))
        draw.line([(0, line * unit), (big, line * unit)], fill=(40, 22, 70, 255), width=max(1, round(unit / 2)))
    for y in range(4, GRID, 8):
        draw.rectangle([31 * unit, y * unit, 33 * unit, (y + 4) * unit], fill=(120, 110, 160, 255))
    for glow, alpha in ((3, 70), (1.5, 140), (0, 255)):
        draw.rounded_rectangle([(8 - glow) * unit, (14 - glow) * unit, (14 + glow) * unit, (40 + glow) * unit],
                               radius=3 * unit, fill=(0, 230, 255, alpha))
        draw.rounded_rectangle([(50 - glow) * unit, (26 - glow) * unit, (56 + glow) * unit, (52 + glow) * unit],
                               radius=3 * unit, fill=(255, 40, 200, alpha))
        draw.ellipse([(36 - glow) * unit, (20 - glow) * unit, (44 + glow) * unit, (28 + glow) * unit],
                     fill=(255, 240, 120, alpha))
    return image.resize((size, size), Image.LANCZOS), (255, 40, 200)


GAMES = {
    "meadow": meadow,
    "nebula": nebula,
    "reef": reef,
    "hollow": hollow,
    "rally": rally,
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
