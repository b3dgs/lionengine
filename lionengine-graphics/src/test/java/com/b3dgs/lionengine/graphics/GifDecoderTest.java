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
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test of {@link GifDecoder} (ADR-0054, ADR-0120, REQ-SPRITE-009): color tables, transparency, interlacing, the first
 * image in its logical screen, skipped extensions, real compressed data, and every rejection.
 */
final class GifDecoderTest
{
    /** Colors of the tables: red, green, blue, white. */
    private static final int[] TABLE =
    {
        0xFF0000, 0x00FF00, 0x0000FF, 0xFFFFFF
    };
    /** Red, opaque. */
    private static final int RED = 0xFFFF0000;
    /** Green, opaque. */
    private static final int GREEN = 0xFF00FF00;
    /** Blue, opaque. */
    private static final int BLUE = 0xFF0000FF;
    /** White, opaque. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Transparent pixel. */
    private static final int CLEAR = 0x00000000;
    /** Width of the noise images. */
    private static final int NOISE_WIDTH = 64;
    /** Height of the noise images. */
    private static final int NOISE_HEIGHT = 48;

    /**
     * Decodes bytes with a decoder of the default limit.
     *
     * @param bytes The bytes.
     * @return The pixels.
     * @throws IOException If reading fails.
     */
    private static PixelBuffer decode(byte[] bytes) throws IOException
    {
        return new GifDecoder().decode(new ByteArrayInputStream(bytes));
    }

    /**
     * Asserts that bytes are refused with a decoding error whose message contains a text.
     *
     * @param bytes The bytes.
     * @param message The text of the message.
     */
    private static void assertRefused(byte[] bytes, String message)
    {
        final ImageDecodingException exception = assertThrows(ImageDecodingException.class, () -> decode(bytes));
        assertTrue(exception.getMessage().contains(message), exception::getMessage);
    }

    /**
     * Returns the index of a pixel of the noise images: a 32-bit hash, the formula of the script that wrote them.
     *
     * @param x The column.
     * @param y The row.
     * @return The index.
     */
    private static int noise(int x, int y)
    {
        int value = x * 73_856_093 ^ y * 19_349_663;
        value = (value ^ value >>> 13) * 1_274_126_177;
        return value >>> 8 & 0xFF;
    }

