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

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link AwtTints}: the texels laid together have the colors of the formulas of {@link AwtScaled} applied to
 * each channel alone, however many there are and on however many pieces of rows (ADR-0253, ADR-0300, REQ-PERF-001).
 */
final class AwtTintsTest
{
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Pixels of the frame. */
    private static final int PIXELS = 4 * AwtTints.CAPACITY;
    /** Alphas of the texels. */
    private static final int[] ALPHAS =
    {
        0, 1, 2, 90, 254, 255, 255, 255
    };
    /** Tints of the entries. */
    private static final int[] TINTS =
    {
        0xFFFFFFFF, 0xFFC0A080, 0xFF0001FE
    };
    /** Opacities of the entries. */
    private static final int[] OPACITIES =
    {
        1, 2, 100, 191, 254, 255
    };

    /**
     * Returns a pixel laid over another, each channel by the formula of Java2D.
     *
     * @param target The pixel of the frame.
     * @param source The texel.
     * @param argb The tint.
     * @param extra The opacity of the entry.
     * @param unit {@code true} for an entry at its own size.
     * @return The colors.
     */
    private static int expected(int target, int source, int argb, int extra, boolean unit)
    {
        final int alpha = source >>> 24;
        final int covered = AwtScaled.multiply(extra, alpha);
        int result = 0;
        for (int shift = 0; shift < 24; shift += 8)
        {
            final double scale = (float) ((argb >> shift & 0xFF) / 255.0);
            final int color = (int) ((source >> shift & 0xFF) * scale);
            final int part = unit
                ? AwtScaled.multiply(covered, color)
                : AwtScaled.multiply(extra, AwtScaled.multiply(alpha, color));
            result |= part + AwtScaled.multiply(255 - covered, target >> shift & 0xFF) << shift;
        }
        return result;
    }

    /** Random source. */
    private final SplittableRandom random = new SplittableRandom(20270102L);
    /** Texels tested. */
    private final AwtTints tints = new AwtTints();

    /**
     * Creates the test.
     */
    AwtTintsTest()
    {
        super();
    }

    /**
     * Returns random pixels.
     *
     * @return The pixels.
     */
    private int[] pixels()
    {
        final int[] pixels = new int[PIXELS];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = ALPHAS[random.nextInt(ALPHAS.length)] << 24 | random.nextInt(1 << 24);
        }
        return pixels;
    }

    /**
     * Lays pieces of a row with a gap between them, and checks each pixel of the frame.
     *
     * @param length The length of a piece.
     * @param gap The pixels left between two pieces.
     * @param argb The tint.
     * @param extra The opacity.
     * @param unit {@code true} for an entry at its own size.
     */
    private void check(int length, int gap, int argb, int extra, boolean unit)
    {
        final int[] texels = pixels();
        final int[] frame = pixels();
        final int[] expected = frame.clone();
        final int[] map = new int[PIXELS];
        for (int i = 0; i < map.length; i++)
        {
            map[i] = map.length - 1 - i;
        }
        tints.start(frame, argb, extra);
        for (int start = 0; start + length <= PIXELS; start += length + gap)
        {
            if (unit)
            {
                tints.addUnit(texels, start, start, length);
            }
            else
            {
                tints.addScaled(texels, 0, map, start, start, length);
            }
            for (int i = start; i < start + length; i++)
            {
                expected[i] = expected(expected[i], texels[unit ? i : map[i]], argb, extra, unit);
            }
        }
        if (unit)
        {
            tints.finishUnit();
        }
        else
        {
            tints.finishScaled();
        }

        for (int i = 0; i < PIXELS; i++)
        {
            final int pixel = i;
            assertEquals(expected[i] & RGB,
                         frame[i] & RGB,
                         () -> "Pixel " + pixel + ", tint " + Integer.toHexString(argb) + ", opacity " + extra);
        }
    }

    /**
     * The factor of every tint channel gives every channel the product of Java2D: the channel times the scale, in
     * single precision, truncated.
     */
    @Test
    void testFactor()
    {
        for (int tint = 0; tint < 256; tint++)
        {
            final double scale = (float) (tint / 255.0);
            final int factor = AwtTints.factor(tint);
            for (int channel = 0; channel < 256; channel++)
            {
                final int expected = (int) (channel * scale);
                final int color = 0x5A000000 | channel << 16 | channel << 8 | channel;

                assertEquals(0x5A000000 | expected << 16 | expected << 8 | expected,
                             AwtTints.tint(color, factor, factor, factor));
            }
        }
    }

    /**
     * Pieces of every length, that follow each other or not, that fill the array by their texels or by their number,
     * are laid with each tint and opacity, and the pixels between them are left.
     *
     * @param length The length of a piece.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        1, 3, 16, 64, 1000, AwtTints.CAPACITY
    })
    void testPieces(int length)
    {
        for (final int argb : TINTS)
        {
            for (final int extra : OPACITIES)
            {
                check(length, 0, argb, extra, true);
                check(length, 5, argb, extra, true);
                check(length, 0, argb, extra, false);
                check(length, 5, argb, extra, false);
            }
        }
    }
}
