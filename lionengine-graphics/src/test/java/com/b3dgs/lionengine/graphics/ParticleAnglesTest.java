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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Tests of {@link ParticleAngles}: the agreement with the {@link Math} functions, the exact quarter turns, the period
 * of a turn and no allocation (REQ-DET-003, ADR-0211).
 */
final class ParticleAnglesTest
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

    /**
     * Creates the test.
     */
    ParticleAnglesTest()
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

            assertEquals(Math.sin(radians), ParticleAngles.sin(degrees), tolerance, "sin " + degrees);
            assertEquals(Math.cos(radians), ParticleAngles.cos(degrees), tolerance, "cos " + degrees);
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
        assertEquals(sin, ParticleAngles.sin(degrees), EPSILON);
        assertEquals(cos, ParticleAngles.cos(degrees), EPSILON);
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
        assertEquals(ParticleAngles.sin(degrees), ParticleAngles.sin(degrees + TURN), PERIOD);
        assertEquals(ParticleAngles.cos(degrees), ParticleAngles.cos(degrees + TURN), PERIOD);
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
        assertThrows(IllegalArgumentException.class, () -> ParticleAngles.sin(degrees));
        assertThrows(IllegalArgumentException.class, () -> ParticleAngles.cos(degrees));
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
        assertTrue(Math.abs(ParticleAngles.sin(degrees)) <= 1.0);
        assertTrue(Math.abs(ParticleAngles.cos(degrees)) <= 1.0);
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
                total += ParticleAngles.sin(degrees) + ParticleAngles.cos(degrees);
            }
            sum[0] = total;
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
