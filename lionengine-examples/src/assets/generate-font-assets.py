#!/usr/bin/env python3
"""Writes the proportional font of the example ProportionalFontExample (ADR-0195 decision 9): its page image and its
BMFont text file.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-font-assets.py

Deterministic: the same files on every run. Needs Pillow (13.0.0 used). Everything is drawn by this script, no AI
model and no third-party material: the 95 printable ASCII characters (32 to 126), typed below as pixel rows, 1 to 5
pixels wide and 7 pixels high above the base line, 2 more below it for g, j, p, q and y; the 26 accented capitals and
inverted marks of the six languages of the showcase (the characters of GameText.CHARACTERS after the ASCII ones),
made from their capital with a mark of 2 rows above it (yoffset -1) or a cedilla of 2 rows below it; line height 10,
base 8, each advance the glyph width plus 1, the kerning pairs AV, VA and To at -1; packed on a 128 by 64 page. The files are
packaged with the classes of lionengine-examples, under the folder graphics/fonts, served as fonts/proportional.fnt
and fonts/proportional.png.
"""
import os

from PIL import Image

FONTS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "main", "resources", "com", "b3dgs",
                     "lionengine", "examples", "graphics", "fonts")
NAME = "proportional"

CLEAR = (0, 0, 0, 0)
WHITE = (255, 255, 255, 255)
PAGE_WIDTH = 128
PAGE_HEIGHT = 64
LINE_HEIGHT = 10
BASE = 8
ABOVE = 7
SPACING = 1
KERNING = [("A", "V", -1), ("V", "A", -1), ("T", "o", -1)]

