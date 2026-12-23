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

import com.b3dgs.lionengine.Easing;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.camera.CameraSamples.Area;

/**
 * Test the bounds of {@link Camera}: the clamp on each edge at several zoom values, the centering on an axis where the
 * view is at least as large as the bounds, the clamp while following and smoothing, during a zoom animation, at a snap,
 * after a translation, the shake allowed outside the bounds, and the refusals (REQ-CAM-010, ADR-0034, ADR-0095).
 */
final class CameraBoundsTest
{
    /** Exact comparison of {@code double} values. */
    private static final double EXACT = 0.0;
    /** Tolerance of a frame edge against the bounds, in meters. */
    private static final double TOLERANCE = 1.0E-9;
    /** Key of the followed object. */
    private static final long HERO = 7L;
    /** Step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Width of the view at zoom {@code 1}, in meters. */
    private static final double VIEW_WIDTH = 20.0;
    /** Left edge of the bounds, in meters. */
    private static final double MIN_X = 0.0;
    /** Bottom edge of the bounds, in meters. */
    private static final double MIN_Y = 0.0;
    /** Right edge of the bounds, in meters. */
    private static final double MAX_X = 100.0;
    /** Top edge of the bounds, in meters. */
    private static final double MAX_Y = 50.0;

    /**
     * Creates the test.
     */
    CameraBoundsTest()
    {
        super();
    }

    /**
     * Creates a camera, 320 by 240 pixels for 20 m, inside the bounds {@code (0, 0)} to {@code (100, 50)}.
     *
     * @return The camera.
     */
    private static Camera create()
    {
        final Camera camera = new Camera(320, 240, VIEW_WIDTH);
        camera.getBounds().set(MIN_X, MIN_Y, MAX_X, MAX_Y);
        return camera;
    }

    /**
     * Returns the half width of the view at a zoom, as the camera computes it.
     *
     * @param zoom The zoom.
     * @return The half width, in meters.
     */
    private static double halfWidth(double zoom)
    {
        return VIEW_WIDTH / zoom * 0.5;
    }

    /**
     * Returns the half height of the view at a zoom, as the camera computes it.
     *
     * @param zoom The zoom.
     * @return The half height, in meters.
     */
    private static double halfHeight(double zoom)
    {
        return halfWidth(zoom) * 240 / 320;
    }

    /**
     * Plays one step: capture at the step start, then the update at its end.
     *
     * @param camera The camera.
     */
    private static void step(Camera camera)
    {
        camera.capture();
        camera.update(STEP);
    }

    /**
     * Asserts the camera center.
     *
     * @param x The expected horizontal coordinate.
     * @param y The expected vertical coordinate.
     * @param camera The camera.
     */
    private static void assertCenter(double x, double y, Camera camera)
    {
        assertEquals(x, camera.getX(), EXACT);
        assertEquals(y, camera.getY(), EXACT);
    }

    /**
     * Asserts that a frame of the camera, without the shake, shows nothing outside the bounds.
     *
     * @param camera The camera.
     * @param alpha The presentation factor.
     */
    private static void assertInside(Camera camera, double alpha)
    {
        final CameraView view = CameraSamples.view(camera, alpha);
        final double left = view.toPickingX(0.0);
        final double right = view.toPickingX(camera.getFrameWidth());
        final double top = view.toPickingY(0.0);
        final double bottom = view.toPickingY(camera.getFrameHeight());
        assertTrue(left >= MIN_X - TOLERANCE && right <= MAX_X + TOLERANCE, () -> "Frame: " + left + ", " + right);
        assertTrue(bottom >= MIN_Y - TOLERANCE && top <= MAX_Y + TOLERANCE, () -> "Frame: " + bottom + ", " + top);
    }

