#!/usr/bin/env python3
"""Writes the proportional font of the example ProportionalFontExample (ADR-0195 decision 9): its page image and its
BMFont text file.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-font-assets.py

Deterministic: the same files on every run. Needs Pillow (13.0.0 used). Everything is drawn by this script, no AI model
and no third-party material: the 95 printable ASCII characters (32 to 126), typed below as pixel rows, 1 to 5 pixels
wide and 7 pixels high above the base line, 2 more below it for g, j, p, q and y; then the 24 accented capitals and the
2 inverted marks of French, Spanish, German, Portuguese and Italian, which the showcase games draw (ADR-0204 decision
5), built from their base glyphs: an accent row and an empty row above the letter squeezed to 5 rows (the accent cut to
the 3 columns of the I, its circumflex on 2 rows), the cedilla one row below the base line, the inverted marks turned
upside down; line height 10, base 8, each advance the glyph width plus 1, the kerning pairs AV, VA and To at -1; packed
on a 128 by 64 page. The files are packaged with the classes of lionengine-examples, under the folder graphics/fonts,
served as fonts/proportional.fnt and fonts/proportional.png.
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

# The printable ASCII characters, in code order.
ASCII = [chr(code) for code in range(32, 127)]

# Accent rows of the accented capitals, 5 pixels wide; the I takes their 3 middle columns.
ACCENTS = {
    "acute": "...#.",
    "grave": ".#...",
    "circumflex": ".###.",
    "diaeresis": ".#.#.",
    "tilde": ".##.#",
}
# The accented capitals and the inverted marks of French, Spanish, German, Portuguese and Italian (ADR-0204 decision 5):
# the character, its base glyph and its mark, in the order of GameText.CHARACTERS of the showcase.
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
    """Drops one row of a glyph: the first one equal to the next, else the second one."""
    for index in range(len(rows) - 1):
        if rows[index] == rows[index + 1]:
            return rows[:index] + rows[index + 1:]
    return rows[:1] + rows[2:]


def accented(base, mark):
    """The rows of an accented capital or an inverted mark, from its base glyph."""
    rows = GLYPHS[base]
    if mark == "inverted":
        return [row[::-1] for row in reversed(rows)]
    if mark == "cedilla":
        return rows + ["..#.."]
    body = squeeze(squeeze(rows))
    if len(rows[0]) == 3:
        top = [".#.", "#.#"] if mark == "circumflex" else [ACCENTS[mark][1:4], "..."]
    else:
        top = [ACCENTS[mark], "....."]
    return top + body


for _character, _base, _mark in EXTRA:
    GLYPHS[_character] = accented(_base, _mark)

# Every character of the font, in page order: the printable ASCII characters, then the accented capitals and the
# inverted marks.
CHARACTERS = ASCII + [character for character, _, _ in EXTRA]


def check():
    """Every character once, 1 to 5 pixels wide, 7 rows (8 for the cedilla, 9 for g, j, p, q and y), rows of one
    width."""
    assert sorted(GLYPHS) == sorted(CHARACTERS)
    assert len(set(CHARACTERS)) == len(CHARACTERS)
    for character, rows in GLYPHS.items():
        width = len(rows[0])
        assert 1 <= width <= 5, character
        assert all(len(row) == width for row in rows), character
        expected = ABOVE + 2 if character in "gjpqy" else ABOVE + 1 if character == "\u00c7" else ABOVE
        assert len(rows) == expected, character


def pack():
    """Places the glyphs in page order, left to right, one pixel apart, rows one line high."""
    places = {}
    x = 0
    y = 0
    for character in CHARACTERS:
        rows = GLYPHS[character]
        width = len(rows[0])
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
                     f"xoffset=0     yoffset={BASE - ABOVE:<5} xadvance={width + SPACING:<5} page=0  chnl=15")
    lines.append(f"kernings count={len(KERNING)}")
    for first, second, amount in KERNING:
        lines.append(f"kerning first={ord(first):<4} second={ord(second):<4} amount={amount}")
    return "\n".join(lines) + "\n"


if __name__ == "__main__":
    check()
    os.makedirs(FONTS, exist_ok=True)
    places = pack()
    page(places).save(os.path.join(FONTS, NAME + ".png"), "PNG", optimize=False)
    with open(os.path.join(FONTS, NAME + ".fnt"), "w", encoding="utf-8", newline="\n") as output:
        output.write(font(places))
