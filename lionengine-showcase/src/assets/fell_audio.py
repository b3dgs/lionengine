#!/usr/bin/env python3
"""Synthesizes the sound effects and the music of the Crimson Fell showcase game, deterministically.

Usage (from the repository root, Python 3 with numpy, and ffmpeg with libvorbis for the loops):
    python3 -I lionengine-showcase/src/assets/fell_audio.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/fell/sounds/: *.wav, music.ogg,
wind.ogg, gale.ogg, rain.ogg, battle.ogg and provenance.json, then reads every file back, prints a table of checks
(level, offset, spectrum, decay, seam and movement of the loops) and fails when one of them is out of its range.
Everything is composed and synthesized here, without third-party material and without generative audio model, so the
sounds share the license of the repository.

Struck things are banks of decaying partials: the modes of a bent bar for a blade (inharmonic, long), of a sheet for a
plate (dense, damped by the padding), of a panel for a shield (low, very short), of a skin for a drum. Wet, windy and
grassy things are noises whose spectrum moves, and clouds of small grains. The blown and bowed instruments of the music
are sums of harmonics, coloured by the resonances of their body. The loops (music, wind, gale, rain, battle) are
computed on a circle: every tail, echo and filter that passes the end goes on at the start, so the last sample joins the
first by construction.

The music is an original tune in E minor, dorian where its chord of A is major, in 12/8 at 138 beats a minute, 52 bars.
Its chords and melodies are the tables of the section "Music" below, one string for each bar.
"""
import json
import math
import os
import subprocess
import sys
import wave

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
SOUNDS = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "fell", "sounds")

RATE = 22050
CEILING = 0.92  # the highest peak of an effect


# --- Synthesis --------------------------------------------------------------------------------------------------------

def hertz(note):
    """The frequency of a MIDI note (69 is A4, 440 Hz)."""
    return 440.0 * 2.0 ** ((note - 69) / 12.0)


def pitch(name):
    """The MIDI note of a name such as F#5 or Bb4."""
    letter = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}[name[0]]
    return letter + {"#": 1, "b": -1}.get(name[1], 0) + 12 * (int(name[-1]) + 1)


def times(seconds):
    """The instant of each sample of a sound."""
    return np.arange(int(round(seconds * RATE))) / RATE


def saw(number):
    """The harmonics of a sawtooth."""
    return 1.0 / number


def pulse(width):
    """The harmonics of a pulse wave whose high part takes this share of the period."""
    return lambda number: math.sin(math.pi * number * width) / number * 1.3


def tone(frequency, shape, cutoff=None, top=9000.0, start=0.0):
    """A sum of harmonics under a two-pole low-pass filter. The frequency (one value for each sample) and the cut-off
    (a number or one value for each sample) may move in time."""
    phase = start + (np.cumsum(frequency) - frequency[0]) / RATE
    turn = np.exp(2j * np.pi * phase)
    spin = turn.copy()
    out = np.zeros(len(frequency))
    for number in range(1, max(1, int(min(top, 0.47 * RATE) / np.max(frequency))) + 1):
        gain = shape(number)
        if cutoff is not None:
            gain = gain / np.sqrt(1.0 + (number * frequency / cutoff) ** 4)
        out += gain * spin.imag
        spin *= turn
    return out


def steady(frequency, count):
    """A constant frequency for tone()."""
    return np.full(count, float(frequency))


def thump(first, last, speed, moments):
    """A skin or a body that is struck: a sine whose pitch falls toward its last value."""
    return np.sin(math.tau * np.cumsum(last + (first - last) * np.exp(-speed * moments)) / RATE)


def noise(count, low, high, seed, slope=2.0):
    """Noise between two frequencies, computed on a circle (its end joins its start), of unit RMS."""
    rng = np.random.default_rng(seed)
    spectrum = np.fft.rfft(rng.standard_normal(count))
    bins = np.fft.rfftfreq(count, 1.0 / RATE)
    bins[0] = 1e-9
    gain = 1.0 / np.sqrt(1.0 + (low / bins) ** (2 * slope)) / np.sqrt(1.0 + (bins / high) ** (2 * slope))
    out = np.fft.irfft(spectrum * gain, count)
    return out / np.sqrt(np.mean(out ** 2))


def moving(count, center, width, seed, low=150.0, high=9000.0, bands=26):
    """Noise around a center that moves (one value for each sample, in Hz), of this width in octaves, on a circle."""
    out = np.zeros(count)
    for index, band in enumerate(np.geomspace(low, high, bands)):
        gain = np.exp(-(np.log2(band / center) / width) ** 2)
        out += gain * noise(count, band * 0.9, band * 1.1, seed + index, slope=4.0)
    return out


def hold(count, attack, release):
    """An envelope: a rise, a level, a fall, all in seconds."""
    index = np.arange(count) / RATE
    return np.clip(index / attack, 0.0, 1.0) * np.clip((count / RATE - index) / release, 0.0, 1.0)


def place(out, start, samples, gain=1.0):
    """Adds a sound into another at an instant; what passes the end is dropped."""
    offset = int(round(start * RATE))
    count = min(len(samples), len(out) - offset)
    if count > 0:
        out[offset:offset + count] += samples[:count] * gain


def ring(moments, partials):
    """Decaying partials: (frequency, gain, decay for each second, phase)."""
    out = np.zeros(len(moments))
    for frequency, gain, decay, phase in partials:
        if frequency < 10200.0:
            out += gain * np.sin(math.tau * frequency * moments + phase) * np.exp(-decay * moments)
    return out


def unit(samples):
    """A sound scaled to a peak of one, to weigh the layers of an effect against each other."""
    return samples / np.max(np.abs(samples))


# --- Materials --------------------------------------------------------------------------------------------------------

def blade(moments, base, damping, seed, bright=3600.0, spread=1.5):
    """A blade that is struck: the bending modes of a bar and its twisting modes, each one a pair that beats. The bigger
    the blade the lower the base; the high partials die first; the hand on the hilt damps the lowest ones."""
    rng = np.random.default_rng(seed)
    frequencies = [base * ((order + 0.5) / 1.5) ** 2 for order in range(1, 12)]
    frequencies += [base * 3.37 * order for order in range(1, 14)]
    partials = []
    for frequency in frequencies:
        frequency *= rng.uniform(0.985, 1.015)
        if frequency > 10000.0:
            continue
        gain = math.exp(-(math.log2(frequency / bright) / spread) ** 2) * rng.uniform(0.55, 1.0)
        decay = damping * (0.55 + (frequency / 3000.0) ** 0.9 + 0.6 * math.exp(-frequency / 400.0))
        apart = rng.uniform(0.0008, 0.0035)
        for side in (-1.0, 1.0):
            partials.append((frequency * (1.0 + side * apart), 0.5 * gain, decay * rng.uniform(0.9, 1.1),
                             rng.uniform(0.0, math.tau)))
    return unit(ring(moments, partials) * np.minimum(1.0, moments / 0.0006))


def sheet(moments, low, high, count, damping, seed):
    """A plate of armor that is struck: many modes close together, stifled by the padding and the straps."""
    rng = np.random.default_rng(seed)
    partials = []
    for index in range(count):
        frequency = low * (high / low) ** ((index + rng.uniform(0.0, 0.9)) / count)
        partials.append((frequency, rng.uniform(0.4, 1.0) * (low / frequency) ** 0.25,
                         damping * (0.7 + (frequency / 2500.0) ** 0.7), rng.uniform(0.0, math.tau)))
    return unit(ring(moments, partials) * np.minimum(1.0, moments / 0.0008))


def panel(moments, base, damping, seed):
    """A board of wood that is struck: a few low modes, all of them gone at once."""
    rng = np.random.default_rng(seed)
    partials = [(base * ratio * rng.uniform(0.98, 1.02), gain, damping * speed, rng.uniform(0.0, 0.6))
                for ratio, gain, speed in ((1.0, 1.0, 1.0), (1.72, 0.85, 1.25), (2.43, 0.75, 1.5), (3.31, 0.6, 1.9),
                                           (4.4, 0.45, 2.4), (5.9, 0.32, 3.0), (8.1, 0.2, 4.0))]
    return unit(ring(moments, partials) * np.minimum(1.0, moments / 0.0008))


def contact(moments, low, high, speed, seed):
    """The instant two things touch: a burst of noise of a few milliseconds."""
    return unit(noise(len(moments), low, high, seed, 1.5) * np.exp(-moments * speed)
                * np.minimum(1.0, moments / 0.0004))


def crackle(moments, low, high, count, begin, end, seed, length=0.010, fall=1.5):
    """A cloud of small breaks: grass and grit under a boot, fibres of wood, bone. They thin out from begin to end, in
    seconds."""
    rng = np.random.default_rng(seed)
    out = np.zeros(len(moments))
    grain = times(length)
    for index in range(count):
        share = rng.random() ** fall
        burst = noise(len(grain), *sorted((rng.uniform(low, high), rng.uniform(low, high) * 1.4)), seed * 100 + index,
                      1.5)
        burst *= np.exp(-grain * 5.0 / length) * hold(len(grain), 0.0005, 0.002)
        place(out, begin + (end - begin) * share, burst, rng.uniform(0.25, 1.0) * (1.0 - 0.6 * share))
    return unit(out)


def bubbles(moments, low, high, count, begin, end, seed, fall=1.3):
    """Drops and bubbles: short sines whose pitch climbs, the way a bubble closes. They make a noise sound wet."""
    rng = np.random.default_rng(seed)
    out = np.zeros(len(moments))
    for _ in range(count):
        drop = times(rng.uniform(0.018, 0.045))
        frequency = low * (high / low) ** rng.random()
        climb = frequency * (1.0 + rng.uniform(0.2, 0.9) * drop / drop[-1])
        drip = np.sin(math.tau * np.cumsum(climb) / RATE) * np.exp(-drop * 4.0 / drop[-1])
        place(out, begin + (end - begin) * rng.random() ** fall, drip * hold(len(drop), 0.002, 0.004),
              rng.uniform(0.3, 1.0))
    return unit(out)


def squelch(moments, peak, seed):
    """Meat that opens and closes: noise whose mouth moves up then down, torn by a rough flutter."""
    count = len(moments)
    length = moments[-1]
    mouth = 320.0 + peak * np.sin(math.pi * np.clip(moments / length, 0.0, 1.0) ** 0.6) ** 2
    rough = 0.45 + 0.55 * np.clip(noise(count, 25.0, 95.0, seed + 60), -1.0, 1.5)
    return unit(moving(count, mouth, 0.55, seed, 180.0, 5000.0) * np.maximum(0.05, rough)
                * np.exp(-moments * 3.0 / length) * np.minimum(1.0, moments / 0.003))


def skin(moments, base, damping, seed, slap=0.5, sweep=1.9):
    """A drum: the modes of a round skin whose pitch falls after the stroke, and the slap of the stick."""
    rng = np.random.default_rng(seed)
    out = thump(base * sweep, base, 34.0, moments) * np.exp(-moments * damping)
    for ratio, gain in ((1.59, 0.55), (2.14, 0.45), (2.65, 0.36), (3.16, 0.30), (4.06, 0.24), (5.1, 0.18), (6.6, 0.12)):
        out += gain * thump(base * ratio * 1.18, base * ratio * rng.uniform(0.99, 1.01), 40.0, moments) * np.exp(
            -moments * damping * (1.0 + 0.6 * ratio))
    out += slap * noise(len(moments), 300.0, 1500.0, seed + 1, 1.2) * np.exp(-moments * 38.0)
    out += 0.8 * slap * noise(len(moments), 1200.0, 5000.0, seed + 2, 1.2) * np.exp(-moments * 95.0)
    return unit(np.tanh(1.8 * out) * np.minimum(1.0, moments / 0.001) * hold(len(moments), 0.0005, 0.02))


def horn_note(note, seconds, bright, seed, scoop=2.0, growl=0.0):
    """A war horn: a rich tone that starts below its note and opens as the player blows harder."""
    moments = times(seconds)
    count = len(moments)
    breath = noise(count, 1.0, 9.0, seed)
    bend = note - scoop * np.exp(-moments / 0.045) + 0.05 * breath
    swell = np.clip(moments / (0.35 * seconds), 0.0, 1.0)
    cutoff = 380.0 + bright * (0.35 + 0.65 * swell) * (1.0 - np.exp(-moments / 0.035)) * (1.0 + 0.10 * breath)
    out = sum(tone(hertz(bend) * detune, saw, cutoff, start=start)
              for detune, start in ((0.9965, 0.0), (1.0035, 0.37)))
    out += 0.10 * noise(count, 500.0, 2500.0, seed + 1) * np.exp(-moments * 14.0)
    if growl:
        out *= 1.0 + growl * np.sin(math.tau * np.cumsum(29.0 + 2.0 * breath) / RATE)
    return np.tanh(0.75 * out) * hold(count, 0.03, min(0.22, 0.4 * seconds))


# --- Effects ----------------------------------------------------------------------------------------------------------

def swing(seconds, middle, top, whistle, seed):
    """A blade through the air: a band of noise that climbs and falls, and the thin whistle of the edge inside it."""
    moments = times(seconds)
    count = len(moments)
    bell = np.exp(-((moments - middle) / (seconds * np.where(moments < middle, 0.20, 0.26))) ** 2)
    center = 260.0 + top * bell
    out = unit(moving(count, center, 0.75, seed) * bell)
    return out + 0.55 * unit(moving(count, center * whistle, 0.12, seed + 40, bands=60) * bell ** 2)


