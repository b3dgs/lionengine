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
package com.b3dgs.lionengine.graphics;

import java.io.IOException;
import java.io.InputStream;

/**
 * Reader of the bytes of a GIF image: unsigned bytes, little-endian 16-bit values and the data sub-blocks (ADR-0120).
 *
 * <p>
 * The end of the stream inside an image is a truncated image, reported as an {@link ImageDecodingException}; a failure
 * of the stream itself is its {@link IOException}. The stream is read through a small buffer, so it may be read a few
 * bytes beyond the image, and it is not closed. Not thread-safe: one per decoding.
 * </p>
 */
final class GifReader
{
    /** Error message of a truncated image. */
    private static final String ERROR_TRUNCATED = "GIF truncated";
    /** Mask of a byte. */
    private static final int BYTE = 0xFF;
    /** Bits of a byte. */
    private static final int BITS = 8;
    /** Size of a read buffer. */
    private static final int BUFFER = 256;

    /** Source, not closed. */
    private final InputStream input;
    /** Buffered bytes. */
    private final byte[] bytes = new byte[BUFFER];
    /** Number of buffered bytes. */
    private int count;
    /** Position of the next buffered byte. */
    private int position;

    /**
     * Creates the reader.
     *
     * @param input The source, positioned at the first byte of the image.
     */
    GifReader(InputStream input)
    {
        super();

        this.input = input;
    }

    /**
     * Reads one unsigned byte.
     *
     * @return The byte, in {@code [0, 255]}.
     * @throws IOException If reading fails.
     * @throws ImageDecodingException If the stream ends.
     */
    int readByte() throws IOException
    {
        if (position == count)
        {
            fill();
        }
        final int value = bytes[position] & BYTE;
        position++;
        return value;
    }

    /**
     * Reads an unsigned little-endian 16-bit value.
     *
     * @return The value, in {@code [0, 65535]}.
     * @throws IOException If reading fails.
     * @throws ImageDecodingException If the stream ends.
     */
    int readShort() throws IOException
    {
        final int low = readByte();
        return low | readByte() << BITS;
    }

    /**
     * Skips data sub-blocks up to their terminator, the empty block, included.
     *
     * @throws IOException If reading fails.
     * @throws ImageDecodingException If the stream ends.
     */
    void skipSubBlocks() throws IOException
    {
        int size = readByte();
        while (size > 0)
        {
            for (int i = 0; i < size; i++)
            {
                readByte();
            }
            size = readByte();
        }
    }

    /**
     * Fills the buffer with at least one byte.
     *
     * @throws IOException If reading fails.
     * @throws ImageDecodingException If the stream ends.
     */
    private void fill() throws IOException
    {
        final int read = input.read(bytes, 0, BUFFER);
        if (read < 0)
        {
            throw new ImageDecodingException(ERROR_TRUNCATED);
        }
        count = read;
        position = 0;
    }
}
