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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Angles;

/**
 * Tests of {@link Track}: its lines and arcs, the places and directions along it, the crossings from its up side, the
 * validation and the queries without allocation (REQ-STD-022, ADR-0312).
 */
final class TrackTest
{
    /** Tolerance of a computed coordinate, in meters or degrees. */
    private static final double EPSILON = 1e-12;
    /** Queries of a measured round. */
    private static final int CALLS = 10_000;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates the test.
     */
    TrackTest()
    {
        super();
    }

    /**
     * The normalization of the directions, the one of {@link Angles}, has the bits of the remainder of a turn moved
     * into {@code [0, 360)} over a sweep of angles, but for a zero, always positive.
     */
    @Test
    void testNormalizedDirection()
    {
        final SplittableRandom random = new SplittableRandom(1L);
        for (int i = 0; i < 100_000; i++)
        {
            final double whole = i % 1500 - 750.0;
            final double angle = i % 2 == 0 ? whole : random.nextDouble(-2000.0, 2000.0);
            double expected = angle % 360.0;
            expected = expected < 0.0 ? expected + 360.0 : expected;
            expected = expected == 0.0 || expected >= 360.0 ? 0.0 : expected;

            assertEquals(expected, new Track(0.0, 0.0, angle).line(1.0).getAngle(0.0));
        }
    }

    /**
     * A track without piece has a length of zero and every distance is its start, its angle brought into
     * {@code [0, 360)}.
     */
    @Test
    void testEmpty()
    {
        final Track track = new Track(1.0, 2.0, -270.0);

        assertEquals(0.0, track.getLength());
        assertEquals(1.0, track.getX(5.0));
        assertEquals(2.0, track.getY(-5.0));
        assertEquals(90.0, track.getAngle(0.0));
        assertEquals(0.0, track.getDirectionX(0.0), EPSILON);
        assertEquals(1.0, track.getDirectionY(0.0));
        assertEquals(Track.NO_CROSSING, track.cross(0.0, 1.0, 0.0, -1.0));
        assertEquals(0.0, new Track(0.0, 0.0, 720.0).getAngle(0.0));
    }

    /**
     * A line goes straight in the direction of the start; a distance outside the track is clamped.
     */
    @Test
    void testLine()
    {
        final Track track = new Track(1.0, 1.0, 90.0);

        assertSame(track, track.line(2.0));
        assertEquals(2.0, track.getLength());
        assertEquals(1.0, track.getX(1.0), EPSILON);
        assertEquals(2.0, track.getY(1.0));
        assertEquals(1.0, track.getY(-1.0));
        assertEquals(3.0, track.getY(5.0));
        assertEquals(90.0, track.getAngle(1.5));
        assertEquals(1.0, track.getDirectionY(1.5));
    }

    /**
     * A loop is an arc of a full turn to the left: up the right side, upside down at its top, down the left side and
     * back to its start.
     */
    @Test
    void testLoop()
    {
        final Track track = new Track(0.0, 0.0, 0.0).arc(1.0, 360.0);
        final double quarter = Math.PI / 2.0;

        assertEquals(2.0 * Math.PI, track.getLength(), EPSILON);
        assertEquals(1.0, track.getX(quarter), EPSILON);
        assertEquals(1.0, track.getY(quarter), EPSILON);
        assertEquals(90.0, track.getAngle(quarter), EPSILON);
        assertEquals(0.0, track.getX(2.0 * quarter), EPSILON);
        assertEquals(2.0, track.getY(2.0 * quarter), EPSILON);
        assertEquals(180.0, track.getAngle(2.0 * quarter), EPSILON);
        assertEquals(-1.0, track.getDirectionX(2.0 * quarter), EPSILON);
        assertEquals(-1.0, track.getX(3.0 * quarter), EPSILON);
        assertEquals(270.0, track.getAngle(3.0 * quarter), EPSILON);
        assertEquals(0.0, track.getX(track.getLength()), EPSILON);
        assertEquals(0.0, track.getY(track.getLength()), EPSILON);
    }