def clang(base, other, damping, seconds, seed, scrape=0.0):
    """A blade stopped by a blade: the ring of both, the tick of the edges, the jolt in the hands."""
    moments = times(seconds)
    out = blade(moments, base, damping, seed) + 0.8 * blade(moments, other, damping * 1.15, seed + 1, 3000.0)
    out += 0.7 * contact(moments, 1800.0, 9000.0, 330.0, seed + 2)
    out += 0.35 * thump(330.0, 170.0, 40.0, moments) * np.exp(-moments * 38.0)
    if scrape:
        slide = np.clip((moments - 0.015) / 0.03, 0.0, 1.0) * np.exp(-moments * 13.0)
        out += scrape * unit(moving(len(moments), 3000.0 + 9000.0 * moments, 0.35, seed + 3) * slide)
    return out


def parry():
    """The reward: a clear high blade whose partials lean on E and B, the drone of the music, and a rising shimmer."""
    moments = times(0.95)
    out = 0.55 * blade(moments, 640.0, 7.0, 210, 4600.0, 1.1)
    singing = []
    for name, gain, decay in (("E6", 0.6, 3.8), ("B6", 0.9, 4.2), ("E7", 1.0, 4.8), ("B7", 0.6, 6.5), ("E8", 0.3, 9.0)):
        for apart in (0.9982, 1.0021):
            singing.append((hertz(pitch(name)) * apart, 0.5 * gain, decay, 0.0))
    singing += [(1741.0, 0.35, 10.0, 0.4), (3317.0, 0.4, 11.0, 1.0), (4713.0, 0.35, 12.0, 2.0),
                (6121.0, 0.3, 14.0, 0.7)]
    out += unit(ring(moments, singing))
    out += 0.8 * contact(moments, 2500.0, 10000.0, 260.0, 211)
    slide = np.minimum(1.0, moments / 0.02) * np.exp(-moments * 11.0)
    return out + 0.22 * unit(moving(len(moments), 3200.0 + 12000.0 * moments, 0.3, 212) * slide)


def clash():
    """Two strikes that meet: two big blades, a second impact right after the first one, and a heavy jolt."""
    moments = times(0.8)
    out = blade(moments, 235.0, 9.0, 220, 2600.0) + 0.9 * blade(moments, 317.0, 10.0, 221, 3400.0)
    late = times(0.74)
    place(out, 0.036, blade(late, 409.0, 12.0, 222, 4200.0), 0.6)
    out += 0.9 * contact(moments, 900.0, 9000.0, 180.0, 223)
    return out + 0.7 * thump(290.0, 104.0, 26.0, moments) * np.exp(-moments * 17.0)


def shield(base, damping, boss, seed):
    """A blade on a wooden shield: the knock of the boards, a short ring of the iron boss in its middle."""
    moments = times(0.30)
    out = panel(moments, base, damping, seed)
    out += 0.45 * thump(base * 1.5, base * 0.62, 45.0, moments) * np.exp(-moments * 26.0)
    out += 0.45 * contact(moments, 500.0, 3200.0, 190.0, seed + 1)
    return out + 0.17 * blade(moments, boss, 15.0, seed + 2, 2300.0, 1.0)


def chop():
    """An axe that bites: a dry crack, a low knock, a few fibres that tear."""
    moments = times(0.22)
    out = panel(moments, 232.0, 46.0, 240) + 0.45 * thump(230.0, 105.0, 50.0, moments) * np.exp(-moments * 32.0)
    out += 0.7 * contact(moments, 600.0, 3400.0, 110.0, 241)
    return out + 0.35 * crackle(moments, 700.0, 3000.0, 16, 0.010, 0.11, 242)


def shield_break():
    """A shield that splinters: the blow, the boards that split one after the other, the pieces and the boss falling."""
    moments = times(0.78)
    out = panel(moments, 165.0, 26.0, 250) + 0.55 * thump(210.0, 88.0, 30.0, moments) * np.exp(-moments * 18.0)
    out += 0.9 * contact(moments, 400.0, 5000.0, 70.0, 251)
    for start, base, gain in ((0.045, 290.0, 0.75), (0.082, 380.0, 0.6), (0.135, 260.0, 0.6)):
        part = times(0.2)
        place(out, start, panel(part, base, 40.0, int(base)) + contact(part, 800.0, 5000.0, 110.0, int(base) + 1), gain)
    out += 0.65 * crackle(moments, 600.0, 4200.0, 60, 0.02, 0.45, 252, 0.014)
    rng = np.random.default_rng(253)
    for index in range(9):
        part = times(0.09)
        piece = panel(part, rng.uniform(420.0, 900.0), 62.0, 254 + index)
        place(out, 0.24 + 0.05 * index + rng.uniform(0.0, 0.03), piece, 0.42 * (1.0 - 0.07 * index))
    fallen = times(0.3)
    place(out, 0.40, blade(fallen, 610.0, 17.0, 270, 2600.0, 1.0), 0.22)
    return out


def plate(low, damping, seed):
    """A blow on plate: the sheet clanks and is stifled at once, the body under it takes the thud."""
    moments = times(0.36)
    out = sheet(moments, low, 7000.0, 34, damping, seed) + 0.75 * contact(moments, 1200.0, 8000.0, 210.0, seed + 1)
    out += 0.5 * thump(230.0, 98.0, 36.0, moments) * np.exp(-moments * 24.0)
    rattle = times(0.2)
    place(out, 0.055, sheet(rattle, low * 1.9, 7500.0, 16, 34.0, seed + 2), 0.28)
    place(out, 0.098, sheet(rattle, low * 1.6, 7500.0, 16, 38.0, seed + 3), 0.16)
    return out


def leather():
    """A blow on leather and padding: a slap, a stuffed thud, no ring at all."""
    moments = times(0.18)
    out = 0.8 * thump(270.0, 118.0, 40.0, moments) * np.exp(-moments * 28.0)
    out += 1.2 * unit(noise(len(moments), 260.0, 1500.0, 290, 1.5) * np.exp(-moments * 42.0))
    return out + 0.35 * contact(moments, 1200.0, 4200.0, 120.0, 291)


def flesh(peak, base, seconds, seed):
    """A cut: the edge that enters, the meat that closes behind it, a few drops."""
    moments = times(seconds)
    out = 0.5 * thump(base * 2.4, base, 45.0, moments) * np.exp(-moments * 30.0)
    out += 0.55 * contact(moments, 900.0, 6000.0, 95.0, seed)
    out += squelch(moments, peak, seed + 1)
    return out + 0.45 * bubbles(moments, 420.0, 1900.0, 12, 0.03, seconds - 0.06, seed + 2)


def sever():
    """A limb cut off: the edge, the bone that cracks, the meat that tears, the blood that follows."""
    moments = times(0.62)
    out = 0.75 * thump(270.0, 90.0, 34.0, moments) * np.exp(-moments * 19.0)
    out += 0.7 * contact(moments, 1500.0, 9000.0, 75.0, 310)
    out += 0.85 * crackle(moments, 700.0, 3400.0, 22, 0.012, 0.085, 311, 0.012, 1.0)
    tear = times(0.34)
    place(out, 0.05, squelch(tear, 1900.0, 312), 1.0)
    place(out, 0.13, bubbles(times(0.48), 350.0, 2100.0, 34, 0.0, 0.42, 313), 0.55)
    jet = times(0.44)
    spray = noise(len(jet), 900.0, 5200.0, 314, 1.2) * np.exp(-jet * 8.0) * np.minimum(1.0, jet / 0.03)
    place(out, 0.16, unit(spray), 0.35)
    return out


def spurt():
    """Blood under pressure: two beats of a heart through a small hole, then drops."""
    moments = times(0.55)
    beat = np.zeros(len(moments))
    for start, gain in ((0.0, 1.0), (0.19, 0.62)):
        after = np.maximum(moments - start, 0.0)
        beat += gain * np.minimum(1.0, after / 0.012) * np.exp(-after * 15.0)
    out = unit(moving(len(moments), 900.0 + 1900.0 * beat, 0.7, 320, 250.0, 8000.0) * beat)
    return out + 0.7 * bubbles(moments, 480.0, 2600.0, 36, 0.02, 0.48, 321, 1.0)


def head_bounce():
    """A dull thud: bone on frozen ground."""
    moments = times(0.19)
    out = thump(360.0, 142.0, 48.0, moments) * np.exp(-moments * 27.0)
    out += 0.65 * panel(moments, 310.0, 55.0, 330)
    return out + 0.30 * unit(noise(len(moments), 300.0, 1800.0, 331, 1.5) * np.exp(-moments * 60.0))


def body_fall():
    """An armored body that falls: the knees, then all of it, the plates that rattle and settle, the turf."""
    moments = times(0.78)
    out = np.zeros(len(moments))
    for start, gain, base in ((0.0, 0.55, 120.0), (0.15, 0.9, 88.0)):
        part = times(0.45)
        place(out, start, thump(base * 2.4, base, 32.0, part) * np.exp(-part * 17.0)
              + 0.95 * unit(noise(len(part), 200.0, 1500.0, int(base), 1.3) * np.exp(-part * 28.0)), gain)
    rng = np.random.default_rng(341)
    for start, gain in ((0.02, 0.36), (0.16, 0.75), (0.21, 0.48), (0.29, 0.40), (0.40, 0.24), (0.47, 0.14)):
        part = times(0.26)
        place(out, start, sheet(part, rng.uniform(380.0, 700.0), 6500.0, 22, 26.0, 342 + int(start * 100)), gain)
    return out + 0.28 * crackle(moments, 900.0, 4500.0, 60, 0.15, 0.55, 343)


def step(seed, low, base):
    """A boot on rough grass over hard earth: the stems that give way, then the turf that packs."""
    moments = times(0.15)
    out = crackle(moments, low, low * 4.6, 46, 0.0, 0.10, seed, 0.009, 1.2)
    out += 0.35 * unit(noise(len(moments), low * 0.8, low * 3.0, seed + 1, 1.3) * np.sin(
        math.pi * np.clip(moments / 0.13, 0.0, 1.0)) ** 2)
    return out + 0.40 * thump(base * 1.8, base, 50.0, moments) * np.exp(-moments * 45.0)


def jump():
    """A soldier who leaps: the push of the boots, the cloth and the straps that follow."""
    moments = times(0.20)
    out = 0.8 * crackle(moments, 900.0, 3800.0, 24, 0.0, 0.05, 370, 0.009)
    out += unit(moving(len(moments), 420.0 + 6500.0 * moments, 0.8, 371) * np.sin(math.pi * moments / 0.2) ** 2)
    out += 0.5 * thump(190.0, 100.0, 40.0, moments) * np.exp(-moments * 32.0)
    place(out, 0.05, sheet(times(0.12), 900.0, 6000.0, 12, 45.0, 372), 0.12)
    return out


def land():
    """The boots that come back: a thud, the turf, the armor that settles."""
    moments = times(0.24)
    out = 0.8 * thump(230.0, 96.0, 36.0, moments) * np.exp(-moments * 26.0)
    out += 0.8 * unit(noise(len(moments), 220.0, 1300.0, 379, 1.4) * np.exp(-moments * 36.0))
    out += 0.65 * crackle(moments, 800.0, 4000.0, 44, 0.0, 0.10, 380)
    place(out, 0.018, sheet(times(0.2), 620.0, 6500.0, 18, 32.0, 381), 0.30)
    return out


def exhausted():
    """A breath that leaves: noise through an open throat that closes."""
    moments = times(0.55)
    count = len(moments)
    share = moments / moments[-1]
    shape = np.minimum(1.0, moments / 0.05) * (1.0 - share) ** 1.4 * (1.0 + 0.10 * noise(count, 8.0, 26.0, 390))
    out = np.zeros(count)
    for index, (first, last, width, gain) in enumerate(((820.0, 520.0, 0.28, 1.0), (1500.0, 1050.0, 0.20, 0.75),
                                                        (2700.0, 2300.0, 0.18, 0.40), (4200.0, 3300.0, 0.4, 0.20))):
        out += gain * moving(count, first + (last - first) * share, width, 391 + 50 * index, bands=40)
    return out * shape


def war_drum(seconds, base=68.0, damping=6.5, seed=400):
    """One stroke of the biggest drum of the army, loud enough above 200 Hz for the loudspeaker of a phone."""
    moments = times(seconds)
    return skin(moments, base, damping, seed) + 0.75 * skin(moments, base * 2.7, damping * 1.7, seed + 7, 0.6)


def horn():
    """A war horn over the fell: one long call on E, its fifth above, a rough low one under them."""
    out = np.zeros(int(1.7 * RATE))
    place(out, 0.0, horn_note(pitch("E3"), 1.55, 1500.0, 410, 3.0, 0.10))
    place(out, 0.03, horn_note(pitch("E2"), 1.50, 900.0, 412, 2.0, 0.16), 0.7)
    place(out, 0.06, horn_note(pitch("B3"), 1.40, 1700.0, 414, 5.0), 0.55)
    return out + 0.16 * hall(out, 0.9, 415)


def fight():
    """The signal: a stroke of the drum and a blast of horns that jumps to its octave."""
    out = np.zeros(int(1.0 * RATE))
    place(out, 0.0, war_drum(0.8), 1.4)
    for start, length, names in ((0.0, 0.16, "E3 B3"), (0.17, 0.62, "E3 B3 E4 B4")):
        for index, name in enumerate(names.split()):
            place(out, start, horn_note(pitch(name), length, 2800.0, 420 + index, 1.0), 0.62)
    place(out, 0.17, war_drum(0.8, 84.0, 8.0, 425), 1.0)
    return out + 0.12 * hall(out, 0.6, 426)


