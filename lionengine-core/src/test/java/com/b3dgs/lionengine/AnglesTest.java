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
package com.b3dgs.lionengine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link Angles}: the agreement with the {@link Math} functions and the bits of {@link StrictMath}, the exact
 * quarter turns, the period of a turn, the reduction to one turn and no allocation (REQ-DET-003, ADR-0292, ADR-0461,
 * ADR-0488).
 */
final class AnglesTest
{
    /** Tolerance against {@link Math}. */
    private static final double EPSILON = 1.0e-15;
    /** Tolerance against {@link Math} past a turn, where the radians of {@link Math#toRadians(double)} are rounded. */
    private static final double FAR_EPSILON = 1.0e-14;
    /** Tolerance of the period. */
    private static final double PERIOD = 1.0e-12;
    /** Degrees of a turn. */
    private static final double TURN = 360.0;
    /** Number of calls of the allocation test. */
    private static final int CALLS = 1000;
    /** Number of angles of the sweep of the bits. */
    private static final int SWEEP = 200_000;

    /**
     * Creates the test.
     */
    AnglesTest()
    {
        super();
    }

    /**
     * The sine and the cosine agree with {@link Math} over many angles.
     */
    @Test
    void testAgreeWithMath()
    {
        for (double degrees = -1000.0; degrees <= 1000.0; degrees += 0.37)
        {
            final double radians = Math.toRadians(degrees);
            final double tolerance = Math.abs(degrees) <= TURN ? EPSILON : FAR_EPSILON;

            assertEquals(Math.sin(radians), Angles.sin(degrees), tolerance, "sin " + degrees);
            assertEquals(Math.cos(radians), Angles.cos(degrees), tolerance, "cos " + degrees);
        }
    }

