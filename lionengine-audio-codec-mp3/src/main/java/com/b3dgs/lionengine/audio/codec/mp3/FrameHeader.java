/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.audio.codec.mp3;

import com.b3dgs.lionengine.audio.PcmFormat;

/**
 * Header of a Layer III frame, four bytes read again for each frame.
 */
final class FrameHeader
{
    /** Bytes of a header. */
    static final int SIZE = 4;
    /** Largest frame, in bytes: 320 kbit/s at 32,000 Hz with its padding, more than any other rate gives. */
    static final int MAX_FRAME = 1_441;
    /** Values of a granule, for a channel. */
    static final int GRANULE = 576;

    /** First byte of a header. */
    private static final int SYNC = 0xFF;
    /** Mask of the bits of the second byte that every MPEG audio header has. */
    private static final int SYNC_MASK = 0xE0;
    /** Shift of the version in the second byte. */
    private static final int VERSION_SHIFT = 3;
    /** Mask of a field of two bits. */
    private static final int TWO_BITS = 3;
    /** Version field of MPEG-1. */
    private static final int MPEG_1 = 3;
    /** Version field that no version has. */
    private static final int VERSION_RESERVED = 1;
    /** Layer field of the Layer III. */
    private static final int LAYER_3 = 1;
    /** Index of the third byte: bitrate, sample rate, padding. */
    private static final int THIRD = 2;
    /** Index of the fourth byte: channels. */
    private static final int FOURTH = 3;
    /** Shift of the bitrate. */
    private static final int BITRATE_SHIFT = 4;
    /** Mask of the bitrate, once shifted. */
    private static final int BITRATE_MASK = 15;
    /** Shift of the sample rate. */
    private static final int RATE_SHIFT = 2;
    /** Rate field that no rate has. */
    private static final int RATE_RESERVED = 3;
    /** Shift of the channel mode. */
    private static final int MODE_SHIFT = 6;
    /** Channel mode of joint stereo. */
    private static final int JOINT_STEREO = 1;
    /** Channel mode of mono. */
    private static final int MONO = 3;
    /** Bit of the middle and side stereo. */
    private static final int MIDDLE_SIDE = 0x20;
    /** Bit of the intensity stereo. */
    private static final int INTENSITY = 0x10;
    /** Bytes of the checksum. */
    private static final int CHECKSUM = 2;
    /** Rates of MPEG-1, halved for each later version, in Hz. */
    private static final int[] RATES =
    {
        44_100, 48_000, 32_000
    };
    /** Bitrates of MPEG-1, in kbit/s; the first is the free bitrate. */
    private static final int[] BITRATES_1 =
    {
        0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320
    };
    /** Bitrates of MPEG-2 and 2.5, in kbit/s; the first is the free bitrate. */
    private static final int[] BITRATES_2 =
    {
        0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160
    };
    /** Bytes of a granule for 1 kbit/s at 1 Hz: 576 values, 1,000 bits, 8 bits a byte. */
    private static final int GRANULE_BYTES = 72_000;
    /** Bytes of the side information of MPEG-1, mono then stereo. */
    private static final int[] SIDE_1 =
    {
        17, 32
    };
    /** Bytes of the side information of MPEG-2 and 2.5, mono then stereo. */
    private static final int[] SIDE_2 =
    {
        9, 17
    };

    /** The version field. */
    private int version;
    /** The index of the sample rate in its version. */
    private int rate;
    /** The bitrate, in kbit/s, {@code 0} for a free one. */
    private int bitrate;
    /** The padding, in bytes. */
    private int padding;
    /** The checksum size, in bytes. */
    private int checksumSize;
    /** The channel count. */
    private int channels;
    /** The middle and side stereo. */
    private boolean middleSide;
    /** The intensity stereo. */
    private boolean intensityStereo;

    /**
     * Creates a header not read yet.
     */
    FrameHeader()
    {
        super();
    }

