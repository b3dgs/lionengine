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
package com.b3dgs.lionengine.examples.debug;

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
 * Tests of {@link DebugTilesExample}: each family of the map and of the level adds entries of its own, the names add
 * more, and every family off adds none (REQ-DEBUG-005, REQ-DOC-001).
 */
final class DebugTilesExampleTest
{
    /**
     * Creates the test.
     */
    DebugTilesExampleTest()
    {
        super();
    }

    /**
     * Runs the example over the recording backend and reads what each family drew.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(DebugTilesExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(128, 16, new int[128 * 16]).write());
        }
        final RecordingBackend backend = new RecordingBackend();
        final DebugFont font = DebugFont.load(backend);

        final DebugTilesExample.Result result = DebugTilesExample.run(new Resources(memory), backend, font.font());
        font.release();

        assertTrue(result.sides() > 0, result::toString);
        assertTrue(result.floors() > 0, result::toString);
        assertTrue(result.marks() > 0, result::toString);
        assertTrue(result.marksNames() > result.marks(), result::toString);
        assertTrue(result.areas() > 0, result::toString);
        assertTrue(result.paths() > 0, result::toString);
        assertTrue(result.entries() > 0, result::toString);
        assertTrue(result.checkpoints() > 0, result::toString);
        assertTrue(result.exits() > 0, result::toString);
        assertTrue(result.all() > result.sides()
                                  + result.floors()
                                  + result.marksNames()
                                  + result.areas()
                                  + result.paths()
                                  + result.entries()
                                  + result.checkpoints()
                                  + result.exits(),
                   result::toString);
        assertEquals(0, result.none());
    }
}
