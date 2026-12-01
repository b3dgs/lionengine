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
package com.b3dgs.lionengine.render.awt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Tests of {@link AwtCrt}: the scanlines on the rows of the logical frame, the curvature and the vignette, against a
 * reference written from the formulas of ADR-0127 in double precision (REQ-FILTER-001).
 */
final class AwtCrtTest
{
    /** Logical frame width. */
    private static final int FRAME_WIDTH = 32;
    /** Logical frame height. */
    private static final int FRAME_HEIGHT = 24;
    /** Width at a scale of 2. */
    private static final int WIDTH = FRAME_WIDTH * 2;
    /** Height at a scale of 2. */
    private static final int HEIGHT = FRAME_HEIGHT * 2;
    /** Opaque white. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Opaque black. */
    private static final int BLACK = 0xFF000000;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Computes the light of a target pixel from the formulas, in double precision.
     *
     * @param x The target x.
     * @param y The target y, from the top.
     * @param width The target width.
     * @param height The target height.
     * @param frameHeight The logical frame height.
     * @return The light, {@code -1} outside the curved screen.
     */
    private static double light(int x, int y, int width, int height, int frameHeight)
    {
        final double cx = (x + 0.5) / width * 2.0 - 1.0;
        final double cy = (height - y - 0.5) / height * 2.0 - 1.0;
        final double curvedX = cx * (1.0 + AwtCrt.CURVATURE * cy * cy);
        final double curvedY = cy * (1.0 + AwtCrt.CURVATURE * cx * cx);
        final double u = curvedX * 0.5 + 0.5;
        final double v = curvedY * 0.5 + 0.5;
        if (u < 0.0 || u > 1.0 || v < 0.0 || v > 1.0)
        {
            return -1.0;
        }
        final double position = (1.0 - v) * frameHeight;
        final double row = position - Math.floor(position);
        final double scan = 1.0 - AwtCrt.SCANLINE * (0.5 - 0.5 * Math.sin(2.0 * Math.PI * row));
        final double vignette = 1.0 - AwtCrt.VIGNETTE * 0.5 * (curvedX * curvedX + curvedY * curvedY);
        return scan * vignette;
    }

    /**
     * Creates a uniform image.
     *
     * @param color The color.
     * @return The pixels, {@link #WIDTH} by {@link #HEIGHT}.
     */
    private static int[] fill(int color)
    {
        final int[] pixels = new int[WIDTH * HEIGHT];
        Arrays.fill(pixels, color);
        return pixels;
    }

    /**
     * On a uniform gray, every pixel is the gray times the light of the reference, within one unit, black outside the
     * curved screen, opaque.
     */
    @Test
    void testReference()
    {
        final int[] target = new int[WIDTH * HEIGHT];
        new AwtCrt(FRAME_HEIGHT).apply(fill(0xFFC08040), WIDTH, HEIGHT, target, WIDTH, HEIGHT);

        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                final double light = light(x, y, WIDTH, HEIGHT, FRAME_HEIGHT);
                final int pixel = target[y * WIDTH + x];
                assertEquals(0xFF, pixel >>> 24);
                if (light < 0.0)
                {
                    assertEquals(BLACK, pixel, x + "," + y);
                }
                else
                {
                    assertChannel(0xC0 * light, pixel >> 16 & 0xFF, x, y);
                    assertChannel(0x80 * light, pixel >> 8 & 0xFF, x, y);
                    assertChannel(0x40 * light, pixel & 0xFF, x, y);
                }
            }
        }
    }

    /**
     * Checks a channel against its reference value within one unit.
     *
     * @param expected The reference value.
     * @param actual The channel.
     * @param x The target x.
     * @param y The target y.
     */
    private static void assertChannel(double expected, int actual, int x, int y)
    {
        assertTrue(Math.abs(expected - actual) <= 1.0, () -> actual + " instead of " + expected + " at " + x + "," + y);
    }

    /**
     * At a scale of 2, the upper row of each logical row keeps its color and the lower one is darkened by the scanline;
     * the corners are cut by the curvature; the edges are darkened by the vignette.
     */
    @Test
    void testLook()
    {
        final int[] target = new int[WIDTH * HEIGHT];
        new AwtCrt(FRAME_HEIGHT).apply(fill(WHITE), WIDTH, HEIGHT, target, WIDTH, HEIGHT);

        assertEquals(WHITE, target[HEIGHT / 2 * WIDTH + WIDTH / 2]);
        assertEquals(0xFFB2B2B2, target[(HEIGHT / 2 + 1) * WIDTH + WIDTH / 2]);
        assertEquals(BLACK, target[0]);
        assertEquals(BLACK, target[WIDTH * HEIGHT - 1]);
        final int edge = target[HEIGHT / 2 * WIDTH] & 0xFF;
        assertTrue(edge > 0xD0 && edge < 0xF8, () -> Integer.toHexString(edge));
    }

    /**
     * The source pixel under the curved coordinate is taken nearest-neighbor: near the center the image is not moved,
     * toward the edges it is pulled outward.
     */
    @Test
    void testCurvature()
    {
        final int[] source = fill(BLACK);
        for (int y = 0; y < HEIGHT; y++)
        {
            source[y * WIDTH + 1] = WHITE;
        }
        final int[] target = new int[WIDTH * HEIGHT];
        new AwtCrt(FRAME_HEIGHT).apply(source, WIDTH, HEIGHT, target, WIDTH, HEIGHT);

        assertTrue((target[HEIGHT / 2 * WIDTH + 1] & 0xFF) > 0xC0);
        assertEquals(BLACK, target[HEIGHT / 2 * WIDTH + 2]);
        assertEquals(BLACK, target[2 * WIDTH + 1]);
    }

    /**
     * A target of another size than the source, or a buffer smaller than its size, is refused.
     */
    @Test
    void testSizes()
    {
        final AwtCrt crt = new AwtCrt(FRAME_HEIGHT);
        final int[] small = new int[4];
        final int[] large = new int[WIDTH * HEIGHT];
        assertThrows(IllegalArgumentException.class, () -> crt.apply(small, 2, 2, large, 4, 4));
        assertThrows(IllegalArgumentException.class, () -> crt.apply(small, 2, 1, small, 2, 2));
        assertThrows(IllegalArgumentException.class, () -> crt.apply(small, 4, 4, large, 4, 4));
        assertThrows(IllegalArgumentException.class, () -> crt.apply(large, 4, 4, small, 4, 4));
    }

    /**
     * A pass allocates nothing, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testAllocatesNothing()
    {
        final AwtCrt crt = new AwtCrt(FRAME_HEIGHT);
        final int[] source = fill(WHITE);
        final int[] target = new int[WIDTH * HEIGHT];
        for (int i = 0; i < 20; i++)
        {
            crt.apply(source, WIDTH, HEIGHT, target, WIDTH, HEIGHT);
        }

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 10; i++)
            {
                crt.apply(source, WIDTH, HEIGHT, target, WIDTH, HEIGHT);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
