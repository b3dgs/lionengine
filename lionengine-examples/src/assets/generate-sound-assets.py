#!/usr/bin/env python3
"""Writes the sounds of the example SoundCheck (ADR-0126): a chime effect as PCM WAV and a looping music as OGG Vorbis.

Usage (from the repository root): python3 -I lionengine-examples/src/assets/generate-sound-assets.py

Deterministic: the same files on every run with the same encoder. The chime is written by this script; the music is
synthesized by this script as PCM, then encoded by FFmpeg with libvorbis (6.1.1 and 1.3.7 used), whose output is the
same for the same input and version. The files are packaged with the classes of lionengine-examples for the desktop
example, and copied into the assets of android/examples by its task sharedAssets for the Android example.
"""
import math
import os
import struct
import subprocess
import sys
import tempfile
import wave

OUTPUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "main", "resources", "com", "b3dgs",
                      "lionengine", "examples", "audio", "sounds")
# Chime: 22,050 Hz mono, 0.4 s, two partials of E6 and B6 with an exponential decay and a 2 ms attack.
CHIME_RATE = 22050
CHIME_SECONDS = 0.4
CHIME_PARTIALS = ((1318.51, 0.6), (1975.53, 0.3))
CHIME_DECAY = 9.0
# Music: 22,050 Hz mono, 16 beats at 120 beats per minute, 8 s, an exact loop: a C major arpeggio over a bass line.
MUSIC_RATE = 22050
BEAT_SECONDS = 0.5
MELODY = (523.25, 659.26, 783.99, 659.26, 587.33, 698.46, 880.00, 698.46,
          523.25, 659.26, 783.99, 1046.50, 783.99, 659.26, 587.33, 493.88)
BASS = (130.81, 130.81, 174.61, 174.61, 130.81, 130.81, 196.00, 196.00)
NOTE_DECAY = 5.0
FADE_SECONDS = 0.005
AMPLITUDE = 12000


def envelope(time, length, decay):
    """Attack and release of a few milliseconds, exponential decay between, so that the notes do not click."""
    attack = min(1.0, time / FADE_SECONDS)
    release = min(1.0, (length - time) / FADE_SECONDS)
    return attack * release * math.exp(-decay * time)


def write_wav(path, rate, samples):
    with wave.open(path, "wb") as output:
        output.setnchannels(1)
        output.setsampwidth(2)
        output.setframerate(rate)
        output.writeframes(b"".join(struct.pack("<h", max(-32768, min(32767, round(s)))) for s in samples))


def chime():
    frames = round(CHIME_RATE * CHIME_SECONDS)
    samples = []
    for i in range(frames):
        time = i / CHIME_RATE
        value = sum(level * math.sin(2.0 * math.pi * frequency * time) for frequency, level in CHIME_PARTIALS)
        samples.append(AMPLITUDE * envelope(time, CHIME_SECONDS, CHIME_DECAY) * value)
    return samples


def music():
    beat = round(MUSIC_RATE * BEAT_SECONDS)
    samples = []
    for index, note in enumerate(MELODY):
        bass = BASS[index // 2]
        for i in range(beat):
            time = i / MUSIC_RATE
            melody = 0.5 * math.sin(2.0 * math.pi * note * time) * envelope(time, BEAT_SECONDS, NOTE_DECAY)
            low = 0.35 * math.sin(2.0 * math.pi * bass * (time + (index % 2) * BEAT_SECONDS))
            samples.append(AMPLITUDE * (melody + low * envelope(time + (index % 2) * BEAT_SECONDS, 2.0 * BEAT_SECONDS,
                                                                  1.0)))
    return samples


def main():
    os.makedirs(OUTPUT, exist_ok=True)
    write_wav(os.path.join(OUTPUT, "chime.wav"), CHIME_RATE, chime())
    with tempfile.TemporaryDirectory() as folder:
        source = os.path.join(folder, "music.wav")
        write_wav(source, MUSIC_RATE, music())
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", source, "-map_metadata", "-1", "-fflags", "+bitexact",
                        "-flags:a", "+bitexact", "-c:a", "libvorbis", "-q:a", "2",
                        os.path.join(OUTPUT, "music.ogg")], check=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
