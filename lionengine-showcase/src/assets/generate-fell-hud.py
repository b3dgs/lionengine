#!/usr/bin/env python3
"""Generates the heads-up display of the Crimson Fell showcase game, deterministically: the forged frame of the bars,
the arms of the two armies, the marks, the plaque of the clock and the strips that fill the bars.

Usage (from the repository root, Python 3 with Pillow):
    python3 -I lionengine-showcase/src/assets/generate-fell-hud.py [--preview FOLDER]

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/fell/hud/: *.png, the sheet files and
provenance.json. With --preview it also draws each picture enlarged, on a day sky and on a night sky, into a folder
outside the repository. Everything is drawn here, without third-party material and without generative image model.
Nothing reads the clock and every random choice comes from a fixed seed: two runs give the same files.

The pictures, in pixels of the frame of the game (640 by 360):

    frame     276 x 36   the iron of the crimson side, the outer end on the left; the game mirrors it for the azure
                         side. Two slots are open in it, for what is drawn under: the health, 242 x 10 at (30, 4),
                         and the endurance, 214 x 9 at (48, 20). The lamp of the blade fills (30, 17) to (46, 33).
    emblems   30 x 36    the arms of the crimson army and of the azure one, over the outer end of the frame
    marks     16 x 16    see MARKS
    plaque    60 x 46    the board of the clock, hung from the top of the frame of the game
    bars      16 x 24    strips of grey, tinted and stretched by the game: the health (rows 0 to 9), the endurance
                         (rows 10 to 18), plain white (rows 20 to 23)

The parts are lit from the top left by shading.py of the same folder, with the dark outline and the matters of the
soldiers. No picture holds letters or words.
"""
import argparse
import importlib.util
import json
import math
import os
import sys

from PIL import Image, ImageDraw

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
HUD = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "fell", "hud")
DATE = "2026-12-24"

CLEAR = (0, 0, 0, 0)
OUTLINE = (24, 18, 30, 255)
CRIMSON = (184, 34, 44, 255)
AZURE = (44, 100, 200, 255)
IRON = (98, 104, 122, 255)
STEEL = (158, 168, 186, 255)
BLADE = (206, 216, 230, 255)
BRASS = (214, 166, 74, 255)
WOOD = (150, 102, 58, 255)
WOOD_DARK = (112, 74, 44, 255)
BOARD = (70, 52, 44, 255)
LEATHER = (120, 74, 42, 255)
CREAM = (240, 230, 200, 255)
UNLIT = (74, 70, 82, 255)
REFUSED = (226, 58, 48, 255)

FRAME = (276, 36)
HEALTH = (30, 4, 242, 10)
ENDURANCE = (48, 20, 214, 9)
EMBLEM = (30, 36)
MARK = (16, 16)
PLAQUE = (60, 46)
MARKS = ("the blade of a soldier with the endurance of an attack, the same blade without it, the same blade when an "
         "attack was refused, a round to win, a round won by the crimson army and by the azure one, then the shield of "
         "the crimson army from whole to nearly broken (four cells) and that of the azure army (four cells), then the "
         "arrows of a combination: a blow landed up, to the front and down, then the blow to strike in the same order")


def load(name):
    """Loads another script of this folder as a module."""
    spec = importlib.util.spec_from_file_location(name[:-3].replace("-", "_"), os.path.join(HERE, name))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


SHADING = load("shading.py")
DAY = SHADING.Light(glow=(255, 250, 226), dusk=(0.67, 0.66, 0.735), gains=(0.26, 0.50, 0.78))


def canvas(size):
    """A lit canvas."""
    return SHADING.Lit(size[0], size[1], light=DAY, selout=0.45)


def finish(lit):
    """The picture of a canvas, outlined."""
    lit.outline(OUTLINE)
    return lit.image()


def rivets(lit, spots, color=BRASS):
    """Rivets: a lit pixel over a dark one."""
    draw = lit.flat()
    for x, y in spots:
        draw.rectangle((x, y, x + 1, y + 1), DAY.ramp(color, 0))
        draw.point((x, y), DAY.ramp(color, 3))
        draw.point((x + 1, y + 1), DAY.ramp(color, -3))
    lit.commit()


