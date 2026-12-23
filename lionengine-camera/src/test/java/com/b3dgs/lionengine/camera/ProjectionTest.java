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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link Projection}: the law against values computed by hand, its consequences (convergence to the vanishing
 * point, the scale doubled at half the distance, a constant ratio for the objects of a row), the limits, the defaults,
 * the inverse, the settings and their refusals, the camera taken from a {@link Camera} and determinism (REQ-DEPTH-001,
 * ADR-0250, ADR-0251).
 */
final class ProjectionTest
{
    /** Width of the frame, in pixels. */
    private static final int WIDTH = 320;
    /** Height of the frame, in pixels. */
    private static final int HEIGHT = 180;
    /** Width of the view, in meters: 16 pixels per meter. */
    private static final double VIEW = 20.0;
    /** Tolerance of a value computed through non-dyadic numbers, in pixels or meters. */
    private static final double TOLERANCE = 1.0E-9;

    /**
     * Creates the test.
     */
    ProjectionTest()
    {
        super();
    }

    /**
     * Creates the projection of the tests.
     *
     * @return The projection: 320 by 180 pixels, 20 meters wide.
     */
    private static Projection create()
    {
        return new Projection(WIDTH, HEIGHT, VIEW);
    }

    /**
     * Asserts that every setting of a projection has its default.
     *
     * @param projection The projection.
     */
    private static void assertDefaults(Projection projection)
    {
        assertEquals(WIDTH, projection.getFrameWidth());
        assertEquals(HEIGHT, projection.getFrameHeight());
        assertEquals(VIEW, projection.getViewWidth());
        assertEquals(16.0, projection.getPixelsPerUnit());
        assertEquals(20.0, projection.getReferenceDepth());
        assertEquals(1.25, projection.getNear());
        assertEquals(1280.0, projection.getFar());
        assertEquals(160.0, projection.getVanishingX());
        assertEquals(90.0, projection.getVanishingY());
        assertEquals(1.0, projection.getZoom());
        assertEquals(0.0, projection.getCameraX());
        assertEquals(0.0, projection.getCameraY());
        assertEquals(0.0, projection.getCameraZ());
    }

    /**
     * A new projection has its camera at the origin, a zoom of 1, the reference depth of the view width, the near
     * limit at a sixteenth of it, the far limit at 64 times it and the vanishing point at the center of the frame.
     */
    @Test
    void testDefaults()
    {
        assertDefaults(create());
        assertEquals(1.0, Projection.DEFAULT_ZOOM);
        assertEquals(0.0625, Projection.DEFAULT_NEAR_RATIO);
        assertEquals(64.0, Projection.DEFAULT_FAR_RATIO);
    }

    /**
     * The law against values computed by hand: at the reference depth the scale is 1 and a meter is 16 pixels; at half
     * that distance everything is twice as far from the vanishing point; Y is flipped.
     */
    @Test
    void testLaw()
    {
        final Projection projection = create();
        projection.setCamera(0.0, 1.5, 4.0);

        assertEquals(20.0, projection.getDistance(24.0));
        assertEquals(1.0, projection.getScale(24.0));
        assertEquals(112.0, projection.toScreenX(-3.0, 24.0));
        assertEquals(114.0, projection.toScreenY(0.0, 24.0));

        assertEquals(10.0, projection.getDistance(14.0));
        assertEquals(2.0, projection.getScale(14.0));
        assertEquals(64.0, projection.toScreenX(-3.0, 14.0));
        assertEquals(138.0, projection.toScreenY(0.0, 14.0));
        assertEquals(256.0, projection.toScreenX(3.0, 14.0));
        assertEquals(90.0 - 2.5 * 2.0 * 16.0, projection.toScreenY(4.0, 14.0));

        assertEquals(0.25, projection.getScale(84.0));
        assertEquals(160.0 - 3.0 * 0.25 * 16.0, projection.toScreenX(-3.0, 84.0));
        assertEquals(90.0 + 1.5 * 0.25 * 16.0, projection.toScreenY(0.0, 84.0));
    }

