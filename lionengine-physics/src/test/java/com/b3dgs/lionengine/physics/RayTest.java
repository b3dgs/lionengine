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

import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of {@link Ray}: rays against boxes and circles, sweeps of boxes and circles, against hand-computed contacts
 * and against a brute-force reference sampling the displacement (REQ-PHYS-002, ADR-0210).
 */
final class RayTest
{
    /** Tolerance of a computed value. */
    private static final double EPSILON = 1e-9;
    /** Samples of the displacement for the reference. */
    private static final int SAMPLES = 2048;
    /** Cosine under which a contact is a near graze, whose overlap can be shorter than the tolerance. */
    private static final double GRAZING = 1e-3;
    /** Random cases per reference test. */
    private static final int CASES = 3000;

    /**
     * An overlap of the moving shape and the still one at a fraction of the displacement.
     */
    @FunctionalInterface
    private interface Overlap
    {
        /**
         * Tells whether the shapes overlap at a fraction.
         *
         * @param t The fraction.
         * @return {@code true} if they overlap.
         */
        boolean at(double t);
    }

    /**
     * Returns a random coordinate, a multiple of a quarter for half of the calls so that edges are met exactly.
     *
     * @param random The random source.
     * @param range The range, from {@code -range} to {@code range}.
     * @return The coordinate.
     */
    private static double coordinate(RandomSource random, double range)
    {
        final double value = (random.nextDouble() * 2.0 - 1.0) * range;
        return random.nextInt(2) == 0 ? Math.round(value * 4.0) / 4.0 : value;
    }

    /**
     * Returns a random size, zero for some calls.
     *
     * @param random The random source.
     * @return The size, from {@code 0} to {@code 3}.
     */
    private static double size(RandomSource random)
    {
        final double value = random.nextDouble() * 3.0;
        return random.nextInt(8) == 0 ? 0.0 : Math.round(value * 4.0) / 4.0;
    }

    /**
     * Returns a random displacement component, zero for some calls.
     *
     * @param random The random source.
     * @return The component.
     */
    private static double delta(RandomSource random)
    {
        return random.nextInt(4) == 0 ? 0.0 : coordinate(random, 10.0);
    }

    /**
     * Checks a test result against the reference.
     *
     * @param met The result of the test.
     * @param hit The hit of the test.
     * @param overlap The overlap of the shapes along the displacement.
     * @param dx The displacement horizontal component.
     * @param dy The displacement vertical component.
     */
    private static void assertReference(boolean met, RayHit hit, Overlap overlap, double dx, double dy)
    {
        if (overlap.at(0.0))
        {
            assertTrue(met);
            assertEquals(0.0, hit.getFraction());
            assertEquals(0.0, hit.getNormalX());
            assertEquals(0.0, hit.getNormalY());
            return;
        }
        int first = -1;
        for (int i = 1; i <= SAMPLES && first < 0; i++)
        {
            if (overlap.at((double) i / SAMPLES))
            {
                first = i;
            }
        }
        if (first > 0)
        {
            assertTrue(met, "Missed a contact");
            assertTrue(hit.getFraction() <= (double) first / SAMPLES + EPSILON, hit::toString);
            assertTrue(hit.getFraction() >= (double) (first - 1) / SAMPLES - EPSILON, hit::toString);
        }
        if (met)
        {
            final double t = hit.getFraction();
            assertTrue(t < EPSILON || !overlap.at(t - EPSILON), () -> "Overlap before the contact " + hit);
            final double normalX = hit.getNormalX();
            final double normalY = hit.getNormalY();
            final double facing = -(normalX * dx + normalY * dy) / Math.sqrt(dx * dx + dy * dy);
            if (t < 1.0 - EPSILON && facing > GRAZING)
            {
                assertTrue(overlap.at(t + EPSILON), () -> "No overlap after " + hit);
            }
            assertEquals(1.0, Math.sqrt(normalX * normalX + normalY * normalY), EPSILON, hit::toString);
            assertTrue(normalX * dx + normalY * dy <= EPSILON, () -> "Normal along the motion " + hit);
        }
    }

