#!/usr/bin/env python3
"""Generates the assets of the Pearl Puff showcase game (images, sounds and music), deterministically.

Usage (from the repository root, Python 3 with Pillow, and ffmpeg with libvorbis for the music):
    python3 -I lionengine-showcase/src/assets/generate-reef-assets.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/reef/: images/*.png, sounds/*.wav
and sounds/music.ogg. Everything is drawn or synthesized here, without third-party material and without AI model, so
the assets share the license of the repository. Images are white or gray where the game tints them (jellies, font,
flash), colored where they keep their own colors. The 5 by 7 glyphs of the font come from the Neon Rally script of
the same folder, made bold with a drop shadow here.
"""
import importlib.util
import math
import os
import random
import struct
import subprocess
import sys
import wave

from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "reef")
IMAGES = os.path.join(ROOT, "images")
SOUNDS = os.path.join(ROOT, "sounds")

WIDTH, HEIGHT = 640, 360
MAZE_WIDTH, MAZE_HEIGHT = 35, 21
TILE = 16
RATE = 22050


def rally_module():
    """Returns the Neon Rally script, whose 5 by 7 glyph table and character order the font takes."""
    spec = importlib.util.spec_from_file_location("rally_assets", os.path.join(HERE, "generate-assets.py"))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def font():
    """Font sheet: 16 columns by 6 rows of 8 by 10 cells, the characters of the Neon Rally script: bold glyphs, white to light gray from
    top to bottom, with a dark blue drop shadow."""
    rally = rally_module()
    glyphs = rally.FONT
    sheet = Image.new("RGBA", (16 * 8, rally.FONT_ROWS * 10), (0, 0, 0, 0))
    pixels = sheet.load()
    for index, character in enumerate(rally.CHARACTERS):
        rows = glyphs[character].split(" ")
        bold = set()
        for y, row in enumerate(rows):
            for x, cell in enumerate(row):
                if cell == "#":
                    bold.add((x + 1, y + 1))
                    bold.add((x + 2, y + 1))
        left, top = (index % 16) * 8, (index // 16) * 10
        for x, y in bold:
            if (x + 1, y + 1) not in bold:
                pixels[left + x + 1, top + y + 1] = (6, 20, 48, 220)
        for x, y in bold:
            level = 255 - (y - 1) * 9
            pixels[left + x, top + y] = (level, level, level, 255)
    return sheet


def background():
    """Deep water: a blue gradient, distant reef silhouettes, kelp, a sandy floor and drifting specks."""
    rng = random.Random(2611)
    image = Image.new("RGBA", (WIDTH, HEIGHT))
    draw = ImageDraw.Draw(image)
    for y in range(HEIGHT):
        t = y / (HEIGHT - 1)
        draw.line([(0, y), (WIDTH, y)], fill=(int(20 - 14 * t), int(78 - 58 * t), int(128 - 84 * t), 255))
    far = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0))
    shapes = ImageDraw.Draw(far)
    for _ in range(26):
        x, w, h = rng.randrange(-40, WIDTH), rng.randrange(40, 120), rng.randrange(40, 130)
        shapes.ellipse([x, HEIGHT - h, x + w, HEIGHT + h // 2], fill=(22, 52, 96, 230))
    for _ in range(14):
        x = rng.randrange(0, WIDTH)
        height = rng.randrange(90, 220)
        sway = rng.uniform(-14, 14)
        for i in range(height):
            px = x + sway * math.sin(i / 23.0) * i / height
            shapes.ellipse([px - 2, HEIGHT - i - 2, px + 2, HEIGHT - i + 2], fill=(24, 96, 92, 230))
    image = Image.alpha_composite(image, far.filter(ImageFilter.GaussianBlur(2.5)))
    sand = ImageDraw.Draw(image)
    for y in range(HEIGHT - 26, HEIGHT):
        t = (y - (HEIGHT - 26)) / 26
        for x in range(WIDTH):
            ripple = math.sin(x / 9.0 + y * 0.7) * 6
            sand.point((x, y), fill=(int(70 + 50 * t + ripple), int(64 + 36 * t + ripple), int(60 + 14 * t), 255))
    for _ in range(220):
        x, y = rng.randrange(WIDTH), rng.randrange(HEIGHT - 30)
        level = rng.randrange(60, 150)
        image.putpixel((x, y), (level // 2, level, min(255, level + 40), 255))
    return image


def ray():
    """A light beam: white, strongest at the top, fading down, with soft sides."""
    width, height = 48, HEIGHT
    image = Image.new("RGBA", (width, height), (255, 255, 255, 0))
    pixels = image.load()
    for y in range(height):
        fade = (1.0 - y / height) ** 1.6
        for x in range(width):
            side = math.exp(-((x - width / 2) / (width / 4.2)) ** 2)
            pixels[x, y] = (255, 255, 255, int(255 * fade * side))
    return image


def bubbles():
    """Bubble sheet: 2 cells of 8 by 8, small and large: a light ring with a highlight."""
    sheet = Image.new("RGBA", (16, 8), (0, 0, 0, 0))
    draw = ImageDraw.Draw(sheet)
    draw.ellipse([2, 2, 5, 5], outline=(200, 240, 255, 220))
    draw.point((3, 3), fill=(255, 255, 255, 255))
    draw.ellipse([8, 0, 15, 7], outline=(200, 240, 255, 220))
    draw.ellipse([9, 1, 14, 6], fill=(180, 230, 255, 50))
    draw.point((10, 2), fill=(255, 255, 255, 255))
    draw.point((11, 2), fill=(255, 255, 255, 200))
    return sheet


def floor():
    """Floor of the maze: dark translucent water, with thin caustic streaks of light."""
    width, height = MAZE_WIDTH * TILE, MAZE_HEIGHT * TILE
    image = Image.new("RGBA", (width, height))
    pixels = image.load()
    for y in range(height):
        for x in range(width):
            caustic = abs(math.sin(x / 13.0 + math.sin(y / 19.0) * 2.2) + math.sin(y / 15.0 - x / 31.0))
            streak = max(0.0, 0.35 - caustic) / 0.35
            pixels[x, y] = (int(4 + 30 * streak), int(12 + 60 * streak), int(30 + 70 * streak), int(150 + 40 * streak))
    return image


def coral_color(x, y, rim):
    """Color of a coral wall pixel, periodic over a tile so that walls join seamlessly."""
    if rim:
        return (255, 156, 196, 255)
    polyp = (x * 7 + y * 5) % 16 in (0, 1) and (x + y) % 2 == 0
    if polyp:
        return (236, 110, 168, 255)
    shade = 12 * ((x // 4 + y // 4) % 2)
    return (170 + shade, 58 + shade // 2, 120 + shade, 255)


def wall_tile(mask):
    """A coral wall tile joined to its neighbors: bit 1 north, 2 east, 4 south, 8 west."""
    inset, radius = 2, 5
    tile = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    inside = [[True] * TILE for _ in range(TILE)]
    north, east, south, west = mask & 1, mask & 2, mask & 4, mask & 8
    for i in range(TILE):
        for j in range(inset):
            if not north:
                inside[j][i] = False
            if not south:
                inside[TILE - 1 - j][i] = False
            if not west:
                inside[i][j] = False
            if not east:
                inside[i][TILE - 1 - j] = False
    corners = [(not north and not west, inset + radius, inset + radius, lambda x, y: x < inset + radius and y < inset + radius),
               (not north and not east, TILE - 1 - inset - radius, inset + radius,
                lambda x, y: x > TILE - 1 - inset - radius and y < inset + radius),
               (not south and not west, inset + radius, TILE - 1 - inset - radius,
                lambda x, y: x < inset + radius and y > TILE - 1 - inset - radius),
               (not south and not east, TILE - 1 - inset - radius, TILE - 1 - inset - radius,
                lambda x, y: x > TILE - 1 - inset - radius and y > TILE - 1 - inset - radius)]
    for exposed, cx, cy, region in corners:
        if exposed:
            for y in range(TILE):
                for x in range(TILE):
                    if region(x, y) and (x - cx) ** 2 + (y - cy) ** 2 > radius * radius:
                        inside[y][x] = False
    pixels = tile.load()
    for y in range(TILE):
        for x in range(TILE):
            if inside[y][x]:
                rim = any(0 <= x + dx < TILE and 0 <= y + dy < TILE and not inside[y + dy][x + dx]
                          for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                pixels[x, y] = coral_color(x, y, rim)
    return tile


def door_tile():
    """The door of the jelly house: a translucent strand of kelp across the tile."""
    tile = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(tile)
    for x in range(TILE):
        y = 7 + round(math.sin(x / 2.5))
        draw.line([(x, y), (x, y + 2)], fill=(120, 255, 190, 200))
    return tile


def walls():
    """Tileset: 8 columns by 3 rows of 16 by 16 cells: the 16 wall tiles by neighbor mask, then the door."""
    sheet = Image.new("RGBA", (8 * TILE, 3 * TILE), (0, 0, 0, 0))
    for mask in range(16):
        sheet.paste(wall_tile(mask), ((mask % 8) * TILE, (mask // 8) * TILE))
    sheet.paste(door_tile(), (0, 2 * TILE))
    return sheet


PUFF_COLORS = [
    {"body": (255, 204, 64), "belly": (255, 242, 186), "spot": (206, 128, 30), "fin": (255, 150, 70)},
    {"body": (120, 228, 120), "belly": (222, 255, 210), "spot": (40, 150, 76), "fin": (80, 204, 170)},
]


def puff_swim(colors, frame):
    """The pufferfish facing right, its mouth opening and its tail beating with the frame."""
    image = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    tail = (0, -1, 0, 1)[frame]
    draw.polygon([(1, 5 + tail), (5, 8), (1, 11 + tail)], fill=colors["fin"])
    draw.ellipse([3, 3, 14, 13], fill=colors["body"])
    draw.ellipse([5, 8, 13, 13], fill=colors["belly"])
    for x, y in ((6, 5), (9, 4), (8, 7), (5, 7)):
        draw.point((x, y), fill=colors["spot"])
    draw.polygon([(7, 9), (10, 11), (6, 12)], fill=colors["fin"])
    draw.ellipse([9, 4, 12, 7], fill=(255, 255, 255))
    draw.point((11, 5), fill=(20, 20, 40))
    draw.point((11, 6), fill=(20, 20, 40))
    mouth = (0, 1, 2, 1)[frame]
    draw.ellipse([13 - mouth, 8 - mouth // 2, 15, 9 + (mouth + 1) // 2], fill=(120, 30, 40))
    return image


def puff_puffed(colors, frame):
    """The pufferfish puffed up by a sea star: a round spiky ball, its spikes pulsing with the frame."""
    image = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    length = 7.5 + (0.0, 0.5, 1.0, 0.5)[frame]
    for i in range(12):
        angle = i * math.pi / 6 + frame * 0.06
        draw.line([(7.5 + 4 * math.cos(angle), 7.5 + 4 * math.sin(angle)),
                   (7.5 + length * math.cos(angle), 7.5 + length * math.sin(angle))], fill=colors["spot"])
    draw.ellipse([2, 2, 13, 13], fill=colors["body"])
    draw.ellipse([4, 7, 12, 13], fill=colors["belly"])
    draw.ellipse([9, 3, 12, 6], fill=(255, 255, 255))
    draw.point((11, 4), fill=(20, 20, 40))
    draw.ellipse([12, 7, 14, 10], fill=(120, 30, 40))
    return image


def puff_pop(colors, frame):
    """The pufferfish caught: it shrinks into a burst of bubbles."""
    image = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    size = (5, 3, 1, 0)[frame]
    if size:
        draw.ellipse([7.5 - size, 7.5 - size, 7.5 + size, 7.5 + size], fill=colors["body"])
    spread = 2 + frame * 2
    for i in range(6):
        angle = i * math.pi / 3 + 0.4
        x, y = 7.5 + spread * math.cos(angle), 7.5 + spread * math.sin(angle)
        draw.ellipse([x - 1, y - 1, x + 1, y + 1], outline=(210, 240, 255, 230 - frame * 40))
    return image


def puffs():
    """Puffer sheet: 4 columns by 6 rows: per player, a row of swimming, a row puffed up and a row caught."""
    sheet = Image.new("RGBA", (4 * TILE, 6 * TILE), (0, 0, 0, 0))
    for player, colors in enumerate(PUFF_COLORS):
        for frame in range(4):
            sheet.paste(puff_swim(colors, frame), (frame * TILE, (player * 3) * TILE))
            sheet.paste(puff_puffed(colors, frame), (frame * TILE, (player * 3 + 1) * TILE))
            sheet.paste(puff_pop(colors, frame), (frame * TILE, (player * 3 + 2) * TILE))
    return sheet


def jelly(frame, scared):
    """A jellyfish, white to be tinted: a pulsing bell with a frilled rim and waving tentacles; a worried face when
    scared."""
    image = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    squash = (0, 1, 2, 1)[frame]
    top, bottom = 1 + squash, 9
    for i, x in enumerate((4, 7, 10, 13)):
        for y in range(bottom, 16):
            wave = math.sin((y + frame * 2 + i * 1.7) / 1.6) * 0.9
            draw.point((x - 1 + wave, y), fill=(220, 220, 230, 170))
    draw.chord([1 - squash // 2, top, 14 + squash // 2, bottom * 2 - top], 180, 360, fill=(236, 236, 244, 225))
    for x in range(1 - squash // 2, 15 + squash // 2, 2):
        draw.point((x, bottom), fill=(255, 255, 255, 255))
    draw.chord([4, top + 2, 9, top + 7], 180, 300, fill=(255, 255, 255, 140))
    if scared:
        draw.point((5, 6), fill=(255, 255, 255))
        draw.point((10, 6), fill=(255, 255, 255))
        for x in range(4, 12):
            draw.point((x, 8 + (x % 2)), fill=(255, 255, 255))
    return image


def eyes(direction):
    """The eyes of a jelly, looking up, right, down or left."""
    image = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    dx, dy = ((0, -1), (1, 0), (0, 1), (-1, 0))[direction]
    for cx in (5, 10):
        draw.ellipse([cx - 2, 3, cx + 1, 7], fill=(255, 255, 255))
        draw.rectangle([cx - 1 + dx, 4 + dy + 1, cx + dx, 5 + dy + 1], fill=(20, 30, 90))
    return image


def jellies():
    """Jelly sheet: 4 columns by 3 rows: the pulsing jelly, the scared jelly, and the eyes in 4 directions."""
    sheet = Image.new("RGBA", (4 * TILE, 3 * TILE), (0, 0, 0, 0))
    for frame in range(4):
        sheet.paste(jelly(frame, False), (frame * TILE, 0))
        sheet.paste(jelly(frame, True), (frame * TILE, TILE))
        sheet.paste(eyes(frame), (frame * TILE, 2 * TILE))
    return sheet


def pearl(frame):
    """A pearl with a glint turning around it."""
    image = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.ellipse([5, 5, 10, 10], fill=(244, 236, 255))
    draw.ellipse([6, 6, 9, 9], fill=(255, 250, 255))
    draw.point((6 + (0, 1, 2, 1)[frame], 6 + (0, 0, 1, 1)[frame]), fill=(255, 255, 255))
    draw.point((9, 9), fill=(214, 190, 236))
    return image


def star(frame):
    """A glowing sea star: five arms, the glow pulsing with the frame."""
    glow_size = (2.0, 2.6, 3.2, 2.6)[frame]
    core = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(core)
    points = []
    for i in range(10):
        radius = 7.0 if i % 2 == 0 else 3.0
        angle = -math.pi / 2 + i * math.pi / 5
        points.append((7.5 + radius * math.cos(angle), 8 + radius * math.sin(angle)))
    draw.polygon(points, fill=(255, 170, 60))
    draw.ellipse([6, 6, 9, 9], fill=(255, 230, 150))
    halo = core.filter(ImageFilter.GaussianBlur(glow_size))
    halo.putalpha(halo.getchannel("A").point(lambda a: min(255, int(a * 1.8))))
    return Image.alpha_composite(halo, core)


def items():
    """Item sheet: 4 columns by 2 rows: the shining pearl, then the glowing sea star."""
    sheet = Image.new("RGBA", (4 * TILE, 2 * TILE), (0, 0, 0, 0))
    for frame in range(4):
        sheet.paste(pearl(frame), (frame * TILE, 0))
        sheet.paste(star(frame), (frame * TILE, TILE))
    return sheet


def write_wav(name, samples, rate=RATE):
    """Writes mono 16-bit PCM."""
    with wave.open(os.path.join(SOUNDS, name), "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(rate)
        out.writeframes(b"".join(struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32000)) for s in samples))


def note(frequency, seconds, shape="sine", decay=3.0, volume=0.7, attack=0.004, duty=0.5):
    """A tone of one frequency: sine, square (with a duty cycle), triangle or noise, with an attack and a decay."""
    rng = random.Random(int(frequency * 1000) + int(seconds * 1000))
    count = int(seconds * RATE)
    phase, samples = 0.0, []
    for i in range(count):
        t = i / count
        phase = (phase + frequency / RATE) % 1.0
        if shape == "square":
            value = 1.0 if phase < duty else -1.0
        elif shape == "triangle":
            value = 4.0 * abs(phase - 0.5) - 1.0
        elif shape == "noise":
            value = rng.uniform(-1.0, 1.0)
        else:
            value = math.sin(2 * math.pi * phase)
        envelope = min(1.0, i / (attack * RATE)) * math.exp(-decay * t)
        samples.append(value * envelope * volume)
    return samples


def sweep(start, end, seconds, shape="sine", decay=3.0, volume=0.7, wobble=0.0):
    """A pitch sweep from start to end Hz, with an optional wobble of the pitch."""
    count = int(seconds * RATE)
    phase, samples = 0.0, []
    for i in range(count):
        t = i / count
        frequency = (start + (end - start) * t) * (1.0 + wobble * math.sin(2 * math.pi * 9 * t))
        phase = (phase + frequency / RATE) % 1.0
        value = (1.0 if phase < 0.5 else -1.0) * 0.5 if shape == "square" else math.sin(2 * math.pi * phase)
        samples.append(value * min(1.0, i / (0.003 * RATE)) * math.exp(-decay * t) * volume)
    return samples


def mix(*tracks):
    """Adds tracks starting at given times: each argument is (start seconds, samples)."""
    length = max(int(start * RATE) + len(samples) for start, samples in tracks)
    out = [0.0] * length
    for start, samples in tracks:
        offset = int(start * RATE)
        for i, value in enumerate(samples):
            out[offset + i] += value
    return out


def melody(notes, step, shape="square", decay=4.0, volume=0.4, duty=0.5):
    """A sequence of (semitone from A4 or None, steps) played on a shape."""
    tracks, time = [], 0.0
    for semitone, steps in notes:
        if semitone is not None:
            frequency = 440.0 * 2 ** (semitone / 12)
            tracks.append((time, note(frequency, step * steps * 0.95, shape, decay, volume, duty=duty)))
        time += step * steps
    return tracks


def sounds():
    """Effects: pearl (two pitches), sea star, gulp, caught, start, clear and menu."""
    write_wav("pearl.wav", sweep(880, 1250, 0.05, volume=0.45, decay=4.0))
    write_wav("pearl2.wav", sweep(700, 1000, 0.05, volume=0.45, decay=4.0))
    write_wav("star.wav", mix(*melody([(3, 1), (7, 1), (10, 1), (15, 2)], 0.06, "triangle", 2.5, 0.6)))
    write_wav("gulp.wav", mix((0.0, sweep(520, 110, 0.28, "square", 3.0, 0.5)),
                              (0.08, sweep(300, 600, 0.12, "sine", 4.0, 0.4))))
    write_wav("caught.wav", mix((0.0, sweep(900, 120, 1.1, "square", 1.6, 0.5, wobble=0.06)),
                                (0.15, note(0, 0.8, "noise", 5.0, 0.12))))
    start = [(5, 1), (8, 1), (12, 1), (8, 1), (5, 1), (12, 1), (17, 2), (15, 1), (12, 1), (10, 1), (8, 1),
             (12, 4)]
    bass = [(-19, 2), (-24, 2), (-16, 2), (-19, 2), (-14, 4), (-19, 4)]
    write_wav("start.wav", mix(*melody(start, 0.11, "square", 3.0, 0.32, duty=0.25),
                               *melody(bass, 0.11, "triangle", 1.5, 0.5)))
    clear = [(12, 1), (16, 1), (19, 1), (24, 3), (19, 1), (24, 4)]
    write_wav("clear.wav", mix(*melody(clear, 0.1, "square", 2.5, 0.32, duty=0.25),
                               *melody([(0, 3), (4, 3), (7, 6)], 0.1, "triangle", 1.2, 0.5)))
    write_wav("menu.wav", sweep(1300, 1500, 0.035, volume=0.35, decay=5.0))


def music():
    """A tense loop at 140 beats per minute in D minor: driving bass, arpeggios, a lead in the second half and drums.
    16 bars, Dm Bb C A twice per 8 bars; written to WAV, then encoded to OGG Vorbis by ffmpeg."""
    beat = 60.0 / 140.0
    eighth = beat / 2
    bars = 16
    total = int(bars * 4 * beat * RATE)
    out = [0.0] * total
    roots = [-7, -11, -9, -12]
    thirds = [3, 4, 4, 4]

    def add(start, samples):
        offset = int(start * RATE)
        for i, value in enumerate(samples):
            if offset + i < total:
                out[offset + i] += value

    lead = [(17, 2), (15, 1), (12, 1), (10, 2), (12, 2), (15, 3), (17, 1), (19, 2), (17, 2),
            (15, 2), (12, 1), (10, 1), (12, 2), (8, 2), (10, 3), (12, 1), (15, 4)]
    for bar in range(bars):
        chord = (bar // 2) % 4
        root = roots[chord]
        bar_start = bar * 4 * beat
        for i in range(8):
            semitone = root - 12 + (12 if i % 4 == 3 else 0)
            add(bar_start + i * eighth, note(440.0 * 2 ** (semitone / 12), eighth * 0.9, "square", 5.0, 0.22,
                                             duty=0.3))
            arp = (0, thirds[chord], 7, 12)[i % 4]
            add(bar_start + i * eighth, note(440.0 * 2 ** ((root + 12 + arp) / 12), eighth * 0.8, "triangle",
                                             6.0, 0.10))
        for i in range(4):
            if i % 2 == 0:
                add(bar_start + i * beat, sweep(140, 45, 0.16, "sine", 6.0, 0.55))
            else:
                add(bar_start + i * beat, note(0, 0.12, "noise", 9.0, 0.16))
        for i in range(8):
            add(bar_start + i * eighth, note(0, 0.03, "noise", 12.0, 0.05 if i % 2 else 0.08))
    time = 8 * 4 * beat
    for repeat in range(2):
        for semitone, steps in lead:
            add(time, note(440.0 * 2 ** (semitone / 12), eighth * steps * 0.92, "square", 2.0, 0.13, duty=0.25))
            time += eighth * steps
        time = 8 * 4 * beat + 16 * beat * (repeat + 1)
    peak = max(abs(value) for value in out)
    out = [value / peak * 0.9 for value in out]
    temporary = os.path.join(SOUNDS, "music-source.wav")
    write_wav("music-source.wav", out)
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", temporary, "-c:a", "libvorbis", "-q:a", "3",
                    "-bitexact", "-map_metadata", "-1", os.path.join(SOUNDS, "music.ogg")], check=True)
    os.remove(temporary)


def main():
    os.makedirs(IMAGES, exist_ok=True)
    os.makedirs(SOUNDS, exist_ok=True)
    font().save(os.path.join(IMAGES, "font.png"))
    background().convert("RGB").save(os.path.join(IMAGES, "background.png"))
    ray().save(os.path.join(IMAGES, "ray.png"))
    bubbles().save(os.path.join(IMAGES, "bubbles.png"))
    floor().save(os.path.join(IMAGES, "floor.png"))
    walls().save(os.path.join(IMAGES, "walls.png"))
    puffs().save(os.path.join(IMAGES, "puffs.png"))
    jellies().save(os.path.join(IMAGES, "jellies.png"))
    items().save(os.path.join(IMAGES, "items.png"))
    Image.new("RGBA", (4, 4), (255, 255, 255, 255)).save(os.path.join(IMAGES, "white.png"))
    sounds()
    music()
    return 0


if __name__ == "__main__":
    sys.exit(main())
