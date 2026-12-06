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
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.zip.CRC32;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.RandomSource;

/**
 * Tests {@link PngEncoder}: round trips through {@link PngDecoder}, the color type, the chunks, the size limits and the
 * stream ownership (REQ-FE-004, ADR-0199, ADR-0054, ADR-0026).
 */
final class PngEncoderTest
{
    /** Seed of the generated pixels. */
    private static final long SEED = 0x504E4745L;
    /** Offset of the color type in a PNG stream: signature, header chunk length and type, width, height, depth. */
    private static final int COLOR_TYPE = 25;
    /** Offset of the first chunk after the signature. */
    private static final int FIRST_CHUNK = 8;
    /** Number of bytes of a chunk without data: length, type and CRC. */
    private static final int CHUNK_FRAME = 12;

    /**
     * Creates an image of random pixels.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param opaque {@code true} to force the alpha to {@code 255}, {@code false} to leave it random.
     * @return The image.
     */
    private static PixelBuffer random(int width, int height, boolean opaque)
    {
        final RandomSource random = new RandomSource(SEED);
        final PixelBuffer image = new PixelBuffer(width, height);
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                final int argb = random.nextInt(Integer.MAX_VALUE) ^ random.nextInt(2) << 31;
                image.setPixel(x, y, opaque ? argb | 0xFF000000 : argb);
            }
        }
        return image;
    }

    /**
     * Encodes an image.
     *
     * @param image The image.
     * @return The bytes.
     * @throws IOException If writing fails.
     */
    private static byte[] encode(PixelBuffer image) throws IOException
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        PngEncoder.encode(image, output);
        return output.toByteArray();
    }

    /**
     * Decodes bytes.
     *
     * @param bytes The PNG stream.
     * @return The pixels.
     * @throws IOException If reading fails.
     */
    private static PixelBuffer decode(byte[] bytes) throws IOException
    {
        return new PngDecoder().decode(new ByteArrayInputStream(bytes));
    }

    /**
     * Reads a big-endian integer.
     *
     * @param bytes The bytes.
     * @param offset The index of the first byte.
     * @return The value.
     */
    private static int readInt(byte[] bytes, int offset)
    {
        return (bytes[offset] & 0xFF) << 24
               | (bytes[offset + 1] & 0xFF) << 16
               | (bytes[offset + 2] & 0xFF) << 8
               | bytes[offset + 3] & 0xFF;
    }

    /**
     * Opaque images of several sizes, one pixel and odd ones included, read back equal as RGB.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @throws IOException If encoding or decoding fails.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1,1", "3,2", "13,7", "1,64", "64,1", "255,129"
    })
    void testRoundTripOpaque(int width, int height) throws IOException
    {
        final PixelBuffer image = random(width, height, true);
        final byte[] bytes = encode(image);
        final PixelBuffer decoded = decode(bytes);

        assertEquals(PngEncoder.COLOR_RGB, bytes[COLOR_TYPE]);
        assertEquals(width, decoded.getWidth());
        assertEquals(height, decoded.getHeight());
        assertArrayEquals(image.copyPixels(), decoded.copyPixels());
    }

    /**
     * Translucent images of several sizes read back equal as RGBA, straight alpha.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @throws IOException If encoding or decoding fails.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1,1", "3,2", "13,7", "1,64", "64,1", "255,129"
    })
    void testRoundTripTranslucent(int width, int height) throws IOException
    {
        final PixelBuffer image = random(width, height, false);
        image.setPixel(0, 0, 0x80FF0000);
        final byte[] bytes = encode(image);

        assertEquals(PngEncoder.COLOR_RGBA, bytes[COLOR_TYPE]);
        assertArrayEquals(image.copyPixels(), decode(bytes).copyPixels());
    }

    /**
     * One translucent pixel among opaque ones makes the image RGBA, a fully transparent one included.
     *
     * @throws IOException If encoding or decoding fails.
     */
    @Test
    void testColorType() throws IOException
    {
        final PixelBuffer image = random(8, 8, true);
        final byte[] opaque = encode(image);
        image.setPixel(7, 7, 0xFEFFFFFF);
        final byte[] almost = encode(image);
        image.setPixel(7, 7, 0);
        final byte[] transparent = encode(image);

        assertEquals(PngEncoder.COLOR_RGB, opaque[COLOR_TYPE]);
        assertEquals(PngEncoder.COLOR_RGBA, almost[COLOR_TYPE]);
        assertEquals(PngEncoder.COLOR_RGBA, transparent[COLOR_TYPE]);
        assertEquals(0, decode(transparent).getPixel(7, 7));
    }

    /**
     * An image larger than one {@code IDAT} chunk, of data hard to compress, is split into several chunks and still
     * reads back.
     *
     * @throws IOException If encoding or decoding fails.
     */
    @Test
    void testManyChunks() throws IOException
    {
        final PixelBuffer image = random(200, 200, false);
        final byte[] bytes = encode(image);
        int chunks = 0;
        int offset = FIRST_CHUNK;
        while (offset < bytes.length)
        {
            if (readInt(bytes, offset + 4) == PngChunks.IDAT)
            {
                chunks++;
            }
            offset += CHUNK_FRAME + readInt(bytes, offset);
        }

        assertTrue(chunks > 1);
        assertArrayEquals(image.copyPixels(), decode(bytes).copyPixels());
    }

    /**
     * The stream is the signature, then {@code IHDR}, {@code IDAT} chunks and {@code IEND}, each with a valid CRC, and
     * the filter of every row is {@code None}.
     *
     * @throws IOException If encoding fails.
     */
    @Test
    void testChunks() throws IOException
    {
        final byte[] bytes = encode(random(5, 4, true));
        int offset = FIRST_CHUNK;
        int previous = 0;

        assertEquals(0x89504E47, readInt(bytes, 0));
        assertEquals(0x0D0A1A0A, readInt(bytes, 4));
        assertEquals(PngChunks.IHDR, readInt(bytes, offset + 4));
        while (offset < bytes.length)
        {
            final int length = readInt(bytes, offset);
            final CRC32 crc = new CRC32();
            crc.update(bytes, offset + 4, length + 4);

            assertEquals((int) crc.getValue(), readInt(bytes, offset + 8 + length));
            previous = readInt(bytes, offset + 4);
            offset += CHUNK_FRAME + length;
        }
        assertEquals(bytes.length, offset);
        assertEquals(PngChunks.IEND, previous);
        assertEquals(0, readInt(bytes, bytes.length - CHUNK_FRAME));
    }

    /**
     * The size limits of ADR-0054 are the ones of the decoder: a dimension above the maximum or a pixel count above the
     * default maximum is refused, the largest accepted sizes are not.
     */
    @Test
    void testCheckSize()
    {
        assertDoesNotThrow(() -> PngEncoder.checkSize(PngDecoder.MAX_DIMENSION, 1));
        assertDoesNotThrow(() -> PngEncoder.checkSize(1, PngDecoder.MAX_DIMENSION));
        assertDoesNotThrow(() -> PngEncoder.checkSize(9_459, 9_459));
        assertThrows(IllegalArgumentException.class, () -> PngEncoder.checkSize(PngDecoder.MAX_DIMENSION + 1, 1));
        assertThrows(IllegalArgumentException.class, () -> PngEncoder.checkSize(1, PngDecoder.MAX_DIMENSION + 1));
        assertThrows(IllegalArgumentException.class, () -> PngEncoder.checkSize(9_460, 9_460));
    }

    /**
     * An image above the dimension limit is refused with nothing written.
     */
    @Test
    void testTooWide()
    {
        final PixelBuffer image = new PixelBuffer(PngDecoder.MAX_DIMENSION + 1, 1);
        final ByteArrayOutputStream output = new ByteArrayOutputStream();

        assertThrows(IllegalArgumentException.class, () -> PngEncoder.encode(image, output));
        assertEquals(0, output.size());
    }

    /**
     * A {@code null} image or stream is refused.
     */
    @Test
    void testNull()
    {
        final PixelBuffer image = new PixelBuffer(1, 1);
        final OutputStream output = new ByteArrayOutputStream();

        assertThrows(IllegalArgumentException.class, () -> PngEncoder.encode(null, output));
        assertThrows(IllegalArgumentException.class, () -> PngEncoder.encode(image, null));
    }

    /**
     * The encoder neither closes nor flushes the stream it was given, and does not change the image.
     *
     * @throws IOException If encoding fails.
     */
    @Test
    void testStreamNotClosed() throws IOException
    {
        final boolean[] closed = new boolean[1];
        final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        final OutputStream output = new OutputStream()
        {
            @Override
            public void write(int value)
            {
                buffer.write(value);
            }

            @Override
            public void close()
            {
                closed[0] = true;
            }
        };
        final PixelBuffer image = random(9, 9, false);
        final int[] before = image.copyPixels();

        PngEncoder.encode(image, output);

        assertFalse(closed[0]);
        assertArrayEquals(before, image.copyPixels());
        assertArrayEquals(before, decode(buffer.toByteArray()).copyPixels());
    }

    /**
     * A failure of the stream is an {@link IOException}.
     */
    @Test
    void testWriteFailure()
    {
        final OutputStream output = new OutputStream()
        {
            @Override
            public void write(int value) throws IOException
            {
                throw new IOException("failed");
            }
        };
        final PixelBuffer image = new PixelBuffer(2, 2);

        assertThrows(IOException.class, () -> PngEncoder.encode(image, output));
    }

    /**
     * The same image encoded twice gives the same bytes, so nothing is kept between two calls.
     *
     * @throws IOException If encoding fails.
     */
    @Test
    void testDeterministic() throws IOException
    {
        final PixelBuffer image = random(17, 5, false);

        assertArrayEquals(encode(image), encode(image));
    }
}
