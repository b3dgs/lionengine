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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link ConvexShape}: a box and a polygon read and placed through their common type (REQ-PHYS-003,
 * ADR-0227).
 */
final class ConvexShapeTest
{
    /** Tolerance of a turned value. */
    private static final double EPSILON = 1e-12;

    /**
     * A box and a polygon of the same square give the same vertices, bounds and pose through the common type.
     */
    @Test
    void testSameSquare()
    {
        final ConvexShape box = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);
        final ConvexShape polygon = new ConvexPolygon(new double[]
        {
            -1.0, -1.0, 1.0, -1.0, 1.0, 1.0, -1.0, 1.0
        });
        box.setPose(2.0, 3.0, 30.0);
        polygon.setPose(2.0, 3.0, 30.0);

        assertEquals(OrientedBox.VERTICES, box.getVertexCount());
        assertEquals(box.getVertexCount(), polygon.getVertexCount());
        for (int i = 0; i < box.getVertexCount(); i++)
        {
            assertEquals(box.getVertexX(i), polygon.getVertexX(i), EPSILON);
            assertEquals(box.getVertexY(i), polygon.getVertexY(i), EPSILON);
        }
        assertEquals(box.getMinX(), polygon.getMinX(), EPSILON);
        assertEquals(box.getMaxX(), polygon.getMaxX(), EPSILON);
        assertEquals(box.getMinY(), polygon.getMinY(), EPSILON);
        assertEquals(box.getMaxY(), polygon.getMaxY(), EPSILON);
        assertEquals(2.0, polygon.getX());
        assertEquals(3.0, polygon.getY());
        assertEquals(30.0, polygon.getAngle());
    }

    /**
     * A pose that is not finite is refused and leaves the shape unchanged.
     */
    @Test
    void testPoseRefused()
    {
        final ConvexShape box = new OrientedBox(1.0, 2.0, 1.0, 1.0, 10.0);

        assertThrows(IllegalArgumentException.class, () -> box.setPose(Double.NaN, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> box.setPose(0.0, Double.POSITIVE_INFINITY, 0.0));
        assertThrows(IllegalArgumentException.class, () -> box.setPose(0.0, 0.0, Double.NEGATIVE_INFINITY));
        assertEquals(1.0, box.getX());
        assertEquals(2.0, box.getY());
        assertEquals(10.0, box.getAngle());
    }

    /**
     * Two shapes of the common type collide whatever their concrete types.
     */
    @Test
    void testCollideCommonType()
    {
        final ContactManifold manifold = new ContactManifold();
        final ConvexShape box = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);
        final ConvexShape polygon = new ConvexPolygon(new double[]
        {
            -1.0, -1.0, 1.0, -1.0, 0.0, 1.0
        });
        polygon.setPose(0.0, 1.5, 0.0);

        assertTrue(manifold.collide(box, polygon));
        assertEquals(1.0, manifold.getNormalY(), EPSILON);
        assertEquals(2, manifold.getCount());
        assertEquals(0.5, manifold.getDepth(0), EPSILON);
    }
}
