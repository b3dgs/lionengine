#!/usr/bin/env python3
"""Generates the soldiers of the Crimson Fell showcase game as cutout figures, deterministically: the pictures of their
parts, their weapons, their shield, the gore and the small particles of a fight, with their definition files.

Usage (from the repository root, Python 3 with Pillow):
    python3 -I lionengine-showcase/src/assets/generate-fell-figures.py [--preview FOLDER]

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/fell/figures/: *.png, the sheet
definition of each image under the same name, the skeleton of the soldiers and their animations (soldier.json), the
particle definitions (*-spray.json) and provenance.json. With --preview it also draws contact sheets into a folder
outside the repository. Everything is drawn here, without third-party material and without generative image model.
Nothing reads the clock and every random choice comes from a fixed seed: two runs give the same files.

A soldier faces right, 64 pixels a meter, about 1.8 meters. The left foot and the left shoulder lead and the chest is
turned to the viewer, so the weapon arm (the right one, "near") passes in front of the body and the shield arm ("far")
comes from the front shoulder. The limbs of the far side are the same drawing one light level darker.

Conventions of the parts. Each part is drawn about its joint, at the origin, X to the right and Y down, in pixels:
a torso stands up from the waist, a limb hangs down from its joint, a weapon stands up from the grip with its edge to
the right. A sheet is a grid whose cells share one pivot, the joint, so that it fits a sheet definition file. A bone
at 0 degrees shows its part as drawn; angles are in degrees, counter-clockwise on the screen.

The army color is drawn in crimson; the template of the azure army is measured by drawing every sheet in both colors
(see army_template()). The parts are lit from the top left by shading.py of the same folder, in whole light levels,
with a dark outline; the alpha is 0 or 255, but for the blood that soaks the ground, the dust and
the shadow. No picture holds letters or words.
"""
import argparse
import importlib.util
import json
import math
import os
import random
import sys

from PIL import Image, ImageDraw

sys.dont_write_bytecode = True

HERE = os.path.dirname(os.path.abspath(__file__))
FIGURES = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "fell", "figures")
DATE = "2026-12-24"

CLEAR = (0, 0, 0, 0)
OUTLINE = (24, 18, 30, 255)
SMOOTH = 8

# The two armies: the color of the cloth, the plume and the face of the shield.
CRIMSON = (184, 34, 44, 255)
AZURE = (44, 100, 200, 255)

# The matters of a soldier, in neutral daylight.
STEEL = (158, 168, 186, 255)
STEEL_DARK = (112, 120, 140, 255)
BLADE = (190, 200, 214, 255)
MAIL = (118, 124, 138, 255)
LEATHER = (146, 92, 52, 255)
LEATHER_DARK = (100, 62, 40, 255)
BRASS = (214, 166, 74, 255)
LINEN = (214, 200, 168, 255)
TROUSERS = (104, 98, 96, 255)
SKIN = (228, 176, 136, 255)
HAIR = (118, 62, 30, 255)
WOOD = (166, 116, 66, 255)
WOOD_PALE = (214, 170, 110, 255)
SLIT = (18, 14, 24, 255)
WHITE = (255, 255, 255, 255)

# Gore.
BLOOD = (170, 12, 22, 255)
BLOOD_LIGHT = (222, 44, 44, 255)
BLOOD_DARK = (104, 4, 20, 255)
FLESH = (206, 74, 70, 255)
BONE = (240, 226, 196, 255)

# Sparks and dust.
SPARK = (255, 246, 196, 255)
SPARK_WARM = (255, 190, 72, 255)
SPARK_DEEP = (236, 104, 36, 255)
DUST = (224, 206, 168, 215)
DUST_SHADE = (158, 132, 98, 190)

GRADES = ("none", "leather", "plate")


def load(name):
    """Loads another script of this folder as a module."""
    spec = importlib.util.spec_from_file_location(name[:-3].replace("-", "_"), os.path.join(HERE, name))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


SHADING = load("shading.py")
DAY = SHADING.Light(glow=(255, 250, 226), dusk=(0.67, 0.66, 0.735), gains=(0.26, 0.50, 0.78))


# --- Drawing ----------------------------------------------------------------------------------------------------------

def curve(points, closed=True, steps=8):
    """A smooth line through points (a cubic with the tangents of its neighbors). A point with a third value is a
    corner."""
    count = len(points)
    tangents = []
    for index, point in enumerate(points):
        before = points[index - 1] if closed or index else point
        after = points[(index + 1) % count] if closed or index < count - 1 else point
        sharp = len(point) > 2
        tangents.append((0.0, 0.0) if sharp else ((after[0] - before[0]) / 2.0, (after[1] - before[1]) / 2.0))
    line = []
    for index in range(count if closed else count - 1):
        follow = (index + 1) % count
        (x0, y0), (x1, y1) = points[index][:2], points[follow][:2]
        (u0, v0), (u1, v1) = tangents[index], tangents[follow]
        for step in range(steps):
            t = step / float(steps)
            a, b = 2 * t ** 3 - 3 * t ** 2 + 1, t ** 3 - 2 * t ** 2 + t
            c, d = -2 * t ** 3 + 3 * t ** 2, t ** 3 - t ** 2
            line.append((a * x0 + b * u0 + c * x1 + d * u1, a * y0 + b * v0 + c * y1 + d * v1))
    if not closed:
        line.append(tuple(points[-1][:2]))
    return line


def shaved(stencil):
    """A stencil without the pixels that hold to it by one side only."""
    source, result = stencil.load(), stencil.copy()
    pixels = result.load()
    width, height = stencil.size
    for y in range(1, height - 1):
        for x in range(1, width - 1):
            if source[x, y] and sum(map(bool, (source[x - 1, y], source[x + 1, y], source[x, y - 1],
                                               source[x, y + 1]))) < 2:
                pixels[x, y] = 0
    return result


class Pen:
    """Draws one part about its joint on a lit canvas: shapes in pixels from the joint, smooth lines, whole pixels."""

    def __init__(self, width, height, pivot):
        self.size = (width, height)
        self.pivot = pivot
        self.canvas = SHADING.Lit(width, height, light=DAY, selout=0.45)

    def stencil(self, points, thickness=None, closed=True, corners=False):
        """The pixels at least half covered by a shape, or by a line of a thickness."""
        px, py = self.pivot
        line = [point[:2] for point in points] if corners else curve(points, closed and thickness is None)
        big = Image.new("L", (self.size[0] * SMOOTH, self.size[1] * SMOOTH), 0)
        draw = ImageDraw.Draw(big)
        spots = [((x + px) * SMOOTH, (y + py) * SMOOTH) for x, y in line]
        if thickness is None:
            draw.polygon(spots, fill=255)
        else:
            radius = thickness * SMOOTH / 2.0
            for (x0, y0), (x1, y1) in zip(spots, spots[1:]):
                length = math.hypot(x1 - x0, y1 - y0)
                if length > 0:
                    nx, ny = (y0 - y1) / length * radius, (x1 - x0) / length * radius
                    draw.polygon([(x0 + nx, y0 + ny), (x1 + nx, y1 + ny), (x1 - nx, y1 - ny), (x0 - nx, y0 - ny)],
                                 fill=255)
            for x, y in spots[1:-1]:
                draw.ellipse((x - radius, y - radius, x + radius, y + radius), fill=255)
        return big.resize(self.size, Image.Resampling.BOX).point(lambda value: 255 if value >= 128 else 0)

    def lay(self, stencil, color, kind, **options):
        """Adds the pixels of a stencil as a layer of the canvas."""
        layer = Image.new("RGBA", self.size, CLEAR)
        layer.paste(color, (0, 0), stencil)
        self.canvas.stamp(layer, kind, **options)

    def volume(self, points, color, corners=False, **options):
        """A rounded volume; a smooth one loses the lone pixels that its curves leave on its border."""
        shape = self.stencil(points, corners=corners)
        self.lay(shape if corners else shaved(shape), color, "part", **options)

    def limb(self, top, sides, length, end, color, **options):
        """A limb that hangs from its joint: round about its joint and about the next one, so that two limbs meet
        cleanly at any angle. top, end: the radii there; sides: (y, half width on the left, half width on the right)
        between them."""
        right = curve([(top, 0)] + [(b, y) for y, _, b in sides] + [(end, length)], closed=False)
        left = curve([(-top, 0)] + [(-a, y) for y, a, _ in sides] + [(-end, length)], closed=False)
        under = [(end * math.cos(math.pi * i / 10), length + end * math.sin(math.pi * i / 10)) for i in range(1, 10)]
        over = [(-top * math.cos(math.pi * i / 10), -top * math.sin(math.pi * i / 10)) for i in range(1, 10)]
        self.lay(shaved(self.stencil(right + under + left[::-1] + over, corners=True)), color, "part", **options)

    def disc(self, x, y, radius, color, squeeze=1.0, kind="part", **options):
        """A round volume or mark; squeeze: its width over its height."""
        points = [(x + radius * squeeze * math.cos(math.tau * i / 20), y + radius * math.sin(math.tau * i / 20))
                  for i in range(20)]
        self.lay(self.stencil(points, corners=True), color, kind, **options)

    def rod(self, points, thickness, color, **options):
        """A volume along a line."""
        self.lay(self.stencil(points, thickness, closed=False), color, "part", **options)

    def mark(self, points, color, thickness=None, corners=False):
        """A patch or a line of another color, that takes the light of the volume under it."""
        shape = self.stencil(points, thickness, closed=False, corners=corners)
        self.lay(self.inside(shape), color, "paint")

    def inside(self, stencil):
        """A stencil cut to what is drawn already."""
        self.canvas.commit()
        drawn = self.canvas.base.getchannel("A").point(lambda value: 255 if value else 0)
        return Image.composite(stencil, Image.new("L", self.size, 0), drawn)

    def light(self, points, step, thickness=None, corners=False):
        """A highlight (above 0) or a crease (below 0) over what is drawn, in light levels."""
        shape = self.stencil(points, thickness, closed=False, corners=corners).load()
        self.canvas.shift([(x, y) for y in range(self.size[1]) for x in range(self.size[0]) if shape[x, y]], step)

    def dots(self, spots, color):
        """Single pixels of an exact color, on what is drawn."""
        px, py = self.pivot
        draw = self.canvas.flat()
        for x, y in spots:
            draw.point((math.floor(x + px), math.floor(y + py)), color)
        self.canvas.commit()

    def studs(self, spots, color):
        """Rivets: a lit pixel over a dark one."""
        px, py = self.pivot
        draw = self.canvas.flat()
        for x, y in spots:
            draw.point((math.floor(x + px), math.floor(y + py)), DAY.ramp(color, 2))
            draw.point((math.floor(x + px), math.floor(y + py) + 1), DAY.ramp(color, -3))
        self.canvas.commit()

    def image(self, far=False, open_joints=()):
        """The finished part. far: one light level darker, for the far side of the body. open_joints: (x, y, radius)
        places without outline, where the part runs into the next one."""
        if far:
            self.canvas.shade(lambda x, y: True, -1)
        self.canvas.outline(OUTLINE)
        picture = self.canvas.image()
        pixels = picture.load()
        px, py = self.pivot
        for x, y in ((x, y) for y in range(self.size[1]) for x in range(self.size[0]) if self.canvas.edge[y][x]):
            if any(math.hypot(x + 0.5 - px - jx, y + 0.5 - py - jy) < reach for jx, jy, reach in open_joints):
                pixels[x, y] = CLEAR
        return picture


# --- Head -------------------------------------------------------------------------------------------------------------

def neck(pen, color):
    """The neck, from the joint up into the head."""
    pen.volume([(-5, 2), (-4, -5), (-3, -9), (5, -9), (5, -4), (6, 1), (0, 3)], color, shift=-1)


def face(pen):
    """The face of a soldier, turned to the right: brow, nose, chin, eye, ear."""
    pen.volume([(-6, -6), (-7, -14), (-4, -20), (3, -22), (8, -20), (10, -16), (10, -13), (12.5, -9.5, 0), (10, -8),
                (10.5, -5), (9, -2), (5, -1), (0, -2)], SKIN, depth=6)
    pen.light([(8, -12.5), (11, -8.5)], 1, 1)
    pen.light([(1, -8), (5, -3), (9, -2.5)], -1, 2)


def eyes(pen):
    """The eyes and the angry brow."""
    pen.dots([(6, -13), (6, -12), (9, -13), (9, -12)], SLIT)
    pen.dots([(5, -13), (5, -12), (8, -13)], WHITE)
    pen.dots([(4, -15), (5, -15), (6, -14), (7, -14), (9, -14), (10, -14)], DAY.ramp(HAIR, -2))


def beard(pen):
    """A short beard and a shut mouth."""
    pen.volume([(-3, -10), (-1, -7), (3, -6.5), (6, -8), (10, -7), (11, -4), (9, 0), (5, 2), (0, 0), (-3, -4)], HAIR,
               depth=4, cast=0)
    pen.dots([(7, -6), (8, -6), (9, -6)], DAY.ramp(HAIR, -3))


def head_none(pen, team):
    """A bare head: tousled hair, a beard and a band of the army around the brow."""
    neck(pen, SKIN)
    face(pen)
    beard(pen)
    eyes(pen)
    pen.disc(-1.5, -10, 2.4, SKIN, 0.8)
    pen.volume([(-4, -4), (-7, -1, 0), (-7.5, -5), (-10, -5, 0), (-8.5, -10), (-10, -15), (-8, -21), (-3, -24.5),
                (3, -25), (8, -22.5), (10.5, -18), (10, -16), (7, -17.5, 0), (4, -16, 0), (1, -17, 0), (0, -13),
                (-3, -12),
                (-3, -8)], HAIR, depth=6)
    for x in (-6, -2, 3):
        pen.light([(x, -24), (x * 1.4 - 1, -17), (x - 4, -8)], -1, 1)
    pen.light([(-5, -21), (0, -23.5), (4, -23)], 1, 1.4)
    pen.mark([(-10, -16), (-3, -18), (4, -18.5), (11, -17)], team, 2.6)
    pen.volume([(-8, -17), (-12, -15), (-15, -10, 0), (-12, -11), (-12, -7, 0), (-8, -13)], team, depth=2)


def head_leather(pen, team):
    """A cap of hardened leather with a brass rim, cheek flaps, and a band and a tuft of the army."""
    neck(pen, MAIL)
    face(pen)
    beard(pen)
    eyes(pen)
    pen.volume([(-8, -2), (-9, -12), (-7, -17), (1, -17), (2, -11), (4, -6), (3, -1), (-2, 2)], LEATHER, depth=4)
    pen.light([(-6, -12), (-5, -4)], -1, 1)
    pen.volume([(-9.5, -14.5, 0), (-9, -21), (-3, -27), (4, -27), (10, -22), (11, -15.5, 0), (1, -16)], LEATHER,
               depth=8)
    pen.light([(1, -27), (3, -22), (4, -17)], -1, 1)
    pen.light([(-5, -23), (-1, -25)], 1, 2)
    pen.mark([(-10, -18.5), (1, -20.5), (12, -19.5)], team, 3.2)
    pen.rod([(-10, -15.5), (1, -16.5), (12.5, -15)], 2.2, BRASS, depth=1.2)
    pen.studs([(-7, -5), (-4, -9), (0, -6)], BRASS)
    pen.volume([(0, -26), (-2, -30, 0), (1, -29), (3, -32, 0), (4, -29), (7, -29, 0), (4, -26)], team, depth=2)


def head_plate(pen, team):
    """A closed helm: a round skull, a pointed visor with its slit and its breaths, and a plume of the army."""
    pen.volume([(-3, -27), (-6, -33), (-13, -35), (-19, -31), (-23, -24), (-22, -16), (-25, -10, 0), (-19, -13),
                (-16, -18), (-14, -23), (-9, -25)], team, depth=4)
    pen.light([(-7, -31), (-14, -31), (-18, -26), (-19, -19)], 1, 1.4)
    pen.light([(-6, -27.5), (-13, -28), (-16.5, -23), (-20, -15)], -1, 1)
    neck(pen, MAIL)
    pen.volume([(-8, 1), (-9, -5), (-4, -8), (6, -8), (9, -4), (9, 1, 0), (0, 3)], STEEL_DARK, depth=4)
    pen.light([(-8, -2), (9, -2)], -1, 1)
    pen.volume([(-9, -4), (-11, -14), (-8, -23), (0, -27), (7, -25), (10, -19), (9, -6), (4, -3), (-4, -2)], STEEL,
               depth=9)
    pen.light([(-6, -20), (-2, -24), (2, -25)], 2, 2.2)
    pen.light([(-9, -9), (-7, -5)], -1, 2)
    pen.volume([(-1, -21, 0), (8, -21.5), (12, -17), (16.5, -10.5, 0), (12, -5), (6, -1.5, 0), (1, -5), (-2, -12)],
               STEEL, depth=6)
    pen.light([(3, -13), (15, -11)], 1, 1.6)
    pen.light([(4, -9), (13, -8)], -1, 1)
    pen.mark([(3, -16.5), (13, -15.5)], SLIT, 2.2, corners=True)
    pen.dots([(5, -8), (8, -8), (6, -6), (9, -6), (11, -8)], SLIT)
    pen.rod([(-4, -27), (0, -28.5), (3, -27.5)], 2.6, BRASS, depth=1.3)
    pen.disc(-0.5, -14, 2.4, BRASS)


# --- Body -------------------------------------------------------------------------------------------------------------

