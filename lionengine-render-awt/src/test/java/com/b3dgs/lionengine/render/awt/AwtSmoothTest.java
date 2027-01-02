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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureSampling;

/**
 * Tests of {@link AwtSmooth}: the texels mixed, the reduced images and their rank, and the entries of a smooth texture,
 * which allocate nothing in steady state (ADR-0643, REQ-SPRITE-025, REQ-PERF-001).
 */
final class AwtSmoothTest
{
    /** Side of the textures drawn. */
    private static final int SIDE = 16;
    /** Frames per measured round. */
    private static final int FRAMES = 20;
    /** Frames drawn before the measure. */
    private static final int WARM_UP = 500;
    /** Bytes tolerated: the clip set once per frame, as in {@link AwtFrameAllocationTest}. */
    private static final long ALLOCATION_TOLERANCE = 4096L;

    /**
     * The center of a texel is its color, half-way between two is their mean, and the edge is kept beyond the texture.
     */
    @Test
    void testMixed()
    {
        final AwtSmooth smooth = new AwtSmooth(new int[]
        {
            0xFF000000, 0xFF0000FF, 0xFF00FF00, 0xFFFF0000
        }, 2, 2);

        assertEquals(0xFF000000, smooth.read(0.5, 0.5, 0.0));
        assertEquals(0xFFFF0000, smooth.read(1.5, 1.5, 0.0));
        assertEquals(0xFF000080, smooth.read(1.0, 0.5, 0.0));
        assertEquals(0xFF008000, smooth.read(0.5, 1.0, 0.0));
        assertEquals(0xFF000000, smooth.read(0.0, -3.0, 0.0));
        assertEquals(0xFF0000FF, smooth.read(9.0, 0.0, 0.0));
    }

    /**
     * A transparent texel gives its opacity only: the color of its neighbor is kept.
     */
    @Test
    void testTransparent()
    {
        final AwtSmooth smooth = new AwtSmooth(new int[]
        {
            0xFFFFFFFF, 0x00FF0000
        }, 2, 1);

        assertEquals(0x80FFFFFF, smooth.read(1.0, 0.5, 0.0));
        assertEquals(0x80FFFFFF, smooth.read(0.5, 0.5, 1.0));
        assertEquals(0x00000000, smooth.read(1.5, 0.5, 0.0));
    }

    /**
     * Each reduced image is the mean of the previous one, down to one pixel, two being mixed between them; the images
     * follow the pixels once they are forgotten.
     */
    @Test
    void testReduced()
    {
        final int[] pixels = new int[4 * 2];
        Arrays.setAll(pixels, i -> i % 4 < 2 ? 0xFF000000 : 0xFF0000FF);
        final AwtSmooth smooth = new AwtSmooth(pixels, 4, 2);

        assertEquals(0xFF000000, smooth.read(1.0, 1.0, 1.0));
        assertEquals(0xFF0000FF, smooth.read(3.0, 1.0, 1.0));
        assertEquals(0xFF000080, smooth.read(1.0, 1.0, 2.0));
        assertEquals(0xFF000080, smooth.read(1.0, 1.0, 9.0));
        assertEquals(0xFF000040, smooth.read(1.0, 1.0, 1.5));

        Arrays.fill(pixels, 0xFF00FF00);
        assertEquals(0xFF000080, smooth.read(1.0, 1.0, 2.0));
        smooth.forget();
        assertEquals(0xFF00FF00, smooth.read(1.0, 1.0, 2.0));
        assertEquals(0xFF00FF00, smooth.read(1.0, 1.0, 0.0));
    }

    /**
     * The rank of the image follows the longest of the two steps, and is never below the first one.
     */
    @Test
    void testReduction()
    {
        assertEquals(0.0, AwtSmooth.reduction(1.0, 0.0, 0.0, 1.0));
        assertEquals(0.0, AwtSmooth.reduction(0.25, 0.0, 0.0, 0.25));
        assertEquals(0.0, AwtSmooth.reduction(0.0, 0.0, 0.0, 0.0));
        assertEquals(1.0, AwtSmooth.reduction(2.0, 0.0, 0.0, 1.0), 1.0e-9);
        assertEquals(2.0, AwtSmooth.reduction(0.0, 1.0, 4.0, 0.0), 1.0e-9);
    }

    /**
     * Smooth entries, enlarged and reduced, allocate nothing once their images are made.
     */
    @Test
    void testAllocation()
    {
        final AwtTextures textures = new AwtTextures();
        final int[] pixels = new int[SIDE * SIDE];
        Arrays.setAll(pixels, i -> 0x80000000 | i * 0x010203);
        final int texture = textures.create(SIDE, SIDE, pixels, TextureSampling.SMOOTH);
        final AwtFrame frame = new AwtFrame(64, 48, new AwtFilters(64, 48), new AwtShapes());
        final CommandBuffer commands = new CommandBuffer(64, 48, 3);
        commands.add(texture, 0, 0, SIDE, SIDE).scale(1.5F, 1.5F);
        commands.add(texture, 0, 0, SIDE, SIDE).position(30.0F, 0.0F).scale(0.3F, 0.3F).alpha(0.5F);
        commands.add(texture, 2, 2, 8, 8).position(40.0F, 20.0F).rotation(30.0F);
        for (int i = 0; i < WARM_UP; i++)
        {
            frame.draw(commands, textures);
        }

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                frame.draw(commands, textures);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
