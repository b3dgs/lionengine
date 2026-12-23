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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.b3dgs.lionengine.Easing;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test the animated zoom of {@link Camera}: the curves over a duration, the same end at several step rates, the zoom
 * interpolated with {@code alpha}, the immediate requests, the anchor keeping its pixel, the anchor ignored while
 * following, the replacement of a running animation, the clamp of the target and every refusal (REQ-CAM-002,
 * REQ-CAM-008, ADR-0029, ADR-0034, ADR-0093).
 */
final class CameraZoomTest
{
    /** Tolerance of the zoom values compared with their closed form. */
    private static final double TOLERANCE = 1.0E-12;
    /** Tolerance of the screen points of an anchor, in pixels. */
    private static final double PIXEL_TOLERANCE = 1.0E-9;
    /** Step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Key of the followed object. */
    private static final long HERO = 3L;

    /**
     * Creates the test.
     */
    CameraZoomTest()
    {
        super();
    }

    /**
     * Creates the camera of the tests, 320 by 240 pixels for 20 m, at 16 pixels per meter.
     *
     * @return The camera.
     */
    private static Camera create()
    {
        return new Camera(320, 240, 20.0);
    }

    /**
     * Runs update steps, each after a capture.
     *
     * @param camera The camera.
     * @param steps The number of steps.
     * @param stepSeconds The step, in seconds.
     */
    private static void run(Camera camera, int steps, double stepSeconds)
    {
        for (int i = 0; i < steps; i++)
        {
            camera.capture();
            camera.update(stepSeconds);
        }
    }

    /**
     * Asserts that a world point is at a screen point in the frames at {@code alpha} 0, 0.25, 0.5, 0.75 and 1.
     *
     * @param camera The camera.
     * @param x The horizontal coordinate of the world point, in meters.
     * @param y The vertical coordinate of the world point, in meters.
     * @param screenX The expected horizontal screen coordinate, in pixels.
     * @param screenY The expected vertical screen coordinate, in pixels.
     */
    private static void assertPixel(Camera camera, double x, double y, double screenX, double screenY)
    {
        for (final double alpha : new double[]
        {
            0.0, 0.25, 0.5, 0.75, 1.0
        })
        {
            final ViewTransform transform = camera.getViewTransform(alpha);

            assertEquals(screenX, transform.toScreenX(x), PIXEL_TOLERANCE, () -> "alpha " + alpha);
            assertEquals(screenY, transform.toScreenY(y), PIXEL_TOLERANCE, () -> "alpha " + alpha);
        }
    }

    /**
     * Asserts that a zoom request is refused with a message and that the camera is unchanged, the animation included.
     *
     * @param camera The camera.
     * @param call The call.
     * @param message The expected message.
     */
    private static void assertRefused(Camera camera, Runnable call, String message)
    {
        final double x = camera.getX();
        final double y = camera.getY();
        final double zoom = camera.getZoom();
        final boolean zooming = camera.isZooming();
        final double target = camera.getZoomTarget();
        final int pixelX = camera.getPixelX(0.5);
        final int pixelY = camera.getPixelY(0.5);

        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class, call::run);