GLYPHS = {
    " ": ["...", "...", "...", "...", "...", "...", "..."],
    "!": ["#", "#", "#", "#", "#", ".", "#"],
    "\"": ["#.#", "#.#", "...", "...", "...", "...", "..."],
    "#": [".#.#.", ".#.#.", "#####", ".#.#.", "#####", ".#.#.", ".#.#."],
    "$": ["..#..", ".####", "#.#..", ".###.", "..#.#", "####.", "..#.."],
    "%": ["##..#", "##..#", "...#.", "..#..", ".#...", "#..##", "#..##"],
    "&": [".##..", "#..#.", "#.#..", ".#...", "#.#.#", "#..#.", ".##.#"],
    "'": ["#", "#", ".", ".", ".", ".", "."],
    "(": [".#", "#.", "#.", "#.", "#.", "#.", ".#"],
    ")": ["#.", ".#", ".#", ".#", ".#", ".#", "#."],
    "*": [".....", "..#..", "#.#.#", ".###.", "#.#.#", "..#..", "....."],
    "+": [".....", "..#..", "..#..", "#####", "..#..", "..#..", "....."],
    ",": ["..", "..", "..", "..", "..", ".#", "#."],
    "-": ["....", "....", "....", "####", "....", "....", "...."],
    ".": [".", ".", ".", ".", ".", ".", "#"],
    "/": ["....#", "....#", "...#.", "..#..", ".#...", "#....", "#...."],
    "0": [".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###."],
    "1": [".#.", "##.", ".#.", ".#.", ".#.", ".#.", "###"],
    "2": [".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"],
    "3": ["#####", "...#.", "..#..", "...#.", "....#", "#...#", ".###."],
    "4": ["...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."],
    "5": ["#####", "#....", "####.", "....#", "....#", "#...#", ".###."],
    "6": ["..##.", ".#...", "#....", "####.", "#...#", "#...#", ".###."],
    "7": ["#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."],
    "8": [".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."],
    "9": [".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##.."],
    ":": [".", ".", "#", ".", ".", ".", "#"],
    ";": ["..", "..", ".#", "..", "..", ".#", "#."],
    "<": ["....", "...#", "..#.", ".#..", "..#.", "...#", "...."],
    "=": ["....", "....", "####", "....", "####", "....", "...."],
    ">": ["....", "#...", ".#..", "..#.", ".#..", "#...", "...."],
    "?": [".###.", "#...#", "....#", "...#.", "..#..", ".....", "..#.."],
    "@": [".###.", "#...#", "#.###", "#.#.#", "#.###", "#....", ".###."],
    "A": [".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "B": ["####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."],
    "C": [".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."],
    "D": ["####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."],
    "E": ["#####", "#....", "#....", "####.", "#....", "#....", "#####"],
    "F": ["#####", "#....", "#....", "####.", "#....", "#....", "#...."],
    "G": [".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".####"],
    "H": ["#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "I": ["###", ".#.", ".#.", ".#.", ".#.", ".#.", "###"],
    "J": ["..###", "...#.", "...#.", "...#.", "...#.", "#..#.", ".##.."],
    "K": ["#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"],
    "L": ["#....", "#....", "#....", "#....", "#....", "#....", "#####"],
    "M": ["#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"],
    "N": ["#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"],
    "O": [".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "P": ["####.", "#...#", "#...#", "####.", "#....", "#....", "#...."],
    "Q": [".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#"],
    "R": ["####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"],
    "S": [".####", "#....", "#....", ".###.", "....#", "....#", "####."],
    "T": ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."],
    "U": ["#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "V": ["#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."],
    "W": ["#...#", "#...#", "#...#", "#.#.#", "#.#.#", "#.#.#", ".#.#."],
    "X": ["#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#"],
    "Y": ["#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#.."],
    "Z": ["#####", "....#", "...#.", "..#..", ".#...", "#....", "#####"],
    "[": ["##", "#.", "#.", "#.", "#.", "#.", "##"],
    "\\": ["#....", "#....", ".#...", "..#..", "...#.", "....#", "....#"],
    "]": ["##", ".#", ".#", ".#", ".#", ".#", "##"],
    "^": ["..#..", ".#.#.", "#...#", ".....", ".....", ".....", "....."],
    "_": [".....", ".....", ".....", ".....", ".....", ".....", "#####"],
    "`": ["#.", ".#", "..", "..", "..", "..", ".."],
    "a": ["....", "....", ".##.", "...#", ".###", "#..#", ".###"],
    "b": ["#...", "#...", "###.", "#..#", "#..#", "#..#", "###."],
    "c": ["....", "....", ".###", "#...", "#...", "#...", ".###"],
    "d": ["...#", "...#", ".###", "#..#", "#..#", "#..#", ".###"],
    "e": ["....", "....", ".##.", "#..#", "####", "#...", ".###"],
    "f": [".##", "#..", "###", "#..", "#..", "#..", "#.."],
    "g": ["....", "....", ".###", "#..#", "#..#", "#..#", ".###", "...#", ".##."],
    "h": ["#...", "#...", "###.", "#..#", "#..#", "#..#", "#..#"],
    "i": ["#", ".", "#", "#", "#", "#", "#"],
    "j": [".#", "..", ".#", ".#", ".#", ".#", ".#", ".#", "#."],
    "k": ["#...", "#...", "#..#", "#.#.", "##..", "#.#.", "#..#"],
    "l": ["#", "#", "#", "#", "#", "#", "#"],
    "m": [".....", ".....", "####.", "#.#.#", "#.#.#", "#.#.#", "#.#.#"],
    "n": ["....", "....", "###.", "#..#", "#..#", "#..#", "#..#"],
    "o": ["....", "....", ".##.", "#..#", "#..#", "#..#", ".##."],
    "p": ["....", "....", "###.", "#..#", "#..#", "#..#", "###.", "#...", "#..."],
    "q": ["....", "....", ".###", "#..#", "#..#", "#..#", ".###", "...#", "...#"],
    "r": ["...", "...", "#.#", "##.", "#..", "#..", "#.."],
    "s": ["....", "....", ".###", "#...", ".##.", "...#", "###."],
    "t": [".#.", ".#.", "###", ".#.", ".#.", ".#.", "..#"],
    "u": ["....", "....", "#..#", "#..#", "#..#", "#..#", ".###"],
    "v": [".....", ".....", "#...#", "#...#", ".#.#.", ".#.#.", "..#.."],
    "w": [".....", ".....", "#...#", "#.#.#", "#.#.#", "#.#.#", ".#.#."],
    "x": ["....", "....", "#..#", "#..#", ".##.", "#..#", "#..#"],
    "y": ["....", "....", "#..#", "#..#", "#..#", "#..#", ".###", "...#", ".##."],
    "z": ["....", "....", "####", "...#", "..#.", ".#..", "####"],
    "{": ["..#", ".#.", ".#.", "#..", ".#.", ".#.", "..#"],
    "|": ["#", "#", "#", "#", "#", "#", "#"],
    "}": ["#..", ".#.", ".#.", "..#", ".#.", ".#.", "#.."],
    "~": [".....", ".....", ".#...", "#.#.#", "...#.", ".....", "....."],
}

MARK = 2
MARKS = {
    "`": {5: ["..#..", ".#..."], 3: [".#.", "#.."]},
    "'": {5: ["...#.", "..#.."], 3: ["..#", ".#."]},
    "^": {5: ["..#..", ".#.#."], 3: [".#.", "#.#"]},
    '"': {5: [".....", ".#.#."], 3: ["...", "#.#"]},
    "~": {5: [".##.#", "#.##."], 3: [".##", "#.."]},
}
# Accented capitals: the character, its capital and its mark.
ACCENTED = {
    "À": ("A", "`"), "Á": ("A", "'"), "Â": ("A", "^"), "Ã": ("A", "~"), "Ä": ("A", '"'),
    "È": ("E", "`"), "É": ("E", "'"), "Ê": ("E", "^"), "Ë": ("E", '"'),
    "Ì": ("I", "`"), "Í": ("I", "'"), "Î": ("I", "^"), "Ï": ("I", '"'),
    "Ñ": ("N", "~"),
    "Ò": ("O", "`"), "Ó": ("O", "'"), "Ô": ("O", "^"), "Õ": ("O", "~"), "Ö": ("O", '"'),
    "Ù": ("U", "`"), "Ú": ("U", "'"), "Û": ("U", "^"), "Ü": ("U", '"'),
}
CEDILLA = ["..#..", ".##.."]
# Offset of the glyphs with a mark above them: the mark rows sit above the first row of a capital.
MARKED_OFFSET = BASE - ABOVE - MARK


def build():
    """Adds the accented capitals and the inverted marks to the ASCII glyphs."""
    for character, (capital, mark) in ACCENTED.items():
        rows = GLYPHS[capital]
        GLYPHS[character] = MARKS[mark][len(rows[0])] + rows
    GLYPHS["Ç"] = GLYPHS["C"] + CEDILLA
    GLYPHS["\u00a1"] = ["#", ".", "#", "#", "#", "#", "#"]
    GLYPHS["\u00bf"] = ["..#..", ".....", "..#..", ".#...", "#....", "#...#", ".###."]


def offset(character):
    """The vertical offset of a glyph: one row below the line top, two rows less for a mark above the capital."""
    return MARKED_OFFSET if character in ACCENTED else BASE - ABOVE


def check():
    """Every printable ASCII character once, 1 to 5 pixels wide, 7 rows (9 for g, j, p, q, y, the Ç and the capitals
    with a mark), rows of one width, and the 26 accented characters."""
    expected = [chr(code) for code in range(32, 127)] + sorted(ACCENTED) + ["\u00a1", "\u00bf", "Ç"]
    assert sorted(GLYPHS) == sorted(expected)
    for character, rows in GLYPHS.items():
        width = len(rows[0])
        assert 1 <= width <= 5, character
        assert all(len(row) == width for row in rows), character
        tall = character in "gjpqyÇ" or character in ACCENTED
        assert len(rows) == (ABOVE + MARK if tall else ABOVE), character


def pack():
    """Places the glyphs in code order, left to right, one pixel apart, rows one line high."""
    places = {}
    x = 0
    y = 0
    for character in sorted(GLYPHS):
        width = len(GLYPHS[character][0])
        if x + width > PAGE_WIDTH:
            x = 0
            y += LINE_HEIGHT
        places[character] = (x, y)
        x += width + SPACING
    assert y + LINE_HEIGHT <= PAGE_HEIGHT
    return places


def page(places):
    """The page image: white glyphs on a clear background."""
    image = Image.new("RGBA", (PAGE_WIDTH, PAGE_HEIGHT), CLEAR)
    pixels = image.load()
    for character, (left, top) in places.items():
        for y, row in enumerate(GLYPHS[character]):
            for x, cell in enumerate(row):
                if cell == "#":
                    pixels[left + x, top + y] = WHITE
    return image


def font(places):
    """The BMFont text file of the page."""
    lines = [
        f'info face="{NAME}" size={LINE_HEIGHT} bold=0 italic=0 charset="" unicode=1 stretchH=100 smooth=0 aa=1 '
        f'padding=0,0,0,0 spacing={SPACING},{SPACING} outline=0',
        f"common lineHeight={LINE_HEIGHT} base={BASE} scaleW={PAGE_WIDTH} scaleH={PAGE_HEIGHT} pages=1 packed=0 "
        "alphaChnl=0 redChnl=4 greenChnl=4 blueChnl=4",
        f'page id=0 file="{NAME}.png"',
        f"chars count={len(places)}",
    ]
    for character, (x, y) in places.items():
        rows = GLYPHS[character]
        width = len(rows[0])
        lines.append(f"char id={ord(character):<4} x={x:<5} y={y:<5} width={width:<5} height={len(rows):<5} "
                     f"xoffset=0     yoffset={offset(character):<5} xadvance={width + SPACING:<5} page=0  chnl=15")
    lines.append(f"kernings count={len(KERNING)}")
    for first, second, amount in KERNING:
        lines.append(f"kerning first={ord(first):<4} second={ord(second):<4} amount={amount}")
    return "\n".join(lines) + "\n"


if __name__ == "__main__":
    build()
    check()
    os.makedirs(FONTS, exist_ok=True)
    places = pack()
    page(places).save(os.path.join(FONTS, NAME + ".png"), "PNG", optimize=False)
    with open(os.path.join(FONTS, NAME + ".fnt"), "w", encoding="utf-8", newline="\n") as output:
        output.write(font(places))