def cut(picture, slot):
    """Opens a slot in a picture, with a dark lip and corners cut."""
    x, y, width, height = slot
    draw = ImageDraw.Draw(picture)
    draw.rectangle((x - 1, y - 1, x + width, y + height), OUTLINE)
    pixels = picture.load()
    for py in range(y, y + height):
        for px in range(x, x + width):
            corner = px in (x, x + width - 1) and py in (y, y + height - 1)
            pixels[px, py] = OUTLINE if corner else CLEAR


def frame():
    """The frame of the two bars: an iron band around each, the lower one shorter, a lamp between the arms and it."""
    lit = canvas(FRAME)
    draw = lit.part(depth=2)
    draw.polygon([(20, 17), (268, 17), (262, 32), (258, 34), (20, 34)], IRON)
    draw = lit.part(depth=2)
    draw.polygon([(20, 1), (271, 1), (274, 4), (274, 12), (270, 16), (20, 16)], IRON)
    lit.grain(97, 0.10, down=2, up=1)
    rivets(lit, [(272, 5), (264, 22), (265, 27)])
    draw = lit.flat()
    for x in (90, 150, 210):
        draw.line((x, 1, x + 6, 1), DAY.ramp(IRON, 3))
        draw.line((x - 20, 33, x - 10, 33), DAY.ramp(IRON, -3))
    picture = finish(lit)
    cut(picture, HEALTH)
    cut(picture, ENDURANCE)
    ImageDraw.Draw(picture).rectangle((30, 17, 45, 32), OUTLINE)
    return picture


def heater(left, top, width, height):
    """The points of a shield, flat on top and pointed below."""
    right, middle = left + width, left + width / 2.0
    points = [(left, top), (right, top), (right, top + height * 0.45)]
    points += [(middle + width / 2.0 * math.cos(math.pi / 2 * i / 6), top + height * (0.45 + 0.55 * math.sin(
        math.pi / 2 * i / 6) ** 1.2)) for i in range(1, 7)]
    points += [(middle - width / 2.0 * math.sin(math.pi / 2 * i / 6), top + height * (0.45 + 0.55 * math.cos(
        math.pi / 2 * i / 6) ** 1.2)) for i in range(1, 7)]
    return points


def emblem(color):
    """The arms of an army: a shield rimmed with steel, a chevron for the crimson army, a diamond for the azure one."""
    lit = canvas(EMBLEM)
    lit.part(depth=3).polygon(heater(1, 1, 27, 33), STEEL)
    lit.commit()
    lit.part(depth=5, cast=0).polygon(heater(4, 4, 21, 26), color)
    lit.commit()
    draw = lit.paint()
    if color == CRIMSON:
        draw.polygon([(14, 9), (21, 17), (21, 22), (15, 15), (14, 15), (8, 22), (8, 17)], CREAM)
    else:
        draw.polygon([(14, 7), (21, 15), (15, 23), (14, 23), (8, 15)], CREAM)
        draw.polygon([(14, 12), (17, 15), (15, 18), (14, 18), (12, 15)], color)
    lit.commit()
    rivets(lit, [(3, 2), (25, 2), (14, 31)])
    return finish(lit)


def blade(color, guard, back):
    """The lamp of the attacks: an upright sword, tilted, in its socket."""
    lit = canvas(MARK)
    lit.part(depth=1).rectangle((0, 0, 15, 15), back)
    draw = lit.flat()
    draw.rectangle((0, 0, 15, 15), outline=OUTLINE)
    for step in range(8):
        x, y = 5 + step, 9 - step
        draw.line((x, y, x + 1, y), color if step < 7 else guard)
        draw.point((x, y - 1), DAY.ramp(color, 2))
    draw.line((3, 7, 8, 12), guard)
    draw.line((4, 7, 8, 11), DAY.ramp(guard, 1))
    draw.line((3, 12, 5, 10), DAY.ramp(guard, -2))
    draw.point((2, 13), guard)
    lit.commit()
    return lit.image()