    /**
     * Every setting takes part in the law: {@code scale = zoom * referenceDepth / d},
     * {@code x' = vx + (x - cameraX) * scale * pixelsPerUnit}, {@code y' = vy - (y - cameraY) * scale * pixelsPerUnit}.
     */
    @Test
    void testLawWithSettings()
    {
        final Projection projection = new Projection(640, 360, 40.0);
        projection.setReferenceDepth(10.0);
        projection.setZoom(1.5);
        projection.setVanishingPoint(100.0, 50.0);
        projection.setRange(0.5, 300.0);
        projection.setCamera(-7.0, 2.0, -30.0);

        final double scale = 1.5 * 10.0 / (12.0 - -30.0);

        assertEquals(42.0, projection.getDistance(12.0));
        assertEquals(scale, projection.getScale(12.0));
        assertEquals(100.0 + (3.0 - -7.0) * scale * 16.0, projection.toScreenX(3.0, 12.0));
        assertEquals(50.0 - (-4.0 - 2.0) * scale * 16.0, projection.toScreenY(-4.0, 12.0));
        assertEquals(10.0, projection.getReferenceDepth());
        assertEquals(1.5, projection.getZoom());
        assertEquals(100.0, projection.getVanishingX());
        assertEquals(50.0, projection.getVanishingY());
        assertEquals(0.5, projection.getNear());
        assertEquals(300.0, projection.getFar());
        assertEquals(-7.0, projection.getCameraX());
        assertEquals(2.0, projection.getCameraY());
        assertEquals(-30.0, projection.getCameraZ());
    }

    /**
     * The order of evaluation is fixed, {@code vanishing + ((x - camera) * scale) * pixelsPerUnit} with
     * {@code scale = (zoom * referenceDepth) / d}: with pixels per unit that are not a power of two, the two other
     * orders of the products give {@code 59.48275862068965} and {@code 59.482758620689665} for X, and
     * {@code -0.5172413793103487} and {@code -0.5172413793103345} for Y.
     */
    @Test
    void testEvaluationOrder()
    {
        final Projection projection = new Projection(300, 180, 7.0);
        projection.setCamera(0.3, 0.7, 0.0);

        assertEquals(300 / 7.0, projection.getPixelsPerUnit());
        assertEquals(59.48275862068968, projection.toScreenX(-3.2, 11.6));
        assertEquals(-0.5172413793103203, projection.toScreenY(4.2, 11.6));

        projection.setZoom(1.5);
        projection.setReferenceDepth(10.0);

        assertEquals(0.35714285714285715, projection.getScale(42.0));
        assertEquals(0.35714285714285715, projection.getScaleAtDistance(42.0));
    }

    /**
     * A sprite has its authored size at the reference depth, whatever that depth and wherever the camera is, and the
     * zoom multiplies it.
     *
     * @param referenceDepth The reference depth, in meters.
     * @param cameraZ The depth of the camera, in meters.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "20.0, 0.0", "7.5, -3.0", "100.0, 250.0", "3.0, 1.0E6"
    })
    void testAuthoredSizeAtReferenceDepth(double referenceDepth, double cameraZ)
    {
        final Projection projection = create();
        projection.setRange(0.001, 1.0E9);
        projection.setReferenceDepth(referenceDepth);
        projection.setCamera(0.0, 0.0, cameraZ);

        assertEquals(1.0, projection.getScale(cameraZ + referenceDepth));

        projection.setZoom(3.0);

        assertEquals(3.0, projection.getScale(cameraZ + referenceDepth));
    }

    /**
     * Halving the distance doubles the scale, exactly, at every distance.
     */
    @Test
    void testHalfDistanceDoublesScale()
    {
        final Projection projection = create();
        projection.setRange(0.01, 1.0E6);

        for (double distance = 0.05; distance < 100_000.0; distance *= 1.37)
        {
            final double scale = projection.getScale(distance);

            assertTrue(scale > 0.0);
            assertEquals(2.0 * scale, projection.getScale(distance / 2.0));
            assertEquals(scale / 2.0, projection.getScale(distance * 2.0));
        }
    }

    /**
     * A camera moving forward at a constant speed makes the scale of a point grow as {@code 1 / d}: the product of the
     * scale by the distance stays the reference depth, with no clamp, up to the near limit where the point disappears.
     */
    @Test
    void testScaleFollowsInverseDistance()
    {
        final Projection projection = create();
        final double z = 200.0;
        double last = 0.0;
        double cameraZ = 0.0;
        while (z - cameraZ > projection.getNear())
        {
            projection.setCamera(0.0, 0.0, cameraZ);
            final double scale = projection.getScale(z);

            assertTrue(scale > last);
            assertEquals(20.0, scale * projection.getDistance(z), TOLERANCE);
            last = scale;
            cameraZ += 0.125;
        }
        projection.setCamera(0.0, 0.0, cameraZ);

        assertEquals(20.0 / 1.375, last, TOLERANCE);
        assertFalse(projection.isVisible(z));
        assertEquals(0.0, projection.getScale(z));
    }