    /**
     * Reads a header, and keeps the previous one if the bytes are not a header of the Layer III.
     *
     * @param data The data.
     * @param offset The index of its first byte.
     * @return {@code true} if read.
     */
    boolean read(byte[] data, int offset)
    {
        final int second = data[offset + 1];
        final int third = data[offset + THIRD];
        final boolean sync = (data[offset] & SYNC) == SYNC && (second & SYNC_MASK) == SYNC_MASK;
        final boolean layer = (second >> 1 & TWO_BITS) == LAYER_3
                              && (second >> VERSION_SHIFT & TWO_BITS) != VERSION_RESERVED;
        final boolean rates = (third >> RATE_SHIFT & TWO_BITS) != RATE_RESERVED
                              && (third >> BITRATE_SHIFT & BITRATE_MASK) != BITRATE_MASK;
        final boolean valid = sync && layer && rates;
        if (valid)
        {
            version = second >> VERSION_SHIFT & TWO_BITS;
            checksumSize = (second & 1) == 0 ? CHECKSUM : 0;
            rate = third >> RATE_SHIFT & TWO_BITS;
            bitrate = (isMpeg1() ? BITRATES_1 : BITRATES_2)[third >> BITRATE_SHIFT & BITRATE_MASK];
            padding = third >> 1 & 1;
            readChannels(data[offset + FOURTH]);
        }
        return valid;
    }

    /**
     * Reads the channels.
     *
     * @param fourth The fourth byte.
     */
    private void readChannels(int fourth)
    {
        final int mode = fourth >> MODE_SHIFT & TWO_BITS;
        channels = mode == MONO ? PcmFormat.MONO : PcmFormat.STEREO;
        middleSide = mode == JOINT_STEREO && (fourth & MIDDLE_SIDE) != 0;
        intensityStereo = mode == JOINT_STEREO && (fourth & INTENSITY) != 0;
    }

    /**
     * Tells whether the version is MPEG-1, whose frames have two granules.
     *
     * @return {@code true} for MPEG-1, {@code false} for MPEG-2 and 2.5.
     */
    boolean isMpeg1()
    {
        return version == MPEG_1;
    }

    /**
     * Returns the granules of a frame.
     *
     * @return 2 for MPEG-1, else 1.
     */
    int getGranules()
    {
        return isMpeg1() ? 2 : 1;
    }

    /**
     * Returns the sample rate.
     *
     * @return The rate, in Hz.
     */
    int getSampleRate()
    {
        final int shift;
        if (isMpeg1())
        {
            shift = 0;
        }
        else
        {
            shift = version == 0 ? 2 : 1;
        }
        return RATES[rate] >> shift;
    }

    /**
     * Tells whether the bitrate is free, the size of the frame then not known.
     *
     * @return {@code true} if free.
     */
    boolean isFree()
    {
        return bitrate == 0;
    }

    /**
     * Returns the size of the frame.
     *
     * @return The size, header included, in bytes.
     */
    int getLength()
    {
        return GRANULE_BYTES * getGranules() * bitrate / getSampleRate() + padding;
    }

    /**
     * Returns the size of the checksum.
     *
     * @return The size, in bytes, {@code 0} for none.
     */
    int getChecksum()
    {
        return checksumSize;
    }

    /**
     * Returns the size of the side information.
     *
     * @return The size, in bytes.
     */
    int getSideLength()
    {
        return (isMpeg1() ? SIDE_1 : SIDE_2)[channels - 1];
    }

    /**
     * Returns the channel count.
     *
     * @return 1 or 2.
     */
    int getChannels()
    {
        return channels;
    }

    /**
     * Tells whether the channels are coded as their middle and side.
     *
     * @return {@code true} if so.
     */
    boolean isMiddleSide()
    {
        return middleSide;
    }

    /**
     * Tells whether the high frequencies are coded once with a direction.
     *
     * @return {@code true} if so.
     */
    boolean isIntensity()
    {
        return intensityStereo;
    }
}
