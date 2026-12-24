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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link Projection#setCameraDolly(Camera, double, double)}, the zoom of a camera as a distance: the depth of the
 * camera and the place of points against values computed by hand, the plane at the reference depth as with
 * {@link Projection#setCamera(Camera, double, double)}, what is farther and nearer, the limits, the shake, what it
 * keeps and its refusals (REQ-DEPTH-006, ADR-0507).
 *
 * <p>
 * The frame is 320 by 180 pixels and 20 m wide at the reference depth, 20 m: 16 pixels per meter.
 * </p>
 */
final class ProjectionDollyTest
{
    /** Width of the frame, in pixels. */
    private static final int WIDTH = 320;
    /** Height of the frame, in pixels. */
    private static final int HEIGHT = 180;
    /** Width of the view, in meters. */
    private static final double VIEW = 20.0;
    /** Depth of the camera at a zoom of 1: the plane of the reference depth is at the depth 0. */
    private static final double BACK = -20.0;
    /** Tolerance of a value computed through non-dyadic numbers, in pixels or meters. */
    private static final double TOLERANCE = 1.0E-9;

    /** The projection whose camera moves. */
    private final Projection projection = new Projection(WIDTH, HEIGHT, VIEW);
    /** The projection whose lens changes. */
    private final Projection lens = new Projection(WIDTH, HEIGHT, VIEW);
    /** The 2D camera. */
    private final Camera camera = new Camera(WIDTH, HEIGHT, VIEW);

    /**
     * Creates the test.
     */
    ProjectionDollyTest()
    {
        super();
    }

    /**
     * Places the camera and opens the range of its zoom.
     */
    @BeforeEach
    void prepare()
    {
        camera.setPosition(5.0, 3.0);
        camera.getZoom().setRange(1.0 / 64.0, 16.0);
    }

    /**
     * Gives both projections the camera at a zoom.
     *
     * @param zoom The zoom.
     * @param z The depth of the camera at a zoom of 1.
     */
    private void follow(double zoom, double z)
    {
        camera.getZoom().set(zoom);
        projection.setCameraDolly(camera, 1.0, z);
        lens.setCamera(camera, 1.0, z);
    }

    /**
     * Asserts that a projection has the settings of a new one and its camera at the origin.
     *
     * @param tested The projection.
     */
    private static void assertUntouched(Projection tested)
    {
        assertEquals(1.0, tested.getZoom());
        assertEquals(0.0, tested.getCameraX());
        assertEquals(0.0, tested.getCameraY());
        assertEquals(0.0, tested.getCameraZ());
    }

    /**
     * Zoomed out by two, the camera is 40 m from the plane instead of 20: a point of the plane is drawn at the scale
     * 0.5, one 400 m away before is 420 m away and hardly smaller, where the lens halves it.
     */
    @Test
    void testPullsBack()
    {
        follow(0.5, BACK);

        assertEquals(1.0, projection.getZoom());
        assertEquals(5.0, projection.getCameraX());
        assertEquals(3.0, projection.getCameraY());
        assertEquals(-40.0, projection.getCameraZ());

        assertEquals(0.5, projection.getScale(0.0));
        assertEquals(160.0 + (-3.0 - 5.0) * 0.5 * 16.0, projection.toScreenX(-3.0, 0.0));
        assertEquals(90.0 + 3.0 * 0.5 * 16.0, projection.toScreenY(0.0, 0.0));

        assertEquals(20.0 / 420.0, projection.getScale(380.0));
        assertEquals(0.5 * 20.0 / 400.0, lens.getScale(380.0));
        // Nearer than the plane: 15 m away before, 35 m now.
        assertEquals(20.0 / 35.0, projection.getScale(-5.0));
        assertEquals(0.5 * 20.0 / 15.0, lens.getScale(-5.0));
    }

    /**
     * Zoomed in by two, the camera moves forward, to 10 m from the plane, and never beyond it.
     */
    @Test
    void testMovesForward()
    {
        follow(2.0, BACK);

        assertEquals(-10.0, projection.getCameraZ());
        assertEquals(2.0, projection.getScale(0.0));
        assertEquals(20.0 / 390.0, projection.getScale(380.0));
        assertEquals(2.0 * 20.0 / 400.0, lens.getScale(380.0));

        follow(16.0, BACK);

        assertEquals(-1.25, projection.getCameraZ());
    }

    /**
     * With a zoom of 1 both calls give the same bits, wherever the camera is in depth.
     *
     * @param z The depth of the camera.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, -20.0, 0.1, -123.456, 1.0E9
    })
    void testZoomOne(double z)
    {
        projection.setReferenceDepth(7.3);
        lens.setReferenceDepth(7.3);
        follow(1.0, z);

        assertEquals(z, projection.getCameraZ());
        assertEquals(lens.getZoom(), projection.getZoom());
        assertEquals(lens.getCameraX(), projection.getCameraX());
        assertEquals(lens.getCameraY(), projection.getCameraY());
    }

    /**
     * At every zoom, every reference depth and every place in depth, the plane at the reference depth is drawn as with
     * the lens; a farther point changes less than with the lens and a nearer one more, by the ratio of the scales
     * at the zoom and at a zoom of 1.
     *
     * @param zoom The zoom.
     * @param z The depth of the camera at a zoom of 1.
     * @param referenceDepth The reference depth.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.25, -20.0, 20.0", "0.77, 3.5, 20.0", "0.77, -10.0, 10.0", "1.4, 117.3, 33.3", "4.0, -20.0, 20.0"
    })
    void testReferencePlane(double zoom, double z, double referenceDepth)
    {
        projection.setReferenceDepth(referenceDepth);
        lens.setReferenceDepth(referenceDepth);
        projection.setVanishingPoint(150.0, 60.0);
        lens.setVanishingPoint(150.0, 60.0);
        final double plane = z + referenceDepth;
        final double nearer = plane - referenceDepth * 0.125;
        final double farther = plane + referenceDepth * 5.0;
        follow(1.0, z);
        final double nearerScale = projection.getScale(nearer);
        final double fartherScale = projection.getScale(farther);

        follow(zoom, z);

        assertEquals(zoom, projection.getScale(plane), TOLERANCE);
        for (double x = -30.0; x <= 30.0; x += 7.3)
        {
            assertEquals(lens.toScreenX(x, plane), projection.toScreenX(x, plane), TOLERANCE);
            assertEquals(lens.toScreenY(x, plane), projection.toScreenY(x, plane), TOLERANCE);
            assertEquals(x, projection.toWorldX(projection.toScreenX(x, farther), farther), TOLERANCE);
        }
        final double change = Math.abs(Math.log(zoom));
        assertTrue(Math.abs(Math.log(projection.getScale(farther) / fartherScale)) < change);
        assertTrue(Math.abs(Math.log(projection.getScale(nearer) / nearerScale)) > change);
    }

    /**
     * What is kept at a distance from the camera ignores the zoom, and what stands at a world depth has the scale of
     * its distance.
     */
    @Test
    void testScaleAtDistance()
    {
        follow(0.5, BACK);

        assertEquals(0.05, projection.getScaleAtDistance(400.0));
        assertEquals(0.025, lens.getScaleAtDistance(400.0));
        assertEquals(420.0, projection.getDistance(380.0));
        assertEquals(projection.getScale(380.0), projection.getScaleAtDistance(projection.getDistance(380.0)));
    }

    /**
     * The limits stay distances from the camera. Pulled back by 20 m, the point at the far limit passes it and one
     * behind the camera before is seen; 10 m forward, a point 11 m away before comes under the near limit. The plane is
     * seen from a zoom of 1/64, at the far limit, to a zoom under 16, at the near limit.
     */
    @Test
    void testLimits()
    {
        follow(1.0, BACK);
        assertTrue(projection.isVisible(1260.0));
        assertTrue(projection.isVisible(-9.0));
        assertFalse(projection.isVisible(-25.0));

        follow(0.5, BACK);
        assertFalse(projection.isVisible(1260.0));
        assertTrue(lens.isVisible(1260.0));
        assertTrue(projection.isVisible(-25.0));

        follow(2.0, BACK);
        assertFalse(projection.isVisible(-9.0));
        assertTrue(lens.isVisible(-9.0));

        follow(1.0 / 64.0, BACK);
        assertEquals(-1280.0, projection.getCameraZ());
        assertEquals(1.0 / 64.0, projection.getScale(0.0));
        follow(15.0, BACK);
        assertEquals(15.0, projection.getScale(0.0), TOLERANCE);
        follow(16.0, BACK);
        assertFalse(projection.isVisible(0.0));

        assertEquals(1.25, projection.getNear());
        assertEquals(1280.0, projection.getFar());
    }

    /**
     * The shake of the camera and a zoom in progress are followed as with the lens, at each frame: the plane at the
     * reference depth is drawn where the view of the camera draws it.
     */
    @Test
    void testShakeAndZoom()
    {
        camera.getShake().start(0.5, 12.0, 2.0);
        camera.getZoom().animate(0.4, 1.0);
        boolean shaken = false;

        for (int step = 0; step < 30; step++)
        {
            camera.capture();
            camera.update(1.0 / 60.0);
            projection.setCameraDolly(camera, 0.5, BACK);

            final CameraView view = CameraSamples.view(camera, 0.5);
            shaken |= Math.abs(projection.getCameraX() - 5.0) > 1.0E-3;
            assertEquals(view.toScreenX(-2.5), projection.toScreenX(-2.5, 0.0), TOLERANCE);
            assertEquals(view.toScreenY(1.5), projection.toScreenY(1.5, 0.0), TOLERANCE);
        }

        assertTrue(shaken);
        assertTrue(projection.getCameraZ() < BACK);
    }

    /**
     * With another view width than the camera, the zoom is the scale of the camera divided by the pixels per unit of
     * the projection: a camera that shows 40 m is a zoom of 0.5.
     */
    @Test
    void testOtherViewWidth()
    {
        projection.setCameraDolly(new Camera(WIDTH, HEIGHT, 40.0), 1.0, BACK);

        assertEquals(-40.0, projection.getCameraZ());
        assertEquals(1.0, projection.getZoom());
    }

    /**
     * It replaces the zoom set before, reads the reference depth of the moment and leaves it, the limits and the
     * vanishing point as they are; the coordinates set after it keep the zoom.
     */
    @Test
    void testKeepsOtherSettings()
    {
        projection.setVanishingPoint(100.0, 40.0);
        projection.setReferenceDepth(30.0);
        projection.setRange(2.0, 500.0);
        projection.setZoom(3.0);

        follow(0.5, -30.0);

        assertEquals(-60.0, projection.getCameraZ());
        assertEquals(1.0, projection.getZoom());
        assertEquals(100.0, projection.getVanishingX());
        assertEquals(40.0, projection.getVanishingY());
        assertEquals(30.0, projection.getReferenceDepth());
        assertEquals(2.0, projection.getNear());
        assertEquals(500.0, projection.getFar());

        projection.setCamera(projection.getCameraX(), 1.5, projection.getCameraZ());

        assertEquals(0.5, projection.getScale(0.0));
    }

    /**
     * A missing camera, one of another frame, an alpha outside [0, 1] and a depth that is not finite are refused, and
     * change nothing.
     */
    @Test
    void testRefused()
    {
        final Camera other = new Camera(160, HEIGHT, VIEW);
        camera.getZoom().set(0.5);

        assertThrows(IllegalArgumentException.class, () -> projection.setCameraDolly(null, 0.5, BACK));
        assertThrows(IllegalArgumentException.class, () -> projection.setCameraDolly(other, 0.5, BACK));
        assertThrows(IllegalArgumentException.class, () -> projection.setCameraDolly(camera, 1.1, BACK));
        assertThrows(IllegalArgumentException.class, () -> projection.setCameraDolly(camera, Double.NaN, BACK));
        assertThrows(IllegalArgumentException.class, () -> projection.setCameraDolly(camera, 0.5, Double.NaN));
        assertThrows(IllegalArgumentException.class,
                     () -> projection.setCameraDolly(camera, 0.5, Double.POSITIVE_INFINITY));
        assertUntouched(projection);
    }

    /**
     * A distance beyond the range of {@code double} is refused, a zoom kept from before staying as it was.
     */
    @Test
    void testDistanceRefused()
    {
        projection.setReferenceDepth(1.0E308);
        projection.setZoom(3.0);
        camera.getZoom().set(0.25);

        assertThrows(IllegalArgumentException.class, () -> projection.setCameraDolly(camera, 1.0, BACK));
        assertEquals(3.0, projection.getZoom());
        assertEquals(0.0, projection.getCameraX());
        assertEquals(0.0, projection.getCameraZ());
    }

    /**
     * A camera whose scale underflows the zoom of the projection is refused, and changes nothing.
     */
    @Test
    void testScaleRefused()
    {
        final Camera wide = new Camera(1, 1, 1.0E300);
        final Projection narrow = new Projection(1, 1, 1.0E-300);

        assertThrows(IllegalArgumentException.class, () -> narrow.setCameraDolly(wide, 1.0, 5.0));
        assertUntouched(narrow);
    }
}