    /**
     * The quarter turns give exact values.
     *
     * @param degrees The angle.
     * @param sin The expected sine.
     * @param cos The expected cosine.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0, 1", "90, 1, 0", "180, 0, -1", "270, -1, 0", "-90, -1, 0"
    })
    void testExact(double degrees, double sin, double cos)
    {
        assertEquals(sin, Angles.sin(degrees), EPSILON);
        assertEquals(cos, Angles.cos(degrees), EPSILON);
    }

    /**
     * An angle and the angle plus a turn give the same result.
     *
     * @param degrees The angle.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-725.5", "-90", "0", "13.7", "45", "89.99", "200", "359.9"
    })
    void testPeriod(double degrees)
    {
        assertEquals(Angles.sin(degrees), Angles.sin(degrees + TURN), PERIOD);
        assertEquals(Angles.cos(degrees), Angles.cos(degrees + TURN), PERIOD);
    }

    /**
     * An angle that is infinite or not a number is refused (ADR-0292).
     *
     * @param degrees The angle.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testNotFinite(double degrees)
    {
        assertThrows(IllegalArgumentException.class, () -> Angles.sin(degrees));
        assertThrows(IllegalArgumentException.class, () -> Angles.cos(degrees));
        assertThrows(IllegalArgumentException.class, () -> Angles.normalize(degrees));
    }

    /**
     * The largest finite angles give a sine and a cosine in [-1, 1], as any other angle.
     *
     * @param degrees The angle.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.MAX_VALUE, -Double.MAX_VALUE, 1.0e300, -1.0e300, Double.MIN_VALUE, -Double.MIN_VALUE, 360.0, -1.0e-20
    })
    void testExtremes(double degrees)
    {
        assertTrue(Math.abs(Angles.sin(degrees)) <= 1.0);
        assertTrue(Math.abs(Angles.cos(degrees)) <= 1.0);
    }

    /**
     * Computing sines and cosines allocates nothing in steady state.
     */
    @Test
    void testNoAllocation()
    {
        final double[] sum = new double[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            double total = 0.0;
            for (int i = 0; i < CALLS; i++)
            {
                final double degrees = i * 0.72;
                total += Angles.sin(degrees) + Angles.cos(degrees);
            }
            sum[0] = total;
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Within an eighth of a turn the bits are those of {@link StrictMath}.
     */
    @Test
    void testBits()
    {
        for (double degrees = 0.0; degrees <= 45.0; degrees += 0.01)
        {
            final double radians = degrees * (Math.PI / 180.0);

            assertEquals(StrictMath.sin(radians), Angles.sin(degrees), "sin " + degrees);
            assertEquals(StrictMath.cos(radians), Angles.cos(degrees), "cos " + degrees);
        }
        assertEquals(StrictMath.cos(Math.PI / 4.0), Angles.cos(45.0));
    }

    /**
     * Over the whole turn and past it, the sine, the cosine and the angle in one turn have the bits that the full
     * reduction gives: the angles already in one turn, which skip it, change no result (ADR-0488).
     */
    @Test
    void testBitsOfTurn()
    {
        final SplittableRandom random = new SplittableRandom(1L);
        for (int i = 0; i < SWEEP; i++)
        {
            assertBits(i % 2 == 0 ? i % 1441 * 0.5 - TURN : random.nextDouble(-2.0 * TURN, 2.0 * TURN));
        }
    }

    /**
     * The bits are those of the full reduction at the ends of the angles that skip it, on both sides of each eighth of
     * a turn, and for the zeros, the smallest and the largest angles (ADR-0488).
     */
    @Test
    void testBitsOfEdges()
    {
        for (int eighth = -16; eighth <= 16; eighth++)
        {
            final double degrees = eighth * 45.0;

            assertBits(Math.nextDown(degrees));
            assertBits(degrees);
            assertBits(Math.nextUp(degrees));
        }
        final double[] magnitudes =
        {
            0.0, Double.MIN_VALUE, Double.MIN_NORMAL, 1.0e-20, 1.0e-6, 1.0e6, 1.0e15, 1.0e300, Double.MAX_VALUE
        };
        for (final double degrees : magnitudes)
        {
            assertBits(degrees);
            assertBits(-degrees);
        }
    }

    /**
     * An angle that is not finite takes the full reduction, which makes it not a number, and is refused as before.
     *
     * @param degrees The angle.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testRefusalOfNotFinite(double degrees)
    {
        final String expected = assertThrows(IllegalArgumentException.class,
                                             () -> EighthTurn.sin(Double.NaN)).getMessage();

        assertEquals(expected,
                     assertThrows(IllegalArgumentException.class, () -> Angles.sin(degrees)).getMessage());
        assertEquals(expected,
                     assertThrows(IllegalArgumentException.class, () -> Angles.cos(degrees)).getMessage());
    }

    /**
     * An angle is brought to one turn, its end excluded, exactly when it has the bits for it.
     *
     * @param degrees The angle.
     * @param expected The angle in one turn.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0", "-0.0, 0", "359.5, 359.5", "360, 0", "-360, 0", "725.5, 5.5", "-90, 270", "-725.5, 354.5", "-1e-20, 0"
    })
    void testNormalize(double degrees, double expected)
    {
        assertEquals(expected, Angles.normalize(degrees));
    }

    /**
     * Nothing is allocated either once the process computed the sine of a large angle (ADR-0292).
     */
    @Test
    void testNoAllocationAfterLargeAngles()
    {
        final double large = LargeAngles.compute();
        final double[] sum = new double[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            double total = 0.0;
            for (int i = 0; i < CALLS; i++)
            {
                final double degrees = i * 7.2 - 3600.0;
                total += Angles.sin(degrees) + Angles.cos(degrees) + Angles.normalize(degrees);
            }
            sum[0] = total;
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
        assertTrue(Double.isFinite(large + sum[0]));
    }

    /**
     * Checks the bits of an angle against the full reduction, computed here without the shortcut of {@link Angles}, and
     * {@link StrictMath} for the angle within an eighth of a turn that the symmetries of the circle give, counted from
     * its nearest quarter turn. The comparison is the one of {@link Double#equals(Object)}: a zero has its sign.
     *
     * @param degrees The angle, in degrees, finite.
     */
    private static void assertBits(double degrees)
    {
        final double remainder = degrees % TURN;
        final double angle = remainder < 0.0 ? remainder + TURN : remainder;
        final int quarter = (int) Math.min(3.0, Math.floor(angle / 90.0));
        final double rest = angle - quarter * 90.0;
        final double other = (90.0 - rest) * (Math.PI / 180.0);
        final double radians = rest * (Math.PI / 180.0);
        final double sin = rest <= 45.0 ? StrictMath.sin(radians) : StrictMath.cos(other);
        final double cos = rest <= 45.0 ? StrictMath.cos(radians) : StrictMath.sin(other);
        final double[] sines =
        {
            sin, cos, -sin, -cos
        };

        assertEquals(sines[quarter], Angles.sin(degrees), () -> "sin " + degrees);
        assertEquals(sines[(quarter + 1) % 4], Angles.cos(degrees), () -> "cos " + degrees);
        assertEquals(angle > 0.0 && angle < TURN ? angle : 0.0,
                     Angles.normalize(degrees),
                     () -> "normalize " + degrees);
    }
}
