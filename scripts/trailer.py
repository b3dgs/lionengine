#!/usr/bin/env python3
"""Draw the trailer of a game from an edit list: frames composed at 60 a second from recorded clips, with the music.

Usage (Python 3 with numpy and Pillow, scipy for the sound of the game, and ffmpeg):
  python3 -I scripts/trailer.py edit.json out.mp4                    the whole trailer
  python3 -I scripts/trailer.py edit.json out.mp4 --from 28 --to 40  a part, with its sound
  python3 -I scripts/trailer.py edit.json out.mp4 --profile small    with the values of the profile "small"
  python3 -I scripts/trailer.py edit.json out.mp4 --pix yuv444p --crf 8   a colour for each pixel (pixel art)
  python3 -I scripts/trailer.py edit.json out.mp4 --pix rgb          lossless, to encode it again later
  python3 -I scripts/trailer.py edit.json out.mp4 --music other.wav  another music file on the same bars
  python3 -I scripts/trailer.py edit.json dir --stills 9.9,b21,31    pictures at these times (PNG), into dir
  python3 -I scripts/trailer.py edit.json sheet.png --proof          one picture per shot (its middle), as a sheet
  python3 -I scripts/trailer.py edit.json --plan                     the shots with their times, nothing drawn
Other options: --crf (20), --preset (medium), --tune; for --proof: --cols (6), --width (480), --at 0.2,0.8.

Everything that can change in a trailer is in the edit list: this file only knows how to draw it. Paths are relative
to the edit list. Its keys:

  "resources"  the folder of the fonts and the images of the texts (the resources of the game).
  "frame"      {"size": [1280, 720], "layout": 1280, "steps": 60, "snap": true, "kinds": {"take": "null"}}: the size
               of the picture, the width the places and sizes of the list are written for (the size by default), the
               steps of the game in a second of a clip (60), times rounded to a frame (false), and for each kind of
               clip the ffmpeg chain that brings it to the picture, or [chain, [width, height]] for a clip placed
               inside it ("window", "bands"). A chain can hold {crop_y}, the "crop_y" of the shot.
  "profiles"   {"<name>": {...}}: for --profile <name>, the keys of "frame" that change, and "styles" and "grades"
               whose values replace those of the list. A shot, a text or a band label can hold a key named as a
               profile, with the values that replace its own for it.
  "music"      {"file", "bar_seconds", "start_bar", "fade_out"}: a WAV file, the length of a bar, the number of the
               bar at its start and the seconds of the fade at the end.
  "sound"      {"level": 0, "music": 0, "loudness": -14, "ceiling": -2.5}: mixes the sound of the game of the shots
               under the music (levels in dB, null for no sound by default), with a limiter, at that loudness (LUFS).
               A clip names its sound ("sound": a WAV file of 48 kHz, as long as the clip) and a shot can set its
               level ("sound": -6, or null). Without this key the sound is the music alone.
  "duration"   the length of the trailer.
  "clips"      {"<name>": {"file", "kind", "first": the step of its first frame (0), "fps" (60), "sound"}}.
  "grades"     {"<name>": an ffmpeg chain of colour}.
  "fonts"      {"<name>": {"fnt", "png"} (a bitmap font with its description) or {"sheet", "cell": [8, 12], "first":
               32, "columns": 16} (cells of one size)}.
  "styles"     {"<name>": {"font", "scale", "tracking", "fill" (gold, white, red, blue), "outline", "drop", "edge"}},
               or with "paint": "flat" letters of one "colour" by whole pixels, an "edge" around them or, with
               "shade": true, under them.
  "shots"      each {"at", "clip", "step"} shows a clip from that step until the next shot. Also "type" (black,
               clip, window, bands), "dissolve" (seconds, from the shot before), "speed", "grade", "crop" ([width,
               height, x, y] of the clip on the whole picture), "reveal", "label", "hit" and "hit_at" (that step of
               the clip at that time, instead of "step"), "fade_in", "fade_out" and "flash" (seconds), "sound".
  "texts"      each {"from", "to", "pos", "lines": [{"text", "style"}]}, with "align", "gap", "in", "out", "slide";
               "ribbon": {"band", "border", "edge"} draws the lines on a band; "stack": [{"image", "scale",
               "shadow"}, {"lines"}] puts pictures and lines one under the other; "image" and "scale" a picture;
               "dim": 0.4 darkens the picture under the text. "pos" is a name (lower-left, middle-center, top-right
               ...) or [x, y, anchor], the anchor made of t, m or b and l, c or r.
  "flashes"    each {"at", "strength", "decay"}; "fades": each {"from", "to", "dir": "in" or "out"}.

Times: seconds (a number) or bars of the music, "b83" (the start of the bar 83), "b83+4" (4 eighth notes later),
"b83+4+0.05" (and 0.05 second later).
"""
import json
import math
import os
import subprocess
import sys

try:
    import numpy as np
    from PIL import Image, ImageFilter
except ImportError:  # the edit list is read and planned without them (scripts/test-ci.py)
    np = Image = ImageFilter = None

W, H, FPS = 1920, 1080, 60
RATE = 48000
# pixels of the frame for one unit of the layout of the edit list
U = 1.0
# the ffmpeg chain of each kind of clip, and the size of those placed inside the frame
CHAINS = {}


def setup(frame):
    """Chooses the size of the frames from the frame of an edit list."""
    global W, H, U, CHAINS
    W, H = frame['size']
    U = W / float(frame.get('layout', W))
    CHAINS = {kind: (chain, None) if isinstance(chain, str) else (chain[0], tuple(chain[1]))
              for kind, chain in frame['kinds'].items()}


def px(v, least=0):
    """Pixels of the frame for a length of the layout."""
    return max(least, int(round(v * U)))


