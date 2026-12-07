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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link ContactManifold} on hand-computed contacts: circles, a circle on a face, a vertex or inside a box,
 * boxes resting on each other, a turned corner, feature keys kept while sliding, touching shapes and validation
 * (REQ-PHYS-003, ADR-0222).
 */
final class ContactManifoldTest
{
    /** Tolerance of a computed value. */
    private static final double EPSILON = 1e-9;
    /** Half of the square root of two. */
    private static final double DIAGONAL = Math.sqrt(0.5);

    /**
     * Asserts the normal of a manifold.
     *
     * @param manifold The manifold.
     * @param x The expected X.
     * @param y The expected Y.
     */
    private static void assertNormal(ContactManifold manifold, double x, double y)
    {
        assertEquals(x, manifold.getNormalX(), EPSILON, manifold::toString);
        assertEquals(y, manifold.getNormalY(), EPSILON, manifold::toString);
    }

    /**
     * Asserts a point of a manifold.
     *
     * @param manifold The manifold.
     * @param index The point index.
     * @param x The expected X.
     * @param y The expected Y.
     * @param depth The expected depth.
     */
    private static void assertPoint(ContactManifold manifold, int index, double x, double y, double depth)
    {
        assertEquals(x, manifold.getPointX(index), EPSILON, manifold::toString);
        assertEquals(y, manifold.getPointY(index), EPSILON, manifold::toString);
        assertEquals(depth, manifold.getDepth(index), EPSILON, manifold::toString);
    }

    /**
     * A new manifold has no point and a zero normal.
     */
    @Test
    void testNew()
    {
        final ContactManifold manifold = new ContactManifold();

        assertEquals(0, manifold.getCount());
        assertNormal(manifold, 0.0, 0.0);
    }

    /**
     * Two overlapping circles meet along the line of their centers, at the middle of their surfaces.
     */
    @Test
    void testCircles()
    {
        final ContactManifold manifold = new ContactManifold();

        assertTrue(manifold.collide(new Circle(0.0, 0.0, 1.0), new Circle(1.5, 0.0, 1.0)));
        assertEquals(1, manifold.getCount());
        assertNormal(manifold, 1.0, 0.0);
        assertPoint(manifold, 0, 0.75, 0.0, 0.5);
        assertEquals(0, manifold.getFeature(0));
    }

    /**
     * Touching circles meet at a depth of zero; apart, they do not meet and the manifold is cleared.
     */
    @Test
    void testCirclesTouchingAndApart()
    {
        final ContactManifold manifold = new ContactManifold();
        final Circle a = new Circle(0.0, 0.0, 1.0);

        assertTrue(manifold.collide(a, new Circle(0.0, 2.0, 1.0)));
        assertNormal(manifold, 0.0, 1.0);
        assertPoint(manifold, 0, 0.0, 1.0, 0.0);
        assertFalse(manifold.collide(a, new Circle(2.5, 0.0, 1.0)));
        assertEquals(0, manifold.getCount());
        assertNormal(manifold, 0.0, 0.0);
    }

    /**
     * Circles of the same center meet along {@code (0, 1)} by the sum of their radii.
     */
    @Test
    void testCirclesSameCenter()
    {
        final ContactManifold manifold = new ContactManifold();

        assertTrue(manifold.collide(new Circle(1.0, 1.0, 1.0), new Circle(1.0, 1.0, 0.5)));
        assertNormal(manifold, 0.0, 1.0);
        assertPoint(manifold, 0, 1.0, 1.25, 1.5);
    }

    /**
     * A circle over the top face of a box meets it along the face normal; swapped, the normal is negated and the
     * point kept.
     */
    @Test
    void testCircleOnFace()
    {
        final ContactManifold manifold = new ContactManifold();
        final OrientedBox box = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);
        final Circle circle = new Circle(0.25, 1.5, 0.75);

        assertTrue(manifold.collide(box, circle));
        assertNormal(manifold, 0.0, 1.0);
        assertPoint(manifold, 0, 0.25, 0.875, 0.25);
        final int feature = manifold.getFeature(0);

