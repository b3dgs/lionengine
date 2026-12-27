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
 * Runs {@link ParticleBankExample} on files written in memory: each fire gave the puffs of its rate, drawn before the
 * sparks of the blow, and the bank released its textures (REQ-DOC-001).
 */
final class ParticleBankExampleTest
{
    /** The smoke, as in the example. */
    private static final String SMOKE = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "direction": {"angle": 90, "spread": 30},
          "speed": [0.5, 1],
          "life": 10,
          "size": {"start": 0.25, "end": 1},
          "color": {"start": "#808080", "end": "#404040"}
        }
        """;
    /** The sparks. */
    private static final String SPARKS = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "speed": [2, 4],
          "life": 0.5,
          "size": {"start": 0.125, "end": 0.125},
          "color": {"start": "#FFE060", "end": "#FFE060"}
        }
        """;
    /** Middle of the frame, in pixels. */
    private static final float MIDDLE = 160.0F;

    /**
     * Creates the test.
     */
    ParticleBankExampleTest()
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
     * The smoke of both fires is under the sparks, as much from each.
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, ParticleBankExample.SMOKE_FILE, SMOKE);
        write(memory, ParticleBankExample.SPARKS_FILE, SPARKS);
        final RecordingBackend backend = new RecordingBackend();

        final CommandBuffer commands = ParticleBankExample.run(new Resources(memory), backend);

        // The last puff of each fire may be owed still: the fractions of the steps do not add up to a whole number.
        final double perFire = ParticleBankExample.SMOKE_RATE * ParticleBankExample.SECONDS;
        final int smoke = commands.size() - ParticleBankExample.SPARKS_COUNT;
        assertEquals(2.0 * perFire, smoke, 2.0);
        final RenderCommand command = new RenderCommand();
        int left = 0;
        for (int i = 0; i < smoke; i++)
        {
            commands.readEntry(i, command);
            assertEquals(1, command.getLayer());
            left += command.getX() < MIDDLE ? 1 : 0;
        }
        assertEquals(smoke, 2 * left);
        for (int i = smoke; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            assertEquals(2, command.getLayer());
            assertEquals(0xFFFFE060, command.getTint());
        }
        assertFalse(backend.isAlive(1));
        assertFalse(backend.isAlive(2));
    }
}
