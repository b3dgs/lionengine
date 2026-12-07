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

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of {@link ConvexPolygon}: vertices, pose, bounds, copy and the refusal of anything but a strictly convex
 * counter-clockwise polygon of 3 to 8 vertices (REQ-PHYS-003, ADR-0224).
 */
final class ConvexPolygonTest
{
    /** Tolerance of a turned value. */
    private static final double EPSILON = 1e-12;
    /** A unit square around the origin. */
    private static final double[] SQUARE =
    {
        -0.5, -0.5, 0.5, -0.5, 0.5, 0.5, -0.5, 0.5
    };

    /**
     * Returns coordinates that are refused, with the reason.
     *
     * @return The arguments: a name and the coordinates.
     */
    static Stream<Arguments> refused()
    {
        return Stream.of(Arguments.of("odd", new double[]
        {
            0.0, 0.0, 1.0, 0.0, 0.0
        }), Arguments.of("two vertices", new double[]
        {
            0.0, 0.0, 1.0, 0.0
        }), Arguments.of("nine vertices", nine()), Arguments.of("not finite", new double[]
        {
            0.0, 0.0, 1.0, Double.NaN, 0.0, 1.0
        }), Arguments.of("infinite", new double[]
        {
            0.0, 0.0, Double.POSITIVE_INFINITY, 0.0, 0.0, 1.0
        }), Arguments.of("clockwise", new double[]
        {
            0.0, 0.0, 0.0, 1.0, 1.0, 1.0, 1.0, 0.0
        }), Arguments.of("collinear", new double[]
        {
            0.0, 0.0, 1.0, 0.0, 2.0, 0.0, 1.0, 1.0
        }), Arguments.of("duplicate", new double[]
        {
            0.0, 0.0, 1.0, 0.0, 1.0, 0.0, 0.0, 1.0
        }), Arguments.of("concave", new double[]
        {
            0.0, 0.0, 2.0, 0.0, 1.0, 0.5, 2.0, 2.0, 0.0, 2.0
        }), Arguments.of("crossed", pentagram()), Arguments.of("flat", new double[]
        {
            0.0, 0.0, 1.0, 1.0, 2.0, 2.0
        }));
    }

    /**
     * Returns the nine vertices of a regular polygon.
     *
     * @return The coordinates.
     */
    private static double[] nine()
    {
        return regular(ConvexPolygon.MAX_VERTICES + 1, 1);
    }

    /**
     * Returns a pentagram: five points of a circle visited every second one, every turn to the left.
     *
     * @return The coordinates.
     */
    private static double[] pentagram()
    {
        return regular(5, 2);
    }

    /**
     * Returns the points of a circle of radius one.
     *
     * @param count The point count.
     * @param step The points skipped between two vertices, plus one.
     * @return The coordinates.
     */
    private static double[] regular(int count, int step)
    {
        final double[] coordinates = new double[count * 2];
        for (int i = 0; i < count; i++)
        {
            final double angle = 2.0 * Math.PI * i * step / count;
            coordinates[i * 2] = Math.cos(angle);
            coordinates[i * 2 + 1] = Math.sin(angle);
        }
        return coordinates;
    }

    /**
     * Asserts a world vertex.
     *
     * @param polygon The polygon.
     * @param index The vertex index.
     * @param x The expected X.
     * @param y The expected Y.
     */
    private static void assertVertex(ConvexPolygon polygon, int index, double x, double y)
    {
        assertEquals(x, polygon.getVertexX(index), EPSILON);
        assertEquals(y, polygon.getVertexY(index), EPSILON);
    }

    /**
     * A new polygon is at the origin unturned; its world vertices are its local ones and its bounds theirs.
     */
    @Test
    void testNew()
    {
        final ConvexPolygon polygon = new ConvexPolygon(SQUARE);

        assertEquals(0.0, polygon.getX());
        assertEquals(0.0, polygon.getY());
        assertEquals(0.0, polygon.getAngle());
        assertEquals(OrientedBox.VERTICES, polygon.getVertexCount());
        assertVertex(polygon, 0, -0.5, -0.5);
        assertVertex(polygon, 2, 0.5, 0.5);
        assertEquals(-0.5, polygon.getMinX());
        assertEquals(0.5, polygon.getMaxX());
        assertEquals(-0.5, polygon.getMinY());
        assertEquals(0.5, polygon.getMaxY());
    }

