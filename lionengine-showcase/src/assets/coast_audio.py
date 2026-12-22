#!/usr/bin/env python3
"""Synthesizes the sound effects and the music of the Copper Coast showcase game, deterministically.

Usage (from the repository root, Python 3 with numpy, and ffmpeg with libvorbis for the music):
    python3 -I lionengine-showcase/src/assets/coast_audio.py

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/coast/sounds/: *.wav, music.ogg and
provenance.json. The script generate-coast-assets.py, which draws the images of the game, imports this module and
calls main() too. Everything is composed and synthesized here, without third-party material and without generative
audio model, so the sounds share the license of the repository.

Tones are sums of harmonics, so nothing aliases and a low-pass filter is only a gain for each harmonic; noises are
random spectra shaped in the frequency domain. The loops (engine, skid, music) are computed on a circle: every tail,
echo and filter that passes the end goes on at the start, so the last sample joins the first one by construction.

The music is an original tune in D mixolydian, 136 beats a minute, 48 bars. Its chords and melodies are the tables of
the section "Music" below, one string for each bar.
"""
import json
import math
import os
import subprocess
import wave

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
SOUNDS = os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "coast", "sounds")

RATE = 22050
PEAK = 0.88


# --- Synthesis --------------------------------------------------------------------------------------------------------

def hertz(note):
    """The frequency of a MIDI note (69 is A4, 440 Hz)."""
    return 440.0 * 2.0 ** ((note - 69) / 12.0)


def pitch(name):
    """The MIDI note of a name such as F#5 or Bb4."""
    letter = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}[name[0]]
    return letter + {"#": 1, "b": -1}.get(name[1], 0) + 12 * (int(name[-1]) + 1)


def times(seconds, rate=RATE):
    """The instant of each sample of a sound."""
    return np.arange(int(round(seconds * rate))) / rate


def saw(number):
    """The harmonics of a sawtooth."""
    return 1.0 / number


def pulse(width):
    """The harmonics of a pulse wave whose high part takes this share of the period."""
    return lambda number: math.sin(math.pi * number * width) / number * 1.3


def soft(number):
    """The harmonics of a mellow tone, close to a triangle."""
    return (1.0 if number % 2 else 0.35) / number ** 2


def tone(frequency, shape, cutoff=None, resonance=0.0, rate=RATE, top=9000.0, start=0.0):
    """A sum of harmonics under a two-pole low-pass filter. The frequency (one value for each sample) and the cut-off
    (a number or one value for each sample) may move in time."""
    phase = start + (np.cumsum(frequency) - frequency[0]) / rate
    turn = np.exp(2j * np.pi * phase)
    spin = turn.copy()
    out = np.zeros(len(frequency))
    for number in range(1, max(1, int(min(top, 0.47 * rate) / np.max(frequency))) + 1):
        gain = shape(number)
        if cutoff is not None:
            ratio = number * frequency / cutoff
            gain = gain * (1.0 / np.sqrt(1.0 + ratio ** 4) + resonance * np.exp(-((ratio - 1.0) / 0.22) ** 2))
        out += gain * spin.imag
        spin *= turn
    return out


def steady(frequency, count):
    """A constant frequency for tone()."""
    return np.full(count, float(frequency))


def sweep(first, last, speed, moments):
    """A frequency falling or rising toward its last value, exponentially."""
    return last + (first - last) * np.exp(-speed * moments)


def noise(count, low, high, seed, rate=RATE, slope=2.0):
    """Noise between two frequencies, computed on a circle (its end joins its start), of unit RMS."""
    rng = np.random.default_rng(seed)
    spectrum = np.fft.rfft(rng.standard_normal(count))
    bins = np.fft.rfftfreq(count, 1.0 / rate)
    bins[0] = 1e-9
    gain = 1.0 / np.sqrt(1.0 + (low / bins) ** (2 * slope)) / np.sqrt(1.0 + (bins / high) ** (2 * slope))
    out = np.fft.irfft(spectrum * gain, count)
    return out / np.sqrt(np.mean(out ** 2))


def hold(count, attack, release, rate=RATE):
    """An envelope: a rise, a level, a fall, all in seconds."""
    index = np.arange(count) / rate
    return np.clip(index / attack, 0.0, 1.0) * np.clip((count / rate - index) / release, 0.0, 1.0)


def place(out, start, samples, gain=1.0, rate=RATE):
    """Adds a sound into another at an instant; what passes the end is dropped."""
    offset = int(round(start * rate))
    count = min(len(samples), len(out) - offset)
    out[offset:offset + count] += samples[:count] * gain


def write_wav(path, channels, rate):
    """Writes 16-bit PCM samples, given as an array of shape (channels, samples)."""
    data = np.round(np.clip(channels, -1.0, 1.0) * 32767.0).astype("<i2")
    with wave.open(path, "wb") as out:
        out.setnchannels(data.shape[0])
        out.setsampwidth(2)
        out.setframerate(rate)
        out.writeframes(data.T.tobytes())


def save(name, samples, peak=PEAK, fade_in=0.002, fade_out=0.012):
    """Writes an effect: short fades, no offset, scaled to a peak."""
    window = hold(len(samples), fade_in, fade_out) * np.minimum(1.0, np.arange(len(samples))[::-1] / 40.0)
    samples = samples * window
    samples = samples - window * np.sum(samples) / np.sum(window)
    write_wav(os.path.join(SOUNDS, name), (samples / np.max(np.abs(samples)) * peak)[None, :], RATE)


def save_loop(name, samples, peak):
    """Writes a loop as it is, without any fade, from its rising zero crossing of the gentlest slope."""
    samples = samples - np.mean(samples)
    crossings = np.flatnonzero((samples <= 0.0) & (np.roll(samples, -1) > 0.0))
    slopes = np.roll(samples, -1)[crossings] - samples[crossings]
    samples = np.roll(samples, -crossings[np.argmin(slopes)])
    write_wav(os.path.join(SOUNDS, name), (samples / np.max(np.abs(samples)) * peak)[None, :], RATE)


