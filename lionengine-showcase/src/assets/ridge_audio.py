#!/usr/bin/env python3
"""Synthesizes the sound effects and the music of the Windfall Ridge showcase game, deterministically.

Usage (from the repository root, Python 3 with numpy, and ffmpeg with libvorbis for the music):
    python3 -I lionengine-showcase/src/assets/ridge_audio.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/ridge/sounds/: *.wav, music.ogg and
provenance.json. The script generate-ridge-assets.py, which draws the images of the game, imports this module and calls
main() too. Everything is composed and synthesized here, without third-party material and without generative audio
model, so the sounds share the license of the repository.

Tones are sums of harmonics, so nothing aliases and a filter is only a gain for each harmonic; noises are random
spectra shaped in the frequency domain. The effects are of wood, earth and air: thumps, knocks, pops, and small bells.
The loops (bore, charge, roll, wind, music) are computed on a circle: every tail, echo and filter that passes the end
goes on at the start, so the last sample joins the first one by construction.

The music is an original set of two country jigs, 6/8 at 112 dotted quarters a minute, 64 bars, 69 seconds. The form is
A A B B in G major, then A A B B in D major, eight bars a part, the last bar leading back to G. A fiddle leads, a wooden
whistle takes the first part of the second jig, a plucked bass and a guitar keep the dance, a reed holds the chords of
the B parts and a frame drum marks the beat. The chords and the melodies are the tables of the section "Music" below,
one string for each bar.
"""
import json
import math
import os
import subprocess
import wave

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
SOUNDS = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "ridge", "sounds")

RATE = 22050
PEAK = 0.86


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


def soft(number):
    """The harmonics of a mellow tone, close to a triangle."""
    return (1.0 if number % 2 else 0.35) / number ** 2


def tone(frequency, shape, top=9000.0, start=0.0):
    """A sum of harmonics, the gain of each given by its number; the frequency has one value for each sample."""
    phase = start + (np.cumsum(frequency) - frequency[0]) / RATE
    turn = np.exp(2j * np.pi * phase)
    spin = turn.copy()
    out = np.zeros(len(frequency))
    for number in range(1, max(1, int(min(top, 0.47 * RATE) / np.max(frequency))) + 1):
        out += shape(number) * spin.imag
        spin *= turn
    return out


def steady(frequency, count):
    """A constant frequency for tone()."""
    return np.full(count, float(frequency))


def slide(first, last, speed, moments):
    """A sine whose frequency goes from a value toward another one, exponentially."""
    frequency = last + (first - last) * np.exp(-speed * moments)
    return np.sin(math.tau * np.cumsum(frequency) / RATE)


def noise(count, low, high, seed, slope=2.0):
    """Noise between two frequencies, computed on a circle (its end joins its start), of unit RMS."""
    rng = np.random.default_rng(seed)
    spectrum = np.fft.rfft(rng.standard_normal(count))
    bins = np.fft.rfftfreq(count, 1.0 / RATE)
    bins[0] = 1e-9
    gain = 1.0 / np.sqrt(1.0 + (low / bins) ** (2 * slope)) / np.sqrt(1.0 + (bins / high) ** (2 * slope))
    out = np.fft.irfft(spectrum * gain, count)
    return out / np.sqrt(np.mean(out ** 2))


def hold(count, attack, release):
    """An envelope: a rise, a level, a fall, all in seconds."""
    index = np.arange(count) / RATE
    return np.clip(index / attack, 0.0, 1.0) * np.clip((count / RATE - index) / release, 0.0, 1.0)


def place(out, start, samples, gain=1.0):
    """Adds a sound into another at an instant; what passes the end is dropped."""
    offset = int(round(start * RATE))
    count = min(len(samples), len(out) - offset)
    out[offset:offset + count] += samples[:count] * gain


def write_wav(path, channels):
    """Writes 16-bit PCM samples, given as an array of shape (channels, samples)."""
    data = np.round(np.clip(channels, -1.0, 1.0) * 32767.0).astype("<i2")
    with wave.open(path, "wb") as out:
        out.setnchannels(data.shape[0])
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(data.T.tobytes())


def save(name, samples, peak=PEAK, fade_in=0.002, fade_out=0.02):
    """Writes an effect: short fades, no offset, scaled to a peak."""
    window = hold(len(samples), fade_in, fade_out) * np.minimum(1.0, np.arange(len(samples))[::-1] / 40.0)
    samples = samples * window
    samples = samples - window * np.sum(samples) / np.sum(window)
    write_wav(os.path.join(SOUNDS, name), (samples / np.max(np.abs(samples)) * peak)[None, :])


def save_loop(name, samples, peak):
    """Writes a loop as it is, without any fade, from its rising zero crossing of the gentlest slope."""
    samples = samples - np.mean(samples)
    crossings = np.flatnonzero((samples <= 0.0) & (np.roll(samples, -1) > 0.0))
    slopes = np.roll(samples, -1)[crossings] - samples[crossings]
    samples = np.roll(samples, -crossings[np.argmin(slopes)])
    write_wav(os.path.join(SOUNDS, name), (samples / np.max(np.abs(samples)) * peak)[None, :])


