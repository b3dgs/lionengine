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
package com.b3dgs.lionengine.audio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/**
 * Test {@link WavInput} directly: little-endian values, skips, and a stream that ends before a value, each case reached
 * without the decoder before it (ADR-0066, review finding Q12).
 */
final class WavInputTest
{
    /**
     * Creates a reader of bytes.
     *
     * @param bytes The bytes.
     * @return The reader.
     */
    private static WavInput input(int... bytes)
    {
        final byte[] values = new byte[bytes.length];
        for (int i = 0; i < bytes.length; i++)
        {
            values[i] = (byte) bytes[i];
        }
        return new WavInput(new ByteArrayInputStream(values));
    }

    /**
     * Asserts that a call ends with the end of the stream.
     *
     * @param message The expected message.
     * @param call The call.
     */
    private static void assertEnded(String message, Executable call)
    {
        final EOFException exception = assertThrows(EOFException.class, call);
        assertEquals(message, exception.getMessage());
    }

    /**
     * Test the values read in little-endian order.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testValues() throws IOException
    {
        final WavInput input = input('R', 'I', 'F', 'F', 0x34, 0x12, 0x78, 0x56, 0x34, 0x12, 0xFF, 0xFF, 0xFF, 0xFF);

        assertEquals("RIFF", input.readId());
        assertEquals(0x1234, input.readUnsignedShort());
        assertEquals(0x12345678L, input.readUnsignedInt());
        assertEquals(0xFFFF_FFFFL, input.readUnsignedInt());
    }

    /**
     * Test that an unsigned short keeps its top bit as a value.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testUnsignedShortTop() throws IOException
    {
        assertEquals(0xFFFE, input(0xFE, 0xFF).readUnsignedShort());
    }

    /**
     * Test that an identifier keeps the bytes above 127 as characters.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testIdHighBytes() throws IOException
    {
        final String expected = new String(new char[]
        {
            (char) 0xE9, (char) 0xFF, 'a', ' '
        });

        assertEquals(expected, input(0xE9, 0xFF, 'a', ' ').readId());
    }

    /**
     * Test a skip longer than the scratch buffer, then a value after it.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testSkip() throws IOException
    {
        final byte[] bytes = new byte[10_002];
        bytes[10_000] = 0x02;
        bytes[10_001] = 0x01;
        final WavInput input = new WavInput(new ByteArrayInputStream(bytes));

        input.skip(0L);
        input.skip(10_000L);

        assertEquals(0x0102, input.readUnsignedShort());
    }

    /**
     * Test a stream that gives one byte per read: values are read on until complete.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testOneBytePerRead() throws IOException
    {
        final WavInput input = new WavInput(new OneByte(new byte[]
        {
            'd', 'a', 't', 'a', 1, 2, 3
        }));
        final byte[] target = new byte[5];

        assertEquals("data", input.readId());
        input.readFully(target, 1, 3);

        assertArrayEquals(new byte[]
        {
            0, 1, 2, 3, 0
        }, target);
    }

    /**
     * Test an empty stream before an identifier.
     */
    @Test
    void testIdEmpty()
    {
        final WavInput input = input();

        assertEnded("WAV data ended after 0 of 4 bytes", input::readId);
    }

    /**
     * Test a stream that ends inside an identifier.
     */
    @Test
    void testIdTruncated()
    {
        final WavInput input = input('f', 'm');

        assertEnded("WAV data ended after 2 of 4 bytes", input::readId);
    }

    /**
     * Test a stream that ends inside a short.
     */
    @Test
    void testShortTruncated()
    {
        final WavInput input = input(1);

        assertEnded("WAV data ended after 1 of 2 bytes", input::readUnsignedShort);
    }

    /**
     * Test a stream that ends inside an integer.
     */
    @Test
    void testIntTruncated()
    {
        final WavInput input = input(1, 2, 3);

        assertEnded("WAV data ended after 3 of 4 bytes", input::readUnsignedInt);
    }

    /**
     * Test a stream that ends inside a skip: the part of the scratch buffer read last is named.
     */
    @Test
    void testSkipTruncated()
    {
        final WavInput input = new WavInput(new ByteArrayInputStream(new byte[5_000]));

        assertEnded("WAV data ended after 904 of 4096 bytes", () -> input.skip(8_192L));
    }

    /**
     * Test a stream that ends inside data read whole.
     */
    @Test
    void testReadFullyTruncated()
    {
        final WavInput input = input(1, 2);
        final byte[] target = new byte[4];

        assertEnded("WAV data ended after 2 of 3 bytes", () -> input.readFully(target, 1, 3));
    }

    /**
     * A stream giving at most one byte per read.
     */
    private static final class OneByte extends InputStream
    {
        /** The bytes. */
        private final InputStream input;

        /**
         * Creates the stream.
         *
         * @param bytes The bytes.
         */
        OneByte(byte[] bytes)
        {
            super();

            input = new ByteArrayInputStream(bytes);
        }

        @Override
        public int read() throws IOException
        {
            return input.read();
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException
        {
            return input.read(buffer, offset, Math.min(1, length));
        }
    }
}