        assertEquals(message, error.getMessage());
        assertEquals(x, camera.getX());
        assertEquals(y, camera.getY());
        assertEquals(zoom, camera.getZoom());
        assertEquals(zooming, camera.isZooming());
        assertEquals(target, camera.getZoomTarget());
        assertEquals(pixelX, camera.getPixelX(0.5));
        assertEquals(pixelY, camera.getPixelY(0.5));
    }

    /**
     * The default curve, smoothstep: a zoom from 1 to 2 over one second is at 1.5 at half time and exactly 2 at the end,
     * where the animation stops; a request does not change the zoom before the next update.
     */
    @Test
    void testDefaultCurve()
    {
        final Camera camera = create();
        camera.zoomTo(2.0, 1.0);

        assertTrue(camera.isZooming());
        assertEquals(2.0, camera.getZoomTarget());
        assertEquals(1.0, camera.getZoom());

        run(camera, 15, STEP);

        assertEquals(1.0 + Easing.SMOOTHSTEP.apply(0.25), camera.getZoom(), TOLERANCE);

        run(camera, 15, STEP);

        assertEquals(1.5, camera.getZoom(), TOLERANCE);

        run(camera, 30, STEP);

        assertEquals(2.0, camera.getZoom());
        assertFalse(camera.isZooming());
        assertEquals(2.0, camera.getZoomTarget());

        run(camera, 1, STEP);

        assertEquals(2.0, camera.getZoom());
    }

    /**
     * Each curve, from 1 to 3 over one second at 30, 60 and 120 steps per second: the same zoom at half time, still
     * zooming one step before the end, exactly 3 on the step that reaches one second.
     *
     * @param curve The curve.
     */
    @ParameterizedTest
    @EnumSource(value = Easing.class, mode = EnumSource.Mode.EXCLUDE, names =
    {
        "BACK_OUT", "BOUNCE_OUT"
    })
    void testSameEndAtRates(Easing curve)
    {
        for (final int rate : new int[]
        {
            30, 60, 120
        })
        {
            final Camera camera = create();
            camera.zoomTo(3.0, 1.0, curve);

            run(camera, rate / 2, 1.0 / rate);

            assertEquals(1.0 + 2.0 * curve.apply(0.5), camera.getZoom(), TOLERANCE, () -> "rate " + rate);

            run(camera, rate / 2 - 1, 1.0 / rate);

            assertTrue(camera.isZooming(), () -> "rate " + rate);
            assertTrue(camera.getZoom() < 3.0, () -> "rate " + rate);

            run(camera, 1, 1.0 / rate);

            assertEquals(3.0, camera.getZoom(), () -> "rate " + rate);
            assertFalse(camera.isZooming(), () -> "rate " + rate);
        }
    }

    /**
     * Between two steps the frames show the zoom interpolated with {@code alpha}; the center stays the pivot; a step of
     * constant zoom shows the zoom whole.
     */
    @Test
    void testZoomInterpolated()
    {
        final Camera camera = create();
        camera.setPosition(2.0, 3.0);
        camera.capture();
        camera.zoomTo(2.0, 1.0, Easing.LINEAR);
        camera.update(0.5);

        assertEquals(1.5, camera.getZoom());
        assertEquals(24.0, camera.getPixelsPerMeter());
        assertEquals(new ViewTransform(16.0, 160.0 - 32.0, 120.0 + 48.0), camera.getViewTransform(0.0));
        assertEquals(new ViewTransform(20.0, 160.0 - 40.0, 120.0 + 60.0), camera.getViewTransform(0.5));
        assertEquals(new ViewTransform(24.0, 160.0 - 48.0, 120.0 + 72.0), camera.getViewTransform(1.0));
        assertEquals(new ViewRectangle(-6.0, -3.0, 16.0, 12.0), camera.getViewRectangle(0.5));
        assertEquals((int) Math.floor(2.0 * 20.0 - 160.0), camera.getPixelX(0.5));
        assertEquals((int) Math.floor(3.0 * 20.0 - 120.0), camera.getPixelY(0.5));

        camera.capture();

        assertEquals(camera.getViewTransform(1.0), camera.getViewTransform(0.0));
    }

    /**
     * A request of duration 0 and {@link Camera#setZoom(double)} apply at once, shown whole from the next frame,
     * clamped, without animation; {@link Camera#setZoom(double)} stops a running animation.
     */
    @Test
    void testImmediate()
    {
        final Camera camera = create();
        camera.capture();
        camera.zoomTo(2.0, 0.0);

        assertEquals(2.0, camera.getZoom());
        assertFalse(camera.isZooming());
        assertEquals(32.0, camera.getViewTransform(0.0).scale());
        assertEquals(32.0, camera.getViewTransform(1.0).scale());

        camera.zoomTo(9.0, 0.0, Easing.QUAD_IN);

        assertEquals(Camera.DEFAULT_ZOOM_MAX, camera.getZoom());

        camera.zoomTo(1.0, 1.0);
        run(camera, 6, STEP);

        assertTrue(camera.isZooming());

        camera.setZoom(0.5);

        assertFalse(camera.isZooming());
        assertEquals(0.5, camera.getZoomTarget());
        assertEquals(8.0, camera.getViewTransform(0.0).scale());

        run(camera, 60, STEP);

        assertEquals(0.5, camera.getZoom());
    }

    /**
     * An animation towards an anchor keeps the anchor on its pixel in every step and in every frame between, and ends
     * with the center at {@code anchor + (center - anchor) * startZoom / endZoom}.
     *
     * @param curve The curve.
     */
    @ParameterizedTest
    @EnumSource(value = Easing.class, mode = EnumSource.Mode.EXCLUDE, names =
    {
        "BACK_OUT", "BOUNCE_OUT"
    })
    void testAnchorKeepsPixel(Easing curve)
    {
        final Camera camera = create();
        camera.zoomTo(4.0, 0.5, curve, 5.0, 2.0);
        for (int i = 0; i < 30; i++)
        {
            camera.capture();
            camera.update(STEP);

            assertPixel(camera, 5.0, 2.0, 240.0, 88.0);
        }

        assertFalse(camera.isZooming());
        assertEquals(4.0, camera.getZoom());
        assertEquals(3.75, camera.getX(), TOLERANCE);
        assertEquals(1.5, camera.getY(), TOLERANCE);
    }

    /**
     * An immediate request towards an anchor moves the center of the step start too: the anchor keeps its pixel in
     * every frame of a step in which the camera moved.
     */
    @Test
    void testImmediateAnchor()
    {
        final Camera camera = create();
        camera.capture();
        camera.setPosition(4.0, 0.0);
        final ViewTransform before = camera.getViewTransform(0.5);

        camera.zoomTo(2.0, 0.0, Easing.LINEAR, 8.0, 0.0);

        assertEquals(6.0, camera.getX());
        assertEquals(2.0, camera.getZoom());
        for (final double alpha : new double[]
        {
            0.0, 0.5, 1.0
        })
        {
            final double expected = (8.0 - 4.0 * alpha) * 16.0 + 160.0;

            assertEquals(expected, camera.getViewTransform(alpha).toScreenX(8.0), PIXEL_TOLERANCE);
        }
        assertNotEquals(before, camera.getViewTransform(0.5));
    }

    /**
     * While the camera follows, the anchor is ignored and the zoom pivots on the center, which stays on the target;
     * once the follow stops (the target removed), the next steps pivot on the anchor.
     */
    @Test
    void testAnchorIgnoredWhileFollowing()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(HERO, 1.0, 1.0);
        final Camera camera = create();
        camera.getFollow().setLookup(lookup);
        camera.getFollow().start(HERO);
        camera.zoomTo(3.0, 1.0, Easing.LINEAR, 10.0, 10.0);
        for (int i = 0; i < 30; i++)
        {
            camera.capture();
            camera.update(STEP);

            assertEquals(1.0, camera.getX());
            assertEquals(1.0, camera.getY());
        }

        assertEquals(2.0, camera.getZoom(), TOLERANCE);

        lookup.remove(HERO);
        camera.capture();
        camera.update(STEP);

        assertFalse(camera.getFollow().isActive());
        final ViewTransform transform = camera.getViewTransform(1.0);
        final double screenX = transform.toScreenX(10.0);
        final double screenY = transform.toScreenY(10.0);
        assertNotEquals(1.0, camera.getX());
        for (int i = 0; i < 29; i++)
        {
            camera.capture();
            camera.update(STEP);

            assertPixel(camera, 10.0, 10.0, screenX, screenY);
        }
        assertEquals(3.0, camera.getZoom());
        assertFalse(camera.isZooming());
    }

    /**
     * An immediate request towards an anchor while the camera follows pivots on the center.
     */
    @Test
    void testImmediateAnchorIgnoredWhileFollowing()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(HERO, 1.0, 2.0);
        final Camera camera = create();
        camera.getFollow().setLookup(lookup);
        camera.getFollow().start(HERO);
        camera.snap();
        camera.zoomTo(2.0, 0.0, Easing.LINEAR, -7.0, 5.0);

        assertEquals(1.0, camera.getX());
        assertEquals(2.0, camera.getY());
        assertEquals(2.0, camera.getZoom());
    }

    /**
     * A new request replaces the running one and starts from the current zoom; a request with the center as pivot
     * replaces an anchored one.
     */
    @Test
    void testReplacement()
    {
        final Camera camera = create();
        camera.zoomTo(4.0, 1.0, Easing.LINEAR, 6.0, 0.0);
        run(camera, 30, STEP);

        assertEquals(2.5, camera.getZoom(), TOLERANCE);
        final double x = camera.getX();

        camera.zoomTo(1.0, 0.5, Easing.LINEAR);

        assertEquals(1.0, camera.getZoomTarget());

        run(camera, 15, STEP);

        assertEquals(1.75, camera.getZoom(), TOLERANCE);
        assertEquals(x, camera.getX());

        run(camera, 15, STEP);

        assertEquals(1.0, camera.getZoom());
        assertFalse(camera.isZooming());
    }

    /**
     * The target is clamped at the request; a new range during an animation clamps the zoom and the target, and the
     * animation continues from the clamped zoom over its remaining time, ending on the step of its first end.
     */
    @Test
    void testTargetClamped()
    {
        final Camera camera = create();
        camera.zoomTo(10.0, 1.0);

        assertEquals(Camera.DEFAULT_ZOOM_MAX, camera.getZoomTarget());

        camera.zoomTo(0.1, 1.0);

        assertEquals(Camera.DEFAULT_ZOOM_MIN, camera.getZoomTarget());

        camera.zoomTo(4.0, 1.0);
        run(camera, 30, STEP);
        camera.setZoomRange(0.5, 2.0);

        assertEquals(2.0, camera.getZoom());
        assertEquals(2.0, camera.getZoomTarget());
        assertEquals(camera.getViewTransform(1.0), camera.getViewTransform(0.0));

        run(camera, 29, STEP);

        assertEquals(2.0, camera.getZoom());
        assertTrue(camera.isZooming());

        run(camera, 1, STEP);

        assertEquals(2.0, camera.getZoom());
        assertFalse(camera.isZooming());
    }

    /**
     * A snap of the follow captures the position only: the zoom of the step start is kept, so an animated zoom stays
     * interpolated.
     */
    @Test
    void testSnapKeepsZoomInterpolation()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(HERO, 5.0, 0.0);
        final Camera camera = create();
        camera.getFollow().setLookup(lookup);
        camera.getFollow().start(HERO);
        camera.zoomTo(2.0, 1.0, Easing.LINEAR);
        camera.capture();
        camera.update(0.5);
        camera.snap();

        assertEquals(16.0, camera.getViewTransform(0.0).scale());
        assertEquals(24.0, camera.getViewTransform(1.0).scale());
        assertEquals(5.0, camera.getViewRectangle(0.0).x() + camera.getViewRectangle(0.0).width() * 0.5, TOLERANCE);
    }

    /**
     * A target that is not positive and finite is refused.
     *
     * @param target The target.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY
    })
    void testRefusedTarget(double target)
    {
        final Camera camera = create();
        camera.zoomTo(2.0, 1.0);
        run(camera, 3, STEP);

        assertRefused(camera, () -> camera.zoomTo(target, 1.0), "Zoom must be finite and positive: " + target);
        assertRefused(camera,
                      () -> camera.zoomTo(target, 1.0, Easing.LINEAR, 0.0, 0.0),
                      "Zoom must be finite and positive: " + target);
    }

    /**
     * The default curve is {@link Easing#SMOOTHSTEP} (ADR-0029, ADR-0034), and a curve that leaves the range of its
     * endpoints is refused, nothing changed (ADR-0194).
     *
     * @param curve The curve.
     */
    @ParameterizedTest
    @EnumSource(value = Easing.class, names =
    {
        "BACK_OUT", "BOUNCE_OUT"
    })
    void testRefusedOvershootingCurve(Easing curve)
    {
        assertEquals(Easing.SMOOTHSTEP, Camera.DEFAULT_ZOOM_CURVE);

        final Camera camera = create();
        final String message = "Zoom curve leaves the range of its endpoints: " + curve;

        assertRefused(camera, () -> camera.zoomTo(2.0, 1.0, curve), message);
        assertRefused(camera, () -> camera.zoomTo(2.0, 1.0, curve, 0.0, 0.0), message);
    }

    /**
     * A duration that is negative or not finite is refused.
     *
     * @param duration The duration.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -1.0, Double.NaN, Double.POSITIVE_INFINITY
    })
    void testRefusedDuration(double duration)
    {
        final Camera camera = create();

        assertRefused(camera,
                      () -> camera.zoomTo(2.0, duration),
                      "Zoom duration must be finite and not negative: " + duration);
    }

    /**
     * A {@code null} curve and an anchor that is not finite are refused.
     */
    @Test
    void testRefusedCurveAndAnchor()
    {
        final Camera camera = create();
        camera.zoomTo(3.0, 1.0, Easing.QUAD_OUT, 1.0, 1.0);
        run(camera, 2, STEP);

        assertRefused(camera, () -> camera.zoomTo(2.0, 1.0, null), "Zoom curve must not be null");
        assertRefused(camera,
                      () -> camera.zoomTo(2.0, 1.0, Easing.LINEAR, Double.NaN, 0.0),
                      "Zoom anchor must be finite: NaN, 0.0");
        assertRefused(camera,
                      () -> camera.zoomTo(2.0, 1.0, Easing.LINEAR, 0.0, Double.POSITIVE_INFINITY),
                      "Zoom anchor must be finite: 0.0, Infinity");
    }

    /**
     * An immediate request towards an anchor that would move the center, or the center of the step start, out of the
     * {@code double} range is refused; an animated one fails at the step.
     */
    @Test
    void testRefusedOverflow()
    {
        final Camera camera = create();
        camera.setZoom(Camera.DEFAULT_ZOOM_MAX);
        camera.setPosition(1.0E308, 0.0);
        camera.capture();

        assertRefused(camera,
                      () -> camera.zoomTo(Camera.DEFAULT_ZOOM_MIN, 0.0, Easing.LINEAR, -1.0E308, 0.0),
                      "Camera position must be finite: Infinity, 0.0");

        camera.setPosition(0.0, 0.0);
        camera.capture();
        camera.setPosition(1.0E308, 0.0);

        assertRefused(camera,
                      () -> camera.zoomTo(Camera.DEFAULT_ZOOM_MIN, 0.0, Easing.LINEAR, 0.0, 0.0),
                      "Camera position must be finite: Infinity, 0.0");

        camera.zoomTo(Camera.DEFAULT_ZOOM_MIN, 1.0, Easing.LINEAR, 0.0, 0.0);

        assertThrows(IllegalArgumentException.class, () -> camera.update(0.5));
        assertEquals(Camera.DEFAULT_ZOOM_MAX, camera.getZoom());
        assertEquals(1.0E308, camera.getX());
    }
}