# --- Effects ----------------------------------------------------------------------------------------------------------

def knock(frequency, seconds, decay, seed):
    """A piece of wood that is hit: three partials that die at once and the tap of the hit."""
    moments = times(seconds)
    out = np.zeros(len(moments))
    for ratio, gain, speed in ((1.0, 1.0, 1.0), (2.57, 0.55, 1.5), (4.31, 0.28, 2.2)):
        out += gain * np.sin(math.tau * frequency * ratio * moments) * np.exp(-decay * speed * moments)
    return out + 0.30 * noise(len(moments), 500.0, 3500.0, seed) * np.exp(-moments * 170.0)


def bell(note, seconds, decay):
    """A small bell: a few partials, the high ones dying first."""
    moments = times(seconds)
    out = np.zeros(len(moments))
    for ratio, gain, speed in ((1.0, 1.0, 1.0), (2.0, 0.40, 1.5), (2.99, 0.24, 2.3), (4.2, 0.10, 3.6)):
        if hertz(note) * ratio < 10000.0:
            out += gain * np.sin(math.tau * hertz(note) * ratio * moments) * np.exp(-decay * speed * moments)
    return out * hold(len(moments), 0.002, 0.03)


def pop(frequency, seconds=0.09):
    """A bubble that bursts: a short tone that climbs."""
    moments = times(seconds)
    return slide(frequency, frequency * 2.1, 26.0, moments) * np.exp(-moments * 42.0) * np.minimum(1.0, moments / 0.002)


def clods(out, seed, first, last, count, gain):
    """Clods of earth and splinters that fall back: soft taps, fewer and quieter with the time."""
    rng = np.random.default_rng(seed)
    for index in range(count):
        share = ((index + rng.random()) / count) ** 1.25
        moments = times(0.07)
        tap = slide(rng.uniform(260.0, 620.0), 130.0, 40.0, moments) * np.exp(-moments * 60.0)
        tap += 0.5 * noise(len(moments), 300.0, 1800.0, seed + index) * np.exp(-moments * 90.0)
        place(out, first + (last - first) * share, tap, gain * rng.uniform(0.4, 1.0) * (1.0 - 0.75 * share))


def fire():
    """An air cannon: the hollow note of the barrel, the push of the air, the crop that leaves."""
    moments = times(0.45)
    count = len(moments)
    out = 1.0 * slide(310.0, 92.0, 30.0, moments) * np.exp(-moments * 11.0)
    out += 0.42 * np.sin(math.tau * 233.0 * moments) * np.exp(-moments * 18.0)
    out += 0.20 * np.sin(math.tau * 391.0 * moments) * np.exp(-moments * 26.0)
    out += 0.26 * noise(count, 250.0, 1300.0, 11, 2.0) * np.exp(-moments * 15.0) * np.minimum(1.0, moments / 0.006)
    out += 0.10 * noise(count, 1500.0, 5000.0, 12) * np.exp(-((moments - 0.03) / 0.03) ** 2)
    return np.tanh(out * hold(count, 0.004, 0.05) * 1.1)


def boom(seconds, deep, seed, slow):
    """A blast in the earth: a round boom, a breath of air without any hiss, and what falls back."""
    moments = times(seconds)
    count = len(moments)
    rise = np.sin(np.minimum(1.0, moments / 0.012) * math.pi / 2.0) ** 2
    out = 1.0 * slide(deep * 3.2, deep, 17.0 / slow, moments) * np.exp(-moments * 6.2 / slow)
    out += 0.45 * slide(deep * 5.6, deep * 2.1, 22.0 / slow, moments) * np.exp(-moments * 10.0 / slow)
    out += 0.42 * noise(count, 70.0, 520.0, seed, 2.0) * np.exp(-moments * 6.5 / slow)
    out += 0.13 * noise(count, 450.0, 1400.0, seed + 1, 2.0) * np.exp(-moments * 13.0 / slow)
    out = np.tanh(out * rise * 1.25)
    clods(out, seed + 10, 0.16 * slow, seconds - 0.12, int(9 * slow), 0.34)
    return out


def berries():
    """Six berries that pop, one after the other, a little higher each time."""
    out = np.zeros(int(0.42 * RATE))
    for index, frequency in enumerate((420.0, 520.0, 470.0, 610.0, 560.0, 720.0)):
        place(out, 0.055 * index + (0.012 if index % 2 else 0.0), pop(frequency), 1.0 - 0.06 * index)
    return out


def bounce():
    """A chestnut that bounces: a springy wooden tock."""
    moments = times(0.16)
    out = slide(520.0, 250.0, 34.0, moments) * np.exp(-moments * 30.0)
    return out + 0.5 * knock(610.0, 0.16, 40.0, 21)


