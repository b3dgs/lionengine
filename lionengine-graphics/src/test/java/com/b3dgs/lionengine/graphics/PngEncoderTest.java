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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import org.junit.jupiter.api.Test;

/**
 * Test {@link PngEncoder} through {@link PngDecoder} (REQ-FE-004, ADR-0199, ADR-0054).
 */
final class PngEncoderTest
{
    /** Index of the color type in a PNG stream (signature, length, type, width, height, depth). */
    private static final int COLOR_TYPE = 25;
    /** Index of the bit depth in a PNG stream. */
    private static final int DEPTH = 24;
    /** Seed of the generated pixels. */
    private static final int SEED = 0x504E4745;
    /** Multiplier that spreads the generated pixels. */
    private static final int MIX = 0x9E3779B1;

    /**
     * Creates a buffer of random pixels.
     *
     * @param width The width.
     * @param height The height.
     * @param opaque {@code true} to force every alpha to 255.
     * @return The buffer.
     */
    private static PixelBuffer pattern(int width, int height, boolean opaque)
    {
        final int[] argb = new int[width * height];
        for (int i = 0; i < argb.length; i++)
        {
            final int value = (i + 1) * MIX ^ SEED;
            argb[i] = opaque ? value | 0xFF000000 : value;
        }
        final PixelBuffer pixels = new PixelBuffer(width, height);
        pixels.setPixels(argb);
        return pixels;
    }

    /**
     * Encodes a buffer.
     *
     * @param pixels The buffer.
     * @return The PNG bytes.
     * @throws IOException If writing fails.
     */
    private static byte[] encode(PixelBuffer pixels) throws IOException
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        new PngEncoder().encode(pixels, output);
        return output.toByteArray();
    }

    /**
     * Checks that a buffer decodes back to the same pixels.
     *
     * @param pixels The buffer.
     * @return The PNG bytes.
     * @throws IOException If reading or writing fails.
     */
    private static byte[] assertRoundTrip(PixelBuffer pixels) throws IOException
    {
        final byte[] png = encode(pixels);
        final PixelBuffer decoded = new PngDecoder().decode(new ByteArrayInputStream(png));

        assertEquals(pixels.getWidth(), decoded.getWidth());
        assertEquals(pixels.getHeight(), decoded.getHeight());
        assertArrayEquals(pixels.copyPixels(), decoded.copyPixels());
        return png;
    }

    /**
     * An opaque image is written as RGB and read back exactly.
     *
     * @throws IOException If reading or writing fails.
     */
    @Test
    void testOpaque() throws IOException
    {
        final byte[] png = assertRoundTrip(pattern(16, 9, true));

        assertEquals(8, png[DEPTH]);
        assertEquals(2, png[COLOR_TYPE]);
    }

    /**
     * A translucent image is written as RGBA with straight alpha and read back exactly.
     *
     * @throws IOException If reading or writing fails.
     */
    @Test
    void testTranslucent() throws IOException
    {
        final byte[] png = assertRoundTrip(pattern(16, 9, false));

        assertEquals(8, png[DEPTH]);
        assertEquals(6, png[COLOR_TYPE]);
    }

    /**
     * One transparent pixel among opaque ones makes the image RGBA.
     *
     * @throws IOException If reading or writing fails.
     */
    @Test
    void testOneTransparentPixel() throws IOException
    {
        final PixelBuffer pixels = pattern(4, 4, true);
        pixels.setPixel(3, 3, 0xFEFFFFFF);

        assertEquals(6, assertRoundTrip(pixels)[COLOR_TYPE]);
    }

    /**
     * One-pixel images, opaque and translucent.
     *
     * @throws IOException If reading or writing fails.
     */
    @Test
    void testOnePixel() throws IOException
    {
        final PixelBuffer opaque = new PixelBuffer(1, 1);
        opaque.setPixel(0, 0, 0xFF123456);
        final PixelBuffer clear = new PixelBuffer(1, 1);

        assertEquals(2, assertRoundTrip(opaque)[COLOR_TYPE]);
        assertEquals(6, assertRoundTrip(clear)[COLOR_TYPE]);
    }

    /**
     * Odd and degenerate sizes.
     *
     * @throws IOException If reading or writing fails.
     */
    @Test
    void testOddSizes() throws IOException
    {
        assertRoundTrip(pattern(7, 3, true));
        assertRoundTrip(pattern(3, 7, false));
        assertRoundTrip(pattern(1, 31, false));
        assertRoundTrip(pattern(31, 1, true));
    }

    /**
     * An image whose data spans several IDAT chunks is read back exactly (random data does not compress).
     *
     * @throws IOException If reading or writing fails.
     */
    @Test
    void testManyChunks() throws IOException
    {
        final byte[] png = assertRoundTrip(pattern(200, 150, false));

        assertTrue(png.length > 2 * 32768);
    }

    /**
     * The encoder neither flushes nor closes the stream, and writes the same bytes twice.
     *
     * @throws IOException If writing fails.
     */
    @Test
    void testStreamLeftOpen() throws IOException
    {
        final boolean[] closed = new boolean[1];
        final ByteArrayOutputStream output = new ByteArrayOutputStream()
        {
            @Override
            public void close() throws IOException
            {
                closed[0] = true;
                super.close();
            }
        };
        final PixelBuffer pixels = pattern(5, 5, false);
        new PngEncoder().encode(pixels, output);

        assertFalse(closed[0]);
        assertArrayEquals(encode(pixels), output.toByteArray());
    }

    /**
     * An image above the dimension limit is refused before anything is written.
     */
    @Test
    void testDimensionLimit()
    {
        final PixelBuffer wide = new PixelBuffer(PngDecoder.MAX_DIMENSION + 1, 1);
        final PixelBuffer high = new PixelBuffer(1, PngDecoder.MAX_DIMENSION + 1);
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final PngEncoder encoder = new PngEncoder();

        assertThrows(IllegalArgumentException.class, () -> encoder.encode(wide, output));
        assertThrows(IllegalArgumentException.class, () -> encoder.encode(high, output));
        assertEquals(0, output.size());
    }

    /**
     * An image above the pixel limit is refused, and one at the limit is written.
     *
     * @throws IOException If writing fails.
     */
    @Test
    void testPixelLimit() throws IOException
    {
        final PixelBuffer pixels = pattern(4, 3, true);
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final PngEncoder below = new PngEncoder(11);

        assertThrows(IllegalArgumentException.class, () -> below.encode(pixels, output));
        assertEquals(0, output.size());
        new PngEncoder(12).encode(pixels, output);
        assertTrue(output.size() > 0);
    }

    /**
     * Invalid arguments are refused.
     */
    @Test
    void testInvalid()
    {
        final PixelBuffer pixels = new PixelBuffer(1, 1);
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final PngEncoder encoder = new PngEncoder();

        assertThrows(IllegalArgumentException.class, () -> encoder.encode(null, output));
        assertThrows(IllegalArgumentException.class, () -> encoder.encode(pixels, null));
        assertThrows(IllegalArgumentException.class, () -> new PngEncoder(0));
    }
}
