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

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link ParticleEffectExample} on files written in memory: the trail left along the way of the rocket, and the
 * three parts of the two explosions, each on its layer (REQ-DOC-001).
 */
final class ParticleEffectExampleTest
{
    /** The explosion, as in the example. */
    private static final String EXPLOSION = """
        {
          "format": "lionengine.particle-effect",
          "version": 1,
          "parts": [
            {"particles": "particles/smoke.json", "delay": 0.1, "duration": 0.5, "offset": [0, 0.25]},
            {"particles": "particles/sparks.json", "capacity": 128, "burst": 24, "layer": 1},
            {"particles": "particles/flash.json", "capacity": 4, "burst": 1, "layer": 2}
          ]
        }
        """;
    /** The trail. */
    private static final String TRAIL = """
        {
          "format": "lionengine.particle-effect",
          "version": 1,
          "parts": [{"particles": "particles/smoke.json", "endless": true}]
        }
        """;

    /**
     * Writes text into memory.
     */
    private static void write(MemoryProvider memory, String key, String text) throws IOException
    {
        try (OutputStream output = memory.openWrite(new ResourceKey(key)))
        {
            output.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * Writes a particle file.
     */
    private static void write(MemoryProvider memory, String name, int rate, int life) throws IOException
    {
        write(memory,
              "particles/" + name + ".json",
              "{\"format\": \"lionengine.particles\", \"version\": 1, \"speed\": 0.5, \"rate\": " + rate
                                                 + ", \"life\": "
                                                 + life
                                                 + "}");
    }

    /**
     * Test the last frame.
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, ParticleEffectExample.EXPLOSION_FILE.path(), EXPLOSION);
        write(memory, ParticleEffectExample.TRAIL_FILE.path(), TRAIL);
        write(memory, "smoke", 30, 5);
        write(memory, "sparks", 0, 1);
        write(memory, "flash", 0, 1);
        final RecordingBackend backend = new RecordingBackend();

        final CommandBuffer commands = ParticleEffectExample.run(new Resources(memory), backend);

        final int[] layers = new int[3];
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            layers[command.getLayer()]++;
        }
        // The trail, 30 puffs over a second, then a tenth of a second of the smoke of each explosion.
        assertEquals(30 + 2 * 3, layers[0]);
        assertEquals(2 * 24, layers[1]);
        assertEquals(2, layers[2]);
        for (int texture = 1; texture <= 4; texture++)
        {
            assertFalse(backend.isAlive(texture));
        }
    }
}