def bore():
    """0.6 s of a carrot that bores the earth, a loop: a growl whose teeth bite 20 times, over crumbling earth."""
    count = int(0.6 * RATE)
    turn = np.arange(count) / count
    bite = (0.5 + 0.5 * np.cos(math.tau * 20 * turn)) ** 3
    growl = tone(steady(48 / 0.6, count), lambda number: number ** -0.7 / (1.0 + (number * 80.0 / 900.0) ** 3))
    out = 0.55 * growl * (0.45 + 0.55 * bite)
    out += 0.60 * noise(count, 260.0, 1500.0, 23, 1.5) * (0.20 + 0.80 * np.roll(bite, 200))
    return np.tanh(out * 0.8)


def heap():
    """Wet earth that falls in a heap: a dull thud and its suck, then crumbs."""
    moments = times(0.55)
    count = len(moments)
    out = 1.0 * slide(190.0, 66.0, 24.0, moments) * np.exp(-moments * 12.0)
    out += 0.55 * noise(count, 120.0, 760.0, 24, 1.5) * np.exp(-moments * 14.0) * np.minimum(1.0, moments / 0.012)
    suck = slide(180.0, 430.0, 14.0, np.maximum(0.0, moments - 0.07))
    out += 0.22 * suck * np.exp(-((moments - 0.14) / 0.045) ** 2)
    clods(out, 25, 0.14, 0.45, 8, 0.32)
    return out


def splash(seconds, deep, seed):
    """Water: the slap, the sheet of drops that opens then closes, and bubbles."""
    moments = times(seconds)
    count = len(moments)
    out = 0.65 * slide(deep * 2.6, deep, 26.0, moments) * np.exp(-moments * 15.0)
    sheet = np.minimum(1.0, moments / 0.02) * np.exp(-moments * 5.5 / seconds)
    out += 0.42 * noise(count, 500.0, 2600.0, seed, 1.2) * sheet
    out += 0.16 * noise(count, 2200.0, 5500.0, seed + 1, 1.5) * sheet * np.exp(-moments * 4.0)
    rng = np.random.default_rng(seed + 2)
    for index in range(int(12 * seconds)):
        start = 0.10 + (seconds - 0.24) * (index + rng.random()) / int(12 * seconds)
        place(out, start, pop(rng.uniform(420.0, 900.0), 0.08), 0.34 * rng.uniform(0.5, 1.0) * (1.1 - start / seconds))
    return out


def hurt():
    """A cart that is hit: two boards that knock."""
    out = np.zeros(int(0.32 * RATE))
    place(out, 0.0, knock(236.0, 0.30, 24.0, 31))
    place(out, 0.055, knock(331.0, 0.24, 30.0, 32), 0.6)
    return out


def lost():
    """A cart that falls apart: a crack, boards that tumble down, a wheel that spins and lies down."""
    out = np.zeros(int(1.5 * RATE))
    moments = times(0.35)
    crack = 0.8 * slide(210.0, 78.0, 20.0, moments) * np.exp(-moments * 12.0)
    crack += 0.45 * noise(len(moments), 350.0, 2600.0, 33, 1.3) * np.exp(-moments * 26.0)
    place(out, 0.0, crack, 1.3)
    for index, (start, frequency) in enumerate(((0.02, 300.0), (0.13, 246.0), (0.22, 372.0), (0.33, 208.0),
                                                (0.42, 325.0), (0.55, 262.0))):
        place(out, start, knock(frequency, 0.26, 24.0, 34 + index), 0.85 - 0.07 * index)
    beat, gain = 0.70, 0.42
    while beat < 1.36:
        place(out, beat, knock(452.0, 0.1, 50.0, 45), gain)
        gain *= 0.86
        beat += 0.032 + 0.092 * (1.36 - beat)
    return out


def sunk():
    """A cart that sinks: a deep splash, then large bubbles that rise ever slower."""
    out = np.zeros(int(1.7 * RATE))
    place(out, 0.0, splash(0.9, 70.0, 51), 0.8)
    for index, (start, frequency) in enumerate(((0.42, 210.0), (0.56, 260.0), (0.72, 190.0), (0.88, 235.0),
                                                (1.06, 170.0), (1.28, 205.0), (1.50, 150.0))):
        moments = times(0.16)
        bubble = slide(frequency, frequency * 2.0, 13.0, moments) * np.exp(-moments * 20.0)
        place(out, start, bubble * np.minimum(1.0, moments / 0.006), 0.75 - 0.07 * index)
    return out


def crate():
    """A crate that lands on the grass: a thump, its boards, what it holds that shifts."""
    out = np.zeros(int(0.45 * RATE))
    moments = times(0.3)
    place(out, 0.0, slide(170.0, 74.0, 28.0, moments) * np.exp(-moments * 16.0), 1.0)
    place(out, 0.0, knock(275.0, 0.25, 26.0, 53), 0.6)
    place(out, 0.09, knock(365.0, 0.2, 36.0, 54), 0.32)
    place(out, 0.16, knock(318.0, 0.2, 40.0, 55), 0.2)
    return out


def pickup():
    """A chime of two bright notes, a fourth apart."""
    out = np.zeros(int(0.6 * RATE))
    place(out, 0.0, bell(pitch("D6"), 0.3, 12.0), 0.8)
    place(out, 0.09, bell(pitch("G6"), 0.5, 7.0), 1.0)
    return out


