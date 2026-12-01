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

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link BlockHitExample}: the bonus block over the hero is reported and used (REQ-STD-012, REQ-DOC-001).
 */
final class BlockHitExampleTest
{
    /**
     * Creates the test.
     */
    BlockHitExampleTest()
    {
        super();
    }

    /**
     * The ceiling contact gives the bonus block, nearest to the hero, which becomes used; the hero falls back.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(BlockHitExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(64, 16, new int[64 * 16]).write());
        }

        final BlockHitExample.Result result = BlockHitExample.run(new Resources(memory), new RecordingBackend());

        assertEquals(BlockHitExample.BONUS_X, result.hitX());
        assertEquals(BlockHitExample.BLOCK_ROW, result.hitY());
        assertEquals(BlockHitExample.USED, result.bonusTile());
        assertEquals(1.0 + OneWayPlatformExample.SIZE / 2.0, result.heroY());
    }
}
