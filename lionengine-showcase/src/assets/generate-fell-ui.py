#!/usr/bin/env python3
"""Generates the font and the plain image of the texts and the menu of Crimson Fell, deterministically.

Usage (from the repository root, Python 3 with Pillow):
    python3 -I lionengine-showcase/src/assets/generate-fell-ui.py

Writes, under lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/fell/:
- fonts/proportional.fnt and fonts/proportional.png, the proportional font of the showcase games, written by the font
  script of the examples (lionengine-examples/src/assets/generate-font-assets.py);
- images/white.png, the white image that the fills of the menu and of the virtual buttons stretch and tint;
- the provenance records of these two folders.

The icon of the game is written by generate-icons.py of the same folder, its texts are written by hand. Two runs give
the same bytes; nothing third-party.
"""
import importlib.util
import json
import os
import sys

from PIL import Image

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "fell")
FONTS = os.path.join(ROOT, "fonts")
IMAGES = os.path.join(ROOT, "images")
FONT_SCRIPT = os.path.join(HERE, "..", "..", "..", "lionengine-examples", "src", "assets", "generate-font-assets.py")
SCRIPT = "lionengine-showcase/src/assets/generate-fell-ui.py"
DATE = "2026-12-24"
WHITE = (255, 255, 255, 255)
SIDE = 8


def provenance(folder, comment, tool):
    """Writes the provenance record of a folder."""
    record = {
        "format": "lionengine.provenance",
        "version": 1,
        "source": "generated",
        "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with Pillow 13.0.0: " + tool + ", deterministic",
        "model": "none: drawn by the script, no generative image model, no third-party material; the script itself was "
                 "written with an AI coding agent",
        "date": DATE,
        "comment": comment + " Run the script again to regenerate everything.",
    }
    with open(os.path.join(folder, "provenance.json"), "w", encoding="utf-8", newline="\n") as output:
        json.dump(record, output, indent=2, ensure_ascii=False)
        output.write("\n")


def load_font_script():
    """Loads the font script of the examples as a module."""
    spec = importlib.util.spec_from_file_location("generate_font_assets", FONT_SCRIPT)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def fonts():
    """Writes the proportional font of the showcase games."""
    script = load_font_script()
    script.build()
    script.check()
    places = script.pack()
    script.page(places).save(os.path.join(FONTS, "proportional.png"), "PNG", optimize=False)
    with open(os.path.join(FONTS, "proportional.fnt"), "w", encoding="utf-8", newline="\n") as output:
        output.write(script.font(places))


def main():
    """Writes every file."""
    for folder in (FONTS, IMAGES):
        os.makedirs(folder, exist_ok=True)
    fonts()
    Image.new("RGBA", (SIDE, SIDE), WHITE).save(os.path.join(IMAGES, "white.png"))
    provenance(FONTS, "Proportional pixel font of the Crimson Fell showcase game (ADR-0504, ADR-0195 decision 8), the "
                      "font of the other games: the 95 printable ASCII characters and the 26 accented capitals and "
                      "inverted marks of the showcase, its page image and its BMFont text file.",
               "lionengine-examples/src/assets/generate-font-assets.py, run by " + SCRIPT)
    provenance(IMAGES, "White image of the Crimson Fell showcase game (ADR-0504), stretched and tinted by the fills of "
                       "its menu, of its pause and of its virtual buttons.", SCRIPT)
    return 0


if __name__ == "__main__":
    sys.exit(main())