def turn_bell():
    """The bell of a farm, small and soft, that calls the next crew."""
    out = np.zeros(int(0.9 * RATE))
    place(out, 0.0, bell(pitch("G5"), 0.9, 5.0))
    place(out, 0.0, bell(pitch("D6"), 0.7, 8.0), 0.35)
    return out


def tick():
    """A second of the clock: a dry tap of wood."""
    return knock(1180.0, 0.05, 95.0, 57)


def charge():
    """One second of a bellows that holds its pressure, a loop: a warm drone of two notes a fifth apart, whose beat
    turns eight times, and the breath of the air. The game raises its pitch with the power."""
    count = RATE
    turn = np.arange(count) / count
    reed = tone(steady(196.0, count), lambda number: number ** -1.35, 3200.0)
    reed += 0.55 * tone(steady(294.0, count), lambda number: number ** -1.5, 3200.0, 0.2)
    beat = 1.0 + 0.16 * np.sin(math.tau * 8 * turn)
    return np.tanh(reed * beat * 0.7) + 0.10 * noise(count, 700.0, 2600.0, 59) * beat


def roll():
    """One second of wooden wheels on the ground, a loop: a low rumble, and the spokes that knock nine times."""
    count = RATE
    turn = np.arange(count) / count
    out = 0.30 * noise(count, 70.0, 330.0, 61, 1.5) * (1.0 + 0.3 * np.sin(math.tau * 3 * turn))
    out += 0.06 * noise(count, 500.0, 1700.0, 62, 1.5)
    rng = np.random.default_rng(63)
    for index in range(9):
        spoke = knock(rng.uniform(205.0, 265.0), 0.12, 42.0, 64 + index) * hold(int(0.12 * RATE), 0.001, 0.02)
        start = int((index + rng.uniform(-0.10, 0.10)) / 9.0 * count)
        out[(start + np.arange(len(spoke))) % count] += spoke * rng.uniform(0.55, 1.0)
    creak = tone(330.0 + 26.0 * np.sin(math.tau * 2 * turn), lambda number: number ** -1.0, 2400.0)
    return np.tanh(out * 0.8) + 0.025 * creak * (0.5 + 0.5 * np.sin(math.tau * 2 * turn + 1.0)) ** 4


def wind():
    """Four seconds of wind over a ridge, a loop: two gusts whose color climbs and falls, and a faint whistle."""
    count = 4 * RATE
    turn = np.arange(count) / count
    gust = 0.5 + 0.30 * np.sin(math.tau * turn) + 0.20 * np.sin(math.tau * 3 * turn + 1.3)
    out = np.zeros(count)
    for index, center in enumerate(np.geomspace(160.0, 1900.0, 14)):
        color = 330.0 * 2.0 ** (1.7 * gust)
        band = noise(count, center * 0.88, center * 1.14, 80 + index, 3.0)
        out += band * np.exp(-(np.log2(center / color) / 0.85) ** 2)
    whistle = noise(count, 830.0, 860.0, 97, 5.0) * np.clip(gust - 0.55, 0.0, 1.0) * 1.2
    return (out + whistle) * (0.35 + 0.65 * gust)


def leap():
    """A spring: a boing that climbs and trembles."""
    moments = times(0.55)
    wobble = 1.0 + 0.13 * np.sin(math.tau * 17.0 * moments) * np.exp(-moments * 3.5)
    frequency = (150.0 + 330.0 * (1.0 - np.exp(-moments * 5.5))) * wobble
    out = tone(frequency, lambda number: number ** -1.7, 4000.0) * np.exp(-moments * 6.0)
    return out + 0.4 * slide(260.0, 110.0, 30.0, moments) * np.exp(-moments * 26.0)


def menu():
    """The move of the menu: a soft pluck of wood."""
    return bell(pitch("D5"), 0.07, 46.0) + 0.5 * knock(880.0, 0.07, 80.0, 99)


def ending(calls, chord, chord_start, seconds):
    """A few notes of the fiddle over the guitar, then a chord held."""
    out = np.zeros(int(seconds * RATE))
    for start, name, length in calls:
        place(out, start, fiddle_note(pitch(name), length, None, 1.0), 0.9)
        place(out, start, pluck(pitch(name) - 12, length + 0.3, 5.0), 0.7)
    for index, name in enumerate(chord.split()):
        place(out, chord_start + index * 0.018, pluck(pitch(name), seconds - chord_start - 0.1, 2.2), 0.8)
        place(out, chord_start, fiddle_note(pitch(name), seconds - chord_start - 0.35, None, 0.7), 0.24)
    return out * np.minimum(1.0, (seconds - times(seconds)) / 0.45)


def win():
    """The crew that wins: the call of the jig, climbing to its chord."""
    out = ending(((0.0, "D5", 0.13), (0.15, "G5", 0.13), (0.30, "B5", 0.13), (0.45, "D6", 0.28), (0.76, "B5", 0.13),
                  (0.91, "D6", 0.13), (1.06, "G6", 1.1)), "G3 D4 G4 B4 D5", 1.06, 2.7)
    thump = times(0.3)
    for start in (0.0, 0.45, 1.06):
        place(out, start, slide(170.0, 68.0, 26.0, thump) * np.exp(-thump * 13.0), 1.0)
    place(out, 1.06, bell(pitch("G6"), 1.2, 3.5), 0.4)
    return out


