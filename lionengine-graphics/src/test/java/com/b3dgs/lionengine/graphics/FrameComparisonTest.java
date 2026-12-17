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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test of {@link FrameComparison} (reference-checks.md batch 1, REQ-FE-005, ADR-0432): the same frame, one pixel
 * changed, tolerance and share, the mask, another size, the largest differences and box, the picture of the differences
 * and the refusals.
 */
final class FrameComparisonTest
{
    /** The width of the pictures. */
    private static final int WIDTH = 4;
    /** The height of the pictures. */
    private static final int HEIGHT = 3;
    /** A pixel of the picture. */
    private static final int BASE = 0xFF204060;

    /**
     * Creates a picture of one color.
     *
     * @param width The width.
     * @param height The height.
     * @param argb The pixel.
     * @return The picture.
     */
    private static PixelBuffer picture(int width, int height, int argb)
    {
        final PixelBuffer buffer = new PixelBuffer(width, height);
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                buffer.setPixel(x, y, argb);
            }
        }
        return buffer;
    }

    /**
     * Test the same frame passes, with every pixel compared.
     */
    @Test
    void testSame()
    {
        final PixelBuffer reference = picture(WIDTH, HEIGHT, BASE);
        final FrameDifference result = new FrameComparison().compare(reference.copyPixels(),
                                                                     WIDTH,
                                                                     HEIGHT,
                                                                     reference,
                                                                     null);

        assertTrue(result.passed());
        assertEquals("", result.reason());
        assertTrue(result.isSameSize());
        assertEquals(new FrameDifference.Counts(12L, 0L, 0L), result.pixels());
        assertEquals(0.0, result.getShare());
        assertTrue(result.box().isEmpty());
        assertEquals(new FrameDifference.Largest(0, 0, 0, 0), result.largest());
    }

    /**
     * Test one pixel changed fails, passes at a share that allows it, and within a tolerance of its difference; the
     * largest differences and the box.
     */
    @Test
    void testOnePixel()
    {
        final PixelBuffer reference = picture(WIDTH, HEIGHT, BASE);
        final PixelBuffer actual = picture(WIDTH, HEIGHT, BASE);
        actual.setPixel(2, 1, 0xFF2A4060);

        final FrameDifference exact = new FrameComparison().compare(actual, reference, null);
        assertFalse(exact.passed());
        assertTrue(exact.reason().contains("1 of 12"), exact.reason());
        assertEquals(1L, exact.pixels().different());
        assertEquals(new FrameDifference.Box(2, 1, 1, 1), exact.box());
        assertEquals(new FrameDifference.Largest(0x0A, 0, 0, 0), exact.largest());
        assertEquals(1.0 / 12.0, exact.getShare());

        assertTrue(new FrameComparison(0, 0, 0, 0, 0.1).compare(actual, reference, null).passed());
        assertFalse(new FrameComparison(0, 0, 0, 0, 0.08).compare(actual, reference, null).passed());
        assertTrue(new FrameComparison(10, 0, 0, 0, 0.0).compare(actual, reference, null).passed());
        assertFalse(new FrameComparison(9, 0, 0, 0, 0.0).compare(actual, reference, null).passed());
    }

    /**
     * Test the channels are compared apart, with the box of several pixels.
     */
    @Test
    void testChannels()
    {
        final PixelBuffer reference = picture(WIDTH, HEIGHT, 0xFF808080);
        final PixelBuffer actual = picture(WIDTH, HEIGHT, 0xFF808080);
        actual.setPixel(0, 0, 0xF0808080);
        actual.setPixel(3, 2, 0xFF808A80);
        actual.setPixel(1, 1, 0xFF8080A0);
        actual.setPixel(1, 2, 0xFF908080);

        final FrameDifference result = new FrameComparison().compare(actual, reference, null);

        assertEquals(new FrameDifference.Largest(0x10, 0x0A, 0x20, 0x0F), result.largest());
        assertEquals(new FrameDifference.Box(0, 0, 4, 3), result.box());
        assertEquals(4L, result.pixels().different());
        assertTrue(new FrameComparison(0x10, 0x0A, 0x20, 0x0F, 0.0).compare(actual, reference, null).passed());
        assertFalse(new FrameComparison(0x10, 0x09, 0x20, 0x0F, 0.0).compare(actual, reference, null).passed());
        assertFalse(new FrameComparison(0x10, 0x0A, 0x20, 0x0E, 0.0).compare(actual, reference, null).passed());
    }

    /**
     * Test a masked pixel is ignored, even when it differs, and counted.
     */
    @Test
    void testMask()
    {
        final PixelBuffer reference = picture(WIDTH, HEIGHT, BASE);
        final PixelBuffer actual = picture(WIDTH, HEIGHT, BASE);
        actual.setPixel(0, 0, 0xFFFFFFFF);
        final PixelBuffer mask = picture(WIDTH, HEIGHT, 0xFF000000);
        mask.setPixel(0, 0, 0x00FFFFFF);

        final FrameDifference result = new FrameComparison().compare(actual, reference, mask);

        assertTrue(result.passed());
        assertEquals(new FrameDifference.Counts(11L, 1L, 0L), result.pixels());
        assertFalse(new FrameComparison().compare(actual, reference, picture(WIDTH, HEIGHT, 0x01000000)).passed());

        final PixelBuffer all = picture(WIDTH, HEIGHT, 0x00000000);
        final FrameDifference none = new FrameComparison().compare(actual, reference, all);
        assertTrue(none.passed());
        assertEquals(new FrameDifference.Counts(0L, 12L, 0L), none.pixels());
        assertEquals(0.0, none.getShare());
    }

    /**
     * Test another size fails with its reason and no exception, nothing else compared.
     */
    @Test
    void testOtherSize()
    {
        final PixelBuffer reference = picture(WIDTH, HEIGHT, BASE);
        final PixelBuffer actual = picture(WIDTH + 1, HEIGHT, BASE);

        final FrameDifference result = new FrameComparison(255, 255, 255, 255, 1.0).compare(actual, reference, null);

        assertFalse(result.passed());
        assertFalse(result.isSameSize());
        assertEquals("Size 5 x 3 differs from the reference 4 x 3", result.reason());
        assertEquals(new FrameDifference.Size(WIDTH + 1, HEIGHT), result.actual());
        assertEquals(new FrameDifference.Size(WIDTH, HEIGHT), result.reference());
        assertEquals(new FrameDifference.Counts(0L, 0L, 0L), result.pixels());
        final int[] wide = actual.copyPixels();
        final FrameComparison exact = new FrameComparison();
        assertThrows(IllegalArgumentException.class, () -> exact.difference(wide, WIDTH + 1, HEIGHT, reference, null));
    }

    /**
     * Test the picture of the differences: red, blue and grey at a quarter of the brightness.
     */
    @Test
    void testDifference()
    {
        final PixelBuffer reference = picture(WIDTH, HEIGHT, 0xFF808080);
        reference.setPixel(3, 2, 0xFFFFFFFF);
        final PixelBuffer actual = picture(WIDTH, HEIGHT, 0xFF808080);
        actual.setPixel(1, 1, 0xFF000000);
        actual.setPixel(3, 2, 0xFFFFFFFF);
        final PixelBuffer mask = picture(WIDTH, HEIGHT, 0xFF000000);
        mask.setPixel(0, 0, 0x00000000);

        final PixelBuffer picture = new FrameComparison().difference(actual.copyPixels(), WIDTH, HEIGHT, reference, mask);

        assertEquals(WIDTH, picture.getWidth());
        assertEquals(HEIGHT, picture.getHeight());
        assertEquals(0xFFFF0000, picture.getPixel(1, 1));
        assertEquals(0xFF0000FF, picture.getPixel(0, 0));
        assertEquals(0xFF202020, picture.getPixel(2, 2));
        assertEquals(0xFF3F3F3F, picture.getPixel(3, 2));
    }

    /**
     * Test the settings and their refusals.
     */
    @Test
    void testRefusals()
    {
        final PixelBuffer reference = picture(WIDTH, HEIGHT, BASE);
        final int[] pixels = reference.copyPixels();
        final FrameComparison comparison = new FrameComparison(1, 2, 3, 4, 0.5);
        assertEquals(1, comparison.getRed());
        assertEquals(2, comparison.getGreen());
        assertEquals(3, comparison.getBlue());
        assertEquals(4, comparison.getAlpha());
        assertEquals(0.5, comparison.getMaxShare());

        assertThrows(IllegalArgumentException.class, () -> new FrameComparison(-1, 0, 0, 0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new FrameComparison(0, 256, 0, 0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new FrameComparison(0, 0, 256, 0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new FrameComparison(0, 0, 0, -1, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new FrameComparison(0, 0, 0, 0, -0.1));
        assertThrows(IllegalArgumentException.class, () -> new FrameComparison(0, 0, 0, 0, 1.1));
        assertThrows(IllegalArgumentException.class, () -> new FrameComparison(0, 0, 0, 0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> comparison.compare((int[]) null, WIDTH, HEIGHT, reference, null));
        assertThrows(IllegalArgumentException.class, () -> comparison.compare(pixels, WIDTH, HEIGHT, null, null));
        assertThrows(IllegalArgumentException.class, () -> comparison.compare((PixelBuffer) null, reference, null));
        assertThrows(IllegalArgumentException.class, () -> comparison.compare(pixels, 0, HEIGHT, reference, null));
        assertThrows(IllegalArgumentException.class, () -> comparison.compare(pixels, WIDTH, -1, reference, null));
        final int[] shorter = new int[WIDTH * HEIGHT - 1];
        final PixelBuffer tall = picture(WIDTH, HEIGHT + 1, 0);
        final PixelBuffer wideMask = picture(WIDTH + 1, HEIGHT, 0);
        assertThrows(IllegalArgumentException.class, () -> comparison.compare(shorter, WIDTH, HEIGHT, reference, null));
        assertThrows(IllegalArgumentException.class, () -> comparison.compare(pixels, WIDTH, HEIGHT, reference, tall));
        assertThrows(IllegalArgumentException.class,
                     () -> comparison.difference(pixels, WIDTH, HEIGHT, reference, wideMask));
    }
}
