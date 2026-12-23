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
package com.b3dgs.lionengine.examples.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link ScreenFlashExample}: the flash a quarter of a second in, the black screen at the end, and the texture
 * released (REQ-SPRITE-013, REQ-DOC-001).
 */
final class ScreenFlashExampleTest
{
    /**
     * Creates the test.
     */
    ScreenFlashExampleTest()
    {
        super();
    }

    /**
     * The flash is red at 0.4, the fade ends on opaque black, each over the whole frame on the layer of the effect.
     */
    @Test
    void testRun()
    {
        final RecordingBackend backend = new RecordingBackend();

        final CommandBuffer[] frames = ScreenFlashExample.run(backend);

        assertEquals(2, frames.length);
        assertEquals(1, frames[0].size());
        final RenderCommand command = new RenderCommand();
        frames[0].readEntry(0, command);
        assertEquals(0xFFFF0000, command.getTint());
        frames[0].readEntry(0, command);
        assertEquals(0.4F, command.getAlpha(), 1e-6F);
        frames[0].readEntry(0, command);
        assertEquals((float) ScreenFlashExample.WIDTH, command.getScaleX());
        frames[0].readEntry(0, command);
        assertEquals(ScreenFlashExample.LAYER, command.getLayer());
        assertEquals(1, frames[1].size());
        frames[1].readEntry(0, command);
        assertEquals(0xFF000000, command.getTint());
        frames[1].readEntry(0, command);
        assertEquals(1.0F, command.getAlpha());
        assertFalse(backend.isAlive(1));
    }
}
