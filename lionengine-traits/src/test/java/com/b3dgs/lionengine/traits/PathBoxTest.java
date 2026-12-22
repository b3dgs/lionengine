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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.Box;

/**
 * Tests of {@link PathBox}: the margin of a path and its area, strictly around its bounds (REQ-STD-015, ADR-0463).
 */
final class PathBoxTest
{
    /** Ulps of the margin. */
    private static final double ULPS = 4.0;

    /**
     * The margin is four ulps of the largest bound, whatever its side and its sign.
     */
    @Test
    void testMargin()
    {
        final double expected = ULPS * Math.ulp(100.0);

        assertEquals(expected, PathBox.getMargin(-100.0, 0.0, 1.0, 1.0));
        assertEquals(expected, PathBox.getMargin(0.0, -100.0, 1.0, 1.0));
        assertEquals(expected, PathBox.getMargin(0.0, 0.0, 100.0, 1.0));
        assertEquals(expected, PathBox.getMargin(0.0, 0.0, 1.0, 100.0));
    }

    /**
     * The area is centered on the bounds and its sides are beyond them.
     */
    @Test
    void testSet()
    {
        final Box area = new Box();

        PathBox.set(area, 0.1, -0.7, 0.3, 1.1);

        assertEquals((0.1 + 0.3) * 0.5, area.getX());
        assertEquals((-0.7 + 1.1) * 0.5, area.getY());
        assertTrue(area.getMinX() < 0.1);
        assertTrue(area.getMinY() < -0.7);
        assertTrue(area.getMaxX() > 0.3);
        assertTrue(area.getMaxY() > 1.1);
        assertThrows(IllegalArgumentException.class, () -> PathBox.set(area, Double.NaN, 0.0, 1.0, 1.0));
    }
}
