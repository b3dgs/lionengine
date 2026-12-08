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
package com.b3dgs.lionengine.examples.tilemap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link SlopeExample}: the hiker crosses the hill and back, grounded at every step and never stopped, at
 * the three step rates (REQ-STD-018, REQ-DOC-001).
 */
final class SlopeExampleTest
{
    /** The tolerance on the top reached, in meters. */
    private static final double SURFACE = 1.0E-9;

    /**
     * Creates the test.
     */
    SlopeExampleTest()
    {
        super();
    }

    /**
     * The hiker walks to the turn and back over the slopes and the plateau: not grounded after no step, stopped by no
     * step, its feet up to the plateau, 2 m.
     *
     * @param rate The steps per second.
     * @throws IOException If the image cannot be written.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testRun(int rate) throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(SlopeExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(64, 16, new int[64 * 16]).write());
        }

        final SlopeExample.Result result = SlopeExample.run(new Resources(memory), new RecordingBackend(), 1.0 / rate);

        final double distance = 2.0 * (SlopeExample.TURN_X - SlopeExample.START_X);
        assertTrue(result.steps() >= distance / SlopeExample.WALK_SPEED * rate, () -> "Steps: " + result.steps());
        assertEquals(0, result.airborne());
        assertEquals(0, result.stops());
        assertEquals(2.0, result.top(), SURFACE);
        assertTrue(result.endX() <= SlopeExample.START_X, () -> "End: " + result.endX());
    }
}
