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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests of {@link Values}: the way between two values, the step toward a target and the period, at their edges.
 */
final class ValuesTest
{
    /** Number of random values of a sweep. */
    private static final int SWEEP = 10_000;

    /**
     * Creates the test.
     */
    ValuesTest()
    {
        super();
    }

    /**
     * The way starts at the first value, ends at the second one, and goes on outside.
     *
     * @param from The value at 0.
     * @param to The value at 1.
     * @param part The part.
     * @param expected The expected value.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "2, 4, 0, 2", "2, 4, 1, 4", "2, 4, 0.5, 3", "4, 2, 0.25, 3.5", "-2, 2, 0.5, 0", "3, 3, 0.7, 3", "2, 4, 2, 6",
        "2, 4, -1, 0"
    })
    void testLerp(double from, double to, double part, double expected)
    {
        assertEquals(expected, Values.lerp(from, to, part));
    }

    /**
     * The formula is {@code from + (to - from) * part} to the bit, which is the first value at {@code 0} and may miss
     * the second one at {@code 1} by its rounding.
     */
    @Test
    void testLerpBits()
    {
        final SplittableRandom random = new SplittableRandom(1L);
        for (int i = 0; i < SWEEP; i++)
        {
            final double from = random.nextDouble() * 2.0 - 1.0;
            final double to = random.nextDouble() * 2.0 - 1.0;
            final double part = random.nextDouble();

            assertEquals(from + (to - from) * part, Values.lerp(from, to, part));
            assertEquals(from, Values.lerp(from, to, 0.0));
            assertEquals(to, Values.lerp(from, to, 1.0), Math.ulp(1.0));
        }
        assertEquals(0.0, Values.lerp(1.0e20, 1.0, 1.0));
    }

    /**
     * A value moves by the step, on both sides, and stops at its target.
     *
     * @param value The value.
     * @param target The target.
     * @param step The step.
     * @param expected The expected value.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 10, 3, 3", "10, 0, 3, 7", "-1, -5, 3, -4", "9, 10, 3, 10", "1, 0, 3, 0", "-1, 1, 2, 1", "5, 5, 3, 5",
        "0, 10, 0, 0", "10, 0, 0, 10", "0, 10, Infinity, 10"
    })
    void testApproach(double value, double target, double step, double expected)
    {
        assertEquals(expected, Values.approach(value, target, step));
    }

    /**
     * A target is reached to the bit, whatever the roundings on the way, and never passed.
     */
    @Test
    void testApproachReaches()
    {
        double value = 0.0;
        for (int i = 0; i < 11; i++)
        {
            final double next = Values.approach(value, 0.7, 0.1);
            assertTrue(next >= value && next <= 0.7);
            value = next;
        }
        assertEquals(0.7, value);
    }

    /**
     * A value comes back in the period from both sides, and a multiple of the period is {@code 0}, never negative.
     *
     * @param value The value.
     * @param period The period.
     * @param expected The expected value.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 10, 0", "3, 10, 3", "10, 10, 0", "30, 10, 0", "-10, 10, 0", "-0.0, 10, 0", "13, 10, 3", "-1, 10, 9",
        "-21, 10, 9", "2.75, 0.5, 0.25", "NaN, 10, 0", "Infinity, 10, 0", "3, 0, 0"
    })
    void testWrap(double value, double period, double expected)
    {
        assertEquals(expected, Values.wrap(value, period));
    }

    /**
     * A value so close under a multiple of the period that its rest is rounded to the period gives {@code 0}, and the
     * result is always in the period.
     */
    @Test
    void testWrapRounding()
    {
        final double tiny = -1.0e-20;
        assertEquals(10.0, tiny - 10.0 * Math.floor(tiny / 10.0));
        assertEquals(0.0, Values.wrap(tiny, 10.0));

        final SplittableRandom random = new SplittableRandom(2L);
        for (int i = 0; i < SWEEP; i++)
        {
            final double period = random.nextDouble() + 0.1;
            final double wrapped = Values.wrap((random.nextInt(200) - 100) * period, period);
            assertTrue(wrapped >= 0.0 && wrapped < period);
        }
    }
}