    /**
     * An arc of a negative sweep turns right, its up side outside its circle.
     */
    @Test
    void testRightArc()
    {
        final Track track = new Track(0.0, 0.0, 0.0).arc(1.0, -90.0);

        assertEquals(1.0, track.getX(track.getLength()), EPSILON);
        assertEquals(-1.0, track.getY(track.getLength()), EPSILON);
        assertEquals(270.0, track.getAngle(track.getLength()), EPSILON);
        assertEquals(-1.0, track.getDirectionY(track.getLength()), EPSILON);
        assertEquals(315.0, track.getAngle(track.getLength() / 2.0), EPSILON);
    }

    /**
     * Pieces follow each other without corner, each starting where and as the one before ends.
     */
    @Test
    void testChain()
    {
        final Track track = new Track(0.0, 0.0, 0.0).line(1.0).arc(1.0, 90.0).line(1.0);
        final double length = 2.0 + Math.PI / 2.0;

        assertEquals(length, track.getLength(), EPSILON);
        assertEquals(1.0, track.getX(1.0), EPSILON);
        assertEquals(0.0, track.getY(1.0), EPSILON);
        assertEquals(0.0, track.getAngle(1.0), EPSILON);
        assertEquals(45.0, track.getAngle(1.0 + Math.PI / 4.0), EPSILON);
        assertEquals(2.0, track.getX(length), EPSILON);
        assertEquals(2.0, track.getY(length), EPSILON);
        assertEquals(90.0, track.getAngle(length), EPSILON);
    }

    /**
     * Many pieces grow the storage; the places stay where they were.
     */
    @Test
    void testGrowth()
    {
        final Track track = new Track(0.0, 0.0, 0.0);
        for (int i = 0; i < 10; i++)
        {
            track.line(1.0);
        }

        assertEquals(10.0, track.getLength());
        assertEquals(9.5, track.getX(9.5), EPSILON);
        assertEquals(0.5, track.getX(0.5), EPSILON);
        assertEquals(10.0, track.getX(10.0), EPSILON);
    }

    /**
     * The direction is a unit vector along the whole track.
     */
    @Test
    void testUnitDirection()
    {
        final Track track = new Track(0.5, -0.5, 30.0).arc(2.0, 270.0).line(1.0).arc(0.5, -200.0);
        for (int i = 0; i <= 100; i++)
        {
            final double distance = track.getLength() * i / 100.0;
            final double x = track.getDirectionX(distance);
            final double y = track.getDirectionY(distance);

            assertEquals(1.0, x * x + y * y, EPSILON);
        }
    }

    /**
     * A segment crosses a line from its up side only, starting strictly on it, within the line.
     */
    @Test
    void testCrossLine()
    {
        final Track track = new Track(0.0, 0.0, 0.0).line(4.0);

        assertEquals(1.0, track.cross(1.0, 1.0, 1.0, -1.0), EPSILON);
        assertEquals(2.0, track.cross(2.0, 1.0, 2.0, 0.0), EPSILON);
        assertEquals(1.5, track.cross(1.0, 1.0, 2.0, -1.0), EPSILON);
        assertEquals(Track.NO_CROSSING, track.cross(1.0, -1.0, 1.0, 1.0));
        assertEquals(Track.NO_CROSSING, track.cross(1.0, 0.0, 1.0, -1.0));
        assertEquals(Track.NO_CROSSING, track.cross(5.0, 1.0, 5.0, -1.0));
        assertEquals(Track.NO_CROSSING, track.cross(1.0, 1.0, 2.0, 0.5));
        assertEquals(Track.NO_CROSSING, track.cross(Double.NaN, 1.0, 1.0, -1.0));
    }

