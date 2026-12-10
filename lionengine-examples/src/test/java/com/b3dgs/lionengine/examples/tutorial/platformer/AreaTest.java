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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.tilemap.TiledObject;

/**
 * Test {@link Area}: the area of a Tiled object, the overlap of a box, touching edges excluded, and the points inside.
 */
final class AreaTest
{
    /** The area of the tests: two meters wide, three high, its corner at (58, 2), like the den. */
    private final Area area = new Area(58.0, 2.0, 2.0, 3.0);

    /**
     * Creates the test.
     */
    AreaTest()
    {
        super();
    }

    /**
     * The area of a Tiled object keeps its corner and its size.
     */
    @Test
    void testOf()
    {
        final Area of = Area.of(new TiledObject("den", "goal", 58.0, 2.0, 2.0, 3.0, Map.of()));

        assertEquals(area, of);
    }

    /**
     * A box overlaps when it crosses the area on both axes; touching an edge is not overlapping.
     */
    @Test
    void testOverlaps()
    {
        assertTrue(area.overlaps(57.5, 2.0, 0.7, 0.9));
        assertTrue(area.overlaps(59.0, 4.5, 0.7, 0.9));
        assertTrue(area.overlaps(57.0, 1.0, 4.0, 5.0));
        assertFalse(area.overlaps(57.3, 2.0, 0.7, 0.9));
        assertFalse(area.overlaps(60.0, 2.0, 0.7, 0.9));
        assertFalse(area.overlaps(58.5, 5.0, 0.7, 0.9));
        assertFalse(area.overlaps(58.5, 1.1, 0.7, 0.9));
    }

    /**
     * The one-axis overlap of two segments.
     */
    @Test
    void testOverlap()
    {
        assertTrue(Area.overlap(0.0, 1.0, 0.5, 1.0));
        assertTrue(Area.overlap(0.5, 1.0, 0.0, 1.0));
        assertFalse(Area.overlap(0.0, 1.0, 1.0, 1.0));
        assertFalse(Area.overlap(1.0, 1.0, 0.0, 1.0));
    }

    /**
     * A point is inside from the left and bottom edges included to the right and top edges excluded.
     */
    @Test
    void testContains()
    {
        assertTrue(area.contains(58.0, 2.0));
        assertTrue(area.contains(59.9, 4.9));
        assertFalse(area.contains(60.0, 3.0));
        assertFalse(area.contains(59.0, 5.0));
        assertFalse(area.contains(57.9, 3.0));
        assertFalse(area.contains(59.0, 1.9));
    }
}
