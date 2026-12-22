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
package com.b3dgs.lionengine.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Test {@link PresentationGeometry}: the conversions, and the scaling function for each policy, the {@code INTEGER}
 * fallback and an empty surface included (ADR-0046, ADR-0459, REQ-IN-004, REQ-DISPLAY-004, REQ-DISPLAY-007).
 */
final class PresentationGeometryTest
{
    /** Tolerance of floating point comparisons. */
    private static final double EPSILON = 1.0E-9;
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Scale of the tests. */
    private static final double THREE = 3.0;

    /**
     * A 320 x 180 frame presented with {@code FIT} at scale 4 in a 1400 x 720 surface: centered horizontally.
     */
    @Test
    void testFitConversion()
    {
        final PresentationGeometry geometry = new PresentationGeometry(60, 0, 1280, 720, 4.0, 4.0);

        assertEquals(0.0, geometry.toLogicalX(60.0), EPSILON);
        assertEquals(319.75, geometry.toLogicalX(1339.0), EPSILON);
        assertEquals(45.0, geometry.toLogicalY(180.0), EPSILON);
        assertTrue(geometry.contains(60.0, 0.0));
        assertTrue(geometry.contains(1339.9, 719.9));
        assertFalse(geometry.contains(59.9, 10.0));
        assertFalse(geometry.contains(1340.0, 10.0));
        assertFalse(geometry.contains(100.0, 720.0));
        assertEquals(-15.0, geometry.toLogicalX(0.0), EPSILON);
    }

    /**
     * {@code STRETCH} uses different scales per axis.
     */
    @Test
    void testStretchConversion()
    {
        final PresentationGeometry geometry = new PresentationGeometry(0, 0, 800, 600, 2.5, 10.0 / 3.0);

        assertEquals(160.0, geometry.toLogicalX(400.0), EPSILON);
        assertEquals(90.0, geometry.toLogicalY(300.0), EPSILON);
    }

    /**
     * Scales that are not positive and finite are rejected.
     *
     * @param scale The scale.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY
    })
    void testInvalidScale(double scale)
    {
        assertThrows(IllegalArgumentException.class, () -> new PresentationGeometry(0, 0, 10, 10, scale, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new PresentationGeometry(0, 0, 10, 10, 1.0, scale));
    }

    /**
     * Negative sizes are rejected; an empty geometry (minimized surface) is allowed.
     */
    @Test
    void testSizes()
    {
        assertEquals(0, new PresentationGeometry(0, 0, 0, 0, 1.0, 1.0).width());
        assertThrows(IllegalArgumentException.class, () -> new PresentationGeometry(0, 0, -1, 10, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new PresentationGeometry(0, 0, 10, -1, 1.0, 1.0));
    }

    /**
     * {@code FIT} keeps the aspect ratio, uses the smaller axis ratio and centers the frame.
     */
    @Test
    void testFit()
    {
        assertEquals(new PresentationGeometry(160, 0, 960, 720, THREE, THREE),
                     PresentationGeometry.of(ScalingPolicy.FIT, WIDTH, HEIGHT, 1280, 720));
        assertEquals(new PresentationGeometry(0, 60, 640, 480, 2.0, 2.0),
                     PresentationGeometry.of(ScalingPolicy.FIT, WIDTH, HEIGHT, 640, 600));
        assertEquals(new PresentationGeometry(0, 0, WIDTH, HEIGHT, 1.0, 1.0),
                     PresentationGeometry.of(ScalingPolicy.FIT, WIDTH, HEIGHT, WIDTH, HEIGHT));
    }

    /**
     * {@code FIT} with a non-integer scale rounds the presented size to the nearest pixel, never beyond the surface,
     * and puts the extra pixel of an odd margin on the right or bottom.
     */
    @Test
    void testFitRounding()
    {
        final double scale = 1001.0 / WIDTH;
        final PresentationGeometry scaling = PresentationGeometry.of(ScalingPolicy.FIT, WIDTH, HEIGHT, 1001, 800);

        assertEquals(new PresentationGeometry(0, 24, 1001, 751, scale, scale), scaling);

        final PresentationGeometry small = PresentationGeometry.of(ScalingPolicy.FIT, WIDTH, HEIGHT, 161, 120);
        assertEquals(0, small.x());
        assertEquals(160, small.width());
        assertEquals(120, small.height());
    }

    /**
     * {@code INTEGER} uses the largest integer scale that fits, centered.
     */
    @Test
    void testInteger()
    {
        assertEquals(ScalingPolicy.INTEGER, PresentationGeometry.getApplied(ScalingPolicy.INTEGER, WIDTH, HEIGHT, 320, 240));
        assertEquals(new PresentationGeometry(160, 0, 960, 720, THREE, THREE),
                     PresentationGeometry.of(ScalingPolicy.INTEGER, WIDTH, HEIGHT, 1280, 720));
        assertEquals(new PresentationGeometry(81, 3, 640, 480, 2.0, 2.0),
                     PresentationGeometry.of(ScalingPolicy.INTEGER, WIDTH, HEIGHT, 803, 487));
    }

    /**
     * {@code INTEGER} falls back to {@code FIT} when the surface is smaller than the logical frame, and is the policy applied.
     */
    @Test
    void testIntegerFallback()
    {
        assertEquals(new PresentationGeometry(0, 87, 300, 225, 300.0 / WIDTH, 300.0 / WIDTH),
                     PresentationGeometry.of(ScalingPolicy.INTEGER, WIDTH, HEIGHT, 300, 400));
        assertEquals(ScalingPolicy.FIT, PresentationGeometry.getApplied(ScalingPolicy.INTEGER, WIDTH, HEIGHT, 1000, 200));
    }

    /**
     * {@code STRETCH} fills the surface with a scale per axis.
     */
    @Test
    void testStretch()
    {
        assertEquals(new PresentationGeometry(0, 0, 1280, 720, 4.0, THREE),
                     PresentationGeometry.of(ScalingPolicy.STRETCH, WIDTH, HEIGHT, 1280, 720));
    }

    /**
     * An empty surface gives an empty rectangle and scales of {@code 1}; {@code INTEGER} still falls back.
     */
    @Test
    void testEmptySurface()
    {
        assertEquals(new PresentationGeometry(0, 0, 0, 0, 1.0, 1.0),
                     PresentationGeometry.of(ScalingPolicy.FIT, WIDTH, HEIGHT, 0, 720));
        assertEquals(new PresentationGeometry(0, 0, 0, 0, 1.0, 1.0),
                     PresentationGeometry.of(ScalingPolicy.STRETCH, WIDTH, HEIGHT, 1280, 0));
        assertEquals(ScalingPolicy.FIT, PresentationGeometry.getApplied(ScalingPolicy.INTEGER, WIDTH, HEIGHT, 0, 0));
    }

    /**
     * Invalid arguments of the scaling function are rejected.
     */
    @Test
    void testScalingInvalid()
    {
        assertThrows(IllegalArgumentException.class, () -> PresentationGeometry.of(null, WIDTH, HEIGHT, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> PresentationGeometry.of(ScalingPolicy.FIT, 0, HEIGHT, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> PresentationGeometry.of(ScalingPolicy.FIT, WIDTH, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> PresentationGeometry.of(ScalingPolicy.FIT, WIDTH, HEIGHT, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> PresentationGeometry.of(ScalingPolicy.FIT, WIDTH, HEIGHT, 1, -1));
    }
}