# The chest from the three sides a soldier turns it to: open, the chest to the viewer; from the side; and closed, the
# back to the viewer. The front of the body is on the right.
CHEST = {
    "open": [(-9, 3), (-10, -7), (-13, -18), (-14, -27), (-9, -33), (-4, -35), (6, -35), (11, -32), (15, -25),
             (15, -16), (12, -7), (10, 3)],
    "side": [(-8, 3), (-8, -6), (-11, -15), (-12, -24), (-8, -32), (-3, -35), (5, -35), (9, -31), (12, -24),
             (12.5, -16),
             (10, -7), (9, 3)],
    "closed": [(-10, 3), (-11, -7), (-14, -17), (-14, -26), (-10, -32), (-5, -35), (4, -35), (10, -33), (14, -27),
               (13, -17), (10, -7), (9, 3)],
}


def torso_none(pen, view, team):
    """A quilted linen coat under the tabard of the army, a strip of cloth before and behind."""
    pen.volume(CHEST[view], LINEN, depth=9 if view != "side" else 8)
    seams = {"open": (-10, -6.5, 9, 12.5), "side": (-5, -1, 3), "closed": (-10, -6.5, 6, 10)}[view]
    for x in seams:
        pen.light([(x, -32), (x * 0.92, -16), (x * 0.78, 3)], -1, 1)
    if view == "open":
        pen.volume([(-6, -36), (-5, -20), (-5, 3, 0), (7, 3, 0), (8, -18), (7, -36), (1, -31)], team, depth=6)
        pen.light([(4, -29), (5, -14), (3, 2)], -1, 1)
        pen.light([(-1, -28), (-2, -14), (-1, 0)], 1, 1.4)
        pen.rod([(-6, -34), (-3, -31.5), (1, -30.5), (5, -31.5), (8, -34)], 2, BRASS, depth=1)
    elif view == "side":
        pen.volume([(4, -36), (7, -26), (7, -14), (5, 3, 0), (10, 3, 0), (11, -7), (13.5, -16), (13, -25), (9, -33)],
                   team,
                   depth=4)
        pen.volume([(-4, -36), (-8, -28), (-8, -16), (-5, -6), (-5, 3, 0), (-9, 3, 0), (-9, -6), (-12, -16), (-13, -25),
                    (-8, -34)], team, depth=3)
        pen.rod([(-7, -33.5), (-1, -34.5), (4, -33.5), (9, -31.5)], 2, BRASS, depth=1)
    else:
        pen.volume([(-6, -36), (-7, -20), (-6, 3, 0), (5, 3, 0), (6, -18), (5, -36)], team, depth=6)
        pen.light([(0, -30), (-1, -14), (-1, 2)], -1, 1)
        pen.light([(-4, -28), (-4.6, -14)], 1, 1.4)
        pen.rod([(-8, -34), (-1, -35), (6, -34)], 2, BRASS, depth=1)


def torso_leather(pen, view, team):
    """A jack of leather with rows of studs, laced in front, and a sash of the army that goes round the chest."""
    outline = CHEST[view]
    pen.volume(outline, LEATHER, depth=9 if view != "side" else 8)
    left, right = min(x for x, *_ in outline), max(x for x, *_ in outline)
    pen.volume([(left + 4, -33), (-4, -36), (6, -36), (right - 4, -33), (right - 7, -29), (1, -27), (left + 8, -29)],
               LEATHER_DARK, depth=3)
    for y in (-22, -14, -6):
        pen.light([(left, y - 1), (0, y + 1), (right, y - 1)], -1, 1)
    studs = {"open": (-9, -5, 3, 10), "side": (-7, -2, 3, 8), "closed": (-9, -3, 3, 8)}[view]
    pen.studs([(x, y) for y in (-20, -12, -4) for x in studs], BRASS)
    if view == "open":
        pen.light([(6, -28), (8, -14), (5, 3)], -1, 1)
        pen.volume([(-14, -29, 0), (-8, -33.5, 0), (13, -8, 0), (11, -1, 0), (6, -4), (-3, -15)], team, depth=4)
        pen.light([(-10, -30), (0, -18), (11, -4.5)], -1, 1)
    elif view == "side":
        pen.volume([(-9, -31, 0), (-4, -34.5, 0), (3, -20), (11, -7, 0), (9.5, -0.5, 0), (2, -8), (-5, -20)], team,
                   depth=3)
        pen.light([(-6, -31), (1, -17), (9, -4)], -1, 1)
    else:
        pen.light([(0, -28), (-1, -14), (0, 3)], -1, 1)
        pen.volume([(14, -29, 0), (9, -33.5, 0), (-11, -9, 0), (-10, -2, 0), (-4, -5), (4, -15)], team, depth=4)
        pen.light([(11, -30), (1, -18), (-9, -5.5)], -1, 1)


def torso_plate(pen, view, team):
    """A breastplate and a backplate that buckle on the side, a gorget, a cloth of the army around the waist and a
    sash."""
    outline = CHEST[view]
    pen.volume(outline, MAIL, depth=5)
    left, right = min(x for x, *_ in outline), max(x for x, *_ in outline)
    pen.volume([(left + 3, 2), (left + 3, -11), (0, -14), (right - 2, -11), (right - 3, 2, 0), (0, 4)], team, depth=5)
    pen.light([(left + 3, -4), (1, -1), (right - 2, -4)], -1, 1)
    if view == "open":
        pen.volume([(-11, -10), (-14, -18), (-14, -27), (-9, -32), (1, -30), (10, -32), (15.5, -26), (17, -18),
                    (14, -10),
                    (2, -6)], STEEL, depth=9)
        pen.light([(6, -30), (9, -18), (6, -5)], 1, 2.4)
        pen.light([(9, -29), (12, -18), (9, -6)], -1, 2)
        pen.light([(-9, -28), (-9, -18)], 1, 2.6)
    elif view == "side":
        pen.volume([(-9, -9), (-12, -17), (-12.5, -26), (-8, -32), (-1, -31), (0, -20), (-1, -7)], STEEL_DARK, depth=6)
        pen.volume([(0, -7), (-0.5, -20), (0, -31), (7, -32), (12.5, -26), (15, -18), (12, -10), (6, -6)], STEEL,
                   depth=8)
        pen.light([(8, -29), (11, -18), (8, -8)], 1, 2.2)
        pen.light([(0, -30), (-0.5, -18), (0, -7)], -2, 1)
        for y in (-24, -13):
            pen.volume([(-3.5, y - 1.6, 0), (3.5, y - 1.6, 0), (3.5, y + 1.6, 0), (-3.5, y + 1.6, 0)], LEATHER_DARK,
                       corners=True, depth=1.2)
            pen.dots([(1, y - 0.5), (2, y - 0.5)], BRASS)
    else:
        pen.volume([(-13, -10), (-15.5, -18), (-15, -27), (-10, -32), (0, -31), (10, -33), (14.5, -27), (14, -18),
                    (11, -10),
                    (-1, -6)], STEEL, depth=9)
        pen.light([(-1, -30), (-2, -18), (-1, -7)], -1, 1.4)
        pen.light([(-10, -27), (-10, -18)], 1, 2.6)
        pen.light([(3, -27), (7, -24), (5, -17)], -1, 1)
        pen.light([(-4, -27), (-6, -22), (-4, -16)], -1, 1)
    pen.volume([(left + 5, -31), (-6, -37), (6, -37), (right - 5, -31), (0, -28)], STEEL_DARK, depth=3)
    pen.light([(-6, -34), (0, -32), (6, -34)], 1, 1)
    if view == "open":
        pen.volume([(-14, -20, 0), (-13.5, -26, 0), (0, -15), (14, -8, 0), (11, -2.5, 0), (-2, -9)], team, depth=3)
        pen.light([(-12, -20), (0, -11), (12, -5)], -1, 1)
        pen.disc(3, -10.5, 2.8, BRASS)
    elif view == "closed":
        pen.volume([(14, -20, 0), (13.5, -26, 0), (0, -15), (-13, -8, 0), (-11, -2.5, 0), (2, -9)], team, depth=3)
        pen.light([(12, -20), (0, -11), (-12, -5)], -1, 1)


def hips(pen, grade, team):
    """The hips: the skirt between its two panels, the hem of the coat and the belt with its buckle."""
    pen.volume([(-10, -3), (-12, 5), (-11, 14), (0, 16), (11, 14), (12, 5), (10, -3)], team, depth=5, shift=-1)
    cloth = {"none": team, "leather": LEATHER, "plate": MAIL}[grade]
    pen.volume([(-10, -3), (-12, 6, 0), (0, 8), (12, 6, 0), (10, -3)], cloth, depth=5)
    pen.volume([(-10.5, -4, 0), (0, -2), (11, -4, 0), (11.5, 1, 0), (0, 3), (-11, 1, 0)], LEATHER_DARK, depth=2)
    pen.volume([(1, -3, 0), (7, -3.5, 0), (7, 2.5, 0), (1, 3, 0)], BRASS, depth=2)
    pen.dots([(3, -1), (4, -1), (3, 0), (4, 0)], DAY.ramp(LEATHER_DARK, -2))


def panel(pen, grade, team, front):
    """A panel of the skirt that hangs from the belt over a thigh: the cloth of the army, under strips of leather or a
    plate."""
    side = 1 if front else -1
    pen.volume([(-8, -1), (-9, 10), (-10 + side, 19, 0), (-3, 20.5), (3, 19), (10 + side, 20, 0), (9, 9), (8, -1)],
               team,
               depth=5)
    for x in (-4, 2, 6):
        pen.light([(x * 0.8, 4), (x + side * 0.6, 20)], -1, 1)
    pen.light([(-1, 5), (-1, 18)], 1, 1.4)
    pen.mark([(-11, 17.5), (0, 18.6), (12, 18)], BRASS, 1.3)
    if grade == "leather":
        for x in (-6, 0, 6):
            pen.volume([(x - 2.6, -1, 0), (x - 2.8, 11), (x, 13.5), (x + 2.8, 11), (x + 2.6, -1, 0)], LEATHER, depth=2)
        pen.studs([(-6, 9), (0, 9), (6, 9)], BRASS)
    elif grade == "plate":
        pen.volume([(-8, -1), (-9.5, 8), (-6, 14), (0, 16), (6, 14), (9.5, 8), (8, -1)], STEEL, depth=6)
        for y in (4, 9):
            pen.light([(-9, y), (0, y + 1.6), (9, y)], -1, 1)
            pen.light([(-8, y + 1.4), (0, y + 3), (4, y + 2)], 1, 1)


# --- Arms -------------------------------------------------------------------------------------------------------------

UPPER_ARM = 19
ELBOW = 4.6


def upper_arm(pen, grade, team):
    """The arm from the shoulder to the elbow: a sleeve of the army, alone, under a leather spaulder or under a
    pauldron."""
    pen.limb(5.6, [(6, 5.8, 5.5), (13, 5, 4.8)], UPPER_ARM, ELBOW, team, depth=5)
    if grade == "none":
        pen.light([(1, 1), (2.5, 9)], -1, 1)
        pen.light([(-3, 12), (2, 14)], -1, 1)
        pen.light([(-2, 16), (3, 17)], -1, 1)
    elif grade == "leather":
        pen.light([(-4, 14), (2, 15.5)], -1, 1)
        pen.volume([(-7, 3), (-6.5, -4), (0, -8), (6.5, -4), (7, 3), (6, 9, 0), (0, 11), (-6, 9, 0)], LEATHER, depth=5)
        pen.light([(-7, 3), (0, 5), (7, 3)], -1, 1)
        pen.studs([(-4, 0), (0, 1), (3, 0), (-4, 6), (0, 7), (3, 6)], BRASS)
    else:
        pen.light([(-4, 15), (2, 16.5)], -1, 1)
        pen.volume([(-7, 6), (-7, 10, 0), (0, 12), (7, 10, 0), (7, 6)], STEEL_DARK, depth=3)
        pen.volume([(-9, 4), (-8.5, -4), (-3, -9), (4, -8.5), (8.5, -3), (9, 5), (0, 9.5)], STEEL, depth=7)
        pen.light([(-5, -3), (-1, -6)], 1, 2.4)
        pen.mark([(-9, 4), (0, 8), (9, 4.6)], BRASS, 1.5)


def forearm(pen, grade, team):
    """The arm from the elbow to the wrist: a rolled sleeve and bare skin, a leather bracer, or a vambrace."""
    if grade == "none":
        pen.limb(4, [(5, 4.6, 4.6), (12, 3.6, 3.6)], 17, 3.2, SKIN, depth=4)
        pen.limb(ELBOW, [(3, 5, 5)], 5, 4.8, team, depth=4)
        pen.light([(-5, 6), (0, 7.5), (5, 6)], -1, 1)
        pen.volume([(-3.7, 14, 0), (3.7, 14, 0), (3.6, 17.5, 0), (-3.6, 17.5, 0)], LEATHER_DARK, depth=1.5)
    elif grade == "leather":
        pen.limb(ELBOW, [(5, 4.8, 4.8)], 10, 4, team, depth=4)
        pen.volume([(-5.4, 5, 0), (0, 3.6), (5.4, 5, 0), (4.4, 12), (4.2, 18.5, 0), (-4.2, 18.5, 0), (-4.4, 12)],
                   LEATHER,
                   depth=4)
        pen.light([(1, 5), (1, 18)], -1, 1)
        pen.dots([(-1, 7), (2, 8), (-1, 10), (2, 11), (-1, 13), (2, 14)], LINEN)
    else:
        pen.volume([(-4.8, 2), (-5, 8), (-3.8, 18), (3.8, 18), (5, 8), (4.8, 2)], STEEL, depth=5)
        pen.volume([(-6, 0), (-3, -5), (3, -5), (6.5, 0), (3.5, 5), (-3.5, 5)], STEEL, depth=4)
        pen.disc(0, 0, 1.8, STEEL_DARK)
        pen.volume([(-4, 11), (-6.4, 13.5, 0), (-4.4, 19, 0), (4.4, 19, 0), (6.4, 13.5, 0), (4, 11)], STEEL_DARK,
                   depth=3)
        pen.light([(-2, 6), (-1.5, 17)], 1, 1.6)
        pen.mark([(-6, 13), (0, 12.4), (6, 13)], BRASS, 1.3)


def fist(pen, grade, team):
    """A fist closed on a haft that runs from the bottom to the top: the back of the hand and four fingers."""
    color = {"none": SKIN, "leather": LEATHER, "plate": STEEL}[grade]
    pen.volume([(-5, -3), (-3, -6), (3, -6), (5.6, -3), (5.6, 3), (3, 6), (-3, 5.6), (-5, 3)], color, depth=4)
    for y in (-3, 0, 3):
        pen.light([(1, y), (6, y)], -2, 1, corners=True)
    pen.light([(0.5, -5), (0.5, 5)], -1, 1)
    if grade == "plate":
        pen.light([(-3, -3), (-2, 2)], 1, 1.6)
        pen.studs([(3, -5), (3, -2), (3, 1)], STEEL)


# --- Legs -------------------------------------------------------------------------------------------------------------

THIGH = 26
KNEE = 5.6
SHIN = 23
ANKLE = 7


def thigh(pen, grade, team):
    """The leg from the hip to the knee: breeches, with a leather pad or a cuisse."""
    pen.limb(7.6, [(8, 7.8, 8), (18, 6.2, 6.4)], THIGH, KNEE, TROUSERS, depth=6)
    pen.light([(-4, 20), (3, 22)], -1, 1)
    pen.light([(4, 4), (3, 16)], -1, 1)
    if grade == "leather":
        pen.volume([(-6, 5), (0, 3), (8, 4), (7, 15), (5.6, 21), (0, 22.5), (-5, 20)], LEATHER, depth=5)
        pen.light([(-6, 9), (1, 11), (8, 9)], -1, 1)
        pen.light([(-6, 16), (1, 18), (7, 16)], -1, 1)
    elif grade == "plate":
        pen.volume([(-7, 1), (0, -1), (9, 1), (8.4, 11), (6.6, 21), (0, 24), (-5.6, 21), (-7, 11)], STEEL, depth=6)
        pen.light([(2, 1), (3, 12), (2, 22)], 1, 1.8)
        pen.light([(6, 3), (5.4, 20)], -1, 1.6)


def shin(pen, grade, team):
    """The leg from the knee to the ankle: wrapped cloth, a tall leather boot, or a greave with its knee cop."""
    if grade == "none":
        pen.limb(KNEE, [(7, 6.2, 5.6)], 12, 5, TROUSERS, depth=5)
        pen.volume([(-6, 7, 0), (0, 6), (5.8, 7, 0), (4.8, 15), (4.2, 24, 0), (-4.2, 24, 0), (-5.2, 15)], LINEN,
                   depth=4)
        for y in (10, 14, 18, 22):
            pen.light([(-6, y + 1.5), (6, y - 1.5)], -2, 1)
    elif grade == "leather":
        pen.limb(KNEE, [(4, 6, 5.8)], 6, 5.6, TROUSERS, depth=5)
        pen.volume([(-6.6, 4, 0), (0, 3), (6.4, 3, 0), (5.4, 14), (4.6, 24, 0), (-4.6, 24, 0), (-6, 14)], LEATHER,
                   depth=5)
        pen.volume([(-7, 2, 0), (0, 1), (7, 1, 0), (6.6, 6.6, 0), (0, 7.6), (-6.8, 7.4, 0)], LEATHER_DARK, depth=2)
        pen.light([(1, 9), (1, 23)], -1, 1)
        pen.volume([(-5.6, 16, 0), (5.2, 14.6, 0), (5, 17.4, 0), (-5.4, 19, 0)], LEATHER_DARK, depth=1.4)
        pen.dots([(2, 16), (3, 16)], BRASS)
    else:
        pen.volume([(-6, 4), (-7, 9), (-5, 24, 0), (5, 24, 0), (7, 10), (6.6, 4)], STEEL, depth=5)
        pen.light([(2.4, 6), (2, 23)], 1, 2)
        pen.light([(-4, 10), (-3, 22)], -1, 1.6)
        pen.volume([(-6, 0), (-4, -6), (3, -6.6), (8.5, -1), (5, 6), (-3, 6)], STEEL, depth=5)
        pen.mark([(-5, 4.4), (1, 5.4), (6, 4.2)], BRASS, 1.3)
        pen.light([(1, -4), (5, -1)], 1, 2)