        assertTrue(manifold.collide(circle, box));
        assertNormal(manifold, 0.0, -1.0);
        assertPoint(manifold, 0, 0.25, 0.875, 0.25);
        assertEquals(feature, manifold.getFeature(0));
    }

    /**
     * A circle beyond a corner of a box meets the corner along the line from it to the center.
     */
    @Test
    void testCircleOnVertex()
    {
        final ContactManifold manifold = new ContactManifold();
        final OrientedBox box = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);
        final double depth = 1.0 - DIAGONAL;

        assertTrue(manifold.collide(box, new Circle(1.5, 1.5, 1.0)));
        assertNormal(manifold, DIAGONAL, DIAGONAL);
        final double offset = depth * 0.5;
        assertPoint(manifold, 0, 1.0 - DIAGONAL * offset, 1.0 - DIAGONAL * offset, depth);
        final int vertex = manifold.getFeature(0);

        assertTrue(manifold.collide(box, new Circle(0.25, 1.5, 0.75)));
        assertNotEquals(vertex, manifold.getFeature(0));
        assertFalse(manifold.collide(box, new Circle(1.75, 1.75, 1.0)));
    }

    /**
     * A circle whose center is inside a box meets the nearest face, deeper than its radius.
     */
    @Test
    void testCircleInside()
    {
        final ContactManifold manifold = new ContactManifold();
        final ConvexPolygon square = new ConvexPolygon(new double[]
        {
            -1.0, -1.0, 1.0, -1.0, 1.0, 1.0, -1.0, 1.0
        });

        assertTrue(manifold.collide(square, new Circle(0.0, 0.8, 0.1)));
        assertNormal(manifold, 0.0, 1.0);
        assertPoint(manifold, 0, 0.0, 0.85, 0.3);
    }

    /**
     * A box resting into a wider one meets it at the two corners of its bottom edge, along the top normal of the
     * lower box; touching, at a depth of zero; apart, not at all.
     */
    @Test
    void testBoxesResting()
    {
        final ContactManifold manifold = new ContactManifold();
        final OrientedBox ground = new OrientedBox(0.0, 0.0, 1.0, 0.5, 0.0);
        final OrientedBox box = new OrientedBox(0.25, 0.9, 0.5, 0.5, 0.0);

        assertTrue(manifold.collide(ground, box));
        assertEquals(ContactManifold.MAX_POINTS, manifold.getCount());
        assertNormal(manifold, 0.0, 1.0);
        assertPoint(manifold, 0, -0.25, 0.45, 0.1);
        assertPoint(manifold, 1, 0.75, 0.45, 0.1);
        assertNotEquals(manifold.getFeature(0), manifold.getFeature(1));

        box.setPose(0.25, 1.0, 0.0);
        assertTrue(manifold.collide(ground, box));
        assertEquals(ContactManifold.MAX_POINTS, manifold.getCount());
        assertPoint(manifold, 0, -0.25, 0.5, 0.0);

        box.setPose(0.25, 1.25, 0.0);
        assertFalse(manifold.collide(ground, box));
    }

    /**
     * A box hanging over the edge of another one is clipped to the end of the reference edge.
     */
    @Test
    void testBoxesClipped()
    {
        final ContactManifold manifold = new ContactManifold();
        final OrientedBox ground = new OrientedBox(0.0, 0.0, 1.0, 0.5, 0.0);
        final ConvexPolygon box = new ConvexPolygon(new double[]
        {
            -0.5, -0.5, 0.5, -0.5, 0.5, 0.5, -0.5, 0.5
        });
        box.setPose(1.25, 0.9, 0.0);

        assertTrue(manifold.collide(ground, box));
        assertEquals(ContactManifold.MAX_POINTS, manifold.getCount());
        assertNormal(manifold, 0.0, 1.0);
        assertPoint(manifold, 0, 0.75, 0.45, 0.1);
        assertPoint(manifold, 1, 1.0, 0.45, 0.1);
    }

    /**
     * The feature keys stay the same while a box slides on another one, and change when it rests on another edge.
     */
    @Test
    void testFeaturesKept()
    {
        final ContactManifold manifold = new ContactManifold();
        final OrientedBox ground = new OrientedBox(0.0, 0.0, 4.0, 0.5, 0.0);
        final OrientedBox box = new OrientedBox(0.0, 0.9, 0.5, 0.5, 0.0);
        assertTrue(manifold.collide(ground, box));
        final int first = manifold.getFeature(0);
        final int second = manifold.getFeature(1);

        box.setPose(0.3, 0.89, 1.0);
        assertTrue(manifold.collide(ground, box));
        assertEquals(first, manifold.getFeature(0));
        assertEquals(second, manifold.getFeature(1));

        box.setPose(0.3, 0.9, 90.0);
        assertTrue(manifold.collide(ground, box));
        assertNotEquals(first, manifold.getFeature(0));
    }

    /**
     * A box turned by 45 degrees meets a box by its lowest corner only; swapped, the other box holds the reference
     * edge and the normal is still from the first shape to the second.
     */
    @Test
    void testTurnedCorner()
    {
        final ContactManifold manifold = new ContactManifold();
        final OrientedBox ground = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);
        final OrientedBox diamond = new OrientedBox(0.0, 1.0 + DIAGONAL - 0.1, 0.5, 0.5, 45.0);

        assertTrue(manifold.collide(ground, diamond));
        assertEquals(1, manifold.getCount());
        assertNormal(manifold, 0.0, 1.0);
        assertPoint(manifold, 0, 0.0, 0.95, 0.1);

        assertTrue(manifold.collide(diamond, ground));
        assertEquals(1, manifold.getCount());
        assertNormal(manifold, 0.0, -1.0);
        assertPoint(manifold, 0, 0.0, 0.95, 0.1);
    }

    /**
     * A box and a polygon of the same square give the same manifold.
     */
    @Test
    void testPolygonAsBox()
    {
        final OrientedBox box = new OrientedBox(0.3, 0.2, 0.5, 0.5, 20.0);
        final ConvexPolygon polygon = new ConvexPolygon(new double[]
        {
            -0.5, -0.5, 0.5, -0.5, 0.5, 0.5, -0.5, 0.5
        });
        polygon.setPose(0.3, 0.2, 20.0);
        final OrientedBox other = new OrientedBox(1.0, 0.5, 0.75, 0.25, -10.0);
        final ContactManifold expected = new ContactManifold();
        final ContactManifold actual = new ContactManifold();

        assertTrue(expected.collide(box, other));
        assertTrue(actual.collide(polygon, other));
        assertEquals(expected.toString(), actual.toString());
        assertTrue(expected.collide(other, box));
        assertTrue(actual.collide(other, polygon));
        assertEquals(expected.toString(), actual.toString());
        assertTrue(expected.collide(box, box));
        assertTrue(actual.collide(polygon, polygon));
        assertEquals(expected.toString(), actual.toString());
        final Circle circle = new Circle(0.9, 0.2, 0.25);
        assertTrue(expected.collide(box, circle));
        assertTrue(actual.collide(polygon, circle));
        assertEquals(expected.toString(), actual.toString());
        assertTrue(expected.collide(circle, box));
        assertTrue(actual.collide(circle, polygon));
        assertEquals(expected.toString(), actual.toString());
    }

    /**
     * Clearing removes the points and the normal.
     */
    @Test
    void testClear()
    {
        final ContactManifold manifold = new ContactManifold();
        assertTrue(manifold.collide(new Circle(0.0, 0.0, 1.0), new Circle(1.0, 0.0, 1.0)));

        manifold.clear();

        assertEquals(0, manifold.getCount());
        assertNormal(manifold, 0.0, 0.0);
        assertTrue(manifold.toString().startsWith("ContactManifold[normal="), manifold::toString);
    }

    /**
     * A {@code null} shape is refused by every pair, the manifold unchanged.
     */
    @Test
    void testNullRefused()
    {
        final ContactManifold manifold = new ContactManifold();
        final Circle circle = new Circle(0.0, 0.0, 1.0);
        final OrientedBox box = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);
        final ConvexPolygon polygon = new ConvexPolygon(new double[]
        {
            0.0, 0.0, 1.0, 0.0, 0.0, 1.0
        });
        assertTrue(manifold.collide(circle, circle));

        assertThrows(IllegalArgumentException.class, () -> manifold.collide(circle, (Circle) null));
        assertThrows(IllegalArgumentException.class, () -> manifold.collide(circle, (OrientedBox) null));
        assertThrows(IllegalArgumentException.class, () -> manifold.collide(circle, (ConvexPolygon) null));
        assertThrows(IllegalArgumentException.class, () -> manifold.collide(box, (Circle) null));
        assertThrows(IllegalArgumentException.class, () -> manifold.collide(box, (OrientedBox) null));
        assertThrows(IllegalArgumentException.class, () -> manifold.collide(box, (ConvexPolygon) null));
        assertThrows(IllegalArgumentException.class, () -> manifold.collide(polygon, (Circle) null));
        assertThrows(IllegalArgumentException.class, () -> manifold.collide(polygon, (OrientedBox) null));
        assertThrows(IllegalArgumentException.class, () -> manifold.collide(polygon, (ConvexPolygon) null));
        assertThrows(IllegalArgumentException.class, () -> manifold.collide((Circle) null, circle));
        assertEquals(1, manifold.getCount());
    }

    /**
     * A point index outside the count is refused.
     */
    @Test
    void testPointRefused()
    {
        final ContactManifold manifold = new ContactManifold();
        assertTrue(manifold.collide(new Circle(0.0, 0.0, 1.0), new Circle(1.0, 0.0, 1.0)));

        assertThrows(IllegalArgumentException.class, () -> manifold.getPointX(1));
        assertThrows(IllegalArgumentException.class, () -> manifold.getPointY(-1));
        assertThrows(IllegalArgumentException.class, () -> manifold.getDepth(1));
        assertThrows(IllegalArgumentException.class, () -> manifold.getFeature(1));
    }
}