    /**
     * A new camera has no bounds: infinite edges, and an update does not move it.
     */
    @Test
    void testDefaults()
    {
        final Camera camera = new Camera(320, 240, VIEW_WIDTH);

        assertFalse(camera.getBounds().isSet());
        assertEquals(Double.NEGATIVE_INFINITY, camera.getBounds().getMinX(), EXACT);
        assertEquals(Double.NEGATIVE_INFINITY, camera.getBounds().getMinY(), EXACT);
        assertEquals(Double.POSITIVE_INFINITY, camera.getBounds().getMaxX(), EXACT);
        assertEquals(Double.POSITIVE_INFINITY, camera.getBounds().getMaxY(), EXACT);

        camera.setPosition(-1.0E6, 1.0E6);
        step(camera);

        assertCenter(-1.0E6, 1.0E6, camera);
    }

    /**
     * Setting the bounds keeps their edges; clearing them frees the view.
     */
    @Test
    void testSetAndClear()
    {
        final Camera camera = create();

        assertTrue(camera.getBounds().isSet());
        assertEquals(MIN_X, camera.getBounds().getMinX(), EXACT);
        assertEquals(MIN_Y, camera.getBounds().getMinY(), EXACT);
        assertEquals(MAX_X, camera.getBounds().getMaxX(), EXACT);
        assertEquals(MAX_Y, camera.getBounds().getMaxY(), EXACT);

        camera.getBounds().clear();
        camera.setPosition(-40.0, -40.0);
        step(camera);

        assertFalse(camera.getBounds().isSet());
        assertEquals(Double.NEGATIVE_INFINITY, camera.getBounds().getMinX(), EXACT);
        assertEquals(Double.POSITIVE_INFINITY, camera.getBounds().getMaxY(), EXACT);
        assertCenter(-40.0, -40.0, camera);
    }

    /**
     * At each zoom, the update clamps the center so that the view touches each edge it would cross, and leaves a view
     * inside the bounds where it is.
     *
     * @param zoom The zoom.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.5, 1.0, 1.5, 2.0, 4.0
    })
    void testClampEachEdge(double zoom)
    {
        final Camera camera = create();
        camera.getZoom().set(zoom);

        camera.setPosition(-1000.0, -1000.0);
        step(camera);
        assertCenter(MIN_X + halfWidth(zoom), MIN_Y + halfHeight(zoom), camera);
        assertInside(camera, 1.0);

        camera.setPosition(1000.0, 1000.0);
        step(camera);
        assertCenter(MAX_X - halfWidth(zoom), MAX_Y - halfHeight(zoom), camera);
        assertInside(camera, 1.0);

        camera.setPosition(-1000.0, 1000.0);
        step(camera);
        assertCenter(MIN_X + halfWidth(zoom), MAX_Y - halfHeight(zoom), camera);

        camera.setPosition(1000.0, -1000.0);
        step(camera);
        assertCenter(MAX_X - halfWidth(zoom), MIN_Y + halfHeight(zoom), camera);

        camera.setPosition(50.0, 25.0);
        step(camera);
        assertCenter(50.0, 25.0, camera);
    }

    /**
     * On an axis where the view is at least as large as the bounds, the view is centered on them; the other axis is
     * still clamped. Degenerate bounds center the view on their point.
     */
    @Test
    void testCentering()
    {
        final Camera camera = new Camera(320, 240, VIEW_WIDTH);
        camera.getBounds().set(0.0, 0.0, 10.0, 5.0);
        camera.setPosition(-7.0, 30.0);
        step(camera);
        assertCenter(5.0, 2.5, camera);

        camera.getBounds().set(0.0, 0.0, 100.0, 10.0);
        camera.setPosition(-7.0, 30.0);
        step(camera);
        assertCenter(10.0, 5.0, camera);

        camera.getBounds().set(-3.0, -1.0, 17.0, 14.0);
        camera.setPosition(40.0, 40.0);
        step(camera);
        assertCenter(7.0, 6.5, camera);

        camera.getBounds().set(4.0, -2.0, 4.0, -2.0);
        step(camera);
        assertCenter(4.0, -2.0, camera);

        camera.getZoom().set(CameraZoom.DEFAULT_MIN);
        camera.getBounds().set(0.0, 0.0, 70.0, 100.0);
        step(camera);
        assertCenter(35.0, halfHeight(CameraZoom.DEFAULT_MIN), camera);
    }

