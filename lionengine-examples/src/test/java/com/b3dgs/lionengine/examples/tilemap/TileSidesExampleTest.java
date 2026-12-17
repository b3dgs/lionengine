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
 * Tests of {@link TileSidesExample}: the box falls through the ceiling, its jump stops under it, it walks through the
 * wall and over the three slopes and back grounded at every step, the wall stops it on its left side, and the probe
 * prints the hurting mark, at the three step rates (REQ-MAP-021 to REQ-MAP-023, REQ-STD-023, REQ-DOC-001).
 */
final class TileSidesExampleTest
{
    /** The tolerance on a height, in meters. */
    private static final double SURFACE = 1.0E-9;

    /**
     * Creates the test.
     */
    TileSidesExampleTest()
    {
        super();
    }

    /**
     * The box lands on the floor under the ceiling, rises half a meter at most, walks to the turn and back without
     * leaving the ground, up to the top of the slope of 2:1, and stops against the left side of the wall; the probe
     * prints the hurting cell under its feet.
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
        try (OutputStream output = memory.openWrite(TileSidesExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(128, 16, new int[128 * 16]).write());
        }

        final TileSidesExample.Result result = TileSidesExample.run(new Resources(memory),
                                                                    new RecordingBackend(),
                                                                    1.0 / rate);

        assertEquals(TileSidesExample.FLOOR, result.landed(), SURFACE);
        assertEquals(TileSidesExample.CEILING_BOTTOM - TileSidesExample.FLOOR - TileSidesExample.SIZE,
                     result.jumpTop(),
                     SURFACE);
        assertEquals(0, result.airborne());
        assertEquals(1, result.stops());
        assertEquals(3.0, result.top(), SURFACE);
        assertEquals(TileSidesExample.WALL_LEFT - TileSidesExample.SIZE * 0.5, result.endX(), SURFACE);
        assertTrue(result.lines().stream().anyMatch(line -> line.contains("left=SOLID marks=1")), result::toString);
        assertTrue(result.lines().stream().anyMatch(line -> line.contains("SLOPE")), result::toString);
    }
}
