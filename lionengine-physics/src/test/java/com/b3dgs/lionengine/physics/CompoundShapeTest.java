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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of {@link CompoundShape}: its parts, pose and bounds, the cut of outlines against the outline itself, its mass
 * and validation (REQ-PHYS-004, ADR-0590).
 */
final class CompoundShapeTest
{
    /** Tolerance of a closed form. */
    private static final double EPSILON = 1.0E-9;
    /** Random outlines cut. */
    private static final int OUTLINES = 300;
    /** Random points tested in each outline. */
    private static final int POINTS = 100;
    /** An L of three unit squares, its corner at the origin. */
    private static final double[] CORNER =
    {
        0.0, 0.0, 2.0, 0.0, 2.0, 1.0, 1.0, 1.0, 1.0, 2.0, 0.0, 2.0
    };

    /**
     * Gives the outlines refused.
     *
     * @return The coordinates.
     */
    static List<double[]> getRefused()
    {
        return List.of(new double[]
        {
            0.0, 0.0, 1.0, 0.0
        }, new double[]
        {
            0.0, 0.0, 1.0, 0.0, 1.0, 1.0, 0.0
        }, new double[]
        {
            0.0, 0.0, 1.0, 0.0, Double.NaN, 1.0
        }, new double[]
        {
            // Clockwise
            0.0, 0.0, 0.0, 1.0, 1.0, 1.0, 1.0, 0.0
        }, new double[]
        {
            // On one line
            0.0, 0.0, 1.0, 0.0, 2.0, 0.0
        }, new double[]
        {
            // Two edges that cross
            0.0, 0.0, 2.0, 0.0, 0.0, 1.0, 2.0, 1.0
        }, new double[]
        {
            // A repeated vertex
            0.0, 0.0, 1.0, 0.0, 1.0, 0.0, 1.0, 1.0
        }, new double[]
        {
            // The first vertex repeated at the end
            0.0, 0.0, 1.0, 0.0, 1.0, 1.0, 0.0, 0.0
        }, new double[]
        {
            // An edge that goes back over the one before
            0.0, 0.0, 3.0, 0.0, 2.0, 0.0, 2.0, 2.0
        }, new double[]
        {
            // A vertex on another edge
            0.0, 0.0, 4.0, 0.0, 4.0, 2.0, 2.0, 0.0, 0.0, 2.0
        });
    }

    /**
     * A new compound has no part and is at the origin.
     */
    @Test
    void testNew()
    {
        final CompoundShape shape = new CompoundShape();
        shape.setPose(1.0, 2.0, 3.0);

        assertEquals(0, shape.getPartCount());
        assertEquals(1.0, shape.getX());
        assertEquals(2.0, shape.getY());
        assertEquals(3.0, shape.getAngle());
        assertEquals(1.0, shape.getMinX());
        assertEquals(1.0, shape.getMaxX());
        assertEquals(2.0, shape.getMinY());
        assertEquals(2.0, shape.getMaxY());
        assertEquals("CompoundShape[x=1.0, y=2.0, angle=3.0, parts=0]", shape.toString());
    }

    /**
     * The parts turn about the origin of the compound and the bounds hold them all.
     */
    @Test
    void testPose()
    {
        final CompoundShape shape = new CompoundShape();
        shape.add(new Circle(2.0, 0.0, 0.5));
        shape.add(new OrientedBox(0.0, 1.0, 1.0, 0.25, 0.0));
        shape.setPose(10.0, 20.0, 90.0);

        assertEquals(2, shape.getPartCount());
        assertTrue(shape.isCircle(0));
        assertFalse(shape.isCircle(1));
        assertEquals(10.0, shape.getCircle(0).getX(), EPSILON);
        assertEquals(22.0, shape.getCircle(0).getY(), EPSILON);
        assertEquals(0.5, shape.getCircle(0).getRadius());
        final ConvexPolygon box = shape.getPolygon(1);
        assertEquals(4, box.getVertexCount());
        assertEquals(8.75, box.getMinX(), EPSILON);
        assertEquals(9.25, box.getMaxX(), EPSILON);
        assertEquals(19.0, box.getMinY(), EPSILON);
        assertEquals(21.0, box.getMaxY(), EPSILON);
        assertEquals(8.75, shape.getMinX(), EPSILON);
        assertEquals(10.5, shape.getMaxX(), EPSILON);
        assertEquals(19.0, shape.getMinY(), EPSILON);
        assertEquals(22.5, shape.getMaxY(), EPSILON);
    }