    /**
     * The points of a world line parallel to Z are drawn on one screen line through the vanishing point, and come
     * nearer to it as they go farther.
     *
     * @param x The horizontal position of the line, in meters.
     * @param y The vertical position of the line, in meters.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-3.0, 0.0", "3.0, 0.0", "0.5, 4.0", "-12.0, -2.5", "7.0, 1.5"
    })
    void testLineConvergesToVanishingPoint(double x, double y)
    {
        final Projection projection = create();
        projection.setVanishingPoint(140.0, 70.0);
        projection.setCamera(1.0, 1.5, -5.0);
        final double firstX = projection.toScreenX(x, 0.0) - 140.0;
        final double firstY = projection.toScreenY(y, 0.0) - 70.0;
        double last = Math.hypot(firstX, firstY);

        for (double z = 1.0; z < 1200.0; z += 3.7)
        {
            final double offsetX = projection.toScreenX(x, z) - 140.0;
            final double offsetY = projection.toScreenY(y, z) - 70.0;
            final double length = Math.hypot(offsetX, offsetY);

            assertEquals(0.0, firstX * offsetY - firstY * offsetX, TOLERANCE * last * length);
            assertTrue(firstX * offsetX + firstY * offsetY > 0.0);
            assertTrue(length < last);
            last = length;
        }
    }

    /**
     * Objects of the same size at the same world X keep a constant ratio of their distance from the vanishing point to
     * their drawn height, whatever their depth: {@code |x - cameraX| * pixelsPerUnit / height}.
     */
    @Test
    void testConstantRatioAlongDepth()
    {
        final Projection projection = create();
        projection.setCamera(0.5, 1.5, 0.0);
        final double height = 96.0;
        final double expected = Math.abs(-3.0 - 0.5) * 16.0 / height;

        for (double z = 2.0; z < 1000.0; z *= 1.21)
        {
            final double offset = Math.abs(projection.toScreenX(-3.0, z) - projection.getVanishingX());
            final double drawn = height * projection.getScale(z);

            assertEquals(expected, offset / drawn, TOLERANCE);
        }
    }

    /**
     * Objects standing on the same floor, at the same world X, have their anchors on a screen line through the
     * vanishing point, with the camera at any height: the slope of the line is
     * {@code -(floorY - cameraY) / (x - cameraX)}.
     *
     * @param cameraY The height of the camera, in meters.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.5, 1.5, 4.0, -2.0, 30.0
    })
    void testFloorLinesAtAnyCameraHeight(double cameraY)
    {
        final Projection projection = create();
        projection.setCamera(0.0, cameraY, 0.0);
        final double slope = -(0.0 - cameraY) / (3.0 - 0.0);

        for (double z = 2.0; z < 1000.0; z *= 1.33)
        {
            final double offsetX = projection.toScreenX(3.0, z) - projection.getVanishingX();
            final double offsetY = projection.toScreenY(0.0, z) - projection.getVanishingY();

            assertEquals(slope, offsetY / offsetX, TOLERANCE);
        }
    }

    /**
     * A point is visible beyond the near limit and up to the far limit included; a hidden point has a scale of 0 and
     * is placed on the vanishing point.
     */
    @Test
    void testLimits()
    {
        final Projection projection = create();
        projection.setCamera(0.0, 0.0, 10.0);

        assertFalse(projection.isVisible(10.0 + 1.25));
        assertEquals(0.0, projection.getScale(10.0 + 1.25));
        assertTrue(projection.isVisible(Math.nextUp(10.0 + 1.25)));
        assertEquals(20.0 / (Math.nextUp(11.25) - 10.0), projection.getScale(Math.nextUp(11.25)));

        assertTrue(projection.isVisible(10.0 + 1280.0));
        assertEquals(20.0 / 1280.0, projection.getScale(1290.0));
        assertFalse(projection.isVisible(Math.nextUp(1290.0)));
        assertEquals(0.0, projection.getScale(Math.nextUp(1290.0)));

        assertFalse(projection.isVisible(10.0));
        assertFalse(projection.isVisible(-50.0));
        assertEquals(0.0, projection.getScale(-50.0));
        assertEquals(-60.0, projection.getDistance(-50.0));
        assertFalse(projection.isVisible(Double.NaN));
        assertEquals(0.0, projection.getScale(Double.NaN));
        assertFalse(projection.isVisible(Double.POSITIVE_INFINITY));
        assertEquals(0.0, projection.getScale(Double.POSITIVE_INFINITY));

        assertEquals(160.0, projection.toScreenX(5.0, 5.0));
        assertEquals(90.0, projection.toScreenY(5.0, 5.0));
        assertEquals(160.0, projection.toScreenX(-1.0E6, 5000.0));
        assertEquals(90.0, projection.toScreenY(1.0E6, 5000.0));
        assertEquals(160.0, projection.toScreenX(Double.NaN, 5.0));
        assertEquals(90.0, projection.toScreenY(Double.POSITIVE_INFINITY, 5.0));
        assertEquals(160.0, projection.toScreenX(Double.MAX_VALUE, Double.NaN));
    }

