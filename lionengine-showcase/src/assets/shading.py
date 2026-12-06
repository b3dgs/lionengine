#!/usr/bin/env python3
"""Lighting of the pixel art of the showcase games, shared by the generator scripts of this folder.

Not run by itself: the generator scripts load it by its path, as they load one another. Python 3 with Pillow, nothing
third-party, no generative model: every pixel comes from the shapes the scripts draw and from the rules below, so the
result is deterministic.

A sprite is drawn part by part on a Lit canvas. Each part is a volume: its pixels are lit from the top left as a rounded
shape, in a few whole levels (no gradient, no blending), and it drops a small shadow on the parts drawn before it. A
level moves a color along a ramp: lighter and warmer toward the light, darker and cooler away from it. The canvas keeps
the flat color and the level of each pixel apart until the end, so a color and a level always give the same pixel: a
sheet whose colors are mapped by a template of its definition lists the ramp of each mapped color (see template()).
"""
import random

from PIL import Image, ImageDraw

CLEAR = (0, 0, 0, 0)
LEVELS = 3


def clamp(value, low=0, high=255):
    """A value kept inside a range."""
    return max(low, min(high, value))


def mix(first, second, weight):
    """A color between two colors: the first at 0, the second at 1; the alpha of the first is kept."""
    return tuple(int(round(a + (b - a) * weight)) for a, b in zip(first[:3], second[:3])) + tuple(first[3:4])


class Light:
    """A light: where it comes from, its color and the color of its shadows.

    direction: the light on the picture plane (x to the right, y down) and its height toward the viewer.
    glow: the color the lit side goes to. dusk: the factors of red, green and blue of the shaded side (a factor
    above the others tints the shadows). gains and falls: how far a level goes, from 1 to LEVELS.
    """

    def __init__(self, direction=(-0.52, -0.66, 0.54), glow=(255, 244, 206), dusk=(0.70, 0.69, 0.86),
                 gains=(0.24, 0.46, 0.72), falls=(1.0, 1.75, 2.6), near=0.10, far=0.22, deep=0.56):
        length = sum(value * value for value in direction) ** 0.5
        self.direction = tuple(value / length for value in direction)
        self.glow = glow
        self.dusk = dusk
        self.gains = gains
        self.falls = falls
        self.near = near
        self.far = far
        self.deep = deep

    def ramp(self, color, level):
        """The color of a level: 0 is the color itself, above it the lit side, below it the shaded side."""
        level = clamp(level, -LEVELS, LEVELS)
        if level == 0:
            return color
        red, green, blue = color[:3]
        if level > 0:
            gain = self.gains[level - 1]
            lit = mix((red, green, blue), self.glow, gain)
            # A highlight keeps some of the color: saturated colors bleach less than gray ones.
            top = max(red, green, blue)
            if top > 0:
                keep = (top - min(red, green, blue)) / top * 0.35
                lit = mix(lit, tuple(clamp(int(value * (1.0 + gain))) for value in (red, green, blue)), keep)
            return tuple(lit[:3]) + tuple(color[3:4])
        fall = self.falls[-level - 1]
        return tuple(clamp(int(round(value * factor ** fall))) for value, factor in
                     zip((red, green, blue), self.dusk)) + tuple(color[3:4])

    def ramps(self, color):
        """Every color of the ramp of a color, from the darkest to the lightest."""
        return [self.ramp(color, level) for level in range(-LEVELS, LEVELS + 1)]


SUN = Light()