    /**
     * A part added after a pose is placed by it; the arrays grow; a clear leaves none.
     */
    @Test
    void testAddThenClear()
    {
        final CompoundShape shape = new CompoundShape();
        shape.setPose(5.0, 0.0, 0.0);
        for (int i = 0; i < 9; i++)
        {
            shape.add(new Circle(i, 0.0, 0.5));
        }

        assertEquals(9, shape.getPartCount());
        assertEquals(13.0, shape.getCircle(8).getX());
        assertEquals(4.5, shape.getMinX());
        assertEquals(13.5, shape.getMaxX());

        shape.clear();

        assertEquals(0, shape.getPartCount());
        assertEquals(5.0, shape.getMaxX());
    }

    /**
     * A compound cleared then filled with other parts holds these only, each kind over a former part of either kind, and
     * allocates nothing once it held both.
     */
    @Test
    void testFillAgain()
    {
        final CompoundShape shape = new CompoundShape();
        final Circle circle = new Circle(1.0, 2.0, 0.5);
        final OrientedBox box = new OrientedBox(4.0, 0.0, 1.0, 0.5, 90.0);
        final ConvexPolygon triangle = new ConvexPolygon(new double[]
        {
            0.0, 0.0, 1.0, 0.0, 0.0, 1.0
        });
        final long tolerance = 1024L;
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                shape.clear();
                shape.add(box);
                shape.add(circle);
                shape.clear();
                shape.add(circle);
                shape.add(triangle);
            }
        }, tolerance);

        assertTrue(allocated < tolerance, () -> "Allocated bytes: " + allocated);
        assertEquals(2, shape.getPartCount());
        assertTrue(shape.isCircle(0));
        assertEquals(0.5, shape.getCircle(0).getRadius());
        assertFalse(shape.isCircle(1));
        assertEquals(3, shape.getPolygon(1).getVertexCount());
        assertEquals(0.0, shape.getMinX());
        assertEquals(2.5, shape.getMaxY());
        assertThrows(IllegalArgumentException.class, () -> shape.getPolygon(0));
        assertThrows(IllegalArgumentException.class, () -> shape.getCircle(1));
    }

    /**
     * An L is cut in two convex parts, and a straight vertex changes nothing.
     */
    @Test
    void testCorner()
    {
        final CompoundShape shape = new CompoundShape();
        shape.addOutline(CORNER);
        final CompoundShape straight = new CompoundShape();
        straight.addOutline(new double[]
        {
            0.0, 0.0, 1.0, 0.0, 2.0, 0.0, 2.0, 1.0, 1.0, 1.0, 1.0, 2.0, 0.0, 2.0
        });

        assertEquals(2, shape.getPartCount());
        assertEquals(2, straight.getPartCount());
        for (int i = 0; i < 2; i++)
        {
            assertArrayEquals(vertices(shape.getPolygon(i)), vertices(straight.getPolygon(i)));
        }
    }

    /**
     * A convex outline of at most eight vertices stays one part, a longer one is cut.
     */
    @Test
    void testConvexOutline()
    {
        final CompoundShape eight = new CompoundShape();
        eight.addOutline(round(8));
        final CompoundShape twenty = new CompoundShape();
        twenty.addOutline(round(20));

        assertEquals(1, eight.getPartCount());
        assertTrue(twenty.getPartCount() > 1);
        assertEquals(area(round(20)), partArea(twenty), EPSILON);
    }

    /**
     * The parts of random outlines have their area and hold the same points.
     */
    @Test
    void testRandomOutlines()
    {
        final RandomSource random = new RandomSource(590L);
        for (int i = 0; i < OUTLINES; i++)
        {
            final double[] outline = star(random, 3 + random.nextInt(25));
            final CompoundShape shape = new CompoundShape();
            shape.addOutline(outline);

            assertEquals(area(outline), partArea(shape), EPSILON);
            for (int p = 0; p < POINTS; p++)
            {
                final double x = random.nextDouble() * 4.0 - 2.0;
                final double y = random.nextDouble() * 4.0 - 2.0;
                final int index = i;
                assertEquals(isInside(outline, x, y), holds(shape, x, y), () -> "Outline " + index);
            }
        }
    }

    /**
     * An outline that is no simple counter-clockwise line is refused, and the compound is unchanged.
     *
     * @param outline The outline.
     */
    @ParameterizedTest
    @MethodSource("getRefused")
    void testRefusedOutline(double[] outline)
    {
        final CompoundShape shape = new CompoundShape();

        assertThrows(IllegalArgumentException.class, () -> shape.addOutline(outline));
        assertEquals(0, shape.getPartCount());
    }

    /**
     * The other arguments are checked.
     */
    @Test
    void testRefused()
    {
        final CompoundShape shape = new CompoundShape();
        shape.add(new Circle(0.0, 0.0, 1.0));
        shape.add(new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0));
        final Circle point = new Circle();

        assertThrows(IllegalArgumentException.class, () -> shape.add((Circle) null));
        assertThrows(IllegalArgumentException.class, () -> shape.add((ConvexShape) null));
        assertThrows(IllegalArgumentException.class, () -> shape.add(point));
        assertThrows(IllegalArgumentException.class, () -> shape.addOutline(null));
        assertThrows(IllegalArgumentException.class, () -> shape.isCircle(2));
        assertThrows(IllegalArgumentException.class, () -> shape.isCircle(-1));
        assertThrows(IllegalArgumentException.class, () -> shape.getCircle(1));
        assertThrows(IllegalArgumentException.class, () -> shape.getPolygon(0));
        assertThrows(IllegalArgumentException.class, () -> shape.setPose(0.0, Double.NaN, 0.0));
        assertEquals(2, shape.getPartCount());
        assertEquals(0.0, shape.getY());
    }

    /**
     * The mass of a compound is that of its parts, about their common center, whatever its pose.
     */
    @Test
    void testMass()
    {
        final CompoundShape shape = new CompoundShape();
        shape.add(new OrientedBox(-0.5, 0.0, 0.5, 1.0, 0.0));
        shape.add(new OrientedBox(1.0, 0.0, 1.0, 1.0, 0.0));
        final MassData mass = new MassData();
        mass.compute(shape, 2.0);

        assertEquals(12.0, mass.getMass(), EPSILON);
        assertEquals(0.5, mass.getCenterX(), EPSILON);
        assertEquals(0.0, mass.getCenterY(), EPSILON);
        assertEquals(12.0 * (9.0 + 4.0) / 12.0, mass.getInertia(), EPSILON);

        shape.setPose(3.0, 4.0, 90.0);
        mass.compute(shape, 0.0);

        assertEquals(0.0, mass.getMass());
        assertEquals(0.0, mass.getInertia());
        assertEquals(3.0, mass.getCenterX(), EPSILON);
        assertEquals(4.5, mass.getCenterY(), EPSILON);
    }

    /**
     * A circle in a compound adds its own mass; a compound without part has none.
     */
    @Test
    void testMassOfCircles()
    {
        final CompoundShape shape = new CompoundShape();
        final MassData mass = new MassData();

        assertThrows(IllegalArgumentException.class, () -> mass.compute(shape, 1.0));

        shape.add(new Circle(-1.0, 0.0, 1.0));
        shape.add(new Circle(1.0, 0.0, 1.0));
        mass.compute(shape, 1.0);

        assertEquals(2.0 * Math.PI, mass.getMass(), EPSILON);
        assertEquals(0.0, mass.getCenterX(), EPSILON);
        assertEquals(2.0 * (Math.PI / 2.0 + Math.PI), mass.getInertia(), EPSILON);
    }

    /**
     * Placing a compound allocates nothing.
     */
    @Test
    void testPoseAllocatesNothing()
    {
        final CompoundShape shape = new CompoundShape();
        shape.addOutline(CORNER);
        shape.add(new Circle(0.0, 0.0, 1.0));
        final long tolerance = 1024L;
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                shape.setPose(i, -i, i);
            }
        }, tolerance);

        assertTrue(allocated < tolerance, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Creates a regular outline.
     *
     * @param count The number of vertices.
     * @return The coordinates.
     */
    private static double[] round(int count)
    {
        final double[] outline = new double[count * 2];
        for (int i = 0; i < count; i++)
        {
            outline[i * 2] = Math.cos(2.0 * Math.PI * i / count);
            outline[i * 2 + 1] = Math.sin(2.0 * Math.PI * i / count);
        }
        return outline;
    }

    /**
     * Creates an outline of random radii around the origin, simple and mostly concave.
     *
     * @param random The random source.
     * @param count The number of vertices.
     * @return The coordinates.
     */
    private static double[] star(RandomSource random, int count)
    {
        final double[] outline = round(count);
        for (int i = 0; i < count; i++)
        {
            final double radius = 0.2 + 1.8 * random.nextDouble();
            outline[i * 2] *= radius;
            outline[i * 2 + 1] *= radius;
        }
        return outline;
    }

    /**
     * Returns the area of an outline.
     *
     * @param outline The coordinates.
     * @return The area.
     */
    private static double area(double[] outline)
    {
        double area = 0.0;
        for (int i = 0; i < outline.length; i += 2)
        {
            final int next = (i + 2) % outline.length;
            area += (outline[i] * outline[next + 1] - outline[next] * outline[i + 1]) / 2.0;
        }
        return area;
    }

    /**
     * Returns the area of the parts.
     *
     * @param shape The compound of polygons.
     * @return The area.
     */
    private static double partArea(CompoundShape shape)
    {
        double area = 0.0;
        for (int i = 0; i < shape.getPartCount(); i++)
        {
            area += area(vertices(shape.getPolygon(i)));
        }
        return area;
    }

    /**
     * Returns the vertices of a polygon.
     *
     * @param polygon The polygon.
     * @return The coordinates.
     */
    private static double[] vertices(ConvexPolygon polygon)
    {
        final double[] vertices = new double[polygon.getVertexCount() * 2];
        for (int i = 0; i < polygon.getVertexCount(); i++)
        {
            vertices[i * 2] = polygon.getVertexX(i);
            vertices[i * 2 + 1] = polygon.getVertexY(i);
        }
        return vertices;
    }

    /**
     * Tells whether a part holds a point.
     *
     * @param shape The compound of polygons.
     * @param x The horizontal coordinate.
     * @param y The vertical coordinate.
     * @return {@code true} if inside.
     */
    private static boolean holds(CompoundShape shape, double x, double y)
    {
        boolean inside = false;
        for (int i = 0; i < shape.getPartCount(); i++)
        {
            inside |= isInside(vertices(shape.getPolygon(i)), x, y);
        }
        return inside;
    }

    /**
     * Tells whether an outline holds a point, by the parity of its crossings.
     *
     * @param outline The coordinates.
     * @param x The horizontal coordinate.
     * @param y The vertical coordinate.
     * @return {@code true} if inside.
     */
    private static boolean isInside(double[] outline, double x, double y)
    {
        boolean inside = false;
        for (int i = 0; i < outline.length; i += 2)
        {
            final int next = (i + 2) % outline.length;
            final double ay = outline[i + 1];
            final double by = outline[next + 1];
            if (ay > y != by > y && x < outline[i] + (outline[next] - outline[i]) * (y - ay) / (by - ay))
            {
                inside = !inside;
            }
        }
        return inside;
    }
}