    /**
     * An image with a global table decodes to its colors, opaque.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testGlobalTable() throws IOException
    {
        final byte[] bytes = new GifWriter(3, 2).setGlobalTable(TABLE).setIndexes(0, 1, 2, 3, 2, 1).write();
        final PixelBuffer pixels = decode(bytes);

        assertArrayEquals(new int[]
        {
            RED, GREEN, BLUE, WHITE, BLUE, GREEN
        }, pixels.copyPixels());
    }

    /**
     * The local table of the image wins over the global one.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testLocalTable() throws IOException
    {
        final byte[] bytes = new GifWriter(2, 1).setGlobalTable(TABLE)
                                                .setLocalTable(0x123456, 0xABCDEF)
                                                .setIndexes(1, 0)
                                                .write();

        assertArrayEquals(new int[]
        {
            0xFFABCDEF, 0xFF123456
        }, decode(bytes).copyPixels());
    }

    /**
     * The transparent index of the graphic control extension is transparent black, whatever its color in the table.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testTransparency() throws IOException
    {
        final byte[] bytes = new GifWriter(4, 1).setGlobalTable(TABLE).setTransparent(3).setIndexes(3, 0, 3, 1).write();

        assertArrayEquals(new int[]
        {
            CLEAR, RED, CLEAR, GREEN
        }, decode(bytes).copyPixels());
    }

    /**
     * A graphic control extension without the transparency flag, or of another size, gives no transparent color.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testNoTransparency() throws IOException
    {
        final byte[] withoutFlag = new GifWriter(2, 1).setGlobalTable(TABLE)
                                                      .addExtension(0xF9, new byte[]
                                                      {
                                                          0, 0, 0, 1
                                                      })
                                                      .setIndexes(1, 0)
                                                      .write();
        final byte[] otherSize = new GifWriter(2, 1).setGlobalTable(TABLE)
                                                    .addExtension(0xF9, new byte[]
                                                    {
                                                        1, 0, 0
                                                    })
                                                    .setIndexes(1, 0)
                                                    .write();

        assertArrayEquals(new int[]
        {
            GREEN, RED
        }, decode(withoutFlag).copyPixels());
        assertArrayEquals(new int[]
        {
            GREEN, RED
        }, decode(otherSize).copyPixels());
    }

    /**
     * The rows of an interlaced image are put back in their order, for every height across the four passes.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testInterlaced() throws IOException
    {
        for (int height = 1; height <= 17; height++)
        {
            final int[] indexes = new int[height * 2];
            final int[] expected = new int[indexes.length];
            for (int y = 0; y < height; y++)
            {
                indexes[y * 2] = y % 4;
                indexes[y * 2 + 1] = (y + 1) % 4;
                expected[y * 2] = 0xFF000000 | TABLE[y % 4];
                expected[y * 2 + 1] = 0xFF000000 | TABLE[(y + 1) % 4];
            }
            final byte[] bytes = new GifWriter(2, height).setGlobalTable(TABLE)
                                                         .setInterlaced(true)
                                                         .setIndexes(indexes)
                                                         .write();

            assertArrayEquals(expected, decode(bytes).copyPixels(), "Height " + height);
        }
    }

    /**
     * The image has the size of the logical screen; the first image is placed at its position, clipped to the screen,
     * and the rest is transparent.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testPlacement() throws IOException
    {
        final byte[] inside = new GifWriter(4, 3).setGlobalTable(TABLE)
                                                 .setFrame(1, 1, 2, 2)
                                                 .setIndexes(0, 1, 2, 3)
                                                 .write();
        final byte[] clipped = new GifWriter(3, 2).setGlobalTable(TABLE)
                                                  .setFrame(2, 1, 2, 2)
                                                  .setIndexes(0, 1, 2, 3)
                                                  .write();

        assertArrayEquals(new int[]
        {
            CLEAR, CLEAR, CLEAR, CLEAR, CLEAR, RED, GREEN, CLEAR, CLEAR, BLUE, WHITE, CLEAR
        }, decode(inside).copyPixels());
        assertArrayEquals(new int[]
        {
            CLEAR, CLEAR, CLEAR, CLEAR, CLEAR, RED
        }, decode(clipped).copyPixels());
    }

    /**
     * Only the first image of an animated GIF is decoded.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testFirstImage() throws IOException
    {
        final byte[] bytes = new GifWriter(2, 1).setGlobalTable(TABLE).setIndexes(0, 1).setSecondImage(3, 3).write();

        assertArrayEquals(new int[]
        {
            RED, GREEN
        }, decode(bytes).copyPixels());
    }

    /**
     * Comment, application and plain text extensions are skipped, and GIF87a is read as GIF89a.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testExtensionsAndVersion() throws IOException
    {
        final byte[] bytes = new GifWriter(2, 1).setVersion("87a")
                                                .setGlobalTable(TABLE)
                                                .addExtension(0xFE, "Comment".getBytes(StandardCharsets.US_ASCII))
                                                .addExtension(0xFF, "NETSCAPE2.0".getBytes(StandardCharsets.US_ASCII))
                                                .addExtension(0x01, new byte[12])
                                                .setTransparent(1)
                                                .setIndexes(0, 1)
                                                .write();

        assertArrayEquals(new int[]
        {
            RED, CLEAR
        }, decode(bytes).copyPixels());
    }

    /**
     * The minimum code size of the data may be above the one the table needs.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testMinCodeSize() throws IOException
    {
        for (int size = 2; size <= 8; size++)
        {
            final byte[] bytes = new GifWriter(4, 1).setGlobalTable(TABLE)
                                                    .setMinCodeSize(size)
                                                    .setIndexes(3, 2, 1, 0)
                                                    .write();

            assertArrayEquals(new int[]
            {
                WHITE, BLUE, GREEN, RED
            }, decode(bytes).copyPixels(), "Size " + size);
        }
    }

    /**
     * Real compressed data written by another encoder (Pillow), whose LZW table fills up and is cleared, decodes to
     * the expected pixels, interlaced or not.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testCompressed() throws IOException
    {
        for (final String name : new String[]
        {
            "noise.gif", "noise-interlaced.gif"
        })
        {
            final PixelBuffer pixels;
            try (InputStream input = GifDecoderTest.class.getResourceAsStream(name))
            {
                pixels = new GifDecoder().decode(input);
            }
            assertEquals(NOISE_WIDTH, pixels.getWidth());
            assertEquals(NOISE_HEIGHT, pixels.getHeight());
            for (int y = 0; y < NOISE_HEIGHT; y++)
            {
                for (int x = 0; x < NOISE_WIDTH; x++)
                {
                    final int index = noise(x, y);
                    final int expected = 0xFF000000 | index << 16 | (index * 3 & 0xFF) << 8 | index * 7 & 0xFF;
                    assertEquals(expected, pixels.getPixel(x, y), name);
                }
            }
        }
    }

    /**
     * Content that is not a GIF image, or of another version, is refused.
     */
    @Test
    void testSignature()
    {
        assertRefused(new GifWriter(1, 1).setVersion("88a").setGlobalTable(TABLE).setIndexes(0).write(), "Not a GIF");
        assertRefused("PNG image, not GIF".getBytes(StandardCharsets.US_ASCII), "Not a GIF");
    }

    /**
     * A truncated image is refused, wherever it is cut before the last index of the first image.
     */
    @Test
    void testTruncated()
    {
        final byte[] bytes = new GifWriter(8, 8).setGlobalTable(TABLE)
                                                .setTransparent(0)
                                                .setIndexes(new int[64])
                                                .write();
        // 64 indexes and 32 clear codes of 3 bits, then the end code alone in the last data byte, the empty sub-block
        // and the trailer: cutting before the last data byte truncates the indexes.
        for (int length = 0; length < bytes.length - 3; length++)
        {
            final byte[] cut = Arrays.copyOf(bytes, length);

            assertThrows(ImageDecodingException.class, () -> decode(cut), () -> "Length " + cut.length);
        }
    }

