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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GridPath;
import com.b3dgs.lionengine.pathfinding.GridPathFinder;
import com.b3dgs.lionengine.pathfinding.SearchResult;

/**
 * Tests of {@link GoalAreaExample}: the units reach a free cell beside the building and beside the tree, and walk up to
 * the fence of the closed pen, over several steps, by the path of the same search in one call (REQ-PATH-003,
 * REQ-DOC-001).
 */
final class GoalAreaExampleTest
{
    /** Tolerance of a cost. */
    private static final double EPSILON = 1.0E-9;
    /** Square root of two. */
    private static final double SQRT2 = Math.sqrt(2.0);

    /**
     * Creates the test.
     */
    GoalAreaExampleTest()
    {
        super();
    }

    /**
     * Writes the cells of a path as {@code x,y} pairs separated by spaces, checking that each one is ground.
     *
     * @param path The path.
     * @return The cells.
     */
    private static String ground(GridPath path)
    {
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < path.getLength(); i++)
        {
            assertEquals('.', GoalAreaExample.getCell(path.getX(i), path.getY(i)));
            if (i > 0)
            {
                text.append(' ');
            }
            text.append(path.getX(i)).append(',').append(path.getY(i));
        }
        return text.toString();
    }

    /**
     * Tells whether the last cell of a path touches a cell of the map, by a side or a corner.
     *
     * @param path The path.
     * @param cell The character of the cell touched.
     * @return {@code true} if a neighbour of the last cell is that cell.
     */
    private static boolean touches(GridPath path, char cell)
    {
        final int x = path.getX(path.getLength() - 1);
        final int y = path.getY(path.getLength() - 1);
        boolean result = false;
        for (int j = Math.max(0, y - 1); j <= Math.min(GoalAreaExample.HEIGHT - 1, y + 1); j++)
        {
            for (int i = Math.max(0, x - 1); i <= Math.min(GoalAreaExample.WIDTH - 1, x + 1); i++)
            {
                result |= GoalAreaExample.getCell(i, j) == cell;
            }
        }
        return result;
    }

    /**
     * Runs a search with the budget of the example and in one call, checking that both give the same path.
     *
     * @param area The area.
     * @param result The expected result.
     * @param steps The expected number of steps with the budget.
     * @return The path.
     */
    private static GridPath run(GoalArea area, SearchResult result, int steps)
    {
        final GridPath path = new GridPath(GoalAreaExample.WIDTH * GoalAreaExample.HEIGHT);
        final GridPath once = new GridPath(GoalAreaExample.WIDTH * GoalAreaExample.HEIGHT);

        assertEquals(new GoalAreaExample.Trip(result, steps), GoalAreaExample.run(area, GoalAreaExample.BUDGET, path));
        assertEquals(new GoalAreaExample.Trip(result, 1), GoalAreaExample.run(area, GridPathFinder.UNLIMITED, once));
        assertEquals(ground(once), ground(path));
        assertEquals(once.getCost(), path.getCost(), 0.0);
        return path;
    }

    /**
     * The unit walks to the corner cell beside the building nearest to it, round the pen.
     */
    @Test
    void testBuilding()
    {
        final GridPath path = run(GoalAreaExample.BUILDING, SearchResult.FOUND, 1);

        assertEquals("19,11 18,11 17,11 16,10 15,9 14,8 13,7 12,6 11,6 10,6 9,6 8,6 7,6 6,5 5,4 4,3", ground(path));
        assertEquals(7.0 + 8.0 * SQRT2, path.getCost(), EPSILON);
        assertTrue(touches(path, 'B'));
    }

    /**
     * The unit walks into the forest by its lane to the free cell beside the tree, the search taking two steps.
     */
    @Test
    void testTree()
    {
        final GridPath path = run(GoalAreaExample.TREE, SearchResult.FOUND, 2);

        assertEquals("19,11 18,10 17,10 16,10 15,9 14,8 13,8 12,8 11,7 10,6 9,6 8,6 7,6 6,6 6,7 6,8", ground(path));
        assertEquals(10.0 + 5.0 * SQRT2, path.getCost(), EPSILON);
        assertTrue(touches(path, 'T'));
    }

    /**
     * The pen is closed: the search walks every reachable cell over four steps and gives the cell under its fence
     * nearest to its inside.
     */
    @Test
    void testPen()
    {
        final GridPath path = run(GoalAreaExample.PEN, SearchResult.PARTIAL, 4);

        assertEquals("19,11 18,10 18,9 18,8 18,7 17,6", ground(path));
        assertEquals(3.0 + 2.0 * SQRT2, path.getCost(), EPSILON);
        assertTrue(touches(path, '#'));
    }
}
