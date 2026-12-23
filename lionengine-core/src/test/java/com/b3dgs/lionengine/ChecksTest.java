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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link Checks}: the limits of each check, the value returned, the one form of message and no allocation
 * while a check passes (REQ-PERF-001, ADR-0482).
 */
final class ChecksTest
{
    /** Name of the argument. */
    private static final String NAME = "Frame size";
    /** Rounds of the allocation test. */
    private static final int ROUNDS = 1000;

    /**
     * Creates the test.
     */
    ChecksTest()
    {
        super();
    }

    /**
     * Returns the message of a refused value.
     *
     * @param check The check, that throws.
     * @return The message.
     */
    private static String refusal(Runnable check)
    {
        return assertThrows(IllegalArgumentException.class, check::run).getMessage();
    }

    /**
     * A value is returned as it is, a {@code null} one refused.
     */
    @Test
    void testNotNull()
    {
        final Object value = new Object();

        assertSame(value, Checks.notNull(value, NAME));
        assertEquals("Frame size must not be null", refusal(() -> Checks.notNull(null, NAME)));
    }

    /**
     * Every finite value is accepted by the finite check.
     *
     * @param value The value.
     */
    @ParameterizedTest
    @ValueSource(doubles = { -Double.MAX_VALUE, -1.0, -0.0, 0.0, Double.MIN_VALUE, Double.MAX_VALUE })
    void testFinite(double value)
    {
        assertEquals(value, Checks.finite(value, NAME));
        assertDoesNotThrow(() -> Checks.finite(value, 0.0, NAME));
        assertDoesNotThrow(() -> Checks.finite(0.0, value, NAME));
    }

    /**
     * NaN and the infinities are refused by every check of a {@code double}, on each side of a pair.
     *
     * @param value The value.
     */
    @ParameterizedTest
    @ValueSource(doubles = { Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY })
    void testNotFinite(double value)
    {
        assertEquals("Frame size must be finite: " + value, refusal(() -> Checks.finite(value, NAME)));
        assertEquals("Frame size must be finite: " + value + ", 2.0", refusal(() -> Checks.finite(value, 2.0, NAME)));
        assertEquals("Frame size must be finite: 2.0, " + value, refusal(() -> Checks.finite(2.0, value, NAME)));
        assertEquals("Frame size must be finite and positive: " + value, refusal(() -> Checks.positive(value, NAME)));
        assertEquals("Frame size must be finite and not negative: " + value,
                     refusal(() -> Checks.notNegative(value, NAME)));
        assertEquals("Frame size must be in [0, 1]: " + value, refusal(() -> Checks.unit(value, NAME)));
    }

    /**
     * A positive integer is at least {@code 1}.
     */
    @Test
    void testPositiveInteger()
    {
        assertEquals(1, Checks.positive(1, NAME));
        assertEquals(Integer.MAX_VALUE, Checks.positive(Integer.MAX_VALUE, NAME));
        assertEquals("Frame size must be positive: 0", refusal(() -> Checks.positive(0, NAME)));
        assertEquals("Frame size must be positive: -2147483648",
                     refusal(() -> Checks.positive(Integer.MIN_VALUE, NAME)));
    }

    /**
     * Both sides of a size are at least {@code 1}, and its message holds both.
     */
    @Test
    void testPositiveSize()
    {
        assertDoesNotThrow(() -> Checks.positive(1, 1, NAME));
        assertEquals("Frame size must be positive: 0 x 200", refusal(() -> Checks.positive(0, 200, NAME)));
        assertEquals("Frame size must be positive: 320 x -1", refusal(() -> Checks.positive(320, -1, NAME)));
    }

    /**
     * A positive value is above {@code 0}, the smallest one included.
     */
    @Test
    void testPositiveValue()
    {
        assertEquals(Double.MIN_VALUE, Checks.positive(Double.MIN_VALUE, NAME));
        assertEquals(Double.MAX_VALUE, Checks.positive(Double.MAX_VALUE, NAME));
        assertEquals("Frame size must be finite and positive: 0.0", refusal(() -> Checks.positive(0.0, NAME)));
        assertEquals("Frame size must be finite and positive: -0.0", refusal(() -> Checks.positive(-0.0, NAME)));
        assertEquals("Frame size must be finite and positive: -1.0", refusal(() -> Checks.positive(-1.0, NAME)));
    }

    /**
     * A value that is not negative is at least {@code 0}, the negative zero included and kept.
     */
    @Test
    void testNotNegative()
    {
        assertEquals(0, Checks.notNegative(0, NAME));
        assertEquals(Integer.MAX_VALUE, Checks.notNegative(Integer.MAX_VALUE, NAME));
        assertEquals("Frame size must not be negative: -1", refusal(() -> Checks.notNegative(-1, NAME)));

        assertEquals(0.0, Checks.notNegative(0.0, NAME));
        assertEquals(-0.0, Checks.notNegative(-0.0, NAME));
        assertEquals(Double.MAX_VALUE, Checks.notNegative(Double.MAX_VALUE, NAME));
        assertEquals("Frame size must be finite and not negative: -4.9E-324",
                     refusal(() -> Checks.notNegative(-Double.MIN_VALUE, NAME)));
    }

    /**
     * A share is in {@code [0, 1]}, both ends included.
     */
    @Test
    void testUnit()
    {
        assertEquals(0.0, Checks.unit(0.0, NAME));
        assertEquals(-0.0, Checks.unit(-0.0, NAME));
        assertEquals(1.0, Checks.unit(1.0, NAME));
        assertEquals("Frame size must be in [0, 1]: -0.5", refusal(() -> Checks.unit(-0.5, NAME)));
        assertEquals("Frame size must be in [0, 1]: 1.0000000000000002",
                     refusal(() -> Checks.unit(1.0000000000000002, NAME)));
    }

    /**
     * Checks that pass allocate nothing: they run at each step and each frame.
     */
    @Test
    void testAllocation()
    {
        final double[] sum = new double[1];
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 1; i <= ROUNDS; i++)
            {
                final double value = 1.0 / i;
                Checks.finite(value, value, NAME);
                Checks.positive(i, i, NAME);
                sum[0] += Checks.notNull(sum, NAME).length;
                sum[0] += Checks.finite(value, NAME) + Checks.positive(value, NAME) + Checks.notNegative(value, NAME);
                sum[0] += Checks.positive(i, NAME) + Checks.notNegative(i, NAME) + Checks.unit(value, NAME);
            }
        }, ROUNDS);

        assertTrue(allocated < ROUNDS, () -> "Allocated bytes: " + allocated);
        assertTrue(sum[0] > 0.0);
    }
}
