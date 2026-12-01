#!/usr/bin/env python3
"""Writes the assets of the device tests AssetProviderTest and BitmapFactoryDecoderTest (ADR-0116).

Usage (from the repository root): python3 -I android/verification/src/androidTest/generate-test-assets.py

Deterministic: the same files on every run. Needs Pillow with JPEG and WebP support (13.0.0 used). The expected
pixels of the tests are the colors below; the lossy files (JPEG, lossy WebP) are flat blocks aligned on the blocks of
their codecs, so a decoder gives them within a few units per channel, which this script checks with Pillow.
"""
import os
import struct
import sys

from PIL import Image

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "assets")

# Colors of the images, (red, green, blue, alpha); the device tests use the same values.
RED = (224, 48, 32, 255)
BLUE = (32, 64, 224, 255)
GREEN = (48, 200, 64, 255)
WHITE = (255, 255, 255, 255)
BLACK = (0, 0, 0, 255)
YELLOW = (240, 220, 40, 255)
CLEAR = (0, 0, 0, 0)
HALF_RED = (255, 0, 0, 128)
# Tolerance of the lossy files, per channel.
TOLERANCE = 8


def write(path, data):
    full = os.path.join(ASSETS, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "wb") as handle:
        handle.write(data)


def provider_files():
    """The content of ResourceProviderContract, under the root folder "provider", and one file outside it."""
    write("provider/root.bin", bytes(range(256)))
    write("provider/dir/sub/nested.txt", "Nested text, UTF-8: é".encode("utf-8"))
    write("provider/dir/empty.bin", b"")
    write("provider/dir/Case.bin", bytes([1, 2, 3]))
    write("outside.bin", b"outside")


def blocks(left, right):
    """A 32 by 16 image: a 16 by 16 block of each color."""
    image = Image.new("RGB", (32, 16))
    for y in range(16):
        for x in range(32):
            image.putpixel((x, y), (left if x < 16 else right)[:3])
    return image


def check_close(path, expected):
    """Checks that Pillow decodes the centers of the blocks within the tolerance."""
    decoded = Image.open(os.path.join(ASSETS, path)).convert("RGBA")
    for (x, y), color in expected.items():
        actual = decoded.getpixel((x, y))
        if any(abs(a - e) > TOLERANCE for a, e in zip(actual, color)):
            sys.exit(f"{path}: pixel {x},{y} is {actual}, expected {color}")


def check_exact(path, pixels, frame=0):
    """Checks that Pillow decodes exactly the given pixels."""
    decoded = Image.open(os.path.join(ASSETS, path))
    decoded.seek(frame)
    decoded = decoded.convert("RGBA")
    for y, row in enumerate(pixels):
        for x, color in enumerate(row):
            actual = decoded.getpixel((x, y))
            if actual != color and not (color[3] == 0 and actual[3] == 0):
                sys.exit(f"{path}: pixel {x},{y} is {actual}, expected {color}")


def image_files():
    os.makedirs(os.path.join(ASSETS, "images"), exist_ok=True)
    centers = {(8, 8): RED, (24, 8): BLUE}

    # JPEG, 4:4:4, quality 95.
    blocks(RED, BLUE).save(os.path.join(ASSETS, "images/blocks.jpg"), "JPEG", quality=95, subsampling=0)
    check_close("images/blocks.jpg", centers)

    # Lossy WebP (4:2:0 macroblocks of 16 by 16 pixels).
    blocks(RED, BLUE).save(os.path.join(ASSETS, "images/blocks.webp"), "WEBP", quality=90, method=6)
    check_close("images/blocks.webp", centers)

    # Lossless WebP with alpha: opaque, translucent and transparent pixels, kept exactly.
    lossless = [[RED, GREEN, HALF_RED, CLEAR], [BLUE, WHITE, BLACK, YELLOW]]
    image = Image.new("RGBA", (4, 2))
    for y, row in enumerate(lossless):
        for x, color in enumerate(row):
            image.putpixel((x, y), color)
    image.save(os.path.join(ASSETS, "images/alpha.webp"), "WEBP", lossless=True, exact=True)
    check_exact("images/alpha.webp", lossless)

    # BMP, 24 bits, 3 by 2 pixels: an odd width, so its rows are padded.
    bmp = [[RED, GREEN, BLUE], [WHITE, BLACK, YELLOW]]
    image = Image.new("RGB", (3, 2))
    for y, row in enumerate(bmp):
        for x, color in enumerate(row):
            image.putpixel((x, y), color[:3])
    image.save(os.path.join(ASSETS, "images/colors.bmp"), "BMP")
    check_exact("images/colors.bmp", bmp)

    # Animated GIF, 4 by 2 pixels, two frames; the palette index 0 is transparent (black in the palette).
    palette = [CLEAR, RED, GREEN, BLUE, WHITE, BLACK, YELLOW]
    first = [[1, 2, 3, 0], [4, 5, 6, 0]]
    second = [[6, 6, 6, 6], [6, 6, 6, 6]]
    frames = []
    for indexes in (first, second):
        frame = Image.new("P", (4, 2))
        frame.putpalette([channel for color in palette for channel in color[:3]])
        for y, row in enumerate(indexes):
            for x, index in enumerate(row):
                frame.putpixel((x, y), index)
        frames.append(frame)
    frames[0].save(os.path.join(ASSETS, "images/animated.gif"), "GIF", save_all=True, append_images=frames[1:],
                   duration=100, loop=0, transparency=0, disposal=1, optimize=False)
    check_exact("images/animated.gif", [[palette[i] for i in row] for row in first])

    # JPEG whose header declares 60,000 by 60,000 pixels (3.6 billion): refused from the bounds.
    data = bytearray(open(os.path.join(ASSETS, "images/blocks.jpg"), "rb").read())
    sof = data.index(b"\xff\xc0")
    struct.pack_into(">HH", data, sof + 5, 60000, 60000)
    write("images/huge.jpg", bytes(data))

    # BMP whose header declares 1,000,001 by 1 pixels and holds no pixel: refused from the bounds.
    width = 1000001
    row = (width * 3 + 3) // 4 * 4
    header = struct.pack("<2sIHHI", b"BM", 54 + row, 0, 0, 54)
    info = struct.pack("<IiiHHIIiiII", 40, width, 1, 1, 24, 0, row, 2835, 2835, 0, 0)
    write("images/wide.bmp", header + info)


if __name__ == "__main__":
    provider_files()
    image_files()
    print(f"Assets written to {ASSETS}")
