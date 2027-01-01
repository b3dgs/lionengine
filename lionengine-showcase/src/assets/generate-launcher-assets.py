#!/usr/bin/env python3
"""Writes the images of the launcher of the showcase (ADR-0634): the veil that darkens a cover where the launcher writes
over it, the mark of its header and the icon of its window, both drawn from docs/logo/lionengine-icon.svg, and the titles that
two games draw as pictures.

Needs Pillow, and Node.js with Playwright and Chromium to draw the SVG. Run it from any folder:
python3 lionengine-showcase/src/assets/generate-launcher-assets.py
"""

import json
import subprocess
import tempfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
OUTPUT = ROOT / "lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/launcher/images"
LOGO = ROOT / "docs/logo/lionengine-icon.svg"
WIDTH = 640
HEIGHT = 360
VEIL_COLOR = (8, 10, 20)
ICON = 64
# The mark is reduced by the launcher to the pixels it covers, at most six times its 32 pixels.
MARK = 192
TITLES = {"bog": "bog-and-bone", "hollow": "grim-hollow"}
# A Bayer matrix: the veil has few levels of opacity, ordered noise hides their steps.
BAYER = ((0, 8, 2, 10), (12, 4, 14, 6), (3, 11, 1, 9), (15, 7, 13, 5))


def smooth(value):
    """Returns the smooth step of a value from 0 to 1."""
    value = min(1.0, max(0.0, value))
    return value * value * (3 - 2 * value)


def write_veil():
    """Writes the veil: dark on the left under the texts and at the bottom under the strip, clear on the right."""
    veil = Image.new("RGBA", (WIDTH, HEIGHT))
    pixels = veil.load()
    for y in range(HEIGHT):
        bottom = 0.92 * smooth((y - 190) / 110)
        top = 0.85 * smooth((84 - y) / 60)
        for x in range(WIDTH):
            left = 0.90 * smooth((490 - x) / 330)
            opacity = 1 - (1 - left) * (1 - bottom) * (1 - top)
            level = int(opacity * 255 + BAYER[y % 4][x % 4] / 16)
            pixels[x, y] = VEIL_COLOR + (min(255, level),)
    veil.save(OUTPUT / "veil.png", optimize=True)


def write_logo():
    """Writes the mark and the icon from the SVG of the logo, drawn large then reduced."""
    with tempfile.TemporaryDirectory() as folder:
        large = Path(folder) / "logo.png"
        page = ('<body style="margin:0"><style>svg{width:512px;height:512px;display:block}</style>'
                + LOGO.read_text("utf-8") + "</body>")
        script = ("const {chromium}=require('playwright');(async()=>{const b=await chromium.launch();"
                  "const p=await b.newPage({viewport:{width:512,height:512}});"
                  f"await p.setContent({json.dumps(page)});"
                  f"await p.screenshot({{path:{json.dumps(str(large))},omitBackground:true}});await b.close();}})();")
        subprocess.run(["node", "-e", script], check=True)
        logo = Image.open(large).convert("RGBA")
        for name, size in (("icon.png", ICON), ("mark.png", MARK)):
            logo.resize((size, size), Image.Resampling.LANCZOS).save(OUTPUT / name, optimize=True)


def write_titles():
    """Copies the titles the games draw as pictures, cut to their letters."""
    target = OUTPUT.parent / "titles"
    target.mkdir(exist_ok=True)
    for folder, name in TITLES.items():
        title = Image.open(OUTPUT.parents[1] / folder / "images/title.png").convert("RGBA")
        title.crop(title.getbbox()).save(target / (name + ".png"), optimize=True)


if __name__ == "__main__":
    write_titles()
    write_veil()
    write_logo()