    /**
     * The bounds apply at the next update, not at the call; a translation is exact until then, and the frames of that
     * step show the move from the translated position to the clamped one.
     */
    @Test
    void testClampAtUpdate()
    {
        final Camera camera = new Camera(320, 240, VIEW_WIDTH);
        camera.setPosition(-30.0, 5.0);
        camera.getBounds().set(MIN_X, MIN_Y, MAX_X, MAX_Y);

        assertCenter(-30.0, 5.0, camera);

        camera.capture();
        camera.translate(-10.0, 0.0);
        assertCenter(-40.0, 5.0, camera);

        camera.update(STEP);
        assertCenter(halfWidth(1.0), halfHeight(1.0), camera);
        assertEquals(-40.0, CameraSamples.area(camera, 0.0).x(), EXACT);
        assertInside(camera, 1.0);
    }

    /**
     * A change of the view size, by the zoom, the frame size or the view width, is clamped at the next update.
     */
    @Test
    void testViewSizeChange()
    {
        final Camera camera = create();
        camera.setPosition(halfWidth(2.0), halfHeight(2.0));
        camera.getZoom().set(2.0);
        step(camera);
        assertCenter(halfWidth(2.0), halfHeight(2.0), camera);

        camera.getZoom().set(1.0);
        step(camera);
        assertCenter(halfWidth(1.0), halfHeight(1.0), camera);

        camera.setViewWidth(40.0);
        step(camera);
        assertCenter(20.0, 15.0, camera);

        camera.setFrameSize(320, 320);
        step(camera);
        assertCenter(20.0, 20.0, camera);
    }

    /**
     * While following a target beyond an edge with smoothing, the camera moves smoothly as without bounds until the
     * view reaches the edge, then stays there; frames never show outside the bounds.
     */
    @Test
    void testClampWhileFollowingAndSmoothing()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(HERO, 200.0, 25.0);
        final Camera camera = create();
        camera.setPosition(50.0, 25.0);
        camera.getFollow().setLookup(lookup);
        camera.getFollow().setTimeConstant(0.25);
        camera.getFollow().start(HERO);
        final double factor = -StrictMath.expm1(-STEP / 0.25);

        step(camera);
        assertCenter(50.0 + 150.0 * factor, 25.0, camera);

        for (int i = 0; i < 120; i++)
        {
            step(camera);
            assertInside(camera, 0.5);
            assertInside(camera, 1.0);
        }
        assertCenter(MAX_X - halfWidth(1.0), 25.0, camera);
        assertTrue(camera.getFollow().isActive());

