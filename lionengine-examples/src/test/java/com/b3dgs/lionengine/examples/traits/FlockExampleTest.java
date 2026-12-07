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
package com.b3dgs.lionengine.examples.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;

/**
 * Tests of {@link FlockExample}.
 */
final class FlockExampleTest
{
    /** The last column of pillars, horizontal position of its center, in meters. */
    private static final double LAST_PILLARS_X = FlockExample.getPillarX(FlockExample.PILLARS - 1);

    /**
     * Over ten seconds no bird enters a pillar or a wall, and every bird passes the last pillars.
     */
    @Test
    void testCrossing()
    {
        final FlockExample room = new FlockExample();
        for (int step = 0; step < FlockExample.STEPS; step++)
        {
            room.step();

            assertTrue(room.getPillarClearance() > 0.0, "A bird entered a pillar");
            assertTrue(room.getWallClearance() > 0.0, "A bird entered a wall");
        }

        assertTrue(room.getLastX() > LAST_PILLARS_X + FlockExample.PILLAR_RADIUS, () -> "Last: " + room.getLastX());
    }

    /**
     * The run plays ten seconds, the same each time.
     */
    @Test
    void testRun()
    {
        final FlockExample room = FlockExample.run(new Log());
        final FlockExample same = FlockExample.run(new Log());

        assertTrue(room.getLastX() > LAST_PILLARS_X);
        for (int i = 0; i < FlockExample.BIRDS; i++)
        {
            assertEquals(room.getBird(i).getX(), same.getBird(i).getX());
            assertEquals(room.getBird(i).getY(), same.getBird(i).getY());
        }
    }
}
