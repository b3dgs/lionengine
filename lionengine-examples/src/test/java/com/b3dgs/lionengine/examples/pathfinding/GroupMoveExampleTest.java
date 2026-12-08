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
package com.b3dgs.lionengine.examples.pathfinding;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;

/**
 * Tests of {@link GroupMoveExample}: the destinations of the group, its paths found over several steps within the
 * budget, every object at rest at its destination within thirty seconds without ever entering a wall, and the same
 * positions in two runs (REQ-PATH-005, REQ-DOC-001).
 */
final class GroupMoveExampleTest
{
    /** The step at which the last path is found. */
    private static final int PATH_STEP = 47;
    /** The step at which every object is at rest at its destination. */
    private static final int REST_STEP = 1052;

    /**
     * Creates the test.
     */
    GroupMoveExampleTest()
    {
        super();
    }

    /**
     * The destinations are {@link GroupMoveExample#GROUP} distinct ground cells beyond the wall, the target among them,
     * the cells nearest the target by the cost field, one per object.
     */
    @Test
    void testDestinations()
    {
        final GroupMoveExample example = new GroupMoveExample();
        final boolean[] taken = new boolean[GroupMoveExample.WIDTH * GroupMoveExample.HEIGHT];
        boolean target = false;
        double farthest = 0.0;
        for (int i = 0; i < GroupMoveExample.GROUP; i++)
        {
            final int cell = example.getDestination(i);
            final int x = cell % GroupMoveExample.WIDTH;
            final int y = cell / GroupMoveExample.WIDTH;
            assertFalse(taken[cell], () -> "Destination taken twice: " + x + ", " + y);
            taken[cell] = true;
            assertTrue(GroupMoveExample.isGround(x, y));
            assertTrue(x > 12, () -> "Destination before the wall: " + x + ", " + y);
            target |= x == GroupMoveExample.TARGET_X && y == GroupMoveExample.TARGET_Y;
            farthest = Math.max(farthest,
                                Math.max(Math.abs(x - GroupMoveExample.TARGET_X), Math.abs(y - GroupMoveExample.TARGET_Y)));
        }
        assertTrue(target);
        assertEquals(3.0, farthest, 0.0);
        assertEquals(0, example.getPathStep());
    }

    /**
     * The searches share {@link GroupMoveExample#BUDGET} cells a step, so the paths come over several steps; every
     * object is at rest within {@link GroupMoveExample#REST_DISTANCE} of its destination within thirty seconds and
     * never enters a wall; a second run gives the same positions.
     */
    @Test
    void testRun()
    {
        final GroupMoveExample example = GroupMoveExample.run(new Log());
        final GroupMoveExample again = GroupMoveExample.run(new Log());

        assertEquals(PATH_STEP, example.getPathStep());
        assertEquals(REST_STEP, example.getRestStep());
        assertTrue(example.getRestStep() <= GroupMoveExample.STEPS);
        assertEquals(0, example.getWallSteps());
        assertTrue(example.getClearance() > 0.2, () -> "Clearance: " + example.getClearance());
        for (int i = 0; i < GroupMoveExample.GROUP; i++)
        {
            assertTrue(example.getDistance(i) < GroupMoveExample.REST_DISTANCE);
            assertEquals(example.getX(i), again.getX(i), 0.0);
            assertEquals(example.getY(i), again.getY(i), 0.0);
        }
        assertEquals(REST_STEP, again.getRestStep());
    }

    /**
     * The clearance of a point: the distance to the nearest wall or edge of the map around its cell, {@code 0} inside
     * a wall.
     */
    @Test
    void testClearance()
    {
        assertEquals(0.5, GroupMoveExample.getClearance(11.5, 5.5), 1.0E-12);
        assertEquals(0.0, GroupMoveExample.getClearance(12.5, 5.5), 0.0);
        assertEquals(0.25, GroupMoveExample.getClearance(5.5, 0.25), 1.0E-12);
        assertEquals(Double.POSITIVE_INFINITY, GroupMoveExample.getClearance(5.5, 5.5), 0.0);
    }
}