def draw():
    """Nobody left: the same call that comes down and stays in the air."""
    return ending(((0.0, "D5", 0.18), (0.22, "B4", 0.18), (0.44, "G4", 0.18), (0.66, "A4", 1.0)), "A3 D4 G4", 0.66, 2.0)


def effects():
    """Writes every effect."""
    save("fire.wav", fire())
    save("blast.wav", boom(0.95, 58.0, 200, 1.0), fade_out=0.08)
    save("blast-big.wav", boom(1.6, 44.0, 230, 1.7), 0.92, fade_out=0.12)
    save("berries.wav", berries(), 0.8)
    save("bounce.wav", bounce(), 0.8)
    save_loop("bore.wav", bore(), 0.66)
    save("heap.wav", heap(), fade_out=0.06)
    save("splash.wav", splash(0.8, 120.0, 27), 0.8, fade_out=0.1)
    save("hurt.wav", hurt())
    save("lost.wav", lost(), fade_out=0.08)
    save("sunk.wav", sunk(), 0.84, fade_out=0.1)
    save("crate.wav", crate(), 0.84)
    save("pickup.wav", pickup(), 0.7, fade_out=0.06)
    save("turn.wav", turn_bell(), 0.66, fade_out=0.12)
    save("tick.wav", tick(), 0.6)
    save_loop("charge.wav", charge(), 0.55)
    save_loop("roll.wav", roll(), 0.62)
    save_loop("wind.wav", wind(), 0.7)
    save("leap.wav", leap(), 0.82, fade_out=0.06)
    save("win.wav", win(), 0.84)
    save("draw.wav", draw(), 0.8)
    save("menu.wav", menu(), 0.55)


# --- Music ------------------------------------------------------------------------------------------------------------

STEP = 3938  # samples of an eighth note, a third of a beat: 112 beats a minute
BAR = 6 * STEP
PART = 8  # bars

# A chord: the two notes of the bass, and the notes of the guitar.
CHORDS = {
    "G": ("G2", "D2", "G3 B3 D4 G4"), "C": ("C2", "G2", "G3 C4 E4 G4"), "D": ("D2", "A2", "F#3 A3 D4 F#4"),
    "Em": ("E2", "B2", "G3 B3 E4 G4"), "A": ("A2", "E2", "A3 C#4 E4 A4"), "Bm": ("B2", "F#2", "F#3 B3 D4 F#4"),
    "D7": ("D2", "A2", "F#3 A3 C4 F#4"),
}

# The parts: their chords, a token for each bar or its two halves around a slash, and their melody, a string for each
# bar, each note with its length in eighths ("r" is a rest).
G_CHORDS = "G C G D G C G/D G"
G_PART = ["G4:2 B4:1 D5:2 B4:1", "C5:1 E5:1 D5:1 C5:2 A4:1", "B4:1 C5:1 D5:1 G5:2 D5:1", "A4:3 F#4:1 A4:1 D5:1",
          "G4:2 B4:1 D5:2 G5:1", "E5:1 F#5:1 G5:1 E5:2 C5:1", "D5:1 B4:1 G4:1 A4:1 B4:1 F#4:1", "G4:3 G4:1 A4:1 B4:1"]
G_CLOSE = G_PART[:7] + ["G4:3 B4:1 C5:1 D5:1"]
E_CHORDS = "Em D C G/D Em D C/D G"
E_PART = ["E5:1 G5:1 E5:1 B5:2 G5:1", "F#5:1 A5:1 F#5:1 D5:2 F#5:1", "E5:1 G5:1 E5:1 C5:1 E5:1 G5:1", "D5:2 B4:1 A4:3",
          "E5:1 G5:1 E5:1 B5:2 A5:1", "A5:1 F#5:1 D5:1 F#5:2 A5:1", "G5:1 E5:1 C5:1 D5:1 C5:1 A4:1",
          "B4:1 G4:1 G4:1 G4:3"]
E_CLOSE = E_PART[:7] + ["G4:3 A4:1 B4:1 C#5:1"]
D_CHORDS = "D G D A D G D/A D"
D_PART = ["F#5:2 A5:1 F#5:1 E5:1 D5:1", "B4:1 D5:1 G5:1 B5:2 G5:1", "F#5:1 G5:1 A5:1 D5:2 F#5:1",
          "E5:3 C#5:1 D5:1 E5:1", "F#5:2 A5:1 B5:1 A5:1 F#5:1", "G5:1 B5:1 G5:1 D5:2 G5:1",
          "F#5:1 E5:1 D5:1 C#5:1 D5:1 E5:1", "D5:3 A4:1 D5:1 E5:1"]