def distances(fill, width, height, closed=True):
    """The distance of each pixel of a mask to the nearest pixel outside it, in pixels (a chamfer 3-4 distance).
    closed: the border of the image counts as outside, as for a sprite; not for a tile, whose matter goes on."""
    far = 10 ** 6
    edge = 0 if closed else far
    result = [[far if fill[y][x] else 0 for x in range(width)] for y in range(height)]
    for y in range(height):
        row = result[y]
        above = result[y - 1] if y > 0 else None
        for x in range(width):
            if row[x]:
                best = row[x]
                best = min(best, (row[x - 1] if x > 0 else edge) + 3)
                if above is None:
                    best = min(best, edge + 3)
                else:
                    best = min(best, above[x] + 3, (above[x - 1] if x > 0 else edge) + 4,
                               (above[x + 1] if x < width - 1 else edge) + 4)
                row[x] = best
    for y in range(height - 1, -1, -1):
        row = result[y]
        below = result[y + 1] if y < height - 1 else None
        for x in range(width - 1, -1, -1):
            if row[x]:
                best = row[x]
                best = min(best, (row[x + 1] if x < width - 1 else edge) + 3)
                if below is None:
                    best = min(best, edge + 3)
                else:
                    best = min(best, below[x] + 3, (below[x + 1] if x < width - 1 else edge) + 4,
                               (below[x - 1] if x > 0 else edge) + 4)
                row[x] = best
    return [[value / 3.0 for value in row] for row in result]


def relief(fill, width, height, depth, closed=True):
    """The height of a rounded volume over a mask: 0 outside, a quarter circle rising over `depth` pixels from the
    edge, flat beyond. depth None takes the widest half thickness of the mask, at most 7 pixels."""
    reach = distances(fill, width, height, closed)
    if depth is None:
        widest = max((value for row in reach for value in row if value < 10 ** 5), default=1.0)
        depth = clamp(widest, 1.5, 7.0)
    heights = []
    for row in reach:
        line = []
        for value in row:
            t = min(value, depth) / depth
            line.append(depth * (1.0 - (1.0 - t) ** 2) ** 0.5)
        heights.append(line)
    return heights


def levels_of(heights, fill, width, height, light, closed=True):
    """The level of each pixel of a mask from the slope of its relief toward the light."""
    lx, ly, lz = light.direction
    result = [[0] * width for _ in range(height)]
    for y in range(height):
        for x in range(width):
            if not fill[y][x]:
                continue
            here = heights[y][x]
            left = heights[y][x - 1] if x > 0 else (0.0 if closed else here)
            right = heights[y][x + 1] if x < width - 1 else (0.0 if closed else here)
            up = heights[y - 1][x] if y > 0 else (0.0 if closed else here)
            down = heights[y + 1][x] if y < height - 1 else (0.0 if closed else here)
            gx, gy = (right - left) / 2.0, (down - up) / 2.0
            length = (gx * gx + gy * gy + 1.0) ** 0.5
            delta = (-gx * lx - gy * ly + lz) / length - lz
            if delta > light.far:
                level = 2
            elif delta > light.near:
                level = 1
            elif delta < -light.deep:
                level = -2
            elif delta < -light.far:
                level = -1
            else:
                level = 0
            result[y][x] = level
    return result


