#!/usr/bin/env python3
"""Generates the images of the technical demos of the showcase, deterministically.

Usage (from the repository root, Python 3 with Pillow):
    python3 -I lionengine-showcase/src/assets/generate-demos-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/demos/images the background of the menu,
the simple sprites, tiles and backgrounds of each demo, named after it, the icon of the window and the record of the
folder (provenance.json); and, in android/showcase/src/main/res/mipmap-xxxhdpi, showcase_demos.png, 192 by 192: the
same icon for the activity on Android.

Everything is drawn from the constants below and a fixed pseudo-random sequence (a linear congruential generator, no
clock, no random module): two runs give the same files. No generative image model, no third-party material.
"""
import json
import math
import os
import sys

from PIL import Image, ImageDraw
import PIL

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "demos", "images")
ANDROID = os.path.join(HERE, "..", "..", "..", "android", "showcase", "src", "main", "res", "mipmap-xxxhdpi")

WIDTH = 640
HEIGHT = 360
CLEAR = (0, 0, 0, 0)

# The side of the frame of a widget, in pixels
FRAME = 16


class Sequence:
    """A fixed pseudo-random sequence."""

    def __init__(self, seed):
        self.state = seed

    def next(self):
        """Returns the next value in [0, 1)."""
        self.state = (self.state * 1103515245 + 12345) % 2147483648
        return self.state / 2147483648.0

    def between(self, low, high):
        """Returns the next value in [low, high)."""
        return low + (high - low) * self.next()


def rgb(text, alpha=255):
    """Returns the color written as RRGGBB."""
    return (int(text[0:2], 16), int(text[2:4], 16), int(text[4:6], 16), alpha)


def mix(a, b, t):
    """Returns the color between two colors."""
    t = min(1.0, max(0.0, t))
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def canvas(width, height, color=CLEAR):
    """Returns an image."""
    return Image.new("RGBA", (width, height), color)


def save(image, name):
    """Writes an image of the demos."""
    image.save(os.path.join(OUT, name + ".png"), optimize=True)


def gradient(width, height, stops):
    """Returns a vertical gradient through (place in [0, 1], color) stops."""
    image = canvas(width, height)
    draw = ImageDraw.Draw(image)
    for y in range(height):
        place = y / max(1, height - 1)
        color = stops[-1][1]
        for (first, low), (second, high) in zip(stops, stops[1:]):
            if first <= place <= second:
                color = mix(low, high, (place - first) / max(1e-9, second - first))
                break
        draw.line((0, y, width, y), fill=color)
    return image


def ridge(width, height, seed, waves, base, amplitude):
    """Returns the top line of a relief that repeats side by side, one height per column."""
    sequence = Sequence(seed)
    phases = [(count, sequence.between(0.0, math.tau), sequence.between(0.5, 1.0) / (rank + 1.0))
              for rank, count in enumerate(waves)]
    total = sum(weight for _, _, weight in phases)
    return [round(base - amplitude * sum(weight * math.sin(math.tau * count * x / width + phase)
                                         for count, phase, weight in phases) / total) for x in range(width)]


def relief(width, height, tops, top_color, low_color, edge=None):
    """Returns a relief filled down from its top line, with an optional lighter edge."""
    image = canvas(width, height)
    pixels = image.load()
    for x, top in enumerate(tops):
        for y in range(max(0, top), height):
            pixels[x, y] = mix(top_color, low_color, (y - top) / (height - top + 1))
        if edge is not None:
            for y in range(max(0, top), min(height, top + 3)):
                pixels[x, y] = edge
    return image


def ball(size, color, light=(255, 255, 255, 255), shade=0.55):
    """Returns a shaded ball."""
    image = canvas(size, size)
    pixels = image.load()
    radius = size / 2.0
    dark = mix(color, (0, 0, 0, 255), shade)
    for y in range(size):
        for x in range(size):
            dx = (x + 0.5 - radius) / radius
            dy = (y + 0.5 - radius) / radius
            if dx * dx + dy * dy <= 1.0:
                dz = math.sqrt(1.0 - dx * dx - dy * dy)
                lit = max(0.0, -0.5 * dx - 0.6 * dy + 0.62 * dz)
                pixel = mix(dark, color, lit * 1.3)
                pixels[x, y] = mix(pixel, light, max(0.0, lit - 0.8) * 3.0)
    return image


def art(rows, colors, scale=1):
    """Returns a small sprite from rows of characters, one color per character, '.' being transparent."""
    image = canvas(len(rows[0]), len(rows))
    pixels = image.load()
    for y, row in enumerate(rows):
        for x, mark in enumerate(row):
            if mark != ".":
                pixels[x, y] = colors[mark]
    return image.resize((image.width * scale, image.height * scale), Image.NEAREST)


