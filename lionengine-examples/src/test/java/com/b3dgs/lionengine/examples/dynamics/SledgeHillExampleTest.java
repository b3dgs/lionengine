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
package com.b3dgs.lionengine.examples.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link SledgeHillExample}: the sledge carries its ball down the hill, and the dumbbell lands on the plank it
 * crossed (REQ-DYN-006, REQ-DYN-007, REQ-DOC-001, ADR-0590, ADR-0591).
 */
final class SledgeHillExampleTest
{
    /** Steps that let the bodies reach their place. */
    private static final int STEPS = 240;
    /** Tolerance of a contact, in meters. */
    private static final double SLOP = 0.03;

    /** The example. */
    private SledgeHillExample hill;

    /**
     * Creates the test.
     */
    SledgeHillExampleTest()
    {
        super();
    }

    /**
     * Creates the example on an image built in memory.
     *
     * @throws IOException If the image cannot be written.
     */
    @BeforeEach
    void open() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(SledgeHillMap.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(64, 16, new int[64 * 16]).write());
        }
        hill = new SledgeHillExample(new ImageCache(new Resources(memory), new RecordingBackend()));
    }

    /**
     * Closes the example.
     */
    @AfterEach
    void close()
    {
        hill.close();
    }

    /**
     * The sledge slides down the slope to the ground, the ball still between its two ends.
     */
    @Test
    void testSledge()
    {
        for (int i = 0; i < STEPS; i++)
        {
            hill.step();
        }

        final double x = hill.getPosition(hill.getSledge()).getX();
        final double y = hill.getPosition(hill.getSledge()).getY();

        assertTrue(x > SledgeHillExample.FOOT_X, "sledge at " + x);
        assertTrue(y > SledgeHillExample.GROUND && y < SledgeHillExample.GROUND + 0.3, "sledge at " + y);
        assertEquals(x, hill.getPosition(hill.getBall()).getX(), 0.45);
        assertEquals(SledgeHillExample.GROUND + 0.15 + SledgeHillExample.RADIUS,
                     hill.getPosition(hill.getBall()).getY(),
                     SLOP);
    }

    /**
     * The dumbbell crosses the plank from below, then rests on it.
     */
    @Test
    void testDumbbell()
    {
        final long dumbbell = hill.throwDumbbell();
        double highest = 0.0;
        for (int i = 0; i < STEPS; i++)
        {
            hill.step();
            highest = Math.max(highest, hill.getPosition(dumbbell).getY());
        }

        assertTrue(highest > SledgeHillExample.PLANK + 1.0, "highest " + highest);
        assertEquals(SledgeHillExample.PLANK + SledgeHillExample.RADIUS, hill.getPosition(dumbbell).getY(), SLOP);
        assertEquals(SledgeHillExample.PLANK_X, hill.getPosition(dumbbell).getX(), SLOP);
    }
}
