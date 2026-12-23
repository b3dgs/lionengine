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

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of {@link Ray#shape(double, double, double, double, ConvexShape, RayHit)}: a ray against an oriented box and a
 * convex polygon, against hand-computed contacts, against {@link Ray#box(double, double, double, double, Box, RayHit)}
 * at the angle {@code 0} and against the same ray turned back at any other (REQ-PHYS-002, ADR-0476).
 */
final class RayShapeTest
{
    /** Tolerance of a computed value. */
    private static final double EPSILON = 1.0E-9;
    /** Random cases per reference test. */
    private static final int CASES = 5000;
    /** Steps of a coordinate per meter, so that corners and edges are met exactly. */
    private static final int STEPS = 4;

    /** The hit. */
    private final RayHit hit = new RayHit();

    /**
     * Returns a random coordinate, a multiple of a quarter of a meter.
     *
     * @param random The random source.
     * @param range The range, in meters, from {@code -range} to {@code range}.
     * @return The coordinate.
     */
    private static double coordinate(RandomSource random, int range)
    {
        return (random.nextInt(2 * range * STEPS + 1) - range * STEPS) / (double) STEPS;
    }

    /**
     * Checks the hit.
     *
     * @param fraction The expected fraction.
     * @param x The expected point X.
     * @param y The expected point Y.
     * @param normalX The expected normal X.
     * @param normalY The expected normal Y.
     */
    private void assertHit(double fraction, double x, double y, double normalX, double normalY)
    {
        assertEquals(fraction, hit.getFraction(), EPSILON, hit::toString);
        assertEquals(x, hit.getX(), EPSILON, hit::toString);
        assertEquals(y, hit.getY(), EPSILON, hit::toString);
        assertEquals(normalX, hit.getNormalX(), EPSILON, hit::toString);
        assertEquals(normalY, hit.getNormalY(), EPSILON, hit::toString);
    }

    /**
     * A ray meets a box turned by 45 degrees on the edge it faces, not beyond its reach nor through its corner alone,
     * and at zero from inside.
     */
    @Test
    void testDiamond()
    {
        final double half = Math.sqrt(0.5);
        final OrientedBox diamond = new OrientedBox(0.0, 0.0, half, half, 45.0);

        assertTrue(Ray.shape(-2.0, 0.5, 4.0, 0.0, diamond, hit));
        assertHit(0.375, -0.5, 0.5, -half, half);
        assertTrue(Ray.shape(2.0, -0.25, -4.0, 0.0, diamond, hit));
        assertHit(0.3125, 0.75, -0.25, half, -half);
        assertFalse(Ray.shape(-2.0, 0.5, 1.0, 0.0, diamond, hit));
        assertFalse(Ray.shape(-2.0, 1.5, 4.0, 0.0, diamond, hit));
        assertFalse(Ray.shape(-2.0, 0.5, -4.0, 0.0, diamond, hit));
        assertTrue(Ray.shape(0.1, 0.2, 4.0, 0.0, diamond, hit));
        assertHit(0.0, 0.1, 0.2, 0.0, 0.0);
        assertTrue(Ray.shape(0.1, 0.2, 0.0, 0.0, diamond, hit));
        assertFalse(Ray.shape(2.0, 0.0, 0.0, 0.0, diamond, hit));
    }

    /**
     * A ray meets a triangle on its slope, along its bottom not at all, and one that starts on its bottom and goes up
     * meets it at zero.
     */
    @Test
    void testTriangle()
    {
        final double unit = Math.sqrt(0.5);
        final ConvexPolygon triangle = new ConvexPolygon(new double[]
        {
            0.0, 0.0, 2.0, 0.0, 0.0, 2.0
        });

        assertTrue(Ray.shape(2.0, 2.0, -2.0, -2.0, triangle, hit));
        assertHit(0.5, 1.0, 1.0, unit, unit);
        assertFalse(Ray.shape(-1.0, 0.0, 4.0, 0.0, triangle, hit));
        assertTrue(Ray.shape(0.5, 0.0, 0.0, 1.0, triangle, hit));
        assertHit(0.0, 0.5, 0.0, 0.0, -1.0);
        assertFalse(Ray.shape(0.5, 0.0, 0.0, -1.0, triangle, hit));
        triangle.setPose(10.0, 0.0, 90.0);
        assertTrue(Ray.shape(9.0, 3.0, 0.0, -4.0, triangle, hit));
        assertHit(0.5, 9.0, 1.0, -unit, unit);
    }

    /**
     * A ray against an oriented box of angle zero gives the hit of the box, its corners, its edges and its inside
     * included.
     */
    @Test
    void testSameAsBox()
    {
        final RandomSource random = new RandomSource(1L);
        final RayHit expected = new RayHit();
        int hits = 0;
        for (int i = 0; i < CASES; i++)
        {
            final Box box = new Box(coordinate(random, 2),
                                    coordinate(random, 2),
                                    (1 + random.nextInt(8)) / 2.0,
                                    (1 + random.nextInt(8)) / 2.0);
            final OrientedBox shape = new OrientedBox(box.getX(),
                                                      box.getY(),
                                                      box.getWidth() / 2.0,
                                                      box.getHeight() / 2.0,
                                                      0.0);
            final double x = coordinate(random, 4);
            final double y = coordinate(random, 4);
            final double dx = coordinate(random, 6);
            final double dy = coordinate(random, 6);
            final boolean met = Ray.box(x, y, dx, dy, box, expected);

            assertEquals(met, Ray.shape(x, y, dx, dy, shape, hit));
            if (met)
            {
                hits++;
                assertHit(expected.getFraction(),
                          expected.getX(),
                          expected.getY(),
                          expected.getNormalX(),
                          expected.getNormalY());
            }
        }
        assertTrue(hits > CASES / 10);
    }

    /**
     * A ray against a turned box gives the hit of the ray turned back against the box.
     */
    @Test
    void testTurned()
    {
        final RandomSource random = new RandomSource(2L);
        final RayHit expected = new RayHit();
        int hits = 0;
        for (int i = 0; i < CASES; i++)
        {
            final double angle = random.nextDouble() * 360.0;
            final double cos = Angles.cos(angle);
            final double sin = Angles.sin(angle);
            final double width = 0.5 + random.nextDouble();
            final double height = 0.5 + random.nextDouble();
            final double x = random.nextDouble() * 4.0 - 2.0;
            final double y = random.nextDouble() * 4.0 - 2.0;
            final double dx = random.nextDouble() * 8.0 - 4.0;
            final double dy = random.nextDouble() * 8.0 - 4.0;
            final OrientedBox shape = new OrientedBox(0.0, 0.0, width, height, angle);
            final boolean met = Ray.box(cos * x + sin * y,
                                        cos * y - sin * x,
                                        cos * dx + sin * dy,
                                        cos * dy - sin * dx,
                                        new Box(0.0, 0.0, 2.0 * width, 2.0 * height),
                                        expected);

            assertEquals(met, Ray.shape(x, y, dx, dy, shape, hit));
            if (met)
            {
                hits++;
                assertHit(expected.getFraction(),
                          x + expected.getFraction() * dx,
                          y + expected.getFraction() * dy,
                          cos * expected.getNormalX() - sin * expected.getNormalY(),
                          sin * expected.getNormalX() + cos * expected.getNormalY());
            }
        }
        assertTrue(hits > CASES / 10);
    }

    /**
     * Values that are not finite and {@code null} arguments are refused, a ray that meets nothing leaves the hit.
     */
    @Test
    void testRefused()
    {
        final OrientedBox shape = new OrientedBox(0.0, 0.0, 1.0, 1.0, 30.0);
        hit.set(0.5, 1.0, 2.0, 0.0, 1.0);

        assertThrows(IllegalArgumentException.class, () -> Ray.shape(Double.NaN, 0.0, 1.0, 0.0, shape, hit));
        assertThrows(IllegalArgumentException.class, () -> Ray.shape(0.0, 0.0, 1.0, Double.NaN, shape, hit));
        assertThrows(IllegalArgumentException.class, () -> Ray.shape(0.0, 0.0, 1.0, 0.0, null, hit));
        assertThrows(IllegalArgumentException.class, () -> Ray.shape(0.0, 0.0, 1.0, 0.0, shape, null));
        assertFalse(Ray.shape(5.0, 5.0, 1.0, 0.0, shape, hit));
        assertHit(0.5, 1.0, 2.0, 0.0, 1.0);
    }
}
