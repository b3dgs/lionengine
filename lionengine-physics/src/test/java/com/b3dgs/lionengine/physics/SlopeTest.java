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
 * Tests of {@link Slope}: its box, its heights, its surface, the validation and the strict overlap of its box
 * (REQ-MAP-014, ADR-0240).
 */
final class SlopeTest
{
    /**
     * A new slope is at the origin with a size of zero and both heights zero.
     */
    @Test
    void testDefault()
    {
        final Slope slope = new Slope();

        assertEquals(0.0, slope.getX());
        assertEquals(0.0, slope.getY());
        assertEquals(0.0, slope.getWidth());
        assertEquals(0.0, slope.getHeight());
        assertEquals(0.0, slope.getLeft());
        assertEquals(0.0, slope.getRight());
        assertEquals(0.0, slope.getSurfaceY(1.0));
    }

    /**
     * The bounds are those of a box of the same center and size; the heights are kept.
     */
    @Test
    void testBounds()
    {
        final Slope slope = new Slope(1.0, -2.0, 3.0, 0.5, 0.25, 1.0);
        final Box box = new Box(1.0, -2.0, 3.0, 0.5);

        assertEquals(1.0, slope.getX());
        assertEquals(-2.0, slope.getY());
        assertEquals(3.0, slope.getWidth());
        assertEquals(0.5, slope.getHeight());
        assertEquals(0.25, slope.getLeft());
        assertEquals(1.0, slope.getRight());
        assertEquals(box.getMinX(), slope.getMinX());
        assertEquals(box.getMaxX(), slope.getMaxX());
        assertEquals(box.getMinY(), slope.getMinY());
        assertEquals(box.getMaxY(), slope.getMaxY());
        assertEquals("Slope[x=1.0, y=-2.0, width=3.0, height=0.5, left=0.25, right=1.0]", slope.toString());
    }

    /**
     * Setting copies the values, and copying another slope takes its values.
     */
    @Test
    void testSet()
    {
        final Slope slope = new Slope();
        slope.set(4.0, 5.0, 6.0, 7.0, 0.5, 0.0);
        final Slope copy = new Slope();
        copy.set(slope);

        assertEquals(4.0, copy.getX());
        assertEquals(5.0, copy.getY());
        assertEquals(6.0, copy.getWidth());
        assertEquals(7.0, copy.getHeight());
        assertEquals(0.5, copy.getLeft());
        assertEquals(0.0, copy.getRight());
        assertThrows(IllegalArgumentException.class, () -> copy.set(null));
    }

    /**
     * A center that is not finite, a size negative or not finite, or a height outside {@code [-1, 2]} or not a number,
     * is refused and leaves the slope unchanged.
     *
     * @param width The width.
     * @param x The center X.
     * @param left The left height.
     * @param right The right height.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1, NaN, 0, 1", "1, Infinity, 0, 1", "-0.5, 0, 0, 1", "NaN, 0, 0, 1", "Infinity, 0, 0, 1", "1, 0, -1.1, 1",
        "1, 0, 0, 2.1", "1, 0, NaN, 1", "1, 0, 0, NaN", "1, 0, Infinity, 0", "1, 0, 0, -Infinity"
    })
    void testInvalid(double width, double x, double left, double right)
    {
        final Slope slope = new Slope(1.0, 2.0, 3.0, 4.0, 0.5, 0.75);

        assertThrows(IllegalArgumentException.class, () -> slope.set(x, 0.0, width, 1.0, left, right));
        assertThrows(IllegalArgumentException.class, () -> new Slope(x, 0.0, width, 1.0, left, right));
        assertThrows(IllegalArgumentException.class, () -> slope.set(0.0, x, 1.0, width, left, right));
        assertEquals(1.0, slope.getX());
        assertEquals(4.0, slope.getHeight());
        assertEquals(0.5, slope.getLeft());
        assertEquals(0.75, slope.getRight());
    }

    /**
     * The messages of the refused values name what was refused.
     */
    @Test
    void testMessages()
    {
        final Slope slope = new Slope();

        assertEquals("Slope center must be finite: NaN, 0.0",
                     assertThrows(IllegalArgumentException.class,
                                  () -> slope.set(Double.NaN, 0.0, 1.0, 1.0, 0.0, 0.0)).getMessage());
        assertEquals("Slope size is negative or not finite: -1.0, 1.0",
                     assertThrows(IllegalArgumentException.class,
                                  () -> slope.set(0.0, 0.0, -1.0, 1.0, 0.0, 0.0)).getMessage());
        assertEquals("Slope height not in [-1, 2]: 0.0, 2.5",
                     assertThrows(IllegalArgumentException.class,
                                  () -> slope.set(0.0, 0.0, 1.0, 1.0, 0.0, 2.5)).getMessage());
        assertEquals("Slope coordinate is not a number",
                     assertThrows(IllegalArgumentException.class, () -> slope.getSurfaceY(Double.NaN)).getMessage());
    }