def bell():
    """A bell of a chapel: the partials of a cast bell on E, its minor third included, the clapper on its lip."""
    moments = times(1.7)
    base = hertz(pitch("E4"))
    partials = []
    for ratio, gain, decay in ((0.5, 0.45, 1.3), (1.0, 0.8, 2.0), (1.19, 0.85, 2.4), (1.5, 0.4, 3.2), (2.0, 1.0, 2.8),
                               (2.52, 0.4, 4.6), (2.67, 0.4, 5.0), (3.01, 0.55, 5.0), (4.07, 0.45, 7.0),
                               (5.22, 0.35, 9.0), (6.45, 0.25, 12.0), (8.1, 0.18, 16.0)):
        for apart in (0.9991, 1.0009):
            partials.append((base * ratio * apart, 0.5 * gain, decay, 0.0))
    out = unit(ring(moments, partials) * np.minimum(1.0, moments / 0.001))
    return (out + 0.30 * contact(moments, 1500.0, 7000.0, 200.0, 430)) * np.minimum(1.0, (1.7 - moments) / 0.7)


def victory():
    """A fanfare: the horns climb from E minor to a bright chord of E major, over the war drum."""
    out = np.zeros(int(2.7 * RATE))
    for start, length, names in ((0.0, 0.15, "E3 B3 E4"), (0.16, 0.15, "E3 B3 E4"), (0.32, 0.36, "G3 D4 G4"),
                                 (0.70, 0.20, "A3 D4 A4"), (0.92, 0.20, "A3 D4 F#4"),
                                 (1.14, 1.35, "E2 E3 B3 E4 G#4 B4 E5")):
        for index, name in enumerate(names.split()):
            place(out, start, horn_note(pitch(name), length, 3000.0, 440 + index, 0.8), 0.6 if start < 1.0 else 0.42)
    for start, gain in ((0.0, 0.8), (0.16, 0.5), (0.32, 1.0), (0.70, 0.8), (0.92, 0.6), (1.14, 1.6), (1.47, 0.5),
                        (1.58, 0.6), (1.69, 0.9)):
        place(out, start, war_drum(0.7, 76.0, 9.0, 447), gain)
    return (out + 0.16 * hall(out, 0.9, 448)) * np.minimum(1.0, (2.7 - times(2.7)) / 0.35)


def warning():
    """Two low strokes, close and heavy, like a heart."""
    out = np.zeros(int(0.85 * RATE))
    place(out, 0.0, war_drum(0.5, 78.0, 10.0, 450), 0.85)
    place(out, 0.23, war_drum(0.62, 64.0, 7.0, 451), 1.0)
    return out


def combo_ready():
    """Two small bright notes, E then B, as a finger on the edge of a blade: the third blow is ready."""
    out = np.zeros(int(0.30 * RATE))
    for start, name, gain in ((0.0, "E6", 0.7), (0.075, "B6", 1.0)):
        moments = times(0.30 - start)
        note = hertz(pitch(name))
        partials = [(note * 0.999, 0.6, 15.0, 0.0), (note * 1.002, 0.6, 15.0, 0.0), (note * 2.76, 0.30, 28.0, 0.5)]
        place(out, start, unit(ring(moments, partials) * np.minimum(1.0, moments / 0.002)), gain)
    return out


def special_start():
    """A breath drawn in: a wind and a growl that climb together and stop short, where the blow leaves."""
    moments = times(0.42)
    count = len(moments)
    climb = np.clip(moments / 0.36, 0.0, 1.0)
    gain = climb ** 1.4 * np.clip((0.42 - moments) / 0.05, 0.0, 1.0)
    out = unit(moving(count, 320.0 * 2.0 ** (3.6 * climb), 0.45, 520) * gain)
    note = hertz(pitch("E3") + 12.0 * climb ** 1.5)
    out += 0.55 * unit(tone(note, saw, 500.0 + 2600.0 * climb ** 2) * gain)
    return out + 0.35 * unit(ring(moments, [(hertz(pitch("E6")), 0.6, 0.0, 0.0), (hertz(pitch("B6")), 0.5, 0.0, 1.0)])
                             * climb ** 4 * gain)


def heavy(moments, low, seed):
    """What the special attacks share: a drum in the ground, a crack, and the air pushed out."""
    out = 0.8 * skin(moments, low, 8.0, seed, 0.7)
    out += 0.7 * contact(moments, 900.0, 7000.0, 90.0, seed + 5)
    return out + 0.35 * unit(noise(len(moments), 200.0, 1400.0, seed + 6, 1.2) * np.exp(-moments * 9.0))


def scythe():
    """The sweep at the legs: a long edge that goes on through the blow."""
    moments = times(0.75)
    count = len(moments)
    edge = np.minimum(1.0, moments / 0.01) * np.exp(-moments * 7.0)
    out = heavy(moments, 92.0, 530)
    out += 0.75 * unit(moving(count, 5200.0 * np.exp(-moments * 4.5) + 700.0, 0.4, 540) * edge)
    return out + 0.45 * blade(moments, 262.0, 8.0, 541, 3000.0)


def splitter():
    """The rising blow that opens a guard: wood and iron that break one after the other."""
    moments = times(0.8)
    out = heavy(moments, 104.0, 550)
    out += 0.8 * panel(moments, 175.0, 16.0, 560)
    out += 0.7 * crackle(moments, 700.0, 4200.0, 40, 0.01, 0.32, 561)
    late = times(0.74)
    place(out, 0.06, sheet(late, 380.0, 4200.0, 26, 11.0, 562), 0.6)
    return out


def lunge():
    """The thrust: a point that goes through, short and hard, and the blade that sings after it."""
    moments = times(0.7)
    out = heavy(moments, 120.0, 570)
    out += 0.9 * contact(moments, 2200.0, 9500.0, 150.0, 580)
    out += 0.75 * blade(moments, 520.0, 6.5, 581, 4300.0, 1.2)
    return out + 0.4 * unit(thump(900.0, 160.0, 45.0, moments) * np.exp(-moments * 20.0))


def crusher():
    """The blow that takes the breath: the biggest drum, armor that gives way, a last push of air."""
    moments = times(0.9)
    out = heavy(moments, 66.0, 590) + 0.8 * war_drum(0.9, 58.0, 5.5, 600)
    out += 0.7 * sheet(moments, 210.0, 2600.0, 30, 9.0, 601)
    late = times(0.7)
    push = np.minimum(1.0, late / 0.05) * np.exp(-late * 8.0)
    place(out, 0.12, unit(moving(len(late), 1100.0 * np.exp(-late * 3.0) + 300.0, 0.6, 602) * push), 0.45)
    return out


def counter_start():
    """A glint: a high blade drawn along another one."""
    moments = times(0.34)
    out = blade(moments, 760.0, 15.0, 610, 5200.0, 0.9)
    out += 0.7 * unit(ring(moments, [(hertz(pitch("B6")), 0.8, 13.0, 0.0), (hertz(pitch("E7")), 1.0, 15.0, 0.0)]))
    slide = np.minimum(1.0, moments / 0.015) * np.exp(-moments * 16.0)
    return out + 0.35 * unit(moving(len(moments), 3500.0 + 14000.0 * moments, 0.3, 611) * slide)


def counter_hit():
    """The answer that lands: a full stroke under an open chord of E and B that rings."""
    moments = times(0.85)
    singing = []
    for name, gain, decay in (("E5", 0.9, 4.5), ("B5", 1.0, 4.8), ("E6", 0.9, 5.2), ("G#6", 0.35, 6.5),
                              ("B6", 0.6, 7.0)):
        for apart in (0.9985, 1.0017):
            singing.append((hertz(pitch(name)) * apart, 0.5 * gain, decay, 0.0))
    out = unit(ring(moments, singing) * np.minimum(1.0, moments / 0.001))
    out += 0.9 * skin(moments, 98.0, 10.0, 620, 0.7) + 0.6 * contact(moments, 1500.0, 9000.0, 160.0, 625)
    return out + 0.45 * blade(moments, 430.0, 8.5, 626, 4000.0)


def caw(seconds, note, seed):
    """One cry: a torn buzz that falls, through the short throat of a big bird."""
    moments = times(seconds)
    count = len(moments)
    share = moments / moments[-1]
    rough = noise(count, 30.0, 140.0, seed)
    frequency = note * (0.90 + 0.22 * np.sin(math.pi * share ** 0.7) - 0.14 * share) * (1.0 + 0.022 * rough)
    source = tone(frequency, lambda number: 1.0 / number ** 0.35, top=8000.0)
    source += 0.7 * noise(count, 900.0, 5000.0, seed + 1)
    bins = np.fft.rfftfreq(count, 1.0 / RATE)
    throat = sum(gain * np.exp(-((bins - center) / width) ** 2) for center, width, gain in (
        (1150.0, 320.0, 1.0), (1800.0, 380.0, 0.9), (3100.0, 600.0, 0.45), (4500.0, 900.0, 0.18)))
    out = np.fft.irfft(np.fft.rfft(source) * throat, count)
    return unit(out * (1.0 + 0.5 * rough.clip(-1.5, 1.5) / 1.5) * hold(count, 0.025, 0.09) * (1.0 - 0.45 * share))


def crow():
    """Two cries of a crow, the second one lower and farther."""
    out = np.zeros(int(0.72 * RATE))
    place(out, 0.0, caw(0.29, 430.0, 460))
    place(out, 0.38, caw(0.27, 395.0, 463), 0.72)
    return out + 0.10 * hall(out, 0.4, 466)


def thunder(seconds, crack, roll, top, seed):
    """A clap of thunder. The lightning is long, so its noise comes piece after piece: first the pieces of the crack (as
    many as asked, in a quarter of a second), then the roll, whose pieces are lower, softer and longer the later they
    come. The distance takes the highs (the top, in Hz) and rounds the attacks."""
    rng = np.random.default_rng(seed)
    moments = times(seconds)
    out = np.zeros(len(moments))
    for index in range(roll):
        share = (index + rng.random()) / roll
        start = 0.86 * seconds * share ** 1.35 if index else 0.0
        length = rng.uniform(0.35, 0.75) * (0.7 + 0.8 * share)
        piece = times(min(seconds - start, 2.2 * length))
        high = max(150.0, top * math.exp(-2.6 * share) * rng.uniform(0.7, 1.2))
        rise = rng.uniform(0.012, 0.05) * (1.0 + 2.5 * share) * (1.0 if crack else 3.5)
        boom = noise(len(piece), 38.0, high, seed * 50 + index, 1.7) * np.minimum(1.0, piece / rise) ** 1.5
        swell = 1.0 if crack else 0.45 + 0.75 * math.sin(math.pi * min(1.0, 0.25 + share)) ** 2
        place(out, start, boom * np.exp(-piece * 2.6 / length), rng.uniform(0.2, 1.0) * swell * math.exp(-2.1 * share))
    for index in range(crack):
        start = 0.26 * (index / crack) ** 1.3 + rng.uniform(0.0, 0.012)
        piece = times(0.16)
        snap = noise(len(piece), 220.0, 2.6 * top, seed * 70 + index, 1.2) * np.exp(-piece * rng.uniform(28.0, 70.0))
        place(out, start, snap * np.minimum(1.0, piece / 0.0006), rng.uniform(0.6, 1.5) * (1.0 - 0.5 * index / crack))
        place(out, start, thump(150.0, 48.0, 22.0, piece) * np.exp(-piece * 12.0) * hold(len(piece), 0.001, 0.03), 0.8)
    return np.tanh(0.45 * out)


# The resonances of a mouth that shouts, in Hz: a, o, e, and an open growl.
VOWELS = ((730.0, 1150.0, 2500.0), (480.0, 850.0, 2400.0), (560.0, 1750.0, 2500.0), (640.0, 1000.0, 2300.0))


def shout(seconds, base, vowel, rise, seed):
    """A man who shouts: a rough buzz through the resonances of his mouth, whose pitch climbs then falls."""
    moments = times(seconds)
    count = len(moments)
    share = moments / seconds
    shaking = 0.018 * noise(count, 3.0, 22.0, seed)
    note = base * (1.0 + rise * np.sin(math.pi * share ** 0.7) + shaking)
    mouth = VOWELS[vowel]

    def shape(number):
        place_of = number * base * (1.0 + 0.6 * rise)
        return sum(gain * math.exp(-((place_of - center) / (0.16 * center + 40.0)) ** 2)
                   for center, gain in zip(mouth, (1.0, 0.7, 0.2))) + 0.05 / number

    out = tone(note, shape, top=2800.0)
    out += 0.12 * np.std(out) * noise(count, 500.0, 2200.0, seed + 1, 1.2)
    out *= 0.75 + 0.25 * np.clip(noise(count, 18.0, 45.0, seed + 2), -1.0, 1.0)
    return unit(out * hold(count, 0.05, 0.45 * seconds))


def far(track, seconds, top, seed):
    """What the distance does to a track of a loop, for each side: hundreds of echoes that melt one into the other, on
    the circle, then the highs lost in the air and the lows lost in the ground."""
    count = track.shape[-1]
    moments = times(seconds)
    bins = np.fft.rfftfreq(count, 1.0 / RATE)
    bins[0] = 1e-9
    air = 1.0 / (1.0 + (bins / top) ** 2) / np.sqrt(1.0 + (130.0 / bins) ** 4)
    sides = []
    for side in range(2):
        answer = np.zeros(count)
        answer[:len(moments)] = noise(len(moments), 120.0, 3500.0, seed + side, 1.0) * np.minimum(
            1.0, moments / 0.02) * np.exp(-moments * 5.0 / seconds)
        answer /= np.sqrt(np.sum(answer ** 2))
        answer[0] += 0.25
        sides.append(np.fft.irfft(np.fft.rfft(track[side]) * np.fft.rfft(answer) * air, count))
    return np.array(sides)


