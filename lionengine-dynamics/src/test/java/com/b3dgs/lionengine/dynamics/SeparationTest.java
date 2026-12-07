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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * Tests of {@link Separation}: the separation of placed shapes and its axis, exact or a lower bound of their distance
 * (REQ-DYN-001, ADR-0231).
 */
final class SeparationTest
{
    /** Tolerance of a computed value. */
    private static final double EPSILON = 1e-9;
    /** Half of the square root of two. */
    private static final double DIAGONAL = Math.sqrt(0.5);

    /**
     * Two circles: the distance of their centers minus their radii, along the line of their centers; coincident
     * centers give the vertical axis.
     */
    @Test
    void testCircles()
    {
        final Separation separation = new Separation();
        final Circle a = new Circle(0.0, 0.0, 1.0);

        assertEquals(1.5, separation.circles(a, new Circle(3.0, 0.0, 0.5)), EPSILON);
        assertAxis(separation, 1.0, 0.0);
        assertEquals(-0.3, separation.circles(a, new Circle(0.0, 1.2, 0.5)), EPSILON);
        assertAxis(separation, 0.0, 1.0);
        assertEquals(-1.5, separation.circles(a, new Circle(0.0, 0.0, 0.5)), EPSILON);
        assertAxis(separation, 0.0, 1.0);
    }

    /**
     * A circle and a box: along an edge normal in front of a face, along the line to the nearest vertex in front of a
     * corner, exact in both cases; the axis reversed when the box is {@code A}.
     */
    @Test
    void testCircleAndBox()
    {
        final Separation separation = new Separation();
        final OrientedBox box = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);

        assertEquals(1.5, separation.circleShape(new Circle(0.0, 3.0, 0.5), box), EPSILON);
        assertAxis(separation, 0.0, -1.0);
        assertEquals(Math.sqrt(8.0) - 0.5, separation.circleShape(new Circle(3.0, 3.0, 0.5), box), EPSILON);
        assertAxis(separation, -DIAGONAL, -DIAGONAL);
        assertEquals(-0.25, separation.circleShape(new Circle(1.25, 0.0, 0.5), box), EPSILON);
        assertAxis(separation, -1.0, 0.0);
        assertEquals(1.5, separation.shapeCircle(box, new Circle(0.0, 3.0, 0.5)), EPSILON);
        assertAxis(separation, 0.0, 1.0);
    }

    /**
     * A circle centered on a vertex keeps the axis of an edge.
     */
    @Test
    void testCircleOnVertex()
    {
        final Separation separation = new Separation();
        final OrientedBox box = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);

        assertEquals(-0.5, separation.circleShape(new Circle(1.0, 1.0, 0.5), box), EPSILON);
        assertEquals(1.0, Math.abs(separation.axisX) + Math.abs(separation.axisY), EPSILON);
    }

    /**
     * Two hulls: the largest separation over the edge normals of both, exact face to face and face to vertex, a lower
     * bound corner to corner.
     */
    @Test
    void testShapes()
    {
        final Separation separation = new Separation();
        final OrientedBox a = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);

        assertEquals(1.0, separation.shapes(a, new OrientedBox(3.0, 0.5, 1.0, 1.0, 0.0)), EPSILON);
        assertAxis(separation, 1.0, 0.0);
        assertEquals(2.0 - Math.sqrt(2.0), separation.shapes(a, new OrientedBox(3.0, 0.0, 1.0, 1.0, 45.0)), EPSILON);
        assertAxis(separation, 1.0, 0.0);
        assertEquals(-0.5, separation.shapes(a, new OrientedBox(1.5, 0.0, 1.0, 1.0, 0.0)), EPSILON);
        assertAxis(separation, 1.0, 0.0);
        final double corner = separation.shapes(a, new OrientedBox(3.0, 3.0, 1.0, 1.0, 0.0));
        assertEquals(1.0, corner, EPSILON);
        assertTrue(corner <= Math.sqrt(2.0));
    }

    /**
     * The edge of {@code B} gives the axis when it separates more, reversed toward {@code B}.
     */
    @Test
    void testShapesAxisOfB()
    {
        final Separation separation = new Separation();
        final ConvexPolygon triangle = new ConvexPolygon(new double[]
        {
            -1.0, -1.0, 1.0, -1.0, 0.0, 1.0
        });
        final OrientedBox b = new OrientedBox(0.0, -3.0, 1.0, 1.0, 45.0);

        assertEquals(2.0 - Math.sqrt(2.0), separation.shapes(triangle, b), EPSILON);
        assertAxis(separation, 0.0, -1.0);
        assertEquals(2.0 - Math.sqrt(2.0), separation.shapes(b, triangle), EPSILON);
        assertAxis(separation, 0.0, 1.0);
    }

    /**
     * Checks the axis of the last separation.
     *
     * @param separation The separation.
     * @param x The horizontal component expected.
     * @param y The vertical component expected.
     */
    private static void assertAxis(Separation separation, double x, double y)
    {
        assertEquals(x, separation.axisX, EPSILON);
        assertEquals(y, separation.axisY, EPSILON);
    }
}