    /**
     * A ray meets the side of a box with its normal.
     */
    @Test
    void testBoxSide()
    {
        final Box box = new Box(1.0, 0.5, 2.0, 1.0);
        final RayHit hit = new RayHit();

        assertTrue(Ray.box(-2.0, 0.5, 4.0, 0.0, box, hit));
        assertHit(hit, 0.5, 0.0, 0.5, -1.0, 0.0);
        assertTrue(Ray.box(1.5, 3.0, 0.0, -4.0, box, hit));
        assertHit(hit, 0.5, 1.5, 1.0, 0.0, 1.0);
        assertTrue(Ray.box(5.0, 0.25, -6.0, 0.0, box, hit));
        assertHit(hit, 0.5, 2.0, 0.25, 1.0, 0.0);
        assertTrue(Ray.box(0.5, -1.0, 0.0, 2.0, box, hit));
        assertHit(hit, 0.5, 0.5, 0.0, 0.0, -1.0);
    }

    /**
     * A ray that reaches a box at its end meets it at the fraction one; a shorter one misses it.
     */
    @Test
    void testBoxReach()
    {
        final Box box = new Box(1.0, 0.5, 2.0, 1.0);
        final RayHit hit = new RayHit();

        assertTrue(Ray.box(-2.0, 0.5, 2.0, 0.0, box, hit));
        assertHit(hit, 1.0, 0.0, 0.5, -1.0, 0.0);
        hit.set(0.5, 9.0, 9.0, 0.0, 0.0);
        assertFalse(Ray.box(-2.0, 0.5, 1.5, 0.0, box, hit));
        assertHit(hit, 0.5, 9.0, 9.0, 0.0, 0.0);
    }

    /**
     * A ray along an edge or through a corner only grazes the box and does not meet it; entering through a corner
     * meets it with the vertical normal.
     */
    @Test
    void testBoxGraze()
    {
        final Box box = new Box(1.0, 0.5, 2.0, 1.0);
        final RayHit hit = new RayHit();

        assertFalse(Ray.box(-1.0, 1.0, 4.0, 0.0, box, hit));
        assertFalse(Ray.box(0.0, -1.0, 0.0, 4.0, box, hit));
        assertFalse(Ray.box(-1.0, 0.0, 2.0, 2.0, box, hit));
        assertTrue(Ray.box(-1.0, -1.0, 2.0, 2.0, box, hit));
        assertHit(hit, 0.5, 0.0, 0.0, 0.0, -1.0);
    }

    /**
     * An origin inside a box meets it at zero with a zero normal; an origin on its side meets it moving in and not
     * moving out; a ray of zero length meets only a box strictly containing its origin.
     */
    @Test
    void testBoxOrigin()
    {
        final Box box = new Box(1.0, 0.5, 2.0, 1.0);
        final RayHit hit = new RayHit();

        assertTrue(Ray.box(1.0, 0.5, 5.0, 3.0, box, hit));
        assertHit(hit, 0.0, 1.0, 0.5, 0.0, 0.0);
        assertTrue(Ray.box(0.0, 0.5, 1.0, 0.0, box, hit));
        assertHit(hit, 0.0, 0.0, 0.5, -1.0, 0.0);
        assertFalse(Ray.box(0.0, 0.5, -1.0, 0.0, box, hit));
        assertTrue(Ray.box(1.5, 0.5, 0.0, 0.0, box, hit));
        assertHit(hit, 0.0, 1.5, 0.5, 0.0, 0.0);
        assertFalse(Ray.box(0.0, 0.5, 0.0, 0.0, box, hit));
        assertFalse(Ray.box(1.0, 0.5, 1.0, 1.0, new Box(1.0, 0.5, 0.0, 0.0), hit));
    }