def scatter(track, parts, start, gain, angle):
    """Adds a sound to a stereo loop, on the circle; angle: 0 on the left, 1 on the right."""
    index = (int(start * RATE) + np.arange(len(parts))) % track.shape[1]
    track[0, index] += parts * gain * math.cos(angle * math.pi / 2.0)
    track[1, index] += parts * gain * math.sin(angle * math.pi / 2.0)


def cheer(voices, base, seed):
    """An army that cheers on the other side of the moor: a crowd that rises on the same long cry, each man a little
    before or after the others, and lets it fall."""
    rng = np.random.default_rng(seed)
    length = 2.4
    out = np.zeros((2, int((length + 1.0) * RATE)))
    for index in range(voices):
        cry = shout(rng.uniform(0.9, 1.6), base * rng.uniform(0.8, 1.35), int(rng.integers(2)), rng.uniform(0.15, 0.4),
                    seed + 10 + 3 * index)
        scatter(out, cry, abs(rng.normal(0.18, 0.16)), rng.uniform(0.4, 1.0), 0.0)
    return far(out, 0.8, 1500.0, seed + 5)[0, :int(length * RATE)] * np.minimum(1.0, (length - times(length)) / 0.8)


def far_horn():
    """The horn of a charge on the other side of the moor: E, then the B above, held."""
    out = np.zeros((2, int(3.4 * RATE)))
    scatter(out, horn_note(pitch("E3"), 0.42, 1300.0, 2700, 2.0, 0.08), 0.0, 1.0, 0.0)
    scatter(out, horn_note(pitch("B3"), 1.35, 1500.0, 2705, 4.0, 0.05), 0.40, 1.0, 0.0)
    return far(out, 1.3, 1100.0, 2710)[0, :int(2.6 * RATE)] * np.minimum(1.0, (2.6 - times(2.6)) / 0.7)


def menu():
    """A knuckle on a small piece of wood."""
    moments = times(0.06)
    return panel(moments, 690.0, 78.0, 470) + 0.25 * contact(moments, 1500.0, 5000.0, 420.0, 471)


def select():
    """A buckle that closes: two small clicks of metal."""
    out = np.zeros(int(0.13 * RATE))
    first = times(0.13)
    place(out, 0.0, blade(first, 980.0, 40.0, 480, 4200.0, 0.9)
          + 0.4 * contact(first, 2500.0, 9000.0, 500.0, 481), 0.55)
    second = times(0.09)
    place(out, 0.034, blade(second, 1230.0, 30.0, 482, 5000.0, 0.9) + 0.3 * panel(second, 520.0, 80.0, 483))
    return out


def hall(samples, seconds, seed):
    """The answer of the valley: a decaying noise convolved with the sound, cut at the length of the sound."""
    moments = times(seconds)
    answer = noise(len(moments), 250.0, 3000.0, seed, 1.0) * np.exp(-moments * 6.9 / seconds) * np.minimum(
        1.0, moments / 0.03)
    size = len(samples) + len(answer)
    out = np.fft.irfft(np.fft.rfft(samples, size) * np.fft.rfft(answer, size), size)[:len(samples)]
    return out / np.max(np.abs(out)) * np.max(np.abs(samples))


# The effects: how to make each one, its loudness (see loudness()), the time of its last fade, then what the checks
# expect: the shortest and the longest duration in seconds, the lowest and the highest center of its spectrum in Hz.
EFFECTS = {
    "swing-light": (lambda: swing(0.24, 0.10, 2300.0, 1.5, 100), -21.0, 0.05, (0.15, 0.30), (900, 3600)),
    "swing-heavy": (lambda: swing(0.40, 0.19, 950.0, 1.6, 150), -19.0, 0.08, (0.30, 0.50), (450, 1700)),
    "clang-1": (lambda: clang(338.0, 452.0, 7.5, 0.62, 200), -13.0, 0.15, (0.4, 0.8), (1800, 4600)),
    "clang-2": (lambda: clang(402.0, 521.0, 6.5, 0.68, 203, 0.45), -13.0, 0.15, (0.4, 0.8), (1800, 4900)),
    "clang-3": (lambda: clang(287.0, 384.0, 9.0, 0.56, 206), -13.0, 0.15, (0.4, 0.8), (1600, 4600)),
    "parry": (parry, -11.0, 0.25, (0.7, 1.2), (2300, 5500)),
    "clash": (clash, -10.0, 0.2, (0.6, 1.0), (1200, 4000)),
    "shield-1": (lambda: shield(196.0, 25.0, 905.0, 230), -13.0, 0.06, (0.2, 0.4), (250, 1300)),
    "shield-2": (lambda: shield(174.0, 21.0, 780.0, 233), -13.0, 0.06, (0.2, 0.4), (220, 1300)),
    "shield-3": (lambda: shield(223.0, 29.0, 1010.0, 236), -13.0, 0.06, (0.2, 0.4), (250, 1400)),
    "chop": (chop, -12.0, 0.04, (0.15, 0.3), (300, 1500)),
    "shield-break": (shield_break, -11.5, 0.1, (0.6, 1.0), (400, 1900)),
    "plate-1": (lambda: plate(410.0, 15.0, 280), -13.0, 0.1, (0.25, 0.5), (900, 3200)),
    "plate-2": (lambda: plate(330.0, 12.5, 284), -13.0, 0.1, (0.25, 0.5), (800, 3200)),
    "leather": (leather, -14.0, 0.05, (0.12, 0.25), (150, 1100)),
    "flesh-1": (lambda: flesh(1500.0, 96.0, 0.24, 300), -13.0, 0.05, (0.15, 0.35), (250, 1700)),
    "flesh-2": (lambda: flesh(1150.0, 82.0, 0.27, 340), -13.0, 0.05, (0.15, 0.35), (200, 1700)),
    "flesh-3": (lambda: flesh(1900.0, 110.0, 0.21, 380), -13.0, 0.05, (0.15, 0.35), (250, 1900)),
    "sever": (sever, -11.0, 0.12, (0.4, 0.8), (300, 2200)),
    "spurt": (spurt, -17.0, 0.08, (0.4, 0.7), (800, 3200)),
    "head-bounce": (head_bounce, -15.0, 0.05, (0.12, 0.25), (130, 800)),
    "body-fall": (body_fall, -13.5, 0.12, (0.6, 1.0), (200, 1900)),
    "step-1": (lambda: step(350, 700.0, 95.0), -27.0, 0.03, (0.08, 0.2), (700, 3400)),
    "step-2": (lambda: step(360, 600.0, 86.0), -27.0, 0.03, (0.08, 0.2), (600, 3400)),
    "jump": (jump, -23.0, 0.05, (0.1, 0.25), (400, 2600)),
    "land": (land, -18.0, 0.05, (0.15, 0.3), (200, 2200)),
    "exhausted": (exhausted, -19.0, 0.08, (0.4, 0.7), (600, 2600)),
    "horn": (horn, -14.0, 0.25, (1.2, 2.0), (250, 1200)),
    "drum": (lambda: war_drum(0.62), -13.0, 0.15, (0.4, 0.8), (100, 800)),
    "fight": (fight, -11.0, 0.2, (0.7, 1.2), (150, 1500)),
    "bell": (bell, -14.0, 0.2, (1.2, 2.0), (400, 2000)),
    "victory": (victory, -13.0, 0.2, (2.0, 3.2), (200, 1500)),
    "warning": (warning, -12.5, 0.15, (0.6, 1.2), (100, 800)),
    "combo-ready": (combo_ready, -22.0, 0.08, (0.2, 0.4), (1300, 3200)),
    "special-start": (special_start, -17.0, 0.03, (0.3, 0.5), (700, 3500)),
    "scythe": (scythe, -9.5, 0.2, (0.6, 1.0), (300, 2600)),
    "splitter": (splitter, -9.5, 0.2, (0.6, 1.0), (300, 2600)),
    "lunge": (lunge, -9.5, 0.2, (0.6, 1.0), (500, 3600)),
    "crusher": (crusher, -9.5, 0.25, (0.7, 1.1), (150, 1800)),
    "counter-start": (counter_start, -16.0, 0.1, (0.2, 0.45), (2500, 6500)),
    "counter-hit": (counter_hit, -10.5, 0.25, (0.7, 1.1), (600, 2800)),
    "crow": (crow, -20.0, 0.08, (0.4, 0.9), (900, 2700)),
    "thunder-1": (lambda: thunder(3.8, 9, 22, 1500.0, 900), -10.0, 1.0, (2.5, 6.0), (450, 2600)),
    "thunder-2": (lambda: thunder(4.3, 3, 24, 800.0, 901), -12.5, 1.1, (2.5, 6.0), (250, 1300)),
    "thunder-3": (lambda: thunder(4.6, 0, 24, 420.0, 902), -16.0, 1.2, (2.5, 6.0), (120, 600)),
    "cheer-1": (lambda: cheer(46, 150.0, 2400), -20.0, 0.3, (2.0, 3.0), (400, 1300)),
    "cheer-2": (lambda: cheer(42, 172.0, 3000), -20.0, 0.3, (2.0, 3.0), (400, 1300)),
    "far-horn": (far_horn, -21.0, 0.3, (2.0, 3.0), (200, 900)),
    "menu": (menu, -24.0, 0.02, (0.03, 0.1), (500, 2400)),
    "select": (select, -22.0, 0.03, (0.05, 0.2), (2200, 6500)),
}
FAMILIES = ("clang", "shield", "plate", "flesh", "step", "cheer")


def hearing(count):
    """The frequencies of the spectrum of so many samples, and how much of each one is heard: the lows are taken down
    and the highs are raised, the way the ear and a small loudspeaker do it."""
    bins = np.fft.rfftfreq(count, 1.0 / RATE)
    bins[0] = 1e-9
    return bins, (1.0 + 0.58 / (1.0 + (1500.0 / bins) ** 2)) / np.sqrt(1.0 + (90.0 / bins) ** 4)


def loudness(samples):
    """How loud a sound is heard, in decibels: the RMS of its loudest 80 ms, weighed by hearing()."""
    window = int(0.08 * RATE)
    count = len(samples) + 2 * window
    heard = np.fft.irfft(np.fft.rfft(samples, count) * hearing(count)[1], count)
    total = np.concatenate(([0.0], np.cumsum(heard ** 2)))
    return 10.0 * math.log10(np.max(total[window:] - total[:-window]) / window + 1e-12)


def limited(samples):
    """A soft limiter: straight under 0.6, then bent toward the ceiling."""
    knee = 0.6
    size = np.abs(samples)
    bent = knee + (CEILING - knee) * np.tanh((size - knee) / (CEILING - knee))
    return np.where(size <= knee, samples, np.sign(samples) * bent)


def finish(samples, target, fade_out):
    """An effect as it is written: no offset, short fades, the asked loudness, never above the ceiling."""
    window = hold(len(samples), 0.001, fade_out) ** 2
    samples = samples * window
    samples = samples - window * np.sum(samples) / np.sum(window)
    low, high = 0.0, 40.0 / np.max(np.abs(samples))
    for _ in range(40):
        middle = 0.5 * (low + high)
        if loudness(limited(samples * middle)) < target:
            low = middle
        else:
            high = middle
    pushed = low * np.max(np.abs(samples))
    out = limited(samples * low)
    return out - window * np.sum(out) / np.sum(window), pushed


def write_wav(path, channels):
    """Writes 16-bit PCM samples, given as an array of shape (channels, samples)."""
    data = np.round(np.clip(channels, -1.0, 1.0) * 32767.0).astype("<i2")
    with wave.open(path, "wb") as out:
        out.setnchannels(data.shape[0])
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(data.T.tobytes())


def write_ogg(name, channels, quality, serial):
    """Encodes a stereo loop, through a temporary WAV file."""
    source = os.path.join(SOUNDS, name + "-source.wav")
    write_wav(source, channels)
    try:
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", source, "-map_metadata", "-1", "-c:a", "libvorbis",
                        "-q:a", str(quality), "-fflags", "+bitexact", "-flags:a", "+bitexact", "-serial_offset",
                        str(serial), os.path.join(SOUNDS, name + ".ogg")], check=True)
    finally:
        os.remove(source)


def effects():
    """Writes every effect. Returns how far each one was pushed into the limiter."""
    pushed = {}
    for name, (make, target, fade_out, _, _) in EFFECTS.items():
        samples, pushed[name] = finish(make(), target, fade_out)
        write_wav(os.path.join(SOUNDS, name + ".wav"), samples[None, :])
    return pushed


# --- Weather ----------------------------------------------------------------------------------------------------------

# Three lengths without a common measure, so that the loops never meet twice at the same place in a match.
WIND_SECONDS = 20
GALE_SECONDS = 23
RAIN_SECONDS = 19