def sheet(cells, columns=None):
    """Returns the cells of one size side by side, in rows."""
    columns = columns or len(cells)
    width, height = cells[0].size
    image = canvas(width * columns, height * math.ceil(len(cells) / columns))
    for rank, cell in enumerate(cells):
        image.paste(cell, (rank % columns * width, rank // columns * height))
    return image


def wrapped(image, shape, box, fill):
    """Draws a shape three times, one width apart, so that the image repeats side by side."""
    draw = ImageDraw.Draw(image)
    for shift in (-image.width, 0, image.width):
        getattr(draw, shape)((box[0] + shift, box[1], box[2] + shift, box[3]), fill=fill)


# --- The menu and the icon ------------------------------------------------------------------------------------------

def menu():
    """The background of the menu: a dark gradient with a faint grid."""
    image = gradient(WIDTH, HEIGHT, [(0.0, rgb("161B33")), (1.0, rgb("0B0E1B"))])
    draw = ImageDraw.Draw(image)
    for x in range(0, WIDTH, 20):
        draw.line((x, 0, x, HEIGHT), fill=rgb("1A2040"))
    for y in range(0, HEIGHT, 20):
        draw.line((0, y, WIDTH, y), fill=rgb("1A2040"))
    draw.rectangle((0, 0, WIDTH, 42), fill=rgb("0B0E1B"))
    draw.rectangle((0, 42, WIDTH, 43), fill=rgb("FF9A2E"))
    save(image, "menu")


def icon():
    """The icon: six tiles, one by family of demos."""
    image = canvas(64, 64)
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle((0, 0, 63, 63), 10, fill=rgb("161B33"))
    for rank, color in enumerate(("6FC3FF", "FFC857", "FF7A9C", "8FE07A", "FF9A4A", "C79BFF")):
        x = 7 + rank % 3 * 17
        y = 15 + rank // 3 * 18
        draw.rounded_rectangle((x, y, x + 15, y + 15), 3, fill=rgb(color))
        draw.line((x + 3, y + 3, x + 11, y + 3), fill=mix(rgb(color), rgb("FFFFFF"), 0.6), width=2)
    save(image, "icon")
    image.resize((192, 192), Image.NEAREST).save(os.path.join(ANDROID, "showcase_demos.png"), optimize=True)


# --- Backgrounds ----------------------------------------------------------------------------------------------------

def parallax():
    """The layers of a landscape: a sky, clouds cut in bands, mountains, hills, trees and a meadow."""
    sky = gradient(WIDTH, HEIGHT, [(0.0, rgb("2F6FC4")), (0.55, rgb("9FD8F0")), (0.8, rgb("FFF1C9")), (1.0, rgb("FFE2A8"))])
    save(sky, "parallax-sky")
    sequence = Sequence(11)
    clouds = canvas(WIDTH, 120)
    for band, (low, high, size) in enumerate(((0, 40, 20), (40, 75, 13), (75, 105, 8))):
        for _ in range(5 + band * 3):
            x = sequence.between(0, WIDTH)
            y = sequence.between(low + size, high - size / 2)
            for puff in range(4):
                radius = size * sequence.between(0.5, 1.0)
                px = x + (puff - 1.5) * size * 1.1
                wrapped(clouds, "ellipse", (px - radius * 1.3, y - radius * 0.7, px + radius * 1.3, y + radius * 0.7),
                        mix(rgb("FFFFFF"), rgb("CFE6F6"), band * 0.4))
    save(clouds, "parallax-clouds")
    save(relief(WIDTH, 150, ridge(WIDTH, 150, 5, (2, 5, 9, 17), 70, 52), rgb("7FA7D6"), rgb("A9CBE6"), rgb("E8F2FA")),
         "parallax-mountains")
    save(relief(WIDTH, 130, ridge(WIDTH, 130, 8, (1, 3, 7), 48, 34), rgb("5FA886"), rgb("7CC39A")), "parallax-hills")
    trees = relief(WIDTH, 120, ridge(WIDTH, 120, 21, (2, 3), 74, 12), rgb("2F7D4F"), rgb("3F9A5E"))
    for rank in range(26):
        x = rank * WIDTH / 26 + sequence.between(-6, 6)
        size = sequence.between(13, 24)
        y = 66 - size * 0.4
        wrapped(trees, "rectangle", (x - 2, y, x + 2, 84), rgb("5A3A22"))
        wrapped(trees, "ellipse", (x - size * 0.75, y - size, x + size * 0.75, y + size * 0.6), rgb("256B42"))
        wrapped(trees, "ellipse", (x - size * 0.55, y - size * 0.9, x + size * 0.35, y + size * 0.1), rgb("3C8F57"))
    save(trees, "parallax-trees")
    meadow = relief(WIDTH, 110, ridge(WIDTH, 110, 3, (1, 2), 22, 7), rgb("6CC04A"), rgb("2E7A30"), rgb("B4EE74"))
    for _ in range(90):
        x = sequence.between(0, WIDTH)
        y = sequence.between(34, 106)
        color = rgb(("FFE25A", "FFFFFF", "FF8FB0", "4FA23C")[int(sequence.next() * 4)])
        wrapped(meadow, "rectangle", (x, y, x + 2, y + 2), color)
    save(meadow, "parallax-meadow")


LETTERS = {
    "L": ("X....", "X....", "X....", "X....", "X....", "X....", "XXXXX"),
    "I": ("XXX", ".X.", ".X.", ".X.", ".X.", ".X.", "XXX"),
    "O": (".XXX.", "X...X", "X...X", "X...X", "X...X", "X...X", ".XXX."),
    "N": ("X...X", "XX..X", "X.X.X", "X.X.X", "X..XX", "X...X", "X...X"),
    "E": ("XXXXX", "X....", "X....", "XXXX.", "X....", "X....", "XXXXX"),
    "G": (".XXXX", "X....", "X....", "X..XX", "X...X", "X...X", ".XXXX"),
}


def word(text, scale, color):
    """Returns a word in block letters."""
    width = sum(len(LETTERS[letter][0]) + 1 for letter in text) - 1
    image = canvas(width, 7)
    x = 0
    for letter in text:
        image.paste(art(LETTERS[letter], {"X": color}), (x, 0))
        x += len(LETTERS[letter][0]) + 1
    return image.resize((width * scale, 7 * scale), Image.NEAREST)


COPPER = ("E0404A", "F08A2C", "F4D23C", "4CC85A", "3CA0F0", "A060F0")
BAR_ROWS = 15


def copper():
    """One color drawn over the whole frame, a word, and the palettes of their lines."""
    save(canvas(WIDTH, HEIGHT, rgb("204060")), "copper-screen")
    save(word("LIONENGINE", 10, rgb("FFFFFF")), "copper-word")
    rows = [rgb("204060")]
    rows += [mix(rgb("050510"), rgb("3A2A78"), y / 44) if y < 45 else mix(rgb("3A2A78"), rgb("E07850"), (y - 45) / 44)
             for y in range(90)]
    for color in COPPER:
        for row in range(BAR_ROWS):
            lit = 1.0 - abs(row - BAR_ROWS // 2) / (BAR_ROWS // 2 + 1)
            tone = mix(rgb("000000"), rgb(color), lit * 1.5)
            rows.append(mix(tone, rgb("FFFFFF"), max(0.0, lit - 0.7) * 2.0))
    palette = canvas(1, len(rows))
    for y, color in enumerate(rows):
        palette.putpixel((0, y), color)
    save(palette, "copper-palette")
    rows = [rgb("FFFFFF")]
    for row in range(48):
        rows.append(mix(rgb("FFF6C0"), rgb("F0881C"), row / 23) if row < 24 else mix(rgb("FFFFFF"), rgb("3070E8"), (row - 24) / 23))
    palette = canvas(1, len(rows))
    for y, color in enumerate(rows):
        palette.putpixel((0, y), color)
    save(palette, "copper-word-palette")


WATER_LINE = 190


def water():
    """A bay at dusk, drawn above the line of the water only."""
    image = gradient(WIDTH, HEIGHT, [(0.0, rgb("1B1F58")), (0.3, rgb("8A3F86")), (0.52, rgb("FFB070")), (1.0, rgb("FFB070"))])
    draw = ImageDraw.Draw(image)
    draw.ellipse((420, 92, 484, 156), fill=rgb("FFF0B8"))
    far = relief(WIDTH, WATER_LINE, ridge(WIDTH, WATER_LINE, 17, (2, 5, 11), 158, 20), rgb("5B3674"), rgb("7A4A80"))
    image.alpha_composite(far)
    near = relief(260, 70, [round(66 - 46 * math.sin(math.pi * x / 259) ** 0.7) for x in range(260)], rgb("2A7048"),
                  rgb("C8A860"), rgb("58B060"))
    image.alpha_composite(near, (60, WATER_LINE - 70))
    for x, height, lean in ((150, 74, 14), (196, 92, -18), (240, 64, 20)):
        base = WATER_LINE - 44
        for step in range(height):
            px = x + lean * (step / height) ** 2
            draw.line((px - 2, base - step, px + 2, base - step), fill=mix(rgb("4A2C1C"), rgb("8A5A34"), step / height))
        for angle in range(-200, 21, 36):
            tip = (x + lean + 32 * math.cos(math.radians(angle)), base - height + 20 * math.sin(math.radians(angle)) + 9)
            draw.polygon(((x + lean, base - height - 5), tip, (x + lean, base - height + 3)), fill=rgb("1E5A38"))
    draw.rectangle((0, WATER_LINE, WIDTH, HEIGHT), fill=rgb("101840"))
    save(image, "water-bay")
    boat = canvas(72, 62)
    draw = ImageDraw.Draw(boat)
    draw.rectangle((35, 4, 37, 48), fill=rgb("5A3A22"))
    draw.polygon(((39, 4), (39, 42), (66, 42)), fill=rgb("F4ECD8"))
    draw.polygon(((33, 10), (33, 42), (12, 42)), fill=rgb("E0503C"))
    draw.polygon(((2, 46), (70, 46), (58, 61), (14, 61)), fill=rgb("7A4A2A"))
    draw.line((2, 46, 70, 46), fill=rgb("C08850"), width=3)
    save(boat, "water-boat")


def perspective():
    """A floor and a ceiling whose rows get shorter with the distance."""
    for name, first, second, line in (("floor", "C8503C", "F0D8A8", "7A2C20"), ("ceiling", "2C4C88", "5C88C8", "1A2C58")):
        rows = 130
        image = canvas(WIDTH, rows)
        pixels = image.load()
        for y in range(rows):
            depth = 900.0 / (y + 9.0)
            fade = min(1.0, (y + 6) / 60.0)
            for x in range(WIDTH):
                odd = (x // 32 + int(depth // 4)) % 2
                edge = x % 32 == 0
                color = rgb(line) if edge else rgb(first if odd else second)
                pixels[x, y] = mix(rgb("1A1430"), color, fade)
        save(image, "perspective-" + name)
    save(gradient(WIDTH, HEIGHT, [(0.0, rgb("1A1430")), (0.5, rgb("8C5AA0")), (1.0, rgb("1A1430"))]), "perspective-sky")


def daytime():
    """White layers that the hour tints."""
    white = rgb("FFFFFF")
    grey = rgb("C8C8C8")
    for name, seed, waves, base, height in (("far", 31, (2, 5, 13), 60, 46), ("near", 37, (1, 4, 6), 50, 26)):
        save(relief(WIDTH, 150, ridge(WIDTH, 150, seed, waves, base, height), white, grey), "daytime-" + name)
    town = canvas(WIDTH, 140)
    draw = ImageDraw.Draw(town)
    sequence = Sequence(44)
    draw.rectangle((0, 86, WIDTH, 140), fill=white)
    lights = canvas(WIDTH, 140)
    glow = ImageDraw.Draw(lights)
    x = 4
    while x < WIDTH - 40:
        width = int(sequence.between(26, 44))
        height = int(sequence.between(24, 62))
        tone = mix(white, grey, sequence.next())
        draw.rectangle((x, 90 - height, x + width, 90), fill=tone)
        draw.polygon(((x - 3, 90 - height), (x + width / 2, 74 - height), (x + width + 3, 90 - height)),
                     fill=mix(tone, rgb("000000"), 0.3))
        for wy in range(96 - height, 84, 12):
            for wx in range(x + 5, x + width - 6, 10):
                if sequence.next() < 0.7:
                    glow.rectangle((wx, wy, wx + 4, wy + 6), fill=rgb("FFE08A"))
        x += width + int(sequence.between(6, 34))
    save(town, "daytime-town")
    save(lights, "daytime-lights")
    save(ball(40, rgb("FFFFFF"), shade=0.1), "daytime-disc")


# --- Light and effects ----------------------------------------------------------------------------------------------

ROBOT = (
    "..........aa..........",
    "..........kk..........",
    "....kkkkkkkkkkkkkk....",
    "...kbbbbbbbbbbbbbbk...",
    "...kblllllllllllbbk...",
    "...kbkkkkkkkkkkkkbk...",
    "...kbkeekkkkkkeekbk...",
    "...kbkeekkkkkkeekbk...",
    "...kbkkkkkkkkkkkkbk...",
    "...kbbbbbbbbbbbbbbk...",
    "....kkkkkkkkkkkkkk....",
    "..kk.kddddddddddk.kk..",
    ".kddkkdllddddaadkkddk.",
    ".kddkkdddddddaadkkddk.",
    ".kddkkddddddddddkkddk.",
    ".kddkkdllllddddkkkddk.",
    "..kk.kddddddddddk.kk..",
    ".....kkkkkkkkkkkk.....",
    ".....kddk....kddk.....",
    ".....kddk....kddk.....",
    "....kkkkk....kkkkk....",
    "....kbbbk....kbbbk....",
    "....kkkkk....kkkkk....",
    "......................",
)


def room():
    """The floor, the crates and the bulb of the room of lights."""
    floor = canvas(WIDTH, HEIGHT)
    draw = ImageDraw.Draw(floor)
    sequence = Sequence(3)
    for y in range(0, HEIGHT, 40):
        for x in range(0, WIDTH, 40):
            tone = mix(rgb("9098B0"), rgb("B4BCD0"), sequence.next())
            draw.rectangle((x, y, x + 39, y + 39), fill=tone)
            draw.line((x, y, x + 39, y), fill=mix(tone, rgb("FFFFFF"), 0.25))
            draw.line((x, y + 39, x + 39, y + 39), fill=mix(tone, rgb("000000"), 0.3))
            draw.line((x + 39, y, x + 39, y + 39), fill=mix(tone, rgb("000000"), 0.3))
    save(floor, "lights-floor")
    crate = canvas(36, 36, rgb("5A3A1E"))
    draw = ImageDraw.Draw(crate)
    for y in range(3, 33, 10):
        draw.rectangle((3, y, 32, y + 8), fill=rgb("B07C44"))
        draw.line((3, y, 32, y), fill=rgb("D8A868"))
    draw.line((4, 31, 31, 4), fill=rgb("5A3A1E"), width=7)
    draw.line((4, 31, 31, 4), fill=rgb("C89054"), width=4)
    save(crate, "lights-crate")
    save(glow(20), "lights-bulb")


def glow(size):
    """Returns a white dot that fades to its border."""
    image = canvas(size, size)
    for y in range(size):
        for x in range(size):
            far = math.hypot(x + 0.5 - size / 2, y + 0.5 - size / 2) / (size / 2)
            if far < 1.0:
                image.putpixel((x, y), (255, 255, 255, round(255 * min(1.0, 1.6 * (1.0 - far)))))
    return image


def wall():
    """A wall of bricks and studs in flat colors, and its normal map computed from heights."""
    heights = [[0.0] * WIDTH for _ in range(HEIGHT)]
    colors = canvas(WIDTH, HEIGHT, rgb("6C6468"))
    pixels = colors.load()
    sequence = Sequence(77)
    for row, top in enumerate(range(0, HEIGHT, 30)):
        for left in range(-40 * (row % 2), WIDTH, 80):
            tone = mix(rgb("A87060"), rgb("BC8870"), sequence.next())
            for y in range(top + 2, min(HEIGHT, top + 28)):
                for x in range(max(0, left + 2), min(WIDTH, left + 78)):
                    edge = min(x - left - 1, left + 78 - x, y - top - 1, top + 28 - y)
                    heights[y][x] = min(5.0, edge * 1.1) + 0.5 * sequence.next() * math.sin(y * 0.9)
                    pixels[x, y] = tone
    for cy in (75, 165, 255):
        for cx in range(80, WIDTH, 120):
            for y in range(cy - 22, cy + 23):
                for x in range(cx - 22, cx + 23):
                    far = math.hypot(x - cx, y - cy)
                    if far < 22:
                        heights[y][x] = 4.0 + math.sqrt(22 * 22 - far * far) * 0.9
                        pixels[x, y] = rgb("B8B0A0")
    normals = canvas(WIDTH, HEIGHT)
    target = normals.load()
    for y in range(HEIGHT):
        for x in range(WIDTH):
            dx = heights[y][min(WIDTH - 1, x + 1)] - heights[y][max(0, x - 1)]
            dy = heights[min(HEIGHT - 1, y + 1)][x] - heights[max(0, y - 1)][x]
            nx, ny, nz = -dx / 2, dy / 2, 1.0
            length = math.sqrt(nx * nx + ny * ny + nz * nz)
            target[x, y] = tuple(round(127.5 + 127.5 * n / length) for n in (nx, ny, nz)) + (255,)
    save(colors, "relief-wall")
    save(normals, "relief-wall-normals")


def drops():
    """The dot of the particles, the streak of the rain and the flake of the snow."""
    save(glow(16), "particles-dot")
    streak = canvas(16, 16)
    ImageDraw.Draw(streak).line((0, 8, 15, 8), fill=rgb("FFFFFF", 200))
    save(sheet([streak, glow(16)]), "weather-drops")


def robot():
    """A robot of a few pixels."""
    colors = {"k": rgb("1C2030"), "b": rgb("8CA0C0"), "l": rgb("D8E4F4"), "d": rgb("5C7094"), "e": rgb("60FFE0"),
              "a": rgb("FF6050")}
    save(art(ROBOT, colors), "shaders-robot")


# --- Sprites --------------------------------------------------------------------------------------------------------

WALKER = (
    ("...hhhh...", "..hhhhhh..", "..hsssss..", "..hsesse..", "...ssss...", "..cccccc..", ".cccccccc.", ".cclccccs.",
     ".scllccc..", "..cccccc..", "..pppppp.."),
    (("..pp..pp..", "..pp..pp..", "..kk..kk.."), (".ppp..pp..", ".pp....pp.", ".kk....kk."),
     ("..pp..pp..", "..pp..pp..", "..kk..kk.."), ("..pp.ppp..", "..pppp....", "..kkkk....")),
)


def crowd():
    """Walkers of two colors, four steps each, a stone and a square."""
    body, steps = WALKER
    cells = []
    for color, light, hair in (("E0503C", "FF9070", "5A3A22"), ("3C78E0", "80B0FF", "2A2430")):
        colors = {"h": rgb(hair), "s": rgb("F4C8A0"), "e": rgb("1C2030"), "c": rgb(color), "l": rgb(light),
                  "p": rgb("3A4058"), "k": rgb("1C2030")}
        for step in steps:
            cell = art(body + step, colors)
            cells.append(cell if color == "E0503C" else cell.transpose(Image.FLIP_LEFT_RIGHT))
    save(sheet(cells, 4), "crowd-walkers")
    save(ball(52, rgb("F4B23C")), "crowd-stone")
    ground = canvas(WIDTH, HEIGHT, rgb("8C927C"))
    draw = ImageDraw.Draw(ground)
    sequence = Sequence(19)
    for row, y in enumerate(range(0, HEIGHT, 20)):
        for x in range(-20 * (row % 2), WIDTH, 40):
            tone = mix(rgb("98A088"), rgb("A8B098"), sequence.next())
            draw.rectangle((x + 1, y + 1, x + 38, y + 18), fill=tone)
    save(ground, "crowd-ground")


def limb(draw, x, top, length, wide, thin, color):
    """Draws a part of a limb that hangs under its joint, lit on its left."""
    draw.polygon(((x - wide / 2, top), (x + wide / 2, top), (x + thin / 2, top + length), (x - thin / 2, top + length)),
                 fill=color)
    draw.ellipse((x - wide / 2, top - wide / 2, x + wide / 2, top + wide / 2), fill=color)
    draw.ellipse((x - thin / 2, top + length - thin / 2, x + thin / 2, top + length + thin / 2), fill=color)
    light = mix(color, rgb("FFFFFF"), 0.3)
    draw.line((x - wide / 2 + 3, top, x - thin / 2 + 3, top + length), fill=light, width=2)


CELL = 72


def skeleton():
    """The parts of a walking figure, one in each cell, drawn at their joint: see skeletons/walker.json."""
    parts = []

    def part():
        parts.append(canvas(CELL, CELL))
        return ImageDraw.Draw(parts[-1])

    skin = rgb("F0C098")
    coat = rgb("2FA08C")
    draw = part()  # 0: the head, joint at (36, 60)
    draw.rectangle((31, 50, 41, 62), fill=mix(skin, rgb("000000"), 0.15))
    draw.ellipse((14, 10, 58, 54), fill=skin)
    draw.pieslice((12, 6, 60, 54), 150, 350, fill=rgb("5A3420"))
    draw.ellipse((42, 28, 48, 36), fill=rgb("20242E"))
    draw.line((44, 45, 53, 43), fill=rgb("A04C3C"), width=2)
    draw.polygon(((57, 33), (63, 39), (56, 41)), fill=skin)
    draw = part()  # 1: the body, joint at (36, 62)
    draw.rounded_rectangle((18, 8, 54, 66), 12, fill=coat)
    draw.rounded_rectangle((22, 11, 29, 58), 3, fill=mix(coat, rgb("FFFFFF"), 0.25))
    draw.rectangle((18, 52, 54, 58), fill=rgb("5A3420"))
    draw.rectangle((40, 51, 47, 59), fill=rgb("F4D23C"))
    draw = part()  # 2: an arm, joint at (36, 12)
    limb(draw, 36, 12, 26, 14, 11, mix(coat, rgb("FFFFFF"), 0.3))
    draw = part()  # 3: a forearm and its hand, joint at (36, 12)
    limb(draw, 36, 12, 20, 11, 9, mix(coat, rgb("FFFFFF"), 0.3))
    draw.ellipse((29, 30, 43, 44), fill=skin)
    draw = part()  # 4: a thigh, joint at (36, 12)
    limb(draw, 36, 12, 28, 18, 13, rgb("4A5890"))
    draw = part()  # 5: a shin and its boot, joint at (36, 12)
    limb(draw, 36, 12, 24, 13, 10, rgb("4A5890"))
    draw.rounded_rectangle((29, 32, 43, 48), 3, fill=rgb("5A3420"))
    draw.rounded_rectangle((29, 40, 54, 48), 4, fill=rgb("5A3420"))
    draw = part()  # 6: a hat, on the joint of the head
    draw.ellipse((6, 12, 66, 26), fill=rgb("B8402C"))
    draw.polygon(((18, 18), (54, 18), (30, 0)), fill=rgb("D8583C"))
    draw.rectangle((18, 15, 54, 19), fill=rgb("F4D23C"))
    draw = part()  # 7: a sword, joint at its handle (36, 60), blade up
    draw.polygon(((32, 50), (40, 50), (40, 8), (36, 0), (32, 8)), fill=rgb("D8E0F0"))
    draw.line((36, 4, 36, 50), fill=rgb("90A0C0"))
    draw.rectangle((24, 50, 48, 54), fill=rgb("F4D23C"))
    draw.rectangle((34, 54, 38, 66), fill=rgb("5A3420"))
    save(sheet(parts, 4), "skeleton-parts")
    far = Image.blend(sheet(parts, 4), canvas(CELL * 4, CELL * 2, rgb("101828")), 0.0)
    pixels = far.load()
    for y in range(far.height):
        for x in range(far.width):
            r, g, b, a = pixels[x, y]
            pixels[x, y] = (r * 6 // 10, g * 6 // 10, b * 7 // 10, a)
    save(far, "skeleton-parts-far")


KNIGHT = (
    ".......rrr..........",
    "......rrrrr.........",
    "......krrrk.........",
    ".....kmmmmmk........",
    "....kmnnmmmmk.......",
    "....kmnmmmmmk....w..",
    "....kkkkkkkkk....w..",
    "....kmkskkskk....w..",
    "....kmmmmmmmk...kwk.",
    ".....kmmmmmk....kwk.",
    "...kkkccccckkk..kwk.",
    "..kmmkcddccckmk.kwk.",
    "..kmnkcdcccckmmkkwk.",
    ".kbbbbkccccckkmmkwk.",
    ".kbddbkcccccckkkggg.",
    ".kbdbbkggygggk..kgk.",
    ".kbbbbkccccck...kk..",
    "..kbbkcccccck.......",
    "...kkkmmkkmmk.......",
    "....kmmmk.kmmk......",
    "....kmnmk.kmnk......",
    "....kmmmk.kmmk......",
    "....kkkkkkkkkkk.....",
)


def colors():
    """A knight drawn once in a few exact colors, the keys of the swaps."""
    keys = {"k": rgb("1C2030"), "m": rgb("9AA6BC"), "n": rgb("DCE6F6"), "r": rgb("FF0000"), "c": rgb("00A000"),
            "d": rgb("00E000"), "b": rgb("0000C0"), "s": rgb("FFE8C0"), "w": rgb("E8F0FF"), "g": rgb("8A5A2A"),
            "y": rgb("F4D23C")}
    save(art(KNIGHT, keys, 4), "colors-knight")


def meshes():
    """A flag, the map of a planet and a face: three flat images that meshes bend."""
    flag = canvas(240, 150, rgb("F4F0E4"))
    draw = ImageDraw.Draw(flag)
    draw.rectangle((0, 0, 239, 49), fill=rgb("E0503C"))
    draw.rectangle((0, 100, 239, 149), fill=rgb("2C5CB8"))
    draw.ellipse((75, 30, 165, 120), fill=rgb("F4C23C"))
    flag.alpha_composite(art(ROBOT, {"k": rgb("1C2030"), "b": rgb("8CA0C0"), "l": rgb("D8E4F4"), "d": rgb("5C7094"),
                                     "e": rgb("60FFE0"), "a": rgb("FF6050")}, 3), (87, 40))
    save(flag, "meshes-flag")
    planet = canvas(512, 256)
    pixels = planet.load()
    sequence = Sequence(5)
    waves = [(int(sequence.between(1, 7)), sequence.between(0.8, 6.0), sequence.between(0, math.tau),
              sequence.between(0, math.tau)) for _ in range(14)]
    for y in range(256):
        for x in range(512):
            height = sum(math.sin(math.tau * u * x / 512 + p) * math.sin(math.tau * v * y / 512 + q) / (1 + 0.25 * u)
                         for u, v, p, q in waves) / 3.0
            pole = abs(y - 128) / 128
            if pole + height * 0.06 > 0.86:
                color = rgb("F4FAFF")
            elif height > 0.25:
                color = mix(rgb("58A84C"), rgb("B89858"), (height - 0.25) * 1.3)
            elif height > 0.18:
                color = rgb("E8D8A0")
            else:
                color = mix(rgb("1C4C9C"), rgb("3C90D8"), (height + 1.0) / 1.2)
            pixels[x, y] = color
    save(planet, "meshes-planet")
    face = canvas(200, 200)
    draw = ImageDraw.Draw(face)
    draw.rounded_rectangle((0, 0, 199, 199), 44, fill=rgb("48B878"))
    draw.rounded_rectangle((8, 8, 191, 191), 38, fill=rgb("60D890"))
    for at in range(30, 190, 28):
        draw.line((at, 10, at, 189), fill=rgb("54CC84"), width=3)
        draw.line((10, at, 189, at), fill=rgb("54CC84"), width=3)
    for x in (62, 138):
        draw.ellipse((x - 20, 52, x + 20, 100), fill=rgb("FFFFFF"))
        draw.ellipse((x - 6, 70, x + 12, 94), fill=rgb("1C3028"))
        draw.ellipse((x - 2, 73, x + 4, 80), fill=rgb("FFFFFF"))
    draw.pieslice((60, 90, 140, 164), 10, 170, fill=rgb("1C3028"))
    draw.pieslice((76, 130, 124, 160), 10, 170, fill=rgb("F07070"))
    save(face, "meshes-face")


# --- Maps -----------------------------------------------------------------------------------------------------------

NORTH, NORTH_EAST, EAST, SOUTH_EAST, SOUTH, SOUTH_WEST, WEST, NORTH_WEST = (1 << bit for bit in range(8))
SIDES = NORTH | EAST | SOUTH | WEST
CORNERS = ((NORTH_EAST, NORTH, EAST), (SOUTH_EAST, SOUTH, EAST), (SOUTH_WEST, SOUTH, WEST), (NORTH_WEST, NORTH, WEST))


def shape(mask):
    """Returns the neighbours that change the look of a tile: a corner counts only between its two sides."""
    kept = mask & SIDES
    for corner, first, second in CORNERS:
        if mask & corner and mask & first and mask & second:
            kept |= corner
    return kept


def shore(mask, size, curve):
    """Returns the distance of each pixel of a tile to the edge of the land, negative in the sea."""
    rows = []
    for y in range(size):
        row = []
        for x in range(size):
            left, top = x + 0.5, y + 0.5
            right, bottom = size - left, size - top
            far = 99.0
            for side, distance in ((NORTH, top), (EAST, right), (SOUTH, bottom), (WEST, left)):
                if not mask & side:
                    far = min(far, distance)
            for corner, first, second in CORNERS:
                across = right if second == EAST else left
                down = top if first == NORTH else bottom
                if not mask & first and not mask & second and across < curve and down < curve:
                    far = min(far, curve - math.hypot(curve - across, curve - down))
                elif mask & first and mask & second and not mask & corner:
                    far = min(far, math.hypot(across, down))
            row.append(far)
        rows.append(row)
    return rows


TILE = 16


def tiles():
    """The 47 shapes of an island, one by set of neighbours, and the sea."""
    cells = []
    sequence = Sequence(63)
    for mask in range(256):
        if shape(mask) != mask:
            continue
        cell = canvas(TILE, TILE)
        for y, row in enumerate(shore(mask, TILE, 8.0)):
            for x, far in enumerate(row):
                if far > 0.0:
                    grass = mix(rgb("58B048"), rgb("68C054"), sequence.next())
                    color = (rgb("B08850") if far < 1.0 else rgb("F0DCA0") if far < 3.6
                             else rgb("8CD86C") if far < 4.8 else grass)
                    cell.putpixel((x, y), color)
        cells.append(cell)
    save(sheet(cells, 8), "tiles-island")
    sea = gradient(WIDTH, HEIGHT, [(0.0, rgb("2C74C4")), (1.0, rgb("2468B0"))])
    draw = ImageDraw.Draw(sea)
    for _ in range(260):
        x = int(sequence.between(0, WIDTH))
        y = int(sequence.between(0, HEIGHT))
        draw.line((x, y, x + int(sequence.between(3, 12)), y), fill=rgb("4C94DC"))
    save(sea, "tiles-sea")


DIAMOND = (40, 20)
EARTH = 8


def diamond(top, left, right, sequence):
    """Returns a block of ground: its top, and its earth under it."""
    width, height = DIAMOND
    cell = canvas(width, height + EARTH)
    for y in range(height + EARTH):
        for x in range(width):
            across = abs(x + 0.5 - width / 2) / (width / 2)
            for depth in range(EARTH, -1, -1):
                down = abs(y - depth + 0.5 - height / 2) / (height / 2)
                if across + down <= 1.02:
                    cell.putpixel((x, y), left if x < width / 2 else right)
            if across + abs(y + 0.5 - height / 2) / (height / 2) <= 1.02:
                cell.putpixel((x, y), mix(top, rgb("FFFFFF"), sequence.next() * 0.1))
    return cell


def isometric():
    """The grounds, the buildings and the mark of an isometric map."""
    sequence = Sequence(29)
    brown, dark = rgb("8A6038"), rgb("6A4628")
    save(sheet([diamond(rgb("66B850"), brown, dark, sequence), diamond(rgb("74C45C"), brown, dark, sequence),
                diamond(rgb("D8BC84"), brown, dark, sequence), diamond(rgb("A8A8B4"), rgb("80808C"), rgb("64646E"), sequence)]),
         "isometric-ground")
    tower = canvas(40, 60)
    draw = ImageDraw.Draw(tower)
    draw.polygon(((8, 24), (20, 30), (20, 56), (8, 50)), fill=rgb("C8BCA8"))
    draw.polygon(((32, 24), (20, 30), (20, 56), (32, 50)), fill=rgb("988C7C"))
    draw.polygon(((5, 24), (20, 31), (20, 2)), fill=rgb("D85840"))
    draw.polygon(((35, 24), (20, 31), (20, 2)), fill=rgb("A83C2C"))
    draw.polygon(((12, 34), (16, 36), (16, 43), (12, 41)), fill=rgb("3A3440"))
    draw.polygon(((24, 36), (28, 34), (28, 41), (24, 43)), fill=rgb("2A2630"))
    house = canvas(40, 60)
    draw = ImageDraw.Draw(house)
    draw.polygon(((5, 40), (20, 47), (20, 57), (5, 50)), fill=rgb("E8DCC0"))
    draw.polygon(((35, 40), (20, 47), (20, 57), (35, 50)), fill=rgb("B8AC94"))
    draw.polygon(((3, 40), (20, 48), (27, 33), (12, 27)), fill=rgb("4878B8"))
    draw.polygon(((37, 40), (20, 48), (27, 33)), fill=rgb("B8AC94"))
    draw.polygon(((9, 44), (14, 46), (14, 54), (9, 51)), fill=rgb("6A4628"))
    tree = canvas(40, 60)
    draw = ImageDraw.Draw(tree)
    draw.rectangle((18, 40, 22, 51), fill=rgb("6A4628"))
    for top, half, color in ((34, 12, "2A6C40"), (25, 10, "34824C"), (16, 7, "409858")):
        draw.polygon(((20 - half, top + 12), (20 + half, top + 12), (20, top - 4)), fill=rgb(color))
    save(sheet([tower, house, tree]), "isometric-things")
    mark = canvas(*DIAMOND)
    ImageDraw.Draw(mark).polygon(((20, 0), (39, 10), (20, 19), (0, 10)), outline=rgb("FFFFFF"), fill=rgb("FFFFFF", 70), width=2)
    save(mark, "isometric-mark")


HEXAGON = (36, 40, 20)


def hexagon(color, edge, inner=None):
    """Returns a hexagon with its points up."""
    width, height, side = HEXAGON
    slant = (height - side) // 2
    cell = canvas(width, height)
    for y in range(height):
        reach = min(1.0, (y + 0.5) / slant, (height - y - 0.5) / slant) * width / 2
        for x in range(width):
            far = reach - abs(x + 0.5 - width / 2)
            if far > 0.0:
                near = min(far * 0.5, y + 0.5, height - y - 0.5)
                cell.putpixel((x, y), edge if near < 1.0 else color if inner is None or near > 3.0 else inner)
    return cell


def hexagons():
    """The lands, the mark of a way, the mark of the pointer and the piece of a map of hexagons."""
    grass = hexagon(rgb("78C058"), rgb("5CA044"))
    forest = hexagon(rgb("5CA04C"), rgb("4A8A3C"))
    draw = ImageDraw.Draw(forest)
    for x, y in ((11, 22), (24, 20), (17, 30)):
        draw.rectangle((x - 1, y, x + 1, y + 4), fill=rgb("6A4628"))
        draw.polygon(((x - 7, y), (x + 7, y), (x, y - 14)), fill=rgb("24663C"))
        draw.polygon(((x - 7, y), (x, y), (x, y - 14)), fill=rgb("328050"))
    water = hexagon(rgb("4CA0E0"), rgb("F0DCA0"), rgb("88C8F0"))
    deep = hexagon(rgb("2C74C4"), rgb("3480CC"))
    rock = hexagon(rgb("A0A0A8"), rgb("808088"))
    draw = ImageDraw.Draw(rock)
    draw.polygon(((6, 29), (30, 29), (18, 8)), fill=rgb("70707C"))
    draw.polygon(((18, 29), (30, 29), (18, 8)), fill=rgb("565662"))
    draw.polygon(((14, 15), (22, 15), (18, 8)), fill=rgb("F4F8FF"))
    way = canvas(36, 40)
    ImageDraw.Draw(way).ellipse((13, 15, 22, 24), fill=rgb("FFF0A0"), outline=rgb("8A6020"))
    mark = hexagon(rgb("FFFFFF", 60), rgb("FFFFFF"))
    save(sheet([grass, forest, water, deep, rock, way, mark]), "hexagons-land")
    piece = canvas(20, 26)
    draw = ImageDraw.Draw(piece)
    draw.ellipse((2, 18, 18, 25), fill=rgb("8A2C20"))
    draw.polygon(((5, 21), (15, 21), (12, 8), (8, 8)), fill=rgb("D84C38"))
    piece.alpha_composite(ball(12, rgb("F0604C")), (4, 1))
    save(piece, "hexagons-piece")


def circuit():
    """The tiles and the cars of the circuit of the cameras."""
    sequence = Sequence(83)

    def noise(first, second):
        cell = canvas(TILE, TILE)
        for y in range(TILE):
            for x in range(TILE):
                cell.putpixel((x, y), mix(rgb(first), rgb(second), sequence.next()))
        return cell

    grass = noise("5CB04C", "66BA54")
    other = noise("54A646", "5EB24E")
    flowers = grass.copy()
    for x, y, color in ((3, 4, "FFE25A"), (10, 2, "FF8FB0"), (6, 10, "FFFFFF"), (12, 12, "FFE25A")):
        ImageDraw.Draw(flowers).rectangle((x, y, x + 1, y + 1), fill=rgb(color))
    road = noise("70747C", "787C84")
    sand = noise("E0C890", "E8D09C")
    water = noise("3C88D0", "4490D8")
    tree = grass.copy()
    tree.alpha_composite(ball(15, rgb("2F7D46"), rgb("60B070")))
    roof = canvas(TILE, TILE, rgb("B04830"))
    draw = ImageDraw.Draw(roof)
    draw.rectangle((0, 0, 15, 7), fill=rgb("D0603C"))
    draw.rectangle((0, 7, 15, 8), fill=rgb("F0B090"))
    draw.rectangle((0, 0, 15, 15), outline=rgb("7A2C1C"))
    save(sheet([grass, other, flowers, road, sand, water, tree, roof]), "circuit-tiles")
    cars = []
    for color in ("E0503C", "3C78E0", "F4C23C", "9050D0"):
        car = canvas(22, 12)
        draw = ImageDraw.Draw(car)
        for x in (3, 15):
            draw.rectangle((x, 0, x + 4, 11), fill=rgb("1C2030"))
        draw.rounded_rectangle((0, 1, 21, 10), 3, fill=rgb(color))
        draw.rectangle((12, 2, 15, 9), fill=rgb("203048"))
        draw.rectangle((4, 2, 5, 9), fill=rgb("203048"))
        draw.line((6, 3, 11, 3), fill=mix(rgb(color), rgb("FFFFFF"), 0.5))
        draw.rectangle((20, 2, 21, 3), fill=rgb("FFF8C0"))
        draw.rectangle((20, 8, 21, 9), fill=rgb("FFF8C0"))
        cars.append(car)
    save(sheet(cars, 1), "circuit-cars")


def double(image):
    """An image with pixels twice as large."""
    return image.resize((image.width * 2, image.height * 2), Image.NEAREST)


def platforms():
    """The tiles, the crate and the lifts of the platforms, with pixels twice as large, and their sky."""
    sequence = Sequence(97)
    earth = canvas(TILE, TILE)
    for y in range(TILE):
        for x in range(TILE):
            earth.putpixel((x, y), mix(rgb("8A5C3C"), rgb("966646"), sequence.next()))
    for x, y in ((3, 4), (10, 7), (5, 12), (13, 13)):
        ImageDraw.Draw(earth).rectangle((x, y, x + 1, y), fill=rgb("B88A60"))

    def slope(left, right):
        cell = canvas(TILE, TILE)
        for x in range(TILE):
            top = round(TILE - (left + (right - left) * (x + 0.5) / TILE) * TILE)
            for y in range(top, TILE):
                color = rgb("6CC850") if y < top + 2 else rgb("4C9C3C") if y < top + 4 else earth.getpixel((x, y))
                cell.putpixel((x, y), color)
        return cell

    plank = canvas(TILE, TILE)
    draw = ImageDraw.Draw(plank)
    draw.rectangle((0, 0, 15, 3), fill=rgb("C08A4C"))
    draw.line((0, 0, 15, 0), fill=rgb("E4B878"))
    draw.line((0, 3, 15, 3), fill=rgb("7A5028"))
    draw.line((7, 1, 7, 3), fill=rgb("7A5028"))
    save(double(sheet([slope(1.0, 1.0), earth, slope(0.0, 0.5), slope(0.5, 1.0), plank])), "platforms-tiles")
    crate = canvas(14, 14, rgb("B47C40"))
    draw = ImageDraw.Draw(crate)
    draw.line((2, 2, 11, 11), fill=rgb("8A5A2C"), width=2)
    draw.rectangle((0, 0, 13, 13), outline=rgb("6E4420"))
    draw.rectangle((1, 1, 12, 12), outline=rgb("D09C5C"))
    save(double(crate), "platforms-crate")
    lift = canvas(32, 5, rgb("7C88A0"))
    draw = ImageDraw.Draw(lift)
    draw.line((0, 0, 31, 0), fill=rgb("B8C4DC"))
    draw.line((0, 4, 31, 4), fill=rgb("4A5468"))
    for x in range(2, 32, 6):
        draw.rectangle((x, 2, x + 1, 2), fill=rgb("F4C23C"))
    save(double(lift), "platforms-lift")
    sky = gradient(WIDTH, HEIGHT, [(0.0, rgb("7CC4F0")), (1.0, rgb("D8F0FA"))])
    draw = ImageDraw.Draw(sky)
    for x, y, size in ((90, 90, 22), (118, 84, 30), (150, 92, 20), (420, 66, 18), (444, 60, 26), (470, 68, 16)):
        draw.ellipse((x - size, y - size // 2, x + size, y + size // 2), fill=rgb("F4FBFF"))
    save(sky, "platforms-sky")


def flock():
    """A fish, a rock and the sea of the flock."""
    colors = {"#": rgb("F08A3C"), "o": rgb("FFC07A"), "w": rgb("FFFFFF"), "k": rgb("182038"), "d": rgb("B85A20")}
    save(art((
        "d.....dd......",
        "dd..########..",
        "ddd#o#oo##w#..",
        ".dd#oooo##wk##",
        "ddd#oooo#####.",
        "dd..##oo###...",
        "d.....dd......",
    ), colors), "flock-fish")
    save(ball(48, rgb("5C6C80"), rgb("A8B8C8")), "flock-rock")
    sea = gradient(WIDTH, HEIGHT, [(0.0, rgb("3CA0C8")), (1.0, rgb("123C68"))])
    draw = ImageDraw.Draw(sea)
    sequence = Sequence(101)
    for _ in range(160):
        x = int(sequence.next() * WIDTH)
        y = int(sequence.next() * HEIGHT)
        draw.point((x, y), fill=rgb("8CD0E8"))
    save(sea, "flock-sea")


def systems():
    """The frames of the widgets, a ship and a star."""
    for name, face, edge in (("normal", "2C3860", "46548A"), ("focused", "3A64B4", "8CC8FF"),
                             ("pressed", "1E2C50", "FFE87A")):
        frame = canvas(FRAME, FRAME)
        draw = ImageDraw.Draw(frame)
        draw.rounded_rectangle((0, 0, FRAME - 1, FRAME - 1), 5, fill=rgb(face), outline=rgb(edge))
        draw.line((5, 1, FRAME - 6, 1), fill=mix(rgb(edge), rgb("FFFFFF"), 0.4))
        save(frame, "widgets-" + name)
    save(art((
        "ww............",
        "kwwr..........",
        ".kwwrr........",
        ".owwwwwww.....",
        "oowwwwbbwww...",
        "oowwwwbbbwwww.",
        "oowwwwbbwww...",
        ".owwwwwww.....",
        ".kwwrr........",
        "kwwr..........",
        "ww............",
    ), {"w": rgb("E4ECFA"), "k": rgb("5A6484"), "r": rgb("E05A4A"), "b": rgb("50B4F0"), "o": rgb("FFB84A")}, 2),
         "replay-ship")
    save(art((
        ".....y.....",
        "....yyy....",
        "....ywy....",
        "yyyyywyyyyy",
        ".yywwwwwyy.",
        "..yywwwyy..",
        "..yywwwyy..",
        "..ywyyywy..",
        ".yyyy.yyyy.",
        ".yy.....yy.",
    ), {"y": rgb("F8C83C"), "w": rgb("FFF4B0")}, 2), "replay-star")


PROVENANCE = {
    "format": "lionengine.provenance",
    "version": 1,
    "source": "generated",
    "author": "LionEngine project",
    "license": "GPL-3.0-or-later",
    "tool": "Python 3 with Pillow " + PIL.__version__
            + ": lionengine-showcase/src/assets/generate-demos-assets.py, deterministic (fixed sequence)",
    "model": "none: drawn by the script, no generative image model, no third-party material; the script itself was "
             "written with an AI coding agent",
    "date": "2027-01-02",
    "comment": "Images of the technical demos of the showcase: the background of the menu, simple sprites, tiles and "
               "backgrounds, each named after its demo, and the icon of the window, which the script also writes at "
               "192 by 192 pixels for Android, android/showcase/src/main/res/mipmap-xxxhdpi/showcase_demos.png. Run "
               "the script again to regenerate them.",
}


def main():
    """Draws every image."""
    os.makedirs(OUT, exist_ok=True)
    for draw in DRAWINGS:
        draw()
    with open(os.path.join(OUT, "provenance.json"), "w", encoding="utf-8", newline="\n") as stream:
        json.dump(PROVENANCE, stream, indent=2)
        stream.write("\n")


DRAWINGS = (
    menu, icon, parallax, copper, water, perspective, daytime,
    room, wall, drops, robot,
    crowd, skeleton, colors, meshes,
    tiles, isometric, hexagons, circuit,
    platforms, flock, systems,
)

if __name__ == "__main__":
    main()
