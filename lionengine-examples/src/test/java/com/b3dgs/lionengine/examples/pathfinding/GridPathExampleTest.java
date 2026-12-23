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

import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.pathfinding.GridPath;

/**
 * Tests of {@link GridPathExample}: the cheapest paths keep to the road, and eight moves cut three corners of it
 * (REQ-PATH-002, REQ-DOC-001).
 */
final class GridPathExampleTest
{
    /** Tolerance of a cost. */
    private static final double EPSILON = 1.0E-9;

    /**
     * Creates the test.
     */
    GridPathExampleTest()
    {
        super();
    }

    /**
     * Writes the cells of a path as {@code x,y} pairs separated by spaces, checking that each one is on the road.
     *
     * @param path The path.
     * @return The cells.
     */
    private static String road(GridPath path)
    {
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < path.getLength(); i++)
        {
            assertEquals('=', GridPathExample.getCell(path.getX(i), path.getY(i)));
            if (i > 0)
            {
                text.append(' ');
            }
            text.append(path.getX(i)).append(',').append(path.getY(i));
        }
        return text.toString();
    }

    /**
     * With four moves the path follows the road, fourteen cells of cost one after the start.
     */
    @Test
    void testFour()
    {
        final GridPath path = GridPathExample.run(GridMoves.FOUR);

        assertEquals("0,0 1,0 2,0 3,0 3,1 3,2 3,3 4,3 5,3 6,3 6,4 6,5 7,5 8,5 9,5", road(path));
        assertEquals(14.0 * GridPathExample.ROAD, path.getCost(), EPSILON);
    }

    /**
     * With eight moves the path cuts three bends of the road by a diagonal, cheaper than two straight steps.
     */
    @Test
    void testEight()
    {
        final GridPath path = GridPathExample.run(GridMoves.EIGHT);

        assertEquals("0,0 1,0 2,0 3,1 3,2 4,3 5,3 6,3 6,4 7,5 8,5 9,5", road(path));
        assertEquals(8.0 + 3.0 * Math.sqrt(2.0), path.getCost(), EPSILON);
    }

    /**
     * A click on the road gives its path, a click on the water none, without an error.
     */
    @Test
    void testMoveTo()
    {
        final GridPath path = new GridPath(GridPathExample.WIDTH * GridPathExample.HEIGHT);

        assertTrue(GridPathExample.moveTo(3, 1, path));
        assertEquals("0,0 1,0 2,0 3,0 3,1", road(path));

        assertEquals('~', GridPathExample.getCell(6, 1));
        assertFalse(GridPathExample.moveTo(6, 1, path));
        assertEquals(0, path.getLength());
    }
}