def wind():
    """The wind over the fell: a low breath, gusts that raise its pitch, a faint whistle in the grass; every movement is
    a whole number of turns in the loop, so that it has neither start nor end."""
    count = WIND_SECONDS * RATE
    turn = math.tau * np.arange(count) / count
    sides = []
    for side in range(2):
        shift = 0.7 * side
        gust = (0.5 + 0.24 * np.sin(2 * turn + shift) + 0.16 * np.sin(3 * turn + 1.1 - shift)
                + 0.10 * np.sin(7 * turn + 2.3 + shift) + 0.05 * np.sin(11 * turn + 0.4))
        seed = 500 + 200 * side
        out = 0.55 * noise(count, 90.0, 420.0, seed, 1.2) * (0.45 + 0.55 * gust)
        out += moving(count, 330.0 + 620.0 * gust, 0.65, seed + 1, 160.0, 4000.0, 24) * (0.12 + gust ** 1.6)
        out += 0.28 * moving(count, 900.0 + 700.0 * gust, 0.07, seed + 60, 700.0, 2200.0, 70) * gust ** 3
        sides.append(out)
    out = np.array(sides)
    out = np.roll(out, -quiet_seam(out), axis=1)
    return out / np.max(np.abs(out)) * 0.40


def gusts(count, seed):
    """The strength of a gale, from 0 to 1, on a circle: waves of random heights and phases whose periods, from 2 to 12
    seconds, share no rhythm, bent so that the lulls are long and the gusts stand out, and a quick flutter."""
    rng = np.random.default_rng(seed)
    turn = math.tau * np.arange(count) / count
    slow = sum(rng.uniform(0.6, 1.2) / order ** 0.35 * np.sin(order * turn + rng.uniform(0.0, math.tau))
               for order in (2, 3, 5, 7, 8, 11))
    slow = (slow - np.min(slow)) / (np.max(slow) - np.min(slow))
    quick = sum(np.sin(order * turn + rng.uniform(0.0, math.tau)) for order in (29, 41, 53, 67)) / 4.0
    return np.clip(slow ** 1.35 + 0.10 * quick * slow, 0.0, 1.1)


def gale():
    """The wind of a storm: a roar near the ground, gusts that rise and fall, the howl of the banners and the ropes at
    the top of each one, the hiss of the grass that lies down. The gusts reach the right side a little later."""
    count = GALE_SECONDS * RATE
    strength = gusts(count, 950)
    sides = []
    for side in range(2):
        gust = np.roll(strength, int(0.22 * side * RATE))
        seed = 960 + 300 * side
        out = 0.75 * noise(count, 70.0, 330.0, seed, 1.2) * (0.30 + 0.70 * gust)
        out += 0.95 * moving(count, 300.0 + 850.0 * gust, 0.75, seed + 1, 140.0, 5000.0, 26) * (0.16 + gust ** 1.4)
        for index, (low, rise) in enumerate(((430.0, 330.0), (690.0, 420.0))):
            howl = moving(count, low + rise * gust, 0.06, seed + 40 + 100 * index, 380.0, 1300.0, 70)
            out += (0.80 - 0.25 * index) * howl * gust ** 2.4
        out += 0.30 * noise(count, 2400.0, 7500.0, seed + 30, 1.2) * gust ** 2.2
        sides.append(out)
    out = np.array(sides)
    out = np.roll(out, -quiet_seam(out), axis=1)
    return out / np.max(np.abs(out)) * 0.65


def rain():
    """A full rain on grass and leaves: the wash of the far drops, one for each side, and thousands of near ones, bright
    ticks on the leaves and dull pats in the grass. No drop is much louder than the others, so none is heard again when
    the loop comes back."""
    count = RAIN_SECONDS * RATE
    rng = np.random.default_rng(980)
    both = noise(count, 450.0, 3600.0, 981, 0.9)
    out = np.array([0.75 * noise(count, 400.0, 3800.0, 982 + side, 0.9) + 0.35 * both
                    + 0.22 * noise(count, 180.0, 700.0, 984 + side, 1.2) for side in range(2)])
    out /= np.sqrt(np.mean(out ** 2))
    near = ((110, 1800.0, 4400.0, 0.007, 4.2, 1000), (70, 700.0, 2200.0, 0.012, 4.2, 1100),
            (28, 350.0, 1100.0, 0.020, 3.0, 1200))
    for density, low, high, length, gain, seed in near:
        grain = times(length)
        shape = np.exp(-grain * 5.0 / length) * hold(len(grain), 0.0004, 0.002)
        drops = [unit(noise(len(grain), low * scale, high * scale, seed + index, 1.5) * shape)
                 for index, scale in enumerate(np.linspace(0.75, 1.3, 48))]
        for _ in range(density * RAIN_SECONDS):
            index = (rng.integers(count) + np.arange(len(grain))) % count
            angle = rng.uniform(0.1, 0.9) * math.pi / 2.0
            drop = drops[rng.integers(len(drops))] * gain * rng.uniform(0.35, 1.0)
            out[0, index] += drop * math.cos(angle)
            out[1, index] += drop * math.sin(angle)
    out = np.roll(out, -quiet_seam(out), axis=1)
    return np.tanh(out * 0.16) * 0.60


# --- Battle -----------------------------------------------------------------------------------------------------------

BATTLE_SECONDS = 37  # without a common measure with the loops of the weather

def battle():
    """Two armies that fight on the other side of the moor: hundreds of shouts and of blades, so many and so far that
    none is heard alone, the breath of the crowd that swells and falls, two calls of a drum and one of a horn lost in
    them. The crimson army is a little to the left, with lower voices, the azure one a little to the right."""
    count = BATTLE_SECONDS * RATE
    rng = np.random.default_rng(1500)
    turn = math.tau * np.arange(count) / count
    swell_of = 0.5 + 0.22 * np.sin(2 * turn + 0.6) + 0.17 * np.sin(5 * turn + 2.1) + 0.11 * np.sin(9 * turn + 4.0)

    crowd = np.zeros((2, count))
    voices = [shout(rng.uniform(0.35, 1.0), rng.uniform(105.0, 215.0), int(rng.integers(4)), rng.uniform(0.1, 0.5),
                    1510 + 3 * index) for index in range(72)]
    for _ in range(17 * BATTLE_SECONDS):
        start = rng.uniform(0.0, BATTLE_SECONDS)
        strength = 0.55 + 0.75 * swell_of[int(start * RATE)]
        voice = int(rng.integers(72))
        side = rng.beta(2.2, 3.6) if voice % 2 else rng.beta(3.6, 2.2)
        scatter(crowd, voices[voice], start, strength * rng.uniform(0.45, 1.0), side)

    steel = np.zeros((2, count))
    blades = [unit(clang(rng.uniform(260.0, 460.0), rng.uniform(380.0, 620.0), rng.uniform(9.0, 16.0), 0.45,
                         1800 + 10 * index)) for index in range(24)]
    boards = [unit(shield(rng.uniform(150.0, 240.0), 24.0, rng.uniform(700.0, 1000.0), 2100 + 10 * index))
              for index in range(8)]
    for _ in range(11 * BATTLE_SECONDS):
        start = rng.uniform(0.0, BATTLE_SECONDS)
        struck = blades[rng.integers(24)] if rng.random() < 0.75 else boards[rng.integers(8)]
        scatter(steel, struck, start, (0.4 + 0.8 * swell_of[int(start * RATE)]) * rng.uniform(0.3, 1.0),
                rng.beta(2.5, 2.5))

    calls = np.zeros((2, count))
    for first, strokes in ((6.0, (0.0, 0.43, 0.87, 1.74, 2.17, 2.61)), (24.5, (0.0, 0.87, 1.30, 1.74, 2.61))):
        for index, stroke in enumerate(strokes):
            scatter(calls, war_drum(0.8, 72.0, 6.0, 2300 + index), first + stroke, 0.8 + 0.2 * (index % 2), 0.35)
    for start, note, length in ((15.0, "E3", 0.7), (15.75, "B3", 1.5)):
        scatter(calls, horn_note(pitch(note), length, 900.0, 2320, 2.0, 0.1), start, 0.55, 0.7)

    breath = np.array([moving(count, 420.0 + 260.0 * swell_of, 0.55, 2340 + 100 * side, 180.0, 1800.0, 22)
                       * (0.45 + 0.75 * swell_of) for side in range(2)])

    def level(track):
        return track / np.sqrt(np.mean(track ** 2))

    out = level(far(crowd, 0.9, 1300.0, 2600)) + 0.50 * level(far(steel, 1.1, 1900.0, 2610))
    out += 0.42 * level(far(breath, 0.5, 1300.0, 2620)) + 0.40 * level(far(calls, 1.6, 700.0, 2630))
    # Cut in a lull: the less there is at the seam, the less the encoding of the file changes there.
    lull = int(0.6 * RATE)
    total = np.cumsum(np.concatenate((np.sum(out ** 2, axis=0), np.sum(out[:, :lull] ** 2, axis=0))))
    out = np.roll(out, -int(np.argmin(total[lull:] - total[:-lull])), axis=1)
    out = np.roll(out, -quiet_seam(out[:, :lull]), axis=1)
    return np.tanh(0.30 * out) * 0.60


def quiet_seam(channels):
    """The place of a loop where it can be cut best: where both sides are close to zero and nearly flat."""
    here = np.abs(channels).sum(axis=0) + np.abs(np.roll(channels, 1, axis=1)).sum(axis=0)
    return int(np.argmin(here + 2.0 * np.abs(channels - np.roll(channels, 1, axis=1)).sum(axis=0)))


# --- Music ------------------------------------------------------------------------------------------------------------

STEP = 3196  # samples of a quaver of 12/8: 138 beats a minute, so that a bar is a whole number of samples
BAR = 12 * STEP

# A chord: its bass note, and the four notes of its voicing.
CHORDS = {
    "Em": ("E2", "E3 B3 E4 G4"), "D": ("D2", "D3 A3 D4 F#4"), "G": ("G2", "D3 B3 D4 G4"), "C": ("C2", "E3 G3 C4 E4"),
    "A": ("A1", "E3 A3 C#4 E4"), "Am": ("A1", "E3 A3 C4 E4"), "Bm": ("B1", "F#3 B3 D4 F#4"),
    "B": ("B1", "F#3 B3 D#4 F#4"),
}

# One token for each bar: a chord, or the chords of its two halves around a slash.
CALL = "Em Em C/D Em/D"
THEME = "Em G/D Em C/D Em G/A G/D D/Em"
THEME_HIGH = "Em G/D Em C/D Em G/A C/D D/Em"
RIDE = "C D Em A C G Am B"
CALM = "Em Bm C G Am Em C D"
RISE = "Em G C/D B"
TAG = "Em C/D Em C/D"
PROGRESSION = " ".join((CALL, THEME, THEME_HIGH, RIDE, CALM, RISE, THEME_HIGH, TAG)).split()

SECTIONS = (("call", 0, 4), ("theme", 4, 8), ("theme-two", 12, 8), ("ride", 20, 8), ("calm", 28, 8), ("rise", 36, 4),
            ("theme-high", 40, 8), ("tag", 48, 4))
BARS = 52
TOTAL = BARS * BAR

# The melodies: a string for each bar, each note with its length in quavers ("r" is a rest, "~" a grace note).
THEME_LINE = ["E5:2 E5:1 G5:3~ F#5:2 D5:1 E5:3", "G5:2 A5:1 B5:3~ A5:2 F#5:1 D5:3", "E5:2 E5:1 G5:3~ F#5:2 G5:1 A5:3",
              "G5:2 E5:1 C5:3 D5:2 E5:1 F#5:3", "E5:2 E5:1 G5:3~ F#5:2 D5:1 E5:3", "G5:2 A5:1 B5:3~ C#6:2 B5:1 A5:3",
              "B5:2 D6:1 B5:3~ A5:2 F#5:1 D5:3", "F#5:2 E5:1 D5:3 E5:5~ r:1"]
THEME_HIGH_LINE = THEME_LINE[:5] + ["G5:2 A5:1 B5:3 C#6:2 D6:1 E6:3~", "E6:2 C6:1 G5:3 A5:2 F#5:1 D5:3",
                                    "F#5:2 E5:1 D5:3 E5:5~ r:1"]
RIDE_LINE = ["G5:5 E5:1 G5:3 C6:3", "A5:5 F#5:1 D5:3 F#5:3", "B5:5~ A5:1 G5:3 E5:3", "C#6:5 B5:1 A5:3 E5:3",
             "E6:5~ D6:1 C6:3 G5:3", "D6:5 C6:1 B5:3 G5:3", "C6:3 B5:3 A5:3 C6:3", "B5:6 F#5:2 G5:1 F#5:2 D#5:1"]
CALM_LINE = ["E5:4 E5:2 G5:6", "F#5:4 D5:2 B4:6", "E5:4 G5:2 B5:6", "A5:4 G5:2 D5:6", "C5:4 E5:2 A5:6",
             "G5:4 F#5:2 E5:6", "G5:4 A5:2 C6:3 B5:3", "A5:9 r:3"]
CALM_UNDER = ["A4:6 C5:6", "B4:6 G4:6", "E5:6 G5:6", "F#5:9 r:3"]  # its last four bars
CALL_HORNS = ["E3:2 E3:1 G3:3 F#3:2 D3:1 E3:3", "r:9 B2:2 D3:1", "E3:2 E3:1 G3:3 F#3:2 G3:1 A3:3", "B3:6 A3:3 F#3:3"]
RISE_HORNS = ["E3:2 E3:1 G3:3 F#3:2 D3:1 E3:3", "G3:2 G3:1 B3:3 A3:2 F#3:1 G3:3", "C4:2 C4:1 E4:3 D4:2 D4:1 F#4:3",
              "F#4:2 F#4:1 F#4:3 B3:2 D#4:1 F#4:2 r:1"]
