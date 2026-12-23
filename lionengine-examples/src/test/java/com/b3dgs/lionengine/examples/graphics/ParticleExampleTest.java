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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link ParticleExample}: the smoke below, the additive sparks above, both inside the frame, the textures
 * released (REQ-PART-001 to REQ-PART-003, REQ-DOC-001).
 */
final class ParticleExampleTest
{
    /** Smoke particles drawn: those of the first half second at 20 a second. */
    private static final int SMOKE = 10;
    /** Sparks still alive after half a second: those of the seed whose life is longer. */
    private static final int SPARKS = 8;

    /**
     * Creates the test.
     */
    ParticleExampleTest()
    {
        super();
    }

    /**
     * The smoke is drawn first on its layer, then the sparks still alive, additive, on theirs; every particle lies in
     * the frame; the two white pixels are released.
     */
    @Test
    void testRun()
    {
        final RecordingBackend backend = new RecordingBackend();

        final CommandBuffer commands = ParticleExample.run(backend);

        int smoke = 0;
        int sparks = 0;
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            if (command.getLayer() == ParticleExample.SMOKE_LAYER)
            {
                assertEquals(0, sparks);
                assertEquals(BlendMode.NORMAL, command.getBlend());
                smoke++;
            }
            else
            {
                assertEquals(ParticleExample.SPARK_LAYER, command.getLayer());
                assertEquals(BlendMode.ADDITIVE, command.getBlend());
                sparks++;
            }
            assertTrue(command.getX() >= 0.0F && command.getX() < ParticleExample.WIDTH);
            assertTrue(command.getY() >= 0.0F && command.getY() < ParticleExample.HEIGHT);
        }
        assertEquals(SMOKE, smoke);
        assertEquals(SPARKS, sparks);
        assertFalse(backend.isAlive(1));
        assertFalse(backend.isAlive(2));
    }
}