class Lit:
    """A canvas on which a sprite is drawn part by part, then lit.

    part(): a volume, lit as a rounded shape, dropping a shadow on what lies under it.
    paint(): a mark on what is already drawn (a stripe, a patch of fur): it takes the light of the volume under it.
    flat(): a detail that keeps its exact color (an eye, a glint).
    Each returns an ImageDraw to draw with the flat colors; image() ends the drawing and returns the lit picture.
    wrap: the picture repeats side by side (a tile, a background strip), so a shadow leaving by the right side comes
    back by the left one.
    """

    def __init__(self, width, height=None, light=SUN, outline=None, selout=0.5, wrap=False):
        self.width, self.height = width, height or width
        self.light = light
        self.wrap = wrap
        self.outlines = set() if outline is None else {tuple(outline)}
        self.selout = selout
        self.base = Image.new("RGBA", (self.width, self.height), CLEAR)
        self.level = [[0] * self.width for _ in range(self.height)]
        self.lock = [[False] * self.width for _ in range(self.height)]
        self.edge = [[False] * self.width for _ in range(self.height)]
        self.pending = None

    def begin(self, kind, **options):
        """Starts a layer, after ending the one being drawn."""
        self.commit()
        layer = Image.new("RGBA", (self.width, self.height), CLEAR)
        self.pending = (kind, layer, options)
        return ImageDraw.Draw(layer)

    def part(self, depth=None, cast=1, shift=0, closed=True, soft=False):
        """A volume. depth: the pixels over which its edge rounds (None: from its thickness). cast: the length of
        the shadow it drops down and right on the parts under it. shift: levels added to the whole part (a far limb
        is darker). closed: the border of the image is an edge of the part. soft: no level beyond 1 either way."""
        return self.begin("part", depth=depth, cast=cast, shift=shift, closed=closed, soft=soft)

    def paint(self):
        """A mark on what is drawn: it keeps the level of the pixels it covers."""
        return self.begin("paint")

    def flat(self):
        """A detail that keeps its exact colors."""
        return self.begin("flat")

    def layer(self):
        """The image of the layer being drawn, for pixel work."""
        return self.pending[1]

    def stamp(self, image, kind="part", offset=(0, 0), **options):
        """Adds a ready image as a layer; the options are those of part()."""
        if kind == "part":
            self.part(**options)
        else:
            self.begin(kind)
        self.pending[1].alpha_composite(image, offset)
        self.commit()

    def commit(self):
        """Ends the layer being drawn: lights it and lays it on the canvas."""
        if self.pending is None:
            return
        kind, layer, options = self.pending
        self.pending = None
        box = layer.getbbox()
        if box is None:
            return
        left, top = max(0, box[0] - 1), max(0, box[1] - 1)
        right, bottom = min(self.width, box[2] + 1), min(self.height, box[3] + 1)
        if self.wrap:
            left, right = 0, self.width
        width, height = right - left, bottom - top
        source = layer.load()
        base = self.base.load()
        solid = [[source[left + x, top + y][3] == 255 for x in range(width)] for y in range(height)]
        levels = None
        if kind == "part":
            fill = [[solid[y][x] and source[left + x, top + y] not in self.outlines for x in range(width)]
                    for y in range(height)]
            closed = options["closed"]
            heights = relief(fill, width, height, options["depth"], closed)
            levels = levels_of(heights, fill, width, height, self.light, closed)
            cast = options["cast"]
            if cast:
                self.drop(solid, left, top, width, height, cast)
        for y in range(height):
            for x in range(width):
                pixel = source[left + x, top + y]
                if pixel[3] == 0:
                    continue
                px, py = left + x, top + y
                if pixel[3] < 255:
                    under = base[px, py]
                    if under[3] == 0:
                        base[px, py] = pixel
                    else:
                        alpha = pixel[3] / 255.0
                        base[px, py] = mix(under, pixel, alpha)[:3] + (max(under[3], pixel[3]),)
                    continue
                base[px, py] = pixel
                outline = pixel in self.outlines
                if kind == "paint":
                    self.edge[py][px] = outline
                    continue
                self.edge[py][px] = outline
                if kind == "flat" or outline:
                    self.level[py][px] = 0
                    self.lock[py][px] = kind == "flat"
                else:
                    level = levels[y][x]
                    if options["soft"]:
                        level = clamp(level, -1, 1)
                    self.level[py][px] = clamp(level + options["shift"], -LEVELS, LEVELS)
                    self.lock[py][px] = False

    def drop(self, solid, left, top, width, height, cast):
        """Darkens by one level the pixels of the canvas that lie in the shadow of a part: down and right of it."""
        base = self.base.load()
        for y in range(height + cast):
            for x in range(width + cast):
                px, py = left + x, top + y
                if px >= self.width or py >= self.height or base[px, py][3] == 0:
                    continue
                if y < height and x < width and solid[y][x]:
                    continue
                shaded = False
                for step in range(1, cast + 1):
                    sx, sy = x - step, y - step
                    if self.wrap:
                        sx %= width
                    if 0 <= sx < width and 0 <= sy < height and solid[sy][sx]:
                        shaded = True
                        break
                if shaded and not self.lock[py][px]:
                    self.level[py][px] = clamp(self.level[py][px] - 1, -LEVELS, LEVELS)

    def outline(self, color, inner=False):
        """Adds a one-pixel outline around what is drawn so far (inner: on its own outer pixels instead)."""
        self.commit()
        self.outlines.add(tuple(color))
        base = self.base.load()
        marks = []
        for y in range(self.height):
            for x in range(self.width):
                opaque = base[x, y][3] != 0
                if opaque == inner:
                    for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                        nx, ny = x + dx, y + dy
                        inside = 0 <= nx < self.width and 0 <= ny < self.height
                        other = inside and base[nx, ny][3] != 0
                        if (inner and not other) or (not inner and other):
                            marks.append((x, y))
                            break
        for x, y in marks:
            base[x, y] = tuple(color)
            self.level[y][x] = 0
            self.lock[y][x] = False
            self.edge[y][x] = True

    def grain(self, seed, density, down=1, up=1, box=None, only=None):
        """Roughens what is drawn: moves random pixels by one level, darker (down) or lighter (up) in that ratio.
        only: the flat colors the grain may touch."""
        self.commit()
        rng = random.Random(seed)
        base = self.base.load()
        left, top, right, bottom = box or (0, 0, self.width, self.height)
        wanted = None if only is None else {tuple(color) for color in only}
        for y in range(top, bottom):
            for x in range(left, right):
                roll, pick = rng.random(), rng.random()
                if base[x, y][3] != 255 or self.lock[y][x] or self.edge[y][x] or roll >= density:
                    continue
                if wanted is not None and base[x, y] not in wanted:
                    continue
                step = -1 if pick * (down + up) < down else 1
                self.level[y][x] = clamp(self.level[y][x] + step, -LEVELS, LEVELS)

    def shift(self, points, step):
        """Moves pixels by a number of levels: a hand-placed highlight (above 0) or crease (below 0)."""
        self.commit()
        base = self.base.load()
        for x, y in points:
            if 0 <= x < self.width and 0 <= y < self.height and base[x, y][3] and not self.lock[y][x]:
                self.level[y][x] = clamp(self.level[y][x] + step, -LEVELS, LEVELS)

    def shade(self, test, step):
        """Moves by a number of levels every drawn pixel for which test(x, y) holds."""
        self.commit()
        self.shift([(x, y) for y in range(self.height) for x in range(self.width) if test(x, y)], step)

    def image(self):
        """The lit picture."""
        self.commit()
        result = Image.new("RGBA", (self.width, self.height), CLEAR)
        pixels = result.load()
        base = self.base.load()
        for y in range(self.height):
            for x in range(self.width):
                color = base[x, y]
                if color[3] == 0:
                    continue
                if self.edge[y][x]:
                    pixels[x, y] = self.rim(base, x, y, color)
                elif self.lock[y][x]:
                    pixels[x, y] = color
                else:
                    pixels[x, y] = self.light.ramp(color, self.level[y][x])
        return result

    def rim(self, base, x, y, color):
        """The color of an outline pixel: the outline tinted by the darkest shade of the matter beside it, lighter
        where it faces the light (selective outline); the plain outline when the canvas asks for none."""
        if not self.selout:
            return color
        near = None
        for dx, dy in ((1, 0), (0, 1), (-1, 0), (0, -1)):
            nx, ny = x + dx, y + dy
            if 0 <= nx < self.width and 0 <= ny < self.height:
                other = base[nx, ny]
                if other[3] == 255 and not self.edge[ny][nx] and not self.lock[ny][nx]:
                    near = other
                    break
        if near is None:
            return color
        open_up = y == 0 or base[x, y - 1][3] == 0
        open_left = x == 0 or base[x - 1, y][3] == 0
        facing = open_up or open_left
        tinted = self.light.ramp(near, -3 if not facing else -2)
        return mix(color, tinted, self.selout * (1.2 if facing else 0.8))


def template(light, mapping):
    """The entries of a sheet template for colors lit by a light: each level of a key color goes to the same level of
    its target. mapping: {key color: target color}; returns {(r, g, b): (r, g, b)}. Two key colors whose ramps share
    a shade with different targets are refused: the sheet could not tell them apart."""
    entries = {}
    for key, target in mapping.items():
        for level in range(-LEVELS, LEVELS + 1):
            source, result = light.ramp(tuple(key), level)[:3], light.ramp(tuple(target), level)[:3]
            if source in entries and entries[source] != result:
                raise ValueError("two template colors share the shade %r" % (source,))
            entries[source] = result
    return entries
