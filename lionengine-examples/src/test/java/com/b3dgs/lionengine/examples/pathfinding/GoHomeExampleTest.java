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

import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GridMoves;

/**
 * Tests of {@link GoHomeExample}: the worker goes home along the field of two town halls to the hall nearer by the
 * path, the same in two runs (REQ-PATH-004, REQ-DOC-001).
 */
final class GoHomeExampleTest
{
    /** The step at which the worker comes within reach of the last point of its path home. */
    private static final int HOME_STEP = 197;
    /** The cost of the worker's path home: six straight moves on ground of cost one. */
    private static final double HOME_COST = 6.0;

    /**
     * Creates the test.
     */
    GoHomeExampleTest()
    {
        super();
    }

    /**
     * The worker goes home to the east hall, nearer by the path than the west one behind a wall, along the next cells of
     * the field, and comes to its end.
     */
    @Test
    void testHome()
    {
        final GoHomeExample.Trip trip = GoHomeExample.run();

        assertEquals('E', trip.hall());
        assertEquals(HOME_COST, trip.cost(), 0.0);
        assertEquals(7, trip.cells());
        assertEquals(HOME_STEP, trip.step());

        final GoHomeExample.Trip check = GoHomeExample.run();
        assertEquals(trip, check);

        final CostField west = new CostField(GoHomeExample.WIDTH, GoHomeExample.HEIGHT, GridMoves.EIGHT, 1);
        west.addSource(GoHomeExample.WEST);
        west.compute(new GoHomeExample.Town());
        final GoalArea hall = GoHomeExample.WEST;
        final int straight = GoHomeExample.START_X - (hall.x() + hall.width());
        assertTrue(straight < HOME_COST, "The west hall is nearer by the straight line");
        assertTrue(west.getCost(GoHomeExample.START_X, GoHomeExample.START_Y) > HOME_COST);
        assertFalse(GoHomeExample.isGround(6, 4));
    }
}
