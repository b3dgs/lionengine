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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

/**
 * Test of {@link GifLzw} on code streams packed by hand (ADR-0120): the code that is the next entry, the growth of the
 * code size, the full table without clear code, the clear code in the middle, and every rejection.
 */
final class GifLzwTest
{
    /** Clear code of a minimum code size of 2. */
    private static final int CLEAR = 4;
    /** End code of a minimum code size of 2. */
    private static final int END = 5;
    /** Code size after a clear code, for a minimum code size of 2. */
    private static final int SIZE = 3;

    /**
     * Packs codes least significant bit first into data sub-blocks, ended by an empty sub-block.
     *
     * @param sizes The size of each code in bits.
     * @param codes The codes.
     * @return The data.
     */
    private static byte[] data(int[] sizes, int... codes)
    {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        long bits = 0L;
        int count = 0;
        for (int i = 0; i < codes.length; i++)
        {
            bits |= (long) codes[i] << count;
            count += sizes[i];
            while (count >= 8)
            {
                bytes.write((int) (bits & 0xFF));
                bits >>>= 8;
                count -= 8;
            }
        }
        if (count > 0)
        {
            bytes.write((int) (bits & 0xFF));
        }
        final byte[] packed = bytes.toByteArray();
        final ByteArrayOutputStream blocks = new ByteArrayOutputStream();
        for (int offset = 0; offset < packed.length; offset += 255)
        {
            final int length = Math.min(255, packed.length - offset);
            blocks.write(length);
            blocks.write(packed, offset, length);
        }
        blocks.write(0);
        return blocks.toByteArray();
    }

    /**
     * Packs codes of one size.
     *
     * @param size The size of every code in bits.
     * @param codes The codes.
     * @return The data.
     */
    private static byte[] data(int size, int... codes)
    {
        final int[] sizes = new int[codes.length];
        Arrays.fill(sizes, size);
        return data(sizes, codes);
    }

    /**
     * Decompresses data.
     *
     * @param minCodeSize The minimum code size.
     * @param length The number of indexes.
     * @param data The data.
     * @return The indexes.
     * @throws IOException If reading fails.
     */
    private static int[] decode(int minCodeSize, int length, byte[] data) throws IOException
    {
        final byte[] indexes = new byte[length];
        new GifLzw(new GifReader(new ByteArrayInputStream(data)), minCodeSize).decode(indexes);
        final int[] values = new int[length];
        for (int i = 0; i < length; i++)
        {
            values[i] = indexes[i] & 0xFF;
        }
        return values;
    }

    /**
     * Asserts that data is refused with a decoding error whose message contains a text.
     *
     * @param length The number of indexes.
     * @param data The data.
     * @param message The text of the message.
     */
    private static void assertRefused(int length, byte[] data, String message)
    {
        final ImageDecodingException exception = assertThrows(ImageDecodingException.class,
                                                              () -> decode(2, length, data));
        assertTrue(exception.getMessage().contains(message), exception::getMessage);
    }

    /**
     * The code of the next entry is the previous entry followed by its own first index.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testNextEntry() throws IOException
    {
        assertArrayEquals(new int[]
        {
            0, 0, 0
        }, decode(2, 3, data(SIZE, CLEAR, 0, 6, END)));
    }

    /**
     * The code size grows by one bit once the next code needs it, and an entry gives its indexes.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testGrowth() throws IOException
    {
        // Codes 6 = (1, 2) and 7 = (2, 3) fill the 3-bit codes: the code after 3 has 4 bits.
        final byte[] data = data(new int[]
        {
            3, 3, 3, 3, 4, 4
        }, CLEAR, 1, 2, 3, 6, END);

        assertArrayEquals(new int[]
        {
            1, 2, 3, 1, 2
        }, decode(2, 5, data));
    }

    /**
     * A clear code in the middle resets the table and the code size.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testClearInTheMiddle() throws IOException
    {
        final byte[] data = data(new int[]
        {
            3, 3, 3, 3, 4, 3, 3
        }, CLEAR, 1, 2, 3, CLEAR, 0, END);

        assertArrayEquals(new int[]
        {
            1, 2, 3, 0
        }, decode(2, 4, data));
    }

    /**
     * Data may start without clear code, and the codes after the last index are not read.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testWithoutClearAndExtraCodes() throws IOException
    {
        assertArrayEquals(new int[]
        {
            1, 2
        }, decode(2, 2, data(SIZE, 1, 2, 3, 7, 7, END)));
    }

    /**
     * Once the table is full, codes stay at 12 bits and add nothing until a clear code (deferred clear), and the
     * entries still give their indexes.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testFullTable() throws IOException
    {
        final int clear = 256;
        // Literals 0, 1, 2... fill the entries 258 to 4095 (3,838 entries), then 10 literals at 12 bits add nothing.
        final int literals = 1 + (GifLzw.MAX_CODES - (clear + 2)) + 10;
        final int[] codes = new int[literals + 2];
        final int[] sizes = new int[codes.length];
        final int[] expected = new int[literals + 2];
        int size = 9;
        int next = clear + 2;
        for (int i = 0; i < literals; i++)
        {
            codes[i] = i % 256;
            sizes[i] = size;
            expected[i] = i % 256;
            if (i > 0 && next < GifLzw.MAX_CODES)
            {
                next++;
                if (next == 1 << size && size < GifLzw.MAX_CODE_SIZE)
                {
                    size++;
                }
            }
        }
        assertEquals(GifLzw.MAX_CODES, next);
        // Entry 300 is made of the literals 42 and 43.
        codes[literals] = 300;
        sizes[literals] = GifLzw.MAX_CODE_SIZE;
        expected[literals] = 42;
        expected[literals + 1] = 43;
        codes[literals + 1] = clear + 1;
        sizes[literals + 1] = GifLzw.MAX_CODE_SIZE;

        assertArrayEquals(expected, decode(8, expected.length, data(sizes, codes)));
    }

    /**
     * A code above the next entry, and a first code after a clear code that is not an index, are refused.
     */
    @Test
    void testInvalidCode()
    {
        assertRefused(2, data(SIZE, CLEAR, 0, 7, END), "invalid code: 7");
        assertRefused(2, data(SIZE, CLEAR, 6, 0, END), "invalid code: 6");
    }

    /**
     * Data that ends before the last index, by its end code or by the empty sub-block, is refused.
     */
    @Test
    void testShortData()
    {
        assertRefused(2, data(SIZE, CLEAR, 0, END), "ends before");
        assertRefused(2, data(SIZE, CLEAR, END), "ends before");
        // Two codes of 3 bits leave 2 bits of padding, less than a code, before the empty sub-block.
        assertRefused(4, data(SIZE, CLEAR, 0), "ends before");
    }

    /**
     * A stream that ends inside the data is a truncated image.
     */
    @Test
    void testTruncated()
    {
        final byte[] data = data(SIZE, CLEAR, 0, 1, 2, END);

        assertRefused(4, Arrays.copyOf(data, data.length - 2), "truncated");
    }
}
