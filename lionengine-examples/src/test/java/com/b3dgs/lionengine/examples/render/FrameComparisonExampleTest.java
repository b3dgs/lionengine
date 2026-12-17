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
package com.b3dgs.lionengine.examples.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.FrameDifference;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;

/**
 * Test of {@link FrameComparisonExample}: a frame drawn twice, one pixel changed, a mask over the score, the picture of
 * the differences written (reference-checks.md batch 1, REQ-FE-005, ADR-0432).
 */
final class FrameComparisonExampleTest
{
    /** The pixel of the ground changed. */
    private static final int CHANGED = 20 * FrameComparisonExample.WIDTH / 2 + 3;

    /**
     * Test a frame drawn twice passes.
     */
    @Test
    void testSame()
    {
        final PixelBuffer reference = FrameComparisonExample.reference(FrameComparisonExample.draw(0));
        final FrameDifference result = FrameComparisonExample.check(FrameComparisonExample.draw(0), reference, null);

        assertTrue(result.passed(), result.reason());
        assertEquals(FrameComparisonExample.WIDTH * FrameComparisonExample.HEIGHT, result.pixels().compared());
    }

    /**
     * Test one pixel changed fails, with its place.
     */
    @Test
    void testOnePixelChanged()
    {
        final PixelBuffer reference = FrameComparisonExample.reference(FrameComparisonExample.draw(0));
        final int[] frame = FrameComparisonExample.draw(0);
        frame[CHANGED] = 0xFFFF00FF;

        final FrameDifference result = FrameComparisonExample.check(frame, reference, null);

        assertFalse(result.passed());
        assertEquals(1L, result.pixels().different());
        assertEquals(new FrameDifference.Box(CHANGED % FrameComparisonExample.WIDTH,
                                             CHANGED / FrameComparisonExample.WIDTH,
                                             1,
                                             1),
                     result.box());
    }

    /**
     * Test a mask over the score: another score passes with the mask, fails without, and the picture of the
     * differences is written as a PNG.
     *
     * @throws IOException If the picture cannot be written or read.
     */
    @Test
    void testMaskedScore() throws IOException
    {
        final PixelBuffer reference = FrameComparisonExample.reference(FrameComparisonExample.draw(0));
        final PixelBuffer mask = FrameComparisonExample.createScoreMask();
        final int[] frame = FrameComparisonExample.draw(7);

        assertFalse(FrameComparisonExample.check(frame, reference, null).passed());
        final FrameDifference masked = FrameComparisonExample.check(frame, reference, mask);
        assertTrue(masked.passed(), masked.reason());
        assertEquals(FrameComparisonExample.SCORE_WIDTH * FrameComparisonExample.SCORE_HEIGHT,
                     masked.pixels().masked());

        frame[CHANGED] = 0xFFFF00FF;
        final ByteArrayOutputStream png = new ByteArrayOutputStream();
        FrameComparisonExample.writeDifference(frame, reference, mask, png);
        final PixelBuffer picture = new PngDecoder().decode(new ByteArrayInputStream(png.toByteArray()));

        assertEquals(FrameComparisonExample.WIDTH, picture.getWidth());
        assertEquals(0xFF0000FF, picture.getPixel(0, 0));
        assertEquals(0xFFFF0000, picture.getPixel(CHANGED % FrameComparisonExample.WIDTH,
                                                   CHANGED / FrameComparisonExample.WIDTH));
    }
}