class Edit:
    """The edit list and its time base."""

    def __init__(self, path, profile=None):
        self.root = os.path.dirname(os.path.abspath(path))
        with open(path, encoding='utf-8') as f:
            self.data = json.load(f)
        self.profile = profile
        profiles = self.data.get('profiles', {})
        if profile is not None and profile not in profiles:
            raise SystemExit('trailer: no profile %r in the edit list (%s)' % (profile, ', '.join(profiles) or 'none'))
        own = profiles.get(profile, {})
        frame = dict(self.data['frame'])
        frame.update({key: value for key, value in own.items() if key not in ('styles', 'grades')})
        self.frame = frame
        # steps of the game in a second of a clip, and times rounded to a frame or not
        self.steps = float(frame.get('steps', 60))
        self.snap = bool(frame.get('snap', False))
        for name, values in own.get('styles', {}).items():
            self.data['styles'][name].update(values)
        self.data.setdefault('grades', {}).update(own.get('grades', {}))
        for entry in self.data['shots'] + self.data.get('texts', []):
            self.own(entry)
            for label in entry.get('band_labels', []):
                self.own(label)
        m = self.data['music']
        self.bar = m['bar_seconds']
        self.bar0 = m['start_bar']
        self.clips = self.data['clips']
        self.grades = self.data.get('grades', {})
        self.styles = self.data['styles']
        self.duration = self.sec(self.data['duration'])
        shots = self.data['shots']
        for s in shots:
            s['_at'] = self.sec(s['at'])
            if 'hit' in s:
                # the step "hit" of the clip is shown at the time "hit_at"
                s['step'] = s['hit'] - (self.sec(s['hit_at']) - s['_at']) * self.steps * s.get('speed', 1.0)
        shots.sort(key=lambda s: s['_at'])
        for i, s in enumerate(shots):
            s['_end'] = shots[i + 1]['_at'] if i + 1 < len(shots) else self.duration
            s['_tail'] = shots[i + 1].get('dissolve', 0.0) if i + 1 < len(shots) else 0.0
        self.shots = shots

    def own(self, entry):
        """The values of an entry for the profile replace its own; the ones of the other profiles go."""
        values = entry.get(self.profile) if self.profile else None
        for name in self.data.get('profiles', {}):
            entry.pop(name, None)
        if values:
            entry.update(values)

    def sec(self, v):
        if isinstance(v, (int, float)):
            t = float(v)
        else:
            parts = v.split('+')
            t = (float(parts[0][1:]) - self.bar0) * self.bar
            if len(parts) > 1:
                t += float(parts[1]) * self.bar / 8.0
            if len(parts) > 2:
                t += float(parts[2])
        return round(t * FPS) / FPS if self.snap else t

    def path(self, name):
        return name if os.path.isabs(name) else os.path.join(self.root, name)


class Stream:
    """Frames of one clip from a step, scaled by ffmpeg, read one by one."""

    def __init__(self, edit, clip, step, crop_y=0, grade=None, speed=1.0, crop=None):
        c = edit.clips[clip]
        fps = c.get('fps', 60)
        frame = int(round((step - c.get('first', 0)) / edit.steps * fps))
        ss = max(0.0, (frame - 0.5) / fps)
        chain, size = CHAINS[c['kind']]
        size = size or (W, H)
        vf = []
        if speed != 1.0:
            vf.append('setpts=%.6f*PTS' % (1.0 / speed))
        if fps != 60 or speed != 1.0:
            vf.append('fps=60')
        if crop:
            # [width, height, x, y] of the clip, shown on the whole frame
            cw, ch, cx, cy = crop
            k = -(-W // cw)
            chain = 'crop=%d:%d:%d:%d,scale=%d:%d:flags=neighbor,scale=%d:%d:flags=area' % (cw, ch, cx, cy, cw * k, ch * k, W, H)
            size = (W, H)
        vf.append(chain.format(crop_y=crop_y))
        if grade:
            vf.append(edit.grades[grade])
        self.w, self.h = size
        cmd = ['ffmpeg', '-loglevel', 'error', '-ss', '%.6f' % ss, '-i', edit.path(c['file']), '-vf', ','.join(vf),
               '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-']
        self.p = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, bufsize=self.w * self.h * 3)
        self.buf = np.zeros((self.h, self.w, 3), np.uint8)
        self.view = memoryview(self.buf).cast('B')
        self.done = False

    def read(self):
        """Next frame; the last one again once the clip is over."""
        if not self.done:
            got = 0
            total = len(self.view)
            while got < total:
                n = self.p.stdout.readinto(self.view[got:])
                if not n:
                    self.done = True
                    break
                got += n
        return self.buf

    def close(self):
        try:
            self.p.stdout.close()
            self.p.kill()
            self.p.wait()
        except Exception:
            pass


def ease(x):
    x = min(1.0, max(0.0, x))
    return 1.0 - (1.0 - x) ** 3


def smooth(x):
    x = min(1.0, max(0.0, x))
    return x * x * (3 - 2 * x)


# ---------------------------------------------------------------------------------------------------------------------
# Texts, in the font of the game


