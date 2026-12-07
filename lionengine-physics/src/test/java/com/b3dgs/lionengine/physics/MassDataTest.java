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

import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of {@link MassData}: circles, boxes and polygons against their closed forms, random polygons against a
 * brute-force integration on a grid, and validation (REQ-PHYS-003, ADR-0224).
 */
final class MassDataTest
{
    /** Tolerance of a closed form. */
    private static final double EPSILON = 1e-9;
    /** Grid cells per side of the brute-force integration. */
    private static final int GRID = 400;
    /** Relative tolerance of the brute-force integration. */
    private static final double GRID_TOLERANCE = 0.01;

    /**
     * A new value is all zero.
     */
    @Test
    void testNew()
    {
        final MassData mass = new MassData();

        assertEquals(0.0, mass.getMass());
        assertEquals(0.0, mass.getCenterX());
        assertEquals(0.0, mass.getCenterY());
        assertEquals(0.0, mass.getInertia());
    }

    /**
     * A circle has the mass {@code density * PI * r * r} and the inertia {@code m * r * r / 2} about its center.
     */
    @Test
    void testCircle()
    {
        final MassData mass = new MassData();
        mass.compute(new Circle(1.0, -2.0, 2.0), 3.0);

        assertEquals(12.0 * Math.PI, mass.getMass(), EPSILON);
        assertEquals(1.0, mass.getCenterX());
        assertEquals(-2.0, mass.getCenterY());
        assertEquals(24.0 * Math.PI, mass.getInertia(), EPSILON);
    }

    /**
     * A box has the mass {@code density * w * h} and the inertia {@code m * (w * w + h * h) / 12}, whatever its angle.
     */
    @Test
    void testBox()
    {
        final MassData mass = new MassData();
        mass.compute(new OrientedBox(3.0, 4.0, 1.0, 0.5, 37.0), 2.0);

        assertEquals(4.0, mass.getMass(), EPSILON);
        assertEquals(3.0, mass.getCenterX());
        assertEquals(4.0, mass.getCenterY());
        assertEquals(5.0 / 3.0, mass.getInertia(), EPSILON);
        assertTrue(mass.toString().contains("mass=4.0"), mass::toString);
    }

    /**
     * A square polygon has the mass properties of the same box, centered at its pose.
     */
    @Test
    void testSquarePolygon()
    {
        final ConvexPolygon polygon = new ConvexPolygon(new double[]
        {
            -1.0, -1.0, 1.0, -1.0, 1.0, 1.0, -1.0, 1.0
        });
        polygon.setPose(3.0, 4.0, 30.0);
        final MassData mass = new MassData();
        mass.compute(polygon, 2.0);

        assertEquals(8.0, mass.getMass(), EPSILON);
        assertEquals(3.0, mass.getCenterX(), EPSILON);
        assertEquals(4.0, mass.getCenterY(), EPSILON);
        assertEquals(16.0 / 3.0, mass.getInertia(), EPSILON);
    }

    /**
     * A right triangle of legs {@code a} and {@code b} has its centroid at a third of them and the inertia
     * {@code m * (a * a + b * b) / 18}; the centroid follows the pose.
     */
    @Test
    void testTriangle()
    {
        final ConvexPolygon polygon = new ConvexPolygon(new double[]
        {
            0.0, 0.0, 3.0, 0.0, 0.0, 6.0
        });
        polygon.setPose(1.0, 1.0, 90.0);
        final MassData mass = new MassData();
        mass.compute(polygon, 1.0);

        assertEquals(9.0, mass.getMass(), EPSILON);
        assertEquals(-1.0, mass.getCenterX(), EPSILON);
        assertEquals(2.0, mass.getCenterY(), EPSILON);
        assertEquals(22.5, mass.getInertia(), EPSILON);
    }

    /**
     * A regular octagon of circumradius {@code R} has the area {@code 4 * R * R * sin(PI / 4)} and the inertia
     * {@code m * R * R * (1 + 2 * cos(PI / 8)^2) / 6}.
     */
    @Test
    void testRegularOctagon()
    {
        final int count = ConvexPolygon.MAX_VERTICES;
        final double[] coordinates = new double[count * 2];
        for (int i = 0; i < count; i++)
        {
            coordinates[i * 2] = 2.0 + Math.cos(2.0 * Math.PI * i / count);
            coordinates[i * 2 + 1] = Math.sin(2.0 * Math.PI * i / count);
        }
        final MassData mass = new MassData();
        mass.compute(new ConvexPolygon(coordinates), 1.0);

        final double expected = 0.5 * count * Math.sin(2.0 * Math.PI / count);
        final double cos = Math.cos(Math.PI / count);
        assertEquals(expected, mass.getMass(), EPSILON);
        assertEquals(2.0, mass.getCenterX(), EPSILON);
        assertEquals(0.0, mass.getCenterY(), EPSILON);
        assertEquals(expected * (1.0 + 2.0 * cos * cos) / 6.0, mass.getInertia(), EPSILON);
    }