    /**
     * Rays against random boxes agree with the reference.
     */
    @Test
    void testBoxReference()
    {
        final RandomSource random = new RandomSource(1L);
        final RayHit hit = new RayHit();
        for (int i = 0; i < CASES; i++)
        {
            final Box box = new Box(coordinate(random, 4.0), coordinate(random, 4.0), size(random), size(random));
            final double x = coordinate(random, 5.0);
            final double y = coordinate(random, 5.0);
            final double dx = delta(random);
            final double dy = delta(random);
            final boolean met = Ray.box(x, y, dx, dy, box, hit);

            assertReference(met, hit, t -> Circle.overlaps(x + t * dx, y + t * dy, 0.0, box), dx, dy);
            if (met)
            {
                assertEquals(x + hit.getFraction() * dx, hit.getX());
                assertEquals(y + hit.getFraction() * dy, hit.getY());
            }
        }
    }

    /**
     * A ray meets a circle with the normal from its center; a tangent ray does not meet it; an origin inside meets it
     * at zero.
     */
    @Test
    void testCircle()
    {
        final Circle circle = new Circle(0.0, 0.0, 1.0);
        final RayHit hit = new RayHit();

        assertTrue(Ray.circle(-3.0, 0.0, 4.0, 0.0, circle, hit));
        assertHit(hit, 0.5, -1.0, 0.0, -1.0, 0.0);
        assertTrue(Ray.circle(0.0, 3.0, 0.0, -2.0, circle, hit));
        assertHit(hit, 1.0, 0.0, 1.0, 0.0, 1.0);
        assertFalse(Ray.circle(-3.0, 1.0, 6.0, 0.0, circle, hit));
        assertFalse(Ray.circle(-3.0, 0.0, 1.0, 0.0, circle, hit));
        assertFalse(Ray.circle(-3.0, 0.0, -4.0, 0.0, circle, hit));
        assertTrue(Ray.circle(0.5, 0.0, 4.0, 0.0, circle, hit));
        assertHit(hit, 0.0, 0.5, 0.0, 0.0, 0.0);
        assertTrue(Ray.circle(-1.0, 0.0, 1.0, 0.0, circle, hit));
        assertHit(hit, 0.0, -1.0, 0.0, -1.0, 0.0);
        assertFalse(Ray.circle(-1.0, 0.0, -1.0, 0.0, circle, hit));
        assertFalse(Ray.circle(-1.0, 0.0, 2.0, 0.0, new Circle(0.0, 0.0, 0.0), hit));
    }

    /**
     * Rays against random circles agree with the reference.
     */
    @Test
    void testCircleReference()
    {
        final RandomSource random = new RandomSource(2L);
        final RayHit hit = new RayHit();
        for (int i = 0; i < CASES; i++)
        {
            final Circle circle = new Circle(coordinate(random, 4.0), coordinate(random, 4.0), size(random));
            final double x = coordinate(random, 5.0);
            final double y = coordinate(random, 5.0);
            final double dx = delta(random);
            final double dy = delta(random);
            final boolean met = Ray.circle(x, y, dx, dy, circle, hit);

            assertReference(met,
                            hit,
                            t -> Circle.overlaps(x + t * dx,
                                                 y + t * dy,
                                                 0.0,
                                                 circle.getX(),
                                                 circle.getY(),
                                                 circle.getRadius()),
                            dx,
                            dy);
        }
    }

    /**
     * A fast box meets a thin wall at the start of the contact; a box resting on a floor and moving along it meets
     * nothing, moving into it meets it at zero.
     */
    @Test
    void testSweepBox()
    {
        final RayHit hit = new RayHit();
        final Box shot = new Box(0.0, 0.0, 1.0, 1.0);

        assertTrue(Ray.sweepBox(shot, 100.0, 0.0, new Box(50.0, 0.0, 0.1, 4.0), hit));
        assertHit(hit, (49.95 - 0.5) / 100.0, 49.45, 0.0, -1.0, 0.0);

        final Box walker = new Box(0.0, 1.5, 1.0, 1.0);
        final Box floor = new Box(0.0, 0.5, 10.0, 1.0);
        assertFalse(Ray.sweepBox(walker, 3.0, 0.0, floor, hit));
        assertFalse(Ray.sweepBox(walker, 3.0, 0.5, floor, hit));
        assertTrue(Ray.sweepBox(walker, 3.0, -0.5, floor, hit));
        assertHit(hit, 0.0, 0.0, 1.5, 0.0, 1.0);
        assertTrue(Ray.sweepBox(new Box(0.0, 1.0, 1.0, 1.0), 3.0, 0.0, floor, hit));
        assertHit(hit, 0.0, 0.0, 1.0, 0.0, 0.0);
    }

