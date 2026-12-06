#!/usr/bin/env python3
"""Generates the assets of the Star Moth showcase game (images, sheet definitions, sounds and music), deterministically.

Usage (from the repository root, Python 3 with Pillow, and ffmpeg with libvorbis for the music):
    python3 -I lionengine-showcase/src/assets/generate-nebula-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/nebula/: images/*.png,
sheets/*.json, sounds/*.wav and sounds/music.ogg. Everything is drawn or synthesized here, without third-party
material and without generative image or audio model, so the assets share the license of the repository. The moth
faces right, the drones face left. The drone is drawn with three exact body colors, which the template "wasp" of its
sheet definition maps to the colors of the wasp: no anti-aliasing may blend them. The three background images repeat
side by side. The 5 by 7 glyphs of the font come from the Neon Rally script of the same folder, given a dark outline
here; the tone shapes come from the Pearl Puff script.
"""
import importlib.util
import json
import math
import os
import random
import struct
import subprocess
import sys
import wave

from PIL import Image, ImageDraw

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "nebula")
IMAGES = os.path.join(ROOT, "images")
SHEETS = os.path.join(ROOT, "sheets")
SOUNDS = os.path.join(ROOT, "sounds")

WIDTH, HEIGHT = 640, 360
CELL = 32
RATE = 22050

CLEAR = (0, 0, 0, 0)
OUTLINE = (22, 14, 48, 255)
CREAM = (255, 240, 204, 255)
GOLD = (255, 200, 84, 255)
AMBER = (236, 140, 40, 255)
WING = (176, 108, 240, 255)
WING_LIGHT = (232, 180, 255, 255)
WING_DARK = (104, 56, 176, 255)
CYAN = (120, 236, 255, 255)
WHITE = (255, 255, 255, 255)
TEAL = (64, 200, 190, 255)
TEAL_DARK = (28, 120, 130, 255)
TEAL_LIGHT = (170, 244, 230, 255)
WASP = (232, 72, 84, 255)
WASP_DARK = (140, 32, 56, 255)
WASP_LIGHT = (255, 170, 160, 255)
STONE = (126, 112, 150, 255)
STONE_DARK = (80, 66, 108, 255)
STONE_LIGHT = (176, 164, 196, 255)
MAGENTA = (255, 84, 196, 255)


def load(name):
    """Loads another generator script of this folder as a module."""
    spec = importlib.util.spec_from_file_location(name.replace("-", "_"), os.path.join(HERE, name))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


RALLY = load("generate-assets.py")
REEF = load("generate-reef-assets.py")
note, sweep, mix, melody = REEF.note, REEF.sweep, REEF.mix, REEF.melody


def sheet(columns, rows, width=CELL, height=CELL):
    """A transparent sheet."""
    return Image.new("RGBA", (columns * width, rows * height), CLEAR)