    /**
     * The limits set by the game replace the defaults and do not move with the reference depth or the zoom.
     */
    @Test
    void testRange()
    {
        final Projection projection = create();
        projection.setRange(5.0, 50.0);
        projection.setReferenceDepth(100.0);
        projection.setZoom(4.0);

        assertEquals(5.0, projection.getNear());
        assertEquals(50.0, projection.getFar());
        assertFalse(projection.isVisible(5.0));
        assertTrue(projection.isVisible(5.5));
        assertEquals(4.0 * 100.0 / 5.5, projection.getScale(5.5));
        assertTrue(projection.isVisible(50.0));
        assertFalse(projection.isVisible(50.5));
    }

    /**
     * The scale at a distance ignores the limits and the camera: it is the factor a layer kept at that distance
     * follows the camera by.
     */
    @Test
    void testScaleAtDistance()
    {
        final Projection projection = create();
        projection.setCamera(3.0, 4.0, 1000.0);

        assertEquals(1.0, projection.getScaleAtDistance(20.0));
        assertEquals(0.05, projection.getScaleAtDistance(400.0));
        assertEquals(2000.0, projection.getScaleAtDistance(0.01));
        assertEquals(20.0 / 1.0E9, projection.getScaleAtDistance(1.0E9));
        assertEquals(0.0, projection.getScaleAtDistance(Double.POSITIVE_INFINITY));

        projection.setZoom(2.0);
        projection.setReferenceDepth(10.0);

        assertEquals(2.0 * 10.0 / 400.0, projection.getScaleAtDistance(400.0));
    }

    /**
     * The scale at a distance refuses a distance that is not positive.
     *
     * @param distance The refused distance.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, -0.0, -1.0, Double.NaN, Double.NEGATIVE_INFINITY
    })
    void testScaleAtDistanceRefused(double distance)
    {
        final Projection projection = create();

        assertThrows(IllegalArgumentException.class, () -> projection.getScaleAtDistance(distance));
    }

    /**
     * The inverse gives back the world point of a screen point at its depth.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param z The depth, in meters.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.0, 0.0, 20.0", "-3.0, 0.0, 26.0", "12.75, -8.5, 3.0", "-1000.0, 500.0, 900.0", "0.001, 0.002, 1.3",
        "1.0E6, -1.0E6, 77.0"
    })
    void testInverseRoundTrip(double x, double y, double z)
    {
        final Projection projection = create();
        projection.setVanishingPoint(123.0, 45.0);
        projection.setZoom(1.25);
        projection.setCamera(0.75, 1.5, -0.5);

        final double screenX = projection.toScreenX(x, z);
        final double screenY = projection.toScreenY(y, z);

        assertEquals(x, projection.toWorldX(screenX, z), TOLERANCE * Math.max(1.0, Math.abs(x)));
        assertEquals(y, projection.toWorldY(screenY, z), TOLERANCE * Math.max(1.0, Math.abs(y)));
    }

    /**
     * The inverse is exact on dyadic values: the vanishing point is the axis of the camera, and a pixel at the
     * reference depth is a sixteenth of a meter.
     */
    @Test
    void testInverseExact()
    {
        final Projection projection = create();
        projection.setCamera(2.0, 1.5, 4.0);

        assertEquals(2.0, projection.toWorldX(160.0, 24.0));
        assertEquals(1.5, projection.toWorldY(90.0, 24.0));
        assertEquals(2.0 + 1.0, projection.toWorldX(176.0, 24.0));
        assertEquals(1.5 - 1.0, projection.toWorldY(106.0, 24.0));
        assertEquals(2.0 + 0.5, projection.toWorldX(176.0, 14.0));
        assertEquals(1.5 + 0.5, projection.toWorldY(74.0, 14.0));
    }

    /**
     * The inverse refuses a depth that is not visible: at the near limit, behind the camera, beyond the far limit.
     *
     * @param z The refused depth.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        1.25, 0.0, -10.0, 1280.5, Double.NaN
    })
    void testInverseRefused(double z)
    {
        final Projection projection = create();

        assertThrows(IllegalArgumentException.class, () -> projection.toWorldX(100.0, z));
        assertThrows(IllegalArgumentException.class, () -> projection.toWorldY(100.0, z));
    }

    /**
     * Huge and negative coordinates follow the law without a special case: the result is finite while the arithmetic
     * is, infinite past it, and never undefined for a visible point.
     */
    @Test
    void testHugeAndNegativeCoordinates()
    {
        final Projection projection = create();
        projection.setRange(1.0, 1.0E300);
        projection.setCamera(-1.0E12, -1.0E12, -1.0E12);

        assertEquals(160.0 + 1.0E12 * (20.0 / 1.0E12) * 16.0, projection.toScreenX(0.0, 0.0));
        assertEquals(90.0 - 1.0E12 * (20.0 / 1.0E12) * 16.0, projection.toScreenY(0.0, 0.0));
        assertEquals(160.0 + (-3.0E15 + 1.0E12) * (20.0 / 2.0E12) * 16.0, projection.toScreenX(-3.0E15, 1.0E12));
        assertEquals(20.0 / (1.0E250 + 1.0E12), projection.getScale(1.0E250));
        assertEquals(Double.POSITIVE_INFINITY, projection.toScreenX(Double.MAX_VALUE, -1.0E12 + 2.0));
        assertEquals(Double.POSITIVE_INFINITY, projection.toScreenY(-Double.MAX_VALUE, -1.0E12 + 2.0));
        assertFalse(Double.isNaN(projection.toScreenX(-Double.MAX_VALUE, 1.0E299)));
        assertTrue(Double.isNaN(projection.toScreenX(Double.NaN, 0.0)));
        assertTrue(Double.isNaN(projection.toScreenY(Double.NaN, 0.0)));
    }

