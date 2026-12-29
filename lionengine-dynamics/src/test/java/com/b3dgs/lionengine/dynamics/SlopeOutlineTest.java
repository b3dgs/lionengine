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
package com.b3dgs.lionengine.dynamics;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.Slope;

/**
 * Tests of the solid part of a slope (REQ-DYN-007, ADR-0591).
 */
final class SlopeOutlineTest
{
    /**
     * Returns the corners of the solid part of a slope of 2 m by 2 m centered on the origin.
     *
     * @param left The height of the surface at the left.
     * @param right The height of the surface at the right.
     * @return The coordinates of the corners, in meters.
     */
    private static double[] corners(double left, double right)
    {
        final ConvexPolygon polygon = new SlopeOutline().place(new Slope(0.0, 0.0, 2.0, 2.0, left, right), 0.0, 0.0);
        assertNotNull(polygon);
        final double[] corners = new double[polygon.getVertexCount() * 2];
        for (int i = 0; i < polygon.getVertexCount(); i++)
        {
            corners[i * 2] = polygon.getVertexX(i);
            corners[i * 2 + 1] = polygon.getVertexY(i);
        }
        return corners;
    }

    /**
     * Checks the corners of a slope.
     *
     * @param left The height of the surface at the left.
     * @param right The height of the surface at the right.
     * @param expected The coordinates of the corners.
     */
    private static void assertCorners(double left, double right, double... expected)
    {
        assertArrayEquals(expected, corners(left, right), 1.0E-12);
    }

    /**
     * A surface inside the box gives a triangle from a corner and a trapezoid otherwise.
     */
    @Test
    void testInside()
    {
        assertCorners(0.0, 1.0, -1.0, -1.0, 1.0, -1.0, 1.0, 1.0);
        assertCorners(1.0, 0.0, -1.0, -1.0, 1.0, -1.0, -1.0, 1.0);
        assertCorners(0.5, 1.0, -1.0, -1.0, 1.0, -1.0, 1.0, 1.0, -1.0, 0.0);
        assertCorners(0.5, 0.5, -1.0, -1.0, 1.0, -1.0, 1.0, 0.0, -1.0, 0.0);
    }

    /**
     * A surface that leaves the box is cut by its top and by its bottom.
     */
    @Test
    void testCut()
    {
        assertCorners(0.0, 2.0, -1.0, -1.0, 1.0, -1.0, 1.0, 1.0, 0.0, 1.0);
        assertCorners(-1.0, 1.0, 0.0, -1.0, 1.0, -1.0, 1.0, 1.0);
        assertCorners(1.0, -1.0, -1.0, -1.0, 0.0, -1.0, -1.0, 1.0);
        assertCorners(2.0, 0.0, -1.0, -1.0, 1.0, -1.0, 0.0, 1.0, -1.0, 1.0);
        assertCorners(0.5, 1.5, -1.0, -1.0, 1.0, -1.0, 1.0, 1.0, 0.0, 1.0, -1.0, 0.0);
        assertCorners(1.0, 2.0, -1.0, -1.0, 1.0, -1.0, 1.0, 1.0, -1.0, 1.0);
    }

    /**
     * A surface at the bottom of the box or under it holds nothing.
     */
    @Test
    void testNothing()
    {
        final SlopeOutline outline = new SlopeOutline();
        assertNull(outline.place(new Slope(0.0, 0.0, 1.0, 1.0, 0.0, 0.0), 0.0, 0.0));
        assertNull(outline.place(new Slope(0.0, 0.0, 1.0, 1.0, -1.0, 0.0), 0.0, 0.0));
        assertNull(outline.place(new Slope(0.0, 0.0, 1.0, 1.0, -0.5, -0.2), 0.0, 0.0));
    }
}
