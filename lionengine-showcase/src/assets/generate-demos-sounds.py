#!/usr/bin/env python3
"""Writes the sounds of the technical demos of the showcase (ADR-0642): a bell and a motor.

Usage: python3 lionengine-showcase/src/assets/generate-demos-sounds.py (Python 3, no other library).

Writes into lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/demos/sounds/: *.wav and
provenance.json. Deterministic: two runs write the same files.
"""
import array
import json
import math
import os
import sys
import wave

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.normpath(os.path.join(HERE, "..", "main", "resources", "com", "b3dgs", "lionengine", "showcase", "demos",
                                    "sounds"))
RATE = 22050
PEAK = 0.7

PROVENANCE = {
    "format": "lionengine.provenance",
    "version": 1,
    "source": "generated",
    "author": "LionEngine project",
    "license": "GPL-3.0-or-later",
    "tool": "Python 3: lionengine-showcase/src/assets/generate-demos-sounds.py, deterministic",
    "model": "none: synthesized by the script, no generative audio model, no third-party material; the script itself "
             "was written with an AI coding agent",
    "date": "2027-01-02",
    "comment": "Sounds of the technical demos of the showcase, a bell and the loop of a motor. Run the script again to "
               "regenerate them.",
}


def save(name, samples):
    """Writes 16-bit mono samples, scaled to the peak."""
    top = max(abs(sample) for sample in samples)
    data = array.array("h", (round(sample / top * PEAK * 32767) for sample in samples))
    if sys.byteorder == "big":
        data.byteswap()
    with wave.open(os.path.join(OUT, name + ".wav"), "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(data.tobytes())


def bell():
    """A struck bar: a few partials, the high ones dying first."""
    seconds = 1.6
    partials = ((1.0, 1.0, 3.0), (2.0, 0.45, 4.5), (2.76, 0.35, 7.0), (5.4, 0.2, 12.0))
    samples = []
    for rank in range(round(seconds * RATE)):
        moment = rank / RATE
        value = sum(gain * math.sin(math.tau * 440.0 * ratio * moment) * math.exp(-fall * moment)
                    for ratio, gain, fall in partials)
        samples.append(value * min(1.0, moment / 0.002) * min(1.0, (seconds - moment) / 0.05))
    save("bell", samples)


def motor():
    """One second of a motor, a whole number of turns so that the loop has no seam."""
    turns = 55
    samples = []
    for rank in range(RATE):
        phase = rank / RATE * turns
        value = sum(math.sin(math.tau * phase * harmonic + harmonic * harmonic) / harmonic for harmonic in range(1, 12))
        shake = 1.0 + 0.25 * math.sin(math.tau * 11.0 * rank / RATE)
        samples.append(value * shake)
    save("motor", samples)


def main():
    """Writes every sound."""
    os.makedirs(OUT, exist_ok=True)
    bell()
    motor()
    with open(os.path.join(OUT, "provenance.json"), "w", encoding="utf-8", newline="\n") as stream:
        json.dump(PROVENANCE, stream, indent=2)
        stream.write("\n")


if __name__ == "__main__":
    main()