    /**
     * The pose turns the vertices about the local origin, then moves them; the coordinates given are copied.
     */
    @Test
    void testPose()
    {
        final double[] coordinates =
        {
            0.0, 0.0, 2.0, 0.0, 0.0, 1.0
        };
        final ConvexPolygon polygon = new ConvexPolygon(coordinates);
        coordinates[2] = 9.0;
        polygon.setPose(1.0, 2.0, 90.0);

        assertEquals(1.0, polygon.getX());
        assertEquals(2.0, polygon.getY());
        assertEquals(90.0, polygon.getAngle());
        assertVertex(polygon, 0, 1.0, 2.0);
        assertVertex(polygon, 1, 1.0, 4.0);
        assertVertex(polygon, 2, 0.0, 2.0);
        assertEquals(0.0, polygon.getMinX(), EPSILON);
        assertEquals(1.0, polygon.getMaxX(), EPSILON);
        assertEquals(2.0, polygon.getMinY(), EPSILON);
        assertEquals(4.0, polygon.getMaxY(), EPSILON);
    }

    /**
     * New vertices keep the pose; a copy has the same vertices and pose.
     */
    @Test
    void testSetVerticesAndCopy()
    {
        final ConvexPolygon polygon = new ConvexPolygon(SQUARE);
        polygon.setPose(3.0, 0.0, 180.0);
        polygon.setVertices(regular(ConvexPolygon.MAX_VERTICES, 1));

        assertEquals(ConvexPolygon.MAX_VERTICES, polygon.getVertexCount());
        assertVertex(polygon, 0, 2.0, 0.0);

        final ConvexPolygon copy = new ConvexPolygon(SQUARE);
        copy.set(polygon);

        assertEquals(3.0, copy.getX());
        assertEquals(180.0, copy.getAngle());
        assertEquals(ConvexPolygon.MAX_VERTICES, copy.getVertexCount());
        for (int i = 0; i < ConvexPolygon.MAX_VERTICES; i++)
        {
            assertEquals(polygon.getVertexX(i), copy.getVertexX(i));
            assertEquals(polygon.getVertexY(i), copy.getVertexY(i));
        }
        assertEquals(polygon.getMinX(), copy.getMinX());
        assertEquals(polygon.getMaxY(), copy.getMaxY());
        assertTrue(copy.toString().contains("vertices=8"), copy::toString);
    }

    /**
     * Seeded random points of ellipses in counter-clockwise order are accepted, with 3 to 8 vertices.
     */
    @Test
    void testRandomAccepted()
    {
        final RandomSource random = new RandomSource(7L);
        for (int i = 0; i < 1000; i++)
        {
            final double[] coordinates = ContactReference.polygon(random);
            final ConvexPolygon polygon = new ConvexPolygon(coordinates);

            assertEquals(coordinates.length / 2, polygon.getVertexCount());
        }
    }

    /**
     * Coordinates that do not form a strictly convex counter-clockwise polygon of 3 to 8 vertices are refused, and
     * the polygon is left unchanged.
     *
     * @param name The reason.
     * @param coordinates The coordinates.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("refused")
    void testRefused(String name, double[] coordinates)
    {
        final ConvexPolygon polygon = new ConvexPolygon(SQUARE);

        assertThrows(IllegalArgumentException.class, () -> polygon.setVertices(coordinates), name);
        assertThrows(IllegalArgumentException.class, () -> new ConvexPolygon(coordinates), name);
        assertEquals(OrientedBox.VERTICES, polygon.getVertexCount());
        assertVertex(polygon, 0, -0.5, -0.5);
    }

    /**
     * {@code null} coordinates or copy, a pose not finite and a vertex index out of range are refused.
     */
    @Test
    void testArgumentsRefused()
    {
        final ConvexPolygon polygon = new ConvexPolygon(SQUARE);

        assertThrows(IllegalArgumentException.class, () -> polygon.setVertices(null));
        assertThrows(IllegalArgumentException.class, () -> polygon.set(null));
        assertThrows(IllegalArgumentException.class, () -> polygon.setPose(Double.NaN, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> polygon.setPose(0.0, 0.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> polygon.getVertexX(-1));
        assertThrows(IllegalArgumentException.class, () -> polygon.getVertexY(OrientedBox.VERTICES));
        assertEquals(0.0, polygon.getX());
        assertEquals(0.0, polygon.getAngle());
    }
}