    /**
     * A box meets a circle on its flat side and on its corner.
     */
    @Test
    void testSweepBoxCircle()
    {
        final RayHit hit = new RayHit();
        final Circle ball = new Circle(0.0, 0.0, 1.0);

        assertTrue(Ray.sweepBox(new Box(-5.0, 0.0, 2.0, 2.0), 10.0, 0.0, ball, hit));
        assertHit(hit, 0.3, -2.0, 0.0, -1.0, 0.0);
        final double corner = (2.0 - Math.sqrt(0.5)) / 6.0;
        assertTrue(Ray.sweepBox(new Box(-3.0, -3.0, 2.0, 2.0), 6.0, 6.0, ball, hit));
        assertHit(hit, corner, -3.0 + corner * 6.0, -3.0 + corner * 6.0, -Math.sqrt(0.5), -Math.sqrt(0.5));
        assertFalse(Ray.sweepBox(new Box(-5.0, 2.0, 2.0, 2.0), 10.0, 0.0, ball, hit));
        assertTrue(Ray.sweepBox(new Box(0.5, 0.0, 2.0, 2.0), 10.0, 0.0, ball, hit));
        assertHit(hit, 0.0, 0.5, 0.0, 0.0, 0.0);
    }

    /**
     * A circle meets a box on its flat side and on its corner, and a circle meets a circle on the line of their
     * centers.
     */
    @Test
    void testSweepCircle()
    {
        final RayHit hit = new RayHit();
        final Box box = new Box(0.0, 0.0, 2.0, 2.0);

        assertTrue(Ray.sweepCircle(new Circle(-5.0, 0.0, 1.0), 10.0, 0.0, box, hit));
        assertHit(hit, 0.3, -2.0, 0.0, -1.0, 0.0);
        final double corner = (2.0 - Math.sqrt(0.5)) / 6.0;
        assertTrue(Ray.sweepCircle(new Circle(-3.0, -3.0, 1.0), 6.0, 6.0, box, hit));
        assertHit(hit, corner, -3.0 + corner * 6.0, -3.0 + corner * 6.0, -Math.sqrt(0.5), -Math.sqrt(0.5));
        assertFalse(Ray.sweepCircle(new Circle(-3.0, 2.0, 1.0), 6.0, 0.0, box, hit));
        assertTrue(Ray.sweepCircle(new Circle(0.0, 3.0, 0.0), 0.0, -4.0, box, hit));
        assertHit(hit, 0.5, 0.0, 1.0, 0.0, 1.0);

        assertTrue(Ray.sweepCircle(new Circle(-5.0, 0.0, 1.0), 10.0, 0.0, new Circle(0.0, 0.0, 1.0), hit));
        assertHit(hit, 0.3, -2.0, 0.0, -1.0, 0.0);
        assertFalse(Ray.sweepCircle(new Circle(-5.0, 2.0, 1.0), 10.0, 0.0, new Circle(0.0, 0.0, 1.0), hit));
        assertTrue(Ray.sweepCircle(new Circle(1.0, 0.0, 1.0), 1.0, 0.0, new Circle(0.0, 0.0, 1.0), hit));
        assertHit(hit, 0.0, 1.0, 0.0, 0.0, 0.0);
    }

