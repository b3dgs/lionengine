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
package com.b3dgs.lionengine.graphics.imageio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.graphics.PngEncoder;

/**
 * Tests {@link ImageIoDecoder} on the formats that {@link PngDecoder} does not read (REQ-SPRITE-009, ADR-0054,
 * ADR-0105).
 */
final class ImageIoDecoderTest
{
    /** Pixels of a 3 by 2 opaque image. */
    private static final int[] OPAQUE =
    {
        0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFFFF, 0xFF000000, 0xFF808080
    };
    /** A GIF image of one opaque white pixel. */
    private static final String GIF_OPAQUE = "R0lGODlhAQABAIAAAP///wAAACwAAAAAAQABAAACAkQBADs=";
    /** A GIF image of one transparent pixel. */
    private static final String GIF_TRANSPARENT = "R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7";
    /** Largest difference of a color channel after JPEG compression, on flat colors. */
    private static final int JPEG_TOLERANCE = 40;

    /**
     * Decodes bytes.
     *
     * @param bytes The encoded image.
     * @return The pixels.
     * @throws IOException If reading fails.
     */
    private static PixelBuffer decode(byte[] bytes) throws IOException
    {
        return new ImageIoDecoder().decode(new ByteArrayInputStream(bytes));
    }

    /**
     * Encodes an image of {@link #OPAQUE} pixels, enlarged to a block per pixel so that lossy formats keep colors.
     *
     * @param format The format name.
     * @param block The side of a block in pixels.
     * @return The bytes.
     * @throws IOException If encoding fails.
     */
    private static byte[] encodeBlocks(String format, int block) throws IOException
    {
        final int width = 3 * block;
        final int height = 2 * block;
        final int[] argb = new int[width * height];
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                argb[y * width + x] = OPAQUE[y / block * 3 + x / block];
            }
        }
        return ImageBytes.encode(ImageBytes.image(BufferedImage.TYPE_INT_RGB, width, height, argb), format);
    }

    /**
     * Encodes pixels with {@link PngEncoder}.
     *
     * @param pixels The pixels.
     * @return The PNG stream.
     * @throws IOException If writing fails.
     */
    private static byte[] encodePng(PixelBuffer pixels) throws IOException
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        PngEncoder.encode(pixels, output);
        return output.toByteArray();
    }

    /**
     * A PNG file written by {@link PngEncoder}, opaque (RGB), is read by ImageIO to the same pixels as by
     * {@link PngDecoder} (REQ-FE-004).
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testPngEncoderOpaque() throws IOException
    {
        final PixelBuffer image = new PixelBuffer(3, 2);
        image.setPixels(OPAQUE);
        final byte[] png = encodePng(image);

        assertArrayEquals(OPAQUE, decode(png).copyPixels());
        assertArrayEquals(OPAQUE, new PngDecoder().decode(new ByteArrayInputStream(png)).copyPixels());
    }

    /**
     * A PNG file written by {@link PngEncoder}, translucent (RGBA), is read by ImageIO to the same pixels, with
     * straight alpha (REQ-FE-004).
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testPngEncoderTranslucent() throws IOException
    {
        final int[] argb =
        {
            0x80FF0000, 0xFF00FF00, 0x400000FF, 0x00000000, 0xFFFFFFFF, 0x80808080
        };
        final PixelBuffer image = new PixelBuffer(3, 2);
        image.setPixels(argb);

        assertArrayEquals(argb, decode(encodePng(image)).copyPixels());
    }

    /**
     * A BMP image decodes to the exact pixels, with alpha 255.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testBmp() throws IOException
    {
        final byte[] bmp = ImageBytes.encode(ImageBytes.image(BufferedImage.TYPE_INT_RGB, 3, 2, OPAQUE), "bmp");

        assertArrayEquals(OPAQUE, decode(bmp).copyPixels());
    }

    /**
     * A JPEG image decodes with its size, opaque, and colors close to the original ones.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testJpeg() throws IOException
    {
        final int block = 16;
        final PixelBuffer pixels = decode(encodeBlocks("jpg", block));

        assertEquals(3 * block, pixels.getWidth());
        assertEquals(2 * block, pixels.getHeight());
        for (int index = 0; index < OPAQUE.length; index++)
        {
            final int actual = pixels.getPixel(index % 3 * block + block / 2, index / 3 * block + block / 2);
            assertEquals(0xFF, actual >>> 24);
            for (int shift = 0; shift <= 16; shift += 8)
            {
                assertTrue(Math.abs((actual >> shift & 0xFF) - (OPAQUE[index] >> shift & 0xFF)) < JPEG_TOLERANCE);
            }
        }
    }

    /**
     * A GIF image decodes, with alpha 255 for an opaque pixel and 0 for a transparent one.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testGif() throws IOException
    {
        final PixelBuffer opaque = decode(Base64.getDecoder().decode(GIF_OPAQUE));
        final PixelBuffer transparent = decode(Base64.getDecoder().decode(GIF_TRANSPARENT));

        assertEquals(0xFFFFFFFF, opaque.getPixel(0, 0));
        assertEquals(0, transparent.getPixel(0, 0) >>> 24);
    }

    /**
     * The width limit is applied from the header, whatever the pixel limit.
     *
     * @throws IOException If encoding fails.
     */
    @Test
    void testPixelLimitFromHeader() throws IOException
    {
        final byte[] bytes = encodeBlocks("bmp", 2);
        final ImageIoDecoder decoder = new ImageIoDecoder(6 * 4 - 1);
        final InputStream input = new ByteArrayInputStream(bytes);

        assertThrows(ImageDecodingException.class, () -> decoder.decode(input));
        assertEquals(6, new ImageIoDecoder(6 * 4).decode(new ByteArrayInputStream(bytes)).getWidth());
    }

    /**
     * A truncated image is a decoding error, not an I/O failure.
     *
     * @throws IOException If encoding fails.
     */
    @Test
    void testTruncated() throws IOException
    {
        final byte[] bytes = encodeBlocks("jpg", 16);
        final InputStream input = new ByteArrayInputStream(Arrays.copyOf(bytes, bytes.length / 2));

        final ImageIoDecoder decoder = new ImageIoDecoder();

        assertThrows(ImageDecodingException.class, () -> decoder.decode(input));
    }

    /**
     * A failure of the stream after the format was recognized is reported as the original {@link IOException}.
     *
     * @throws IOException If encoding fails.
     */
    @Test
    void testFailureAfterHeader() throws IOException
    {
        final byte[] bytes = encodeBlocks("bmp", 16);
        final IOException failure = new IOException("Disk gone");
        final InputStream input = new InputStream()
        {
            private int position;

            @Override
            public int read() throws IOException
            {
                if (position >= bytes.length / 2)
                {
                    throw failure;
                }
                return bytes[position++] & 0xFF;
            }
        };

        final ImageIoDecoder decoder = new ImageIoDecoder();

        assertSame(failure, assertThrows(IOException.class, () -> decoder.decode(input)));
    }

    /**
     * A failure of the stream while the format is looked up is not hidden behind an unknown format.
     */
    @Test
    void testFailureAtStart()
    {
        final IOException failure = new IOException("Disk gone");
        final InputStream input = new InputStream()
        {
            @Override
            public int read() throws IOException
            {
                throw failure;
            }

            @Override
            public int read(byte[] buffer, int offset, int length) throws IOException
            {
                throw failure;
            }
        };

        final ImageIoDecoder decoder = new ImageIoDecoder();

        assertSame(failure, assertThrows(IOException.class, () -> decoder.decode(input)));
    }

    /**
     * The pixel limit must be positive.
     */
    @Test
    void testLimitInvalid()
    {
        assertThrows(IllegalArgumentException.class, () -> new ImageIoDecoder(0));
        assertThrows(IllegalArgumentException.class, () -> new ImageIoDecoder(-1));
    }
}
