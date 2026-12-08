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
package com.b3dgs.lionengine.pathfinding;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of {@link GoalBounds}: the goal cells and the heuristic of random areas against a brute-force reference, with
 * and without wrap-around (REQ-PATH-003, ADR-0274).
 */
final class GoalBoundsTest
{
    /**
     * Creates the test.
     */
    GoalBoundsTest()
    {
        super();
    }

    /**
     * The goals and the heuristic of every cell, for areas of every size and place on grids of 1 to 9 cells a side,
     * equal those of the brute-force reference.
     */
    @Test
    void testAgainstReference()
    {
        final RandomSource random = new RandomSource(0xB0DL);
        for (int grids = 0; grids < 300; grids++)
        {
            final int width = 1 + random.nextInt(9);
            final int height = 1 + random.nextInt(9);
            final GridMoves moves = random.nextBoolean() ? GridMoves.FOUR : GridMoves.EIGHT;
            final GridPathFinder finder = new GridPathFinder(width, height, moves);
            finder.setWrap(random.nextBoolean(), random.nextBoolean());
            final int columns = 1 + random.nextInt(width);
            final int rows = 1 + random.nextInt(height);
            final GoalReach reach = random.nextBoolean() ? GoalReach.INSIDE : GoalReach.BESIDE;
            final GoalArea area = new GoalArea(random.nextInt(width - columns + 1),
                                               random.nextInt(height - rows + 1),
                                               columns,
                                               rows,
                                               reach);
            final GoalBounds bounds = new GoalBounds(width, height, moves);
            bounds.set(area.x(), area.y(), columns, rows, reach, finder.isWrapX(), finder.isWrapY());
            final boolean[] goals = AreaReference.goals(area, width, height, finder.isWrapX(), finder.isWrapY());
            for (int y = 0; y < height; y++)
            {
                for (int x = 0; x < width; x++)
                {
                    final String cell = area + " at " + x + ", " + y;

                    assertEquals(goals[y * width + x], bounds.isGoal(x, y), cell);
                    assertEquals(AreaReference.heuristic(area, finder, x, y), bounds.guess(x, y), 0.0, cell);
                }
            }
        }
    }

    /**
     * The distance to an interval of an axis, the short way round when it wraps.
     */
    @Test
    void testDistance()
    {
        assertEquals(0, GoalBounds.distance(3, 2, 2, 10, false));
        assertEquals(2, GoalBounds.distance(0, 2, 2, 10, false));
        assertEquals(5, GoalBounds.distance(9, 2, 2, 10, false));
        assertEquals(3, GoalBounds.distance(9, 2, 2, 10, true));
        assertEquals(1, GoalBounds.distance(8, -1, 2, 10, true));
        assertEquals(0, GoalBounds.distance(9, -1, 2, 10, true));
        assertEquals(0, GoalBounds.distance(5, -1, 11, 10, true));
    }
}