# --- Effects ----------------------------------------------------------------------------------------------------------

def bell(note, seconds, decay=5.0):
    """A bright struck bar: a few partials, the high ones dying first."""
    moments = times(seconds)
    base = hertz(note)
    out = np.zeros(len(moments))
    for ratio, gain, speed in ((1.0, 1.0, 1.0), (2.0, 0.45, 1.6), (3.0, 0.22, 2.4), (5.4, 0.10, 5.0)):
        if base * ratio < 10000.0:
            out += gain * np.sin(math.tau * base * ratio * moments) * np.exp(-decay * speed * moments)
    return out * hold(len(moments), 0.002, 0.02)


def brass(note, seconds, bright=3200.0):
    """A synthetic brass note: two detuned saws whose filter opens after the attack, a late vibrato."""
    moments = times(seconds)
    late = np.clip((moments - 0.25) / 0.3, 0.0, 1.0)
    bend = 1.0 + 0.005 * late * np.sin(math.tau * 5.6 * moments)
    cutoff = 500.0 + bright * (1.0 - np.exp(-moments / 0.03)) * (0.45 + 0.55 * np.exp(-moments * 2.5))
    out = sum(tone(hertz(note) * detune * bend, saw, cutoff, 0.15, start=start)
              for detune, start in ((0.997, 0.0), (1.003, 0.37)))
    return out * hold(len(moments), 0.012, min(0.12, seconds * 0.4))


