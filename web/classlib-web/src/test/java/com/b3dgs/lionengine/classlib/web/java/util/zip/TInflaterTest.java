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
package com.b3dgs.lionengine.classlib.web.java.util.zip;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Random;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;

import org.junit.jupiter.api.Test;

/**
 * Test the decompression of the web on what the JDK compresses (ADR-0545).
 */
final class TInflaterTest
{
    /**
     * Compresses a content.
     *
     * @param content The content.
     * @param raw Whether it has no header.
     * @param dictionary The dictionary, or {@code null}.
     * @return The compressed content.
     */
    private static byte[] deflate(byte[] content, boolean raw, byte[] dictionary)
    {
        final Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION, raw);
        try
        {
            if (dictionary != null)
            {
                deflater.setDictionary(dictionary);
            }
            deflater.setInput(content);
            deflater.finish();
            final ByteArrayOutputStream output = new ByteArrayOutputStream();
            final byte[] buffer = new byte[256];
            while (!deflater.finished())
            {
                output.write(buffer, 0, deflater.deflate(buffer));
            }
            return output.toByteArray();
        }
        finally
        {
            deflater.end();
        }
    }

    /**
     * Returns a content with repeated parts and noise.
     *
     * @param length The length.
     * @return The content.
     */
    private static byte[] content(int length)
    {
        final Random random = new Random(length);
        final byte[] content = new byte[length];
        for (int i = 0; i < length; i++)
        {
            content[i] = (byte) (i / 64 % 2 == 0 ? i % 7 : random.nextInt(256));
        }
        return content;
    }

    /**
     * Gives a compressed content by parts, as a stream of the JDK does, and compares the output and the counts.
     *
     * @param raw Whether the content has no header.
     * @param part The length of a part.
     * @param target The length of the output.
     * @throws DataFormatException Never.
     */
    private static void check(boolean raw, int part, int target) throws DataFormatException
    {
        final byte[] content = content(5_000);
        final byte[] data = Arrays.copyOf(deflate(content, raw, null), part * 100);
        final int length = deflate(content, raw, null).length;
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final byte[] buffer = new byte[target];
        try (TInflater inflater = new TInflater(raw))
        {
            assertEquals(0, inflater.inflate(buffer));
            int given = 0;
            while (!inflater.finished())
            {
                final int count = inflater.inflate(buffer);
                output.write(buffer, 0, count);
                if (count == 0 && !inflater.finished())
                {
                    assertTrue(inflater.needsInput());
                    inflater.setInput(data, given, part);
                    given += part;
                }
            }
            assertEquals(length, inflater.getTotalIn());
            assertEquals(content.length, inflater.getTotalOut());
            assertEquals(given - length, inflater.getRemaining());
            assertEquals(0, inflater.inflate(buffer));
        }
        assertArrayEquals(content, output.toByteArray());
    }

    /**
     * Whole and by parts, with a large and a small output, with and without header.
     *
     * @throws DataFormatException Never.
     */
    @Test
    void testParts() throws DataFormatException
    {
        check(false, 10_000, 10_000);
        check(false, 97, 1_000);
        check(false, 1_000, 97);
        check(true, 10_000, 10_000);
        check(true, 97, 1_000);
    }

    /**
     * Used again after its reset, and refused once ended.
     *
     * @throws DataFormatException Never.
     */
    @Test
    void testReset() throws DataFormatException
    {
        final byte[] content = content(500);
        final byte[] data = deflate(content, false, null);
        final byte[] buffer = new byte[content.length];
        final TInflater inflater = new TInflater();
        for (int i = 0; i < 2; i++)
        {
            inflater.setInput(data);
            assertEquals(content.length, inflater.inflate(buffer));
            assertTrue(inflater.finished());
            assertArrayEquals(content, buffer);
            inflater.reset();
            assertFalse(inflater.finished());
            assertTrue(inflater.needsInput());
            assertEquals(0, inflater.inflate(buffer));
        }
        inflater.end();
        assertThrows(IllegalStateException.class, () -> inflater.inflate(buffer));
    }

    /**
     * A dictionary is asked for, and a content that is not compressed is refused.
     *
     * @throws DataFormatException Never.
     */
    @Test
    void testDictionaryAndError() throws DataFormatException
    {
        final byte[] content = content(300);
        final byte[] dictionary = content(100);
        final byte[] buffer = new byte[content.length];
        try (TInflater inflater = new TInflater())
        {
            inflater.setInput(deflate(content, false, dictionary));
            assertEquals(0, inflater.inflate(buffer));
            assertTrue(inflater.needsDictionary());
            inflater.setDictionary(dictionary);
            assertEquals(content.length, inflater.inflate(buffer));
            assertArrayEquals(content, buffer);

            inflater.reset();
            inflater.setInput(new byte[]
            {
                1, 2, 3, 4
            });
            assertThrows(DataFormatException.class, () -> inflater.inflate(buffer));
            assertThrows(ArrayIndexOutOfBoundsException.class, () -> inflater.inflate(buffer, 1, buffer.length));
        }
    }
}
