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

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link ParticleGroundExample} on files written in memory: every drop leaves a mark across the depth of the ground
 * and stays on it, every splinter ends on its far line, and the light multiplies their colors (REQ-DOC-001, REQ-PART-005,
 * REQ-PART-006, REQ-PART-011).
 */
final class ParticleGroundExampleTest
{
    /** The drops. */
    private static final String DROPS = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "direction": {"angle": 45, "spread": 60},
          "speed": [1, 3],
          "life": 10,
          "gravity": [0, -13],
          "ground": {"contact": "STAY"},
          "size": {"start": 0.0625, "end": 0.0625},
          "color": {"start": "#C00000", "end": "#C00000"}
        }
        """;
    /** The splinters, as in the example. */
    private static final String SPLINTERS = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "direction": {"angle": 90, "spread": 90},
          "speed": [2, 4],
          "life": 5,
          "gravity": [0, -15],
          "ground": {"contact": "STAY", "bounces": 1, "restitution": 0.4, "friction": 0.6},
          "size": {"start": 0.125, "end": 0.125},
          "color": {"start": "#A06030", "end": "#A06030"}
        }
        """;
    /** Screen line of the ground, in pixels. */
    private static final float GROUND_LINE = 150.0F;
    /** Screen column of the world origin, in pixels. */
    private static final double ORIGIN = 160.0;

    /**
     * Creates the test.
     */
    ParticleGroundExampleTest()
    {
        super();
    }

    /**
     * Writes text into memory.
     *
     * @param memory The memory provider.
     * @param key The key.
     * @param text The text.
     * @throws IOException If the text cannot be written.
     */
    private static void write(MemoryProvider memory, ResourceKey key, String text) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * Every drop and every splinter lies on the ground in the light of dusk, the drops on their marks, near and far.
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, ParticleGroundExample.DROPS, DROPS);
        write(memory, ParticleGroundExample.SPLINTERS, SPLINTERS);
        final RecordingBackend backend = new RecordingBackend();

        final ParticleGroundExample.Result result = ParticleGroundExample.run(new Resources(memory), backend);

        assertEquals(ParticleGroundExample.COUNT, result.marks().size());
        assertEquals(2 * ParticleGroundExample.COUNT, result.commands().size());
        double marks = 0.0;
        double places = 0.0;
        double nearest = ParticleGroundExample.GROUND;
        double farthest = ParticleGroundExample.NEAR_GROUND;
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < result.commands().size(); i++)
        {
            result.commands().readEntry(i, command);
            if (i < ParticleGroundExample.COUNT)
            {
                assertEquals(0xFF600000, command.getTint());
                final ParticleGroundExample.Mark mark = result.marks().get(i);
                marks += mark.x() * mark.y();
                final double height = (GROUND_LINE - command.getY()) / ParticleGroundExample.SCALE;
                places += (command.getX() - ORIGIN) / ParticleGroundExample.SCALE * height;
                nearest = Math.min(nearest, mark.y());
                farthest = Math.max(farthest, mark.y());
            }
            else
            {
                assertEquals(GROUND_LINE, command.getY());
                assertEquals(0xFF50241E, command.getTint());
            }
        }
        assertEquals(marks, places, 1.0E-4);
        assertTrue(nearest >= ParticleGroundExample.NEAR_GROUND && nearest < -0.5, "Nearest " + nearest);
        assertTrue(farthest <= ParticleGroundExample.GROUND && farthest > -0.25, "Farthest " + farthest);
        assertFalse(backend.isAlive(1));
        assertFalse(backend.isAlive(2));
    }
}
