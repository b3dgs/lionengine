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

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;

/**
 * Runs {@link ParticleLoaderExample} on definitions written in memory: the sparks file gives the definition of
 * {@link ParticleExample}, the broken one is reported with its position and field (REQ-DOC-001, REQ-PART-004).
 */
final class ParticleLoaderExampleTest
{
    /** The sparks definition, as in the example. */
    private static final String SPARKS = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "direction": {"angle": 90, "spread": 120},
          "speed": [3, 6],
          "life": [0.3, 0.6],
          "gravity": [0, -9.8],
          "size": {"start": 0.125, "end": 0.125},
          "color": {"start": "#FFE060", "end": "#C02000"},
          "opacity": {"start": 1, "end": 0},
          "blend": "ADDITIVE"
        }
        """;
    /** A definition whose opacity is above one. */
    private static final String BROKEN = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "opacity": {"start": 1.5, "end": 0}
        }
        """;

    /**
     * Creates the test.
     */
    ParticleLoaderExampleTest()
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
     * The sparks file gives the definition built in code by {@link ParticleExample}; the broken file is reported with
     * its file, line, column, path and field.
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, ParticleLoaderExample.SPARKS, SPARKS);
        write(memory, ParticleLoaderExample.BROKEN, BROKEN);

        final ParticleLoaderExample.Result result = ParticleLoaderExample.run(new Resources(memory));

        final ParticleDefinition expected = ParticleExample.sparkDefinition();
        final ParticleDefinition sparks = result.sparks();
        assertEquals(expected.getDirection(), sparks.getDirection());
        assertEquals(expected.getSpread(), sparks.getSpread());
        assertEquals(expected.getSpeed(), sparks.getSpeed());
        assertEquals(expected.getLife(), sparks.getLife());
        assertEquals(expected.getGravityY(), sparks.getGravityY());
        assertEquals(expected.getSizeStart(), sparks.getSizeStart());
        assertEquals(expected.getSizeEnd(), sparks.getSizeEnd());
        assertEquals(expected.getColorStart(), sparks.getColorStart());
        assertEquals(expected.getColorEnd(), sparks.getColorEnd());
        assertEquals(expected.getOpacityStart(), sparks.getOpacityStart());
        assertEquals(expected.getOpacityEnd(), sparks.getOpacityEnd());
        assertEquals(expected.getBlend(), sparks.getBlend());
        assertEquals("Above the maximum 1.0: 1.5 (particles/broken.json:4:24, $.opacity.start, opacity.start)",
                     result.error().getMessage());
    }
}