class Font:
    def __init__(self, fnt, png):
        self.img = np.asarray(Image.open(png).convert('RGBA')).astype(np.float32) / 255.0
        self.chars = {}
        self.line = 23
        for line in open(fnt, encoding='utf-8'):
            if line.startswith('common'):
                self.line = int(line.split('lineHeight=')[1].split()[0])
            if line.startswith('char '):
                d = dict(p.split('=') for p in line.split()[1:] if '=' in p)
                self.chars[int(d['id'])] = {k: int(d[k]) for k in ('x', 'y', 'width', 'height', 'xoffset', 'yoffset',
                                                                     'xadvance')}

    def draw(self, text, tracking=0):
        """Alpha and light of a line at the size of the font."""
        width = 0
        for ch in text:
            c = self.chars.get(ord(ch), self.chars[32])
            width += c['xadvance'] + tracking
        width = max(1, width)
        alpha = np.zeros((self.line + 4, width + 4), np.float32)
        light = np.zeros_like(alpha)
        x = 0
        for ch in text:
            c = self.chars.get(ord(ch), self.chars[32])
            if c['width'] > 0:
                g = self.img[c['y']:c['y'] + c['height'], c['x']:c['x'] + c['width']]
                y0 = c['yoffset']
                x0 = x + c['xoffset']
                a = g[..., 3]
                l = g[..., :3].max(axis=2)
                h, w = a.shape
                region = alpha[y0:y0 + h, x0:x0 + w]
                h, w = region.shape
                alpha[y0:y0 + h, x0:x0 + w] = np.maximum(region, a[:h, :w])
                light[y0:y0 + h, x0:x0 + w] = np.maximum(light[y0:y0 + h, x0:x0 + w], (l * a)[:h, :w])
            x += c['xadvance'] + tracking
        return alpha, light


class GridFont:
    """A font made of cells of one size in a sheet, a row after the other."""

    def __init__(self, sheet, cell, first=32, columns=16):
        self.mask = np.asarray(Image.open(sheet).convert('RGBA'))[:, :, 3] > 127
        self.cell = cell
        self.first = first
        self.columns = columns

    def draw(self, text, tracking=0):
        """Alpha and light of a line at the size of the font, cut after its last letter."""
        cw, ch = self.cell
        alpha = np.zeros((ch, max(1, (cw + tracking) * len(text))), np.float32)
        for index, letter in enumerate(text):
            row, column = divmod(ord(letter) - self.first, self.columns)
            glyph = self.mask[row * ch:row * ch + ch, column * cw:column * cw + cw]
            if glyph.shape != (ch, cw):
                raise ValueError('no glyph for %r in %r' % (letter, text))
            alpha[:, index * (cw + tracking):index * (cw + tracking) + cw] = glyph
        while alpha.shape[1] > cw and not alpha[:, -1].any():
            alpha = alpha[:, :-1]
        return alpha, alpha


FILLS = {
    'gold': [(0.0, (255, 244, 190)), (0.45, (244, 190, 80)), (0.55, (214, 150, 48)), (1.0, (150, 84, 22))],
    'white': [(0.0, (255, 252, 240)), (1.0, (206, 198, 180))],
    'red': [(0.0, (255, 200, 170)), (0.5, (236, 96, 60)), (1.0, (140, 30, 20))],
    'blue': [(0.0, (220, 240, 255)), (0.5, (120, 180, 240)), (1.0, (50, 90, 170))],
}


def gradient(stops, n):
    out = np.zeros((n, 3), np.float32)
    for i in range(n):
        x = i / max(1, n - 1)
        for (x0, c0), (x1, c1) in zip(stops, stops[1:]):
            if x0 <= x <= x1:
                k = (x - x0) / max(1e-6, x1 - x0)
                out[i] = [c0[j] + (c1[j] - c0[j]) * k for j in range(3)]
                break
    return out


