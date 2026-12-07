#!/usr/bin/env python3
"""Writes the files of the example AsepriteExample (ADR-0241): a slime of four trimmed frames packed in one PNG image,
its data file in the layout Aseprite 1.3 exports (hash form), and the array form of the same data for the tests.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-aseprite-assets.py

Deterministic: the same files on every run. Standard library only. The files are drawn and written by this script,
not exported by Aseprite: the data files follow the layout of an Aseprite 1.3 export (Export Sprite Sheet, packed,
trim cels, JSON data with tags and slices), so that the example reads what a game reads.
"""
import os
import struct
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
FOLDER = os.path.join("com", "b3dgs", "lionengine", "examples", "graphics", "aseprite")
MAIN = os.path.join(HERE, "..", "main", "resources", FOLDER)
TEST = os.path.join(HERE, "..", "test", "resources", FOLDER)
IMAGE = "slime.png"
FRAME = 16
# Each frame: visible rectangle in the full frame (left, top, width, height), its place in the image (left, top), and
# its duration in milliseconds: resting, squashed, stretched, in the air.
FRAMES = [
    ((2, 8, 12, 8), (0, 0), 200),
    ((1, 10, 14, 6), (12, 0), 100),
    ((4, 4, 8, 12), (0, 8), 100),
    ((3, 0, 10, 10), (8, 8), 150),
]
WIDTH = 26
HEIGHT = 20
# name, from, to, direction, repeat (None: endless)
TAGS = [
    ("idle", 0, 1, "pingpong", None),
    ("hop", 1, 3, "pingpong", 2),
]
BODY = (91, 200, 91, 255)
OUTLINE = (32, 96, 48, 255)
EYE = (16, 24, 32, 255)


def inside(x, y, width, height):
    """Tells whether a pixel center lies in the ellipse filling a rectangle."""
    dx = (x + 0.5 - width / 2.0) / (width / 2.0)
    dy = (y + 0.5 - height / 2.0) / (height / 2.0)
    return dx * dx + dy * dy <= 1.0


def blob(width, height):
    """Returns the pixels of a slime filling a rectangle: an outlined ellipse with two eyes."""
    pixels = [[(0, 0, 0, 0)] * width for _ in range(height)]
    for y in range(height):
        for x in range(width):
            if inside(x, y, width, height):
                edge = any(not (0 <= x + dx < width and 0 <= y + dy < height and inside(x + dx, y + dy, width, height))
                           for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                pixels[y][x] = OUTLINE if edge else BODY
    eye_y = height // 3
    for eye_x in (width // 3, width - 1 - width // 3):
        pixels[eye_y][eye_x] = EYE
    return pixels


def png(width, height, rows):
    """Encodes RGBA rows as a PNG file."""
    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    raw = b"".join(b"\x00" + bytes(channel for pixel in row for channel in pixel) for row in rows)
    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(raw, 9))
            + chunk(b"IEND", b""))


def image():
    """Returns the packed image: the visible part of each frame at its place."""
    rows = [[(0, 0, 0, 0)] * WIDTH for _ in range(HEIGHT)]
    for (left, top, width, height), (x, y), _ in FRAMES:
        pixels = blob(width, height)
        for row in range(height):
            for column in range(width):
                rows[y + row][x + column] = pixels[row][column]
    return png(WIDTH, HEIGHT, rows)


def rectangle(name, x, y, width, height):
    return '"%s": { "x": %d, "y": %d, "w": %d, "h": %d }' % (name, x, y, width, height)


def frame(index, array):
    (left, top, width, height), (x, y), duration = FRAMES[index]
    name = '"slime %d.aseprite"' % index
    trimmed = "false" if (width, height) == (FRAME, FRAME) else "true"
    head = '   {\n    "filename": %s,\n' % name if array else '   %s: {\n' % name
    return (head
            + '    %s,\n' % rectangle("frame", x, y, width, height)
            + '    "rotated": false,\n'
            + '    "trimmed": %s,\n' % trimmed
            + '    %s,\n' % rectangle("spriteSourceSize", left, top, width, height)
            + '    "sourceSize": { "w": %d, "h": %d },\n' % (FRAME, FRAME)
            + '    "duration": %d\n' % duration
            + '   }')


def data(array):
    """Returns the data file in the layout of an Aseprite 1.3 export."""
    frames = ",\n".join(frame(i, array) for i in range(len(FRAMES)))
    tags = []
    for name, first, last, direction, repeat in TAGS:
        count = '"repeat": "%d", ' % repeat if repeat else ""
        tags.append('   { "name": "%s", "from": %d, "to": %d, "direction": "%s", %s"color": "#000000ff" }'
                    % (name, first, last, direction, count))
    open_frames, close_frames = ("[", "]") if array else ("{", "}")
    return ('{ "frames": %s\n%s\n %s,\n' % (open_frames, frames, close_frames)
            + ' "meta": {\n'
            + '  "app": "lionengine-examples/src/assets/generate-aseprite-assets.py",\n'
            + '  "version": "1",\n'
            + '  "image": "%s",\n' % IMAGE
            + '  "format": "RGBA8888",\n'
            + '  "size": { "w": %d, "h": %d },\n' % (WIDTH, HEIGHT)
            + '  "scale": "1",\n'
            + '  "frameTags": [\n' + ",\n".join(tags) + '\n  ],\n'
            + '  "layers": [\n   { "name": "Slime", "opacity": 255, "blendMode": "normal" }\n  ],\n'
            + '  "slices": [\n'
            + '   { "name": "feet", "color": "#0000ffff", "keys": [{ "frame": 0, '
            + '"bounds": {"x": 4, "y": 12, "w": 8, "h": 4 }, "pivot": {"x": 4, "y": 4 } }] }\n'
            + '  ]\n'
            + ' }\n'
            + '}\n')


def write(folder, name, content):
    os.makedirs(folder, exist_ok=True)
    mode = "wb" if isinstance(content, bytes) else "w"
    with open(os.path.join(folder, name), mode, **({} if mode == "wb" else {"encoding": "utf-8", "newline": "\n"})) as file:
        file.write(content)


def main():
    write(MAIN, IMAGE, image())
    write(MAIN, "slime.json", data(False))
    write(TEST, "slime-array.json", data(True))


if __name__ == "__main__":
    main()
