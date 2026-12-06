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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link Easing}: each curve at its ends and at known fractions, its monotony and range, and its refused
 * fractions (REQ-TWEEN-001, ADR-0194).
 */
final class EasingTest
{
    /** Samples of the monotony check. */
    private static final int SAMPLES = 1000;
    /** Tolerance of the reference values. */
    private static final double TOLERANCE = 1.0E-12;

    /**
     * Creates the test.
     */
    EasingTest()
    {
        super();
    }

    /**
     * Each curve gives exactly {@code 0} at {@code 0} and exactly {@code 1} at {@code 1}.
     *
     * @param easing The curve.
     */
    @ParameterizedTest
    @EnumSource(Easing.class)
    void testEnds(Easing easing)
    {
        assertEquals(0.0, easing.apply(0.0));
        assertEquals(1.0, easing.apply(1.0));
    }

    /**
     * Each curve at the fractions 0.25, 0.5 and 0.75, against the formulas of its Javadoc computed apart.
     *
     * @param easing The curve.
     * @param quarter The value at 0.25.
     * @param half The value at 0.5.
     * @param threeQuarters The value at 0.75.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "LINEAR, 0.25, 0.5, 0.75", "SMOOTHSTEP, 0.15625, 0.5, 0.84375", "QUAD_IN, 0.0625, 0.25, 0.5625",
        "QUAD_OUT, 0.4375, 0.75, 0.9375", "QUAD_IN_OUT, 0.125, 0.5, 0.875", "CUBIC_IN, 0.015625, 0.125, 0.421875",
        "CUBIC_OUT, 0.578125, 0.875, 0.984375", "CUBIC_IN_OUT, 0.0625, 0.5, 0.9375",
        "SINE_IN_OUT, 0.1464466094067262, 0.5, 0.8535533905932737",
        "BACK_OUT, 0.8174096875, 1.0876975, 1.0641365625", "BOUNCE_OUT, 0.47265625, 0.765625, 0.97265625"
    })
    void testKnownFractions(Easing easing, double quarter, double half, double threeQuarters)
    {
        assertEquals(quarter, easing.apply(0.25), TOLERANCE);
        assertEquals(half, easing.apply(0.5), TOLERANCE);
        assertEquals(threeQuarters, easing.apply(0.75), TOLERANCE);
    }

    /**
     * The monotone curves never decrease and stay in [0, 1].
     *
     * @param easing The curve.
     */
    @ParameterizedTest
    @EnumSource(value = Easing.class, mode = EnumSource.Mode.EXCLUDE, names =
    {
        "BACK_OUT", "BOUNCE_OUT"
    })
    void testMonotonyAndRange(Easing easing)
    {
        double last = 0.0;
        for (int i = 0; i <= SAMPLES; i++)
        {
            final double value = easing.apply((double) i / SAMPLES);
            assertTrue(value >= last, () -> easing + " decreases at " + value);
            assertTrue(value >= 0.0 && value <= 1.0, () -> easing + " leaves [0, 1]: " + value);
            last = value;
        }
    }

    /**
     * {@link Easing#BACK_OUT} goes above {@code 1}, {@link Easing#BOUNCE_OUT} decreases but stays in [0, 1].
     */
    @Test
    void testOvershootingCurves()
    {
        double peak = 0.0;
        double bounceLast = 0.0;
        boolean decreases = false;
        for (int i = 0; i <= SAMPLES; i++)
        {
            final double t = (double) i / SAMPLES;
            peak = Math.max(peak, Easing.BACK_OUT.apply(t));
            final double bounce = Easing.BOUNCE_OUT.apply(t);
            assertTrue(bounce >= 0.0 && bounce <= 1.0, () -> "Bounce: " + bounce);
            decreases |= bounce < bounceLast;
            bounceLast = bounce;
        }
        final double max = peak;
        assertTrue(max > 1.09 && max < 1.11, () -> "Back peak: " + max);
        assertTrue(decreases);
    }

    /**
     * Only {@link Easing#BACK_OUT} and {@link Easing#BOUNCE_OUT} are not monotone.
     *
     * @param easing The curve.
     */
    @ParameterizedTest
    @EnumSource(Easing.class)
    void testIsMonotone(Easing easing)
    {
        assertEquals(easing != Easing.BACK_OUT && easing != Easing.BOUNCE_OUT, easing.isMonotone());
    }

    /**
     * A fraction outside [0, 1], infinite or {@code NaN} is refused by every curve.
     *
     * @param easing The curve.
     */
    @ParameterizedTest
    @EnumSource(Easing.class)
    void testRefusedFractions(Easing easing)
    {
        assertThrows(IllegalArgumentException.class, () -> easing.apply(-0.001));
        assertThrows(IllegalArgumentException.class, () -> easing.apply(1.001));
        assertThrows(IllegalArgumentException.class, () -> easing.apply(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> easing.apply(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> easing.apply(Double.NEGATIVE_INFINITY));
    }

    /**
     * The catalogue has the 11 curves of ADR-0194, and {@link ValueSource} names stay stable.
     *
     * @param name The curve name.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "LINEAR", "SMOOTHSTEP", "QUAD_IN", "QUAD_OUT", "QUAD_IN_OUT", "CUBIC_IN", "CUBIC_OUT", "CUBIC_IN_OUT",
        "SINE_IN_OUT", "BACK_OUT", "BOUNCE_OUT"
    })
    void testCatalogue(String name)
    {
        assertEquals(name, Easing.valueOf(name).name());
        assertEquals(11, Easing.values().length);
    }
}
