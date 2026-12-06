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

# Accented capitals and the inverted marks of French, Spanish, German, Portuguese and Italian, after the characters 32
# to 95, in the order of the font sheets (and of GameText.CHARACTERS): each letter is its 5 by 7 glyph squeezed to 5
# rows under an accent row and an empty row, the cedilla under a C squeezed to 6 rows, the inverted marks turned upside
# down.
ACCENTS = {
    "acute": "...#.",
    "grave": ".#...",
    "circumflex": ".###.",
    "diaeresis": ".#.#.",
    "tilde": ".##.#",
}
EXTRA = [
    ("\u00c0", "A", "grave"), ("\u00c1", "A", "acute"), ("\u00c2", "A", "circumflex"), ("\u00c3", "A", "tilde"),
    ("\u00c4", "A", "diaeresis"), ("\u00c7", "C", "cedilla"), ("\u00c8", "E", "grave"), ("\u00c9", "E", "acute"),
    ("\u00ca", "E", "circumflex"), ("\u00cb", "E", "diaeresis"), ("\u00cc", "I", "grave"), ("\u00cd", "I", "acute"),
    ("\u00ce", "I", "circumflex"), ("\u00cf", "I", "diaeresis"), ("\u00d1", "N", "tilde"), ("\u00d2", "O", "grave"),
    ("\u00d3", "O", "acute"), ("\u00d4", "O", "circumflex"), ("\u00d5", "O", "tilde"), ("\u00d6", "O", "diaeresis"),
    ("\u00d9", "U", "grave"), ("\u00da", "U", "acute"), ("\u00db", "U", "circumflex"), ("\u00dc", "U", "diaeresis"),
    ("\u00a1", "!", "inverted"), ("\u00bf", "?", "inverted"),
]


def squeeze(rows):
    """Drops one row of a 7-row glyph: the first one equal to the next, else the second one."""
    for index in range(len(rows) - 1):
        if rows[index] == rows[index + 1]:
            return rows[:index] + rows[index + 1:]
    return rows[:1] + rows[2:]


def accented(base, mark):
    """The glyph of an accented capital or an inverted mark, from its base glyph."""
    rows = FONT[base].split(" ")
    if mark == "inverted":
        rows = [row[::-1] for row in reversed(rows)]
    elif mark == "cedilla":
        rows = squeeze(rows) + ["..#.."]
    else:
        rows = [ACCENTS[mark], "....."] + squeeze(squeeze(rows))
    return " ".join(rows)


for _character, _base, _mark in EXTRA:
    FONT[_character] = accented(_base, _mark)

# Every character of the font sheets, in sheet order: 32 to 95, then the accented capitals and the inverted marks.
CHARACTERS = [chr(code) for code in range(32, 96)] + [character for character, _, _ in EXTRA]
# Rows of 16 characters of the font sheets.
FONT_ROWS = (len(CHARACTERS) + 15) // 16


def glow(size, draw_core, blur, strength):
    """Draws a white core on a transparent image and adds a soft glow around it."""
    core = Image.new("RGBA", size, (0, 0, 0, 0))
    draw_core(ImageDraw.Draw(core))
    halo = core.filter(ImageFilter.GaussianBlur(blur))
    alpha = halo.getchannel("A").point(lambda a: min(255, int(a * strength)))
    halo.putalpha(alpha)
    return Image.alpha_composite(halo, core)


def font():
    """Font sheet: 16 columns by 6 rows of 8 by 8 cells, the characters of CHARACTERS; white glyphs with a dark
    shadow."""
    sheet = Image.new("RGBA", (16 * 8, FONT_ROWS * 8), (0, 0, 0, 0))
    pixels = sheet.load()
    for index, character in enumerate(CHARACTERS):
        rows = FONT[character].split(" ")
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


HORIZON = 210
GRID_FRAMES = 8


def background():
    """Synthwave night sky: a purple gradient, stars and the glowing horizon line; the grid below is animated."""
    rng = random.Random(2026)
    image = Image.new("RGBA", (WIDTH, HEIGHT))
    draw = ImageDraw.Draw(image)
    for y in range(HEIGHT):
        t = y / HORIZON if y < HORIZON else 1.0 - (y - HORIZON) / (HEIGHT - HORIZON) * 0.6
        r, g, b = int(8 + 52 * t), int(6 + 10 * t), int(24 + 50 * t)
        draw.line([(0, y), (WIDTH, y)], fill=(r, g, b, 255))
    for _ in range(140):
        x, y = rng.randrange(WIDTH), rng.randrange(HORIZON - 20)
        level = rng.randrange(90, 230)
        image.putpixel((x, y), (level, level, min(255, level + 25), 255))
    glow = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0))
    ImageDraw.Draw(glow).line([(0, HORIZON), (WIDTH, HORIZON)], fill=(255, 120, 200, 220), width=2)
    image = Image.alpha_composite(image, glow.filter(ImageFilter.GaussianBlur(2)))
    return Image.alpha_composite(image, glow)