def paste(target, cell, image, columns):
    """Pastes an image into a cell of a sheet."""
    target.alpha_composite(image, ((cell % columns) * image.width, (cell // columns) * image.height))


def outlined(image, color=OUTLINE):
    """Adds a one-pixel outline around the opaque pixels of an image."""
    source = image.load()
    result = image.copy()
    pixels = result.load()
    for y in range(image.height):
        for x in range(image.width):
            if source[x, y][3] == 0:
                for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < image.width and 0 <= ny < image.height and source[nx, ny][3] != 0:
                        pixels[x, y] = color
                        break
    return result


def font():
    """Font sheet: 16 columns by 6 rows of 8 by 10 cells, the characters of the Neon Rally script: white glyphs fading to a pale violet,
    with a dark indigo outline."""
    glyphs = RALLY.FONT
    image = sheet(16, RALLY.FONT_ROWS, 8, 10)
    pixels = image.load()
    for index, character in enumerate(RALLY.CHARACTERS):
        rows = glyphs[character].split(" ")
        lit = set()
        for y, row in enumerate(rows):
            for x, value in enumerate(row):
                if value == "#":
                    lit.add((x + 1, y + 1))
        left, top = (index % 16) * 8, (index // 16) * 10
        for x, y in lit:
            for dx in (-1, 0, 1):
                for dy in (-1, 0, 1, 2):
                    px, py = x + dx, y + dy
                    if (px, py) not in lit and 0 <= px < 8 and 0 <= py < 10:
                        pixels[left + px, top + py] = OUTLINE
        for x, y in lit:
            level = 255 - (y - 1) * 7
            pixels[left + x, top + y] = (level, level, 255, 255)
    return image


def nebula():
    """Background: a deep violet sky with soft clouds of gas, repeating side by side."""
    rng = random.Random(11)
    image = Image.new("RGB", (WIDTH, HEIGHT))
    pixels = image.load()
    clouds = [(rng.randint(1, 3), rng.uniform(0, 2 * math.pi), rng.uniform(0.008, 0.02), rng.uniform(0, 2 * math.pi))
              for _ in range(5)]
    for y in range(HEIGHT):
        depth = y / HEIGHT
        for x in range(WIDTH):
            gas = 0.0
            for waves, phase, pitch, shift in clouds:
                gas += math.sin(2 * math.pi * waves * x / WIDTH + phase + 1.6 * math.sin(y * pitch + shift))
            gas = max(0.0, gas / len(clouds) + 0.25 * math.sin(math.pi * depth) - 0.1)
            teal = max(0.0, math.sin(2 * math.pi * x / WIDTH + 4.0 * depth + 1.0)) * gas
            dither = ((x * 7 + y * 13) % 5 - 2) * 0.6
            red = 10 + 22 * depth + 96 * gas + dither
            green = 8 + 6 * depth + 30 * gas + 70 * teal + dither
            blue = 30 + 26 * depth + 120 * gas + 40 * teal + dither
            pixels[x, y] = (int(max(0, min(255, red))), int(max(0, min(255, green))), int(max(0, min(255, blue))))
    return image


def stars(seed, count, bright):
    """A layer of stars on a transparent image, repeating side by side: dots, and crosses for the bright ones."""
    rng = random.Random(seed)
    image = Image.new("RGBA", (WIDTH, HEIGHT), CLEAR)
    pixels = image.load()
    for _ in range(count):
        x, y = rng.randrange(WIDTH), rng.randrange(HEIGHT)
        level = rng.randint(150, 255) if bright else rng.randint(70, 150)
        tint = rng.choice(((255, 255, 255), (200, 220, 255), (255, 226, 200)))
        color = tuple(channel * level // 255 for channel in tint) + (255,)
        pixels[x, y] = color
        if bright and rng.random() < 0.5:
            faint = color[:3] + (130,)
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                pixels[(x + dx) % WIDTH, (y + dy) % HEIGHT] = faint
    return image


def moth(frame):
    """The moth, 48 by 32, facing right: a cream body, two violet wings flapping, antennae and a cyan flame."""
    image = Image.new("RGBA", (48, 32), CLEAR)
    draw = ImageDraw.Draw(image)
    middle = 16
    spread = (13, 10, 6, 10)[frame]
    for side in (-1, 1):
        tip = middle + side * spread
        draw.polygon([(31, middle + side * 2), (20, tip), (11, tip - side * 2), (14, middle + side * 2)], fill=WING)
        draw.polygon([(29, middle + side * 3), (21, tip - side * 2), (15, tip - side * 3), (17, middle + side * 3)],
                     fill=WING_LIGHT)
        draw.line([(14, middle + side * 2), (11, tip - side * 2)], fill=WING_DARK)
        draw.point((20, tip - side * 3), fill=GOLD)
    draw.ellipse([13, middle - 4, 36, middle + 3], fill=CREAM)
    draw.ellipse([30, middle - 5, 40, middle + 4], fill=GOLD)
    draw.line([(16, middle + 2), (30, middle + 2)], fill=AMBER)
    draw.rectangle([36, middle - 2, 37, middle - 1], fill=OUTLINE)
    draw.point((37, middle - 2), fill=WHITE)
    draw.line([(38, middle - 4), (43, middle - 8)], fill=CREAM)
    draw.line([(38, middle + 3), (43, middle + 7)], fill=CREAM)
    image = outlined(image)
    draw = ImageDraw.Draw(image)
    flame = (9, 12, 9, 6)[frame]
    draw.polygon([(12, middle - 2), (12 - flame, middle), (12, middle + 1)], fill=CYAN)
    draw.line([(12, middle - 1), (12 - flame // 2, middle - 1)], fill=WHITE)
    return image


def drone(frame):
    """A drone, 32 by 32, facing left: a round shell of three exact colors, a glowing eye and two fins beating."""
    image = Image.new("RGBA", (CELL, CELL), CLEAR)
    draw = ImageDraw.Draw(image)
    lift = (6, 4, 2, 4)[frame]
    for side in (-1, 1):
        draw.polygon([(17, 16 + side * 5), (27, 16 + side * (6 + lift)), (22, 16 + side * 4)], fill=TEAL_DARK)
    draw.ellipse([6, 8, 25, 23], fill=TEAL)
    draw.chord([6, 8, 25, 23], 20, 160, fill=TEAL_DARK)
    draw.arc([8, 9, 23, 20], 190, 300, fill=TEAL_LIGHT)
    draw.line([(10, 12), (14, 10)], fill=TEAL_LIGHT)
    draw.ellipse([8, 13, 14, 19], fill=OUTLINE)
    draw.ellipse([9, 14, 13, 18], fill=GOLD)
    draw.point((10, 15), fill=WHITE)
    draw.rectangle([24, 15, 27, 16], fill=TEAL_DARK)
    return outlined(image)


def rock(radius, seed):
    """A rock in a cell of 64 by 64: an uneven outline, a light side, a dark side and craters."""
    rng = random.Random(seed)
    image = Image.new("RGBA", (64, 64), CLEAR)
    draw = ImageDraw.Draw(image)
    corners = 11
    points, lights = [], []
    for i in range(corners):
        angle = 2 * math.pi * i / corners
        reach = radius * rng.uniform(0.78, 1.0)
        points.append((32 + reach * math.cos(angle), 32 + reach * math.sin(angle)))
        lights.append((30 + reach * 0.72 * math.cos(angle), 29 + reach * 0.72 * math.sin(angle)))
    draw.polygon(points, fill=STONE_DARK)
    draw.polygon(lights, fill=STONE)
    draw.polygon([(30 + (x - 30) * 0.5 - radius * 0.2, 29 + (y - 29) * 0.5 - radius * 0.2) for x, y in lights],
                 fill=STONE_LIGHT)
    for _ in range(max(2, int(radius / 5))):
        angle, reach = rng.uniform(0, 2 * math.pi), rng.uniform(0.1, 0.6) * radius
        x, y = 32 + reach * math.cos(angle), 32 + reach * math.sin(angle)
        size = rng.uniform(1.0, radius / 7)
        draw.ellipse([x - size, y - size, x + size, y + size], fill=STONE_DARK)
        draw.arc([x - size, y - size, x + size, y + size], 20, 160, fill=STONE_LIGHT)
    return outlined(image)


def burst(frame):
    """A frame of an explosion: a white flash growing into an orange ring that breaks up."""
    image = Image.new("RGBA", (CELL, CELL), CLEAR)
    draw = ImageDraw.Draw(image)
    rng = random.Random(40 + frame)
    radius = (4, 8, 11, 13, 14, 15)[frame]
    if frame < 3:
        draw.ellipse([16 - radius, 16 - radius, 15 + radius, 15 + radius], fill=(AMBER, GOLD, AMBER)[frame])
        inner = radius * (0.8, 0.7, 0.5)[frame]
        draw.ellipse([16 - inner, 16 - inner, 15 + inner, 15 + inner], fill=(WHITE, WHITE, GOLD)[frame])
    else:
        color = (AMBER, (216, 84, 56, 255), (120, 80, 120, 255))[frame - 3]
        for i in range((14, 10, 6)[frame - 3]):
            angle = 2 * math.pi * i / (14, 10, 6)[frame - 3] + rng.uniform(-0.2, 0.2)
            reach = radius * rng.uniform(0.75, 1.0)
            size = (2, 1.5, 1)[frame - 3]
            x, y = 16 + reach * math.cos(angle), 16 + reach * math.sin(angle)
            draw.ellipse([x - size, y - size, x + size, y + size], fill=color)
    return image


def orb(frame):
    """A shot of a wasp: a magenta ball with a white core, pulsing."""
    image = Image.new("RGBA", (CELL, CELL), CLEAR)
    draw = ImageDraw.Draw(image)
    radius = 5 + frame
    draw.ellipse([16 - radius, 16 - radius, 15 + radius, 15 + radius], fill=MAGENTA)
    draw.ellipse([13, 13, 18, 18], fill=(255, 190, 236, 255))
    draw.ellipse([14, 14, 17, 17], fill=WHITE)
    return outlined(image, (96, 16, 88, 255))


def spark(frame):
    """A spark to take: a golden star of four points, twinkling."""
    image = Image.new("RGBA", (CELL, CELL), CLEAR)
    draw = ImageDraw.Draw(image)
    reach = 7 + 2 * frame
    waist = 2
    draw.polygon([(16, 16 - reach), (16 + waist, 16 - waist), (16 + reach, 16), (16 + waist, 16 + waist),
                  (16, 16 + reach), (16 - waist, 16 + waist), (16 - reach, 16), (16 - waist, 16 - waist)], fill=GOLD)
    draw.ellipse([13, 13, 18, 18], fill=WHITE)
    return outlined(image, AMBER)


def bolt():
    """A shot of the moth: a short cyan beam with a white core."""
    image = Image.new("RGBA", (CELL, CELL), CLEAR)
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle([8, 14, 24, 17], radius=2, fill=CYAN)
    draw.line([(11, 15), (22, 15)], fill=WHITE)
    draw.line([(11, 16), (22, 16)], fill=WHITE)
    return image


def shield(full):
    """A shield of the display: a small pair of wings, bright when held and dim when lost."""
    image = Image.new("RGBA", (CELL, CELL), CLEAR)
    draw = ImageDraw.Draw(image)
    color = WING_LIGHT if full else (70, 60, 110, 255)
    draw.polygon([(16, 12), (7, 8), (9, 20), (16, 23)], fill=color)
    draw.polygon([(16, 12), (25, 8), (23, 20), (16, 23)], fill=color)
    draw.line([(16, 10), (16, 24)], fill=GOLD if full else (110, 100, 140, 255))
    return outlined(image)


def effects():
    """Effects sheet, 8 columns by 2 rows: six frames of explosion and two of orb, then four of spark, the bolt, a
    held shield and a lost one."""
    image = sheet(8, 2)
    cells = [burst(frame) for frame in range(6)] + [orb(0), orb(1)]
    cells += [spark(frame) for frame in range(4)] + [bolt(), shield(True), shield(False)]
    for index, cell in enumerate(cells):
        paste(image, index, cell, 8)
    return image


def hex_color(color):
    """Writes a color as #RRGGBB."""
    return "#%02X%02X%02X" % color[:3]


def write_sheet(name, definition):
    """Writes a sheet definition file of the engine."""
    document = {"format": "lionengine.sheet", "version": 1}
    document.update(definition)
    with open(os.path.join(SHEETS, name), "w", encoding="utf-8", newline="\n") as out:
        json.dump(document, out, indent=2)
        out.write("\n")


def sheets():
    """Sheet definitions: the grid of each image, its named animations and, for the foes, the colors of the wasp."""
    write_sheet("font.json", {
        "comment": "The font: 16 columns by 6 rows of 8 by 10 pixels, the characters of GameText.CHARACTERS in order.",
        "image": "images/font.png", "cellWidth": 8, "cellHeight": 10})
    write_sheet("moth.json", {
        "comment": "The moth: four frames of 48 by 32 pixels, its wings beating.",
        "image": "images/moth.png", "cellWidth": 48, "cellHeight": 32,
        "animations": {"fly": {"frames": [0, 1, 2, 3], "frameDuration": 0.07, "loop": "loop"}}})
    write_sheet("foes.json", {
        "comment": "The drone: four frames of 32 by 32 pixels; the template wasp maps its three shell colors.",
        "image": "images/foes.png", "cellWidth": CELL, "cellHeight": CELL,
        "animations": {"drone": {"frames": [0, 1, 2, 3], "frameDuration": 0.09, "loop": "loop"}},
        "templates": {"wasp": {hex_color(TEAL): hex_color(WASP), hex_color(TEAL_DARK): hex_color(WASP_DARK),
                               hex_color(TEAL_LIGHT): hex_color(WASP_LIGHT)}}})
    write_sheet("rocks.json", {
        "comment": "The rock and the pebble, each in a cell of 64 by 64 pixels.",
        "image": "images/rocks.png", "cellWidth": 64, "cellHeight": 64})
    write_sheet("effects.json", {
        "comment": "Explosion, orb, spark, bolt and shields, in cells of 32 by 32 pixels.",
        "image": "images/effects.png", "cellWidth": CELL, "cellHeight": CELL,
        "animations": {
            "burst": {"frames": [0, 1, 2, 3, 4, 5], "frameDuration": 0.05,
                      "frameDurations": [0.04, 0.04, 0.05, 0.06, 0.07, 0.09], "loop": "once"},
            "orb": {"frames": [6, 7], "frameDuration": 0.1, "loop": "loop"},
            "spark": {"frames": [8, 9, 10, 11], "frameDuration": 0.08, "loop": "ping-pong"}}})


def write_wav(name, samples):
    """Writes mono 16-bit PCM at 22.05 kHz."""
    with wave.open(os.path.join(SOUNDS, name), "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(b"".join(struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32000)) for s in samples))


def sounds():
    """Effects: shot, hit, burst, hurt, spark, start, clear, game over and menu."""
    write_wav("shot.wav", sweep(1500, 520, 0.09, "square", 5.0, 0.3))
    write_wav("hit.wav", mix((0.0, note(0, 0.06, "noise", 9.0, 0.3)), (0.0, sweep(420, 300, 0.06, "square", 6.0, 0.25))))
    write_wav("burst.wav", mix((0.0, note(0, 0.34, "noise", 5.0, 0.55)), (0.0, sweep(220, 50, 0.3, "sine", 4.0, 0.6))))
    write_wav("hurt.wav", mix((0.0, sweep(600, 90, 0.5, "square", 2.5, 0.5, wobble=0.08)),
                              (0.0, note(0, 0.4, "noise", 4.0, 0.35))))
    write_wav("spark.wav", mix(*melody([(7, 1), (12, 1), (16, 1), (19, 2)], 0.05, "triangle", 2.5, 0.6)))
    write_wav("start.wav", mix(*melody([(0, 1), (4, 1), (7, 1), (12, 3)], 0.09, "square", 3.0, 0.3, duty=0.25),
                               *melody([(-24, 3), (-17, 3)], 0.09, "triangle", 1.5, 0.5)))
    clear = [(7, 1), (12, 1), (16, 1), (19, 2), (16, 1), (19, 1), (24, 5)]
    write_wav("clear.wav", mix(*melody(clear, 0.11, "square", 2.2, 0.3, duty=0.25),
                               *melody([(-17, 4), (-12, 3), (-5, 5)], 0.11, "triangle", 1.2, 0.5)))
    over = [(12, 2), (8, 2), (5, 2), (3, 2), (0, 6)]
    write_wav("over.wav", mix(*melody(over, 0.14, "square", 1.8, 0.3, duty=0.3),
                              (0.0, note(0, 0.9, "noise", 3.0, 0.4)),
                              (0.0, sweep(180, 36, 0.9, "sine", 2.0, 0.6))))
    write_wav("menu.wav", sweep(980, 1320, 0.04, volume=0.35, decay=5.0))


LEAD = [(12, 3), (15, 1), (19, 2), (17, 2), (15, 3), (12, 1), (10, 4),
        (8, 3), (12, 1), (15, 2), (17, 2), (19, 3), (20, 1), (19, 4),
        (24, 3), (22, 1), (19, 2), (15, 2), (17, 3), (15, 1), (12, 4),
        (10, 2), (12, 2), (15, 2), (10, 2), (12, 8)]


def music():
    """A floating loop at 126 beats per minute in A minor: a pulsing bass, a rising arpeggio, soft chords, an original
    lead in the second half and light drums. 16 bars, Am F C G four times; written to WAV, then encoded to OGG Vorbis
    by ffmpeg."""
    beat = 60.0 / 126.0
    eighth = beat / 2
    bars = 16
    total = int(bars * 4 * beat * RATE)
    out = [0.0] * total
    roots = [0, -4, 3, -2]
    thirds = [3, 4, 4, 4]

    def add(start, samples):
        offset = int(start * RATE)
        for i, value in enumerate(samples):
            out[(offset + i) % total] += value

    def pitch(semitone):
        return 440.0 * 2 ** (semitone / 12)

    for bar in range(bars):
        chord = bar % 4
        root = roots[chord]
        bar_start = bar * 4 * beat
        for tone in (0, thirds[chord], 7):
            add(bar_start, note(pitch(root - 12 + tone), 4 * beat, "sine", 1.2, 0.07, attack=0.08))
        for i in range(8):
            add(bar_start + i * eighth, note(pitch(root - 24), eighth * 0.8, "triangle", 4.0, 0.3))
            if bar >= 2:
                arp = (0, 7, 12, thirds[chord] + 12, 19, 12, thirds[chord] + 12, 7)[i]
                add(bar_start + i * eighth, note(pitch(root + arp), eighth * 0.9, "square", 6.0, 0.07, duty=0.2))
        if bar >= 4:
            for i in range(4):
                add(bar_start + i * beat, sweep(130, 44, 0.15, "sine", 6.0, 0.5))
                add(bar_start + i * beat + eighth, note(0, 0.04, "noise", 12.0, 0.07))
            add(bar_start + 2 * beat, note(0, 0.12, "noise", 9.0, 0.12))
    time = 8 * 4 * beat
    for semitone, steps in LEAD:
        add(time, note(pitch(semitone), eighth * steps * 0.95, "triangle", 1.6, 0.2))
        time += eighth * steps
    peak = max(abs(value) for value in out)
    out = [value / peak * 0.9 for value in out]
    temporary = os.path.join(SOUNDS, "music-source.wav")
    write_wav("music-source.wav", out)
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", temporary, "-c:a", "libvorbis", "-q:a", "3",
                    "-bitexact", "-map_metadata", "-1", os.path.join(SOUNDS, "music.ogg")], check=True)
    os.remove(temporary)


def main():
    for folder in (IMAGES, SHEETS, SOUNDS):
        os.makedirs(folder, exist_ok=True)
    font().save(os.path.join(IMAGES, "font.png"))
    nebula().save(os.path.join(IMAGES, "nebula.png"))
    stars(21, 260, False).save(os.path.join(IMAGES, "stars-far.png"))
    stars(22, 70, True).save(os.path.join(IMAGES, "stars-near.png"))
    moths = sheet(4, 1, 48, 32)
    foes = sheet(4, 1)
    for frame in range(4):
        paste(moths, frame, moth(frame), 4)
        paste(foes, frame, drone(frame), 4)
    moths.save(os.path.join(IMAGES, "moth.png"))
    foes.save(os.path.join(IMAGES, "foes.png"))
    rocks = sheet(2, 1, 64, 64)
    paste(rocks, 0, rock(27, 5), 2)
    paste(rocks, 1, rock(13, 6), 2)
    rocks.save(os.path.join(IMAGES, "rocks.png"))
    effects().save(os.path.join(IMAGES, "effects.png"))
    Image.new("RGBA", (4, 4), WHITE).save(os.path.join(IMAGES, "white.png"))
    sheets()
    sounds()
    music()
    return 0


if __name__ == "__main__":
    sys.exit(main())