D_CLOSE = D_PART[:7] + ["D5:3 F#5:1 G5:1 A5:1"]
B_CHORDS = "Bm A G D Bm A G/A D"
B_PART = ["D6:2 B5:1 F#5:2 B5:1", "C#6:2 A5:1 E5:2 A5:1", "B5:1 A5:1 G5:1 D5:1 G5:1 B5:1", "A5:3 F#5:1 G5:1 A5:1",
          "D6:2 B5:1 F#5:1 B5:1 D6:1", "E6:1 C#6:1 A5:1 E5:1 A5:1 C#6:1", "B5:1 G5:1 E5:1 C#5:1 E5:1 A5:1",
          "D5:3 F#5:1 G5:1 A5:1"]
B_CLOSE = B_PART[:7] + ["D5:2 A4:1 C5:1 A4:1 F#4:1"]

# The form: the chords, the melody, who leads, whether a second voice follows, and how much of the band plays (0 to 3).
FORM = ((G_CHORDS, G_PART, "fiddle", False, 1), (G_CHORDS, G_CLOSE, "fiddle", False, 2),
        (E_CHORDS, E_PART, "fiddle", False, 3), (E_CHORDS + "/A", E_CLOSE, "fiddle", True, 3),
        (D_CHORDS, D_PART, "whistle", False, 1), (D_CHORDS, D_CLOSE, "both", False, 2),
        (B_CHORDS, B_PART, "fiddle", False, 3), (B_CHORDS[:-1] + "D7", B_CLOSE, "fiddle", True, 3))
TOTAL = len(FORM) * PART * BAR


def chords_of(text):
    """The chord of each half bar of a part."""
    halves = []
    for token in text.split():
        parts = token.split("/")
        halves += [CHORDS[parts[0]], CHORDS[parts[-1]]]
    return halves


def melody(bars):
    """The notes of a part: (eighth, length in eighths, note)."""
    notes = []
    for index, text in enumerate(bars):
        step = index * 6
        for token in text.split():
            name, length = token.split(":")
            if name != "r":
                notes.append((step, int(length), pitch(name)))
            step += int(length)
        if step != (index + 1) * 6:
            raise ValueError("Bar of the wrong length: " + text)
    return notes


def fiddle_note(note, seconds, before, bright):
    """The fiddle: a bowed string through the body of the instrument, a slide of the finger from the note before, a
    vibrato on the held notes."""
    moments = times(seconds + 0.09)
    late = np.clip((moments - 0.20) / 0.18, 0.0, 1.0)
    bend = 0.13 * late * np.sin(math.tau * 5.7 * moments) - 0.35 * np.exp(-moments / 0.016)
    if before is not None and abs(before - note) <= 4:
        bend = bend + (before - note) * 0.5 * np.exp(-moments / 0.010)
    frequency = hertz(note + bend)

    def body(number):
        partial = number * hertz(note)
        gain = 0.35 + 0.9 * math.exp(-(math.log2(partial / 520.0) / 0.55) ** 2)
        gain += 0.95 * math.exp(-(math.log2(partial / 1250.0) / 0.48) ** 2)
        gain += 0.85 * bright * math.exp(-(math.log2(partial / 2500.0) / 0.40) ** 2)
        return gain / number / (1.0 + (partial / 4200.0) ** 4)

    out = 0.72 * tone(frequency, body, 8000.0) + 0.38 * tone(frequency * 1.0035, body, 8000.0, 0.4)
    bow = np.minimum(1.0, moments / 0.022) * (0.80 + 0.20 * np.exp(-moments * 9.0))
    bow *= np.where(moments < seconds, 1.0, np.exp(-(moments - seconds) / 0.022))
    out += 0.030 * noise(len(moments), 1500.0, 4500.0, 300 + note) * np.exp(-moments * 22.0)
    return out * bow * np.minimum(1.0, (moments[-1] - moments) / 0.006)


def whistle_note(note, seconds):
    """The wooden whistle: almost a sine, its breath, a small swell."""
    moments = times(seconds + 0.08)
    late = np.clip((moments - 0.18) / 0.2, 0.0, 1.0)
    frequency = hertz(note + 0.10 * late * np.sin(math.tau * 5.1 * moments) - 0.25 * np.exp(-moments / 0.012))
    out = tone(frequency, lambda number: (1.0, 0.16, 0.10, 0.02)[number - 1] if number < 5 else 0.0)
    out += 0.05 * noise(len(moments), hertz(note) * 0.9, hertz(note) * 2.4, 400 + note) * (
        0.35 + np.exp(-moments * 30.0))
    level = np.minimum(1.0, moments / 0.018) * np.where(moments < seconds, 1.0, np.exp(-(moments - seconds) / 0.02))
    return out * level * np.minimum(1.0, (moments[-1] - moments) / 0.006)


def pluck(note, seconds, decay):
    """A plucked string: its harmonics die the faster the higher they are."""
    moments = times(seconds)
    out = np.zeros(len(moments))
    for number in range(1, 15):
        frequency = number * hertz(note) * (1.0 + 0.00012 * number ** 2)
        if frequency > 7000.0:
            break
        gain = abs(math.sin(math.pi * number * 0.23)) / number ** 1.15
        out += gain * np.sin(math.tau * frequency * moments) * np.exp(-moments * decay * (0.7 + 0.42 * number))
    return out * np.minimum(1.0, moments / 0.0025) * np.minimum(1.0, (moments[-1] - moments) / 0.015)