def pip(color):
    """A round: a small shield, open and dark until it is won."""
    lit = canvas(MARK)
    if color is None:
        lit.part(depth=1).polygon(heater(2, 2, 11, 12), UNLIT)
        lit.commit()
        lit.flat().polygon(heater(4, 4, 7, 8), (38, 32, 44, 255))
    else:
        lit.part(depth=1).polygon(heater(2, 2, 11, 12), BRASS)
        lit.commit()
        lit.part(depth=3, cast=0).polygon(heater(4, 4, 7, 8), color)
        lit.commit()
        lit.flat().rectangle((5, 5, 6, 6), CREAM)
    return finish(lit)


def shield(color, wear):
    """The round shield of a soldier; wear: from 0, whole, to 3, nearly broken."""
    lit = canvas(MARK)
    lit.part(depth=2).ellipse((1, 1, 14, 14), WOOD)
    lit.commit()
    draw = lit.paint()
    draw.ellipse((3, 3, 12, 12), color)
    draw.ellipse((5, 5, 10, 10), CREAM)
    lit.commit()
    lit.part(depth=2, cast=0).ellipse((6, 6, 9, 9), STEEL)
    lit.commit()
    draw = lit.flat()
    cracks = [((11, 2), (10, 4), (11, 5)), ((3, 10), (5, 11), (4, 13)), ((12, 10), (9, 11), (10, 13))]
    for points in cracks[:wear]:
        draw.line(points, OUTLINE)
    lit.commit()
    picture = finish(lit)
    pixels = picture.load()
    bites = [[], [(14, 5), (14, 6)], [(12, 1), (13, 2), (14, 5), (14, 6), (13, 3), (12, 2), (1, 9), (0, 9), (1, 10)],
             [(x, y) for x in range(16) for y in range(16) if x - y > 7 or y - x > 7]
             + [(0, 9), (1, 9), (1, 10), (14, 11), (15, 10), (14, 12), (13, 12), (12, 13), (13, 13)]]
    for x, y in bites[wear]:
        pixels[x, y] = CLEAR
    return picture


def arrow(turns, lit_up):
    """An arrow of a combination in its tile, in quarter turns from up, clockwise; lit_up: the blow to strike."""
    color, rim, back = ((255, 250, 226, 255), BRASS, (156, 44, 20, 255)) if lit_up else (BRASS, IRON, (52, 42, 54, 255))
    lit = canvas(MARK)
    lit.part(depth=1).rectangle((0, 0, 15, 15), rim)
    lit.commit()
    draw = lit.flat()
    draw.rectangle((0, 0, 15, 15), outline=OUTLINE)
    draw.rectangle((2, 2, 13, 13), back)
    lit.commit()
    tile = lit.image()
    sign = Image.new("RGBA", MARK, CLEAR)
    draw = ImageDraw.Draw(sign)
    for step in range(5):
        draw.line((7 - step, 3 + step, 8 + step, 3 + step), color)
    draw.rectangle((6, 8, 9, 12), color)
    sign = sign.rotate(-90 * turns)
    shadow = Image.new("RGBA", MARK, CLEAR)
    shadow.paste(OUTLINE, (1, 1), sign.crop((0, 0, 15, 15)))
    tile.alpha_composite(shadow.crop((0, 0, 14, 14)))
    tile.alpha_composite(sign)
    return tile


def plaque():
    """The board of the clock: dark planks in an iron rim, hung by two chains."""
    lit = canvas(PLAQUE)
    draw = lit.flat()
    for x in (11, 47):
        for y in range(0, 7, 3):
            draw.rectangle((x, y, x + 1, y + 1), DAY.ramp(STEEL, 1 if y % 2 == 0 else -2))
    lit.commit()
    lit.part(depth=2).polygon([(5, 6), (54, 6), (58, 10), (58, 40), (54, 44), (5, 44), (1, 40), (1, 10)], IRON)
    lit.grain(41, 0.12, down=2, up=1)
    lit.part(depth=1, cast=0).rectangle((5, 10, 54, 40), BOARD)
    lit.commit()
    for y, step in ((20, -1), (30, -1), (21, 1), (31, 1)):
        lit.shift([(x, y) for x in range(5, 55)], step)
    lit.grain(43, 0.07, down=2, up=1, only=[BOARD])
    rivets(lit, [(4, 9), (54, 9), (4, 40), (54, 40)])
    return finish(lit)


