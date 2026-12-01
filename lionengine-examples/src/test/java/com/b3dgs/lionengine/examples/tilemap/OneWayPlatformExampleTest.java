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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link OneWayPlatformExample}: the hero jumps through the planks from below, lands on their top, walks off
 * their end and lands on the floor (REQ-MAP-009, REQ-DOC-001).
 */
final class OneWayPlatformExampleTest
{
    /** Top of the planks, in meters. */
    private static final double PLANK_TOP = OneWayPlatformExample.PLANK_ROW + 1.0;
    /** Half of the box of the hero, in meters. */
    private static final double HALF = OneWayPlatformExample.SIZE / 2.0;

    /**
     * Creates the test.
     */
    OneWayPlatformExampleTest()
    {
        super();
    }

    /**
     * The jump rises above the planks, the hero lands on their top, then on the floor past their end.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(OneWayPlatformExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(32, 16, new int[32 * 16]).write());
        }

        final OneWayPlatformExample.Result result = OneWayPlatformExample.run(new Resources(memory),
                                                                              new RecordingBackend());

        assertTrue(result.peakY() - HALF > PLANK_TOP, () -> "Peak: " + result.peakY());
        assertEquals(PLANK_TOP + HALF, result.landedY());
        assertTrue(result.landedGrounded());
        assertTrue(result.endX() > OneWayPlatformExample.PLANK_LAST + 1.0 + HALF, () -> "End: " + result.endX());
        assertEquals(1.0 + HALF, result.endY());
        assertTrue(result.endGrounded());
    }
}