def reed_chord(notes, seconds):
    """A small reed organ that holds a chord, soft and far."""
    moments = times(seconds + 0.12)
    out = np.zeros(len(moments))
    for index, note in enumerate(notes):
        for detune in (0.9975, 1.0025):
            out += tone(steady(hertz(note) * detune, len(moments)),
                        lambda number: number ** -1.1 if number % 2 else 0.5 * number ** -1.1, 1800.0, index * 0.21)
    level = np.minimum(1.0, moments / 0.07) * np.clip((seconds + 0.12 - moments) / 0.12, 0.0, 1.0)
    return out * level


class Mixer:
    """The tracks of the tune, each a stereo circle as long as the loop."""

    def __init__(self):
        self.tracks = {}

    def add(self, track, step, samples, gain=1.0, pan=0.0):
        """Adds a sound at an eighth, the second eighth of a beat a hair late, for the lilt of the dance. The pan
        goes from -1 (left) to 1."""
        out = self.tracks.setdefault(track, np.zeros((2, TOTAL)))
        offset = int(step * STEP) + (int(0.05 * STEP) if step % 3 == 1 else 0)
        index = (offset + np.arange(len(samples))) % TOTAL
        angle = (pan + 1.0) * math.pi / 4.0
        out[0, index] += samples * gain * math.cos(angle) * math.sqrt(2.0)
        out[1, index] += samples * gain * math.sin(angle) * math.sqrt(2.0)


def drum_kit():
    """The frame drum: its low stroke, its rim, a ghost stroke, and the jingles of a tambourine."""
    low, rim, small, bright = times(0.32), times(0.14), times(0.12), times(0.10)
    return {
        "low": slide(150.0, 74.0, 30.0, low) * np.exp(-low * 11.0)
        + 0.10 * noise(len(low), 300.0, 1500.0, 70) * np.exp(-low * 60.0),
        "rim": slide(330.0, 215.0, 50.0, rim) * np.exp(-rim * 34.0)
        + 0.30 * noise(len(rim), 700.0, 2800.0, 71) * np.exp(-rim * 55.0),
        "ghost": slide(210.0, 150.0, 50.0, small) * np.exp(-small * 42.0)
        + 0.12 * noise(len(small), 500.0, 2200.0, 72) * np.exp(-small * 70.0),
        "jingle": 0.5 * noise(len(bright), 5200.0, 8800.0, 73) * np.exp(-bright * 48.0),
    }