def bars():
    """The strips that fill the bars, lit from above, and plain white."""
    picture = Image.new("RGBA", (16, 24), (255, 255, 255, 255))
    draw = ImageDraw.Draw(picture)
    health = (228, 255, 255, 240, 226, 212, 198, 180, 160, 134)
    endurance = (228, 255, 255, 236, 218, 200, 182, 160, 134)
    for y, level in enumerate(health + endurance):
        draw.line((0, y, 15, y), (level, level, level, 255))
    return picture


def row(cells, size):
    """Cells side by side."""
    picture = Image.new("RGBA", (size[0] * len(cells), size[1]), CLEAR)
    for index, cell in enumerate(cells):
        picture.paste(cell, (index * size[0], 0))
    return picture


def write_json(name, value):
    """Writes a JSON file of the folder."""
    with open(os.path.join(HUD, name), "w", encoding="utf-8", newline="\n") as file:
        file.write(json.dumps(value, indent=2, ensure_ascii=False) + "\n")


def write_sheet(name, size, comment):
    """Writes the sheet file of a picture of cells."""
    write_json(name + "-sheet.json", {"format": "lionengine.sheet", "version": 1, "comment": comment,
                                      "image": "hud/" + name + ".png", "cellWidth": size[0], "cellHeight": size[1]})


def preview(folder, pictures):
    """Draws each picture four times larger over a day sky and over a night sky."""
    os.makedirs(folder, exist_ok=True)
    for name, picture in pictures.items():
        sheet = Image.new("RGBA", (picture.width, picture.height * 2), (150, 196, 236, 255))
        sheet.paste((14, 20, 48, 255), (0, picture.height, picture.width, picture.height * 2))
        sheet.alpha_composite(picture)
        sheet.alpha_composite(picture, (0, picture.height))
        sheet.resize((sheet.width * 4, sheet.height * 4), Image.Resampling.NEAREST).save(
            os.path.join(folder, name + ".png"))


def main():
    """Writes the files of the display."""
    parser = argparse.ArgumentParser(description="Generates the heads-up display of Crimson Fell.")
    parser.add_argument("--preview", metavar="FOLDER", help="also writes enlarged pictures there")
    options = parser.parse_args()
    marks = [blade(BLADE, BRASS, (60, 84, 52, 255)), blade(UNLIT, (58, 52, 62, 255), (34, 30, 40, 255)),
             blade((255, 214, 196, 255), REFUSED, (104, 18, 26, 255)), pip(None), pip(CRIMSON), pip(AZURE)]
    marks += [shield(color, wear) for color in (CRIMSON, AZURE) for wear in range(4)]
    marks += [arrow(turns, lit_up) for lit_up in (False, True) for turns in range(3)]
    pictures = {"frame": frame(), "emblems": row([emblem(CRIMSON), emblem(AZURE)], EMBLEM), "marks": row(marks, MARK),
                "plaque": plaque(), "bars": bars()}
    os.makedirs(HUD, exist_ok=True)
    for name, picture in pictures.items():
        picture.save(os.path.join(HUD, name + ".png"))
    write_sheet("emblems", EMBLEM, "The arms at the outer end of the bars: those of the crimson army, of the azure one.")
    write_sheet("marks", MARK, "The marks of the display: " + MARKS + ".")
    write_json("provenance.json", {
        "format": "lionengine.provenance", "version": 1, "source": "generated", "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with Pillow 13.0.0: lionengine-showcase/src/assets/generate-fell-hud.py, deterministic "
                "(fixed seeds)",
        "model": "none: drawn by the script, no generative image model, no third-party material; the script itself was "
                 "written with an AI coding agent",
        "date": DATE,
        "comment": "The heads-up display of the Crimson Fell showcase game: the iron frame of the bars, the arms of the "
                   "two armies, the marks of an attack, of a round, of a "
                   "shield and of a combination, the board of the clock, the strips "
                   "that fill the bars, and their sheets. The signs of the two armies are the plain shapes of their "
                   "banners, made up for the game. No picture holds letters or words. Run the script again to "
                   "regenerate everything."})
    if options.preview:
        preview(options.preview, pictures)


if __name__ == "__main__":
    main()