TAG_LINE = ["E5:2 E5:1 G5:3 F#5:2 D5:1 E5:3", "r:12", "E5:2 E5:1 G5:3 F#5:2 G5:1 A5:3", "r:12"]
TAG_HORNS = ["r:12", "E4:2 E4:1 G4:3 F#4:2 D4:1 F#4:3", "r:12", "E4:2 E4:1 G4:3 A4:2 F#4:1 D4:3"]


def bar_chords():
    """The chord of each half bar."""
    halves = []
    for token in PROGRESSION:
        parts = token.split("/")
        halves += [CHORDS[parts[0]], CHORDS[parts[-1]]]
    return halves


def melody(first, bars):
    """The notes of a melody: (quaver, length in quavers, note, whether it starts with a grace note)."""
    notes = []
    for index, text in enumerate(bars):
        step = (first + index) * 12
        for token in text.split():
            name, length = token.rstrip("~").split(":")
            if name != "r":
                notes.append((step, int(length), pitch(name), token.endswith("~")))
            step += int(length)
        if step != (first + index + 1) * 12:
            raise ValueError("Bar of the wrong length: " + text)
    return notes


class Mixer:
    """The tracks of the tune, each a stereo circle as long as the loop."""

    def __init__(self):
        self.tracks = {}
        self.rng = np.random.default_rng(600)

    def add(self, track, step, samples, gain=1.0, pan=0.0, loose=0.0):
        """Adds a sound at a quaver (which may be a fraction), moved by chance by at most loose seconds: the hands of
        musicians. The pan goes from -1 (left) to 1."""
        out = self.tracks.setdefault(track, np.zeros((2, TOTAL)))
        offset = int(round(step * STEP + self.rng.uniform(-loose, loose) * RATE))
        gain *= 1.0 + 5.0 * loose * self.rng.uniform(-1.0, 1.0)
        index = (offset + np.arange(len(samples))) % TOTAL
        angle = (pan + 1.0) * math.pi / 4.0
        out[0, index] += samples * gain * math.cos(angle) * math.sqrt(2.0)
        out[1, index] += samples * gain * math.sin(angle) * math.sqrt(2.0)


def steps(count, tail=0.0):
    """The instants of a note of so many quavers, plus a tail in seconds."""
    return np.arange(int(count * STEP + tail * RATE)) / RATE


def noted(moments, gate, attack, release):
    """The envelope of a held note: a rise, then an exponential fall once the note is left."""
    out = np.minimum(1.0, moments / attack) * np.where(moments < gate, 1.0, np.exp(-(moments - gate) / release))
    return out * np.minimum(1.0, (moments[-1] - moments) / 0.004)


def shaken(moments, note, depth, speed, late, grace, before=0.0):
    """The frequency of a played note: its grace note or its slide, then a vibrato that comes late."""
    vibrato = depth * np.clip((moments - late) / 0.2, 0.0, 1.0) * np.sin(math.tau * speed * moments)
    start = 2.0 / (1.0 + np.exp((moments - 0.050) / 0.004)) if grace else before * np.exp(-moments / 0.014)
    return hertz(note + vibrato + start)


def shawm(note, length, grace):
    """A shawm, the oboe of the battlefields: a thin pulse, nasal by the resonances of its track."""
    gate = length * STEP / RATE * 0.90
    moments = steps(length, 0.10)
    frequency = shaken(moments, note, 0.16, 5.6, 0.20, grace, -0.8)
    bright = 3300.0 * (0.75 + 0.25 * np.exp(-moments * 8.0))
    out = tone(frequency, pulse(0.22), bright, 9500.0) + 0.35 * tone(frequency * 1.004, pulse(0.3), bright, 9500.0, 0.4)
    return out * noted(moments, gate, 0.012, 0.030) * (0.80 + 0.20 * np.exp(-moments * 6.0))


def fiddle(note, length, grace, voice):
    """A fiddle: a saw under the bow, whose bite is at the start of the note; two players, a hair apart."""
    gate = length * STEP / RATE * 0.95
    moments = steps(length, 0.12)
    out = np.zeros(len(moments))
    for player, detune in enumerate((0.9975, 1.0028)):
        frequency = shaken(moments, note, 0.20, 5.3 + 0.5 * player, 0.14, grace, -0.5) * detune
        out += tone(frequency, saw, 2900.0 + 1800.0 * np.exp(-moments * 9.0), 9500.0, 0.31 * player)
    out += 0.10 * noise(len(moments), 1500.0, 6000.0, 610 + voice) * np.exp(-moments * 18.0)
    return out * noted(moments, gate, 0.030, 0.045) * (0.72 + 0.28 * np.exp(-moments * 4.0))


def pipe(note, length, grace):
    """A wooden pipe: nearly a sine, its breath, a slow vibrato of the diaphragm."""
    gate = length * STEP / RATE * 0.94
    moments = steps(length, 0.16)
    frequency = shaken(moments, note, 0.13, 4.8, 0.25, grace, -0.6)
    beat = 1.0 + 0.10 * np.clip((moments - 0.25) / 0.3, 0.0, 1.0) * np.sin(math.tau * 4.8 * moments + 0.6)
    gains = {1: 1.0, 2: 0.26, 3: 0.20, 4: 0.05, 5: 0.04}
    out = tone(frequency, lambda number: gains.get(number, 0.0), top=5200.0) * beat
    out += 0.05 * noise(len(moments), 900.0, 5200.0, 620, 1.2) * (1.0 + 3.0 * np.exp(-moments * 30.0))
    return out * noted(moments, gate, 0.035, 0.060)


def brass(note, length, bright):
    """The low horns: three of them, whose tone opens with the attack."""
    gate = length * STEP / RATE * 0.88
    moments = steps(length, 0.16)
    cutoff = 330.0 + bright * (1.0 - np.exp(-moments / 0.030)) * (0.55 + 0.45 * np.exp(-moments * 3.0))
    out = np.zeros(len(moments))
    for player, detune in enumerate((0.9962, 1.0, 1.0041)):
        frequency = shaken(moments, note, 0.06, 4.6 + 0.3 * player, 0.35, False, -0.9) * detune
        out += tone(frequency, saw, cutoff, 7000.0, 0.29 * player)
    return out * noted(moments, gate, 0.022, 0.055)


def lute(note, seconds, seed):
    """A plucked string of gut: harmonics that die faster and faster, plucked at a fifth of its length."""
    rng = np.random.default_rng(seed)
    moments = times(seconds)
    base = hertz(note)
    partials = []
    for number in range(1, int(8000.0 / base) + 1):
        frequency = base * number * math.sqrt(1.0 + 0.00012 * number ** 2)
        partials.append((frequency, abs(math.sin(math.pi * number * 0.21)) / number ** 1.05,
                         2.2 + base / 160.0 + 0.55 * number ** 1.25, rng.uniform(0.0, 0.5)))
    out = ring(moments, partials) * hold(len(moments), 0.0015, 0.04)
    return out + 0.07 * noise(len(moments), 1500.0, 5000.0, seed + 1) * np.exp(-moments * 160.0)


def low_string(note, length):
    """The low strings of the gallop: a short bow stroke that bites, a round bottom."""
    moments = steps(length, 0.06)
    frequency = steady(hertz(note), len(moments))
    cutoff = 480.0 + 1900.0 * np.exp(-moments * 16.0)
    out = tone(frequency, saw, cutoff, 5000.0) + 0.6 * tone(frequency * 1.004, saw, cutoff, 5000.0, 0.4)
    out += 0.5 * np.sin(math.tau * frequency * moments)
    return out * noted(moments, length * STEP / RATE * 0.78, 0.008, 0.030)


def choir(notes, length, seed):
    """Low voices on an open vowel (the vowel is in the resonances of the track): its left and right sides."""
    moments = steps(length, 0.45)
    count = len(moments)
    sides = []
    for side in range(2):
        out = np.zeros(count)
        for number, note in enumerate(notes):
            for singer in range(2):
                wander = 0.09 * noise(count, 0.8, 5.5, seed + 100 * side + 10 * number + singer)
                out += tone(hertz(note + wander), saw, 2200.0, 5000.0, 0.17 * number + 0.41 * singer + 0.23 * side)
        sides.append(out * noted(moments, length * STEP / RATE, 0.14, 0.17))
    return sides


def drum_kit():
    """The drums, a few strokes of each one, never quite the same."""
    kit = {}
    for name, base, damping, seconds, slap in (("war", 62.0, 6.5, 0.85, 0.50), ("low", 92.0, 9.0, 0.55, 0.50),
                                               ("mid", 128.0, 11.0, 0.45, 0.50), ("frame", 104.0, 13.0, 0.40, 0.20)):
        kit[name] = [skin(times(seconds), base * (1.0 + 0.012 * turn), damping, 630 + 10 * turn + int(base), slap)
                     for turn in range(3)]
    kit["field"], kit["jingle"] = [], []
    for turn in range(4):
        moments = times(0.20)
        shell = skin(moments, 205.0 * (1.0 + 0.01 * turn), 26.0, 640 + turn, 0.2, 1.5)
        snares = unit(noise(len(moments), 1300.0, 7500.0, 650 + turn, 1.3) * np.exp(-moments * 24.0)
                      * np.minimum(1.0, moments / 0.0015))
        kit["field"].append(unit(0.75 * shell + 0.8 * snares) * hold(len(moments), 0.0005, 0.03))
        moments = times(0.13)
        small = sheet(moments, 4300.0, 9800.0, 16, 13.0, 660 + turn)
        kit["jingle"].append(small * np.minimum(1.0, moments / 0.004) * hold(len(moments), 0.001, 0.03))
    return kit


# The strokes of a bar: (quaver, drum, strength). GALLOP is the engine of the tune: long, short, long, short.
GALLOP = (((0, "war", 1.0), (2, "low", 0.45), (3, "low", 0.75), (5, "war", 0.55), (6, "war", 0.9), (8, "low", 0.5),
           (9, "low", 0.8), (11, "mid", 0.55)),
          ((0, "war", 1.0), (2, "low", 0.45), (3, "low", 0.75), (5, "mid", 0.5), (6, "war", 0.9), (8, "low", 0.5),
           (9, "mid", 0.75), (10, "mid", 0.55), (11, "low", 0.7)))
MARCH = ((0, "field", 0.62), (2, "field", 0.30), (3, "field", 0.90), (5, "field", 0.32), (6, "field", 0.55),
         (8, "field", 0.32), (9, "field", 0.95), (11, "field", 0.40))
MARCH_ROLL = MARCH[:-1] + ((10, "field", 0.36), (10.5, "field", 0.42), (11, "field", 0.52), (11.5, "field", 0.62))
HEAVY = ((0, "war", 1.0), (0, "low", 0.7), (5, "low", 0.5), (6, "war", 0.95), (6, "low", 0.6), (9, "war", 0.6),
         (11, "mid", 0.6))
STAMP = ((0, "war", 1.0), (0, "low", 0.8), (2, "low", 0.7), (3, "war", 1.0), (3, "low", 0.8), (6, "war", 0.95),
         (6, "low", 0.8), (8, "low", 0.7), (9, "war", 1.0), (9, "low", 0.8))
SOFT = (((0, "frame", 0.8), (6, "frame", 0.55)), ((0, "frame", 0.8), (5, "frame", 0.35), (6, "frame", 0.6),
        (9, "frame", 0.4), (11, "frame", 0.35)))
FILL = ((6, "mid", 0.7), (6.5, "mid", 0.5), (7, "mid", 0.65), (8, "low", 0.8), (9, "low", 0.9), (9.5, "low", 0.6),
        (10, "low", 0.8), (11, "war", 0.9))
FILL_SHORT = ((9, "mid", 0.8), (10, "mid", 0.6), (10.5, "low", 0.7), (11, "low", 0.9))
PANS = {"war": 0.0, "low": -0.30, "mid": 0.35, "field": 0.12, "frame": -0.15, "jingle": 0.45}


def play_drums(mixer, strokes):
    """The drums of each section, with a fill at the end of each one. The big strokes are collected for the ducking."""
    kit = drum_kit()
    counts = {}

    def play(bar, pattern, gain=1.0, until=12.0):
        for beat, drum, strength in pattern:
            if beat >= until:
                continue
            turn = counts.get(drum, 0)
            counts[drum] = turn + 1
            track = drum if drum in ("field", "jingle") else "drums"
            mixer.add(track, bar * 12 + beat, kit[drum][turn % len(kit[drum])], gain * strength, PANS[drum],
                      0.0 if drum == "war" else 0.004)
            if drum == "war":
                strokes.append((bar * 12 + beat, gain * strength))

    jingles = tuple((beat, "jingle", 0.9 if beat in (3, 9) else 0.35) for beat in (2, 3, 5, 8, 9, 11))
    for name, first, count in SECTIONS:
        for index in range(count):
            bar = first + index
            last = index == count - 1
            if name == "calm":
                play(bar, SOFT[0 if index < 4 else 1], 0.60 + 0.03 * index)
                if index >= 6:
                    roll = tuple((beat / 2.0, "field", 0.10 + 0.006 * beat + 0.16 * (index - 6)) for beat in range(24))
                    play(bar, roll)
                continue
            if name == "rise":
                play(bar, STAMP, 0.72 + 0.09 * index)
                play(bar, tuple((beat / 2.0, "field", 0.14 + 0.09 * index + 0.012 * beat * (index == 3))
                                for beat in range(24 if index >= 2 else 0)), until=11.0 if last else 12.0)
                continue
            ending = FILL if last and name in ("theme-two", "tag") else FILL_SHORT if last or index == 3 else ()
            until = ending[0][0] if ending else 12.0
            play(bar, HEAVY if name == "ride" else GALLOP[index % 2], 0.85 if name == "call" else 1.0, until)
            play(bar, ending)
            if name != "call" or index >= 2:
                play(bar, MARCH_ROLL if index % 2 else MARCH, 0.75 if name in ("call", "theme") else 1.0, until + 3.0)
            if name in ("theme-two", "ride", "theme-high", "tag"):
                play(bar, jingles, 1.0, until)