        lookup.place(HERO, 50.0, 25.0);
        final double from = camera.getX();
        step(camera);
        assertEquals(from + (50.0 - from) * factor, camera.getX(), EXACT);
    }

    /**
     * During a zoom animation the clamp uses the zoom of each step: zooming out from a corner, each step keeps the view
     * on the corner, and the frames between steps show nothing outside the bounds; at the end the view is as wide as
     * the bounds and centered on them. An anchored zoom drifts where the bounds push the center.
     */
    @Test
    void testClampDuringZoomAnimation()
    {
        final Camera camera = new Camera(320, 240, VIEW_WIDTH);
        camera.getBounds().set(0.0, 0.0, 40.0, 30.0);
        camera.setPosition(halfWidth(1.0), halfHeight(1.0));
        camera.getZoom().animate(0.5, 0.5, Easing.LINEAR);

        while (camera.getZoom().isRunning())
        {
            step(camera);
            assertCenter(halfWidth(camera.getZoom().getValue()), halfHeight(camera.getZoom().getValue()), camera);
        }
        assertEquals(0.5, camera.getZoom().getValue(), EXACT);
        assertCenter(20.0, 15.0, camera);

        camera.getZoom().set(1.0);
        camera.setPosition(0.0, 0.0);
        step(camera);
        assertCenter(halfWidth(1.0), halfHeight(1.0), camera);
        camera.getZoom().animate(0.5, 0.5, Easing.SMOOTHSTEP, 2.0, 2.0);
        while (camera.getZoom().isRunning())
        {
            step(camera);
            assertCenter(halfWidth(camera.getZoom().getValue()), halfHeight(camera.getZoom().getValue()), camera);
        }
        assertCenter(20.0, 15.0, camera);
    }

    /**
     * Zooming in from the middle with bounds larger than the view keeps every frame inside the bounds, at each
     * {@code alpha}.
     */
    @Test
    void testFramesInsideWhileZooming()
    {
        final Camera camera = create();
        camera.setPosition(10.0, 7.5);
        camera.getZoom().animate(3.0, 0.5, Easing.QUAD_OUT, 0.0, 0.0);
        while (camera.getZoom().isRunning())
        {
            step(camera);
            for (int i = 0; i <= 4; i++)
            {
                assertInside(camera, i * 0.25);
            }
        }
        assertEquals(halfWidth(3.0), camera.getX(), TOLERANCE);
        assertEquals(halfHeight(3.0), camera.getY(), TOLERANCE);
    }

    /**
     * A snap, by call or by the snap distance, lands on the clamped position without sweep.
     */
    @Test
    void testSnapClamped()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(HERO, 500.0, -500.0);
        final Camera camera = create();
        camera.setPosition(50.0, 25.0);
        camera.getFollow().setLookup(lookup);
        camera.getFollow().setTimeConstant(0.5);
        camera.getFollow().start(HERO);

        camera.capture();
        camera.snap();
        assertCenter(MAX_X - halfWidth(1.0), MIN_Y + halfHeight(1.0), camera);
        assertEquals(CameraSamples.area(camera, 0.0), CameraSamples.area(camera, 1.0));

        lookup.place(HERO, -500.0, 500.0);
        camera.getFollow().setSnapDistance(30.0);
        step(camera);
        assertCenter(MIN_X + halfWidth(1.0), MAX_Y - halfHeight(1.0), camera);
        assertEquals(CameraSamples.area(camera, 0.0), CameraSamples.area(camera, 1.0));
    }

    /**
     * The shake is applied after the clamp: the frames may show outside the bounds, the position never does, and
     * picking ignores the shake.
     */
    @Test
    void testShakeOutsideBounds()
    {
        final Camera camera = create();
        camera.setPosition(-10.0, -10.0);
        camera.getShake().start(1.0, 10.0, 0.5);
        boolean outside = false;
        while (camera.getShake().isRunning())
        {
            step(camera);
            assertCenter(halfWidth(1.0), halfHeight(1.0), camera);
            assertInside(camera, 1.0);
            final Area shaken = CameraSamples.area(camera, 1.0);
            outside |= shaken.x() < MIN_X || shaken.y() < MIN_Y;
        }
        assertTrue(outside);
    }

    /**
     * Every refusal: an edge not finite, a lowest edge above its highest edge; the bounds are left unchanged.
     */
    @Test
    void testRefusals()
    {
        final Camera camera = create();
        final CameraBounds bounds = camera.getBounds();

        assertThrows(IllegalArgumentException.class, () -> bounds.set(Double.NaN, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> bounds.set(0.0, Double.NEGATIVE_INFINITY, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> bounds.set(0.0, 0.0, Double.POSITIVE_INFINITY, 1.0));
        assertThrows(IllegalArgumentException.class, () -> bounds.set(0.0, 0.0, 1.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> bounds.set(2.0, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> bounds.set(0.0, 2.0, 1.0, 1.0));

        assertTrue(bounds.isSet());
        assertEquals(MIN_X, bounds.getMinX(), EXACT);
        assertEquals(MIN_Y, bounds.getMinY(), EXACT);
        assertEquals(MAX_X, bounds.getMaxX(), EXACT);
        assertEquals(MAX_Y, bounds.getMaxY(), EXACT);
    }

    /**
     * Bounds wider than the {@code double} range of their size still center the view without overflow.
     */
    @Test
    void testHugeBounds()
    {
        final Camera camera = new Camera(320, 240, VIEW_WIDTH);
        camera.getBounds().set(-Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE);
        camera.setPosition(3.0, -4.0);
        step(camera);
        assertCenter(3.0, -4.0, camera);

        camera.getBounds().set(Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE);
        step(camera);
        assertCenter(Double.MAX_VALUE, Double.MAX_VALUE, camera);
    }
}