    /**
     * A scale too small for {@code double} is {@code 0} for a point that stays visible: its place is the vanishing
     * point for a finite coordinate, still undefined for one that is not a number, and the inverse is not finite.
     */
    @Test
    void testScaleUnderflow()
    {
        final Projection projection = create();
        projection.setZoom(Double.MIN_VALUE);

        assertTrue(projection.isVisible(1000.0));
        assertEquals(0.0, projection.getScale(1000.0));
        assertEquals(160.0, projection.toScreenX(5.0, 1000.0));
        assertEquals(90.0, projection.toScreenY(5.0, 1000.0));
        assertTrue(Double.isNaN(projection.toScreenX(Double.NaN, 1000.0)));
        assertTrue(Double.isInfinite(projection.toWorldX(170.0, 1000.0)));
        assertTrue(Double.isInfinite(projection.toWorldY(80.0, 1000.0)));
    }

    /**
     * The zoom multiplies every scale and spreads the points about the vanishing point.
     */
    @Test
    void testZoom()
    {
        final Projection projection = create();
        final double x = projection.toScreenX(-3.0, 40.0);
        final double y = projection.toScreenY(2.0, 40.0);
        final double scale = projection.getScale(40.0);

        projection.setZoom(2.0);

        assertEquals(2.0 * scale, projection.getScale(40.0));
        assertEquals(160.0 + 2.0 * (x - 160.0), projection.toScreenX(-3.0, 40.0));
        assertEquals(90.0 + 2.0 * (y - 90.0), projection.toScreenY(2.0, 40.0));
        assertTrue(projection.isVisible(40.0));
        assertFalse(projection.isVisible(1.25));
    }

    /**
     * Moving the vanishing point moves every point with it, and it may lie outside the frame.
     */
    @Test
    void testVanishingPoint()
    {
        final Projection projection = create();
        final double x = projection.toScreenX(-3.0, 40.0);
        final double y = projection.toScreenY(2.0, 40.0);

        projection.setVanishingPoint(-40.0, 500.0);

        assertEquals(x - 200.0, projection.toScreenX(-3.0, 40.0));
        assertEquals(y + 410.0, projection.toScreenY(2.0, 40.0));
        assertEquals(-40.0, projection.toScreenX(0.0, 40.0));
        assertEquals(500.0, projection.toScreenY(0.0, 40.0));
    }

