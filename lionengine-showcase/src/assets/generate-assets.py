#!/usr/bin/env python3
"""Generates the assets of the Neon Rally showcase game (images and sounds), deterministically.

Usage (from the repository root, Python 3 with Pillow):
    python3 -I lionengine-showcase/src/assets/generate-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/rally/: images/*.png and
sounds/*.wav. Everything is drawn or synthesized here, without third-party material and without AI model, so the
assets share the license of the repository. Images are white or gray where the game tints them (paddles, font),
colored where they keep their own colors (background, court, ball).
"""
import math
import os
import random
import struct
import sys
import wave

from PIL import Image, ImageDraw, ImageFilter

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


def glow(size, draw_core, blur, strength):
    """Draws a white core on a transparent image and adds a soft glow around it."""
    core = Image.new("RGBA", size, (0, 0, 0, 0))
    draw_core(ImageDraw.Draw(core))
    halo = core.filter(ImageFilter.GaussianBlur(blur))
    alpha = halo.getchannel("A").point(lambda a: min(255, int(a * strength)))
    halo.putalpha(alpha)
    return Image.alpha_composite(halo, core)


def font():
    """Font sheet: 16 columns by 4 rows of 8 by 8 cells, characters 32 to 95; white glyphs with a dark shadow."""
    sheet = Image.new("RGBA", (16 * 8, 4 * 8), (0, 0, 0, 0))
    pixels = sheet.load()
    for index in range(64):
        rows = FONT[chr(32 + index)].split(" ")
        left, top = (index % 16) * 8 + 1, (index // 16) * 8
        for y, row in enumerate(rows):
            for x, cell in enumerate(row):
                if cell == "#":
                    pixels[left + x + 1, top + y + 1] = (10, 4, 30, 200)
        for y, row in enumerate(rows):
            for x, cell in enumerate(row):
                if cell == "#":
                    pixels[left + x, top + y] = (255, 255, 255, 255)
    return sheet


def background():
    """Synthwave night: a purple gradient, stars, a glowing horizon and a perspective grid."""
    rng = random.Random(2026)
    image = Image.new("RGBA", (WIDTH, HEIGHT))
    draw = ImageDraw.Draw(image)
    horizon = 210
    for y in range(HEIGHT):
        t = y / horizon if y < horizon else 1.0 - (y - horizon) / (HEIGHT - horizon) * 0.6
        r, g, b = int(8 + 52 * t), int(6 + 10 * t), int(24 + 50 * t)
        draw.line([(0, y), (WIDTH, y)], fill=(r, g, b, 255))
    for _ in range(140):
        x, y = rng.randrange(WIDTH), rng.randrange(horizon - 20)
        level = rng.randrange(90, 230)
        image.putpixel((x, y), (level, level, min(255, level + 25), 255))
    grid = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0))
    lines = ImageDraw.Draw(grid)
    for i in range(-24, 25):
        lines.line([(WIDTH / 2 + i * 6, horizon), (WIDTH / 2 + i * 70, HEIGHT)], fill=(255, 60, 170, 110))
    depth = 1.0
    while horizon + depth < HEIGHT:
        lines.line([(0, horizon + depth), (WIDTH, horizon + depth)], fill=(255, 60, 170, 120))
        depth *= 1.45
    lines.line([(0, horizon), (WIDTH, horizon)], fill=(255, 120, 200, 200), width=2)
    image = Image.alpha_composite(image, grid.filter(ImageFilter.GaussianBlur(1.2)))
    return Image.alpha_composite(image, grid)


def court():
    """Court of the horizontal view: a dark translucent floor, a glowing border, the dashed center line."""
    def lines(draw):
        draw.rectangle([3, 3, COURT_LENGTH - 4, COURT_WIDTH - 4], outline=(200, 190, 255, 255), width=2)
        for y in range(10, COURT_WIDTH - 10, 16):
            draw.rectangle([COURT_LENGTH // 2 - 1, y, COURT_LENGTH // 2, y + 7], fill=(200, 190, 255, 255))
        draw.ellipse([COURT_LENGTH // 2 - 28, COURT_WIDTH // 2 - 28, COURT_LENGTH // 2 + 28, COURT_WIDTH // 2 + 28],
                     outline=(200, 190, 255, 160), width=1)
    floor = Image.new("RGBA", (COURT_LENGTH, COURT_WIDTH), (6, 4, 20, 190))
    return Image.alpha_composite(floor, glow((COURT_LENGTH, COURT_WIDTH), lines, 3, 1.6))


def paddle():
    """Paddle of the horizontal view: a white rounded bar with a glow, tinted by the game."""
    return glow((18, 56), lambda d: d.rounded_rectangle([6, 6, 11, 49], radius=2, fill=(255, 255, 255, 255)), 2.5, 1.8)


def ball():
    """Ball: a warm white core with a yellow glow."""
    def core(draw):
        draw.ellipse([4, 4, 11, 11], fill=(255, 240, 150, 255))
        draw.ellipse([5, 5, 10, 10], fill=(255, 255, 235, 255))
    return glow((16, 16), core, 2.0, 2.0)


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


def main():
    os.makedirs(IMAGES, exist_ok=True)
    os.makedirs(SOUNDS, exist_ok=True)
    font().save(os.path.join(IMAGES, "font.png"))
    background().convert("RGB").save(os.path.join(IMAGES, "background.png"))
    court().save(os.path.join(IMAGES, "court.png"))
    paddle().save(os.path.join(IMAGES, "paddle.png"))
    ball().save(os.path.join(IMAGES, "ball.png"))
    write_wav("hit.wav", tone(880, 1320, 0.07, True, 5.0))
    write_wav("wall.wav", tone(520, 480, 0.05, True, 6.0))
    write_wav("goal.wav", tone(660, 160, 0.45, False, 2.5) )
    write_wav("menu.wav", tone(1200, 1200, 0.03, False, 4.0))
    return 0


if __name__ == "__main__":
    sys.exit(main())
