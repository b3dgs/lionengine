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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of {@link ContactManifold} against the brute-force reference of {@link ContactReference} on seeded random
 * circles, oriented boxes and convex polygons, for every ordered pair of kinds (REQ-PHYS-003, ADR-0222).
 */
final class ContactManifoldReferenceTest
{
    /** Random cases per pair of kinds. */
    private static final int CASES = 4000;
    /** Tolerance of a computed value, in meters. */
    private static final double EPSILON = 1e-9;
    /** Tolerance of a point on a surface, in meters. */
    private static final double SURFACE = 1e-7;
    /** Reference depths closer to zero are skipped, the shapes only touching within the rounding. */
    private static final double TOUCHING = 1e-7;

    /**
     * The manifold meets the shapes exactly when the reference depth is positive, its normal is a translation of
     * {@code B} out of {@code A} at most {@link ContactManifold#FACE_TOLERANCE} longer than the shortest one, its
     * deepest point is at most that deep and within the same tolerance of it (the clipping can cut the deepest vertex
     * of {@code B} off the reference edge), and every point has its two surface points on the two shapes.
     *
     * @param kindA The kind of {@code A}.
     * @param kindB The kind of {@code B}.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0", "0, 1", "0, 2", "1, 0", "1, 1", "1, 2", "2, 0", "2, 1", "2, 2"
    })
    void testAgainstReference(int kindA, int kindB)
    {
        final RandomSource random = new RandomSource(1L + kindA * ContactReference.KINDS + kindB);
        final ContactManifold manifold = new ContactManifold();
        int met = 0;
        int missed = 0;
        for (int i = 0; i < CASES; i++)
        {
            final ContactReference a = ContactReference.random(random, kindA);
            final ContactReference b = ContactReference.random(random, kindB);
            final boolean result = a.collide(manifold, b);
            final double reference = ContactReference.penetration(a, b);
            if (Math.abs(reference) > TOUCHING)
            {
                final String message = a + " / " + b + " / " + manifold + " / reference " + reference;
                assertEquals(reference > 0.0, result, message);
                assertEquals(result, manifold.getCount() > 0, message);
                if (result)
                {
                    assertManifold(manifold, a, b, reference, message);
                    met++;
                }
                else
                {
                    missed++;
                }
            }
        }
        assertTrue(met > CASES / 10, "Met: " + met);
        assertTrue(missed > CASES / 10, "Missed: " + missed);
    }

    /**
     * Checks a manifold of meeting shapes against the reference.
     *
     * @param manifold The manifold.
     * @param a The shape {@code A}.
     * @param b The shape {@code B}.
     * @param reference The reference depth, positive.
     * @param message The message of a failure.
     */
    private static void assertManifold(ContactManifold manifold,
                                       ContactReference a,
                                       ContactReference b,
                                       double reference,
                                       String message)
    {
        final boolean round = a.getKind() == ContactReference.CIRCLE || b.getKind() == ContactReference.CIRCLE;
        final double nx = manifold.getNormalX();
        final double ny = manifold.getNormalY();
        assertEquals(1.0, Math.sqrt(nx * nx + ny * ny), EPSILON, message);
        assertTrue(manifold.getCount() <= (round ? 1 : ContactManifold.MAX_POINTS), message);

        final double along = a.support(nx, ny) + b.support(-nx, -ny);
        final double tolerance = round ? SURFACE : ContactManifold.FACE_TOLERANCE + SURFACE;
        assertTrue(along >= reference - SURFACE, message);
        assertTrue(along <= reference + tolerance, message);

        double deepest = 0.0;
        for (int i = 0; i < manifold.getCount(); i++)
        {
            final double depth = manifold.getDepth(i);
            final double x = manifold.getPointX(i);
            final double y = manifold.getPointY(i);
            assertTrue(depth >= 0.0, message);
            deepest = Math.max(deepest, depth);
            final double half = depth * 0.5;
            assertEquals(0.0, a.signedDistance(x + nx * half, y + ny * half), SURFACE, message);
            assertEquals(0.0, b.signedDistance(x - nx * half, y - ny * half), SURFACE, message);
        }
        assertTrue(deepest <= along + SURFACE, message);
        assertTrue(deepest >= along - tolerance, message);
        if (manifold.getCount() == ContactManifold.MAX_POINTS)
        {
            assertNotEquals(manifold.getFeature(0), manifold.getFeature(1), message);
        }
        if (round)
        {
            assertSwapped(manifold, a, b, message);
        }
    }

    /**
     * Checks that swapping a pair with a circle negates the normal and keeps the point and the depth.
     *
     * @param manifold The manifold of {@code A} and {@code B}.
     * @param a The shape {@code A}.
     * @param b The shape {@code B}.
     * @param message The message of a failure.
     */
    private static void assertSwapped(ContactManifold manifold,
                                      ContactReference a,
                                      ContactReference b,
                                      String message)
    {
        final ContactManifold swapped = new ContactManifold();
        assertTrue(b.collide(swapped, a), message);
        assertEquals(manifold.getCount(), swapped.getCount(), message);
        assertEquals(-manifold.getNormalX(), swapped.getNormalX(), EPSILON, message);
        assertEquals(-manifold.getNormalY(), swapped.getNormalY(), EPSILON, message);
        assertEquals(manifold.getPointX(0), swapped.getPointX(0), EPSILON, message);
        assertEquals(manifold.getPointY(0), swapped.getPointY(0), EPSILON, message);
        assertEquals(manifold.getDepth(0), swapped.getDepth(0), EPSILON, message);
    }
}