    /**
     * Seeded random polygons match an integration on a grid of their bounding box, within one percent.
     */
    @Test
    void testRandomPolygonsAgainstGrid()
    {
        final RandomSource random = new RandomSource(3L);
        final MassData mass = new MassData();
        for (int i = 0; i < 20; i++)
        {
            final ContactReference shape = ContactReference.random(random, ContactReference.POLYGON);
            final double[] vertices = shape.vertices();
            final ConvexPolygon polygon = new ConvexPolygon(vertices);
            final double density = 0.5 + random.nextDouble();
            mass.compute(polygon, density);

            final double[] reference = integrate(vertices, density);
            final double size = Math.sqrt(reference[0] / density);
            assertEquals(reference[0], mass.getMass(), reference[0] * GRID_TOLERANCE, shape::toString);
            assertEquals(reference[1], mass.getCenterX(), size * GRID_TOLERANCE, shape::toString);
            assertEquals(reference[2], mass.getCenterY(), size * GRID_TOLERANCE, shape::toString);
            assertEquals(reference[3], mass.getInertia(), reference[3] * GRID_TOLERANCE * 2.0, shape::toString);
        }
    }

    /**
     * A density of zero gives a mass and an inertia of zero.
     */
    @Test
    void testZeroDensity()
    {
        final MassData mass = new MassData();
        mass.compute(new OrientedBox(1.0, 1.0, 1.0, 1.0, 0.0), 0.0);

        assertEquals(0.0, mass.getMass());
        assertEquals(0.0, mass.getInertia());
        assertEquals(1.0, mass.getCenterX());
    }

    /**
     * A {@code null} shape and a density negative or not finite are refused, the values unchanged.
     */
    @Test
    void testRefused()
    {
        final MassData mass = new MassData();
        final Circle circle = new Circle(0.0, 0.0, 1.0);
        mass.compute(circle, 1.0);
        final OrientedBox box = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);
        final ConvexPolygon polygon = new ConvexPolygon(new double[]
        {
            0.0, 0.0, 1.0, 0.0, 0.0, 1.0
        });

        assertThrows(IllegalArgumentException.class, () -> mass.compute((Circle) null, 1.0));
        assertThrows(IllegalArgumentException.class, () -> mass.compute((OrientedBox) null, 1.0));
        assertThrows(IllegalArgumentException.class, () -> mass.compute((ConvexPolygon) null, 1.0));
        assertThrows(IllegalArgumentException.class, () -> mass.compute(circle, -1.0));
        assertThrows(IllegalArgumentException.class, () -> mass.compute(box, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> mass.compute(polygon, Double.POSITIVE_INFINITY));
        assertEquals(Math.PI, mass.getMass(), EPSILON);
    }

    /**
     * Integrates the mass properties of a polygon on a grid of its bounding box.
     *
     * @param vertices The world vertices, counter-clockwise.
     * @param density The density.
     * @return The mass, the center X, the center Y and the inertia about the center.
     */
    private static double[] integrate(double[] vertices, double density)
    {
        double minX = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < vertices.length; i += 2)
        {
            minX = Math.min(minX, vertices[i]);
            maxX = Math.max(maxX, vertices[i]);
            minY = Math.min(minY, vertices[i + 1]);
            maxY = Math.max(maxY, vertices[i + 1]);
        }
        final double cellX = (maxX - minX) / GRID;
        final double cellY = (maxY - minY) / GRID;
        final double cell = cellX * cellY * density;
        double mass = 0.0;
        double sumX = 0.0;
        double sumY = 0.0;
        double sumSquared = 0.0;
        for (int i = 0; i < GRID; i++)
        {
            final double x = minX + (i + 0.5) * cellX;
            for (int j = 0; j < GRID; j++)
            {
                final double y = minY + (j + 0.5) * cellY;
                if (ContactReference.polygonDistance(vertices, x, y) < 0.0)
                {
                    mass += cell;
                    sumX += cell * x;
                    sumY += cell * y;
                    sumSquared += cell * (x * x + y * y);
                }
            }
        }
        final double centerX = sumX / mass;
        final double centerY = sumY / mass;
        return new double[]
        {
            mass, centerX, centerY, sumSquared - mass * (centerX * centerX + centerY * centerY)
        };
    }
}