def foot(pen, grade, team):
    """The foot under the ankle, the toes to the right: a shoe, a boot, or a sabaton of lames."""
    color = {"none": LEATHER_DARK, "leather": LEATHER, "plate": STEEL}[grade]
    toe = 14.5 if grade == "plate" else 12.5
    pen.volume([(-5, -3), (0, -4.4), (4.6, -3), (6.5, 1), (toe - 2, 3.4), (toe, 7, 0), (-6.4, 7, 0), (-6, 2)],
               color, depth=4)
    if grade == "plate":
        for x in (4, 7, 10):
            pen.light([(x, -1), (x - 1.6, 7)], -1, 1)
        pen.light([(3, 1), (9, 3)], 1, 1.2)
    else:
        pen.mark([(-7, 6.4), (toe + 1, 6.4)], DAY.ramp(LEATHER_DARK, -1), 1.4, corners=True)
        pen.light([(1, 0), (5, 1.5)], 1, 1.4)


# --- Weapons and shield -----------------------------------------------------------------------------------------------

def sword_blade(pen, bottom, top, half, tip):
    """A straight blade from the guard to its point: two bevels of steel on each side of a fuller."""
    pen.volume([(-half, bottom, 0), (-half * 0.8, top + tip, 0), (-0.9, top, 0), (0.9, top, 0),
                (half * 0.8, top + tip, 0),
                (half, bottom, 0)], BLADE, corners=True, depth=1.2, soft=True)
    pen.light([(half / 2 + 0.4, bottom), (half / 2 + 0.2, top + tip)], -1, half, corners=True)
    pen.light([(-half / 2 - 0.6, bottom), (-half / 2 - 0.3, top + tip)], 1, 1, corners=True)
    pen.light([(0, bottom), (0, (bottom + top * 2) / 3.0)], -1, 1, corners=True)


def grip(pen, bottom, top, half):
    """A grip bound with leather, and a round brass pommel under it."""
    pen.volume([(-half, bottom, 0), (-half, top, 0), (half, top, 0), (half, bottom, 0)], LEATHER_DARK, corners=True,
               depth=2)
    for y in range(int(top) + 2, int(bottom), 3):
        pen.light([(-half, y + 1), (half, y)], 1, 1)
    pen.disc(0, bottom + 2, half + 1.4, BRASS)


def sword(pen, team):
    """The one-hand sword."""
    sword_blade(pen, -6, -56, 3.0, 9)
    grip(pen, 7, -6, 1.8)
    pen.rod([(-8.5, -6.5), (0, -7), (8.5, -6.5)], 3.2, BRASS, depth=1.6)


def greatsword(pen, team):
    """The two-hand sword: a long grip, a wide guard and two lugs over the guard."""
    sword_blade(pen, -7, -84, 4.0, 12)
    pen.volume([(-3.4, -17, 0), (-8, -22, 0), (-3.4, -22, 0), (3.4, -22, 0), (8, -22, 0), (3.4, -17, 0)], STEEL_DARK,
               corners=True, depth=2)
    grip(pen, 23, -7, 2.0)
    pen.rod([(-13, -9), (-9, -7.5), (0, -7), (9, -7.5), (13, -9)], 3.6, STEEL_DARK, depth=1.8)
    pen.disc(-12.5, -9, 2.2, BRASS)
    pen.disc(12.5, -9, 2.2, BRASS)


def haft(pen, bottom, top, half):
    """A wooden haft with an iron shoe and a binding under the hands."""
    pen.volume([(-half, bottom, 0), (-half, top, 0), (half, top, 0), (half, bottom, 0)], WOOD, corners=True, depth=2)
    pen.light([(0.6, top), (0.6, bottom)], -1, 1, corners=True)
    pen.volume([(-half - 0.6, bottom, 0), (-half - 0.6, bottom - 5, 0), (half + 0.6, bottom - 5, 0),
                (half + 0.6, bottom, 0)], STEEL_DARK, corners=True, depth=2)


def edge(pen, points, steps=1):
    """The ground edge of an axe: a bright line along its curve."""
    pen.light(points, steps, 2)


def axe(pen, team):
    """The one-hand axe: a bearded blade to the right, a short hammer behind."""
    haft(pen, 13, -43, 1.9)
    for y in (-4, 0, 4):
        pen.mark([(-3, y + 1), (3, y - 1)], LEATHER_DARK, 1.4)
    pen.volume([(-6.5, -39, 0), (-2, -40, 0), (-2, -33, 0), (-6.5, -34, 0)], STEEL_DARK, corners=True, depth=2)
    pen.volume([(-3, -40.5, 0), (3, -41), (9, -46, 0), (15, -42), (17, -34), (14, -25), (8, -20, 0), (8, -28), (3, -32),
                (-3, -32.5, 0)], STEEL, depth=4)
    edge(pen, [(10, -44.5), (14.5, -40), (15.4, -34), (13, -26), (9.4, -22)], 2)
    pen.light([(4, -38), (4, -34)], -1, 1.2)
    pen.studs([(0, -37)], STEEL)


def greataxe(pen, team):
    """The two-hand axe: a great crescent to the right, a spike behind, a point on the top."""
    haft(pen, 28, -70, 2.2)
    for y in (-4, 0, 4, 10, 14, 18):
        pen.mark([(-3, y + 1), (3, y - 1)], LEATHER_DARK, 1.6)
    pen.volume([(-2.4, -66, 0), (0, -77, 0), (2.4, -66, 0)], STEEL, corners=True, depth=2)
    pen.volume([(-3, -63, 0), (-9, -62), (-15, -57, 0), (-9, -57), (-3, -54, 0)], STEEL_DARK, depth=3)
    pen.volume([(-3.4, -64.5, 0), (4, -64), (11, -75, 0), (19, -69), (22.5, -58), (19, -46), (10, -39, 0), (5, -52),
                (-3.4, -52, 0)], STEEL, depth=5)
    edge(pen, [(12, -73), (18, -67.5), (20.6, -58), (17.6, -47.5), (11.4, -41.5)], 2)
    pen.light([(8, -66), (11, -58), (8, -48)], -1, 1.4)
    pen.mark([(-3, -62.5), (4, -62)], BRASS, 1.4)
    pen.mark([(-3, -54), (4.6, -54)], BRASS, 1.4)
    pen.studs([(0, -59)], BRASS)


def shield_face(pen, team, squeeze, cracked):
    """A round shield of planks painted in the color of the army: an iron rim, a pale ring, an iron boss, its marks."""
    radius = 23
    pen.disc(0, 0, radius, STEEL_DARK, squeeze, depth=2.5)
    pen.disc(0, 0, radius - 2.6, team, squeeze - (0.03 if squeeze < 1 else 0), depth=9, soft=True, cast=0)
    pen.disc(0, 0, 14, LINEN, squeeze, "paint")
    pen.disc(0, 0, 11, team, squeeze, "paint")
    for x in (-13, -5, 5, 13):
        reach = math.sqrt(20 ** 2 - x * x)
        pen.light([(x * squeeze, -reach), (x * squeeze, reach)], -1, 1, corners=True)
    for turn in range(8):
        angle = math.tau * (turn + 0.5) / 8
        pen.studs([(21.6 * squeeze * math.cos(angle) - 0.5, 21.6 * math.sin(angle) - 0.5)], STEEL)
    shift = 0 if squeeze == 1 else 2
    pen.disc(shift * 0.5, 0, 7, STEEL_DARK, squeeze)
    pen.disc(shift, 0, 5, STEEL, max(squeeze, 0.75))
    if cracked:
        scars = [[(-14, -12), (-6, -9), (-9, -4), (-2, 2)], [(4, 20), (7, 12), (12, 9)], [(6, -19), (9, -12), (6, -8)],
                 [(-16, 6), (-9, 9), (-7, 15)]]
        for scar in scars:
            line = [(x * squeeze, y) for x, y in scar]
            pen.mark(line, WOOD_PALE, 2.6)
            pen.light(line, -3, 1)


def bite(picture, pivot, holes):
    """Breaks pieces out of a finished picture, with a pale wooden edge and a dark line around it."""
    result = picture.copy()
    pixels = result.load()
    width, height = result.size
    gone = {(x, y) for y in range(height) for x in range(width)
            if any(inside((x + 0.5 - pivot[0], y + 0.5 - pivot[1]), hole) for hole in holes)}
    for x, y in gone:
        pixels[x, y] = CLEAR
    for depth, color in ((1, OUTLINE), (2, WOOD_PALE)):
        for y in range(height):
            for x in range(width):
                near = any((x + dx, y + dy) in gone for dx in range(-depth, depth + 1)
                           for dy in range(-depth, depth + 1)
                           if abs(dx) + abs(dy) <= depth)
                if near and (x, y) not in gone and pixels[x, y][3] and pixels[x, y] != OUTLINE:
                    pixels[x, y] = color
    return result


def inside(point, polygon):
    """Whether a point is in a polygon."""
    x, y = point
    odd = False
    for (x0, y0), (x1, y1) in zip(polygon, polygon[1:] + polygon[:1]):
        if (y0 > y) != (y1 > y) and x < (x1 - x0) * (y - y0) / (y1 - y0) + x0:
            odd = not odd
    return odd


# --- Sheets of the soldiers -------------------------------------------------------------------------------------------

SHEETS = {}


def sheet(name, cell, pivot, columns):
    """Declares a sheet: a grid of cells that share a pivot, filled by the function under it, which returns the frames
    as (name, picture) in the order of the cells."""
    def declare(function):
        SHEETS[name] = {"cell": cell, "pivot": pivot, "columns": columns, "draw": function}
        return function
    return declare


def drawn(name, function, *arguments, far=False, open_joints=()):
    """The picture of a part drawn by a function in a cell of a sheet."""
    pen = Pen(*SHEETS[name]["cell"], SHEETS[name]["pivot"])
    function(pen, *arguments)
    return pen.image(far, open_joints)


@sheet("heads", (56, 48), (28, 40), 3)
def heads(team):
    """The heads by helmet; the joint is the base of the neck."""
    return [("head-" + grade, drawn("heads", draw, team, open_joints=[(0, 3, 6)]))
            for grade, draw in zip(GRADES, (head_none, head_leather, head_plate))]


@sheet("torsos", (48, 56), (24, 46), 3)
def torsos(team):
    """The torsos by cuirass, a row for each side the chest is turned to: open to the viewer, from the side, closed; the
    joint is the waist."""
    return [("torso-%s-%s" % (view, grade), drawn("torsos", draw, view, team, open_joints=[(0, 4, 9)]))
            for view in CHEST for grade, draw in zip(GRADES, (torso_none, torso_leather, torso_plate))]


@sheet("skirts", (32, 40), (16, 10), 3)
def skirts(team):
    """The hips and the two panels of the skirt by cuirass; the joint is at the belt."""
    frames = []
    for grade in GRADES:
        frames.append(("hips-" + grade, drawn("skirts", hips, grade, team)))
        frames.append(("panel-front-" + grade, drawn("skirts", panel, grade, team, True, open_joints=[(0, -2, 9)])))
        frames.append(("panel-back-" + grade, drawn("skirts", panel, grade, team, False, far=True,
                                                    open_joints=[(0, -2, 9)])))
    return frames


@sheet("arms", (32, 40), (16, 12), 6)
def arms(team):
    """The upper arms by cuirass, the forearms and the fists by gauntlets, the near side then the far side."""
    frames = []
    for name, draw, joints in (("upper-arm", upper_arm, {"none": [], "leather": [], "plate": []}),
                               ("forearm", forearm, {"none": [(0, 0, 6)], "leather": [(0, 0, 6)], "plate": []}),
                               ("fist", fist, {"none": [], "leather": [], "plate": []})):
        for side in ("near", "far"):
            for grade in GRADES:
                frames.append(("%s-%s-%s" % (name, side, grade),
                               drawn("arms", draw, grade, team, far=side == "far", open_joints=joints[grade])))
    return frames


@sheet("legs", (32, 44), (14, 10), 6)
def legs(team):
    """The thighs, the shins and the feet by greaves, the near side then the far side."""
    frames = []
    for name, draw, joints in (("thigh", thigh, {"none": [], "leather": [], "plate": []}),
                               ("shin", shin, {"none": [(0, 0, 7)], "leather": [(0, 0, 7)], "plate": []}),
                               ("foot", foot, {"none": [], "leather": [], "plate": []})):
        for side in ("near", "far"):
            for grade in GRADES:
                frames.append(("%s-%s-%s" % (name, side, grade),
                               drawn("legs", draw, grade, team, far=side == "far", open_joints=joints[grade])))
    return frames


@sheet("weapons", (48, 128), (20, 86), 4)
def weapons(team):
    """The four weapons, upright, the edge to the right; the joint is the near hand on the grip."""
    return [(name, drawn("weapons", draw, team))
            for name, draw in (("sword", sword), ("axe", axe), ("greatsword", greatsword), ("greataxe", greataxe))]


HALF_LEFT = [(-30, -30), (2, -30), (-3, -16), (3, -8), (-2, 3), (4, 12), (0, 30), (-30, 30)]
NOTCHES = [[(8, -30), (14, -30), (12, -17), (7, -15)], [(-16, 4), (-30, 9), (-30, -2)]]


@sheet("shields", (56, 56), (28, 28), 3)
def shields(team):
    """The round shield: on the arm seen from the side, whole then battered; its face, whole then battered, for a
    shield on the ground; its two halves once broken."""
    pivot = SHEETS["shields"]["pivot"]
    held = 0.56
    whole = drawn("shields", shield_face, team, 1, True)
    right = [(x, y) for x, y in HALF_LEFT[1:-1]] + [(30, 30), (30, -30)]
    return [("shield-held", drawn("shields", shield_face, team, held, False)),
            ("shield-held-battered", bite(drawn("shields", shield_face, team, held, True), pivot,
                                          [[(x * held, y) for x, y in notch] for notch in NOTCHES])),
            ("shield-face", drawn("shields", shield_face, team, 1, False)),
            ("shield-face-battered", bite(whole, pivot, NOTCHES)),
            ("shield-half-left", bite(whole, pivot, [right])),
            ("shield-half-right", bite(whole, pivot, [HALF_LEFT]))]


# --- Gore and particles -----------------------------------------------------------------------------------------------

def cut(pen, half, side):
    """The open end of a cut limb, seen a little from the side: flesh, a ring of blood, the bone. side: 1 when the end
    looks down (the body side of an elbow or a knee), -1 when it looks up."""
    pen.volume([(-half, -1.6 * side), (0, -2.6 * side), (half, -1.6 * side), (half - 0.4, 2.2 * side), (0, 3.6 * side),
                (-half + 0.4, 2.2 * side)], BLOOD, depth=2)
    pen.disc(0, 0.6 * side, 2.6, FLESH, (half - 1.4) / 2.6, "paint")
    pen.disc(-1.2, 0.4 * side, 1.5, BONE, 1.0)
    pen.dots([(1.6, 0.6 * side), (2.6, 0), (half - 2, 0.6 * side)], BLOOD_DARK)


def drips(pen, spots):
    """Threads of blood that run from a cut."""
    for x, y, length in spots:
        pen.rod([(x, y), (x + 0.4, y + length)], 1.8, BLOOD, depth=1)


@sheet("wounds", (24, 24), (12, 12), 6)
def wounds(team):
    """The caps of the cuts, drawn at the joint over both sides of it: the neck on the body and under the head, the
    elbow on the upper arm and on the forearm, the knee on the thigh and on the shin."""
    def neck_body(pen):
        drips(pen, [(-5, 1, 5), (4, 1, 7), (0, 2, 4)])
        cut(pen, 6.5, -1)

    def neck_head(pen):
        drips(pen, [(-3, 2, 4), (2, 2, 6)])
        cut(pen, 5.6, 1)

    def limb(half, side):
        def draw(pen):
            if side > 0:
                drips(pen, [(-2, 2, 4), (2.4, 2, 5)])
            cut(pen, half, side)
        return draw
    return [(name, drawn("wounds", draw)) for name, draw in
            (("neck-body", neck_body), ("neck-head", neck_head), ("elbow-body", limb(5, 1)),
             ("elbow-limb", limb(5, -1)),
             ("knee-body", limb(6, 1)), ("knee-limb", limb(6, -1)))]


def cells(name, count):
    """Empty pictures for the frames of a sheet, with the tools to draw in each."""
    size = SHEETS[name]["cell"]
    pictures = [Image.new("RGBA", size, CLEAR) for _ in range(count)]
    return pictures, [ImageDraw.Draw(picture) for picture in pictures]


def blot(picture, stencil, color):
    """Fills a stencil with a color."""
    picture.paste(color, (0, 0), stencil)