    /**
     * Data that ends with its end code before the image is complete is refused.
     */
    @Test
    void testShortData()
    {
        // An image of 2 by 3 pixels with the data of 4 indexes only.
        assertRefused(new GifWriter(2, 3).setGlobalTable(TABLE).setIndexes(0, 1, 2, 3).write(), "ends before");
    }

    /**
     * A file without image, a block of unknown type, an image without color table, an index outside the table and a
     * minimum code size outside [2, 8] are refused.
     */
    @Test
    void testInvalid()
    {
        final byte[] header = new GifWriter(1, 1).setGlobalTable(TABLE).setIndexes(0).write();
        final int afterTable = 13 + 3 * 4;
        final byte[] noImage = Arrays.copyOf(header, afterTable + 1);
        noImage[afterTable] = 0x3B;
        final byte[] unknown = Arrays.copyOf(header, afterTable + 1);
        unknown[afterTable] = 0x42;

        assertRefused(noImage, "without image");
        assertRefused(unknown, "block unknown: 66");
        assertRefused(new GifWriter(1, 1).setIndexes(0).write(), "without color table");
        assertRefused(new GifWriter(2, 1).setGlobalTable(0xFF0000, 0x00FF00).setIndexes(0, 3).write(), "outside");
        assertRefused(new GifWriter(1, 1).setGlobalTable(TABLE).setMinCodeSize(1).setIndexes(0).write(), "code size");
        assertRefused(new GifWriter(1, 1).setGlobalTable(TABLE).setMinCodeSize(9).setIndexes(0).write(), "code size");
    }

    /**
     * A logical screen or an image of zero size is refused.
     */
    @Test
    void testZeroSize()
    {
        assertRefused(new GifWriter(0, 2).setGlobalTable(TABLE).write(), "0 x 2");
        assertRefused(new GifWriter(2, 2).setGlobalTable(TABLE).setFrame(0, 0, 2, 0).write(), "2 x 0");
    }

    /**
     * The pixel limit applies to the logical screen and to the first image, from their descriptors (ADR-0054).
     *
     * @param limit The pixel limit.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        5, 7
    })
    void testLimits(int limit)
    {
        final GifDecoder decoder = new GifDecoder(limit);
        // A screen of 8 pixels: above both limits.
        final InputStream screen = new ByteArrayInputStream(new GifWriter(4, 2).setGlobalTable(TABLE)
                                                                               .setIndexes(new int[8])
                                                                               .write());
        // A screen of 4 pixels holding an image of 8 pixels, clipped: the image is above both limits.
        final InputStream image = new ByteArrayInputStream(new GifWriter(2, 2).setGlobalTable(TABLE)
                                                                              .setFrame(0, 0, 1, 8)
                                                                              .setIndexes(new int[8])
                                                                              .write());

        assertTrue(assertThrows(ImageDecodingException.class, () -> decoder.decode(screen)).getMessage()
                                                                                         .contains("4 x 2"));
        assertTrue(assertThrows(ImageDecodingException.class, () -> decoder.decode(image)).getMessage()
                                                                                        .contains("1 x 8"));
    }

    /**
     * A failure of the stream is its {@link IOException}, at the start or inside the data.
     */
    @Test
    void testReadFailure()
    {
        final byte[] bytes = new GifWriter(8, 8).setGlobalTable(TABLE).setIndexes(new int[64]).write();
        final IOException failure = new IOException("Read failure");
        final GifDecoder decoder = new GifDecoder();

        for (final int length : new int[]
        {
            0, 10, bytes.length - 6
        })
        {
            final InputStream input = new FailingStream(Arrays.copyOf(bytes, length), failure);

            assertEquals(failure, assertThrows(IOException.class, () -> decoder.decode(input)));
        }
    }

    /**
     * A pixel limit that is not positive is refused.
     */
    @Test
    void testInvalidLimit()
    {
        assertThrows(IllegalArgumentException.class, () -> new GifDecoder(0));
        assertThrows(IllegalArgumentException.class, () -> new GifDecoder(-1));
    }

    /**
     * Stream that gives its bytes, then fails.
     */
    private static final class FailingStream extends InputStream
    {
        /** Bytes given before the failure. */
        private final byte[] bytes;
        /** Failure thrown once the bytes are read. */
        private final IOException failure;
        /** Next byte to give. */
        private int next;

        /**
         * Creates the stream.
         *
         * @param bytes The bytes given before the failure.
         * @param failure The failure.
         */
        FailingStream(byte[] bytes, IOException failure)
        {
            super();

            this.bytes = bytes;
            this.failure = failure;
        }

        @Override
        public int read() throws IOException
        {
            if (next < bytes.length)
            {
                return bytes[next++] & 0xFF;
            }
            throw failure;
        }
    }
}