    /**
     * Sweeps of random boxes and circles against random boxes and circles agree with the reference.
     */
    @Test
    void testSweepReference()
    {
        final RandomSource random = new RandomSource(3L);
        final RayHit hit = new RayHit();
        for (int i = 0; i < CASES; i++)
        {
            final double x = coordinate(random, 5.0);
            final double y = coordinate(random, 5.0);
            final double dx = delta(random);
            final double dy = delta(random);
            final Box movingBox = new Box(x, y, size(random), size(random));
            final Circle movingCircle = new Circle(x, y, size(random));
            final Box box = new Box(coordinate(random, 4.0), coordinate(random, 4.0), size(random), size(random));
            final Circle circle = new Circle(coordinate(random, 4.0), coordinate(random, 4.0), size(random));

            assertReference(Ray.sweepBox(movingBox, dx, dy, box, hit),
                            hit,
                            t -> moved(movingBox, t * dx, t * dy).overlaps(box),
                            dx,
                            dy);
            assertReference(Ray.sweepBox(movingBox, dx, dy, circle, hit),
                            hit,
                            t -> circle.overlaps(moved(movingBox, t * dx, t * dy)),
                            dx,
                            dy);
            assertReference(Ray.sweepCircle(movingCircle, dx, dy, box, hit),
                            hit,
                            t -> Circle.overlaps(x + t * dx, y + t * dy, movingCircle.getRadius(), box),
                            dx,
                            dy);
            assertReference(Ray.sweepCircle(movingCircle, dx, dy, circle, hit),
                            hit,
                            t -> circle.overlaps(new Circle(x + t * dx, y + t * dy, movingCircle.getRadius())),
                            dx,
                            dy);
        }
    }

    /**
     * Values that are not finite and {@code null} arguments are refused.
     */
    @Test
    void testRefused()
    {
        final Box box = new Box(0.0, 0.0, 1.0, 1.0);
        final Circle circle = new Circle(0.0, 0.0, 1.0);
        final RayHit hit = new RayHit();

        assertThrows(IllegalArgumentException.class, () -> Ray.box(Double.NaN, 0.0, 1.0, 0.0, box, hit));
        assertThrows(IllegalArgumentException.class, () -> Ray.box(0.0, Double.POSITIVE_INFINITY, 1.0, 0.0, box, hit));
        assertThrows(IllegalArgumentException.class, () -> Ray.box(0.0, 0.0, Double.NaN, 0.0, box, hit));
        assertThrows(IllegalArgumentException.class, () -> Ray.circle(0.0, 0.0, 1.0, Double.NaN, circle, hit));
        assertThrows(IllegalArgumentException.class, () -> Ray.box(0.0, 0.0, 1.0, 0.0, null, hit));
        assertThrows(IllegalArgumentException.class, () -> Ray.circle(0.0, 0.0, 1.0, 0.0, circle, null));
        assertThrows(IllegalArgumentException.class, () -> Ray.sweepBox(box, Double.NaN, 0.0, box, hit));
        assertThrows(IllegalArgumentException.class, () -> Ray.sweepBox(null, 1.0, 0.0, circle, hit));
        assertThrows(IllegalArgumentException.class, () -> Ray.sweepCircle(circle, 1.0, 0.0, (Box) null, hit));
        assertThrows(IllegalArgumentException.class, () -> Ray.sweepCircle(circle, 1.0, 0.0, circle, null));
    }

    /**
     * Returns a box moved by a displacement.
     *
     * @param box The box.
     * @param dx The horizontal displacement.
     * @param dy The vertical displacement.
     * @return A new box.
     */
    private static Box moved(Box box, double dx, double dy)
    {
        return new Box(box.getX() + dx, box.getY() + dy, box.getWidth(), box.getHeight());
    }

    /**
     * Checks a hit.
     *
     * @param hit The hit.
     * @param fraction The expected fraction.
     * @param x The expected point X.
     * @param y The expected point Y.
     * @param normalX The expected normal X.
     * @param normalY The expected normal Y.
     */
    private static void assertHit(RayHit hit, double fraction, double x, double y, double normalX, double normalY)
    {
        assertEquals(fraction, hit.getFraction(), EPSILON, hit::toString);
        assertEquals(x, hit.getX(), EPSILON, hit::toString);
        assertEquals(y, hit.getY(), EPSILON, hit::toString);
        assertEquals(normalX, hit.getNormalX(), EPSILON, hit::toString);
        assertEquals(normalY, hit.getNormalY(), EPSILON, hit::toString);
    }
}
