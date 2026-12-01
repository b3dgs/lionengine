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

/**
 * Decompressor of the LZW data of a GIF image into palette indexes (ADR-0120).
 *
 * <p>
 * Variable-length codes, least significant bit first, read across the data sub-blocks: the code size starts one bit
 * above the minimum code size, grows by one bit when the next code to assign needs it, up to 12 bits; the clear code
 * resets the table and the code size; once the table holds 4,096 entries, codes are read at 12 bits without new
 * entries until the next clear code (deferred clear). The decompression stops as soon as every index of the image is
 * known: the rest of the data is not read.
 * </p>
 *
 * <p>
 * Rejected with an {@link ImageDecodingException}: a code above the next code to assign, a first code after a clear
 * code that is not a palette index, and data that ends (end code or empty sub-block) before every index is known. Not
 * thread-safe: one per decoding.
 * </p>
 */
final class GifLzw
{
    /** Largest number of codes of the table. */
    static final int MAX_CODES = 4096;
    /** Largest code size in bits. */
    static final int MAX_CODE_SIZE = 12;
    /** Error message of data that ends before the image is complete. */
    private static final String ERROR_SHORT = "GIF image data ends before the image is complete";
    /** Error message of an invalid code. */
    private static final String ERROR_CODE = "GIF image data has an invalid code: ";
    /** No previous code, after a clear code. */
    private static final int NONE = -1;
    /** Bits of a byte. */
    private static final int BITS = 8;

    /** Reader of the sub-blocks. */
    private final GifReader reader;
    /** Minimum code size in bits. */
    private final int minCodeSize;
    /** Clear code. */
    private final int clear;
    /** Prefix code of each table entry. */
    private final short[] prefix = new short[MAX_CODES];
    /** Last index of each table entry. */
    private final byte[] suffix = new byte[MAX_CODES];
    /** First index of each table entry. */
    private final byte[] first = new byte[MAX_CODES];
    /** Indexes of one entry, from its last to its first. */
    private final byte[] stack = new byte[MAX_CODES];
    /** Bytes left in the current sub-block. */
    private int blockLeft;
    /** Bits read and not used yet, least significant first. */
    private int pending;
    /** Number of bits in {@link #pending}. */
    private int bitCount;
    /** Current code size in bits. */
    private int codeSize;
    /** Next code to assign. */
    private int next;
    /** Previous code, {@link #NONE} after a clear code. */
    private int previous;
    /** Number of indexes written. */
    private int written;

    /**
     * Creates the decompressor of one image.
     *
     * @param reader The reader, at the first sub-block of the image data.
     * @param minCodeSize The minimum code size, in {@code [2, 8]}.
     */
    GifLzw(GifReader reader, int minCodeSize)
    {
        super();

        this.reader = reader;
        this.minCodeSize = minCodeSize;
        clear = 1 << minCodeSize;
        for (int code = 0; code < clear; code++)
        {
            suffix[code] = (byte) code;
            first[code] = (byte) code;
        }
        reset();
    }

    /**
     * Checks that a code is not above a bound.
     *
     * @param code The code.
     * @param bound The largest valid code.
     * @throws ImageDecodingException If the code is above the bound.
     */
    private static void checkCode(int code, int bound)
    {
        if (code > bound)
        {
            throw new ImageDecodingException(ERROR_CODE + code);
        }
    }

    /**
     * Decompresses the indexes of the image.
     *
     * @param indexes The indexes, in the order of the data, filled completely.
     * @throws IOException If reading fails.
     * @throws ImageDecodingException If the data is invalid or ends before the image is complete.
     */
    void decode(byte[] indexes) throws IOException
    {
        final int end = clear + 1;
        while (written < indexes.length)
        {
            final int code = readCode();
            if (code == clear)
            {
                reset();
            }
            else if (code == end || code == NONE)
            {
                throw new ImageDecodingException(ERROR_SHORT);
            }
            else if (previous == NONE)
            {
                checkCode(code, clear - 1);
                indexes[written] = (byte) code;
                written++;
                previous = code;
            }
            else
            {
                entry(code, indexes);
            }
        }
    }

    /**
     * Resets the table and the code size, at the start and at each clear code.
     */
    private void reset()
    {
        codeSize = minCodeSize + 1;
        next = clear + 2;
        previous = NONE;
    }

    /**
     * Writes the indexes of a code that follows another one, and adds the new entry to the table.
     *
     * @param code The code, at most the next code to assign.
     * @param indexes The indexes of the image.
     * @throws ImageDecodingException If the code is above the next code to assign.
     */
    private void entry(int code, byte[] indexes)
    {
        checkCode(code, next);
        // The next code itself is the previous entry followed by its own first index.
        final int known = code < next ? code : previous;
        write(known, indexes);
        final byte head = first[known];
        if (code == next && written < indexes.length)
        {
            indexes[written] = head;
            written++;
        }
        add(head);
        previous = code;
    }

    /**
     * Adds the entry made of the previous one and an index, unless the table is full, and grows the code size when the
     * next code needs one more bit.
     *
     * @param head The first index of the current entry, the last one of the new entry.
     */
    private void add(byte head)
    {
        if (next < MAX_CODES)
        {
            prefix[next] = (short) previous;
            suffix[next] = head;
            first[next] = first[previous];
            next++;
            if (next == 1 << codeSize && codeSize < MAX_CODE_SIZE)
            {
                codeSize++;
            }
        }
    }

    /**
     * Writes the indexes of an entry; the indexes beyond the image are dropped.
     *
     * @param code The code of the entry.
     * @param indexes The indexes of the image.
     */
    private void write(int code, byte[] indexes)
    {
        int count = 0;
        int current = code;
        while (current > clear)
        {
            stack[count] = suffix[current];
            count++;
            current = prefix[current];
        }
        stack[count] = suffix[current];
        count++;
        while (count > 0 && written < indexes.length)
        {
            count--;
            indexes[written] = stack[count];
            written++;
        }
    }

    /**
     * Reads one code of the current code size.
     *
     * @return The code, or {@link #NONE} if the data ended (empty sub-block).
     * @throws IOException If reading fails.
     * @throws ImageDecodingException If the stream ends.
     */
    private int readCode() throws IOException
    {
        while (bitCount < codeSize)
        {
            if (blockLeft == 0)
            {
                blockLeft = reader.readByte();
                if (blockLeft == 0)
                {
                    return NONE;
                }
            }
            pending |= reader.readByte() << bitCount;
            bitCount += BITS;
            blockLeft--;
        }
        final int code = pending & (1 << codeSize) - 1;
        pending >>>= codeSize;
        bitCount -= codeSize;
        return code;
    }
}