def play_part(mixer, kit, number, cache):
    """One part of the form, eight bars, with the instruments it asks for."""
    text, bars, lead, second, band = FORM[number]
    first = number * PART * 6
    halves = chords_of(text)
    before = None

    def cached(key, make):
        if key not in cache:
            cache[key] = make()
        return cache[key]

    for step, length, note in melody(bars):
        seconds = length * STEP / RATE * (0.90 if length > 1 else 0.84)
        accent = 1.0 if step % 3 == 0 else 0.80 if step % 3 == 2 else 0.70
        if lead in ("fiddle", "both"):
            mixer.add("fiddle", first + step, fiddle_note(note, seconds, before, 1.0), accent, -0.12)
            if step % 6 == 0 and length >= 2:
                mixer.add("fiddle", first + step - 0.28, fiddle_note(note + 2, 0.035, None, 1.0), 0.45, -0.12)
        if lead in ("whistle", "both"):
            high = note + (12 if lead == "both" and note < 77 else 0)
            mixer.add("whistle", first + step, whistle_note(high, seconds), accent * (0.5 if lead == "both" else 1.0),
                      0.15)
        if second:
            chord = [pitch(name) + octave for name in halves[step // 3][2].split() for octave in (0, 12)]
            under = max(voice for voice in chord if voice <= note - 3)
            mixer.add("second", first + step, fiddle_note(under, seconds, None, 0.6), accent, 0.35)
        before = note
    for half, (root, fifth, voicing) in enumerate(halves):
        step = first + half * 3
        name = root if half % 2 == 0 or halves[half - 1] != halves[half] else fifth
        mixer.add("bass", step, cached(name, lambda: pluck(pitch(name), 0.62, 3.0)), 1.0 if half % 2 == 0 else 0.85)
        if band >= 2:
            for beat, gain in ((0, 0.40), (2, 0.72)):
                for index, voice in enumerate(voicing.split()):
                    mixer.add("guitar", step + beat + index * 0.045 / 3.0,
                              cached(("guitar", voice), lambda: pluck(pitch(voice), 0.5, 7.0)), gain, 0.40)
        elif half % 2 == 1:
            for index, voice in enumerate(voicing.split()):
                mixer.add("guitar", step + 2 + index * 0.02,
                          cached(("guitar", voice), lambda: pluck(pitch(voice), 0.5, 7.0)), 0.45, 0.40)
        if band >= 3 and (half % 2 == 0 or halves[half - 1] != halves[half]):
            held = 6 if half % 2 == 0 and halves[half + 1] == halves[half] else 3
            notes = [pitch(voice) for voice in voicing.split()[:3]]
            mixer.add("reed", step, cached(("reed", voicing, held), lambda: reed_chord(notes, held * STEP / RATE)), 1.0,
                      -0.45)
        play_drum(mixer, kit, step, half, band)


def play_drum(mixer, kit, step, half, band):
    """The strokes of half a bar: the beat, the third eighth, ghost strokes when the band is full, and a small roll at
    the end of a part."""
    mixer.add("drum", step, kit["low"], 0.95 if half % 2 == 0 else 0.62)
    mixer.add("drum", step + 2, kit["rim"], 0.34 if band >= 2 else 0.20, 0.1)
    if band >= 3:
        mixer.add("drum", step + 1, kit["ghost"], 0.34, 0.1)
    if band >= 2:
        mixer.add("jingle", step + 2, kit["jingle"], 0.55, -0.3)
        mixer.add("jingle", step, kit["jingle"], 0.30, -0.3)
    if half == 2 * PART - 1:
        for beat, gain in ((1.0, 0.40), (1.5, 0.30), (2.0, 0.55), (2.5, 0.40)):
            mixer.add("drum", step + beat, kit["ghost"], gain, 0.1)


def hall(track, seconds):
    """A small wooden hall: the track convolved, on the circle, with a decaying noise, one for each side."""
    moments = times(seconds)
    out = np.zeros_like(track)
    for side in range(2):
        answer = np.zeros(TOTAL)
        answer[260:260 + len(moments)] = noise(len(moments), 300.0, 4800.0, 75 + side, 1.0) * np.exp(
            -moments * 6.9 / seconds)
        answer /= np.sqrt(np.sum(answer ** 2))
        out[side] = np.fft.irfft(np.fft.rfft(track[side]) * np.fft.rfft(answer), TOTAL)
    return out


LEVELS = {"fiddle": 0.175, "second": 0.080, "whistle": 0.185, "bass": 0.19, "guitar": 0.095, "reed": 0.018,
          "drum": 0.23, "jingle": 0.110}


def tracks():
    """Every track at its level, and the hall they share."""
    mixer = Mixer()
    kit = drum_kit()
    cache = {}
    for number in range(len(FORM)):
        play_part(mixer, kit, number, cache)
    out = {name: track * LEVELS[name] for name, track in mixer.tracks.items()}
    out["hall"] = hall(0.30 * (out["fiddle"] + out["second"] + out["whistle"]) + 0.22 * out["guitar"]
                       + 0.25 * out["reed"] + 0.08 * out["drum"], 1.1)
    return out


def master(mixed):
    """The last stage: nothing under 35 Hz, a soft limiter, the peak well under the maximum, and the start of the loop
    moved to the quietest instant just before the first beat."""
    bins = np.fft.rfftfreq(TOTAL, 1.0 / RATE)
    bins[0] = 1e-9
    mixed = np.fft.irfft(np.fft.rfft(mixed) / np.sqrt(1.0 + (35.0 / bins) ** 6), TOTAL)
    mixed = np.tanh(mixed * 1.1)
    window = np.abs(mixed[:, -200:]).sum(axis=0) + np.abs(np.diff(mixed[:, -201:], axis=1)).sum(axis=0)
    mixed = np.roll(mixed, 200 - int(np.argmin(window)), axis=1)
    return mixed / np.max(np.abs(mixed)) * 0.70


def music():
    """Renders the tune and encodes it, through a temporary WAV file."""
    source = os.path.join(SOUNDS, "music-source.wav")
    write_wav(source, master(sum(tracks().values())))
    try:
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", source, "-map_metadata", "-1", "-c:a", "libvorbis",
                        "-q:a", "3", "-fflags", "+bitexact", "-flags:a", "+bitexact", "-serial_offset", "512",
                        os.path.join(SOUNDS, "music.ogg")], check=True)
    finally:
        os.remove(source)


# --- Provenance -------------------------------------------------------------------------------------------------------

def provenance():
    """Writes the provenance of the folder."""
    entry = {
        "format": "lionengine.provenance",
        "version": 1,
        "source": "generated",
        "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with numpy 2.5.3, and ffmpeg 6.1.1 with libvorbis for music.ogg: "
                "lionengine-showcase/src/assets/ridge_audio.py, deterministic (fixed seeds)",
        "model": "none: composed and synthesized by the script, no generative audio model, no third-party material; "
                 "the script itself was written with an AI coding agent",
        "date": "2026-12-28",
        "comment": "Sound effects and music of the Windfall Ridge showcase game. The tune, two jigs in G major and in "
                   "D major, is written as tables of chords and notes in the script; run the script again to "
                   "regenerate everything.",
    }
    with open(os.path.join(SOUNDS, "provenance.json"), "w", encoding="utf-8", newline="\n") as out:
        out.write(json.dumps(entry, indent=2) + "\n")


def main():
    """Writes every sound."""
    os.makedirs(SOUNDS, exist_ok=True)
    effects()
    music()
    provenance()


if __name__ == "__main__":
    main()