def grid():
    """Perspective grid below the horizon, one frame per eighth of a line spacing, so it scrolls toward the player."""
    height = HEIGHT - HORIZON
    sheet = Image.new("RGBA", (WIDTH, height * GRID_FRAMES), (0, 0, 0, 0))
    for frame in range(GRID_FRAMES):
        lines = Image.new("RGBA", (WIDTH, height), (0, 0, 0, 0))
        draw = ImageDraw.Draw(lines)
        for i in range(-24, 25):
            draw.line([(WIDTH / 2 + i * 6, 0), (WIDTH / 2 + i * 70, height)], fill=(255, 60, 170, 110))
        # horizontal lines on an exponential scale, shifted by a fraction of a step per frame
        phase = frame / GRID_FRAMES
        k = -1.0
        while True:
            depth = 1.45 ** (k + phase)
            if depth >= height:
                break
            if depth >= 1.0:
                draw.line([(0, depth), (WIDTH, depth)], fill=(255, 60, 170, 120))
            k += 1.0
        lines = Image.alpha_composite(lines.filter(ImageFilter.GaussianBlur(1.2)), lines)
        sheet.paste(lines, (0, frame * height))
    return sheet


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


GLOW_FRAMES = 6


def pulse(size, draw_core, blur):
    """Frames of a core whose neon glow breathes gently, for a ping-pong animation."""
    width, height = size
    sheet = Image.new("RGBA", (width * GLOW_FRAMES, height), (0, 0, 0, 0))
    for frame in range(GLOW_FRAMES):
        strength = 1.3 + 0.9 * frame / (GLOW_FRAMES - 1)
        sheet.paste(glow(size, draw_core, blur, strength), (frame * width, 0))
    return sheet


def paddle():
    """Paddle of the horizontal view: a white rounded bar with a breathing glow, tinted by the game."""
    return pulse((18, 56), lambda d: d.rounded_rectangle([6, 6, 11, 49], radius=2, fill=(255, 255, 255, 255)), 2.5)


def ball():
    """Ball: a warm white core with a breathing yellow glow."""
    def core(draw):
        draw.ellipse([4, 4, 11, 11], fill=(255, 240, 150, 255))
        draw.ellipse([5, 5, 10, 10], fill=(255, 255, 235, 255))
    return pulse((16, 16), core, 2.0)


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


MUSIC_RATE = 22050
BPM = 118
BARS = 16


def music():
    """A 16-bar synthwave loop: four-on-the-floor kick, claps, hats, a pulsing bass and an echoing arpeggio over
    Am - F - C - G, seamless when looped; written as WAV, then encoded to Ogg Vorbis with ffmpeg."""
    import numpy as np
    rate = MUSIC_RATE
    beat = 60.0 / BPM
    sixteenth = beat / 4
    total = int(round(BARS * 4 * beat * rate))
    out = np.zeros(total)
    rng = np.random.default_rng(7)

    def add(start, signal):
        index = (int(round(start * rate)) + np.arange(len(signal))) % total
        np.add.at(out, index, signal)

    def env(seconds, decay):
        t = np.arange(int(seconds * rate)) / rate
        return t, np.exp(-decay * t)

    chords = [(220.0, (0, 3, 7)), (174.61, (0, 4, 7)), (261.63, (0, 4, 7)), (196.0, (0, 4, 7))]
    for bar in range(BARS):
        root, intervals = chords[bar % 4]
        base = bar * 4 * beat
        for b in range(4):
            t, e = env(0.22, 18)
            add(base + b * beat, 0.9 * np.sin(2 * np.pi * (45 + 110 * np.exp(-30 * t)) * t) * e)
            t, e = env(0.03, 120)
            for h in (0.5,):
                add(base + (b + h) * beat, 0.12 * rng.uniform(-1, 1, len(t)) * e)
            if b in (1, 3) and bar >= 2:
                t, e = env(0.18, 25)
                add(base + b * beat, 0.35 * rng.uniform(-1, 1, len(t)) * e)
        for step in range(16):
            t, e = env(sixteenth * 0.9, 9)
            f = root / 2
            saw = 2 * ((f * t) % 1.0) - 1
            add(base + step * sixteenth, 0.28 * saw * e * (0.6 if step % 4 else 1.0))
            if bar >= 4:
                note = root * 2 * 2 ** (intervals[step % 3] / 12.0) * (2 if step % 6 == 5 else 1)
                t, e = env(sixteenth * 0.8, 14)
                square = np.sign(np.sin(2 * np.pi * note * t))
                for echo, gain in ((0.0, 0.11), (3 * sixteenth, 0.05), (6 * sixteenth, 0.025)):
                    add(base + step * sixteenth + echo, gain * square * e)
        t = np.arange(int(4 * beat * rate)) / rate
        pad = sum(np.sin(2 * np.pi * root * 2 ** (i / 12.0) * t * d) for i in intervals for d in (0.997, 1.003))
        add(base, 0.025 * pad * np.minimum(1, t * 4) * np.minimum(1, (4 * beat - t) * 4))
    smooth = np.copy(out)
    for i in range(1, total):
        smooth[i] = smooth[i - 1] + 0.55 * (out[i] - smooth[i - 1])
    smooth *= 0.8 / np.max(np.abs(smooth))
    path = os.path.join(SOUNDS, "music.wav")
    write_wav("music.wav", smooth.tolist(), rate)
    import subprocess
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", path, "-c:a", "libvorbis", "-q:a", "3",
                    os.path.join(SOUNDS, "music.ogg")], check=True)
    os.remove(path)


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
    grid().save(os.path.join(IMAGES, "grid.png"))
    music()
    return 0


if __name__ == "__main__":
    sys.exit(main())
