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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests of {@link OrientedBox}: vertices, bounds, pose, copy and validation (REQ-PHYS-003, ADR-0222).
 */
final class OrientedBoxTest
{
    /** Tolerance of a turned value. */
    private static final double EPSILON = 1e-12;

    /**
     * Asserts a vertex.
     *
     * @param box The box.
     * @param index The vertex index.
     * @param x The expected X.
     * @param y The expected Y.
     */
    private static void assertVertex(OrientedBox box, int index, double x, double y)
    {
        assertEquals(x, box.getVertexX(index), EPSILON);
        assertEquals(y, box.getVertexY(index), EPSILON);
    }

    /**
     * An unturned box has its vertices counter-clockwise from its bottom-left corner and the bounds of its corners.
     */
    @Test
    void testUnturned()
    {
        final OrientedBox box = new OrientedBox(2.0, 3.0, 1.0, 0.5, 0.0);

        assertEquals(2.0, box.getX());
        assertEquals(3.0, box.getY());
        assertEquals(1.0, box.getHalfWidth());
        assertEquals(0.5, box.getHalfHeight());
        assertEquals(0.0, box.getAngle());
        assertVertex(box, 0, 1.0, 2.5);
        assertVertex(box, 1, 3.0, 2.5);
        assertVertex(box, 2, 3.0, 3.5);
        assertVertex(box, OrientedBox.VERTICES - 1, 1.0, 3.5);
        assertEquals(1.0, box.getMinX());
        assertEquals(3.0, box.getMaxX());
        assertEquals(2.5, box.getMinY());
        assertEquals(3.5, box.getMaxY());
    }

    /**
     * A box turned by 90 degrees counter-clockwise swaps its extents on the world axes, and its first vertex moves
     * to the bottom right.
     */
    @Test
    void testQuarterTurn()
    {
        final OrientedBox box = new OrientedBox(0.0, 0.0, 1.0, 0.5, 90.0);

        assertVertex(box, 0, 0.5, -1.0);
        assertVertex(box, 1, 0.5, 1.0);
        assertVertex(box, 2, -0.5, 1.0);
        assertVertex(box, OrientedBox.VERTICES - 1, -0.5, -1.0);
        assertEquals(-0.5, box.getMinX(), EPSILON);
        assertEquals(0.5, box.getMaxX(), EPSILON);
        assertEquals(-1.0, box.getMinY(), EPSILON);
        assertEquals(1.0, box.getMaxY(), EPSILON);
    }

    /**
     * The bounds of a square turned by 45 degrees reach half its diagonal; the angle is kept as given.
     */
    @Test
    void testBoundsTurned()
    {
        final OrientedBox box = new OrientedBox(1.0, 0.0, 1.0, 1.0, 405.0);

        assertEquals(405.0, box.getAngle());
        assertEquals(1.0 - Math.sqrt(2.0), box.getMinX(), EPSILON);
        assertEquals(1.0 + Math.sqrt(2.0), box.getMaxX(), EPSILON);
        assertEquals(-Math.sqrt(2.0), box.getMinY(), EPSILON);
        assertEquals(Math.sqrt(2.0), box.getMaxY(), EPSILON);
    }

    /**
     * Setting the pose keeps the half extents; setting the box changes them; a copy has the same values.
     */
    @Test
    void testSetAndCopy()
    {
        final OrientedBox box = new OrientedBox(0.0, 0.0, 1.0, 0.5, 0.0);
        box.setPose(1.0, 1.0, 180.0);

        assertEquals(1.0, box.getHalfWidth());
        assertVertex(box, 0, 2.0, 1.5);

        box.set(-1.0, 2.0, 0.25, 0.75, -90.0);
        final OrientedBox copy = new OrientedBox(9.0, 9.0, 9.0, 9.0, 9.0);
        copy.set(box);

        assertEquals(-1.0, copy.getX());
        assertEquals(2.0, copy.getY());
        assertEquals(0.25, copy.getHalfWidth());
        assertEquals(0.75, copy.getHalfHeight());
        assertEquals(-90.0, copy.getAngle());
        for (int i = 0; i < OrientedBox.VERTICES; i++)
        {
            assertEquals(box.getVertexX(i), copy.getVertexX(i));
            assertEquals(box.getVertexY(i), copy.getVertexY(i));
        }
        assertEquals(box.getMinX(), copy.getMinX());
        assertEquals(box.getMaxY(), copy.getMaxY());
        assertTrue(copy.toString().contains("halfHeight=0.75"), copy::toString);
    }

    /**
     * A half extent not positive or not finite, or a pose not finite, is refused and the box is left unchanged.
     *
     * @param x The center X.
     * @param y The center Y.
     * @param halfWidth The half width.
     * @param halfHeight The half height.
     * @param angle The angle.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0, 0, 1, 0", "0, 0, 1, 0, 0", "0, 0, -1, 1, 0", "0, 0, NaN, 1, 0", "0, 0, 1, Infinity, 0",
        "NaN, 0, 1, 1, 0", "0, Infinity, 1, 1, 0", "0, 0, 1, 1, NaN", "0, 0, 1, 1, -Infinity"
    })
    void testRefused(double x, double y, double halfWidth, double halfHeight, double angle)
    {
        final OrientedBox box = new OrientedBox(1.0, 2.0, 3.0, 4.0, 5.0);

        assertThrows(IllegalArgumentException.class, () -> box.set(x, y, halfWidth, halfHeight, angle));
        assertThrows(IllegalArgumentException.class, () -> new OrientedBox(x, y, halfWidth, halfHeight, angle));
        assertEquals(1.0, box.getX());
        assertEquals(2.0, box.getY());
        assertEquals(3.0, box.getHalfWidth());
        assertEquals(4.0, box.getHalfHeight());
        assertEquals(5.0, box.getAngle());
    }

    /**
     * A pose not finite is refused by {@link OrientedBox#setPose(double, double, double)}, the box unchanged.
     */
    @Test
    void testPoseRefused()
    {
        final OrientedBox box = new OrientedBox(1.0, 2.0, 3.0, 4.0, 5.0);

        assertThrows(IllegalArgumentException.class, () -> box.setPose(Double.NaN, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> box.setPose(0.0, Double.NEGATIVE_INFINITY, 0.0));
        assertThrows(IllegalArgumentException.class, () -> box.setPose(0.0, 0.0, Double.POSITIVE_INFINITY));
        assertEquals(1.0, box.getX());
        assertEquals(5.0, box.getAngle());
    }

    /**
     * A {@code null} copy and a vertex outside the four are refused.
     */
    @Test
    void testArgumentsRefused()
    {
        final OrientedBox box = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);

        assertThrows(IllegalArgumentException.class, () -> box.set(null));
        assertThrows(IllegalArgumentException.class, () -> box.getVertexX(-1));
        assertThrows(IllegalArgumentException.class, () -> box.getVertexY(OrientedBox.VERTICES));
    }
}
