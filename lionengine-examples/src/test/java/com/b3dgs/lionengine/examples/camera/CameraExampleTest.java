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
package com.b3dgs.lionengine.examples.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link CameraExample} on a tileset image built in memory (REQ-DOC-001, REQ-CAM-001, REQ-CAM-003, REQ-CAM-007,
 * REQ-CAM-009).
 */
final class CameraExampleTest
{
    /**
     * Creates the test.
     */
    CameraExampleTest()
    {
        super();
    }

    /**
     * The frame shows the camera 0.75 m to the right, 12 pixels: the map draws the 22 ground tiles of columns 0 to 21
     * (21 visible ones and the margin) from 12 pixels left of the view; the hero at {@code (12, 1.5)} is at
     * {@code (180, 216)} and a tap there picks it back; the zoom of 8 is clamped to 4, a view of 5 by 3.75 m around
     * the camera at {@code (11.5, 7.5)}.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(CameraExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(16, 16, new int[16 * 16]).write());
        }

        final CameraExample.Result result = CameraExample.run(new Resources(memory), new RecordingBackend());

        assertEquals(22, result.commands());
        assertEquals(-12.0F, result.firstX());
        assertEquals(180.0, result.heroScreenX());
        assertEquals(216.0, result.heroScreenY());
        assertEquals(CameraExample.HERO_X, result.pickedX());
        assertEquals(CameraExample.HERO_Y, result.pickedY());
        assertEquals(9.0, result.zoomedView().getLeft());
        assertEquals(5.625, result.zoomedView().getBottom());
        assertEquals(5.0, result.zoomedView().getWidth());
        assertEquals(3.75, result.zoomedView().getHeight());
    }
}