def play_low(mixer, halves):
    """The low strings gallop under the tune, a fifth or an octave on the short notes; they hold in the calm part."""
    cache = {}

    def add(step, note, length, gain):
        if (note, length) not in cache:
            cache[note, length] = low_string(note, length)
        mixer.add("low", step, cache[note, length], gain, 0.0, 0.002)

    for name, first, count in SECTIONS:
        for bar in range(first, first + count):
            for half in range(2):
                root = pitch(halves[bar * 2 + half][0])
                step = bar * 12 + half * 6
                if name == "calm":
                    if half == 0 or halves[bar * 2] != halves[bar * 2 + 1]:
                        add(step, root, 12, 0.36)
                    continue
                if name == "call" and bar - first < 2:
                    add(step, root, 6, 0.7)
                    continue
                top = root + (7 if bar % 2 == 0 else 12)
                for beat, length, note, gain in ((0, 2, root, 1.0), (2, 1, root, 0.7), (3, 2, root, 0.85),
                                                 (5, 1, top if half else root, 0.75)):
                    add(step + beat, note, length, gain)


def play_drone(mixer):
    """A hurdy-gurdy: E and B without end, and its buzzing bridge that the wheel makes rattle on the gallop. It keeps
    silent in the ride, whose chords go away from E, and is far in the calm part."""
    moments = steps(BARS * 12)
    strength = np.zeros(TOTAL)
    for name, first, count in SECTIONS:
        level = {"ride": 0.0, "calm": 0.42, "call": 1.0, "rise": 0.9}.get(name, 0.75)
        strength[first * BAR:(first + count) * BAR] = level
    strength[39 * BAR:40 * BAR] = 0.0
    soften = np.exp(-0.5 * ((np.arange(TOTAL) - TOTAL // 2) / (0.05 * RATE)) ** 2)
    strength = np.fft.irfft(np.fft.rfft(strength) * np.fft.rfft(np.roll(soften / soften.sum(), -(TOTAL // 2))), TOTAL)
    wheel = np.zeros(TOTAL)
    for bar in range(BARS):
        for beat, accent in ((0, 1.0), (2, 0.55), (3, 0.8), (5, 0.55), (6, 0.95), (8, 0.55), (9, 0.8), (11, 0.6)):
            index = (int((bar * 12 + beat) * STEP) + np.arange(STEP)) % TOTAL
            wheel[index] += accent * np.exp(-np.arange(STEP) / (0.055 * RATE)) * np.minimum(1.0, np.arange(STEP) / 90.0)
    for note, gain, pan in (("E2", 0.8, 0.0), ("E3", 1.0, -0.35), ("B3", 0.6, 0.35)):
        turns = round(hertz(pitch(note)) * TOTAL / RATE)  # a whole number of periods in the loop
        for apart in (-23, 23):
            string = tone(steady((turns + apart) * RATE / TOTAL, TOTAL), saw, 2000.0, 7000.0)
            mixer.add("drone", 0, string * strength * (0.55 + 0.45 * wheel), 0.5 * gain, pan)
    turns = round(hertz(pitch("E3")) * TOTAL / RATE)
    buzz = tone(steady(turns * RATE / TOTAL, len(moments)), lambda number: 1.0 if number > 5 else 0.0, 5200.0, 9000.0)
    mixer.add("buzz", 0, buzz * strength * wheel ** 1.5, 1.0, -0.2)


def play_plucks(mixer, halves):
    """The lute: strummed on the gallop in the themes, picked in the calm part and under the ride."""
    cache = {}

    def add(step, note, gain, pan):
        if note not in cache:
            cache[note] = lute(note, 0.9, 700 + 2 * note)
        mixer.add("lute", step, cache[note], gain, pan, 0.003)

    picked = (0, 2, 1, 3, 2, 4, 5, 3, 4, 2, 3, 1)
    for name, first, count in SECTIONS:
        if name in ("call", "rise"):
            continue
        for bar in range(first, first + count):
            for beat in range(12):
                notes = [pitch(note) for note in halves[bar * 2 + beat // 6][1].split()]
                if name in ("calm", "ride"):
                    ladder = notes + [notes[1] + 12, notes[2] + 12]
                    gain = 0.75 if name == "calm" else 1.0
                    add(bar * 12 + beat, ladder[picked[beat]], gain * (1.0 if beat % 3 == 0 else 0.7),
                        0.45 * math.sin(math.tau * beat / 12.0))
                elif beat in (0, 2, 3, 5, 6, 8, 9, 11):
                    for index, note in enumerate(notes if beat % 3 == 0 else notes[:0:-1]):
                        add(bar * 12 + beat + index * 0.07, note + (12 if name == "theme-high" else 0),
                            0.62 if beat % 3 == 0 else 0.36, 0.40)


def under(halves, step, note, gap=3):
    """The note of the chord just below a note of the melody, at least this many semitones under it."""
    chord = halves[step // 6][1].split()
    voices = [pitch(name) + octave for name in chord for octave in (0, 12, 24)]
    return max(voice for voice in voices if voice <= note - gap)


def play_tunes(mixer, halves):
    """The melodies: a shawm first, the fiddle joins it, then the ride of the fiddle and the horns, the pipe alone, and
    all of them together."""
    for step, length, note, grace in melody(4, THEME_LINE):
        mixer.add("shawm", step, shawm(note, length, grace), 1.0, -0.10, 0.003)
    for index, (step, length, note, grace) in enumerate(melody(12, THEME_HIGH_LINE)):
        mixer.add("shawm", step, shawm(note, length, grace), 0.85, -0.15, 0.003)
        mixer.add("fiddle", step, fiddle(under(halves, step, note), length, grace, index), 0.75, 0.35, 0.006)
    for index, (step, length, note, grace) in enumerate(melody(20, RIDE_LINE)):
        mixer.add("fiddle", step, fiddle(note, length, grace, index), 1.0, 0.12, 0.004)
        mixer.add("horns", step, brass(under(halves, step, note - 12), length, 1700.0), 0.62, -0.30, 0.004)
    for step, length, note, grace in melody(28, CALM_LINE):
        mixer.add("pipe", step, pipe(note, length, grace), 1.0, -0.05, 0.004)
    for step, length, note, grace in melody(32, CALM_UNDER):
        mixer.add("fiddle", step, fiddle(note, length, grace, step), 0.42, 0.40, 0.004)
    for index, (step, length, note, grace) in enumerate(melody(40, THEME_HIGH_LINE)):
        mixer.add("shawm", step, shawm(note, length, grace), 0.95, -0.18, 0.003)
        mixer.add("fiddle", step, fiddle(note, length, grace, index), 0.60, 0.22, 0.006)
        mixer.add("horns", step, brass(under(halves, step, note - 12, 0), length, 1900.0), 0.72, -0.05, 0.004)
    for step, length, note, grace in melody(48, TAG_LINE):
        mixer.add("shawm", step, shawm(note, length, grace), 0.95, -0.12, 0.003)
        mixer.add("fiddle", step, fiddle(note - 12, length, grace, step), 0.70, 0.25, 0.005)


def play_horns(mixer, halves):
    """The calls of the horns, in parallel fifths as an old organum (in octaves on the chord of B, whose leading note
    has no room for them), and the bare fifths they hold under the second theme."""
    for first, bars, bright in ((0, CALL_HORNS, 1400.0), (36, RISE_HORNS, 1900.0), (48, TAG_HORNS, 2100.0)):
        for step, length, note, _ in melody(first, bars):
            mixer.add("horns", step, brass(note, length, bright), 1.0, -0.22, 0.003)
            other = -12 if halves[step // 6] is CHORDS["B"] else 7
            mixer.add("horns", step, brass(note + other, length, bright * 0.9), 0.55, 0.22, 0.005)
    for name, first, count in SECTIONS:
        if name not in ("theme-two", "theme-high"):
            continue
        for half in range(first * 2, (first + count) * 2):
            root = pitch(halves[half][0]) + 12
            if half % 2 and halves[half] == halves[half - 1]:
                continue
            length = 12 if half % 2 == 0 and halves[half] == halves[half + 1] else 6
            for note, pan in ((root, -0.35), (root + 7, 0.35)):
                mixer.add("fifths", half * 6, brass(note, length, 800.0), 0.8, pan)


def play_choir(mixer, halves):
    """The choir: far in the calm part, full in the ride, the rise and the last theme."""
    cache = {}
    for name, first, count in SECTIONS:
        gain = {"ride": 0.85, "calm": 0.42, "rise": 0.8, "theme-high": 0.9}.get(name)
        if gain is None:
            continue
        for bar in range(first, first + count):
            whole = halves[bar * 2] == halves[bar * 2 + 1]
            for half in range(1 if whole else 2):
                key = (halves[bar * 2 + half][1], 12 if whole else 6)
                if key not in cache:
                    cache[key] = choir([pitch(note) for note in key[0].split()], key[1], 800 + 37 * len(cache))
                mixer.add("choir", bar * 12 + half * 6, cache[key][0], gain, -0.75)
                mixer.add("choir", bar * 12 + half * 6, cache[key][1], gain, 0.75)


def body(track, low, high, floor, peaks):
    """The resonances of an instrument: a low and a high cut, a floor, and bumps (center, width in octaves, gain)."""
    bins = np.fft.rfftfreq(TOTAL, 1.0 / RATE)
    bins[0] = 1e-9
    octave = np.log2(bins)
    gain = floor + sum(rise * np.exp(-((octave - math.log2(center)) / width) ** 2) for center, width, rise in peaks)
    gain = gain / np.sqrt(1.0 + (low / bins) ** 4) / np.sqrt(1.0 + (bins / high) ** 4)
    return np.fft.irfft(np.fft.rfft(track) * gain, TOTAL)


BODIES = {
    "shawm": (300.0, 5200.0, 0.45, ((720.0, 0.45, 0.9), (1200.0, 0.4, 0.55), (2600.0, 0.35, 0.6))),
    "fiddle": (200.0, 5600.0, 0.40, ((480.0, 0.4, 0.6), (1050.0, 0.4, 0.5), (2500.0, 0.5, 0.55))),
    "horns": (80.0, 3000.0, 0.55, ((420.0, 0.7, 0.8), (900.0, 0.5, 0.35))),
    "fifths": (80.0, 1600.0, 0.6, ((380.0, 0.7, 0.6),)),
    "choir": (140.0, 3600.0, 0.10, ((520.0, 0.35, 1.0), (900.0, 0.25, 0.7), (2600.0, 0.25, 0.22))),
    "lute": (120.0, 6500.0, 0.6, ((240.0, 0.5, 0.5), (520.0, 0.5, 0.4), (2800.0, 0.6, 0.4))),
    "low": (45.0, 3200.0, 0.8, ((230.0, 0.6, 0.4), (700.0, 0.5, 0.4))),
    "drone": (70.0, 3600.0, 0.5, ((420.0, 0.5, 0.5), (1300.0, 0.5, 0.35))),
    "buzz": (1200.0, 6000.0, 0.3, ((2600.0, 0.5, 1.0),)),
}

# The level of the loudest bar of each track, in decibels (RMS), and how much of it goes to the hall.
LEVELS = {
    "drums": (-16.0, 0.10), "field": (-21.0, 0.16), "jingle": (-33.0, 0.20), "low": (-20.5, 0.04),
    "drone": (-28.0, 0.10), "buzz": (-35.0, 0.12), "lute": (-25.0, 0.20), "shawm": (-19.5, 0.18),
    "fiddle": (-20.5, 0.22), "pipe": (-24.0, 0.28), "horns": (-20.0, 0.24), "fifths": (-27.0, 0.22),
    "choir": (-25.0, 0.30),
}


def loudest_bar(track):
    """The RMS of the loudest bar of a stereo track."""
    return math.sqrt(np.max(np.mean(track.reshape(2, BARS, BAR) ** 2, axis=(0, 2))))


def reverb(track, seconds):
    """A hall of stone: the track convolved, on the circle, with a noise whose highs die first, one for each side."""
    out = np.zeros_like(track)
    moments = times(seconds)
    for side in range(2):
        answer = np.zeros(TOTAL)
        for index, (low, high, speed) in enumerate(((180.0, 700.0, 6.0), (700.0, 2400.0, 7.5), (2400.0, 6000.0, 12.0))):
            answer[400:400 + len(moments)] += noise(len(moments), low, high, 900 + 10 * side + index, 1.5) * np.exp(
                -moments * speed / seconds) * np.minimum(1.0, (moments[-1] - moments) / 0.1)
        answer /= np.sqrt(np.sum(answer ** 2))
        out[side] = np.fft.irfft(np.fft.rfft(track[side]) * np.fft.rfft(answer), TOTAL)
    return out


def ducking(strokes, depth):
    """The gain of the held tracks: it dips at each stroke of the war drum and comes back within a beat."""
    moments = steps(3)
    dip = depth * np.exp(-((moments / 0.12) ** 2)) * np.minimum(1.0, moments / 0.004)
    gain = np.zeros(TOTAL)
    for step, strength in strokes:
        index = (int(round(step * STEP)) + np.arange(len(dip))) % TOTAL
        gain[index] = np.maximum(gain[index], dip * min(1.0, strength))
    return 1.0 - gain


def tracks():
    """Every track at its level, the hall included."""
    mixer = Mixer()
    strokes = []
    halves = bar_chords()
    play_drums(mixer, strokes)
    play_low(mixer, halves)
    play_drone(mixer)
    play_plucks(mixer, halves)
    play_tunes(mixer, halves)
    play_horns(mixer, halves)
    play_choir(mixer, halves)
    duck = ducking(strokes, 0.45)
    out = {}
    sent = np.zeros((2, TOTAL))
    for name, track in mixer.tracks.items():
        if name in BODIES:
            track = body(track, *BODIES[name])
        if name in ("low", "drone", "buzz", "fifths", "choir"):
            track = track * duck
        level, share = LEVELS[name]
        out[name] = track * (10.0 ** (level / 20.0) / loudest_bar(track))
        sent += share * out[name]
    out["hall"] = reverb(sent, 1.7)
    return out


def master(mixed):
    """The last stage: nothing under 34 Hz, a soft limiter, the peak well under the maximum, and the start of the loop
    moved back to the calmest place just before the first stroke."""
    bins = np.fft.rfftfreq(TOTAL, 1.0 / RATE)
    bins[0] = 1e-9
    mixed = np.fft.irfft(np.fft.rfft(mixed) / np.sqrt(1.0 + (34.0 / bins) ** 6), TOTAL)
    mixed = np.tanh(mixed * 1.05)
    before = 400
    mixed = np.roll(mixed, before, axis=1)
    mixed = np.roll(mixed, -quiet_seam(mixed[:, :before]), axis=1)
    return mixed / np.max(np.abs(mixed)) * 0.72


# --- Checks -----------------------------------------------------------------------------------------------------------

def read_wav(path):
    """The samples of a WAV file, of shape (channels, samples), and its rate."""
    with wave.open(path, "rb") as file:
        if file.getsampwidth() != 2:
            raise ValueError("Not 16-bit: " + path)
        data = np.frombuffer(file.readframes(file.getnframes()), "<i2")
        return data.reshape(-1, file.getnchannels()).T / 32767.0, file.getframerate()


def read_ogg(path):
    """The samples of a stereo Ogg Vorbis file, decoded by ffmpeg."""
    raw = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", path, "-f", "f32le", "-"], check=True,
                         stdout=subprocess.PIPE).stdout
    return np.frombuffer(raw, "<f4").reshape(-1, 2).T.astype(float)


def decibels(value):
    """An amplitude in decibels."""
    return 20.0 * math.log10(max(value, 1e-9))


def spectrum_center(samples):
    """The center of the spectrum of a sound, in Hz, each frequency weighed by its power and by hearing()."""
    bins, heard = hearing(len(samples))
    power = (np.abs(np.fft.rfft(samples)) * heard) ** 2
    return float(np.sum(power * bins) / np.sum(power))


def fall_time(samples):
    """The time from the loudest 10 ms of a sound to the last ones less than 20 dB under them, in milliseconds."""
    size = int(0.01 * RATE)
    blocks = samples[:len(samples) // size * size].reshape(-1, size)
    level = np.sqrt(np.mean(blocks ** 2, axis=1))
    top = int(np.argmax(level))
    return 10 * (int(np.flatnonzero(level >= 0.1 * level[top])[-1]) - top)


def seam(channels):
    """How a loop joins itself: the step from its last sample to its first one and the change of slope there, against
    the step that one sample in a thousand makes in the rest of the loop, and the change of level over 50 ms."""
    whole = np.concatenate((channels[:, -2:], channels[:, :2]), axis=1)
    usual = np.quantile(np.abs(np.diff(channels, axis=1)), 0.999)
    bend = np.quantile(np.abs(np.diff(channels, n=2, axis=1)), 0.999)
    size = int(0.05 * RATE)
    level = decibels(np.sqrt(np.mean(channels[:, :size] ** 2))) - decibels(np.sqrt(np.mean(channels[:, -size:] ** 2)))
    return (float(np.max(np.abs(whole[:, 2] - whole[:, 1])) / usual),
            float(np.max(np.abs(np.diff(whole, n=2, axis=1))) / bend), level)


def swell(channels):
    """How a loop moves: the levels of its half seconds, from the quiet tenth to the loud tenth, in decibels, then the
    likeness of these levels with themselves later in the loop (1 for gusts that come back all alike), and the loudest
    20 ms above the usual ones, in decibels: an event that would be heard at each turn."""
    def levels(seconds):
        size = int(seconds * RATE)
        whole = channels[:, :channels.shape[1] // size * size].reshape(2, -1, size)
        return 10.0 * np.log10(np.mean(whole ** 2, axis=(0, 2)) + 1e-12)

    slow = levels(0.5)
    power = np.abs(np.fft.rfft(slow - np.mean(slow))) ** 2
    alike = np.fft.irfft(power, len(slow))
    alike /= alike[0]
    quick = levels(0.02)
    return (float(np.quantile(slow, 0.9) - np.quantile(slow, 0.1)), float(np.max(alike[4:-3])),
            float(np.max(quick) - np.median(quick)))


# The loops: their frames, their shortest and longest duration in seconds, and for the others how much they may move
# (see swell()): the least and the most range of their levels, and the most their loudest instant may stand out.
LOOPS = {
    "music": (TOTAL, (80.0, 110.0), None),
    "wind": (WIND_SECONDS * RATE, (15.0, 25.0), (3.0, 16.0, 14.0)),
    "gale": (GALE_SECONDS * RATE, (15.0, 25.0), (7.0, 20.0, 18.0)),
    "rain": (RAIN_SECONDS * RATE, (15.0, 25.0), (0.0, 1.0, 3.0)),
    "battle": (BATTLE_SECONDS * RATE, (30.0, 45.0), (1.0, 6.0, 5.0)),
}


def check(pushed):
    """Reads every file back, prints the table and returns the problems."""
    problems = []

    def expect(condition, name, text):
        if not condition:
            problems.append(f"{name}: {text}")

    print(f"{'file':<18}{'sec':>6}{'KB':>6}{'peak':>7}{'RMS':>7}{'loud':>7}{'push':>6}{'DC':>9}{'ends':>7}{'center':>8}"
          f"{'>250':>6}{'-20dB':>7}")
    loud = {}
    for name, (_, target, _, seconds, center) in EFFECTS.items():
        path = os.path.join(SOUNDS, name + ".wav")
        if not os.path.isfile(path):
            problems.append(name + ": missing")
            continue
        channels, rate = read_wav(path)
        samples = channels[0]
        length = len(samples) / rate
        peak = np.max(np.abs(samples))
        loud[name] = loudness(samples)
        offset = np.mean(samples)
        ends = max(abs(samples[0]), abs(samples[-1]))
        middle = spectrum_center(samples)
        power = np.abs(np.fft.rfft(samples)) ** 2
        high = np.sum(power[np.fft.rfftfreq(len(samples), 1.0 / rate) > 250.0]) / np.sum(power)
        push = decibels(pushed[name] / CEILING)
        print(f"{name + '.wav':<18}{length:>6.2f}{os.path.getsize(path) / 1024:>6.0f}{decibels(peak):>7.1f}"
              f"{decibels(np.sqrt(np.mean(samples ** 2))):>7.1f}{loud[name]:>7.1f}{max(0.0, push):>6.1f}{offset:>9.5f}"
              f"{ends:>7.4f}{middle:>8.0f}{100 * high:>5.0f}%{fall_time(samples):>7}")
        expect(rate == RATE and len(channels) == 1, name, "not mono at the rate of the game")
        expect(peak <= CEILING + 1e-3, name, f"peak {peak:.3f} above the ceiling")
        expect(push <= 6.0, name, f"pushed {push:.1f} dB into the limiter")
        expect(abs(loud[name] - target) <= 0.5, name, f"loudness {loud[name]:.1f} dB, not {target}")
        expect(abs(offset) <= 0.001, name, f"offset {offset:.5f}")
        expect(ends <= 0.002, name, f"clicks at an end ({ends:.4f})")
        expect(seconds[0] <= length <= seconds[1], name, f"{length:.2f} s, not in {seconds}")
        expect(center[0] <= middle <= center[1], name, f"center of the spectrum {middle:.0f} Hz, not in {center}")
        expect(high >= 0.10, name, "lost on a small loudspeaker: less than 10 % of its energy above 250 Hz")
    blows = [loud.get(name, 0.0) for name in ("scythe", "splitter", "lunge", "crusher")]
    expect(max(blows) - min(blows) <= 1.0, "specials", "special attacks of different loudness")
    claps = [loud.get(f"thunder-{distance}", 0.0) for distance in (1, 2, 3)]
    expect(claps == sorted(claps, reverse=True), "thunder", "a far clap louder than a near one")
    for family in FAMILIES:
        members = [value for name, value in loud.items() if name[:-2] == family]
        expect(len(members) > 1 and max(members) - min(members) <= 1.0, family, "variants of different loudness")

    print(f"\n{'loop':<18}{'sec':>6}{'KB':>6}{'peak':>7}{'RMS':>7}{'DC':>9}{'step':>7}{'bend':>7}{'level':>7}"
          f"{'loud':>7}{'center':>8}{'>250':>6}{'range':>7}{'alike':>7}{'event':>7}")
    for name, (frames, limits, moves) in LOOPS.items():
        path = os.path.join(SOUNDS, name + ".ogg")
        if not os.path.isfile(path):
            problems.append(name + ": missing")
            continue
        channels = read_ogg(path)
        length = channels.shape[1] / RATE
        peak = np.max(np.abs(channels))
        offset = np.max(np.abs(np.mean(channels, axis=1)))
        jump_size, bend, level = seam(channels)
        print(f"{name + '.ogg':<18}{length:>6.2f}{os.path.getsize(path) / 1024:>6.0f}{decibels(peak):>7.1f}"
              f"{decibels(np.sqrt(np.mean(channels ** 2))):>7.1f}{offset:>9.5f}{jump_size:>7.2f}{bend:>7.2f}"
              f"{level:>7.1f}", end="")
        power = np.sum(np.abs(np.fft.rfft(channels)) ** 2, axis=0)
        high = np.sum(power[np.fft.rfftfreq(channels.shape[1], 1.0 / RATE) > 250.0]) / np.sum(power)
        reach, alike, event = swell(channels)
        print(f"{loudness(np.mean(channels, axis=0)):>7.1f}{spectrum_center(channels[0]):>8.0f}{100 * high:>5.0f}%"
              f"{reach:>7.1f}{alike:>7.2f}{event:>7.1f}")
        expect(channels.shape[1] == frames, name, f"{channels.shape[1]} frames decoded, not {frames}")
        expect(limits[0] <= length <= limits[1], name, f"{length:.1f} s, not in {limits}")
        expect(peak <= 0.98, name, f"peak {peak:.3f}")
        expect(offset <= 0.001, name, f"offset {offset:.5f}")
        expect(jump_size <= 1.0 and bend <= 1.0, name, "the seam of the loop is heard")
        expect(high >= 0.10, name, "lost on a small loudspeaker: less than 10 % of its energy above 250 Hz")
        if moves:
            expect(moves[0] <= reach <= moves[1], name, f"levels that move by {reach:.1f} dB, not in {moves[:2]}")
            expect(event <= moves[2], name, f"an instant {event:.1f} dB above the others, heard at each turn")
            expect(alike <= 0.6, name, f"movements that come back too alike ({alike:.2f})")
        if name == "music":
            print(f"\n{'section':<18}{'bars':>8}{'from':>7}{'RMS':>7}")
            bars = np.sqrt(np.mean(channels.reshape(2, BARS, BAR) ** 2, axis=(0, 2)))
            levels = {}
            for section, first, count in SECTIONS:
                levels[section] = decibels(np.sqrt(np.mean(bars[first:first + count] ** 2)))
                span = f"{first + 1}-{first + count}"
                print(f"{section:<18}{span:>8}{first * BAR / RATE:>7.1f}{levels[section]:>7.1f}")
            expect(levels["calm"] <= min(levels[key] for key in levels if key != "calm") - 3.0, name,
                   "the calm part is not calm")
    return problems


# --- Provenance -------------------------------------------------------------------------------------------------------

def provenance():
    entry = {
        "format": "lionengine.provenance",
        "version": 1,
        "source": "generated",
        "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with numpy 2.5.3, and ffmpeg 6.1.1 with libvorbis for the *.ogg files: "
                "lionengine-showcase/src/assets/fell_audio.py, deterministic (fixed seeds)",
        "model": "none: composed and synthesized by the script, no generative audio model, no third-party material; "
                 "the script itself was written with an AI coding agent",
        "date": "2026-12-24",
        "comment": "Sound effects, weather, distant battle and music of the Crimson Fell showcase game. The tune, in E "
                   "minor with a dorian turn, is written as tables of chords and notes in the script; run the script "
                   "again to regenerate everything.",
    }
    with open(os.path.join(SOUNDS, "provenance.json"), "w", encoding="utf-8", newline="\n") as out:
        out.write(json.dumps(entry, indent=2) + "\n")


def main():
    os.makedirs(SOUNDS, exist_ok=True)
    pushed = effects()
    write_ogg("wind", wind(), 1, 971)
    write_ogg("gale", gale(), 1, 972)
    write_ogg("rain", rain(), 1, 973)
    write_ogg("battle", battle(), 1, 974)
    write_ogg("music", master(sum(tracks().values())), 3, 970)
    provenance()
    problems = check(pushed)
    for problem in problems:
        print("FAILED " + problem)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
