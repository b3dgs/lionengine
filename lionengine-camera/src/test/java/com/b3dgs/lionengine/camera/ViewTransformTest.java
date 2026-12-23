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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link ViewTransform}: the conversions both ways, the Y flip, their round trip and the refused values
 * (REQ-CAM-007, REQ-CAM-009, ADR-0014, ADR-0034, ADR-0091).
 */
final class ViewTransformTest
{
    /** Tolerance of a round trip through non-dyadic values, in meters. */
    private static final double ROUND_TRIP = 1.0E-9;

    /**
     * Creates the test.
     */
    ViewTransformTest()
    {
        super();
    }

    /**
     * World to screen follows {@code screenX = x * scale + offsetX} and {@code screenY = offsetY - y * scale}: the
     * world origin is at the offset and Y grows down on the screen.
     */
    @Test
    void testToScreen()
    {
        final ViewTransform transform = new ViewTransform(16.0, 8.0, 200.0);

        assertEquals(16.0, transform.scale());
        assertEquals(8.0, transform.offsetX());
        assertEquals(200.0, transform.offsetY());
        assertEquals(8.0, transform.toScreenX(0.0));
        assertEquals(200.0, transform.toScreenY(0.0));
        assertEquals(8.0 + 2.5 * 16.0, transform.toScreenX(2.5));
        assertEquals(200.0 - 2.5 * 16.0, transform.toScreenY(2.5));
        assertEquals(8.0 - 16.0, transform.toScreenX(-1.0));
        assertEquals(200.0 + 16.0, transform.toScreenY(-1.0));
    }

    /**
     * Screen to world is the inverse: the top-left of the frame is above the world origin when the offset is positive.
     */
    @Test
    void testToWorld()
    {
        final ViewTransform transform = new ViewTransform(16.0, 8.0, 200.0);

        assertEquals(-0.5, transform.toWorldX(0.0));
        assertEquals(12.5, transform.toWorldY(0.0));
        assertEquals(0.0, transform.toWorldX(8.0));
        assertEquals(0.0, transform.toWorldY(200.0));
        assertEquals(2.5, transform.toWorldX(48.0));
        assertEquals(2.5, transform.toWorldY(160.0));
    }

    /**
     * World to screen then screen to world gives the point back, and the other way too, exactly for dyadic values and
     * within the rounding of {@code double} for the others.
     *
     * @param scale The scale.
     * @param offsetX The horizontal offset.
     * @param offsetY The vertical offset.
     * @param x The world point horizontal coordinate.
     * @param y The world point vertical coordinate.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "16, 0, 0, 3.25, -7.5", "32, -160, 280, 10, 5", "4, 80, 160, -1000.125, 2048", "0.3, 13.7, -42.1, 0.1, -0.7",
        "64.5, -1234.567, 89.01, 1.0E6, -1.0E6", "1.0E-3, 1.0E3, -1.0E3, 33.3, 66.6"
    })
    void testRoundTrip(double scale, double offsetX, double offsetY, double x, double y)
    {
        final ViewTransform transform = new ViewTransform(scale, offsetX, offsetY);
        final double tolerance = ROUND_TRIP * Math.max(1.0, Math.max(Math.abs(x), Math.abs(y)));

        assertEquals(x, transform.toWorldX(transform.toScreenX(x)), tolerance);
        assertEquals(y, transform.toWorldY(transform.toScreenY(y)), tolerance);
        final double screenX = transform.toScreenX(x);
        final double screenY = transform.toScreenY(y);
        assertEquals(screenX, transform.toScreenX(transform.toWorldX(screenX)), tolerance * scale);
        assertEquals(screenY, transform.toScreenY(transform.toWorldY(screenY)), tolerance * scale);
    }

    /**
     * Dyadic values give an exact round trip.
     */
    @Test
    void testRoundTripExact()
    {
        final ViewTransform transform = new ViewTransform(32.0, -160.0, 280.0);

        assertEquals(10.75, transform.toWorldX(transform.toScreenX(10.75)));
        assertEquals(-3.125, transform.toWorldY(transform.toScreenY(-3.125)));
    }

    /**
     * A scale that is not positive and finite is refused.
     *
     * @param scale The scale.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, -0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testRefusedScale(double scale)
    {
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> new ViewTransform(scale, 0.0, 0.0));

        assertEquals("View scale must be finite and positive: " + scale, error.getMessage());
    }

    /**
     * An offset that is not finite is refused.
     *
     * @param offset The offset.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testRefusedOffset(double offset)
    {
        final IllegalArgumentException horizontal = assertThrows(IllegalArgumentException.class,
                                                                 () -> new ViewTransform(1.0, offset, 0.0));
        final IllegalArgumentException vertical = assertThrows(IllegalArgumentException.class,
                                                               () -> new ViewTransform(1.0, 0.0, offset));

        assertEquals("View offset must be finite: " + offset + ", 0.0", horizontal.getMessage());
        assertEquals("View offset must be finite: 0.0, " + offset, vertical.getMessage());
    }
}
