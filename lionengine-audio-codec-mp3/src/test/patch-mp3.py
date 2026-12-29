#!/usr/bin/env python3
"""Changes the frames of an MP3 file to use what no encoder at hand writes, for the tests of lionengine-audio-codec-mp3.

Usage: patch-mp3.py intensity|mixed <input.mp3> <output.mp3>

intensity: every frame is a joint stereo of middle, side and intensity.
mixed: every granule of short blocks of MPEG-1 whose low bands have no scale factor becomes a mixed
one, whose data has the same size.
The sound changes, but the file stays valid: its reference is what ffmpeg decodes from it.
"""
import sys

BITRATES_1 = [0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320]
BITRATES_2 = [0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160]
RATES = [44_100, 48_000, 32_000]


def patch_mixed(data, frame):
    """Sets the flag of the mixed blocks in the side information of the granules of short blocks.

    The size of the scale factors is the same in both when the first part, whose count differs, has 0 bits: the fields 0
    to 3. Returns the granules changed.
    """
    changed = 0
    mono = data[frame + 3] >> 6 == 3
    channels = 1 if mono else 2
    side = (frame + 4) * 8 + 9 + (5 if mono else 3) + 4 * channels
    for granule in range(2 * channels):
        sizes = side + granule * 59 + 12 + 9 + 8
        bits = [data[(sizes + i) >> 3] >> (7 - (sizes + i & 7)) & 1 for i in range(7)]
        if bits[:2] == [0, 0] and bits[4:] == [1, 1, 0]:
            data[(sizes + 7) >> 3] |= 1 << (7 - (sizes + 7 & 7))
            changed += 1
    return changed


def main(mode, source, target):
    """Changes every frame but the first one, the header of the encoder."""
    with open(source, "rb") as file:
        data = bytearray(file.read())
    frame = 0
    first = True
    changed = 0
    while frame + 4 <= len(data):
        version = data[frame + 1] >> 3 & 3
        mpeg1 = version == 3
        rate = RATES[data[frame + 2] >> 2 & 3] >> {3: 0, 2: 1, 0: 2}[version]
        bitrate = (BITRATES_1 if mpeg1 else BITRATES_2)[data[frame + 2] >> 4]
        if not first and mode == "intensity":
            data[frame + 3] = data[frame + 3] & 0x0F | 0x70
            changed += 1
        elif not first and mpeg1:
            changed += patch_mixed(data, frame)
        first = False
        frame += (144_000 if mpeg1 else 72_000) * bitrate // rate + (data[frame + 2] >> 1 & 1)
    if changed == 0:
        raise SystemExit("Nothing to change in " + source)
    print(target, "changed", changed)
    with open(target, "wb") as file:
        file.write(data)


if __name__ == "__main__":
    main(*sys.argv[1:])
