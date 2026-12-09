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
package com.b3dgs.lionengine.examples.raster;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.LargeAngles;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Allocation measure of {@link RasterEffectsExample} in a process that computed the sines of large angles before
 * (REQ-RASTER-004, REQ-PERF-001, ADR-0249, ADR-0292): run alone, the class fails with a wave of the water whose sine
 * calls {@link StrictMath}. It is a class of its own for that: after the other tests of the scene, the wave would be
 * compiled before the large angles are computed, and such a sine would then allocate nothing.
 */
final class RasterEffectsAllocationTest
{
    /** Width of the frame. */
    private static final int WIDTH = RasterEffectsExample.WIDTH;
    /** Height of the frame. */
    private static final int HEIGHT = RasterEffectsExample.HEIGHT;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates the test.
     */
    RasterEffectsAllocationTest()
    {
        super();
    }

    /**
     * Once every chunk of the map is baked, the steps and the frames of the scene allocate nothing, measured in
     * steady state after {@link LargeAngles#compute()}: the programs, the line palettes and the line scroll are
     * written again in place, and the sines of the wave of the water allocate nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        final double large = LargeAngles.compute();
        final RecordingBackend backend = new RecordingBackend();
        final Resources resources = RasterArt.createResources();
        final RasterEffectsExample scene = new RasterEffectsExample(resources,
                                                                    new ImageCache(resources, backend),
                                                                    backend);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);
        final Runnable round = () ->
        {
            for (int step = 0; step < 2 * (RasterTiles.WIDTH - WIDTH); step++)
            {
                scene.update();
                commands.clear();
                scene.render(commands);
            }
        };
        round.run();

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(commands.size() > 3);
        assertTrue(Double.isFinite(large));
        scene.close();
    }
}