class Texts:
    """Blocks of text, drawn once."""

    def __init__(self, edit, resources):
        self.edit = edit
        self.fonts = {}
        self.resources = resources
        self.cache = {}

    def font(self, name):
        """A font of the game, or one the edit list describes under "fonts"."""
        if name not in self.fonts:
            fonts = self.edit.data.get('fonts', {})
            if name not in fonts:
                raise SystemExit('trailer: no font %r under "fonts" of the edit list' % name)
            f = fonts[name]
            if 'sheet' in f:
                self.fonts[name] = GridFont(os.path.join(self.resources, f['sheet']), f['cell'], f.get('first', 32),
                                            f.get('columns', 16))
            else:
                self.fonts[name] = Font(os.path.join(self.resources, f['fnt']), os.path.join(self.resources, f['png']))
        return self.fonts[name]

    def flat(self, text, s):
        """A line by whole pixels: letters of one colour, an edge around them or a shade under them."""
        scale = s['scale']
        alpha, _ = self.font(s['font']).draw(text, s.get('tracking', 0))
        mask = np.kron(alpha, np.ones((scale, scale), np.float32)) > 0.5
        h, w = mask.shape
        pad = scale
        a = np.zeros((h + 2 * pad, w + 2 * pad), np.float32)
        c = np.zeros((h + 2 * pad, w + 2 * pad, 3), np.float32)
        edge = np.array(s.get('edge', (34, 44, 78)), np.float32)
        if s.get('shade'):
            around = [(scale, 0)]
        else:
            around = [(dy, dx) for dy in (-scale, 0, scale) for dx in (-scale, 0, scale)]
        for dy, dx in around:
            region = a[pad + dy:pad + dy + h, pad + dx:pad + dx + w]
            region[mask] = 1.0
            c[pad + dy:pad + dy + h, pad + dx:pad + dx + w][mask] = edge
        a[pad:pad + h, pad:pad + w][mask] = 1.0
        c[pad:pad + h, pad:pad + w][mask] = np.array(s.get('colour', (250, 253, 252)), np.float32)
        return c, a, pad

    def line(self, text, style):
        s = self.edit.styles[style]
        if s.get('paint') == 'flat':
            return self.flat(text, s)
        font = self.font(s['font'])
        scale = s['scale']
        alpha, light = font.draw(text, s.get('tracking', 0))
        alpha = np.kron(alpha, np.ones((scale, scale), np.float32))
        light = np.kron(light, np.ones((scale, scale), np.float32))
        h, w = alpha.shape
        ramp = gradient(FILLS[s.get('fill', 'gold')], h)
        rgb = ramp[:, None, :] * np.maximum(0.55, light)[..., None]
        pad = s.get('outline', 3) + px(14, 4)
        canvas_a = np.zeros((h + 2 * pad, w + 2 * pad), np.float32)
        canvas_a[pad:pad + h, pad:pad + w] = alpha
        canvas_rgb = np.zeros((h + 2 * pad, w + 2 * pad, 3), np.float32)
        canvas_rgb[pad:pad + h, pad:pad + w] = rgb
        mask = Image.fromarray((canvas_a * 255).astype(np.uint8))
        r = s.get('outline', 3)
        outline = np.asarray(mask.filter(ImageFilter.MaxFilter(2 * r + 1))).astype(np.float32) / 255.0
        shadow = Image.new('L', mask.size, 0)
        shadow.paste(mask.filter(ImageFilter.MaxFilter(2 * r + 1)), (0, s.get('drop', 5)))
        shadow = np.asarray(shadow.filter(ImageFilter.GaussianBlur(max(0.8, 5 * U)))).astype(np.float32) / 255.0 * 0.75
        dark = np.array(s.get('edge', (24, 10, 6)), np.float32)
        # shadow, then outline, then glyph: premultiplied
        a = shadow
        c = np.zeros_like(canvas_rgb)
        a = outline + a * (1 - outline)
        c = dark[None, None, :] * outline[..., None] + c * (1 - outline[..., None])
        c = canvas_rgb * canvas_a[..., None] + c * (1 - canvas_a[..., None])
        a = canvas_a + a * (1 - canvas_a)
        return c, a, pad

    def block(self, lines, align='left', gap=6):
        key = json.dumps([lines, align, gap])
        if key in self.cache:
            return self.cache[key]
        parts = [self.line(l['text'], l['style']) for l in lines]
        width = max(p[0].shape[1] for p in parts)
        height = sum(p[0].shape[0] - 2 * p[2] for p in parts) + gap * (len(parts) - 1) + 2 * max(p[2] for p in parts)
        c = np.zeros((height, width, 3), np.float32)
        a = np.zeros((height, width), np.float32)
        y = max(p[2] for p in parts)
        for pc, pa, pad in parts:
            h, w = pa.shape
            x = 0 if align == 'left' else (width - w) // 2 if align == 'center' else width - w
            top = y - pad
            c[top:top + h, x:x + w] = pc + c[top:top + h, x:x + w] * (1 - pa[..., None])
            a[top:top + h, x:x + w] = pa + a[top:top + h, x:x + w] * (1 - pa)
            y += h - 2 * pad + gap
        self.cache[key] = (c, a)
        return self.cache[key]

    def ribbon(self, lines, r):
        """Lines on a band, as the header of a panel: an edge with open corners, a border, the band."""
        key = 'ribbon:' + json.dumps([lines, r], sort_keys=True)
        if key not in self.cache:
            parts = [self.line(l['text'], l['style']) for l in lines]
            unit = self.edit.styles[lines[0]['style']]['scale']
            gap = 2 * unit
            inner = [(c[pad:-pad, pad:-pad], a[pad:-pad, pad:-pad], pad) for c, a, pad in parts]
            # the shade under the letters is kept: one more unit under each line
            w = max(a.shape[1] for _, a, _ in inner) + 2 * (6 * unit + 2 * unit)
            h = sum(a.shape[0] for _, a, _ in inner) + gap * (len(inner) - 1) + 2 * (3 * unit + 2 * unit)
            c = np.zeros((h, w, 3), np.float32)
            a = np.ones((h, w), np.float32)
            c[:, :] = r.get('edge', (34, 44, 78))
            c[unit:h - unit, unit:w - unit] = r.get('border', (250, 240, 214))
            c[2 * unit:h - 2 * unit, 2 * unit:w - 2 * unit] = r.get('band', (24, 77, 130))
            for y, x in ((0, 0), (0, w - unit), (h - unit, 0), (h - unit, w - unit)):
                a[y:y + unit, x:x + unit] = 0.0
                c[y:y + unit, x:x + unit] = 0.0
            top = 3 * unit + 2 * unit
            for (pc, pa, pad), (fc, fa, _) in zip(inner, parts):
                ph, pw = pa.shape
                left = (w - pw) // 2
                # with its shade: the row under the line belongs to it
                fh = fa.shape[0] - pad
                region = c[top:top + fh, left - pad:left - pad + fa.shape[1]]
                alpha = fa[pad:pad + fh][..., None]
                region[:] = fc[pad:pad + fh] * alpha + region * (1 - alpha)
                top += ph + gap
            self.cache[key] = (c * a[..., None], a)
        return self.cache[key]

    def stack(self, parts, gap):
        """Pictures and blocks of lines one under the other, centred."""
        key = 'stack:' + json.dumps([parts, gap], sort_keys=True)
        if key not in self.cache:
            made = []
            for p in parts:
                if 'image' in p:
                    made.append(self.image(p['image'], p.get('scale', 4), p.get('shadow', True)))
                else:
                    made.append(self.block(p['lines'], p.get('align', 'center'), px(p.get('gap', 6), 1)))
            w = max(a.shape[1] for _, a in made)
            h = sum(a.shape[0] for _, a in made) + gap * (len(made) - 1)
            c = np.zeros((h, w, 3), np.float32)
            a = np.zeros((h, w), np.float32)
            top = 0
            for pc, pa in made:
                left = (w - pa.shape[1]) // 2
                c[top:top + pa.shape[0], left:left + pa.shape[1]] = pc
                a[top:top + pa.shape[0], left:left + pa.shape[1]] = pa
                top += pa.shape[0] + gap
            self.cache[key] = (c, a)
        return self.cache[key]

    def image(self, name, scale, shadow=True):
        key = 'img:%s:%d:%d' % (name, scale, shadow)
        if key not in self.cache:
            im = Image.open(os.path.join(self.resources, name)).convert('RGBA')
            im = im.resize((im.width * scale, im.height * scale), Image.NEAREST)
            arr = np.asarray(im).astype(np.float32)
            a = arr[..., 3] / 255.0
            if not shadow:
                self.cache[key] = (arr[..., :3] * a[..., None], a)
                return self.cache[key]
            mask = Image.fromarray((a * 255).astype(np.uint8))
            pad = px(24, 5)
            big = Image.new('L', (im.width + 2 * pad, im.height + 2 * pad), 0)
            big.paste(mask, (pad, pad + px(8, 1)))
            shadow = np.asarray(big.filter(ImageFilter.GaussianBlur(max(1.5, 10 * U)))).astype(np.float32) / 255.0 * 0.8
            ca = np.zeros_like(shadow)
            ca[pad:pad + im.height, pad:pad + im.width] = a
            cc = np.zeros(shadow.shape + (3,), np.float32)
            cc[pad:pad + im.height, pad:pad + im.width] = arr[..., :3] * a[..., None]
            self.cache[key] = (cc, ca + shadow * (1 - ca))
        return self.cache[key]


