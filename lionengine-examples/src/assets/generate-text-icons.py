#!/usr/bin/env python3
"""Writes the pictures drawn in a text by the example ScriptTextExample (ADR-0608): fonts/icons.png.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-text-icons.py

Deterministic: the same file on every run. Needs Pillow (13.0.0 used). Everything is drawn by this script, no AI model
and no third-party material: four cells of 14 by 14 pixels, the buttons A and X of a gamepad, a heart and a smiling
face, drawn eight times larger then reduced.
"""
import os

from PIL import Image, ImageDraw

FILE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "main", "resources", "com", "b3dgs", "lionengine",
                    "examples", "graphics", "fonts", "icons.png")
CELL = 14
SCALE = 8
WHITE = (255, 255, 255, 255)
RED = (229, 57, 83, 255)
DARK = (60, 40, 0, 255)


def place(cell, *points):
    """Returns points of a cell, x then y in pixels of the cell, in pixels of the large image."""
    return [(value + (cell * CELL if rank % 2 == 0 else 0)) * SCALE for rank, value in enumerate(points)]


def draw_button(draw, cell, color, strokes):
    """Draws a round button with the strokes of its letter."""
    draw.ellipse(place(cell, 1, 1, 13, 13), fill=color, outline=WHITE, width=SCALE)
    for stroke in strokes:
        draw.line(place(cell, *stroke), fill=WHITE, width=round(1.3 * SCALE))


def main():
    """Writes the image."""
    image = Image.new("RGBA", (4 * CELL * SCALE, CELL * SCALE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw_button(draw, 0, (46, 160, 67, 255), [(4.6, 10, 7, 4, 9.4, 10), (5.4, 8.2, 8.6, 8.2)])
    draw_button(draw, 1, (37, 99, 235, 255), [(4.8, 4.6, 9.2, 9.4), (9.2, 4.6, 4.8, 9.4)])
    draw.ellipse(place(2, 1, 2, 7.4, 8.4), fill=RED)
    draw.ellipse(place(2, 6.6, 2, 13, 8.4), fill=RED)
    draw.polygon(place(2, 1.7, 7, 12.3, 7, 7, 12.6), fill=RED)
    draw.ellipse(place(3, 1, 1, 13, 13), fill=(255, 204, 51, 255))
    draw.ellipse(place(3, 4, 4.4, 5.6, 6.6), fill=DARK)
    draw.ellipse(place(3, 8.4, 4.4, 10, 6.6), fill=DARK)
    draw.arc(place(3, 3.6, 4, 10.4, 10.6), 25, 155, fill=DARK, width=SCALE)
    image.resize((4 * CELL, CELL), Image.LANCZOS).save(FILE, optimize=True)


if __name__ == "__main__":
    main()