    /**
     * A segment crosses an arc turning left from inside its circle, within its sweep, and an arc turning right from
     * outside.
     */
    @Test
    void testCrossArc()
    {
        final Track loop = new Track(0.0, 0.0, 0.0).arc(1.0, 360.0);
        final Track right = new Track(0.0, 0.0, 0.0).arc(1.0, -180.0);

        assertEquals(0.0, loop.cross(0.0, 1.0, 0.0, -1.0), EPSILON);
        assertEquals(Math.PI / 2.0, loop.cross(0.5, 1.0, 10.0, 1.0), EPSILON);
        assertEquals(Math.PI, loop.cross(0.0, 1.0, 0.0, 2.0), EPSILON);
        assertEquals(Track.NO_CROSSING, loop.cross(0.0, 3.0, 0.0, 1.0));
        assertEquals(Track.NO_CROSSING, loop.cross(0.0, 1.0, 0.5, 1.0));
        assertEquals(0.0, right.cross(0.0, 1.0, 0.0, -0.5), EPSILON);
        assertEquals(Math.PI / 2.0, right.cross(2.0, -1.0, 0.5, -1.0), EPSILON);
        assertEquals(Track.NO_CROSSING, right.cross(-2.0, -1.0, -0.5, -1.0));
        assertEquals(Track.NO_CROSSING, right.cross(0.0, -1.0, 0.0, 1.0));
    }

    /**
     * The first crossing along the segment is kept when it crosses several pieces.
     */
    @Test
    void testCrossFirst()
    {
        final Track track = new Track(0.0, 0.0, 0.0).line(2.0).arc(1.0, 180.0).line(2.0);

        assertEquals(1.0, track.cross(1.0, 0.5, 1.0, -1.0), EPSILON);
        assertEquals(2.0 + Math.PI + 1.0, track.cross(1.0, 1.5, 1.0, 3.0), EPSILON);
        assertEquals(2.0 + Math.PI / 6.0, track.cross(2.5, 1.0, 2.5, -1.0), EPSILON);
    }

    /**
     * A start that is not finite is refused.
     *
     * @param x The horizontal coordinate.
     * @param y The vertical coordinate.
     * @param angle The angle.
     */
    @ParameterizedTest
    @CsvSource({"NaN, 0, 0", "Infinity, 0, 0", "0, NaN, 0", "0, -Infinity, 0", "0, 0, NaN", "0, 0, Infinity"})
    void testInvalidStart(double x, double y, double angle)
    {
        assertThrows(IllegalArgumentException.class, () -> new Track(x, y, angle));
    }

    /**
     * A line not positive and finite is refused, and the track is left unchanged.
     *
     * @param length The length.
     */
    @ParameterizedTest
    @CsvSource({"0", "-1", "NaN", "Infinity", "1.7976931348623157E308"})
    void testInvalidLine(double length)
    {
        final Track track = new Track(0.0, 0.0, 0.0).line(Double.MAX_VALUE);

        assertThrows(IllegalArgumentException.class, () -> track.line(length));
        assertEquals(Double.MAX_VALUE, track.getLength());
        assertEquals(1.0, track.getX(1.0));
    }

    /**
     * An arc without a positive finite radius or with a sweep of zero or beyond a full turn is refused, and the track
     * is left unchanged.
     *
     * @param radius The radius.
     * @param sweep The sweep.
     */
    @ParameterizedTest
    @CsvSource({"0, 90", "-1, 90", "NaN, 90", "Infinity, 90", "1, 0", "1, -0.0", "1, 360.5", "1, -361", "1, NaN",
                "1, Infinity"})
    void testInvalidArc(double radius, double sweep)
    {
        final Track track = new Track(0.0, 0.0, 0.0).line(1.0);

        assertThrows(IllegalArgumentException.class, () -> track.arc(radius, sweep));
        assertEquals(1.0, track.getLength());
        assertEquals(0.0, track.getAngle(1.0));
        assertEquals(Math.PI, track.arc(1.0, -180.0).getLength() - 1.0, EPSILON);
    }

    /**
     * The queries allocate nothing in steady state.
     */
    @Test
    void testAllocation()
    {
        final Track track = new Track(0.0, 0.0, 0.0).line(1.0).arc(1.0, 360.0).line(1.0);
        final double[] sum = new double[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            double total = 0.0;
            for (int i = 0; i < CALLS; i++)
            {
                final double distance = track.getLength() * i / CALLS;
                total += track.getX(distance) + track.getY(distance) + track.getAngle(distance);
                total += track.getDirectionX(distance) + track.getDirectionY(distance);
                total += track.cross(1.5, 1.0, 1.5, -1.0 + i / (double) CALLS);
            }
            sum[0] = total;
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(Double.isFinite(sum[0]));
    }
}
