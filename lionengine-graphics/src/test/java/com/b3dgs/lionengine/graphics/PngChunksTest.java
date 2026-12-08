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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.CRC32;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/**
 * Test {@link PngChunks} directly on malformed streams, each check of the class reached without the decoder before it
 * (REQ-SPRITE-009, review finding Q12).
 */
final class PngChunksTest
{
    /** The eight bytes of the PNG signature. */
    private static final byte[] SIGNATURE =
    {
        (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'
    };
    /** Some chunk data. */
    private static final byte[] DATA =
    {
        1, 2, 3, 4, 5
    };

    /**
     * Writes a chunk with its CRC.
     *
     * @param output The stream written.
     * @param type The four letters of the type.
     * @param data The data.
     */
    private static void chunk(ByteArrayOutputStream output, String type, byte[] data)
    {
        final byte[] name = type.getBytes(StandardCharsets.US_ASCII);
        writeInt(output, data.length);
        output.writeBytes(name);
        output.writeBytes(data);
        final CRC32 crc = new CRC32();
        crc.update(name);
        crc.update(data);
        writeInt(output, (int) crc.getValue());
    }

    /**
     * Writes a big-endian integer.
     *
     * @param output The stream written.
     * @param value The value.
     */
    private static void writeInt(ByteArrayOutputStream output, int value)
    {
        output.write(value >>> 24);
        output.write(value >>> 16);
        output.write(value >>> 8);
        output.write(value);
    }

    /**
     * Creates the reader of bytes, its signature already read.
     *
     * @param bytes The bytes after the signature.
     * @return The reader.
     * @throws IOException If reading fails.
     */
    private static PngChunks after(byte[] bytes) throws IOException
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        output.writeBytes(SIGNATURE);
        output.writeBytes(bytes);
        final PngChunks chunks = new PngChunks(new ByteArrayInputStream(output.toByteArray()));
        chunks.readSignature();
        return chunks;
    }

