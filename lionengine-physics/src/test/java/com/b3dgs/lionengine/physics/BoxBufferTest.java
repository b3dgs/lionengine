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
package com.b3dgs.lionengine.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Tests of {@link BoxBuffer}: every shape of a query found whatever the size of the buffer, the boxes reused, the
 * refusals and no allocation once warm (REQ-PHYS-001, ADR-0463).
 */
final class BoxBufferTest
{
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long TOLERANCE = 1024L;

    /** The area queried. */
    private final Box area = new Box(1.0, 2.0, 3.0, 4.0);
    /** The number of shapes the query finds. */
    private int shapes;
    /** The number of calls of the query. */
    private int calls;
    /** The query: boxes of a width of their index plus one, at the center of the area. */
    private final ShapeQuery query = (queried, results) ->
    {
        calls++;
        for (int i = 0; i < Math.min(shapes, results.length); i++)
        {
            results[i].set(queried.getX(), queried.getY(), i + 1.0, 1.0);
        }
        return shapes;
    };

    /**
     * Creates the test.
     */
    BoxBufferTest()
    {
        super();
    }

    /**
     * A new buffer is empty; a query that finds nothing is called once.
     */
    @Test
    void testEmpty()
    {
        final BoxBuffer buffer = new BoxBuffer();

        assertEquals(0, buffer.getCount());
        assertEquals(0, buffer.query(query, area));
        assertEquals(0, buffer.getCount());
        assertEquals(1, calls);
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.get(0));
    }

    /**
     * Shapes that do not fit are all found, by a second call; those that fit by one call, in the same boxes.
     */
    @Test
    void testGrowth()
    {
        final BoxBuffer buffer = new BoxBuffer();
        shapes = 3;

        assertEquals(3, buffer.query(query, area));
        assertEquals(2, calls);
        assertEquals(3, buffer.getCount());
        assertEquals(1.0, buffer.get(0).getX());
        assertEquals(2.0, buffer.get(1).getWidth());
        assertEquals(3.0, buffer.get(2).getWidth());

        final Box first = buffer.get(0);
        shapes = 4;
        assertEquals(4, buffer.query(query, area));
        assertEquals(4, calls);
        assertSame(first, buffer.get(0));
        assertEquals(4.0, buffer.get(3).getWidth());

        shapes = 6;
        assertEquals(6, buffer.query(query, area));
        assertEquals(5, calls);

        shapes = 1;
        assertEquals(1, buffer.query(query, area));
        assertEquals(1, buffer.getCount());
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.get(1));
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.get(-1));
    }

    /**
     * A missing query or area is refused, the boxes of the last query kept.
     */
    @Test
    void testRefusals()
    {
        final BoxBuffer buffer = new BoxBuffer();
        shapes = 2;
        buffer.query(query, area);

        assertThrows(IllegalArgumentException.class, () -> buffer.query(null, area));
        assertThrows(IllegalArgumentException.class, () -> buffer.query(query, null));
        assertEquals(2, buffer.getCount());
    }

    /**
     * Queries that fit allocate nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        final BoxBuffer buffer = new BoxBuffer();
        shapes = 100;
        buffer.query(query, area);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                buffer.query(query, area);
            }
        }, TOLERANCE);

        assertTrue(allocated < TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
