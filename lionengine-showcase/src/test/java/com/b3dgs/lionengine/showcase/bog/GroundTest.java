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
package com.b3dgs.lionengine.showcase.bog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GoalReach;
import com.b3dgs.lionengine.physics.Box;

/**
 * Tests of the passability (real-time-strategy.md, "Maps"): the cells blocked by the layers and by the footprints, the
 * cells outside the map, the solid boxes the collision reads and the revision of a change.
 */
final class GroundTest
{
    /** The maps. */
    private final Fixtures fixtures = new Fixtures();

    /**
     * Releases the maps.
     */
    @AfterEach
    void close()
    {
        fixtures.close();
    }

    /**
     * A cell filled by a layer is blocked; a free one passes at a cost of one; outside the map is blocked.
     */
    @Test
    void testLayers()
    {
        final Level level = fixtures.getMaps().getCrossing();
        final Ground ground = new Ground(Level.SIZE, Level.SIZE);
        ground.read(level);
        int blocked = 0;
        for (int y = 0; y < Level.SIZE; y++)
        {
            for (int x = 0; x < Level.SIZE; x++)
            {
                assertEquals(level.isFilled(x, y), ground.isBlocked(x, y));
                if (ground.isBlocked(x, y))
                {
                    blocked++;
                }
                else
                {
                    assertEquals(1.0, ground.getCost(x, y));
                }
            }
        }
        assertTrue(blocked > 0);
        assertTrue(ground.isBlocked(-1, 0));
        assertTrue(ground.isBlocked(0, Level.SIZE));
        assertFalse(ground.isInside(Level.SIZE, 0));
        assertEquals(Level.SIZE, ground.getWidth());
        assertEquals(Level.SIZE, ground.getHeight());
    }

    /**
     * A footprint blocks its cells until removed; each change moves the revision on.
     */
    @Test
    void testFootprints()
    {
        final Ground ground = new Ground(Level.SIZE, Level.SIZE);
        final int revision = ground.getRevision();
        ground.occupy(10, 12, Mine.SIZE, true);
        assertNotEquals(revision, ground.getRevision());
        assertTrue(ground.isBlocked(10, 12));
        assertTrue(ground.isBlocked(12, 14));
        assertFalse(ground.isBlocked(13, 14));
        ground.occupy(11, 13, 1, true);
        ground.occupy(10, 12, Mine.SIZE, false);
        assertTrue(ground.isBlocked(11, 13));
        assertFalse(ground.isBlocked(10, 12));
        ground.occupy(-1, -1, Mine.SIZE, true);
        assertTrue(ground.isBlocked(0, 0));
        ground.fill(5, 5, true);
        assertTrue(ground.isBlocked(5, 5));
        assertEquals(new GoalArea(7, 8, 1, 1, GoalReach.INSIDE), ground.getArea(7, 8));
    }

    /**
     * A cell holding a post taken around a building costs more until the posts are forgotten (ADR-0308).
     */
    @Test
    void testPosts()
    {
        final Ground ground = new Ground(Level.SIZE, Level.SIZE);
        ground.takePost(4.5, 6.5);
        ground.takePost(4.5, 6.5);
        ground.takePost(-1.0, 6.5);
        assertEquals(Ground.POST, ground.getCost(4, 6));
        assertEquals(Ground.FREE, ground.getCost(5, 6));
        ground.clearPosts();
        assertEquals(Ground.FREE, ground.getCost(4, 6));
    }

    /**
     * The collision reads one solid box of one meter per blocked cell overlapping its area, row by row, the cells
     * around the map included, a cell only touched not found.
     */
    @Test
    void testQuery()
    {
        final Ground ground = new Ground(Level.SIZE, Level.SIZE);
        ground.fill(3, 4, true);
        final Box[] results =
        {
            new Box(), new Box(), new Box()
        };
        assertEquals(1, ground.query(new Box(3.5, 4.5, 0.6, 0.6), results));
        assertEquals(3.5, results[0].getX());
        assertEquals(4.5, results[0].getY());
        assertEquals(1.0, results[0].getWidth());
        assertEquals(0, ground.query(new Box(2.5, 4.5, 1.0, 1.0), results));
        assertEquals(2, ground.query(new Box(0.0, 1.0, 0.6, 0.6), results));
        assertEquals(2 + 1, ground.query(new Box(0.0, 0.0, 0.6, 0.6), results));
    }
}