    /**
     * Returns the bytes of one chunk.
     *
     * @param type The type.
     * @param data The data.
     * @return The bytes.
     */
    private static byte[] chunk(String type, byte[] data)
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        chunk(output, type, data);
        return output.toByteArray();
    }

    /**
     * Asserts that a call is refused with a message.
     *
     * @param message The expected message.
     * @param call The call.
     */
    private static void assertRefused(String message, Executable call)
    {
        final ImageDecodingException exception = assertThrows(ImageDecodingException.class, call);
        assertEquals(message, exception.getMessage());
    }

    /**
     * Test a valid chunk: its type, its data read in parts and its CRC checked.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testValidChunk() throws IOException
    {
        final PngChunks chunks = after(chunk("tEXt", DATA));

        assertEquals(0x74455874, chunks.next());
        assertEquals(DATA.length, chunks.remaining());
        final byte[] buffer = new byte[8];
        assertEquals(2, chunks.read(buffer, 0, 2));
        assertEquals(3, chunks.read(buffer, 2, 8));
        assertEquals(0, chunks.read(buffer, 5, 1));
        assertArrayEquals(DATA, Arrays.copyOf(buffer, DATA.length));
        assertEquals(0, chunks.remaining());
        chunks.end();
    }

    /**
     * Test that the data skipped by {@link PngChunks#end()} counts in the CRC.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testEndSkipsData() throws IOException
    {
        final byte[] data = new byte[1_300];
        Arrays.fill(data, (byte) 7);
        final PngChunks chunks = after(chunk("zzZz", data));

        chunks.next();
        chunks.end();

        assertEquals(0, chunks.remaining());
    }

    /**
     * Test the name and the ancillary bit of chunk types.
     */
    @Test
    void testNameAndAncillary()
    {
        assertEquals("IHDR", PngChunks.name(PngChunks.IHDR));
        assertEquals("tRNS", PngChunks.name(PngChunks.TRNS));
        assertFalse(PngChunks.isAncillary(PngChunks.IDAT));
        assertTrue(PngChunks.isAncillary(PngChunks.ACTL));
    }

    /**
     * Test a signature with a wrong byte.
     */
    @Test
    void testSignatureWrong()
    {
        final byte[] bytes = SIGNATURE.clone();
        bytes[1] = 'p';
        final PngChunks chunks = new PngChunks(new ByteArrayInputStream(bytes));

        assertRefused("Not a PNG image: invalid signature", chunks::readSignature);
    }

    /**
     * Test a stream shorter than the signature.
     */
    @Test
    void testSignatureShort()
    {
        final PngChunks chunks = new PngChunks(new ByteArrayInputStream(Arrays.copyOf(SIGNATURE, 5)));

        assertRefused("Not a PNG image: invalid signature", chunks::readSignature);
    }

    /**
     * Test a stream that ends inside the length of a chunk.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testLengthTruncated() throws IOException
    {
        final PngChunks chunks = after(new byte[]
        {
            0, 0
        });

        assertRefused("PNG truncated", chunks::next);
    }

    /**
     * Test a length above {@code 2^31 - 1}.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testLengthNegative() throws IOException
    {
        final byte[] bytes = chunk("IDAT", DATA);
        bytes[0] = (byte) 0x80;
        final PngChunks chunks = after(bytes);

        assertRefused("PNG chunk length invalid: 2147483653", chunks::next);
    }

    /**
     * Test a stream that ends inside the type of a chunk.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testTypeTruncated() throws IOException
    {
        final PngChunks chunks = after(Arrays.copyOf(chunk("IDAT", DATA), 6));

        assertRefused("PNG truncated", chunks::next);
    }

    /**
     * Test a type holding a byte that is not a letter.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testTypeNotLetters() throws IOException
    {
        final PngChunks chunks = after(chunk("ID4T", DATA));

        assertRefused("PNG chunk type invalid: 49443454", chunks::next);
    }

    /**
     * Test a type holding a byte between the upper and the lower case letters.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testTypeBetweenCases() throws IOException
    {
        final PngChunks chunks = after(chunk("ID[T", DATA));

        assertRefused("PNG chunk type invalid: 49445b54", chunks::next);
    }

    /**
     * Test a stream that ends inside the data of a chunk.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testDataTruncated() throws IOException
    {
        final PngChunks chunks = after(Arrays.copyOf(chunk("IDAT", DATA), 10));
        chunks.next();
        final byte[] buffer = new byte[DATA.length];

        assertRefused("PNG truncated", () -> chunks.read(buffer, 0, DATA.length));
    }

    /**
     * Test a chunk whose data is not of the length its reader needs.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testReadFullyWrongLength() throws IOException
    {
        final PngChunks chunks = after(chunk("IHDR", DATA));
        chunks.next();
        final byte[] buffer = new byte[13];

        assertRefused("PNG chunk length invalid: IHDR 5", () -> chunks.readFully(buffer, 13));
    }

    /**
     * Test a chunk whose CRC does not match its data.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testCrcMismatch() throws IOException
    {
        final byte[] bytes = chunk("IDAT", DATA);
        bytes[8] ^= 1;
        final PngChunks chunks = after(bytes);
        chunks.next();

        assertRefused("PNG chunk corrupted (CRC mismatch): IDAT", chunks::end);
    }

    /**
     * Test a stream that ends inside the CRC of a chunk.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testCrcTruncated() throws IOException
    {
        final byte[] bytes = chunk("IDAT", DATA);
        final PngChunks chunks = after(Arrays.copyOf(bytes, bytes.length - 1));
        chunks.next();

        assertRefused("PNG truncated", chunks::end);
    }

    /**
     * Test a stream that ends inside data skipped by {@link PngChunks#end()}.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testSkipTruncated() throws IOException
    {
        final PngChunks chunks = after(Arrays.copyOf(chunk("IDAT", new byte[600]), 300));
        chunks.next();

        assertRefused("PNG truncated", chunks::end);
    }

    /**
     * Test a stream that gives one byte per read: the reader reads on until each field is complete.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testOneBytePerRead() throws IOException
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        output.writeBytes(SIGNATURE);
        chunk(output, "IHDR", DATA);
        final PngChunks chunks = new PngChunks(new OneByte(output.toByteArray()));
        chunks.readSignature();
        final byte[] buffer = new byte[DATA.length];

        assertEquals(PngChunks.IHDR, chunks.next());
        chunks.readFully(buffer, DATA.length);
        chunks.end();

        assertArrayEquals(DATA, buffer);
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