def blend(out, c, a, x, y, k=1.0):
    """Draw a premultiplied picture on the frame, its top left at x, y, with the opacity k."""
    h, w = a.shape
    x0, y0 = max(0, x), max(0, y)
    x1, y1 = min(W, x + w), min(H, y + h)
    if x1 <= x0 or y1 <= y0 or k <= 0:
        return
    ca = a[y0 - y:y1 - y, x0 - x:x1 - x] * k
    cc = c[y0 - y:y1 - y, x0 - x:x1 - x] * k
    region = out[y0:y1, x0:x1].astype(np.float32)
    out[y0:y1, x0:x1] = np.clip(region * (1 - ca[..., None]) + cc, 0, 255).astype(np.uint8)


def place(pos, w, h, margin=(110, 96)):
    """Top left of a block of w x h for a named place, or [x, y, anchor]."""
    if isinstance(pos, list):
        x, y = pos[0] * U, pos[1] * U
        anchor = pos[2] if len(pos) > 2 else 'tl'
        if 'c' in anchor:
            x -= w // 2
        if 'r' in anchor:
            x -= w
        if 'm' in anchor:
            y -= h // 2
        if 'b' in anchor:
            y -= h
        return int(x), int(y)
    mx, my = px(margin[0]), px(margin[1])
    xs = {'left': mx, 'center': (W - w) // 2, 'right': W - mx - w}
    ys = {'top': my + px(40), 'middle': (H - h) // 2, 'lower': H - my - h}
    v, hname = pos.split('-') if '-' in pos else ('middle', 'center')
    return xs[hname], ys[v]


# ---------------------------------------------------------------------------------------------------------------------
# Shots


class Shot:
    def __init__(self, edit, spec, t):
        self.edit = edit
        self.spec = spec
        self.at = spec['_at']

    def step(self, t, key='step'):
        """Step of the clip for the time t of the trailer."""
        return self.spec.get(key, 0) + (t - self.at) * self.edit.steps * self.spec.get('speed', 1.0)

    def close(self):
        pass


class Black(Shot):
    def frame(self, t, out):
        out[:] = 0


class Clip(Shot):
    def __init__(self, edit, spec, t):
        super().__init__(edit, spec, t)
        self.stream = Stream(edit, spec['clip'], self.step(t), spec.get('crop_y', 0), spec.get('grade'),
                             spec.get('speed', 1.0), spec.get('crop'))

    def frame(self, t, out):
        out[:] = self.stream.read()
        r = self.spec.get('reveal')
        if r:
            k = ease((t - self.at) / r.get('dur', 0.5))
            if k < 1.0:
                x, y, w, h = [px(v) for v in r['rect']]
                x0 = int(round(x * (1 - k)))
                y0 = int(round(y * (1 - k)))
                x1 = int(round(x + w + (W - x - w) * k))
                y1 = int(round(y + h + (H - y - h) * k))
                out[:y0] = 0
                out[y1:] = 0
                out[:, :x0] = 0
                out[:, x1:] = 0

    def close(self):
        self.stream.close()


class Window(Shot):
    """A clip in a rectangle on black."""

    def __init__(self, edit, spec, t):
        super().__init__(edit, spec, t)
        self.stream = Stream(edit, spec['clip'], self.step(t), grade=spec.get('grade'))

    def frame(self, t, out):
        out[:] = 0
        x, y = px(self.spec['rect'][0]), px(self.spec['rect'][1])
        f = self.stream.read()
        h, w = f.shape[:2]
        k = smooth((t - self.at) / self.spec['fade_in']) if self.spec.get('fade_in') else 1.0
        if k >= 1.0:
            out[y:y + h, x:x + w] = f[:h, :w]
        else:
            out[y:y + h, x:x + w] = (f[:h, :w].astype(np.uint16) * int(k * 256) >> 8).astype(np.uint8)

    def close(self):
        self.stream.close()


class Bands(Shot):
    """Several clips of the same run side by side, in slanted bands; a boundary is a list of keys [seconds, x 0..1]."""

    def __init__(self, edit, spec, t):
        super().__init__(edit, spec, t)
        self.streams = [Stream(edit, c, self.step(t), spec.get('crop_y', 0), spec.get('grade')) for c in spec['clips']]
        n = len(self.streams)
        slant = spec.get('slant', -0.16)
        ys, xs = np.mgrid[0:H, 0:W].astype(np.float32)
        self.xs = xs - slant * (ys - H / 2.0)
        if 'bounds' in spec:
            self.keys = [[(edit.sec(k[0]) if isinstance(k[0], str) else self.at + k[0], k[1]) for k in b]
                         for b in spec['bounds']]
        else:
            dur = spec.get('slide', 0.4)
            self.keys = []
            for i in range(1, n):
                ta = edit.sec(spec['appear'][i - 1])
                self.keys.append([(ta, 1.15), (ta + dur, i / n)])
        self.line = spec.get('line', 5) * U

    def bounds(self, t):
        out = []
        for keys in self.keys:
            if t <= keys[0][0]:
                x = keys[0][1]
            elif t >= keys[-1][0]:
                x = keys[-1][1]
            else:
                for (t0, x0), (t1, x1) in zip(keys, keys[1:]):
                    if t0 <= t <= t1:
                        x = x0 + (x1 - x0) * ease((t - t0) / max(1e-6, t1 - t0))
                        break
            out.append(x * W)
        return out

    def frame(self, t, out):
        frames = [s.read() for s in self.streams]
        bounds = self.bounds(t)
        out[:] = frames[0]
        for i, b in enumerate(bounds):
            if b < W * 1.14:
                mask = self.xs >= b
                np.copyto(out, frames[i + 1], where=mask[..., None])
        for b in bounds:
            if b < W * 1.14:
                if self.line < 3:
                    # too thin for a dark edge: the line alone
                    out[np.abs(self.xs - b) < max(0.75, self.line / 2.0)] = (244, 196, 96)
                    continue
                edge = np.abs(self.xs - b) < self.line / 2.0
                out[edge] = (20, 12, 8)
                core = np.abs(self.xs - b) < self.line / 2.0 - 1.5
                out[core] = (244, 196, 96)
        self.last = bounds

    def close(self):
        for s in self.streams:
            s.close()


TYPES = {'black': Black, 'clip': Clip, 'window': Window, 'bands': Bands}


# ---------------------------------------------------------------------------------------------------------------------


class Renderer:
    def __init__(self, edit):
        self.edit = edit
        self.texts = Texts(edit, edit.path(edit.data['resources']))
        self.active = {}
        self.out = np.zeros((H, W, 3), np.uint8)
        self.tmp = np.zeros((H, W, 3), np.uint8)
        d = edit.data
        self.overlays = []
        for o in d.get('texts', []):
            o = dict(o)
            o['_from'] = edit.sec(o['from'])
            o['_to'] = edit.sec(o['to'])
            self.overlays.append(o)
        # labels of the shots: a text for the time of the shot
        previous = None
        for s in edit.shots:
            if s.get('label'):
                pos = s.get('label_pos', d.get('label_pos', 'lower-right'))
                if previous and previous['lines'][0]['text'] == s['label'] and previous['pos'] == pos \
                        and abs(previous['_to'] - s['_at']) < 1e-6:
                    # the same word on the next shot: it stays
                    previous['_to'] = s['_end']
                else:
                    previous = {'_from': s['_at'], '_to': s['_end'], 'lines': [{'text': s['label'], 'style': 'label'}],
                                'pos': pos, 'align': 'right', 'in': 0.12, 'out': 0.0, 'slide': 0}
                    self.overlays.append(previous)
            else:
                previous = None
            for b in s.get('band_labels', []):
                self.overlays.append({'_from': edit.sec(b['from']), '_to': edit.sec(b.get('to', s['_end'])),
                                      'lines': [{'text': b['text'], 'style': b.get('style', 'band')}], 'pos': b['pos'],
                                      'align': 'center', 'in': 0.2, 'out': 0.0, 'slide': 0})
        self.flashes = [(edit.sec(f['at']), f.get('strength', 0.7), f.get('decay', 0.25)) for f in d.get('flashes', [])]
        self.fades = [(edit.sec(f['from']), edit.sec(f['to']), f['dir']) for f in d.get('fades', [])]
        for s in edit.shots:
            if s.get('flash'):
                self.flashes.append((s['_at'], s.get('flash_strength', 0.85), s['flash']))
            if s.get('fade_in') and s.get('type') != 'window':
                self.fades.append((s['_at'], s['_at'] + s['fade_in'], 'in'))
            if s.get('fade_out'):
                self.fades.append((s['_end'] - s['fade_out'], s['_end'], 'out'))

    def shot(self, spec, t):
        key = id(spec)
        if key not in self.active:
            self.active[key] = TYPES[spec.get('type', 'clip')](self.edit, spec, t)
        return self.active[key]

    def frame(self, t):
        e = self.edit
        current = None
        needed = set()
        for i, s in enumerate(e.shots):
            if s['_at'] <= t < s['_end'] + s['_tail']:
                needed.add(id(s))
                if s['_at'] <= t < s['_end']:
                    current = s
        for key in list(self.active):
            if key not in needed:
                self.active.pop(key).close()
        out = self.out
        if current is None:
            out[:] = 0
        else:
            self.shot(current, t).frame(t, out)
            d = current.get('dissolve', 0.0)
            i = e.shots.index(current)
            if d > 0 and i > 0:
                prev = e.shots[i - 1]
                if t < current['_at'] + d and id(prev) in needed:
                    self.shot(prev, t).frame(t, self.tmp)
                    k = int(256 * smooth((t - current['_at']) / d))
                    out[:] = ((out.astype(np.uint16) * k + self.tmp.astype(np.uint16) * (256 - k)) >> 8).astype(np.uint8)
        for o in self.overlays:
            if o['_from'] <= t < o['_to']:
                fin = o.get('in', 0.25)
                fout = o.get('out', 0.2)
                k = 1.0
                if fin > 0:
                    k = min(k, smooth((t - o['_from']) / fin))
                if fout > 0:
                    k = min(k, smooth((o['_to'] - t) / fout))
                if o.get('dim'):
                    out[:] = (out.astype(np.uint16) * int(256 * (1.0 - o['dim'] * k)) >> 8).astype(np.uint8)
                if 'stack' in o:
                    c, a = self.texts.stack(o['stack'], px(o.get('gap', 40), 1))
                elif 'ribbon' in o:
                    c, a = self.texts.ribbon(o['lines'], o['ribbon'])
                elif 'image' in o:
                    c, a = self.texts.image(o['image'], o.get('scale', 4), o.get('shadow', True))
                else:
                    c, a = self.texts.block(o['lines'], o.get('align', 'left'), px(o.get('gap', 6), 1))
                x, y = place(o.get('pos', 'lower-left'), a.shape[1], a.shape[0])
                slide = px(o.get('slide', 28))
                if slide and fin > 0:
                    x -= int(round(slide * (1 - ease((t - o['_from']) / (fin * 1.6)))))
                blend(out, c, a, x, y, k)
        for at, strength, decay in self.flashes:
            if at <= t < at + decay:
                k = int(256 * strength * (1 - (t - at) / decay) ** 2)
                out[:] = ((out.astype(np.uint16) * (256 - k) + 255 * k) >> 8).astype(np.uint8)
        for t0, t1, direction in self.fades:
            if t0 <= t < t1 or (direction == 'out' and t >= t1):
                x = (t - t0) / (t1 - t0)
                k = smooth(x) if direction == 'in' else 1 - smooth(x)
                out[:] = (out.astype(np.uint16) * int(256 * k) >> 8).astype(np.uint8)
        return out

    def close(self):
        for s in self.active.values():
            s.close()
        self.active = {}


def read_wave(path):
    """A WAV file of 16 bits as floats, with its rate."""
    import wave
    with wave.open(path, 'rb') as f:
        rate, channels = f.getframerate(), f.getnchannels()
        data = np.frombuffer(f.readframes(f.getnframes()), np.int16).astype(np.float32) / 32768.0
    data = data.reshape(-1, channels)
    return rate, data if channels == 2 else np.repeat(data, 2, axis=1)


def write_wave(path, audio):
    import wave
    with wave.open(path, 'wb') as f:
        f.setnchannels(2)
        f.setsampwidth(2)
        f.setframerate(RATE)
        f.writeframes((np.clip(audio, -1.0, 1.0) * 32767.0).astype(np.int16).tobytes())


def loudness(path):
    """Integrated loudness, true peak and range of a sound file, measured by ffmpeg."""
    done = subprocess.run(['ffmpeg', '-v', 'info', '-nostats', '-i', path, '-af', 'ebur128=peak=true', '-f', 'null', '-'],
                          capture_output=True, text=True)
    tail = done.stderr[done.stderr.rfind('Summary:'):]
    return tuple(float(tail.split(name)[1].split()[0]) for name in ('I:', 'Peak:', 'LRA:'))


def limit(audio, ceiling):
    """A limiter that looks ahead: the gain falls 5 ms before a peak and comes back in 120 ms."""
    from scipy.ndimage import minimum_filter1d, uniform_filter1d
    need = np.minimum(1.0, ceiling / np.maximum(np.abs(audio).max(axis=1), 1e-9))
    ahead = int(0.005 * RATE)
    quick = uniform_filter1d(minimum_filter1d(need, 2 * ahead + 1), ahead)
    release = int(0.12 * RATE)
    slow = minimum_filter1d(quick, release, origin=-(release // 2))
    return audio * np.minimum(quick, uniform_filter1d(slow, release // 2))[:, None]


def soundtrack(edit, path):
    """The music with the sound of the game of the shots under it, limited and brought to the loudness asked."""
    mix_spec = edit.data['sound']
    total = int(round(edit.duration * RATE))
    mix = np.zeros((total, 2), np.float32)
    rate, music = read_wave(edit.path(edit.data['music']['file']))
    assert rate == RATE, 'the music must be at %d Hz' % RATE
    music = music[:total]
    mix[:len(music)] += music * 10 ** (mix_spec.get('music', 0.0) / 20.0)
    for s in edit.shots:
        level = s.get('sound', mix_spec.get('level'))
        clip = edit.clips.get(s.get('clip', ''), {})
        if level is None or 'sound' not in clip or s.get('speed', 1.0) != 1.0:
            continue
        rate, wave_ = read_wave(edit.path(clip['sound']))
        assert rate == RATE, 'the sound of %s must be at %d Hz' % (s['clip'], RATE)
        begin = int(round(s['_at'] * RATE))
        count = int(round((s['_end'] + s['_tail']) * RATE)) - begin
        first = int(round((s.get('step', 0) - clip.get('first', 0)) / edit.steps * RATE))
        part = wave_[max(0, first):max(0, first) + count] * 10 ** (level / 20.0)
        rise = int(max(s.get('dissolve', 0.0), s.get('fade_in', 0.0), 2.0 / FPS) * RATE)
        fall = int(max(s['_tail'], s.get('fade_out', 0.0), 2.0 / FPS) * RATE)
        part[:rise] *= np.linspace(0.0, 1.0, rise)[:len(part), None]
        part[-fall:] *= np.linspace(1.0, 0.0, fall)[-len(part):, None]
        part = part[:total - begin]
        mix[begin:begin + len(part)] += part
    out = int(edit.data['music'].get('fade_out', 0.0) * RATE)
    if out:
        mix[-out:] *= np.linspace(1.0, 0.0, out)[:, None] ** 2
    target = mix_spec.get('loudness', -14.0)
    ceiling = 10 ** (mix_spec.get('ceiling', -2.5) / 20.0)
    for _ in range(3):
        write_wave(path, limit(mix, ceiling))
        level, peak, spread = loudness(path)
        if abs(level - target) < 0.15:
            break
        mix *= 10 ** ((target - level) / 20.0)
    print('sound: %.1f LUFS, true peak %.1f dBFS, range %.1f LU' % (level, peak, spread), flush=True)


def encode(edit, out, t0, t1, crf, preset, tune=None, pix='yuv420p'):
    """ffmpeg waiting for the frames: H.264 in yuv420p (plays everywhere), yuv444p (a colour for each pixel) or rgb
    (lossless whatever the crf, to be encoded again)."""
    tune = ['-tune', tune] if tune else []
    music = edit.path(edit.data['music']['file'])
    fade = edit.data['music'].get('fade_out', 2.5) if t1 >= edit.duration - 1e-6 else 0.05
    if 'sound' in edit.data:
        # the mix of the whole, made once: its end is already faded
        music = os.path.splitext(out)[0] + '.wav'
        soundtrack(edit, music)
        fade = 0.001 if t1 >= edit.duration - 1e-6 else 0.05
    if pix == 'rgb':
        video = ['-c:v', 'libx264rgb', '-preset', preset, '-crf', '0', '-pix_fmt', 'rgb24', '-g', '120']
    else:
        video = ['-vf', 'scale=in_range=full:out_range=tv:out_color_matrix=bt709:flags=accurate_rnd+full_chroma_int,format='
                 + pix, '-c:v', 'libx264', '-preset', preset, '-crf', str(crf),
                 '-profile:v', 'high444' if pix == 'yuv444p' else 'high', '-g', '120'] + tune + [
                 '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709', '-color_range', 'tv']
    cmd = ['ffmpeg', '-loglevel', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', '%dx%d' % (W, H), '-r', str(FPS),
           '-i', '-', '-ss', '%.4f' % t0, '-t', '%.4f' % (t1 - t0), '-i', music] + video + [
           '-af', 'afade=t=out:st=%.3f:d=%.3f' % (max(0.0, t1 - t0 - fade), fade),
           '-c:a', 'aac', '-b:a', '256k', '-movflags', '+faststart', '-shortest', out]
    return subprocess.Popen(cmd, stdin=subprocess.PIPE)


def plan(edit):
    """The shots with their times, to read an edit before drawing it."""
    rows = ['#\tat\tbar\tseconds\tclip\tstep']
    for number, s in enumerate(edit.shots, 1):
        bars = s['_at'] / edit.bar + edit.bar0
        rows.append('%d\t%.3f\t%d+%.2f\t%.3f\t%s\t%s' % (
            number, s['_at'], int(bars), (bars - int(bars)) * 8, s['_end'] - s['_at'],
            s.get('clip') or ','.join(s.get('clips', [])) or s.get('type', ''), round(s.get('step', 0), 1)))
    rows.append('%d shots, %.3f s' % (len(edit.shots), edit.duration))
    return rows


def main(args):
    if not args or args[0] in ('-h', '--help'):
        print(__doc__)
        return 0
    opt = {}
    names = []
    i = 0
    while i < len(args):
        if args[i] in ('--proof', '--plan'):
            opt[args[i][2:]] = True
            i += 1
        elif args[i].startswith('--'):
            opt[args[i][2:]] = args[i + 1]
            i += 2
        else:
            names.append(args[i])
            i += 1
    edit = Edit(names[0], opt.get('profile'))
    if opt.get('plan'):
        print('\n'.join(plan(edit)))
        return 0
    if np is None:
        raise SystemExit('trailer: numpy and Pillow are needed to draw (pip install numpy pillow scipy)')
    target = names[1]
    setup(edit.frame)
    if 'music' in opt:
        edit.data['music']['file'] = os.path.abspath(opt['music'])
    r = Renderer(edit)
    if 'stills' in opt:
        os.makedirs(target, exist_ok=True)
        for s in opt['stills'].split(','):
            t = edit.sec(s) if s.startswith('b') else float(s)
            r.close()
            Image.fromarray(r.frame(t)).save(os.path.join(target, 't%07.3f.png' % t))
        r.close()
        return 0
    if opt.get('proof'):
        cols = int(opt.get('cols', 6))
        tw = int(opt.get('width', 480 if W > 480 else W))
        th = tw * H // W
        shots = [s for s in edit.shots if s.get('type') != 'black']
        t0 = float(opt.get('from', 0))
        t1 = float(opt.get('to', edit.duration))
        frac = [float(x) for x in opt.get('at', '0.5').split(',')]
        times = []
        for s in shots:
            for f in frac:
                t = s['_at'] + (s['_end'] - s['_at']) * f
                if t0 <= t < t1:
                    times.append(t)
        rows = (len(times) + cols - 1) // cols
        sheet = Image.new('RGB', (cols * (tw + 4), rows * (th + 4)), (30, 30, 30))
        for n, t in enumerate(times):
            r.close()
            im = Image.fromarray(r.frame(round(t * FPS) / FPS)).resize((tw, th), Image.BILINEAR if tw < W else Image.NEAREST)
            sheet.paste(im, ((n % cols) * (tw + 4), (n // cols) * (th + 4)))
        r.close()
        sheet.save(target)
        print('proof of', len(times), 'pictures')
        return 0
    t0 = float(opt.get('from', 0))
    t1 = float(opt.get('to', edit.duration))
    enc = encode(edit, target, t0, t1, opt.get('crf', '20'), opt.get('preset', 'medium'), opt.get('tune'),
                 opt.get('pix', 'yuv420p'))
    first = int(round(t0 * FPS))
    last = int(round(t1 * FPS))
    for k in range(first, last):
        enc.stdin.write(memoryview(r.frame(k / FPS)).cast('B'))
        if (k - first) % 600 == 0:
            print('frame', k, '/', last, flush=True)
    enc.stdin.close()
    code = enc.wait()
    r.close()
    if code:
        raise SystemExit('trailer: ffmpeg failed (%d)' % code)
    print('written', target)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