    /**
     * A frame size below 1 and a view width that is not positive and finite are refused, as for a camera.
     */
    @Test
    void testCreationRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new Projection(0, HEIGHT, VIEW));
        assertThrows(IllegalArgumentException.class, () -> new Projection(WIDTH, 0, VIEW));
        assertThrows(IllegalArgumentException.class, () -> new Projection(-1, -1, VIEW));
        assertThrows(IllegalArgumentException.class, () -> new Projection(WIDTH, HEIGHT, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Projection(WIDTH, HEIGHT, -20.0));
        assertThrows(IllegalArgumentException.class, () -> new Projection(WIDTH, HEIGHT, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new Projection(WIDTH, HEIGHT, Double.POSITIVE_INFINITY));
    }

    /**
     * A view width so large that the far limit overflows, or so small that the pixels per unit overflow or the near
     * limit vanishes, is refused.
     *
     * @param viewWidth The refused view width.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.MAX_VALUE, 1.0E307, Double.MIN_VALUE, 1.0E-320
    })
    void testCreationRefusedOutOfRange(double viewWidth)
    {
        assertThrows(IllegalArgumentException.class, () -> new Projection(WIDTH, HEIGHT, viewWidth));
    }

    /**
     * The smallest frame and extreme view widths inside the range are accepted.
     */
    @Test
    void testCreationExtremes()
    {
        final Projection small = new Projection(1, 1, 1.0E-300);
        final Projection large = new Projection(1, 1, 1.0E300);

        assertEquals(1.0 / 1.0E-300, small.getPixelsPerUnit());
        assertEquals(0.5, small.getVanishingX());
        assertEquals(0.5, small.getVanishingY());
        assertEquals(1.0 / 1.0E300, large.getPixelsPerUnit());
        assertEquals(1.0E300 * 64.0, large.getFar());
    }

    /**
     * A refused reference depth changes nothing.
     *
     * @param depth The refused depth.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY
    })
    void testReferenceDepthRefused(double depth)
    {
        final Projection projection = create();

        assertThrows(IllegalArgumentException.class, () -> projection.setReferenceDepth(depth));
        assertDefaults(projection);
    }

    /**
     * A refused range changes nothing: a near limit that is not positive and finite, a far limit that is not finite or
     * not above the near limit.
     *
     * @param near The near limit.
     * @param far The far limit.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.0, 10.0", "-1.0, 10.0", "NaN, 10.0", "Infinity, 10.0", "1.0, NaN", "1.0, Infinity", "5.0, 5.0", "5.0, 4.0",
        "Infinity, Infinity"
    })
    void testRangeRefused(double near, double far)
    {
        final Projection projection = create();

        assertThrows(IllegalArgumentException.class, () -> projection.setRange(near, far));
        assertDefaults(projection);
    }

    /**
     * A refused vanishing point changes nothing.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "NaN, 0.0", "0.0, NaN", "Infinity, 0.0", "0.0, -Infinity"
    })
    void testVanishingPointRefused(double x, double y)
    {
        final Projection projection = create();

        assertThrows(IllegalArgumentException.class, () -> projection.setVanishingPoint(x, y));
        assertDefaults(projection);
    }

    /**
     * A refused zoom changes nothing.
     *
     * @param zoom The refused zoom.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, -2.0, Double.NaN, Double.POSITIVE_INFINITY
    })
    void testZoomRefused(double zoom)
    {
        final Projection projection = create();

        assertThrows(IllegalArgumentException.class, () -> projection.setZoom(zoom));
        assertDefaults(projection);
    }

    /**
     * A refused camera position changes nothing.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param z The depth.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "NaN, 0.0, 0.0", "0.0, NaN, 0.0", "0.0, 0.0, NaN", "Infinity, 0.0, 0.0", "0.0, -Infinity, 0.0",
        "0.0, 0.0, Infinity"
    })
    void testCameraRefused(double x, double y, double z)
    {
        final Projection projection = create();

        assertThrows(IllegalArgumentException.class, () -> projection.setCamera(x, y, z));
        assertDefaults(projection);
    }

    /**
     * The camera of the projection taken from a 2D camera is the center of its view interpolated with alpha and its
     * zoom, and a point at the reference depth is drawn where the view transform of that camera draws it.
     *
     * @param alpha The presentation factor.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, 0.25, 0.5, 1.0
    })
    void testCameraOfCamera(double alpha)
    {
        final Camera camera = new Camera(WIDTH, HEIGHT, VIEW);
        camera.setPosition(5.0, 3.0);
        camera.getZoom().set(2.0);
        camera.capture();
        camera.translate(1.5, -0.5);
        final Projection projection = create();

        projection.setCamera(camera, alpha, -7.0);

        final CameraView view = CameraSamples.view(camera, alpha);
        assertEquals(view.getLeft() + view.getWidth() / 2.0, projection.getCameraX(), TOLERANCE);
        assertEquals(view.getBottom() + view.getHeight() / 2.0, projection.getCameraY(), TOLERANCE);
        assertEquals(5.0 + 1.5 * alpha, projection.getCameraX(), TOLERANCE);
        assertEquals(3.0 - 0.5 * alpha, projection.getCameraY(), TOLERANCE);
        assertEquals(-7.0, projection.getCameraZ());
        assertEquals(2.0, projection.getZoom());
        assertReferencePlane(camera, projection, alpha);
    }

    /**
     * Asserts that the points of the plane at the reference depth are drawn where the view of a camera draws them.
     *
     * @param camera The camera.
     * @param projection The projection that took its camera from it.
     * @param alpha The presentation factor.
     */
    private static void assertReferencePlane(Camera camera, Projection projection, double alpha)
    {
        final CameraView view = CameraSamples.view(camera, alpha);
        final double z = projection.getCameraZ() + projection.getReferenceDepth();
        for (double x = -30.0; x <= 30.0; x += 7.3)
        {
            for (double y = -20.0; y <= 20.0; y += 6.1)
            {
                assertEquals(view.toScreenX(x), projection.toScreenX(x, z), TOLERANCE);
                assertEquals(view.toScreenY(y), projection.toScreenY(y, z), TOLERANCE);
            }
        }
    }

    /**
     * The shake of the camera and a zoom in progress are followed, each frame, as its view shows them.
     */
    @Test
    void testCameraOfCameraShakeAndZoom()
    {
        final Camera camera = new Camera(WIDTH, HEIGHT, VIEW);
        camera.setPosition(-2.0, 1.0);
        camera.getShake().start(0.5, 12.0, 2.0);
        camera.getZoom().animate(3.0, 1.0);
        final Projection projection = create();
        boolean shaken = false;

        for (int step = 0; step < 30; step++)
        {
            camera.capture();
            camera.update(1.0 / 60.0);
            projection.setCamera(camera, 0.5, 0.0);

            shaken |= Math.abs(projection.getCameraX() - -2.0) > 1.0E-3;
            assertEquals(CameraSamples.view(camera, 0.5).getScale() / 16.0, projection.getZoom());
            assertReferencePlane(camera, projection, 0.5);
        }

        assertTrue(shaken);
        assertTrue(projection.getZoom() > 1.0);
    }

    /**
     * With another view width than the camera, the zoom of the projection is the scale of the camera divided by its
     * own pixels per unit, so that the reference plane still matches the view of the camera.
     */
    @Test
    void testCameraOfCameraOtherViewWidth()
    {
        final Camera camera = new Camera(WIDTH, HEIGHT, 10.0);
        camera.setPosition(4.0, 2.0);
        final Projection projection = create();

        projection.setCamera(camera, 1.0, 100.0);

        assertEquals(2.0, projection.getZoom());
        assertEquals(4.0, projection.getCameraX());
        assertEquals(2.0, projection.getCameraY());
        assertEquals(100.0, projection.getCameraZ());
        assertReferencePlane(camera, projection, 1.0);
    }

    /**
     * Taking the camera from a 2D camera refuses a missing camera, an alpha outside [0, 1] and a depth that is not
     * finite, and changes nothing.
     */
    @Test
    void testCameraOfCameraRefused()
    {
        final Camera camera = new Camera(WIDTH, HEIGHT, VIEW);
        camera.setPosition(5.0, 3.0);
        final Projection projection = create();

        assertThrows(IllegalArgumentException.class, () -> projection.setCamera(null, 0.5, 0.0));
        assertThrows(IllegalArgumentException.class, () -> projection.setCamera(camera, -0.1, 0.0));
        assertThrows(IllegalArgumentException.class, () -> projection.setCamera(camera, 1.1, 0.0));
        assertThrows(IllegalArgumentException.class, () -> projection.setCamera(camera, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> projection.setCamera(camera, 0.5, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> projection.setCamera(camera, 0.5, Double.NEGATIVE_INFINITY));
        assertDefaults(projection);
    }

    /**
     * A camera whose scale underflows the zoom of the projection is refused, and changes nothing.
     */
    @Test
    void testCameraOfCameraScaleRefused()
    {
        final Camera camera = new Camera(1, 1, 1.0E300);
        final Projection projection = new Projection(1, 1, 1.0E-300);

        assertThrows(IllegalArgumentException.class, () -> projection.setCamera(camera, 1.0, 5.0));
        assertEquals(1.0, projection.getZoom());
        assertEquals(0.0, projection.getCameraX());
        assertEquals(0.0, projection.getCameraY());
        assertEquals(0.0, projection.getCameraZ());
    }

    /**
     * A camera whose interpolated center is not finite is refused, and changes nothing.
     */
    @Test
    void testCameraOfCameraCenterRefused()
    {
        final Camera camera = new Camera(WIDTH, HEIGHT, VIEW);
        camera.setPosition(Double.MAX_VALUE, Double.MAX_VALUE);
        camera.capture();
        camera.setPosition(-Double.MAX_VALUE, -Double.MAX_VALUE);
        final Projection projection = create();

        assertThrows(IllegalArgumentException.class, () -> projection.setCamera(camera, 0.5, 5.0));
        assertDefaults(projection);
    }

    /**
     * Taking the camera from a 2D camera replaces the zoom set before and leaves the vanishing point, the reference
     * depth and the limits as they are.
     */
    @Test
    void testCameraOfCameraKeepsOtherSettings()
    {
        final Camera camera = new Camera(WIDTH, HEIGHT, VIEW);
        camera.setPosition(4.0, 2.0);
        camera.getZoom().set(2.0);
        final Projection projection = create();
        projection.setVanishingPoint(100.0, 40.0);
        projection.setReferenceDepth(30.0);
        projection.setRange(2.0, 500.0);
        projection.setZoom(3.0);

        projection.setCamera(camera, 1.0, -1.0);

        assertEquals(2.0, projection.getZoom());
        assertEquals(100.0, projection.getVanishingX());
        assertEquals(40.0, projection.getVanishingY());
        assertEquals(30.0, projection.getReferenceDepth());
        assertEquals(2.0, projection.getNear());
        assertEquals(500.0, projection.getFar());
        assertEquals(100.0 + (5.0 - 4.0) * 2.0 * 16.0, projection.toScreenX(5.0, 29.0));
        assertEquals(40.0 - (3.0 - 2.0) * 2.0 * 16.0, projection.toScreenY(3.0, 29.0));
    }

    /**
     * The same calls give the same bits: two projections driven alike agree on every value, and the values of dyadic
     * settings are exact.
     */
    @Test
    void testDeterminism()
    {
        final Projection first = create();
        final Projection second = create();

        for (int frame = 0; frame < 2000; frame++)
        {
            final double cameraZ = frame * 0.173;
            first.setCamera(Math.sin(frame * 0.01) * 4.0, 1.5, cameraZ);
            second.setCamera(Math.sin(frame * 0.01) * 4.0, 1.5, cameraZ);
            for (int object = 0; object < 12; object++)
            {
                final double z = 20.0 + object * 31.7;

                assertEquals(Double.doubleToLongBits(first.getScale(z)), Double.doubleToLongBits(second.getScale(z)));
                assertEquals(Double.doubleToLongBits(first.toScreenX(-3.0, z)),
                             Double.doubleToLongBits(second.toScreenX(-3.0, z)));
                assertEquals(Double.doubleToLongBits(first.toScreenY(0.0, z)),
                             Double.doubleToLongBits(second.toScreenY(0.0, z)));
            }
        }

        first.setCamera(0.0, 0.0, 0.0);

        assertEquals(0x3FD0000000000000L, Double.doubleToLongBits(first.getScale(80.0)));
        assertEquals(0x4062C00000000000L, Double.doubleToLongBits(first.toScreenX(-2.5, 80.0)));
        assertEquals(0x4059000000000000L, Double.doubleToLongBits(first.toScreenY(-2.5, 80.0)));
    }

    /**
     * A new frame gives the pixels per unit and the center of the frame, and keeps what is of the world: the reference
     * depth, the limits, the zoom and the camera.
     */
    @Test
    void testFrame()
    {
        final Projection projection = new Projection(320, 180, 20.0);
        projection.setCamera(1.0, 2.0, 3.0);
        projection.setZoom(1.5);

        projection.setFrame(160, 200, 10.0);

        assertEquals(160, projection.getFrameWidth());
        assertEquals(200, projection.getFrameHeight());
        assertEquals(10.0, projection.getViewWidth());
        assertEquals(16.0, projection.getPixelsPerUnit());
        assertEquals(80.0, projection.getVanishingX());
        assertEquals(100.0, projection.getVanishingY());
        assertEquals(20.0, projection.getReferenceDepth());
        assertEquals(1.25, projection.getNear());
        assertEquals(1280.0, projection.getFar());
        assertEquals(1.5, projection.getZoom());
        assertEquals(1.0, projection.getCameraX());
        assertEquals(80.0, projection.toScreenX(1.0, 23.0));
    }

    /**
     * A vanishing point the game set stays where it is in a new frame.
     */
    @Test
    void testFrameVanishing()
    {
        final Projection projection = new Projection(320, 180, 20.0);
        projection.setVanishingPoint(160.0, 60.0);

        projection.setFrame(640, 360, 40.0);

        assertEquals(160.0, projection.getVanishingX());
        assertEquals(60.0, projection.getVanishingY());
    }

    /**
     * A frame the constructor refuses is refused and changes nothing.
     */
    @Test
    void testFrameRefused()
    {
        final Projection projection = new Projection(320, 180, 20.0);

        assertThrows(IllegalArgumentException.class, () -> projection.setFrame(0, 180, 20.0));
        assertThrows(IllegalArgumentException.class, () -> projection.setFrame(320, 0, 20.0));
        assertThrows(IllegalArgumentException.class, () -> projection.setFrame(320, 180, 0.0));
        assertThrows(IllegalArgumentException.class, () -> projection.setFrame(320, 180, Double.MIN_VALUE));
        assertEquals(320, projection.getFrameWidth());
        assertEquals(16.0, projection.getPixelsPerUnit());
    }

    /**
     * A camera of another frame is refused and changes nothing, until the projection takes that frame.
     */
    @Test
    void testCameraOfAnotherFrame()
    {
        final Projection projection = new Projection(320, 180, 20.0);
        final Camera camera = new Camera(320, 180, 20.0);
        camera.setPosition(4.0, 5.0);
        projection.setCamera(camera, 1.0, 0.0);
        assertEquals(4.0, projection.getCameraX());

        camera.setFrameSize(160, 180);
        camera.setPosition(6.0, 5.0);
        assertThrows(IllegalArgumentException.class, () -> projection.setCamera(camera, 1.0, 0.0));
        assertEquals(4.0, projection.getCameraX());

        projection.setFrame(160, 180, camera.getViewWidth());
        projection.setCamera(camera, 1.0, 0.0);
        assertEquals(6.0, projection.getCameraX());
        assertEquals(80.0, projection.toScreenX(6.0, 20.0));
    }
}
