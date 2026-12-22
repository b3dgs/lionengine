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
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.SideQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeQuery;

/**
 * Tests of {@link SlopeBuffer} and {@link SideBuffer}: nothing without a query, and every element found whatever the
 * size of the buffer, those of a smaller query reused (ADR-0463).
 */
final class ShapeBuffersTest
{
    /** The area queried. */
    private final Box area = new Box(0.0, 0.0, 1.0, 1.0);
    /** The number of elements the queries find. */
    private int elements;
    /** The largest buffer given to the queries. */
    private int capacity;
    /** The slopes. */
    private final SlopeQuery slopes = (queried, results) -> count(results.length);
    /** The cells. */
    private final SideQuery cells = (queried, results) -> count(results.length);

    /**
     * Records the size of a buffer.
     *
     * @param length The size.
     * @return The number of elements found.
     */
    private int count(int length)
    {
        capacity = length;
        return elements;
    }

    /**
     * The slopes: the buffer grows to the count, then at least doubles, and keeps its slopes.
     */
    @Test
    void testSlopes()
    {
        final SlopeBuffer buffer = new SlopeBuffer();
        assertEquals(0, buffer.query(null, area));
        elements = 3;
        assertEquals(3, buffer.query(slopes, area));
        assertEquals(3, capacity);
        final Slope first = buffer.get(0);

        elements = 4;
        assertEquals(4, buffer.query(slopes, area));
        assertEquals(6, capacity);
        assertSame(first, buffer.get(0));
    }

    /**
     * The sided cells: the buffer grows to the count, then at least doubles, and keeps its cells.
     */
    @Test
    void testCells()
    {
        final SideBuffer buffer = new SideBuffer();
        assertEquals(0, buffer.query(null, area));
        elements = 3;
        assertEquals(3, buffer.query(cells, area));
        assertEquals(3, capacity);
        final SidedBox first = buffer.get(0);

        elements = 4;
        assertEquals(4, buffer.query(cells, area));
        assertEquals(6, capacity);
        assertSame(first, buffer.get(0));
    }
}