    /**
     * The surface of a square slope of 1 m at {@code [2, 3] x [1, 2]}: 45 degrees both ways, 22.5 degrees on each of
     * two tiles, flat at any height, with the end heights at and beyond the edges.
     *
     * @param left The left height.
     * @param right The right height.
     * @param atX The horizontal coordinate.
     * @param expected The expected vertical coordinate of the surface.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 1, 2, 1", "0, 1, 2.25, 1.25", "0, 1, 2.5, 1.5", "0, 1, 3, 2", "1, 0, 2.25, 1.75", "1, 0, 2.75, 1.25",
        "0, 0.5, 2.5, 1.25", "0.5, 1, 2.5, 1.75", "0.5, 1, 3, 2", "0, 0, 2.5, 1", "0.25, 0.25, 2.9, 1.25",
        "1, 1, 2.1, 2", "0, 1, 1, 1", "0, 1, -Infinity, 1", "0, 1, 9, 2", "0, 1, Infinity, 2"
    })
    void testSurface(double left, double right, double atX, double expected)
    {
        final Slope slope = new Slope(2.5, 1.5, 1.0, 1.0, left, right);

        assertEquals(expected, slope.getSurfaceY(atX));
    }

    /**
     * The surface of a slope wider and lower than its tile: a box of 2 by 0.5 m rising from a quarter to the top.
     */
    @Test
    void testSurfaceScaled()
    {
        final Slope slope = new Slope(0.0, 0.0, 2.0, 0.5, 0.25, 1.0);

        assertEquals(-0.125, slope.getSurfaceY(-1.0));
        assertEquals(0.0625, slope.getSurfaceY(0.0));
        assertEquals(0.25, slope.getSurfaceY(1.0));
    }

    /**
     * A slope without width gives its left height at and before its edge and its right height after it.
     */
    @Test
    void testSurfaceWithoutWidth()
    {
        final Slope slope = new Slope(1.0, 0.5, 0.0, 1.0, 0.0, 1.0);

        assertEquals(0.0, slope.getSurfaceY(0.5));
        assertEquals(0.0, slope.getSurfaceY(1.0));
        assertEquals(1.0, slope.getSurfaceY(1.5));
    }

    /**
     * The box of a slope overlaps an area by the strict test of {@link Box}, whatever its heights: touching by an
     * edge or a corner is not overlapping; a {@code null} area is refused.
     *
     * @param x The center X of the area, the slope being the unit box at the origin.
     * @param y The center Y of the area.
     * @param width The width of the area.
     * @param height The height of the area.
     * @param expected The expected overlap.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0, 1, 1, true", "0.5, 0.5, 1, 1, true", "0, 0.45, 0.1, 0.1, true", "0, -0.45, 0.1, 0.1, true",
        "1, 0, 1, 1, false", "-1, 0, 1, 1, false", "0, 1, 1, 1, false", "0, -1, 1, 1, false", "1, 1, 1, 1, false"
    })
    void testOverlaps(double x, double y, double width, double height, boolean expected)
    {
        final Slope flat = new Slope(0.0, 0.0, 1.0, 1.0, 0.0, 0.0);
        final Box area = new Box(x, y, width, height);

        assertEquals(expected, flat.overlaps(area));
        assertEquals(expected, new Box(0.0, 0.0, 1.0, 1.0).overlaps(area));
        assertThrows(IllegalArgumentException.class, () -> flat.overlaps(null));
    }

    /**
     * The heights at the ends of the range are accepted, and {@link Slope#isHeight(double)} tells the range.
     */
    @Test
    void testRange()
    {
        final Slope slope = new Slope(0.5, 0.5, 1.0, 1.0, Slope.MIN_HEIGHT, Slope.MAX_HEIGHT);

        assertEquals(-1.0, slope.getLeft());
        assertEquals(2.0, slope.getRight());
        assertEquals(3.0, slope.getGradient());
        assertTrue(Slope.isHeight(-1.0));
        assertTrue(Slope.isHeight(2.0));
        assertFalse(Slope.isHeight(Math.nextDown(-1.0)));
        assertFalse(Slope.isHeight(Math.nextUp(2.0)));
        assertFalse(Slope.isHeight(Double.NaN));
    }

    /**
     * The floor of a steep slope of 1 m at {@code [2, 3] x [1, 2]}: the line where it is in the box, the top of the box
     * where the line is above it, the bottom where the line is under it, with no floor there; the end heights beyond
     * the edges, clipped the same way (REQ-MAP-022).
     *
     * @param left The left height.
     * @param right The right height.
     * @param atX The horizontal coordinate.
     * @param expected The expected vertical coordinate of the floor.
     * @param floor The expected floor test.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 2, 2, 1, true", "0, 2, 2.25, 1.5, true", "0, 2, 2.5, 2, true", "0, 2, 2.75, 2, true", "0, 2, 3, 2, true",
        "-1, 1, 2, 1, false", "-1, 1, 2.25, 1, false", "-1, 1, 2.5, 1, true", "-1, 1, 2.75, 1.5, true",
        "-1, 1, 3, 2, true", "1, -1, 2.25, 1.5, true", "1, -1, 2.5, 1, true", "1, -1, 2.75, 1, false",
        "2, -1, 2.5, 1.5, true", "0, 2, 1, 1, true", "0, 2, 9, 2, true", "-1, 1, -Infinity, 1, false",
        "-1, -1, 2.5, 1, false", "2, 2, 2.5, 2, true", "0.5, 2, 2.5, 2, true"
    })
    void testSteepFloor(double left, double right, double atX, double expected, boolean floor)
    {
        final Slope slope = new Slope(2.5, 1.5, 1.0, 1.0, left, right);

        assertEquals(expected, slope.getSurfaceY(atX));
        assertEquals(floor, slope.hasFloor(atX));
    }

    /**
     * The gradient is the rise over the run in sides of the box, and a coordinate that is not a number is refused by
     * the floor test too.
     */
    @Test
    void testGradient()
    {
        assertEquals(1.0, new Slope(0.5, 0.5, 1.0, 1.0, 0.0, 1.0).getGradient());
        assertEquals(-0.5, new Slope(0.5, 0.5, 1.0, 1.0, 1.0, 0.5).getGradient());
        assertEquals(2.0, new Slope(0.5, 0.5, 1.0, 1.0, -1.0, 1.0).getGradient());
        assertEquals(0.0, new Slope().getGradient());
        final Slope slope = new Slope();
        assertThrows(IllegalArgumentException.class, () -> slope.hasFloor(Double.NaN));
    }
}
