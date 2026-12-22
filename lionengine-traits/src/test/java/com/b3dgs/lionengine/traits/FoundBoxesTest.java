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
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * Tests of {@link FoundBoxes}: the boxes of a query or added one by one, those kept, and the bounds and the nearest box
 * asked by the push-out (REQ-STD-010, ADR-0463).
 */
final class FoundBoxesTest
{
    /** No tile. */
    private static final ShapeQuery NONE = (queried, results) -> 0;

    /** The area queried. */
    private final Box area = new Box(0.0, 0.0, 10.0, 10.0);
    /** Three tiles side by side, whose tops are at 1, 2 and 1. */
    private final ShapeQuery tiles = (queried, results) ->
    {
        if (results.length >= 3)
        {
            results[0].set(-2.0, 0.5, 2.0, 1.0);
            results[1].set(0.0, 1.0, 2.0, 2.0);
            results[2].set(2.0, 0.5, 2.0, 1.0);
        }
        return 3;
    };
    /** The boxes tested. */
    private final FoundBoxes found = new FoundBoxes();

    /**
     * Without a box, no bound and no nearest box; a query of none forgets the boxes found before.
     */
    @Test
    void testNone()
    {
        found.find(tiles, area);

        assertEquals(0, found.find(NONE, area));
        assertEquals(0, found.getCount());
        found.find(tiles, area);
        assertEquals(0, found.find(null, area));
        assertEquals(0, found.getCount());
        assertEquals(Double.POSITIVE_INFINITY, found.lowest(false, Double.NEGATIVE_INFINITY));
        assertEquals(Double.NEGATIVE_INFINITY, found.highest(true, Double.POSITIVE_INFINITY));
        assertEquals(FoundBoxes.NONE, found.nearest(true, 1.0, 0.0, Double.POSITIVE_INFINITY));
    }

    /**
     * The lowest and highest bounds on each axis, a bound beyond the limit left out.
     */
    @Test
    void testBounds()
    {
        assertEquals(3, found.find(tiles, area));

        assertEquals(-3.0, found.lowest(false, Double.NEGATIVE_INFINITY));
        assertEquals(-1.0, found.lowest(false, -1.0));
        assertEquals(0.0, found.lowest(true, 0.0));
        assertEquals(Double.POSITIVE_INFINITY, found.lowest(true, 0.5));
        assertEquals(3.0, found.highest(false, Double.POSITIVE_INFINITY));
        assertEquals(1.0, found.highest(false, 2.0));
        assertEquals(2.0, found.highest(true, 2.0));
        assertEquals(1.0, found.highest(true, 1.5));
    }

    /**
     * The nearest box at a bound: the first one on a tie, one over the limit left out.
     */
    @Test
    void testNearest()
    {
        found.find(tiles, area);

        assertEquals(1, found.nearest(true, 2.0, 5.0, Double.POSITIVE_INFINITY));
        assertEquals(FoundBoxes.NONE, found.nearest(true, 2.0, 5.0, 1.0));
        assertEquals(0, found.nearest(true, 1.0, 0.0, Double.POSITIVE_INFINITY));
        assertEquals(2, found.nearest(true, 1.0, 0.5, Double.POSITIVE_INFINITY));
        assertEquals(0, found.nearest(false, -1.0, 0.0, Double.POSITIVE_INFINITY));
        assertEquals(1, found.nearest(false, -1.0, 5.0, Double.POSITIVE_INFINITY));
        assertEquals(FoundBoxes.NONE, found.nearest(false, 0.5, 0.0, Double.POSITIVE_INFINITY));
    }

    /**
     * The boxes whose top is above a height are kept in their order.
     */
    @Test
    void testKeepAbove()
    {
        found.find(tiles, area);
        assertEquals(3, found.keepAbove(Double.NEGATIVE_INFINITY));
        assertEquals(1, found.keepAbove(1.0));
        assertEquals(1, found.getCount());
        assertEquals(0.0, found.get(0).getX());

        assertEquals(3, found.find(tiles, area));
        assertEquals(-2.0, found.get(0).getX());
    }

    /**
     * Boxes added one by one: a box not added is written again, those kept stay in their order, and a box added after
     * others were forgotten does not overwrite a kept one.
     */
    @Test
    void testAdd()
    {
        found.reserve(3);
        found.getFree().set(9.0, 9.0, 1.0, 1.0);
        for (int i = 0; i < 3; i++)
        {
            found.getFree().set(i, 0.0, 1.0, 1.0);
            found.add();
        }
        assertEquals(3, found.getCount());

        final Box last = found.get(2);
        found.keep(2, 0);
        found.truncate(1);
        found.getFree().set(5.0, 0.0, 1.0, 1.0);
        found.add();

        assertEquals(2, found.getCount());
        assertSame(last, found.get(0));
        assertEquals(2.0, found.get(0).getX());
        assertEquals(5.0, found.get(1).getX());

        found.reserve(8);
        assertSame(last, found.get(0));
        found.clear();
        assertEquals(0, found.getCount());
    }
}
