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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests of {@link Circle}: bounds, validation and the strict overlap tests with circles and boxes (REQ-PHYS-002,
 * ADR-0210).
 */
final class CircleTest
{
    /**
     * A new circle is at the origin with a radius of zero.
     */
    @Test
    void testDefault()
    {
        final Circle circle = new Circle();

        assertEquals(0.0, circle.getX());
        assertEquals(0.0, circle.getY());
        assertEquals(0.0, circle.getRadius());
    }

    /**
     * The bounds of the bounding box are the center minus and plus the radius.
     */
    @Test
    void testBounds()
    {
        final Circle circle = new Circle(1.0, -2.0, 0.5);

        assertEquals(1.0, circle.getX());
        assertEquals(-2.0, circle.getY());
        assertEquals(0.5, circle.getRadius());
        assertEquals(0.5, circle.getMinX());
        assertEquals(1.5, circle.getMaxX());
        assertEquals(-2.5, circle.getMinY());
        assertEquals(-1.5, circle.getMaxY());
        assertEquals("Circle[x=1.0, y=-2.0, radius=0.5]", circle.toString());
    }

    /**
     * Setting copies the values, and copying another circle takes its values.
     */
    @Test
    void testSet()
    {
        final Circle circle = new Circle();
        circle.set(4.0, 5.0, 6.0);
        final Circle copy = new Circle();
        copy.set(circle);

        assertEquals(4.0, copy.getX());
        assertEquals(5.0, copy.getY());
        assertEquals(6.0, copy.getRadius());
    }

    /**
     * Values that are not finite, a negative radius and {@code null} arguments are refused, the circle unchanged.
     *
     * @param x The center X.
     * @param y The center Y.
     * @param radius The radius.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "NaN, 0, 1", "Infinity, 0, 1", "0, -Infinity, 1", "0, 0, -1", "0, 0, NaN", "0, 0, Infinity"
    })
    void testRefused(double x, double y, double radius)
    {
        final Circle circle = new Circle(1.0, 2.0, 3.0);

        assertThrows(IllegalArgumentException.class, () -> circle.set(x, y, radius));
        assertThrows(IllegalArgumentException.class, () -> new Circle(x, y, radius));
        assertEquals(1.0, circle.getX());
        assertEquals(2.0, circle.getY());
        assertEquals(3.0, circle.getRadius());
    }

    /**
     * {@code null} arguments are refused.
     */
    @Test
    void testNull()
    {
        final Circle circle = new Circle();

        assertThrows(IllegalArgumentException.class, () -> circle.set(null));
        assertThrows(IllegalArgumentException.class, () -> circle.overlaps((Circle) null));
        assertThrows(IllegalArgumentException.class, () -> circle.overlaps((Box) null));
        assertThrows(IllegalArgumentException.class, () -> Circle.overlaps(0.0, 0.0, 1.0, null));
    }

    /**
     * Two circles overlap when their centers are nearer than the sum of their radii; touching circles do not.
     *
     * @param x The second center X.
     * @param y The second center Y.
     * @param radius The second radius.
     * @param expected The expected overlap with the unit circle at the origin.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "2, 0, 1, false", "1.999, 0, 1, true", "0, 0, 0, true", "0.999, 0, 0, true", "1, 0, 0, false",
        "3, 4, 4, false", "3, 4, 4.001, true", "-3, -4, 3.999, false"
    })
    void testOverlapsCircle(double x, double y, double radius, boolean expected)
    {
        final Circle unit = new Circle(0.0, 0.0, 1.0);
        final Circle other = new Circle(x, y, radius);

        assertEquals(expected, unit.overlaps(other));
        assertEquals(expected, other.overlaps(unit));
    }

    /**
     * Two circles of radius zero never overlap, even at the same place.
     */
    @Test
    void testPoints()
    {
        assertFalse(new Circle(1.0, 1.0, 0.0).overlaps(new Circle(1.0, 1.0, 0.0)));
    }

    /**
     * A circle overlaps a box when its center is strictly inside or nearer than its radius; touching by an edge or a
     * corner does not count.
     *
     * @param x The center X.
     * @param y The center Y.
     * @param radius The radius.
     * @param expected The expected overlap with the box from (0, 0) to (2, 1).
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1, 0.5, 0, true", "0, 0.5, 0, false", "1, 1, 0, false", "1, 1.5, 0.5, false", "1, 1.5, 0.501, true",
        "-0.5, 0.5, 0.5, false", "-0.5, 0.5, 0.51, true", "2.375, 1.5, 0.625, false", "2.375, 1.5, 0.626, true",
        "-0.3, -0.4, 0.49, false", "5, 5, 1, false", "1, 0.5, 10, true"
    })
    void testOverlapsBox(double x, double y, double radius, boolean expected)
    {
        final Box box = new Box(1.0, 0.5, 2.0, 1.0);

        assertEquals(expected, new Circle(x, y, radius).overlaps(box));
        assertEquals(expected, Circle.overlaps(x, y, radius, box));
    }

    /**
     * A circle of radius zero overlaps a box only when the box strictly contains its center.
     */
    @Test
    void testPointInBox()
    {
        final Box box = new Box(0.0, 0.0, 2.0, 2.0);

        assertTrue(Circle.overlaps(0.999, -0.999, 0.0, box));
        assertFalse(Circle.overlaps(1.0, 0.0, 0.0, box));
        assertFalse(Circle.overlaps(1.0, 1.0, 0.0, box));
        assertFalse(Circle.overlaps(0.0, 0.0, 0.0, new Box(0.0, 0.0, 0.0, 0.0)));
    }
}
