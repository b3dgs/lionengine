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
package com.b3dgs.lionengine.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link ZoomCurve}: each curve at known fractions, its ends, its monotony and its refused fractions
 * (REQ-CAM-002, ADR-0034, ADR-0093).
 */
final class ZoomCurveTest
{
    /** Samples of the monotony check. */
    private static final int SAMPLES = 1000;

    /**
     * Creates the test.
     */
    ZoomCurveTest()
    {
        super();
    }

    /**
     * Each curve at the fractions 0, 0.25, 0.5, 0.75 and 1 of the duration: {@code t}, {@code t * t * (3 - 2 * t)},
     * {@code t * t} and {@code t * (2 - t)}, exactly.
     *
     * @param curve The curve.
     * @param quarter The value at 0.25.
     * @param half The value at 0.5.
     * @param threeQuarters The value at 0.75.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "LINEAR, 0.25, 0.5, 0.75", "SMOOTHSTEP, 0.15625, 0.5, 0.84375", "EASE_IN, 0.0625, 0.25, 0.5625",
        "EASE_OUT, 0.4375, 0.75, 0.9375"
    })
    void testKnownFractions(ZoomCurve curve, double quarter, double half, double threeQuarters)
    {
        assertEquals(0.0, curve.apply(0.0));
        assertEquals(quarter, curve.apply(0.25));
        assertEquals(half, curve.apply(0.5));
        assertEquals(threeQuarters, curve.apply(0.75));
        assertEquals(1.0, curve.apply(1.0));
    }

    /**
     * Each curve never decreases and stays in [0, 1].
     *
     * @param curve The curve.
     */
    @ParameterizedTest
    @EnumSource(ZoomCurve.class)
    void testMonotonyAndRange(ZoomCurve curve)
    {
        double last = 0.0;
        for (int i = 0; i <= SAMPLES; i++)
        {
            final double value = curve.apply(i / (double) SAMPLES);

            assertTrue(value >= last && value <= 1.0, () -> curve + " at " + value);

            last = value;
        }
    }

    /**
     * A fraction outside [0, 1] is refused.
     *
     * @param t The fraction.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -0.1, 1.1, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY
    })
    void testRefusedFraction(double t)
    {
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> ZoomCurve.SMOOTHSTEP.apply(t));

        assertEquals("Curve fraction outside [0, 1]: " + t, error.getMessage());
    }

    /**
     * The default curve of the camera is {@link ZoomCurve#SMOOTHSTEP} (ADR-0029, ADR-0034).
     */
    @Test
    void testDefault()
    {
        assertEquals(ZoomCurve.SMOOTHSTEP, Camera.DEFAULT_ZOOM_CURVE);
        assertEquals(4, ZoomCurve.values().length);
    }
}
