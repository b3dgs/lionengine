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
        assertEquals(0xFFFF0000, frames[0].getTint(0));
        assertEquals(0.4F, frames[0].getAlpha(0), 1e-6F);
        assertEquals((float) ScreenFlashExample.WIDTH, frames[0].getScaleX(0));
        assertEquals(ScreenFlashExample.LAYER, frames[0].getLayer(0));
        assertEquals(1, frames[1].size());
        assertEquals(0xFF000000, frames[1].getTint(0));
        assertEquals(1.0F, frames[1].getAlpha(0));
        assertFalse(backend.isAlive(1));
    }
}