def engine():
    """One second of a four-cylinder engine: 112 firings, 28 turns of the four cylinders. Each firing is a short push
    through the resonances of an exhaust; the cylinders differ a little, and a breath of intake noise follows them."""
    count = RATE
    firings = 112
    rng = np.random.default_rng(41)
    cylinders = (1.0, 0.94, 0.98, 0.92)
    spectrum = np.zeros(count // 2 + 1, dtype=complex)
    bins = np.arange(count // 2 + 1)
    push = np.zeros(count)
    grid = np.arange(count)
    for index in range(firings):
        power = cylinders[index % 4] * (1.0 + rng.uniform(-0.03, 0.03))
        center = (index + rng.uniform(-0.012, 0.012)) / firings
        spectrum += power * np.exp(-2j * np.pi * bins * center)
        push += power * np.exp(-((grid - center * count) % count) / (0.0028 * RATE))
    exhaust = np.zeros(len(bins), dtype=complex)
    for center, width, gain in ((118.0, 90.0, 1.0), (260.0, 120.0, 0.85), (520.0, 190.0, 0.62), (980.0, 300.0, 0.40),
                                (1750.0, 520.0, 0.22)):
        exhaust += gain * width * bins / (center ** 2 - bins ** 2 + 1j * bins * width + 1e-9)
    exhaust /= 1.0 + (bins / 2400.0) ** 4
    out = np.fft.irfft(spectrum * exhaust, count)
    out /= np.sqrt(np.mean(out ** 2))
    intake = noise(count, 700.0, 2600.0, 42) * push / np.max(push)
    return np.tanh((out + 0.16 * intake) * 0.5)


def skid():
    """0.8 s of squealing tyres: two narrow bands of noise that beat together over a bed of rubber, all on a circle."""
    count = int(0.8 * RATE)
    turn = np.arange(count) / count
    bins = np.fft.rfftfreq(count, 1.0 / RATE)
    rng = np.random.default_rng(43)

    def band(center, width):
        spectrum = np.exp(-((bins - center) / width) ** 2) * np.exp(2j * np.pi * rng.random(len(bins)))
        out = np.fft.irfft(spectrum, count)
        return out / np.sqrt(np.mean(out ** 2))

    wobble = 1.0 + 0.22 * np.sin(math.tau * 5 * turn) + 0.10 * np.sin(math.tau * 13 * turn + 1.0)
    squeal = band(1320.0, 38.0) + 0.8 * band(1610.0, 55.0) + 0.30 * band(2640.0, 80.0)
    out = squeal * wobble + 0.45 * noise(count, 900.0, 2400.0, 44)
    return np.tanh(out * 0.42)


def beep(frequency, seconds, rise=0.0):
    """A signal lamp turning on: a clear tone with a little of its odd harmonics and a click of a relay."""
    moments = times(seconds)
    curve = frequency * (1.0 - rise * np.exp(-moments * 28.0))
    out = tone(curve, pulse(0.5), 2600.0) * np.exp(-moments * 1.2)
    place(out, 0.0, noise(int(0.008 * RATE), 1500.0, 6000.0, 45) * 0.12)
    return out * hold(len(moments), 0.003, 0.05 if seconds < 0.3 else 0.22)


def bump():
    """A thud of sheet metal, and the clank of the bumpers, high enough for the loudspeaker of a phone."""
    moments = times(0.2)
    out = np.sin(math.tau * np.cumsum(sweep(260.0, 115.0, 26.0, moments)) / RATE) * np.exp(-moments * 20.0)
    for frequency, gain in ((713.0, 0.34), (1187.0, 0.55), (1931.0, 0.50), (2874.0, 0.30)):
        out += gain * np.sin(math.tau * frequency * moments) * np.exp(-moments * (20.0 + frequency / 120.0))
    out += 0.30 * noise(len(moments), 1100.0, 3200.0, 52) * np.exp(-moments * 90.0)
    return out + 0.30 * noise(len(moments), 200.0, 1800.0, 46) * np.exp(-moments * 65.0)


def crash():
    """Three layers: the hit, a deep boom, and pieces of glass and metal falling afterwards."""
    moments = times(0.7)
    count = len(moments)
    out = 0.70 * noise(count, 250.0, 5200.0, 47, slope=1.0) * np.exp(-moments * 11.0)
    out += 0.25 * noise(count, 100.0, 900.0, 48) * np.exp(-moments * 5.0)
    out += 0.75 * np.sin(math.tau * np.cumsum(sweep(170.0, 58.0, 14.0, moments)) / RATE) * np.exp(-moments * 7.0)
    rng = np.random.default_rng(49)
    for index in range(13):
        start = 0.10 + 0.52 * (index / 13.0) + rng.uniform(0.0, 0.03)
        piece = times(0.09)
        frequency = rng.uniform(2300.0, 6400.0)
        ping = np.sin(math.tau * frequency * piece) + 0.5 * np.sin(math.tau * frequency * 1.47 * piece)
        place(out, start, ping * np.exp(-piece * 55.0) * hold(len(piece), 0.001, 0.01),
              rng.uniform(0.10, 0.24) * (1.0 - start * 0.8))
    return np.tanh(out * 1.1)


def air(seconds, top, middle, width, first, last, seed):
    """Air pushed aside: noise around a center that slides, loudest at its middle."""
    moments = times(seconds)
    count = len(moments)
    out = np.zeros(count)
    share = np.clip(moments / middle, 0.0, 1.0)
    after = np.clip((moments - middle) / max(1e-6, seconds - middle), 0.0, 1.0)
    center = first + (top - first) * share ** 2 - (top - last) * (1.0 - (1.0 - after) ** 2)
    bands = np.geomspace(150.0, 7000.0, 22)
    for index, band in enumerate(bands):
        gain = np.exp(-(np.log2(band / center) / width) ** 2)
        out += gain * noise(count, band * 0.9, band * 1.1, seed + index, slope=4.0)
    return out * np.exp(-((moments - middle) / (seconds * 0.23)) ** 2)


def close_pass():
    out = air(0.35, 3400.0, 0.12, 0.8, 700.0, 1400.0, 100)
    out /= np.max(np.abs(out))
    ding = bell(pitch("A6"), 0.21, 13.0) + 0.8 * bell(pitch("D7"), 0.21, 11.0)
    place(out, 0.14, ding, 0.55)
    return out


def whoosh():
    out = air(0.3, 1100.0, 0.11, 0.75, 750.0, 330.0, 140)
    moments = times(0.3)
    hum = tone(300.0 - 110.0 / (1.0 + np.exp(-(moments - 0.12) * 40.0)), saw, 700.0)
    return out / np.max(np.abs(out)) + 0.14 * hum * np.exp(-((moments - 0.12) / 0.07) ** 2)


def turbo():
    """A valve opening: a blast of air, then the whistle of the turbine climbing over it."""
    moments = times(0.9)
    count = len(moments)
    whistle = 420.0 + 2100.0 * (1.0 - np.exp(-moments * 3.6))
    whistle = whistle * (1.0 + 0.006 * np.sin(math.tau * 17.0 * moments))
    fall = np.clip((0.9 - moments) / 0.45, 0.0, 1.0)
    out = 0.50 * tone(whistle, soft, top=8000.0) * np.clip(moments / 0.12, 0.0, 1.0) * fall
    out += 0.18 * tone(whistle * 1.503, soft, top=8000.0) * np.clip(moments / 0.2, 0.0, 1.0) * fall
    out += 0.34 * noise(count, 300.0, 3800.0, 50, slope=1.0) * (np.exp(-moments * 7.0) + 0.22 * fall)
    out += 0.7 * np.sin(math.tau * np.cumsum(sweep(170.0, 58.0, 12.0, moments)) / RATE) * np.exp(-moments * 8.0)
    return np.tanh(out * 1.2)


def warn():
    out = np.zeros(int(0.12 * RATE))
    for start in (0.0, 0.065):
        moments = times(0.05)
        blip = tone(steady(988.0, len(moments)), pulse(0.25), 5000.0) * hold(len(moments), 0.002, 0.012)
        place(out, start, blip)
    return out


def checkpoint():
    out = np.zeros(int(0.9 * RATE))
    for index, name in enumerate(("D5", "F#5", "A5", "D6")):
        start = index * 0.085
        place(out, start, bell(pitch(name), 0.9 - start, 9.0 if index < 3 else 4.2), 0.8)
        place(out, start, brass(pitch(name), 0.1 if index < 3 else 0.5), 0.16)
    place(out, 0.255, bell(pitch("F#6"), 0.64, 5.0), 0.35)
    place(out, 0.255, bell(pitch("A5"), 0.64, 5.0), 0.35)
    return out


def time_up():
    """Three buzzing tones going down, each one sagging at its end."""
    out = np.zeros(RATE)
    for start, name, length in ((0.0, "A4", 0.25), (0.27, "F4", 0.25), (0.54, "D4", 0.46)):
        moments = times(length)
        sag = 1.0 - 0.055 * np.clip(moments / length - 0.45, 0.0, 1.0)
        frequency = hertz(pitch(name)) * sag
        buzz = tone(frequency, pulse(0.3), 2400.0) + 0.6 * tone(frequency * 0.5, saw, 1400.0)
        place(out, start, buzz * hold(len(moments), 0.006, 0.05 if length < 0.3 else 0.25))
    return out


def over():
    """A sigh in D minor: A, G, F, then a long D over its chord."""
    out = np.zeros(int(1.6 * RATE))

    def sing(start, name, length, gain):
        moments = times(length)
        late = np.clip((moments - 0.2) / 0.3, 0.0, 1.0)
        frequency = hertz(pitch(name)) * (1.0 + 0.007 * late * np.sin(math.tau * 5.0 * moments))
        voice = tone(frequency, soft) + 0.12 * tone(frequency, saw, 1500.0)
        place(out, start, voice * np.exp(-moments * 1.4) * hold(len(moments), 0.015, min(0.6, length * 0.5)), gain)

    for start, name, length in ((0.0, "A4", 0.30), (0.24, "G4", 0.30), (0.48, "F4", 0.36), (0.80, "D4", 0.80)):
        sing(start, name, length, 1.0)
    for start, name, length in ((0.0, "D4", 0.52), (0.48, "Bb3", 0.36), (0.80, "A3", 0.80), (0.80, "F4", 0.80),
                                (0.80, "D3", 0.80)):
        sing(start, name, length, 0.42)
    return out


def goal():
    """A fanfare: three calls, then the chords B flat, C and D, the way the music itself comes home."""
    out = np.zeros(int(2.2 * RATE))
    for start in (0.0, 0.11, 0.22):
        place(out, start, brass(pitch("D5"), 0.10), 0.9)
        place(out, start, brass(pitch("A4"), 0.10), 0.6)
    for start, length, names in ((0.33, 0.30, "Bb3 D4 F4 Bb4 F5"), (0.66, 0.30, "C4 E4 G4 C5 G5"),
                                 (0.99, 1.20, "D3 A3 D4 F#4 A4 D5 A5")):
        for name in names.split():
            place(out, start, brass(pitch(name), length, 3800.0), 0.62)
        thud = times(0.25)
        place(out, start, np.sin(math.tau * np.cumsum(sweep(150.0, 62.0, 25.0, thud)) / RATE) * np.exp(-thud * 14.0),
              1.5)
    for index, name in enumerate(("D6", "F#6", "A6", "D7")):
        place(out, 1.05 + index * 0.08, bell(pitch(name), 0.9, 4.5), 0.5)
    shimmer = times(1.2)
    place(out, 0.99, noise(len(shimmer), 5000.0, 9500.0, 51) * np.exp(-shimmer * 4.0), 0.18)
    return out * np.minimum(1.0, (2.2 - times(2.2)) / 0.5)


def tick():
    moments = times(0.05)
    out = tone(steady(hertz(pitch("D6")), len(moments)), soft) * np.exp(-moments * 70.0)
    return out + 0.3 * np.sin(math.tau * 3520.0 * moments) * np.exp(-moments * 160.0)


def effects():
    """Writes every effect."""
    save_loop("engine.wav", engine(), 0.8)
    save_loop("skid.wav", skid(), 0.7)
    save("beep.wav", beep(660.0, 0.18), 0.7)
    save("go.wav", beep(1320.0, 0.5, 0.12), 0.75)
    save("bump.wav", bump())
    save("crash.wav", crash(), fade_out=0.06)
    save("checkpoint.wav", checkpoint(), fade_out=0.08)
    save("pass.wav", close_pass(), 0.8, fade_in=0.01, fade_out=0.04)
    save("whoosh.wav", whoosh(), 0.75, fade_in=0.01, fade_out=0.04)
    save("turbo.wav", turbo(), fade_out=0.06)
    save("warn.wav", warn(), 0.7)
    save("timeup.wav", time_up(), 0.8)
    save("over.wav", over(), 0.85, fade_out=0.08)
    save("goal.wav", goal(), fade_out=0.08)
    save("menu.wav", tick(), 0.6)


# --- Music ------------------------------------------------------------------------------------------------------------

MUSIC_RATE = 22050
STEP = 2432  # samples of a sixteenth note: 136 beats a minute (135.999), so that a bar is a whole number of samples
BAR = 16 * STEP
SWING = 0.10  # share of a sixteenth by which the off sixteenths are late

# A chord: its bass note, and the four notes of its voicing.
CHORDS = {
    "D": ("D2", "A3 D4 E4 F#4"), "C": ("C2", "G3 C4 D4 E4"), "G": ("G1", "A3 B3 D4 G4"), "Bm": ("B1", "A3 B3 D4 F#4"),
    "As": ("A1", "A3 D4 E4 A4"), "A": ("A1", "A3 C#4 E4 A4"), "GM": ("G1", "B3 D4 F#4 A4"),
    "F#m": ("F#1", "A3 C#4 E4 F#4"),
    "Em": ("E2", "G3 B3 D4 E4"), "Bb": ("Bb1", "A3 D4 F4 Bb4"), "C5": ("C2", "G3 C4 E4 G4"),
}

# One token for each chord: a bar, or its two halves around a slash.
INTRO = "D C G As/A"
VERSE = "D C G D Bm C G As/A"
BRIDGE = "GM A F#m Bm Em G Bb C5"
RIFF = "D C Bb C5"
BREAK = "Bm GM D As/A Em Bm GM As/A"
PROGRESSION = " ".join((INTRO, VERSE, VERSE, BRIDGE, VERSE, RIFF, BREAK)).split()

# The melodies: a string for each bar, each note with its length in sixteenths ("r" is a rest).
RIFF_ONE = ["D5:3 D5:1 r:2 C5:2 D5:4 A4:2 C5:2", "E5:3 E5:1 r:2 D5:2 C5:4 G4:2 C5:2",
            "D5:3 D5:1 r:2 B4:2 D5:4 G4:2 B4:2", "D5:3 D5:1 r:2 E5:2 C#5:4 E5:4"]
HOOK = ["F#5:3 A5:3 F#5:2 E5:3 D5:3 A4:2", "E5:6 G5:2 E5:3 D5:3 C5:2", "D5:3 G5:3 B5:2 A5:3 G5:3 B5:2",
        "A5:10 r:2 F#5:2 G5:2", "F#5:3 B5:3 F#5:2 E5:3 D5:3 B4:2", "E5:6 G5:2 C6:3 B5:3 G5:2"]
HOOK_ONE = HOOK + ["B5:3 A5:3 G5:2 A5:3 G5:3 D5:2", "E5:8 r:4 D5:2 E5:2"]
HOOK_TWO = HOOK + ["B5:3 C#6:3 D6:2 B5:3 A5:3 G5:2", "A5:6 E5:2 A5:2 B5:2 C#6:4"]
LIFT = ["D6:6 B5:2 F#5:3 B5:5", "C#6:6 A5:2 E5:3 A5:5", "A5:6 C#6:2 E6:3 C#6:5", "D6:3 C#6:3 B5:6 F#5:2 A5:2",
        "G5:3 A5:3 B5:2 D6:3 B5:5", "D6:6 B5:2 A5:3 G5:5", "F5:3 A5:3 D6:2 F6:3 D6:5", "E6:6 D6:2 C6:3 G5:3 E5:2"]
HOOK_THREE = HOOK + ["B5:3 C#6:3 D6:2 E6:3 D6:3 B5:2", "D6:6 C#6:6 E5:2 A5:2"]
RIFF_TWO = [RIFF_ONE[0], RIFF_ONE[1], "F5:3 F5:1 r:2 D5:2 F5:4 D5:2 F5:2", "G5:3 G5:1 r:2 E5:2 G5:4 r:4"]
CALM = ["F#5:8 D5:8", "B4:6 D5:2 F#5:8", "A5:8 F#5:8", "E5:12 r:4", "G5:8 B5:8", "A5:6 F#5:2 D5:8",
        "B5:4 A5:4 F#5:4 D5:4", "E5:8 r:8"]

SECTIONS = (("intro", 0, 4), ("hook", 4, 8), ("hook-again", 12, 8), ("bridge", 20, 8), ("hook-high", 28, 8),
            ("riff", 36, 4), ("break", 40, 8))
BARS = 48
TOTAL = BARS * BAR


def bar_chords():
    """The chord of each half bar."""
    halves = []
    for token in PROGRESSION:
        parts = token.split("/")
        halves += [CHORDS[parts[0]], CHORDS[parts[-1]]]
    return halves


def melody(first, bars):
    """The notes of a melody: (step, length in steps, note)."""
    notes = []
    for index, text in enumerate(bars):
        step = (first + index) * 16
        for token in text.split():
            name, length = token.split(":")
            if name != "r":
                notes.append((step, int(length), pitch(name)))
            step += int(length)
        if step != (first + index + 1) * 16:
            raise ValueError("Bar of the wrong length: " + text)
    return notes


class Mixer:
    """The tracks of the tune, each a stereo circle as long as the loop."""

    def __init__(self):
        self.tracks = {}

    def add(self, track, step, samples, gain=1.0, pan=0.0):
        """Adds a sound at a sixteenth, the off sixteenths a little late. The pan goes from -1 (left) to 1."""
        out = self.tracks.setdefault(track, np.zeros((2, TOTAL)))
        offset = step * STEP + (int(SWING * STEP) if step % 2 else 0)
        index = (offset + np.arange(len(samples))) % TOTAL
        angle = (pan + 1.0) * math.pi / 4.0
        out[0, index] += samples * gain * math.cos(angle) * math.sqrt(2.0)
        out[1, index] += samples * gain * math.sin(angle) * math.sqrt(2.0)


def steps(count, tail=0.0):
    """The instants of a note of so many sixteenths, plus a tail in seconds."""
    return np.arange(int(count * STEP + tail * MUSIC_RATE)) / MUSIC_RATE


def noted(moments, gate, attack, release):
    """The envelope of a held note: a rise, then an exponential fall once the key is released."""
    out = np.minimum(1.0, moments / attack) * np.where(moments < gate, 1.0, np.exp(-(moments - gate) / release))
    return out * np.minimum(1.0, (moments[-1] - moments) / 0.004)


def lead_note(note, length, before, bright):
    """The lead: a pulse and two detuned saws, a short slide from the note before, a vibrato on the held notes."""
    gate = length * STEP / MUSIC_RATE * 0.92
    moments = steps(length, 0.12)
    slide = (before - note) * np.exp(-moments / 0.012) if before and abs(before - note) <= 7 else 0.0
    vibrato = 0.16 * np.clip((moments - 0.22) / 0.2, 0.0, 1.0) * np.sin(math.tau * 5.8 * moments)
    frequency = hertz(note + slide + vibrato)
    if np.ndim(frequency) == 0:
        frequency = steady(frequency, len(moments))
    cutoff = bright * (0.62 + 0.38 * np.exp(-moments * 7.0))
    out = 0.8 * tone(frequency, pulse(0.36), cutoff, 0.12, MUSIC_RATE, 13000.0)
    out += 0.42 * tone(frequency * 1.0045, saw, cutoff, 0.12, MUSIC_RATE, 13000.0, 0.3)
    out += 0.42 * tone(frequency * 0.9955, saw, cutoff, 0.12, MUSIC_RATE, 13000.0, 0.7)
    return out * noted(moments, gate, 0.006, 0.04) * (0.78 + 0.22 * np.exp(-moments * 5.0))


def pluck(note, length, bright, decay):
    """A short plucked saw: its filter closes at once."""
    moments = steps(length, 0.15)
    cutoff = 350.0 + bright * np.exp(-moments * decay)
    frequency = steady(hertz(note), len(moments))
    out = tone(frequency, saw, cutoff, 0.3, MUSIC_RATE, 11000.0)
    out += 0.7 * tone(frequency * 1.006, pulse(0.5), cutoff, 0.2, MUSIC_RATE, 11000.0, 0.4)
    return out * noted(moments, length * STEP / MUSIC_RATE, 0.003, 0.05) * np.exp(-moments * decay * 0.35)


def bass_note(note, length, bright):
    """The bass: a filtered saw over its own sine."""
    moments = steps(length, 0.05)
    frequency = steady(hertz(note), len(moments))
    cutoff = 260.0 + bright * np.exp(-moments * 13.0)
    out = 0.75 * tone(frequency, saw, cutoff, 0.35, MUSIC_RATE, 6000.0)
    out += 0.45 * np.sin(math.tau * frequency * moments)
    return out * noted(moments, length * STEP / MUSIC_RATE * 0.82, 0.004, 0.018)


def pad_chord(notes, length, bright):
    """A held chord of detuned saws, wide and dark: its left and right sides."""
    moments = steps(length, 0.35)
    sides = []
    for spread in (1.0, -1.0):
        side = np.zeros(len(moments))
        for number, note in enumerate(notes):
            for detune, start in ((1.0 + 0.0042 * spread, 0.13), (1.0 - 0.0025 * spread, 0.61)):
                side += tone(steady(hertz(note) * detune, len(moments)), saw, bright, 0.0, MUSIC_RATE, 7000.0,
                             start + number * 0.19)
        sides.append(side * noted(moments, length * STEP / MUSIC_RATE, 0.05, 0.12))
    return sides


def chime(note, length):
    """The voice of the break: a glassy two-partial bell."""
    moments = steps(length, 0.6)
    base = math.tau * hertz(note) * moments
    out = np.sin(base + 1.3 * np.exp(-moments * 6.0) * np.sin(base * 3.0)) + 0.3 * np.sin(base * 2.0)
    return out * noted(moments, length * STEP / MUSIC_RATE, 0.004, 0.2) * np.exp(-moments * 1.6)


def drum_kit():
    """The drums, once each."""
    rate = MUSIC_RATE

    def fall(moments, speed):
        return np.exp(-moments * speed) * np.minimum(1.0, (moments[-1] - moments) / 0.005)

    def hiss(moments, low, high, seed):
        return noise(len(moments), low, high, seed, rate)

    def thump(first, last, speed, moments):
        return np.sin(math.tau * np.cumsum(sweep(first, last, speed, moments)) / rate)

    kick = times(0.30, rate)
    snare = times(0.24, rate)
    clap = times(0.22, rate)
    closed = times(0.06, rate)
    opened = times(0.24, rate)
    crash_time = times(1.9, rate)
    tom = times(0.30, rate)
    hands = sum(np.where(clap >= start, np.exp(-(clap - start) * speed), 0.0)
                for start, speed in ((0.0, 160.0), (0.011, 160.0), (0.023, 26.0)))
    kit = {
        "kick": np.tanh(1.7 * thump(210.0, 50.0, 38.0, kick) * fall(kick, 9.0))
        + 0.05 * hiss(kick, 2000.0, 8000.0, 60) * fall(kick, 220.0),
        "snare": 0.75 * thump(290.0, 185.0, 60.0, snare) * fall(snare, 24.0)
        + 0.42 * hiss(snare, 1200.0, 9500.0, 61) * fall(snare, 19.0),
        "clap": 0.45 * hiss(clap, 900.0, 5200.0, 62) * hands * fall(clap, 2.0),
        "hat": 0.42 * hiss(closed, 6000.0, 10000.0, 63) * fall(closed, 75.0),
        "open": 0.34 * hiss(opened, 5800.0, 10000.0, 64) * fall(opened, 14.0),
        "crash": 0.32 * hiss(crash_time, 3500.0, 10000.0, 65) * fall(crash_time, 2.9),
    }
    for name, frequency in (("high", 190.0), ("mid", 140.0), ("low", 98.0)):
        kit[name] = thump(frequency * 1.7, frequency, 26.0, tom) * fall(tom, 11.0)
    return kit


def play_drums(mixer, kicks):
    """The drums of each section, with a fill at the end of each one. The kicks are collected for the ducking."""
    kit = drum_kit()

    def hit(name, step, gain, pan=0.0):
        mixer.add("drums", step, kit[name], gain, pan)
        if name == "kick":
            kicks.append(step)

    fills = {
        "short": ((12, "snare", 0.7), (13, "snare", 0.5), (14, "snare", 0.8), (15, "high", 0.8)),
        "toms": ((8, "snare", 0.8), (10, "high", 0.8), (11, "high", 0.6), (12, "mid", 0.9), (13, "mid", 0.7),
                 (14, "low", 1.0), (15, "low", 0.8)),
        "gallop": ((8, "snare", 0.8), (9, "snare", 0.4), (11, "snare", 0.7), (12, "high", 0.9), (14, "mid", 0.9),
                   (15, "low", 0.9)),
    }
    endings = {3: "short", 11: "short", 19: "toms", 27: "gallop", 35: "toms"}
    for name, first, count in SECTIONS:
        for bar in range(first, first + count):
            step = bar * 16
            if bar == first and name != "break":
                hit("crash", step, 0.8, 0.25)
            if name == "break":
                play_break(hit, bar - first, step)
                continue
            fill = fills[endings[bar]] if bar in endings else ()
            limit = fill[0][0] if fill else 16
            floor = name in ("bridge", "hook-high")
            for beat in ((0, 4, 8, 12) if floor else (0, 6, 8) if bar % 2 == 0 else (0, 8, 10)):
                if beat < limit or beat % 4 == 0:
                    hit("kick", step + beat, 0.82)
            if name == "riff" and bar == first + count - 1:
                hit("snare", step + 4, 0.9)
                hit("snare", step + 12, 1.0)
                hit("crash", step + 12, 0.5, -0.25)
                continue
            for beat in (4, 12):
                if beat < limit:
                    hit("snare", step + beat, 0.95)
                    hit("clap", step + beat, 0.8 if floor else 0.45, 0.1)
            for beat in range(limit):
                if beat % 4 == 2 and (floor or name == "riff" or beat == 14):
                    hit("open", step + beat, 0.75, -0.3)
                elif beat % 2 == 0:
                    hit("hat", step + beat, 0.95 if beat % 4 == 2 else 0.6, -0.3)
                else:
                    hit("hat", step + beat, 0.30 + 0.12 * (beat % 8 == 7), -0.3)
            for beat, drum, gain in fill:
                hit(drum, step + beat, gain, {"high": -0.35, "mid": 0.0, "low": 0.35}.get(drum, 0.0))


def play_break(hit, bar, step):
    """The break: nothing but the air at first, hats, then a roll that climbs back to the first bar."""
    if bar == 0:
        hit("crash", step, 0.55, -0.25)
    if bar >= 2:
        for beat in range(0, 16 if bar < 7 else 8, 2):
            hit("hat", step + beat, 0.55 if beat % 4 == 2 else 0.3, -0.3)
    if 4 <= bar < 7:
        for beat in (0, 8):
            hit("kick", step + beat, 0.68)
        hit("clap", step + 12, 0.6, 0.1)
    if bar == 6:
        for beat in (4, 12, 14):
            hit("snare", step + beat, 0.4)
    if bar == 7:
        for beat in range(0, 16):
            if beat % 2 == 0 or beat >= 8:
                hit("snare", step + beat, 0.28 + 0.045 * beat)
        for beat in (0, 4, 8, 12):
            hit("kick", step + beat, 0.68)


def play_bass(mixer, halves):
    """The bass: it bounces between the root and its octave, and walks to the next chord at the end of a bar."""
    bounce = ((0, 2, 0), (2, 1, 0), (3, 2, 12), (6, 2, 0), (8, 2, 0), (10, 1, 0), (11, 2, 12), (13, 1, 7))
    drive = tuple((beat, 2, 12 if beat % 4 == 2 else 0) for beat in range(0, 14, 2))
    cache = {}
    for name, first, count in SECTIONS:
        for bar in range(first, first + count):
            step = bar * 16
            follow = pitch(halves[(bar * 2 + 2) % len(halves)][0])
            for beat, length, offset in drive if name in ("bridge", "hook-high") else bounce:
                if name == "break" and bar - first < 4:
                    if beat == 0:
                        root = pitch(halves[bar * 2][0])
                        mixer.add("bass", step, bass_note(root, 14, 160.0), 0.62)
                    continue
                if name == "riff" and bar == first + count - 1 and beat > 6:
                    continue
                root = pitch(halves[bar * 2 + beat // 8][0])
                key = (root + offset, length)
                if key not in cache:
                    cache[key] = bass_note(root + offset, length, 2400.0)
                mixer.add("bass", step + beat, cache[key], 0.85 if offset else 1.0)
            if name == "riff" and bar == first + count - 1 or name == "break" and bar - first < 4:
                continue
            here = pitch(halves[bar * 2 + 1][0])
            if follow == here:
                walk = here + 12
            elif follow < here:
                walk = follow + 2
            else:
                walk = follow - (1 if (follow - 1) % 12 in (1, 6, 9, 11) else 2)
            mixer.add("bass", step + 14, bass_note(walk, 2, 2000.0), 0.9)


def play_chords(mixer, halves):
    """The pad, the stabs between the beats and the arpeggio."""
    pads, stabs, plucks = {}, {}, {}
    pattern = (0, 2, 1, 3, 2, 4, 3, 1, 5, 3, 4, 2, 3, 1, 2, 4)
    for name, first, count in SECTIONS:
        for bar in range(first, first + count):
            step = bar * 16
            whole = halves[bar * 2] == halves[bar * 2 + 1]
            for half in range(1 if whole else 2):
                length = 16 if whole else 8
                bright = 1500.0 if name == "break" else 2300.0 if name in ("bridge", "hook-high") else 1700.0
                key = (halves[bar * 2 + half][1], length, bright)
                if key not in pads:
                    pads[key] = pad_chord([pitch(note) for note in key[0].split()], length, bright)
                left, right = pads[key]
                gain = 1.2 if name == "break" else 1.0
                mixer.add("pad", step + half * 8, left, gain, -0.8)
                mixer.add("pad", step + half * 8, right, gain, 0.8)
            hits = (2, 6, 10, 14) if name in ("bridge", "hook-high") else (0, 3, 6, 12) if name in (
                "intro", "riff") else () if name == "break" else (3, 6, 11, 14)
            for beat in hits:
                if name == "riff" and bar == first + count - 1 and beat > 8:
                    continue
                for number, note in enumerate(halves[bar * 2 + beat // 8][1].split()):
                    if note not in stabs:
                        stabs[note] = pluck(pitch(note), 2, 3000.0, 9.0)
                    mixer.add("stabs", step + beat, stabs[note], 0.9, 0.35 - number * 0.06)
            if name in ("hook", "riff"):
                continue
            for beat in range(16):
                notes = [pitch(note) + 12 for note in halves[bar * 2 + beat // 8][1].split()]
                note = (notes + [notes[0] + 12, notes[1] + 12])[pattern[beat]]
                climb = (bar - first) * 380.0 if name == "break" else 1500.0
                key = (note, climb)
                if key not in plucks:
                    plucks[key] = pluck(note, 1, 1100.0 + climb, 14.0)
                mixer.add("arpeggio", step + beat, plucks[key], 1.0 if beat % 4 == 0 else 0.72,
                          0.55 * math.sin(math.tau * (bar * 16 + beat) / 24.0))


def play_lead(mixer, halves):
    """The melodies, a second voice on the notes of the chord below them in the last hook and the bridge."""
    def under(step, note):
        voices = [pitch(name) + octave for name in halves[(step % (BARS * 16)) // 8][1].split()
                  for octave in (0, 12, 24)]
        return max(voice for voice in voices if voice <= note - 3)

    for first, bars, voice, second in ((0, RIFF_ONE, 2600.0, 0.55), (4, HOOK_ONE, 4200.0, 0.0),
                                       (12, HOOK_TWO, 4600.0, 0.0), (20, LIFT, 4800.0, 0.38),
                                       (28, HOOK_THREE, 5200.0, 0.48), (36, RIFF_TWO, 3000.0, 0.6)):
        before = None
        for step, length, note in melody(first, bars):
            mixer.add("lead", step, lead_note(note, length, before, voice), 0.85 if voice < 3500.0 else 1.0, -0.04)
            if second:
                mixer.add("second", step, lead_note(under(step, note), length, None, voice * 0.7), second, 0.3)
            before = note
    for step, length, note in melody(40, CALM):
        mixer.add("chime", step, chime(note, length), 1.0, 0.0)
        mixer.add("chime", step, chime(note - 12, length), 0.35, 0.3)


def play_riser(mixer):
    """Air climbing during the last two bars, cut by the crash of the first one."""
    moments = steps(32)
    share = moments / moments[-1]
    out = np.zeros(len(moments))
    for index, band in enumerate(np.geomspace(500.0, 9000.0, 14)):
        center = 500.0 * 18.0 ** share
        out += noise(len(moments), band * 0.8, band * 1.25, 70 + index, MUSIC_RATE) * np.exp(
            -(np.log2(band / center) / 0.9) ** 2)
    mixer.add("riser", (BARS - 2) * 16, out * share ** 2 * np.minimum(1.0, (moments[-1] - moments) / 0.02))


def echo(track, delay, feedback, count=5):
    """Echoes that bounce between the two sides, on the circle, a little darker each time."""
    out = np.zeros_like(track)
    heard = track
    for _ in range(count):
        heard = np.roll(heard[::-1], delay, axis=1) * feedback
        heard = 0.14 * np.roll(heard, 1, axis=1) + 0.72 * heard + 0.14 * np.roll(heard, -1, axis=1)
        out += heard
    return out


def reverb(track, seconds):
    """A small bright hall: the track convolved, on the circle, with a decaying noise, one for each side."""
    moments = times(seconds, MUSIC_RATE)
    out = np.zeros_like(track)
    for side in range(2):
        answer = np.zeros(TOTAL)
        answer[300:300 + len(moments)] = noise(len(moments), 350.0, 6500.0, 80 + side, MUSIC_RATE, 1.0) * np.exp(
            -moments * 6.9 / seconds)
        answer /= np.sqrt(np.sum(answer ** 2))
        out[side] = np.fft.irfft(np.fft.rfft(track[side]) * np.fft.rfft(answer), TOTAL)
    return out


def ducking(kicks, depth):
    """The gain of the held tracks: it dips at each kick and comes back within a beat."""
    moments = steps(4)
    dip = depth * np.exp(-((moments / 0.13) ** 2)) * np.minimum(1.0, moments / 0.004)
    gain = np.zeros(TOTAL)
    for step in kicks:
        index = (step * STEP + np.arange(len(dip))) % TOTAL
        gain[index] = np.maximum(gain[index], dip)
    return 1.0 - gain


LEVELS = {"drums": 0.50, "bass": 0.18, "pad": 0.027, "stabs": 0.085, "arpeggio": 0.080, "lead": 0.150, "second": 0.13,
          "chime": 0.14, "riser": 0.05}


def tracks():
    """Every track at its level, effects included."""
    mixer = Mixer()
    kicks = []
    halves = bar_chords()
    play_drums(mixer, kicks)
    play_bass(mixer, halves)
    play_chords(mixer, halves)
    play_lead(mixer, halves)
    play_riser(mixer)
    out = {name: track * LEVELS[name] for name, track in mixer.tracks.items()}
    duck = ducking(kicks, 0.6)
    out["pad"] *= duck
    out["arpeggio"] *= 1.0 - 0.5 * (1.0 - duck)
    out["bass"] *= 1.0 - 0.55 * (1.0 - duck)
    out["echo"] = echo(0.34 * out["lead"] + 0.42 * out["chime"] + 0.30 * out["arpeggio"], 3 * STEP, 0.62)
    out["hall"] = reverb(0.14 * out["lead"] + 0.14 * out["second"] + 0.30 * out["chime"] + 0.25 * out["stabs"]
                         + 0.10 * out["pad"] + 0.055 * out["drums"] + 0.15 * out["arpeggio"], 1.3)
    return out


def master(mixed):
    """The last stage: nothing under 32 Hz, a soft limiter, the peak just under the maximum, and the start of the loop
    moved back to the zero crossing just before the first kick."""
    bins = np.fft.rfftfreq(TOTAL, 1.0 / MUSIC_RATE)
    bins[0] = 1e-9
    gain = 1.0 / np.sqrt(1.0 + (32.0 / bins) ** 6)
    mixed = np.fft.irfft(np.fft.rfft(mixed) * gain, TOTAL)
    mixed = np.tanh(mixed * 0.95)
    window = np.abs(mixed[:, -200:]).sum(axis=0) + np.abs(np.diff(mixed[:, -201:], axis=1)).sum(axis=0)
    mixed = np.roll(mixed, 200 - int(np.argmin(window)), axis=1)
    return mixed / np.max(np.abs(mixed)) * 0.70


def music():
    """Renders the tune and encodes it, through a temporary WAV file."""
    source = os.path.join(SOUNDS, "music-source.wav")
    write_wav(source, master(sum(tracks().values())), MUSIC_RATE)
    try:
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", source, "-map_metadata", "-1", "-c:a", "libvorbis",
                        "-q:a", "3", "-fflags", "+bitexact", "-flags:a", "+bitexact", "-serial_offset", "454",
                        os.path.join(SOUNDS, "music.ogg")], check=True)
    finally:
        os.remove(source)


# --- Provenance -------------------------------------------------------------------------------------------------------

def provenance():
    entry = {
        "format": "lionengine.provenance",
        "version": 1,
        "source": "generated",
        "author": "LionEngine project",
        "license": "GPL-3.0-or-later",
        "tool": "Python 3 with numpy 2.5.3, and ffmpeg 6.1.1 with libvorbis for music.ogg: "
                "lionengine-showcase/src/assets/coast_audio.py, deterministic (fixed seeds)",
        "model": "none: composed and synthesized by the script, no generative audio model, no third-party material; "
                 "the script itself was written with an AI coding agent",
        "date": "2026-12-21",
        "comment": "Sound effects and music of the Copper Coast showcase game (ADR-0455). The tune, in D mixolydian, "
                   "is written as tables of chords and notes in the script; run the script again to regenerate "
                   "everything.",
    }
    with open(os.path.join(SOUNDS, "provenance.json"), "w", encoding="utf-8", newline="\n") as out:
        out.write(json.dumps(entry, indent=2) + "\n")


def main():
    os.makedirs(SOUNDS, exist_ok=True)
    effects()
    music()
    provenance()


if __name__ == "__main__":
    main()
