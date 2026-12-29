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

import java.nio.charset.StandardCharsets;

/**
 * Header that an encoder writes in the place of the first frame: the number of frames of the file, and the silence that
 * the encoder added before and after the sound (the tags {@code Xing} and {@code Info}, with the extension of LAME).
 */
final class EncoderHeader
{
    /** No frame count. */
    static final int UNKNOWN = -1;

    /** Names of the header: variable bitrate, then constant one. */
    private static final byte[][] NAMES =
    {
        ascii("Xing"), ascii("Info")
    };
    /** Names of the encoders whose header gives the silence at the place of LAME. */
    private static final byte[][] ENCODERS =
    {
        ascii("LAME"), ascii("Lavf"), ascii("Lavc")
    };
    /** Name of the header of the encoder of Fraunhofer. */
    private static final byte[] VBRI = ascii("VBRI");
    /** Bytes between the header of the frame and the name of the header of Fraunhofer. */
    private static final int VBRI_OFFSET = 32;
    /** Bytes of the names and of the numbers. */
    private static final int WORD = 4;
    /** Bytes that each flag of the header announces: frame count, size, seek table, quality. */
    private static final int[] FIELDS =
    {
        WORD, WORD, 100, WORD
    };
    /** Bytes between the name of the encoder and the silence. */
    private static final int SILENCE_OFFSET = 21;
    /** Bytes of the silence. */
    private static final int SILENCE = 3;
    /** Bits of each length of the silence. */
    private static final int SILENCE_BITS = 12;
    /** Mask of a length of the silence. */
    private static final int SILENCE_MASK = 0xFFF;
    /** Bits of a byte. */
    private static final int BYTE = 8;
    /** Mask of an unsigned byte. */
    private static final int UNSIGNED = 0xFF;
    /** Frames of sound by which any decoder is late: 528 of the filters and one. */
    private static final int DECODER_DELAY = 529;

    /**
     * Returns the bytes of a name.
     *
     * @param name The name.
     * @return The bytes.
     */
    private static byte[] ascii(String name)
    {
        return name.getBytes(StandardCharsets.US_ASCII);
    }

    /**
     * Tells whether data has a name.
     *
     * @param data The data.
     * @param offset The index of the name.
     * @param end The index after the data.
     * @param names The names.
     * @return {@code true} if one of the names is there.
     */
    private static boolean hasName(byte[] data, int offset, int end, byte[]... names)
    {
        boolean found = false;
        for (final byte[] name : names)
        {
            boolean equal = offset + name.length <= end;
            for (int i = 0; equal && i < name.length; i++)
            {
                equal = data[offset + i] == name[i];
            }
            found |= equal;
        }
        return found;
    }

    /**
     * Reads a number.
     *
     * @param data The data.
     * @param offset The index of its first byte.
     * @param bytes The number of bytes.
     * @return The number.
     */
    private static int number(byte[] data, int offset, int bytes)
    {
        int number = 0;
        for (int i = 0; i < bytes; i++)
        {
            number = number << BYTE | data[offset + i] & UNSIGNED;
        }
        return number;
    }

    /** {@code true} if the first frame is a header, without sound. */
    private final boolean present;
    /** The number of frames of data after the header. */
    private int frames = UNKNOWN;
    /** The frames of sound to skip at the start. */
    private int skipped;
    /** The frames of sound of the whole file. */
    private long length = UNKNOWN;

    /**
     * Reads the header, if the frame holds one.
     *
     * @param header The header of the first frame.
     * @param data The data holding the frame.
     * @param offset The index of the frame.
     */
    EncoderHeader(FrameHeader header, byte[] data, int offset)
    {
        super();

        final int end = offset + header.getLength();
        final int name = offset + FrameHeader.SIZE + header.getSideLength();
        final boolean info = hasName(data, name, end - WORD, NAMES);
        present = info || hasName(data, offset + FrameHeader.SIZE + VBRI_OFFSET, end, VBRI);
        if (info)
        {
            readInfo(header, data, name + WORD, end);
        }
    }

    /**
     * Reads the fields of the header.
     *
     * @param header The header of the first frame.
     * @param data The data.
     * @param offset The index of the flags.
     * @param end The index after the frame.
     */
    private void readInfo(FrameHeader header, byte[] data, int offset, int end)
    {
        final int flags = number(data, offset, WORD);
        int index = offset + WORD;
        if ((flags & 1) != 0 && index + WORD <= end)
        {
            frames = Math.max(UNKNOWN, number(data, index, WORD));
        }
        for (int i = 0; i < FIELDS.length; i++)
        {
            index += (flags >> i & 1) * FIELDS[i];
        }
        if (frames > 0 && index + SILENCE_OFFSET + SILENCE <= end && hasName(data, index, end, ENCODERS))
        {
            final int silence = number(data, index + SILENCE_OFFSET, SILENCE);
            final int before = silence >> SILENCE_BITS;
            final long sound = (long) frames * header.getGranules() * FrameHeader.GRANULE - before
                               - (silence & SILENCE_MASK);
            if (sound > 0)
            {
                skipped = before + DECODER_DELAY;
                length = sound;
            }
        }
    }

    /**
     * Tells whether the first frame is a header, without sound.
     *
     * @return {@code true} if so.
     */
    boolean isPresent()
    {
        return present;
    }

    /**
     * Returns the number of frames of data after the header.
     *
     * @return The count, {@link #UNKNOWN} if not told.
     */
    int getFrames()
    {
        return frames;
    }

    /**
     * Returns the frames of sound to skip at the start.
     *
     * @return The count.
     */
    int getSkipped()
    {
        return skipped;
    }

    /**
     * Returns the length of the sound.
     *
     * @return The frames of sound, {@link #UNKNOWN} if not told.
     */
    long getLength()
    {
        return length;
    }
}
