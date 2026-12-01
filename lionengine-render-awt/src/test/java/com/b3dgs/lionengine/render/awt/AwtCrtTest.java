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
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.OutputFilter;

/**
 * Tests of {@link AwtCrt}: the scanlines on the rows of the logical frame, the curvature, the vignette and the aperture
 * grille, against a reference written from the formulas of ADR-0127 and ADR-0131 in double precision, at the default
 * parameters and tuned (REQ-FILTER-001, REQ-FILTER-005).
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
    /** Parameters of the reference: scanline, mask, curvature, vignette. */
    private static final double[] DEFAULTS =
    {
        FilterParameter.CRT_SCANLINE.defaultValue(),
        FilterParameter.CRT_MASK.defaultValue(),
        FilterParameter.CRT_CURVATURE.defaultValue(),
        FilterParameter.CRT_VIGNETTE.defaultValue()
    };

    /**
     * Computes the light of a target pixel from the formulas, in double precision, before the grille.
     *
     * @param x The target x.
     * @param y The target y, from the top.
     * @param frameHeight The logical frame height.
     * @param parameters The scanline, mask, curvature and vignette.
     * @return The light, {@code -1} outside the curved screen.
     */
    private static double light(int x, int y, int frameHeight, double[] parameters)
    {
        final double cx = (x + 0.5) / WIDTH * 2.0 - 1.0;
        final double cy = (HEIGHT - y - 0.5) / HEIGHT * 2.0 - 1.0;
        final double curvedX = cx * (1.0 + parameters[2] * cy * cy);
        final double curvedY = cy * (1.0 + parameters[2] * cx * cx);
        final double u = curvedX * 0.5 + 0.5;
        final double v = curvedY * 0.5 + 0.5;
        if (u < 0.0 || u > 1.0 || v < 0.0 || v > 1.0)
        {
            return -1.0;
        }
        final double position = (1.0 - v) * frameHeight;
        final double row = position - Math.floor(position);
        final double scan = 1.0 - parameters[0] * (0.5 - 0.5 * Math.sin(2.0 * Math.PI * row));
        final double vignette = 1.0 - parameters[3] * 0.5 * (curvedX * curvedX + curvedY * curvedY);
        return scan * vignette;
    }

    /**
     * Returns the factor of the grille on a channel.
     *
     * @param x The target x.
     * @param channel The channel: {@code 0} red, {@code 1} green, {@code 2} blue.
     * @param mask The strength of the grille.
     * @return {@code 1} for the channel the column keeps, {@code 1 - mask} otherwise.
     */
    private static double grille(int x, int channel, double mask)
    {
        return x % 3 == channel ? 1.0 : 1.0 - mask;
    }

    /**
     * Checks every pixel of a filtered uniform color against the reference: the color times the light and the grille
     * within one unit, black outside the curved screen, opaque.
     *
     * @param color The uniform source color.
     * @param target The filtered pixels.
     * @param parameters The scanline, mask, curvature and vignette.
     */
    private static void assertReference(int color, int[] target, double[] parameters)
    {
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                final double light = light(x, y, FRAME_HEIGHT, parameters);
                final int pixel = target[y * WIDTH + x];
                assertEquals(0xFF, pixel >>> 24);
                if (light < 0.0)
                {
                    assertEquals(BLACK, pixel, x + "," + y);
                }
                else
                {
                    for (int channel = 0; channel < 3; channel++)
                    {
                        final int shift = 16 - 8 * channel;
                        final double expected = (color >> shift & 0xFF) * light * grille(x, channel, parameters[1]);
                        assertChannel(expected, pixel >> shift & 0xFF, x, y);
                    }
                }
            }
        }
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

        assertReference(0xFFC08040, target, DEFAULTS);
    }

    /**
     * With tuned parameters, every pixel is the reference of these parameters; set back to their defaults, the image
     * is the default one again (ADR-0131).
     */
    @Test
    void testTuned()
    {
        final AwtCrt crt = new AwtCrt(FRAME_HEIGHT);
        final int[] target = new int[WIDTH * HEIGHT];
        crt.setParameter(FilterParameter.CRT_SCANLINE.name(), 0.6F);
        crt.setParameter(FilterParameter.CRT_MASK.name(), 0.5F);
        crt.setParameter(FilterParameter.CRT_CURVATURE.name(), 0.2F);
        crt.setParameter(FilterParameter.CRT_VIGNETTE.name(), 0.5F);

        crt.apply(fill(0xFFE0A060), WIDTH, HEIGHT, target, WIDTH, HEIGHT);

        assertReference(0xFFE0A060, target, new double[]
        {
            0.6F, 0.5F, 0.2F, 0.5F
        });
        for (final FilterParameter parameter : FilterParameter.standard(OutputFilter.CRT))
        {
            crt.setParameter(parameter.name(), parameter.defaultValue());
        }
        final int[] reset = new int[WIDTH * HEIGHT];
        final int[] fresh = new int[WIDTH * HEIGHT];
        crt.apply(fill(0xFFE0A060), WIDTH, HEIGHT, reset, WIDTH, HEIGHT);
        new AwtCrt(FRAME_HEIGHT).apply(fill(0xFFE0A060), WIDTH, HEIGHT, fresh, WIDTH, HEIGHT);
        assertTrue(Arrays.equals(fresh, reset));
    }

    /**
     * The grille at full strength keeps only red in the first column of each group, green in the second, blue in the
     * third, from the left; without scanline, curvature and vignette, white becomes the three primaries; an unknown
     * parameter is refused.
     */
    @Test
    void testMask()
    {
        final AwtCrt crt = new AwtCrt(FRAME_HEIGHT);
        crt.setParameter("mask", 1.0F);
        crt.setParameter("scanline", 0.0F);
        crt.setParameter("curvature", 0.0F);
        crt.setParameter("vignette", 0.0F);
        final int[] target = new int[WIDTH * HEIGHT];

        crt.apply(fill(WHITE), WIDTH, HEIGHT, target, WIDTH, HEIGHT);

        final int row = HEIGHT / 2 * WIDTH;
        assertEquals(0xFFFF0000, target[row]);
        assertEquals(0xFF00FF00, target[row + 1]);
        assertEquals(0xFF0000FF, target[row + 2]);
        assertEquals(0xFFFF0000, target[row + 3]);
        assertEquals(0xFF0000FF, target[row + WIDTH - 2]);
        assertThrows(IllegalArgumentException.class, () -> crt.setParameter("unknown", 0.0F));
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
     * A pass allocates nothing, with the grille on, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testAllocatesNothing()
    {
        final AwtCrt crt = new AwtCrt(FRAME_HEIGHT);
        crt.setParameter("mask", 0.5F);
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