def shaped(size, points, thickness=None):
    """A stencil of a shape given in the pixels of a picture."""
    return Pen(size[0], size[1], (0, 0)).stencil(points, thickness)


@sheet("blood", (16, 16), (8, 8), 5)
def blood(team):
    """Blood in the air: three drops drawn out along a flight to the right, two clots."""
    size = SHEETS["blood"]["cell"]
    pictures, draws = cells("blood", 5)
    for index, (length, half) in enumerate(((5, 1.2), (8, 1.6), (12, 2.2))):
        shape = [(8 - length / 2.0, 8, 0), (8 + length / 4.0, 8 - half), (8 + length / 2.0, 8),
                 (8 + length / 4.0, 8 + half)]
        blot(pictures[index], shaped(size, shape), BLOOD)
        draws[index].line((8, 7, 8 + length // 4, 7), BLOOD_LIGHT)
    for index, shape in enumerate((((4, 8), (6, 5), (10, 5), (12, 9), (8, 11)),
                                   ((5, 6), (9, 4), (12, 7), (10, 12), (5, 10)))):
        blot(pictures[3 + index], shaped(size, shape), BLOOD_DARK)
        blot(pictures[3 + index], shaped(size, [(x - 0.7, y - 0.7) for x, y in shape][1:]), BLOOD)
        draws[3 + index].line((7, 6, 9, 6), BLOOD_LIGHT)
    return list(zip(("drop-small", "drop", "drop-large", "clot", "clot-wide"), pictures))


@sheet("splashes", (48, 56), (24, 28), 6)
def splashes(team):
    """A splash of blood on the ground, six frames: a patch that spreads, a low crown around it, the drops it throws.
    The ground is on the middle of the cell, which a particle turns about."""
    size = SHEETS["splashes"]["cell"]
    pictures, _ = cells("splashes", 6)
    rng = random.Random(2097)
    drops = [((index - 5) / 5.2 + rng.uniform(-0.12, 0.12), rng.uniform(0.35, 1.0), rng.uniform(0.7, 1.3))
             for index in range(11)]
    for frame, picture in enumerate(pictures):
        t = (frame + 1) / 6.0
        wide = 18 * t ** 0.45
        ring = [(24 + wide * math.cos(math.tau * i / 18) * (1.0 if i % 2 else 0.86),
                 28 + wide * 0.13 * math.sin(math.tau * i / 18) * (1.0 if i % 2 else 0.7)) for i in range(18)]
        blot(picture, shaped(size, ring), BLOOD_DARK)
        blot(picture, shaped(size, [(24 + (x - 24) * 0.76, 28 + (y - 28) * 0.6) for x, y in ring]), BLOOD)
        for slope, power, weight in drops:
            crown = (7, 9, 6, 2, 0, 0)[frame] * power * (1.2 - abs(slope) * 0.5)
            x = 24 + slope * wide
            if crown > 1:
                blot(picture, shaped(size, [(x - 2.2, 28.4, 0), (x + slope * crown * 0.6, 28 - crown, 0),
                                            (x + 2.2, 28.4, 0)]), BLOOD)
            y = 28 - (74 * t - 70 * t * t) * power * (1.1 - abs(slope) * 0.4)
            x = 24 + slope * 21 * t ** 0.8
            radius = weight * (1.5 - 0.7 * t)
            if y < 26:
                blot(picture, shaped(size, [(x - radius, y), (x, y - radius * 1.3), (x + radius, y), (x, y + radius)]),
                     BLOOD)
                if radius > 1.2:
                    picture.putpixel((int(x), int(y)), BLOOD_LIGHT)
    return [("splash-%d" % frame, picture) for frame, picture in enumerate(pictures)]


@sheet("spots", (16, 8), (8, 4), 4)
def spots(team):
    """What a drop of blood leaves on the ground, seen flat, in four sizes."""
    size = SHEETS["spots"]["cell"]
    pictures, draws = cells("spots", 4)
    for index, (half, tall) in enumerate(((1.2, 0.8), (2.2, 1.1), (3.6, 1.6), (5.2, 2.0))):
        oval = [(8 + half * math.cos(math.tau * i / 12), 4 + tall * math.sin(math.tau * i / 12)) for i in range(12)]
        blot(pictures[index], shaped(size, oval), BLOOD_DARK)
        if half > 2:
            blot(pictures[index], shaped(size, [(8 + (x - 8) * 0.7, 4 + (y - 4) * 0.5) for x, y in oval]), BLOOD)
        draws[index].point((min(14, 8 + int(half) + 2), 4), BLOOD_DARK)
    return list(zip(("spot-0", "spot-1", "spot-2", "spot-3"), pictures))


def thin(color, alpha):
    """A color that lets the ground through."""
    return color[:3] + (alpha,)


@sheet("pools", (96, 24), (48, 12), 2)
def pools(team):
    """Blood on the ground, seen flat: a pool in four sizes, then four stains of thrown drops. The grass and the
    earth drink the edge of a pool, which lets them through there."""
    size = SHEETS["pools"]["cell"]
    pictures, draws = cells("pools", 8)
    rng = random.Random(64)
    turns = [rng.uniform(0.82, 1.12) for _ in range(14)]
    for index, reach in enumerate((12, 20, 29, 37)):
        ring = [(48 + reach * turn * math.cos(math.tau * i / 14),
                 12 + reach * 0.21 * turn * math.sin(math.tau * i / 14))
                for i, turn in enumerate(turns)]
        blot(pictures[index], shaped(size, [(48 + (x - 48) * 1.08, 12 + (y - 12) * 1.22) for x, y in ring]),
             thin(BLOOD_DARK, 130))
        blot(pictures[index], shaped(size, ring), BLOOD_DARK)
        blot(pictures[index], shaped(size, [(48 + (x - 48) * 0.86, 12.6 + (y - 12) * 0.66) for x, y in ring]), BLOOD)
        blot(pictures[index], shaped(size, [(48 - reach * 0.5, 12 - reach * 0.07),
                                            (48 - reach * 0.1, 12 - reach * 0.10)], 1.2),
             BLOOD_LIGHT)
    for index in range(4):
        throw = (index - 1.5) * 10
        for _ in range(26 + index * 4):
            far = rng.random()
            x = 48 + throw * far * 1.6 + rng.gauss(0, 7 + 7 * far)
            y = 12 + rng.gauss(0, 2.8)
            half = max(0.6, rng.uniform(0.5, 3.6) * (1.15 - far))
            if 11 < x < 85 and 6 < y < 18:
                shape = [(x - half * 1.5, y), (x, y - half * 0.55), (x + half * 1.5, y), (x, y + half * 0.55)]
                blot(pictures[4 + index], shaped(size, [(x + (u - x) * 1.7, y + (v - y) * 1.9) for u, v in shape]),
                     thin(BLOOD_DARK, 110))
                blot(pictures[4 + index], shaped(size, shape), BLOOD if half < 2 else BLOOD_DARK)
                draws[4 + index].point((int(x), int(y)), BLOOD)
    return [("pool-%d" % index, pictures[index]) for index in range(4)] + [
        ("stain-%d" % index, pictures[4 + index]) for index in range(4)]


@sheet("glints", (16, 16), (8, 8), 4)
def glints(team):
    """A glint of steel that dies, four frames."""
    pictures, draws = cells("glints", 4)
    for picture, draw, reach in zip(pictures, draws, (6, 4, 3, 1)):
        draw.line((8 - reach, 8, 8 + reach, 8), SPARK_WARM)
        draw.line((8, 8 - reach, 8, 8 + reach), SPARK_WARM)
        inner = reach // 2
        draw.line((8 - inner, 8, 8 + inner, 8), SPARK)
        draw.line((8, 8 - inner, 8, 8 + inner), SPARK)
        if reach > 3:
            draw.rectangle((7, 7, 9, 9), WHITE)
    return [("glint-%d" % index, picture) for index, picture in enumerate(pictures)]


@sheet("bursts", (64, 64), (32, 32), 5)
def bursts(team):
    """The flash of two blades that meet, or of a parry: five frames of a star that opens and breaks."""
    size = SHEETS["bursts"]["cell"]
    pictures, _ = cells("bursts", 5)
    rng = random.Random(1097)
    rays = [(math.tau * index / 12 + rng.uniform(-0.16, 0.16), rng.uniform(0.6, 1.0) * (1.0 if index % 3 else 1.25))
            for index in range(12)]
    for frame, picture in enumerate(pictures):
        start = (0, 0, 7, 14, 21)[frame]
        end = (12, 21, 25, 27, 28)[frame]
        width = (5.0, 5.0, 3.6, 2.4, 1.2)[frame]
        for color, swell in ((SPARK_DEEP, 1.0), (SPARK_WARM, 0.72), (SPARK, 0.42)):
            for angle, power in rays:
                near, reach = start * power, max(start * power + 2, end * power * (0.75 + swell / 4))
                dx, dy = math.cos(angle), math.sin(angle)
                half = width * swell / 2
                middle = near + (reach - near) * 0.35
                blot(picture, shaped(size, [(32 + dx * near, 32 + dy * near, 0),
                                            (32 + dx * middle - dy * half, 32 + dy * middle + dx * half, 0),
                                            (32 + dx * reach, 32 + dy * reach, 0),
                                            (32 + dx * middle + dy * half, 32 + dy * middle - dx * half, 0)]), color)
            if frame < 2:
                core = (6, 7)[frame] * swell
                blot(picture, shaped(size, [(32 - core, 32), (32, 32 - core), (32 + core, 32), (32, 32 + core)]),
                     WHITE if swell < 0.5 else color)
    return [("burst-%d" % frame, picture) for frame, picture in enumerate(pictures)]


def splinters(sheet_name, team):
    """The pieces of a broken shield painted in the color of a team."""
    def plank(points, paint):
        def draw(pen):
            pen.volume(points, WOOD_PALE, corners=True, depth=2)
            pen.light([(points[0][0], points[0][1]), (points[2][0], points[2][1])], -1, 1)
            if paint:
                pen.mark([(x * 0.7 + 1, y * 0.8 - 1) for x, y in points], paint, corners=True)
        return draw

    def rim(pen):
        pen.rod([(-7, 3), (-2, -2), (4, -3), (7, -1)], 3, STEEL_DARK)

    def boss(pen):
        pen.disc(0, 0, 6, STEEL_DARK)
        pen.disc(-0.5, -0.5, 4, STEEL)
    draws = (plank([(-8, 1), (-3, -2), (8, -1), (4, 2)], None), plank([(-6, -2), (4, -3), (7, 1), (-2, 3)], team),
             plank([(-5, 0), (5, -2), (3, 1)], None), plank([(-7, -3), (6, -4), (3, 0), (7, 3), (-6, 3)], team),
             rim, boss)
    return [("%s-%d" % (sheet_name, index), drawn(sheet_name, draw)) for index, draw in enumerate(draws)]


@sheet("splinters-crimson", (20, 20), (10, 10), 6)
def splinters_crimson(team):
    """The pieces of a broken shield of the crimson army: four splinters of plank, two of them with paint, a bent piece
    of the rim, the boss."""
    return splinters("splinters-crimson", CRIMSON)


@sheet("splinters-azure", (20, 20), (10, 10), 6)
def splinters_azure(team):
    """The pieces of a broken shield of the azure army, as those of the crimson one: a particle has no other image than
    its sheet."""
    return splinters("splinters-azure", AZURE)


@sheet("puffs", (32, 40), (16, 20), 6)
def puffs(team):
    """A puff of dust under a foot, six frames. The ground is on the middle of the cell, as for a splash."""
    size = SHEETS["puffs"]["cell"]
    pictures, _ = cells("puffs", 6)
    rng = random.Random(18)
    lumps = [(rng.uniform(-1, 1), rng.uniform(0.2, 1.0), rng.uniform(0.7, 1.2)) for _ in range(9)]
    for frame, picture in enumerate(pictures):
        t = (frame + 1) / 6.0
        for color, dx, dy in ((DUST_SHADE, 0.6, 0.8), (DUST, 0, 0)):
            for side, rise, weight in lumps:
                x = 16 + side * 12 * t ** 0.6 + dx
                y = 20 - rise * 9 * t ** 0.7 + dy
                radius = weight * (2.8 * math.sin(math.pi * min(1.0, 0.25 + t * 0.6))) - (0.7 if color == DUST else 0)
                if radius > 0.5:
                    blot(picture, shaped(size, [(x - radius, y), (x, y - radius * 0.9), (x + radius, y),
                                                (x, y + radius * 0.8)]), color)
    return [("puff-%d" % frame, picture) for frame, picture in enumerate(pictures)]


@sheet("shadow", (64, 16), (32, 8), 1)
def shadow(team):
    """The shadow of a soldier on the ground."""
    picture = Image.new("RGBA", SHEETS["shadow"]["cell"], CLEAR)
    for half, flat, alpha in ((27, 4.6, 50), (22, 3.4, 90)):
        ring = [(32 + half * math.cos(math.tau * i / 16), 8 + flat * math.sin(math.tau * i / 16)) for i in range(16)]
        blot(picture, shaved(shaped(picture.size, ring)), (20, 24, 48, alpha))
    return [("shadow", picture)]


# --- Packing ----------------------------------------------------------------------------------------------------------

def assemble(name, team):
    """Draws a sheet: its image and its frames, each with its name, its cell and the box of its pixels in the image."""
    record = SHEETS[name]
    (width, height), columns = record["cell"], record["columns"]
    pictures = record["draw"](team)
    rows = (len(pictures) + columns - 1) // columns
    image = Image.new("RGBA", (width * columns, height * rows), CLEAR)
    frames = []
    for index, (title, picture) in enumerate(pictures):
        left, top = index % columns * width, index // columns * height
        box = picture.getbbox()
        if box is None or box[0] < 1 or box[1] < 1 or box[2] > width - 1 or box[3] > height - 1:
            raise ValueError("%s of %s is empty or touches the border of its cell: %r" % (title, name, box))
        image.paste(picture, (left, top))
        frames.append({"name": title, "cell": index, "x": left + box[0], "y": top + box[1], "width": box[2] - box[0],
                       "height": box[3] - box[1], "offsetX": box[0], "offsetY": box[1]})
    return image, frames


def army_template(pairs):
    """The colors of the azure army for the sheets drawn in crimson, found by comparing both drawings pixel by pixel.
    A color that would need two targets is refused: a sheet template could not tell them apart."""
    mapping = {}
    for first, second in pairs:
        for source, target in zip(first.get_flattened_data(), second.get_flattened_data()):
            if source[3] and mapping.setdefault(source, target) != target:
                raise ValueError("the color %r has two targets: %r and %r" % (source, mapping[source], target))
    return {source: target for source, target in sorted(mapping.items()) if source != target}


def dyed(image, template):
    """An image with the colors of a template."""
    result = image.copy()
    result.putdata([template.get(pixel, pixel) for pixel in image.get_flattened_data()])
    return result


def provenance():
    """Writes the provenance record of the folder."""
    record = {
        "format": "lionengine.provenance", "version": 1, "source": "generated", "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with Pillow 13.0.0: lionengine-showcase/src/assets/generate-fell-figures.py with shading.py "
                "of the same folder, deterministic (fixed seeds)",
        "model": "none: drawn by the script, no generative image model, no third-party material; the script itself was "
                 "written with an AI coding agent",
        "date": DATE,
        "comment": "Soldiers of the Crimson Fell showcase game, a medieval fighting game: the parts of a cutout figure "
                   "at 64 pixels a meter, facing right (heads, torsos, skirts, arms and legs in cloth, leather and "
                   "plate), four weapons, a round shield whole, battered and broken, the caps of the cut limbs, blood "
                   "in the air and on the ground, glints, splinters and puffs of dust. Each sheet is a grid whose "
                   "cells share one pivot, the joint of the part. The army color is crimson, changed by a color "
                   "template. No picture holds letters or words. The sheet definitions, the skeleton with its "
                   "animations and the particle definitions come from the tables of the same script. Run it again to "
                   "regenerate everything."}
    with open(os.path.join(FIGURES, "provenance.json"), "w", encoding="utf-8", newline="\n") as output:
        json.dump(record, output, indent=2)
        output.write("\n")


# --- Rig --------------------------------------------------------------------------------------------------------------

# The hand holds the haft this far from the elbow.
HAND = 21
# The far hand of a two-hand grip holds the haft this far under the near one.
GRIP = 14

# bone: (parent, x, y): the place of its joint about the joint of its parent, as drawn (Y down).
BONES = {
    "hips": (None, 0, 0),
    "torso": ("hips", 0, 0),
    "head": ("torso", 1, -33),
    "panel-front": ("hips", 4, 1),
    "panel-back": ("hips", -4, 1),
    "thigh-far": ("hips", 4, 3),
    "shin-far": ("thigh-far", 0, THIGH),
    "foot-far": ("shin-far", 0, SHIN),
    "thigh-near": ("hips", -4, 3),
    "shin-near": ("thigh-near", 0, THIGH),
    "foot-near": ("shin-near", 0, SHIN),
    "upper-arm-far": ("torso", 0, -27),
    "forearm-far": ("upper-arm-far", 0, UPPER_ARM),
    "hand-far": ("forearm-far", 0, HAND),
    "upper-arm-near": ("torso", 0, -27),
    "forearm-near": ("upper-arm-near", 0, UPPER_ARM),
    "hand-near": ("forearm-near", 0, HAND),
    "stump-neck": ("torso", 1, -33),
    "stump-elbow": ("upper-arm-near", 0, UPPER_ARM),
    "stump-knee": ("thigh-far", 0, THIGH),
    "turn": (None, 0, 0),
}

# The chest turns about the spine, which the picture plane shows as shoulders that pass each other: how far each joint
# is from the middle of the chest for a turn of 1, the weapon shoulder before, the back to the viewer. At -1 it is
# behind and the chest is open to the viewer; at 0 the body is seen from its side.
SHOULDERS = {"upper-arm-near": 11, "upper-arm-far": -11}
# Under this turn the chest is open: the far arm is before it. Over the other one it is closed.
OPEN, CLOSED = -0.6, 0.3
# The place of the bone "turn" for a turn of 1: the skeleton gives the turn of the chest to the game by it.
TURN = 10

# The bones that no pose turns: the places of the cuts, on the part that stays.
FIXED = ("stump-neck", "stump-elbow", "stump-knee")
# What the turn of the chest shows, of the slots that a name in braces does not choose: the torso of each side, and the
# far arm with its shield, behind the chest or before it.
BEHIND, BEFORE = "-behind", "-before"

# What the gear puts in the braces of a frame.
GEAR = {"helmet": GRADES, "cuirass": GRADES, "gauntlets": GRADES, "greaves": GRADES,
        "shield": ("held", "held-battered"),
        "weapon": ("sword", "axe", "greatsword", "greataxe")}

# From the back to the front, the torso and the far arm once for each turn of the chest: (slot, bone, sheet, the frame,
# with the gear that chooses it in braces). A wound is shown only once its limb is cut.
SLOTS = (
    ("foot-far", "foot-far", "legs", "foot-far-{greaves}"),
    ("thigh-far", "thigh-far", "legs", "thigh-far-{greaves}"),
    ("wound-knee", "stump-knee", "wounds", "knee-body"),
    ("shin-far", "shin-far", "legs", "shin-far-{greaves}"),
    ("foot-near", "foot-near", "legs", "foot-near-{greaves}"),
    ("thigh-near", "thigh-near", "legs", "thigh-near-{greaves}"),
    ("shin-near", "shin-near", "legs", "shin-near-{greaves}"),
    ("panel-back", "panel-back", "skirts", "panel-back-{cuirass}"),
    ("hips", "hips", "skirts", "hips-{cuirass}"),
    ("panel-front", "panel-front", "skirts", "panel-front-{cuirass}"),
    ("upper-arm-far-behind", "upper-arm-far", "arms", "upper-arm-far-{cuirass}"),
    ("forearm-far-behind", "forearm-far", "arms", "forearm-far-{gauntlets}"),
    ("shield-behind", "hand-far", "shields", "shield-{shield}"),
    ("torso-open", "torso", "torsos", "torso-open-{cuirass}"),
    ("torso-side", "torso", "torsos", "torso-side-{cuirass}"),
    ("torso-closed", "torso", "torsos", "torso-closed-{cuirass}"),
    ("upper-arm-far-before", "upper-arm-far", "arms", "upper-arm-far-{cuirass}"),
    ("forearm-far-before", "forearm-far", "arms", "forearm-far-{gauntlets}"),
    ("wound-neck", "stump-neck", "wounds", "neck-body"),
    ("head", "head", "heads", "head-{helmet}"),
    ("shield-before", "hand-far", "shields", "shield-{shield}"),
    ("weapon", "hand-near", "weapons", "{weapon}"),
    ("fist-far", "hand-far", "arms", "fist-far-{gauntlets}"),
    ("upper-arm-near", "upper-arm-near", "arms", "upper-arm-near-{cuirass}"),
    ("wound-elbow", "stump-elbow", "wounds", "elbow-body"),
    ("forearm-near", "forearm-near", "arms", "forearm-near-{gauntlets}"),
    ("fist-near", "hand-near", "arms", "fist-near-{gauntlets}"),
)

# The sheets of what a soldier wears and carries, drawn in crimson and given to the azure army by a template.
WORN = {name for _, _, name, _ in SLOTS}

# A cut: the slots that fly away as one piece, the wound that stays on the body, the wound under the flying piece, and
# the bone whose joint is the place of the cut.
CUTS = {
    "head": {"bone": "head", "slots": ["head"], "body": "wound-neck", "limb": "neck-head"},
    "arm": {"bone": "forearm-near", "slots": ["forearm-near", "weapon", "fist-near"], "body": "wound-elbow",
            "limb": "elbow-limb"},
    "leg": {"bone": "shin-far", "slots": ["shin-far", "foot-far"], "body": "wound-knee", "limb": "knee-limb"},
}

# --- Poses ------------------------------------------------------------------------------------------------------------
#
# A pose says where things are, not how the joints turn: places in pixels from the ground under the soldier, X forward
# and Y up; angles in degrees, 0 as drawn, positive when the top turns forward (clockwise on the screen).
#   hips: the waist.               tilt: the hips.             lean: the chest.          look: the head.
#   turn: the chest about the spine, from -1 (open to the viewer, the weapon shoulder behind) to 1 (closed, the weapon
#   shoulder before); 0 from the side.
#   elbow: where the weapon arm folds: 1 as seen from its side, the forearm forward; -1 as seen from the front, on an
#   open chest, the elbow out behind the back of the head for a hand held high.
#   back, front: the near and the far foot, the ankle over the sole: (x, y) or (x, y, angle).
#   hand: the near hand.           weapon: the angle of what it holds (0 upright, 90 forward, 180 down).
#   off: the far hand, None when it holds the haft under the near one.            shield: the angle of what it holds.
# The angles of the arms and the legs follow (solve()): the knees bend forward, the elbows down and back.


def pose(*layers, **changes):
    """A pose made from others, the last ones first."""
    result = {"tilt": 0, "look": 0, "turn": -0.35, "elbow": 1, "shield": 0, "off": None}
    for layer in layers:
        result.update(layer)
    result.update(changes)
    return result


ONE = pose(hips=(-3, 51), lean=9, look=3, back=(-20, 0), front=(14, 0), hand=(9, 60), weapon=34, off=(26, 66), shield=4)
TWO = pose(hips=(-3, 51), lean=7, look=3, back=(-20, 0), front=(14, 0), hand=(25, 65), weapon=22)

READY = {"one": ONE, "two": TWO}


def grips(one, two):
    """The keys of a move for each grip."""
    return {"one": one, "two": two}


def key(time, *layers, ease="smooth", **changes):
    """A key: its time in seconds, the pose, and how the body comes to it (linear, smooth, in: it speeds up, out: it
    slows down)."""
    result = {}
    for layer in layers:
        result.update(layer)
    result.update(changes)
    return time, ease, result


def stand(base):
    """A guard that breathes."""
    x, y = base["hips"]
    hx, hy = base["hand"]
    low = pose(base, hips=(x, y - 1.6), lean=base["lean"] + 2, hand=(hx, hy - 2), weapon=base["weapon"] + 4, look=4)
    if base["off"]:
        low["off"] = (base["off"][0] + 0.5, base["off"][1] - 2)
    return [key(0, base), key(0.7, low), key(1.4, base)]


# Half the way of a foot on the ground: a cycle covers four times as much, the 1.5 meters of a stride of the rules.
STRIDE = 24
# The foot over a cycle of six keys: it swings forward, then carries the body: (place on the stride, height, angle).
STEPS = ((-1.0, 3, 16), (-0.35, 9, 26), (0.62, 6, -8), (1.0, 1, -10), (0.33, 0, 0), (-0.33, 0, 0))


def walk(base, direction, duration):
    """Six keys of a step of each foot; the hips rise over the foot that carries them."""
    keys = []
    for index in range(7):
        near = STEPS[(index if direction > 0 else -index) % 6]
        far = STEPS[((index if direction > 0 else -index) + 3) % 6]
        rise = (0, 1.6, 2.4)[index % 3] - 1
        sway = (-1.5, 0, 1.5, 1.5, 0, -1.5)[index % 6]
        x, y = base["hips"]
        hx, hy = base["hand"]
        moved = pose(base, hips=(x + 2, y + rise - 1.5), lean=base["lean"] + (3 if direction > 0 else -6),
                     back=(near[0] * STRIDE - 2, near[1], near[2]), front=(far[0] * STRIDE + 2, far[1], far[2]),
                     hand=(hx + sway, hy + rise), weapon=base["weapon"] + sway * 2)
        if base["off"]:
            moved["off"] = (base["off"][0] - sway, base["off"][1] + rise)
        keys.append(key(duration * index / 6.0, moved, ease="linear"))
    return keys


def hop(base):
    """A small hop: a dip, the push, the legs drawn up at the top, the landing. The height of the hop itself is given
    by the rules: the feet are drawn as if the ground followed the soldier."""
    x, y = base["hips"]
    hx, hy = base["hand"]
    two = base["off"] is None
    rise = pose(base, hips=(x + 2, y + 4), lean=12, back=(-20, 3, 40), front=(8, 6, 26), hand=(hx, hy + 9), look=0)
    top = pose(base, hips=(x + 2, y + 2), lean=20, back=(-17, 15, 34), front=(15, 17, 10), hand=(hx + 2, hy + 6),
               look=2)
    land = pose(base, hips=(x, y - 9), lean=20, hand=(hx + 2, hy - 9), look=6)
    if not two:
        ox, oy = base["off"]
        rise["off"], top["off"], land["off"] = (ox - 2, oy + 9), (ox + 1, oy + 5), (ox + 1, oy - 9)
    return [key(0, base), key(0.08, rise, ease="out"), key(0.22, top), key(0.36, rise, ease="in", hand=(hx, hy + 4)),
            key(0.44, land, ease="out"), key(0.56, base)]


def strike(base, windup, hold, hit, follow, back):
    """An attack at the times of the one-hand sword (0.20, 0.10 and 0.25 seconds): the windup, the strike from
    ATTACK["windup"] to ATTACK["strike"], the recovery. A game maps the phases of each weapon on these times."""
    return [key(0, base), key(0.13, windup, ease="out"), key(0.20, windup, hold), key(0.25, hit, ease="in"),
            key(0.30, follow, ease="out"), key(0.42, back), key(0.55, base)]


ATTACK = {"windup": 0.20, "strike": 0.30}

# The top attack: the weapon behind the head, then a great chop down to the chest of the other.
HIGH_ONE = pose(ONE, hips=(-8, 53), lean=-10, look=0, turn=-1, elbow=-1, front=(12, 0), hand=(-32, 104), weapon=-52,
                off=(22, 74), shield=-4)
HIGH_TWO = pose(TWO, hips=(-8, 53), lean=-12, look=2, turn=-1, elbow=-1, front=(12, 0), hand=(-20, 111), weapon=-74)
# The front attack: a thrust of a sword, from the hip, the point always toward the other.
THRUST_ONE = pose(ONE, hips=(-10, 48), lean=-4, look=2, turn=-1, hand=(-18, 54), weapon=84, off=(24, 70))
THRUST_TWO = pose(TWO, hips=(-10, 48), lean=-4, look=2, turn=-1, hand=(-8, 58), weapon=82)
# The front attack: a level cut of an axe, from behind the shoulder, the elbow under the hand.
SWING_ONE = pose(ONE, hips=(-9, 50), lean=-8, look=4, turn=-1, elbow=-1, hand=(-45, 82), weapon=-58, off=(24, 70))
SWING_TWO = pose(TWO, hips=(-9, 50), lean=-10, look=4, turn=-1, elbow=-1, hand=(-43, 78), weapon=-52)
# The down attack: a sweep at the shins from a crouch, the arm drawn back low.
LOW_ONE = pose(ONE, hips=(-8, 38), lean=16, look=-6, turn=-1, back=(-24, 0), front=(16, 0), hand=(-38, 39), weapon=-104,
               off=(26, 56), shield=8)
LOW_TWO = pose(TWO, hips=(-8, 39), lean=14, look=-6, turn=-1, back=(-24, 0), front=(16, 0), hand=(-37, 40), weapon=-98)

# The body goes with a blow: the weapon shoulder comes before, the front foot steps in.
LUNGE = {"back": (-26, 2, 12), "front": (24, 0), "turn": 0.4}
THROUGH = {"back": (-26, 2, 12), "front": (24, 0), "turn": 0.7}
BACK = {"front": (20, 0), "turn": 0}


def attacks():
    """The keys of the attacks for each grip."""
    return {
        "attack-high": grips(
            strike(ONE, HIGH_ONE, {"hips": (-9, 54), "lean": -13, "hand": (-35, 104), "weapon": -62},
                   pose(ONE, LUNGE, hips=(-3, 48), lean=22, look=4, hand=(40, 84), weapon=66, off=(28, 62), shield=-10),
                   pose(ONE, THROUGH, hips=(-2, 44), lean=30, look=2, hand=(42, 56), weapon=104, off=(27, 56),
                        shield=-14),
                   pose(ONE, BACK, hips=(2, 47), lean=20, hand=(30, 52), weapon=84, off=(27, 60))),
            strike(TWO, HIGH_TWO, {"hips": (-9, 54), "lean": -15, "hand": (-23, 110), "weapon": -84},
                   pose(TWO, LUNGE, hips=(-3, 48), lean=22, look=4, hand=(39, 86), weapon=62),
                   pose(TWO, THROUGH, hips=(-2, 43), lean=32, look=2, hand=(42, 52), weapon=106),
                   pose(TWO, BACK, hips=(2, 46), lean=22, hand=(34, 51), weapon=82))),
        "attack-thrust": grips(
            strike(ONE, THRUST_ONE, {"hips": (-12, 47), "hand": (-22, 53)},
                   pose(ONE, LUNGE, hips=(-2, 45), lean=24, look=2, hand=(46, 72), weapon=88, off=(25, 62), shield=-16),
                   pose(ONE, THROUGH, hips=(-1, 44), lean=26, look=2, hand=(48, 71), weapon=89, off=(24, 60),
                        shield=-18),
                   pose(ONE, BACK, hips=(1, 47), lean=16, hand=(26, 62), weapon=72, off=(26, 62))),
            strike(TWO, THRUST_TWO, {"hips": (-12, 47), "hand": (-12, 57)},
                   pose(TWO, LUNGE, hips=(-2, 45), lean=24, look=2, hand=(44, 72), weapon=88),
                   pose(TWO, THROUGH, hips=(-1, 44), lean=27, look=2, hand=(47, 71), weapon=89),
                   pose(TWO, BACK, hips=(1, 47), lean=16, hand=(31, 64), weapon=62))),
        "attack-swing": grips(
            strike(ONE, SWING_ONE, {"lean": -12, "hand": (-49, 82), "weapon": -72},
                   pose(ONE, LUNGE, hips=(-3, 47), lean=20, look=4, hand=(42, 80), weapon=74, off=(26, 62), shield=-12),
                   pose(ONE, THROUGH, hips=(-2, 45), lean=25, look=4, hand=(45, 70), weapon=94, off=(25, 60),
                        shield=-16),
                   pose(ONE, BACK, hips=(2, 47), lean=18, hand=(30, 57), weapon=82, off=(27, 60))),
            strike(TWO, SWING_TWO, {"lean": -14, "hand": (-46, 78), "weapon": -66},
                   pose(TWO, LUNGE, hips=(-3, 47), lean=20, look=4, hand=(40, 80), weapon=72),
                   pose(TWO, THROUGH, hips=(-2, 45), lean=26, look=4, hand=(44, 69), weapon=95),
                   pose(TWO, BACK, hips=(2, 47), lean=20, hand=(34, 57), weapon=76))),
        "attack-low": grips(
            strike(ONE, LOW_ONE, {"hips": (-10, 37), "hand": (-41, 39), "weapon": -112},
                   pose(ONE, LUNGE, hips=(-4, 34), lean=30, look=-8, hand=(36, 34), weapon=122, off=(29, 50),
                        shield=-6),
                   pose(ONE, THROUGH, hips=(-3, 33), lean=34, look=-8, hand=(44, 33), weapon=110, off=(28, 48),
                        shield=-10),
                   pose(ONE, BACK, hips=(0, 40), lean=22, hand=(30, 50), weapon=72, off=(28, 54))),
            strike(TWO, LOW_TWO, {"hips": (-10, 38), "hand": (-39, 40), "weapon": -106},
                   pose(TWO, LUNGE, hips=(-4, 34), lean=32, look=-8, hand=(34, 36), weapon=113),
                   pose(TWO, THROUGH, hips=(-3, 33), lean=36, look=-8, hand=(42, 34), weapon=104),
                   pose(TWO, BACK, hips=(0, 40), lean=22, hand=(34, 51), weapon=66))),
    }


def special(base, *keys):
    """The third blow of a combination, at the times of an attack: (time, how the body comes to it, the pose), from the
    guard and back to it."""
    return [key(0, base)] + [key(time, pose(base, state), ease=ease) for time, ease, state in keys] + [key(0.55, base)]


def scythe(base):
    """A sweep that reaps the legs, from as low as a soldier goes: the weapon leveled far behind, then round over the
    ground and up on the other side."""
    two = base["off"] is None
    wind = {"hips": (-12, 31), "lean": 34, "look": -16, "turn": -1, "back": (-38, 0, 8), "front": (22, 0),
            "hand": (-33, 45) if two else (-39, 50), "weapon": 282, "off": None if two else (26, 50), "shield": 8}
    hit = {"hips": (-8, 30), "lean": 42, "look": -12, "turn": 0.5, "back": (-38, 2, 14), "front": (24, 0),
           "hand": (36, 25), "weapon": 97, "off": None if two else (24, 40), "shield": -10}
    past = dict(hit, hips=(-6, 32), lean=36, turn=0.9, hand=(41, 40), weapon=52)
    return special(base, (0.13, "out", wind), (0.20, "linear", dict(wind, hips=(-14, 30), weapon=287)),
                   (0.25, "in", hit), (0.30, "out", past),
                   (0.42, "smooth", {"hips": (0, 41), "lean": 20, "front": (20, 0), "turn": 0.1, "hand": (32, 52),
                                     "weapon": 44, "off": None if two else (28, 56)}))


def splitter(base):
    """A blow from the ground up that opens a guard: the point low before the feet, then the whole body rises with it
    until the weapon is over the head."""
    two = base["off"] is None
    wind = {"hips": (-8, 38), "lean": 26, "look": -16, "turn": -0.35, "back": (-26, 0), "front": (15, 0),
            "hand": (25, 41) if two else (10, 43), "weapon": 130 if two else 138,
            "off": None if two else (22, 60), "shield": 6}
    hit = {"hips": (0, 52), "lean": 6, "look": -10, "turn": 0.4, "back": (-22, 2, 14), "front": (18, 0),
           "hand": (39, 86) if two else (40, 84), "weapon": 62 if two else 66, "off": None if two else (30, 66),
           "shield": -16}
    past = dict(hit, hips=(3, 55), lean=-6, look=-20, turn=0.6, back=(-17, 6, 36), hand=(24, 118), weapon=8,
                off=None if two else (28, 62), shield=-24)
    return special(base, (0.13, "out", wind), (0.20, "linear", dict(wind, hips=(-9, 37), lean=27)),
                   (0.25, "in", hit), (0.30, "out", past),
                   (0.42, "smooth", {"hips": (0, 51), "lean": 4, "front": (16, 0), "hand": (32, 80), "weapon": 20,
                                     "off": None if two else (28, 64)}))


def lunge(base):
    """A thrust that flies to the other: the back foot pushes, both leave the ground while the body travels, the front
    foot lands with the blow, the back leg drawn out behind."""
    two = base["off"] is None
    push = {"hips": (6, 46), "lean": 20, "look": -4, "turn": -0.5, "back": (-26, 3, 30), "front": (20, 9, -10),
            "hand": (15, 57) if two else (6, 56), "weapon": 62, "off": None if two else (32, 70)}
    fly = {"hips": (4, 49), "lean": 30, "look": -8, "turn": -0.85, "back": (-35, 13, 62), "front": (31, 11, -18),
           "hand": (0, 54) if two else (-13, 50), "weapon": 85, "off": None if two else (38, 74), "shield": -6}
    hit = {"hips": (-2, 40), "lean": 27, "look": 0, "turn": 0.5, "back": (-38, 5, 40), "front": (34, 0),
           "hand": (46, 72) if two else (48, 72), "weapon": 88, "off": None if two else (25, 54), "shield": -20}
    past = dict(hit, hips=(0, 38), lean=29, turn=0.75, hand=(49, 70) if two else (52, 70), weapon=89)
    return special(base, (0.04, "out", push), (0.10, "out", fly),
                   (0.20, "linear", dict(fly, back=(-36, 11, 58), front=(33, 9, -16))), (0.25, "in", hit),
                   (0.30, "out", past),
                   (0.42, "smooth", {"hips": (0, 45), "lean": 18, "back": (-26, 2, 10), "front": (24, 0), "turn": 0,
                                     "hand": (30, 62), "weapon": 66, "off": None if two else (26, 62)}))


def crusher(base):
    """A leap with the weapon thrown back over the head, that comes down with all the weight and buries it in the
    ground."""
    two = base["off"] is None
    dip = {"hips": (-6, 40), "lean": 14, "look": -10, "turn": -0.5, "back": (-20, 0), "front": (13, 0),
           "hand": (20, 80), "weapon": 10, "off": None if two else (24, 62)}
    wind = {"hips": (-4, 64), "lean": -16, "look": 4, "turn": -1, "elbow": -1, "back": (-20, 15, 46),
            "front": (13, 18, 14), "hand": (-20, 119), "weapon": -86, "off": None if two else (24, 88), "shield": -10}
    hit = {"hips": (-2, 57), "lean": 20, "look": 6, "turn": 0.4, "back": (-26, 11, 40), "front": (17, 8, -8),
           "hand": (39, 86) if two else (40, 84), "weapon": 62 if two else 66, "off": None if two else (26, 70),
           "shield": -8}
    past = {"hips": (-2, 31), "lean": 46, "look": 10, "turn": 0.7, "back": (-30, 0, 6), "front": (24, 0),
            "hand": (42, 30), "weapon": 121, "off": None if two else (20, 40), "shield": -14}
    return special(base, (0.05, "out", dip), (0.14, "out", wind),
                   (0.20, "linear", dict(wind, hips=(-4, 65), weapon=-92)), (0.25, "in", hit),
                   (0.30, "in", past), (0.40, "linear", dict(past, hips=(-2, 33), lean=43)))


# The third blow of each combination.
SPECIALS = {"scythe": scythe, "splitter": splitter, "lunge": lunge, "crusher": crusher}


def guard(base, raised):
    """A guard that goes up fast and holds, braced."""
    x, y = raised["hips"]
    return [key(0, base), key(0.08, raised, ease="out", hips=(x + 1, y - 1)), key(0.14, raised)]


# The guards by what stops the blow: the shield, a one-hand weapon, a two-hand weapon.
GUARDS = {
    # The weapon stays ready at the hip, the point up behind the shield.
    "shield": {
        "high": pose(ONE, hips=(-4, 47), lean=2, look=-12, turn=-0.8, hand=(-13, 51), weapon=42, off=(20, 103),
                     shield=-56),
        "mid": pose(ONE, hips=(-5, 48), lean=12, look=6, turn=-0.8, hand=(-10, 51), weapon=46, off=(32, 70), shield=2),
        "low": pose(ONE, hips=(-6, 38), lean=20, look=0, turn=-0.8, back=(-24, 0), front=(16, 0), hand=(-8, 43),
                    weapon=44, off=(31, 32), shield=14)},
    # The weapon level over the head, the elbow out; upright before the chest; down before the shins.
    "one": {
        "high": pose(ONE, hips=(-4, 47), lean=4, look=-10, turn=-0.85, elbow=-1, hand=(-13, 107), weapon=82,
                     off=(25, 78)),
        "mid": pose(ONE, hips=(-5, 48), lean=8, look=4, hand=(29, 62), weapon=4, off=(20, 72)),
        "low": pose(ONE, hips=(-6, 40), lean=18, look=0, back=(-24, 0), front=(16, 0), hand=(32, 50), weapon=130,
                    off=(19, 58))},
    # Over the head the far hand leaves the end of the haft and holds it, or the flat of the blade, before the other.
    "two": {
        "high": pose(TWO, hips=(-4, 49), lean=4, look=-10, turn=-0.85, elbow=-1, hand=(-13, 111), weapon=84,
                     off=(13, 113.7), shield=84),
        "mid": pose(TWO, hips=(-5, 48), lean=8, look=4, hand=(28, 68), weapon=6),
        "low": pose(TWO, hips=(-6, 40), lean=18, look=0, back=(-24, 0), front=(16, 0), hand=(32, 50), weapon=122)},
}


def parried(base):
    """The weapon thrown up and back, the body off balance on the back foot, then the soldier finds his feet."""
    hit = pose(base, hips=(-9, 52), lean=-16, look=-14, turn=-0.9, elbow=-1, front=(17, 5, -24), hand=(-38, 98),
               weapon=-58, off=(28, 88), shield=-22)
    reel = pose(base, hips=(-14, 49), lean=-24, look=-16, turn=-1, elbow=-1, back=(-28, 0), front=(16, 9, -30),
                hand=(-54, 88), weapon=-88, off=(16, 92), shield=-36)
    back = pose(base, hips=(-9, 47), lean=4, look=8, turn=-0.5, back=(-26, 0), front=(12, 0), hand=(0, 60), weapon=14,
                off=(22, 62), shield=0)
    if base["off"] is None:
        hit.update(hand=(-20, 109), weapon=-70, off=None)
        reel.update(hand=(-32, 105), off=None)
        back.update(hand=(16, 64), weapon=4, off=None)
    return [key(0, base), key(0.07, hit, ease="out"), key(0.25, reel, ease="out"), key(0.45, back), key(0.60, base)]


def stagger(base, blow):
    """A blow taken, by the zone it lands on: the head thrown back, the belly folded, the front leg swept."""
    x, y = base["hand"]
    free = base["off"]
    taken = {
        "high": pose(base, hips=(-8, 50), lean=-16, look=-34, front=(14, 0), hand=(x - 7, y - 5),
                     weapon=base["weapon"] + 20,
                     off=(20, 84) if free else None, shield=-14),
        "mid": pose(base, hips=(-14, 47), lean=34, look=30, back=(-26, 0), front=(12, 0), hand=(x + 2, y - 13),
                    weapon=base["weapon"] + 34, off=(16, 44) if free else None, shield=20),
        "low": pose(base, hips=(-5, 40), lean=28, look=6, back=(-22, 0), front=(2, 5, 28), hand=(x + 10, y - 12),
                    weapon=base["weapon"] + 30, off=(32, 52) if free else None, shield=18)}[blow]
    settle = pose(taken, hips=(taken["hips"][0] + 2, taken["hips"][1]), lean=taken["lean"] * 0.7,
                  look=taken["look"] * 0.5)
    return [key(0, base), key(0.06, taken, ease="out"), key(0.16, settle), key(0.32, base)]


def exhausted(base):
    """Bent over the front knee, the point of the weapon on the ground, the back heaving."""
    low = pose(base, hips=(-6, 42), lean=44, look=36, back=(-22, 0), front=(12, 0), hand=(24, 34), weapon=124,
               off=(17, 38),
               shield=24)
    if base["off"] is None:
        low.update(hand=(26, 44), weapon=121)
    high = pose(low, hips=(-6, 44), lean=36, look=20, hand=(low["hand"][0], low["hand"][1] + 2),
                weapon=low["weapon"] + 1)
    return [key(0, low), key(0.35, high, ease="out"), key(0.8, low)]


def victory(base):
    """The weapon shaken at the sky by the arm of its side, the elbow out, the chest open; the far fist or the shield is
    held out, off the haft."""
    up = pose(base, hips=(-1, 55), lean=-8, look=-16, turn=-0.85, elbow=-1, back=(-13, 0), front=(13, 0),
              hand=(-19, 119), weapon=2, off=(28, 88), shield=-18)
    down = pose(up, hips=(-1, 53), lean=-3, look=-10, hand=(-19, 108), weapon=10, off=(30, 78))
    return [key(0, down), key(0.18, up, ease="out"), key(0.38, down), key(0.56, up, ease="out"), key(0.9, up),
            key(1.2, down)]


# The falls, the same for each grip: the far hand lets the haft go. The body ends flat on the ground.
HURT = pose(ONE, weapon=40)
ON_BACK = pose(HURT, hips=(-22, 12), tilt=-88, lean=-90, look=-84, back=(20, 3, -62), front=(25, 4, -50), hand=(-87, 5),
               weapon=-88, off=(-15, 26), shield=-80)
ON_BELLY = pose(HURT, hips=(4, 15), tilt=88, lean=88, look=84, back=(-49, 12, 150), front=(-51, 12, 146), hand=(67, 6),
                weapon=90, off=(70.6, 5), shield=86)

FALLS = {
    # Gore off, or blood only: thrown on the back.
    "fall": [
        key(0, HURT),
        key(0.10, HURT, ease="out", hips=(-10, 51), lean=-18, look=-30, turn=-0.8, elbow=-1, front=(14, 4, -20),
            hand=(-44, 94), weapon=-26, off=(30, 82), shield=-20),
        key(0.32, HURT, ease="in", hips=(-20, 30), tilt=-34, lean=-46, look=-50, turn=-0.8, elbow=-1, back=(-12, 0),
            front=(18, 8, -34), hand=(-70, 52), weapon=-48, off=(-4, 70), shield=-40),
        key(0.48, ON_BACK, ease="in"),
        key(0.56, ON_BACK, ease="out", hips=(-23, 15), front=(25, 9, -46), look=-74),
        key(0.68, ON_BACK, ease="in")],
    # The head is gone: the body stands a moment, drops on its knees, then on its chest.
    "fall-head": [
        key(0, HURT),
        key(0.12, HURT, ease="out", hips=(-6, 52), lean=-10, turn=-0.9, hand=(-12, 58), weapon=60, off=(22, 60),
            shield=-8),
        key(0.45, HURT, hips=(-4, 49), lean=2, turn=-0.9, hand=(-10, 46), weapon=96, off=(16, 46), shield=6),
        key(0.70, HURT, ease="in", hips=(0, 32), tilt=4, lean=-6, turn=-0.9, back=(-30, 11, 150), front=(-21, 11, 146),
            hand=(-8, 26), weapon=94, off=(16, 28), shield=2),
        key(0.95, HURT, hips=(0, 32), tilt=6, lean=12, turn=-0.9, back=(-30, 11, 150), front=(-21, 11, 146),
            hand=(6, 22), weapon=92, off=(22, 26), shield=10),
        key(1.20, ON_BELLY, ease="in"),
        key(1.28, ON_BELLY, ease="out", hips=(3, 18), lean=84),
        key(1.38, ON_BELLY, ease="in")],
    # The weapon arm is gone: the body turns on the stump, the far hand on the wound, and falls on its back.
    "fall-arm": [
        key(0, HURT),
        key(0.10, HURT, ease="out", hips=(-6, 50), lean=22, look=26, turn=0, hand=(12, 92), off=(29, 60), shield=8),
        key(0.36, HURT, hips=(-10, 48), lean=-8, look=-24, turn=-1, back=(-26, 0), front=(8, 0), hand=(-6, 46),
            off=(-17, 53), shield=-10),
        key(0.66, HURT, hips=(-14, 46), lean=10, look=18, turn=-1, back=(-28, 0), front=(4, 0), hand=(-2, 44),
            off=(-13, 53), shield=0),
        key(0.92, HURT, ease="in", hips=(-24, 28), tilt=-36, lean=-44, look=-56, back=(-14, 0), front=(12, 6, -26),
            hand=(-34, 40), off=(-16, 34), shield=-40),
        key(1.06, ON_BACK, ease="in", hand=(-38, 26), off=(-30, 24)),
        key(1.14, ON_BACK, ease="out", hips=(-23, 15), front=(25, 9, -46), look=-74, hand=(-38, 30), off=(-31, 28)),
        key(1.26, ON_BACK, ease="in", hand=(-38, 26), off=(-32, 24))],
    # The front leg is gone: the body drops on the stump, catches itself on its hands, then lies on its chest.
    "fall-leg": [
        key(0, HURT),
        key(0.08, HURT, ease="out", hips=(-4, 52), lean=14, look=-10, front=(10, 16, 40), hand=(18, 86), weapon=20,
            off=(30, 82), shield=-10),
        key(0.30, HURT, ease="in", hips=(2, 33), tilt=14, lean=34, look=6, back=(-28, 0, 24), front=(-14, 4, 70),
            hand=(20, 44), weapon=84, off=(38, 40), shield=20),
        key(0.55, HURT, hips=(0, 31), tilt=30, lean=56, look=4, back=(-42, 9, 130), front=(-26, 22, 80), hand=(30, 16),
            weapon=94, off=(46, 14), shield=50),
        key(0.95, HURT, hips=(0, 27), tilt=40, lean=64, look=22, back=(-45, 10, 140), front=(-34, 24, 84),
            hand=(38, 13), weapon=92, off=(52, 10), shield=60),
        key(1.15, ON_BELLY, ease="in"),
        key(1.32, ON_BELLY, ease="out", look=70)],
}


# The cut of each fall, a name of CUTS.
FALL_CUTS = {"fall-head": "head", "fall-arm": "arm", "fall-leg": "leg"}


def animations():
    """Every animation by name: its keys, whether it loops, and what a game needs to drive it. A move that depends on
    the grip ends with -one or -two."""
    result = {}

    def add(name, keys, loop=False, **facts):
        result[name] = dict({"keys": keys, "loop": loop}, **facts)
    for grip, base in READY.items():
        add("stand-" + grip, stand(base), True)
        add("walk-forward-" + grip, walk(base, 1, 0.54), True, stride=STRIDE * 4)
        add("walk-back-" + grip, walk(base, -1, 0.62), True, stride=STRIDE * 4)
        add("hop-" + grip, hop(base), marks={"leave": 0.08, "top": 0.22, "land": 0.36})
        for name, keys in attacks().items():
            add("%s-%s" % (name, grip), keys[grip], marks=ATTACK)
        for name, draw in SPECIALS.items():
            add("special-%s-%s" % (name, grip), draw(base), marks=ATTACK)
        add("parried-" + grip, parried(base))
        for zone in ("high", "mid", "low"):
            add("stagger-%s-%s" % (zone, grip), stagger(base, zone))
        add("exhausted-" + grip, exhausted(base), True)
        add("victory-" + grip, victory(base), True)
    for means, zones in GUARDS.items():
        base = TWO if means == "two" else ONE
        for zone, raised in zones.items():
            add("guard-%s-%s" % (zone, means), guard(base, raised), marks={"up": 0.08})
    for name, keys in FALLS.items():
        add(name, keys, cut=FALL_CUTS.get(name))
    return result


# --- Kinematics -------------------------------------------------------------------------------------------------------

def turned(x, y, angle):
    """A place given as drawn (Y down) once turned counter-clockwise, in the world (Y up)."""
    sine, cosine = math.sin(math.radians(angle)), math.cos(math.radians(angle))
    return x * cosine + y * sine, x * sine - y * cosine


def joint(places, angles, bone, turn=0):
    """The place of the joint of a bone, from the place and the angle of its parent, and the turn of the chest."""
    parent, x, y = BONES[bone]
    x += SHOULDERS.get(bone, 0) * turn
    dx, dy = turned(x, y, angles[parent])
    return places[parent][0] + dx, places[parent][1] + dy


def corner(first, second, opposite):
    """The angle between two sides of a triangle, from its three lengths."""
    cosine = (first * first + second * second - opposite * opposite) / (2 * first * second)
    return math.degrees(math.acos(min(1.0, max(-1.0, cosine))))


def reach(start, end, first, second, bend):
    """The angles of two bones of a limb that goes from a place to another, and how far it falls short."""
    dx, dy = end[0] - start[0], end[1] - start[1]
    distance = math.hypot(dx, dy)
    held = min(max(distance, abs(first - second) + 0.5), first + second - 0.05)
    line = math.degrees(math.atan2(dx, -dy))
    opening, other = corner(first, held, second), corner(second, held, first)
    return line - bend * opening, line + bend * other, abs(distance - held)


def far_hand(state):
    """The far hand of a pose: its own place, or on the haft under the near hand."""
    if state["off"] is not None:
        return state["off"]
    angle = math.radians(state["weapon"])
    return state["hand"][0] - GRIP * math.sin(angle), state["hand"][1] - GRIP * math.cos(angle)


def solve(state):
    """The angles of the bones of a pose, in degrees counter-clockwise in the world, the places of their joints and how
    far the limbs fall short of where the pose wants them."""
    angles = {"hips": -state["tilt"], "torso": -state["lean"], "head": -state["look"]}
    places = {"hips": tuple(state["hips"])}
    places["torso"] = places["hips"]
    places["head"] = joint(places, angles, "head")
    short = 0.0
    for side, sole in (("near", state["back"]), ("far", state["front"])):
        thigh_bone, shin_bone, foot_bone = "thigh-" + side, "shin-" + side, "foot-" + side
        places[thigh_bone] = joint(places, angles, thigh_bone)
        turn = -(sole[2] if len(sole) > 2 else 0)
        dx, dy = turned(0, -ANKLE, turn)
        ankle = (sole[0] + dx, sole[1] + dy)
        angles[thigh_bone], angles[shin_bone], miss = reach(places[thigh_bone], ankle, THIGH, SHIN, -1)
        angles[foot_bone] = turn
        places[shin_bone] = joint(places, angles, shin_bone)
        places[foot_bone] = joint(places, angles, foot_bone)
        short = max(short, miss)
    for side, target, turn in (("near", state["hand"], -state["weapon"]),
                               ("far", far_hand(state), -state["shield"] if state["off"] else -state["weapon"])):
        upper, fore, hand = "upper-arm-" + side, "forearm-" + side, "hand-" + side
        places[upper] = joint(places, angles, upper, state["turn"])
        # The elbows bend down and back, but for a far arm that goes across an open chest: its elbow hangs before it.
        behind, above = places[upper][0] - target[0], target[1] - places[upper][1]
        across = side == "far" and state["turn"] < OPEN and behind > max(0, above)
        bend = state["elbow"] if side == "near" else -1 if across else 1
        angles[upper], angles[fore], miss = reach(places[upper], target, UPPER_ARM, HAND, bend)
        angles[hand] = turn
        places[fore] = joint(places, angles, fore)
        places[hand] = joint(places, angles, hand)
        short = max(short, miss)
    for bone in FIXED:
        angles[bone] = angles[BONES[bone][0]]
        places[bone] = joint(places, angles, bone)
    for panel_bone, thigh_bone in (("panel-front", "thigh-far"), ("panel-back", "thigh-near")):
        angles[panel_bone] = near_angle(angles["hips"], angles[thigh_bone], 0.62)
        places[panel_bone] = joint(places, angles, panel_bone)
    angles["turn"], places["turn"] = 0.0, (state["turn"] * TURN, 0.0)
    return angles, places, short


def near_angle(first, second, weight):
    """An angle between two angles, by the shortest way."""
    return first + ((second - first + 180) % 360 - 180) * weight


def eased(ease, t):
    """The progress of a move."""
    return {"linear": t, "smooth": t * t * (3 - 2 * t), "in": t * t, "out": 1 - (1 - t) * (1 - t)}[ease]


def mixed(first, second, weight):
    """A pose between two poses. The near hand turns about its shoulder, so that a blow swings instead of sliding; when
    the elbow goes to the other side, the arm is straight as it does, at the turn that opens or closes the chest."""
    def between(a, b):
        return a + (b - a) * weight

    def spot(a, b):
        return tuple(between(u, v) for u, v in zip(a, b))
    result = {}
    for name in ("tilt", "lean", "look", "turn", "weapon", "shield"):
        result[name] = between(first[name], second[name])
    for name in ("back", "front"):
        a, b = tuple(first[name]) + (0,) * (3 - len(first[name])), tuple(second[name]) + (0,) * (3 - len(second[name]))
        result[name] = spot(a, b)
    result["hips"] = spot(first["hips"], second["hips"])
    shoulder = [solve(state)[1]["upper-arm-near"] for state in (first, second)]
    arcs = []
    for state, (sx, sy) in zip((first, second), shoulder):
        dx, dy = state["hand"][0] - sx, state["hand"][1] - sy
        arcs.append((math.degrees(math.atan2(dx, -dy)), math.hypot(dx, dy)))
    turn = math.radians(near_angle(arcs[0][0], arcs[1][0], weight))
    radius = between(arcs[0][1], arcs[1][1])
    result["elbow"] = first["elbow"]
    if first["elbow"] != second["elbow"]:
        crossing = (OPEN - first["turn"]) / (second["turn"] - first["turn"])
        near = weight / crossing if weight < crossing else (1 - weight) / (1 - crossing)
        radius = UPPER_ARM + HAND - (UPPER_ARM + HAND - radius) * (1 - near) ** 3
        result["elbow"] = (first if weight < crossing else second)["elbow"]
    here = {"hips": result["hips"], "torso": result["hips"]}
    base = joint(here, {"torso": -result["lean"]}, "upper-arm-near", result["turn"])
    result["hand"] = (base[0] + radius * math.sin(turn), base[1] - radius * math.cos(turn))
    if first["off"] is None and second["off"] is None:
        result["off"] = None
    else:
        result["off"] = spot(far_hand(first), far_hand(second))
    return result


def at_time(keys, time):
    """The pose of an animation at a time."""
    for (start, _, first), (end, ease, second) in zip(keys, keys[1:]):
        if time <= end:
            return mixed(first, second, eased(ease, (time - start) / (end - start)))
    return keys[-1][2]


def local(angles):
    """The angles of the bones about their parents."""
    return {bone: (angles[bone] - (angles[parent] if parent else 0.0) + 180) % 360 - 180
            for bone, (parent, _, _) in BONES.items()}


def forward(spot, turns):
    """The angles and the places of the bones in the world, from the place of the hips with the turn of the chest, and
    the angles about the parents: what an engine computes."""
    angles, places = {}, {}
    for bone, (parent, _, _) in BONES.items():
        angles[bone] = turns[bone] + (angles[parent] if parent else 0.0)
        places[bone] = joint(places, angles, bone, spot[2]) if parent else tuple(spot[:2])
    places["turn"] = (spot[2] * TURN, 0.0)
    return angles, places


# What must not stray between two keys: the place followed about a bone, as drawn, and by how many pixels it may.
FOLLOWED = (("hand-near", 0, 0, 0.8), ("hand-far", 0, 0, 0.8), ("hand-near", 0, -56, 2.0),
            ("forearm-near", 0, 0, 2.0), ("forearm-far", 0, 0, 2.0), ("foot-near", 0, 0, 0.8), ("foot-far", 0, 0, 0.8),
            ("head", 0, -12, 0.8))


def strays(first, middle, last):
    """Whether turning the bones straight from a key to another misses the pose between them."""
    spot = tuple((a + b) / 2 for a, b in zip(first[0], last[0]))
    turns = {bone: near_angle(first[1][bone], last[1][bone], 0.5) for bone in BONES}
    straight, wanted = forward(spot, turns), forward(*middle)
    for bone, x, y, limit in FOLLOWED:
        ends = []
        for angles, places in (straight, wanted):
            dx, dy = turned(x, y, angles[bone])
            ends.append((places[bone][0] + dx, places[bone][1] + dy))
        if math.hypot(ends[0][0] - ends[1][0], ends[0][1] - ends[1][1]) > limit:
            return True
    return False


def baked(keys):
    """The keys of the bones of an animation, to be played by turning each bone straight from a key to the next: the
    poses of the table, and as many poses between them as it takes to keep the feet planted and the hands on the haft.
    Each is (time, place of the hips and turn of the chest, angles about the parents)."""
    def sample(time):
        state = at_time(keys, time)
        return (*state["hips"], state["turn"]), local(solve(state)[0])

    def split(start, first, end, last, depth):
        middle_time = (start + end) / 2.0
        middle = sample(middle_time)
        if depth and strays(first, middle, last):
            return split(start, first, middle_time, middle, depth - 1) + split(middle_time, middle, end, last,
                                                                               depth - 1)
        return [(end,) + last]
    samples = [sample(entry[0]) for entry in keys]
    result = [(keys[0][0],) + samples[0]]
    for index in range(1, len(keys)):
        result += split(keys[index - 1][0], samples[index - 1], keys[index][0], samples[index], 4)
    return result


# --- Previews ---------------------------------------------------------------------------------------------------------

GRASS = (150, 168, 104, 255)
FOREST = (20, 28, 40, 255)


def turned_to(slot, turn):
    """Whether a slot is shown for a turn of the chest."""
    view = "open" if turn < OPEN else "closed" if turn > CLOSED else "side"
    if slot.startswith("torso"):
        return slot == "torso-" + view
    return not slot.endswith(BEHIND if view == "open" else BEFORE)


class Troupe:
    """Draws soldiers from the sheets, as the game will: each part turned about its joint, without smoothing."""

    def __init__(self, sheets, frames, template):
        self.cells = {}
        for name, image in sheets.items():
            width, height = SHEETS[name]["cell"]
            for army, colored in (("crimson", image), ("azure", dyed(image, template))):
                for frame in frames[name]:
                    left = frame["cell"] % SHEETS[name]["columns"] * width
                    top = frame["cell"] // SHEETS[name]["columns"] * height
                    self.cells[army, frame["name"]] = (colored.crop((left, top, left + width, top + height)),
                                                       SHEETS[name]["pivot"])

    def part(self, target, army, name, place, angle, scale=1.0, mirror=False):
        """Draws a part on a picture: its joint at a place, turned counter-clockwise, the nearest pixel kept."""
        picture, (px, py) = self.cells[army, name]
        side = -1.0 if mirror else 1.0
        sine, cosine = math.sin(math.radians(angle)) / scale, math.cos(math.radians(angle)) / scale
        span = int(math.hypot(*picture.size) * scale) + 2
        left, top = int(place[0]) - span, int(place[1]) - span
        x, y = place[0] - left, place[1] - top
        matrix = (cosine * side, -sine, px - x * cosine * side + y * sine,
                  sine * side, cosine, py - x * sine * side - y * cosine)
        turned_part = picture.transform((span * 2, span * 2), Image.Transform.AFFINE, matrix, Image.Resampling.NEAREST)
        box = (max(0, -left), max(0, -top))
        target.alpha_composite(turned_part.crop(box + turned_part.size), (max(0, left), max(0, top)))

    def soldier(self, target, army, gear, posed, ground, scale=1.0, mirror=False, hidden=(), wounds_shown=()):
        """Draws a soldier: his gear by slot, his bones (angles and places in the world), the ground under his feet."""
        angles, places = posed
        for slot, bone, _, name in SLOTS:
            if slot in hidden or slot.startswith("wound") and slot not in wounds_shown:
                continue
            if slot.startswith("shield") and not gear.get("shield") or slot == "fist-far" and gear.get("shield"):
                continue
            if not turned_to(slot, places["turn"][0] / TURN):
                continue
            x, y = places[bone]
            if slot == SLOTS[0][0]:
                self.part(target, army, "shadow", (ground[0] + places["hips"][0] * scale * (-1 if mirror else 1),
                                                   ground[1]),
                          0, scale)
            place = (ground[0] + x * scale * (-1 if mirror else 1), ground[1] - y * scale)
            self.part(target, army, name.format(**gear), place, angles[bone], scale, mirror)


def gear(weapon, armor="none", shield=None, **pieces):
    """The gear of a soldier: a grade for every piece of armor, changed piece by piece."""
    result = {"weapon": weapon, "shield": shield}
    result.update({slot: armor for slot in ("helmet", "cuirass", "gauntlets", "greaves")})
    result.update(pieces)
    return result


def grown(picture, times):
    """An enlarged picture, its pixels kept square."""
    return picture.resize((picture.width * times, picture.height * times), Image.Resampling.NEAREST)


def preview_parts(folder, sheets, frames):
    """Every part with its joint marked."""
    for name, image in sheets.items():
        times = max(2, min(6, 1200 // image.width))
        ground = Image.new("RGBA", image.size, (150, 168, 150, 255))
        ground.alpha_composite(image)
        big = grown(ground, times)
        draw = ImageDraw.Draw(big)
        (width, height), (px, py) = SHEETS[name]["cell"], SHEETS[name]["pivot"]
        for frame in frames[name]:
            left = frame["cell"] % SHEETS[name]["columns"] * width
            top = frame["cell"] // SHEETS[name]["columns"] * height
            draw.rectangle((left * times, top * times, (left + width) * times - 1, (top + height) * times - 1),
                           outline=(120, 138, 120, 255))
            x, y = (left + px) * times, (top + py) * times
            draw.line((x - 8, y, x + 8, y), (0, 255, 255, 255))
            draw.line((x, y - 8, x, y + 8), (0, 255, 255, 255))
            draw.text((left * times + 3, (top + height) * times - 12), frame["name"], (20, 30, 20, 255))
        big.save(os.path.join(folder, "parts-%s.png" % name))


LINE_UP = (
    ("one", gear("sword")), ("one", gear("sword", "leather", "held")),
    ("one", gear("sword", "plate", "held")),
    ("one", gear("axe", "plate")), ("one", gear("axe", "leather", "held-battered", helmet="plate",
                                                greaves="none")),
    ("two", gear("greatsword")), ("two", gear("greatsword", "plate")), ("two", gear("greataxe", "leather")),
    ("two", gear("greataxe", "plate", cuirass="leather", helmet="none")))


def preview_loadouts(folder, troupe):
    """The soldiers of both armies in nine loadouts."""
    picture = Image.new("RGBA", (len(LINE_UP) * 118, 330), GRASS)
    for row, army in enumerate(("crimson", "azure")):
        for column, (grip, worn) in enumerate(LINE_UP):
            troupe.soldier(picture, army, worn, solve(READY[grip])[:2], (column * 118 + 46, 158 + row * 162))
    picture.save(os.path.join(folder, "loadouts.png"))
    for name, left, top in (("one-crimson", 0, 0), ("two-azure", picture.width // 2, picture.height // 2)):
        half = picture.crop((left, top, left + picture.width // 2, top + picture.height // 2))
        grown(half, 3).save(os.path.join(folder, "loadouts-%s-3x.png" % name))


def preview_moves(folder, troupe, moves):
    """Every animation as a strip of its keys, on three sheets by grip and one for the falls."""
    groups = {"one": ("one", gear("sword", "leather", helmet="none")),
              "shield": ("one", gear("axe", "plate", "held")),
              "two": ("two", gear("greatsword", "plate", helmet="leather")), "falls": ("", gear("sword", "leather"))}
    for title, (grip, worn) in groups.items():
        rows = []
        for name, move in moves.items():
            guard_for = name.rsplit("-", 1)[-1] if name.startswith("guard") else None
            if title == "falls":
                wanted = name.startswith("fall")
            elif guard_for:
                wanted = guard_for == title
            else:
                wanted = name.endswith("-" + grip)
            if wanted:
                rows.append((name, move))
        width, height = 190, 172
        picture = Image.new("RGBA", (width * max(len(move["keys"]) for _, move in rows), height * len(rows)), GRASS)
        draw = ImageDraw.Draw(picture)
        for row, (name, move) in enumerate(rows):
            floor = row * height + height - 14
            draw.rectangle((0, floor, picture.width, floor + 1), (170, 186, 210, 255))
            draw.text((4, row * height + 4), name, (20, 24, 40, 255))
            cut_name = move.get("cut")
            for column, (time, _, state) in enumerate(move["keys"]):
                missing = CUTS[cut_name]["slots"] if cut_name else ()
                shown = (CUTS[cut_name]["body"],) if cut_name else ()
                raised = {"hop": (0, 8, 36, 8, 0, 0)}.get(name[:3], (0,) * 12)[column]
                troupe.soldier(picture, "crimson", worn, solve(state)[:2], (column * width + 78, floor - raised),
                               hidden=missing, wounds_shown=shown)
                draw.text((column * width + 4, floor + 2), "%.2f" % time, (90, 100, 130, 255))
        picture.save(os.path.join(folder, "moves-%s.png" % title))


DUELS = (("stand-one", 0, gear("sword", "leather", "held"), "stand-two", 0, gear("greataxe", "plate"), 150),
         ("attack-high-one", 0.25, gear("axe", "plate", "held"), "guard-high-two", 0.14,
          gear("greatsword", "leather"), 104),
         ("attack-thrust-two", 0.30, gear("greatsword", "none"), "stagger-mid-one", 0.06,
          gear("sword", "plate", "held"),
          150),
         ("attack-low-one", 0.25, gear("sword", "plate"), "guard-low-shield", 0.14,
          gear("axe", "leather", "held"), 120))


def preview_duels(folder, troupe, moves):
    """Both soldiers face to face on the grass and before the dark forest, at full size and at 77 percent."""
    for title, back, ink in (("day", GRASS, (122, 142, 84, 255)), ("night", FOREST, (44, 56, 78, 255))):
        picture = Image.new("RGBA", (640, 340 * 2), back)
        draw = ImageDraw.Draw(picture)
        for index, (left, left_time, left_gear, right, right_time, right_gear, apart) in enumerate(DUELS):
            for row, scale in enumerate((1.0, 0.77)):
                middle = 160 + index % 2 * 320
                floor = 160 + index // 2 * 170 + row * 340
                draw.rectangle((middle - 160, floor, middle + 159, floor + 1), ink)
                half = apart * scale / 2.0
                troupe.soldier(picture, "azure", right_gear, solve(at_time(moves[right]["keys"], right_time))[:2],
                               (middle + half, floor), scale, True)
                troupe.soldier(picture, "crimson", left_gear, solve(at_time(moves[left]["keys"], left_time))[:2],
                               (middle - half, floor), scale)
        picture.save(os.path.join(folder, "duels-%s.png" % title))
        grown(picture, 2).save(os.path.join(folder, "duels-%s-2x.png" % title))


def preview_gore(folder, troupe):
    """The three cuts: the flying pieces with their wounds, the bodies on the ground with their pools."""
    picture = Image.new("RGBA", (640, 360), GRASS)
    ImageDraw.Draw(picture).rectangle((0, 200, 640, 360), (176, 152, 112, 255))
    worn = gear("sword", "plate", greaves="leather")
    for index, (name, pool) in enumerate((("fall-head", "pool-3"), ("fall-arm", "pool-2"), ("fall-leg", "pool-2"))):
        parting = CUTS[FALL_CUTS[name]]
        army = ("crimson", "azure", "crimson")[index]
        x = 100 + index * 210
        for row, step in enumerate((1, len(FALLS[name]) - 1)):
            floor = 190 + row * 130
            posed = solve(FALLS[name][step][2])[:2]
            troupe.part(picture, army, "stain-%d" % index, (x - 30, floor + 4), 0)
            if row:
                troupe.part(picture, army, pool, (x + (40 if name == "fall-head" else 0), floor + 2), 0)
            else:
                troupe.part(picture, army, "splash-2", (x + 40, floor), 0)
            troupe.soldier(picture, army, worn, posed, (x, floor), hidden=parting["slots"],
                           wounds_shown=(parting["body"],))
            if not row:
                angles, places = solve(ONE)[:2]
                shift = {"head": (34, 24), "arm": (40, 6), "leg": (40, 20)}[FALL_CUTS[name]]
                hidden = [slot for slot, *_ in SLOTS if slot not in parting["slots"]]
                troupe.soldier(picture, army, worn, (angles, places), (x + shift[0], floor - shift[1]), hidden=hidden)
                bone = places[parting["bone"]]
                troupe.part(picture, army, parting["limb"], (x + shift[0] + bone[0], floor - shift[1] - bone[1]),
                            angles[parting["bone"]])
    for index in range(6):
        troupe.part(picture, "azure", "splinters-azure-%d" % index,
                    (30 + index * 26, 20), index * 25)
    for index in range(5):
        troupe.part(picture, "crimson", "burst-%d" % index, (220 + index * 60, 34), 0)
    troupe.part(picture, "azure", "shield-half-left", (560, 344), 60)
    troupe.part(picture, "azure", "shield-half-right", (610, 344), 100)
    picture.save(os.path.join(folder, "gore.png"))
    grown(picture, 2).save(os.path.join(folder, "gore-2x.png"))


def previews(folder, sheets, frames, template):
    """Draws every contact sheet."""
    os.makedirs(folder, exist_ok=True)
    moves = animations()
    troupe = Troupe(sheets, frames, template)
    preview_parts(folder, sheets, frames)
    preview_loadouts(folder, troupe)
    preview_moves(folder, troupe, moves)
    preview_duels(folder, troupe, moves)
    preview_gore(folder, troupe)


# --- Output -----------------------------------------------------------------------------------------------------------

def rounded(value):
    """A number short enough for a file: at most two decimals, none for a whole number."""
    short = round(value, 2)
    return int(short) if short == int(short) else short


def laid(value, indent=0, width=110):
    """The text of a JSON value: on one line if it fits, else one member a line, several for a list of short ones."""
    line = json.dumps(value)
    if not isinstance(value, (dict, list)) or len(line) + indent <= width:
        return line
    inner = " " * (indent + 2)
    if isinstance(value, dict):
        members = [inner + json.dumps(name) + ": " + laid(member, indent + 2) for name, member in value.items()]
        return "{\n" + ",\n".join(members) + "\n" + " " * indent + "}"
    lines = []
    for text in (laid(member, indent + 2) for member in value):
        if lines and "\n" not in lines[-1] + text and len(lines[-1]) + len(text) + 2 <= width:
            lines[-1] += ", " + text
        else:
            lines.append(inner + text)
    return "[\n" + ",\n".join(lines) + "\n" + " " * indent + "]"


def write(name, record):
    """Writes a definition file of the figures."""
    with open(os.path.join(FIGURES, name), "w", encoding="utf-8", newline="\n") as output:
        output.write(laid(record) + "\n")


def sheet_files(images, template):
    """Writes the definition of each sheet: its grid, its pivot, and the azure army for what a soldier wears."""
    for name, record in SHEETS.items():
        definition = {"format": "lionengine.sheet", "version": 1,
                      "comment": " ".join(record["draw"].__doc__.split()),
                      "image": "figures/%s.png" % name,
                      "cellWidth": record["cell"][0], "cellHeight": record["cell"][1],
                      "pivotX": record["pivot"][0], "pivotY": record["pivot"][1]}
        if name in WORN and set(images[name].get_flattened_data()) & set(template):
            definition["templates"] = {"azure": {"#%02X%02X%02X" % source[:3]: "#%02X%02X%02X" % target[:3]
                                                 for source, target in template.items()}}
        write(name + ".json", definition)


def thinned(track):
    """The keys of a value over the time, (time, numbers), without those that the line between their neighbors gives:
    within four tenths of a degree or of a pixel."""
    if len(track) < 3:
        return track
    (start, first), (end, last) = track[0], track[-1]
    worst, place = 0.4, None
    for index in range(1, len(track) - 1):
        time, values = track[index]
        weight = (time - start) / (end - start)
        off = max(abs(a + (b - a) * weight - value) for a, b, value in zip(first, last, values))
        if off > worst:
            worst, place = off, index
    if place is None:
        return [track[0], track[-1]]
    return thinned(track[:place + 1])[:-1] + thinned(track[place:])


def unwound(track):
    """The turns of a track, each within half a turn of the one before, so that their lines can be compared."""
    result = []
    for time, (angle,) in track:
        if result:
            before = result[-1][1][0]
            angle = before + (angle - before + 180) % 360 - 180
        result.append((time, (angle,)))
    return result


def moved(name, spot):
    """How far a pose moves the joint of a bone, as drawn (Y down); None for a bone that only turns."""
    if name == "hips":
        return spot[0], -spot[1]
    if name == "turn":
        return spot[2] * TURN, 0
    if name in SHOULDERS:
        return spot[2] * SHOULDERS[name], 0
    return None


def bone_keys(name, keys):
    """The keys of a bone over the baked poses of an animation; None for a bone that stays at rest."""
    tracks = [thinned(unwound([(time, (turns[name],)) for time, _, turns in keys]))]
    moving = moved(name, keys[0][1]) is not None
    if moving:
        tracks.append(thinned([(time, moved(name, spot)) for time, spot, _ in keys]))
    times = sorted({time for track in tracks for time, _ in track})
    if all(max(abs(number) for number in values) < 0.05 for track in tracks for _, values in track):
        return None
    poses = {time: (spot, turns) for time, spot, turns in keys}
    result, before = [], None
    for time in times:
        spot, turns = poses[time]
        turn = turns[name] if before is None else before + (turns[name] - before + 180) % 360 - 180
        before = turn
        entry = {"time": round(time, 4), "rotation": rounded(turn)}
        if moving:
            entry.update(zip("xy", map(rounded, moved(name, spot))))
        result.append(entry)
    return result[:1] if all(dict(entry, time=0) == result[0] for entry in result) else result


def skeleton_file(frames):
    """Writes the skeleton of the soldiers: the bones, the slots with a picture for each piece of gear, the
    animations."""
    cells = {(name, frame["name"]): frame["cell"] for name in SHEETS for frame in frames[name]}
    slots = []
    for slot, bone, name, frame in SLOTS:
        kind = next((kind for kind in GEAR if "{%s}" % kind in frame), None)
        choices = {choice: frame.format(**{kind: choice}) for choice in GEAR[kind]} if kind else {frame: frame}
        slots.append({"name": slot, "bone": bone, "empty": slot.startswith(("wound", "shield")),
                      "attachments": {choice: {"sheet": "figures/%s.json" % name, "frame": cells[name, picture]}
                                      for choice, picture in choices.items()}})
    moves = {}
    for name, move in animations().items():
        keys = baked(move["keys"])
        tracks = {bone: bone_keys(bone, keys) for bone in BONES}
        moves[name] = {"duration": move["keys"][-1][0], "loop": "loop" if move["loop"] else "once",
                       "bones": {bone: track for bone, track in tracks.items() if track}}
    write("soldier.json", {
        "format": "lionengine.skeleton", "version": 1,
        "comment": "A soldier of Crimson Fell, facing right, 64 pixels a meter; the origin is the ground under him.",
        "bones": [dict({"name": bone}, **dict({"parent": parent} if parent else {}, x=x, y=y))
                  for bone, (parent, x, y) in BONES.items()],
        "slots": slots, "animations": moves})


def chips(angle, army):
    """The splinters a shield throws, mostly before its soldier: they bounce, lie a while, then fade."""
    return {
        "comment": "Splinters of a shield of the %s army under a blow: they fly before it, bounce, lie on the ground, "
                   "then fade." % army,
        "area": {"shape": "RECTANGLE", "width": 0.1, "height": 0.5}, "direction": {"angle": angle, "spread": 140},
        "speed": [1.2, 4.0], "life": [4.0, 6.0], "gravity": [0, -15],
        "ground": {"contact": "STAY", "bounces": 3, "restitution": 0.36, "friction": 0.64},
        "size": {"start": 0.3125, "end": 0.3125}, "opacity": {"start": 1, "end": 0}, "easing": "CUBIC_IN",
        "rotation": {"start": [0, 360], "spin": [-900, 900]}, "frames": {"first": 0, "last": 3, "choice": "RANDOM"}}


def dust(comment, width, size, speed):
    """The dust raised over a width of the ground."""
    return {
        "comment": comment, "area": {"shape": "RECTANGLE", "width": width, "height": 0.08},
        "direction": {"angle": 90, "spread": 200}, "speed": speed, "life": [0.36, 0.46], "drag": 3,
        "size": {"start": size, "end": size}, "opacity": {"start": 1, "end": 0}, "easing": "CUBIC_IN",
        "frames": {"first": 0, "last": 5, "choice": "LIFE"}}


def flash(comment, size):
    """The flash of two weapons that meet."""
    return {
        "comment": comment, "speed": 0, "life": 0.17, "size": {"start": size, "end": size},
        "rotation": {"start": [0, 360]}, "frames": {"first": 0, "last": 4, "choice": "LIFE"}}


# What a blow throws, one particle file each. The view gives them the light of the hour, but for the sparks, the glints
# and the flashes, which give their own.
SPRAYS = {
    "sparks-spray.json": {
        "comment": "Sparks of steel on steel: hot points thrown in every direction, that fall and die.",
        "direction": {"angle": 90, "spread": 300}, "speed": [2.0, 6.5], "life": [0.14, 0.42], "gravity": [0, -12],
        "drag": 1.5, "size": {"start": [0.03, 0.07], "end": 0.016}, "color": {"start": "#FFF6C4", "end": "#EC6824"},
        "opacity": {"start": 1, "end": 0.2}, "easing": "QUAD_OUT", "blend": "ADDITIVE"},
    "glints-spray.json": {
        "comment": "Glints of steel among the sparks: small stars that open and die where they are thrown.",
        "direction": {"angle": 90, "spread": 360}, "speed": [0.4, 2.4], "life": [0.10, 0.24], "drag": 5,
        "size": {"start": [0.14, 0.26], "end": 0.1}, "frames": {"first": 0, "last": 3, "choice": "LIFE"},
        "blend": "ADDITIVE"},
    "embers-spray.json": {
        "comment": "Embers of a special blow that lands: they fly up and out, and die as they fall.",
        "direction": {"angle": 80, "spread": 170}, "speed": [1.6, 5.8], "life": [0.24, 0.48], "gravity": [0, -9],
        "drag": 1.2, "size": {"start": [0.03, 0.07], "end": 0.016}, "color": {"start": "#FFC24A", "end": "#E0300E"},
        "opacity": {"start": 1, "end": 0.3}, "easing": "QUAD_OUT", "blend": "ADDITIVE"},
    "flash-spray.json": flash("The flash of a blow on a shield or on a weapon.", [0.55, 0.8]),
    "great-flash-spray.json": flash("The flash of a parry, or of two strikes that meet.", [1.0, 1.2]),
    "step-dust-spray.json": dust("The dust of a step and of a hop.", 0.2, [0.18, 0.28], [0, 0.3]),
    "dust-spray.json": dust("The dust of a landing, and of each part of a body that falls.", 0.8, [0.5, 0.7],
                            [0.1, 0.9]),
    "chips-crimson-spray.json": chips(65, "crimson"),
    "chips-azure-spray.json": chips(115, "azure"),
    "iron-spray.json": dict(chips(90, "crimson"), frames={"first": 4, "last": 5, "choice": "RANDOM"},
                            comment="The rim and the boss of a shield that breaks, bare iron for both armies."),
    "blood-spray.json": {
        "comment": "Drops of blood drawn out along their way, each on its own beside that of the blow, until they "
                   "fall on the ground.",
        "area": {"shape": "CIRCLE", "width": 0.1, "height": 0.1}, "direction": {"angle": 90, "spread": 360},
        "speed": [0.3, 2.0], "life": 3, "gravity": [0, -13], "size": {"start": 0.25, "end": 0.25},
        "rotation": {"aligned": True}, "frames": {"first": 0, "last": 2, "choice": "RANDOM"}},
    "clots-spray.json": {
        "comment": "Clots among the drops of blood; they leave the largest spots.",
        "area": {"shape": "CIRCLE", "width": 0.1, "height": 0.1}, "direction": {"angle": 90, "spread": 360},
        "speed": [0, 1.4], "life": 3, "gravity": [0, -13], "size": {"start": 0.25, "end": 0.25},
        "rotation": {"start": [0, 360], "spin": [-400, 400]}, "frames": {"first": 3, "last": 4, "choice": "RANDOM"}},
    "splash-spray.json": {
        "comment": "A splash of blood on the ground.", "speed": 0, "life": 0.34,
        "size": {"start": [0.45, 0.78], "end": [0.45, 0.78]}, "frames": {"first": 0, "last": 5, "choice": "LIFE"}},
}


def spray_files():
    """Writes the particle definitions."""
    for name, definition in SPRAYS.items():
        write(name, dict({"format": "lionengine.particles", "version": 1}, **definition))


def check():
    """Reports a pose that a limb cannot reach, or that sinks a joint or the point of the weapon into the ground."""
    for name, move in animations().items():
        for time, _, state in move["keys"]:
            angles, places, short = solve(state)
            if short > 2.5:
                print("%s at %.2f: a limb is %.1f pixels short" % (name, time, short))
            tip = places["hand-near"][1] + turned(0, -56, angles["hand-near"])[1]
            lows = dict({bone: places[bone][1] for bone in BONES if bone != "turn"}, weapon=tip + 4)
            for bone, height in lows.items():
                if height < 1.5:
                    print("%s at %.2f: %s is in the ground, at %.1f" % (name, time, bone, height))


def main():
    """Writes the images, the definition files and their provenance; the previews when asked."""
    parser = argparse.ArgumentParser(description="Generates the soldiers of Crimson Fell.")
    parser.add_argument("--preview", metavar="FOLDER", help="also draws contact sheets into a folder")
    options = parser.parse_args()
    os.makedirs(FIGURES, exist_ok=True)
    sheets, azure, frames = {}, [], {}
    for name in SHEETS:
        sheets[name], frames[name] = assemble(name, CRIMSON)
        if name in WORN:
            azure.append((sheets[name], assemble(name, AZURE)[0]))
        sheets[name].save(os.path.join(FIGURES, name + ".png"))
    template = army_template(azure)
    sheet_files(sheets, template)
    skeleton_file(frames)
    spray_files()
    provenance()
    check()
    if options.preview:
        previews(options.preview, sheets, frames, template)
    return 0


if __name__ == "__main__":
    sys.exit(main())
