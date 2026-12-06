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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.Box;

/**
 * Tests of {@link MappedGrid}: each value once, whatever its number of boxes, the strict overlap, the clear and the
 * growth of the arrays (REQ-STD-016, REQ-STD-017, ADR-0210).
 */
final class MappedGridTest
{
    /**
     * Returns the values found by a query, sorted.
     *
     * @param grid The grid.
     * @param area The area.
     * @return The values.
     */
    private static int[] query(MappedGrid grid, Box area)
    {
        final int count = grid.query(area);
        final int[] values = new int[count];
        for (int i = 0; i < count; i++)
        {
            values[i] = grid.get(i);
        }
        Arrays.sort(values);
        return values;
    }

    /**
     * Each value is found once, a value with several boxes included, a box only touching the area is not.
     */
    @Test
    void testValuesOnce()
    {
        final MappedGrid grid = new MappedGrid(1.0);
        grid.add(new Box(0.5, 0.5, 1.0, 1.0), 3);
        grid.add(new Box(1.5, 0.5, 1.0, 1.0), 3);
        grid.add(new Box(2.5, 0.5, 1.0, 1.0), 0);
        grid.add(new Box(5.5, 0.5, 1.0, 1.0), 1);

        final Box area = new Box(1.5, 0.5, 3.0, 1.0);
        assertEquals("[0, 3]", Arrays.toString(query(grid, area)));
        assertEquals("[0, 3]", Arrays.toString(query(grid, area)));
        assertEquals("[]", Arrays.toString(query(grid, new Box(3.5, 0.5, 1.0, 1.0))));
        assertEquals("[1]", Arrays.toString(query(grid, new Box(5.0, 0.5, 0.5, 1.0))));

        grid.clear();
        assertEquals("[]", Arrays.toString(query(grid, area)));
    }

    /**
     * Many boxes and large values grow the arrays.
     */
    @Test
    void testGrowth()
    {
        final MappedGrid grid = new MappedGrid(1.0);
        final int count = 100;
        for (int i = 0; i < count; i++)
        {
            grid.add(new Box(0.5, 0.5, 1.0, 1.0), i * 10);
            grid.add(new Box(0.5, 0.5, 1.0, 1.0), i * 10);
        }
        final int[] values = query(grid, new Box(0.5, 0.5, 0.5, 0.5));
        assertEquals(count, values.length);
        for (int i = 0; i < count; i++)
        {
            assertEquals(i * 10, values[i]);
        }
    }
}
