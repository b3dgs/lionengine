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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link Camera}: scale, view rectangle and view transform at several zoom and {@code alpha} values, absolute and
 * relative translation, the capture, the zoom clamp and its range, the pixel rectangle and every refusal (REQ-CAM-001,
 * REQ-CAM-003, REQ-CAM-007, REQ-CAM-008, REQ-CAM-009, ADR-0014, ADR-0029, ADR-0034, ADR-0091).
 */
final class CameraTest
{
    /** Width of the logical frame, in pixels. */
    private static final int FRAME_WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    private static final int FRAME_HEIGHT = 240;
    /** Width of the view at zoom 1, in meters: 16 pixels per meter. */
    private static final double VIEW_WIDTH = 20.0;

    /**
     * Creates the test.
     */
    CameraTest()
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
        return new Camera(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH);
    }

    /**
     * Asserts a view transform.
     *
     * @param scale The expected scale.
     * @param offsetX The expected horizontal offset.
     * @param offsetY The expected vertical offset.
     * @param transform The transform.
     */
    private static void assertTransform(double scale, double offsetX, double offsetY, ViewTransform transform)
    {
        assertEquals(new ViewTransform(scale, offsetX, offsetY), transform);
    }

    /**
     * Asserts that a call is refused with a message and that the camera is unchanged.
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
        final double scale = camera.getPixelsPerMeter();

        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class, call::run);

        assertEquals(message, error.getMessage());
        assertEquals(x, camera.getX());
        assertEquals(y, camera.getY());
        assertEquals(zoom, camera.getZoom());
        assertEquals(scale, camera.getPixelsPerMeter());
    }

    /**
     * A new camera is centered on the origin at zoom 1 in the default range, with the scale of ADR-0014: the frame
     * width divided by the view width.
     */
    @Test
    void testDefaults()
    {
        final Camera camera = create();

        assertEquals(FRAME_WIDTH, camera.getFrameWidth());
        assertEquals(FRAME_HEIGHT, camera.getFrameHeight());
        assertEquals(VIEW_WIDTH, camera.getViewWidth());
        assertEquals(0.0, camera.getX());
        assertEquals(0.0, camera.getY());
        assertEquals(Camera.DEFAULT_ZOOM, camera.getZoom());
        assertEquals(1.0, Camera.DEFAULT_ZOOM);
        assertEquals(0.25, Camera.DEFAULT_ZOOM_MIN);
        assertEquals(4.0, Camera.DEFAULT_ZOOM_MAX);
        assertEquals(Camera.DEFAULT_ZOOM_MIN, camera.getZoomMin());
        assertEquals(Camera.DEFAULT_ZOOM_MAX, camera.getZoomMax());
        assertEquals(16.0, camera.getPixelsPerMeter());
        assertTransform(16.0, 160.0, 120.0, camera.getViewTransform(0.0));
        assertEquals(new ViewRectangle(-10.0, -7.5, 20.0, 15.0), camera.getViewRectangle(0.0));
    }

    /**
     * The view transform and the view rectangle at the zoom range ends and between: the scale is multiplied by the
     * zoom, the rectangle divided by it, both centered on the position, whatever {@code alpha} once captured.
     *
     * @param zoom The zoom.
     * @param scale The expected scale.
     * @param offsetX The expected horizontal offset.
     * @param offsetY The expected vertical offset.
     * @param left The expected left edge.
     * @param bottom The expected bottom edge.
     * @param width The expected width.
     * @param height The expected height.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1, 16, 0, 200, 0, -2.5, 20, 15", "2, 32, -160, 280, 5, 1.25, 10, 7.5", "0.5, 8, 80, 160, -10, -10, 40, 30",
        "4, 64, -480, 440, 7.5, 3.125, 5, 3.75", "0.25, 4, 120, 140, -30, -25, 80, 60"
    })
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    void testViewAtZoom(double zoom,
                        double scale,
                        double offsetX,
                        double offsetY,
                        double left,
                        double bottom,
                        double width,
                        double height)
    {
        final Camera camera = create();
        camera.setPosition(10.0, 5.0);
        camera.capture();
        camera.setZoom(zoom);

        assertEquals(scale, camera.getPixelsPerMeter());
        for (final double alpha : new double[]
        {
            0.0, 0.5, 1.0
        })
        {
            assertTransform(scale, offsetX, offsetY, camera.getViewTransform(alpha));
            assertEquals(new ViewRectangle(left, bottom, width, height), camera.getViewRectangle(alpha));
        }
    }

    /**
     * Between a capture at the origin and a move to {@code (4, -2)}, the view shows
     * {@code previous + (current - previous) * alpha}.
     *
     * @param alpha The presentation factor.
     * @param offsetX The expected horizontal offset.
     * @param offsetY The expected vertical offset.
     * @param left The expected left edge.
     * @param bottom The expected bottom edge.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 160, 120, -10, -7.5", "0.25, 144, 112, -9, -8", "0.5, 128, 104, -8, -8.5", "0.75, 112, 96, -7, -9",
        "1, 96, 88, -6, -9.5"
    })
    void testInterpolation(double alpha, double offsetX, double offsetY, double left, double bottom)
    {
        final Camera camera = create();
        camera.capture();
        camera.setPosition(4.0, -2.0);

        assertTransform(16.0, offsetX, offsetY, camera.getViewTransform(alpha));
        assertEquals(new ViewRectangle(left, bottom, 20.0, 15.0), camera.getViewRectangle(alpha));
    }

    /**
     * The zoom, the frame size and the view width are not interpolated: a change shows at the next frame whatever
     * {@code alpha}.
     */
    @Test
    void testNotInterpolated()
    {
        final Camera camera = create();
        camera.capture();
        camera.setZoom(2.0);

        assertTransform(32.0, 160.0, 120.0, camera.getViewTransform(0.0));

        camera.setFrameSize(640, 360);
        camera.setViewWidth(40.0);

        assertTransform(32.0, 320.0, 180.0, camera.getViewTransform(0.0));
        assertEquals(new ViewRectangle(-10.0, -5.625, 20.0, 11.25), camera.getViewRectangle(0.0));
    }

    /**
     * A capture after a move makes it a cut: every {@code alpha} shows the new position.
     */
    @Test
    void testCaptureAfterTeleport()
    {
        final Camera camera = create();
        camera.capture();
        camera.setPosition(100.0, 50.0);
        camera.capture();

        assertTransform(16.0, 160.0 - 1600.0, 120.0 + 800.0, camera.getViewTransform(0.0));
        assertTransform(16.0, 160.0 - 1600.0, 120.0 + 800.0, camera.getViewTransform(0.5));
    }

    /**
     * Relative translations add up; an absolute translation replaces the position.
     */
    @Test
    void testTranslation()
    {
        final Camera camera = create();

        camera.translate(1.5, -2.0);
        camera.translate(-0.5, 0.25);

        assertEquals(1.0, camera.getX());
        assertEquals(-1.75, camera.getY());

        camera.setPosition(3.0, 4.0);

        assertEquals(3.0, camera.getX());
        assertEquals(4.0, camera.getY());

        camera.translate(0.0, 0.0);
        camera.translate(-3.0, -4.0);

        assertEquals(0.0, camera.getX());
        assertEquals(0.0, camera.getY());
    }

    /**
     * A position that is not finite is refused, given or reached by a translation, and the camera is unchanged.
     *
     * @param value The value.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testRefusedPosition(double value)
    {
        final Camera camera = create();
        camera.setPosition(1.0, 2.0);

        assertRefused(camera, () -> camera.setPosition(value, 0.0), "Camera position must be finite: " + value + ", 0.0");
        assertRefused(camera, () -> camera.setPosition(0.0, value), "Camera position must be finite: 0.0, " + value);
        assertRefused(camera, () -> camera.translate(value, 0.0), "Camera position must be finite: " + value + ", 2.0");
        assertRefused(camera, () -> camera.translate(0.0, value), "Camera position must be finite: 1.0, " + value);
    }

    /**
     * A translation that overflows {@code double} is refused and the camera is unchanged.
     */
    @Test
    void testRefusedOverflow()
    {
        final Camera camera = create();
        camera.setPosition(Double.MAX_VALUE, -Double.MAX_VALUE);

        assertRefused(camera,
                      () -> camera.translate(Double.MAX_VALUE, 0.0),
                      "Camera position must be finite: Infinity, " + -Double.MAX_VALUE);
        assertRefused(camera,
                      () -> camera.translate(0.0, -Double.MAX_VALUE),
                      "Camera position must be finite: " + Double.MAX_VALUE + ", -Infinity");
    }

    /**
     * The zoom is clamped to the default range; inside it, it is kept as given.
     *
     * @param zoom The requested zoom.
     * @param expected The expected zoom.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1, 1", "1.5, 1.5", "0.25, 0.25", "4, 4", "4.0000001, 4", "8, 4", "1.0E300, 4", "0.2499999, 0.25", "0.1, 0.25",
        "4.9E-324, 0.25"
    })
    void testZoomClamp(double zoom, double expected)
    {
        final Camera camera = create();

        camera.setZoom(zoom);

        assertEquals(expected, camera.getZoom());
        assertEquals(16.0 * expected, camera.getPixelsPerMeter());
    }

    /**
     * A zoom that is not positive and finite is refused, not clamped, and the camera is unchanged.
     *
     * @param zoom The zoom.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, -0.0, -1.0, -8.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testRefusedZoom(double zoom)
    {
        final Camera camera = create();
        camera.setZoom(2.0);

        assertRefused(camera, () -> camera.setZoom(zoom), "Zoom must be finite and positive: " + zoom);
    }

    /**
     * A new zoom range clamps the current zoom and the next requests; a range of one value fixes the zoom.
     */
    @Test
    void testZoomRange()
    {
        final Camera camera = create();
        camera.setZoom(4.0);

        camera.setZoomRange(0.5, 2.0);

        assertEquals(0.5, camera.getZoomMin());
        assertEquals(2.0, camera.getZoomMax());
        assertEquals(2.0, camera.getZoom());

        camera.setZoom(0.1);

        assertEquals(0.5, camera.getZoom());

        camera.setZoomRange(0.1, 10.0);

        assertEquals(0.5, camera.getZoom());

        camera.setZoom(10.0);

        assertEquals(10.0, camera.getZoom());

        camera.setZoomRange(1.0, 1.0);

        assertEquals(1.0, camera.getZoom());

        camera.setZoom(3.0);

        assertEquals(1.0, camera.getZoom());
    }

    /**
     * A zoom range with a bound that is not positive and finite, or with its bounds out of order, is refused and the
     * camera is unchanged.
     *
     * @param min The lowest zoom.
     * @param max The highest zoom.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 1", "-1, 1", "1, 0", "1, -1", "2, 1", "NaN, 1", "1, NaN", "Infinity, Infinity", "1, Infinity",
        "-Infinity, 1"
    })
    void testRefusedZoomRange(double min, double max)
    {
        final Camera camera = create();
        camera.setZoom(2.0);

        assertRefused(camera,
                      () -> camera.setZoomRange(min, max),
                      "Zoom range not positive, finite and ordered: " + min + ", " + max);
        assertEquals(Camera.DEFAULT_ZOOM_MIN, camera.getZoomMin());
        assertEquals(Camera.DEFAULT_ZOOM_MAX, camera.getZoomMax());
    }

    /**
     * The frame size and the view width set the scale; invalid values are refused and the camera is unchanged.
     */
    @Test
    void testFrameSizeAndViewWidth()
    {
        final Camera camera = create();

        camera.setFrameSize(640, 360);

        assertEquals(640, camera.getFrameWidth());
        assertEquals(360, camera.getFrameHeight());
        assertEquals(32.0, camera.getPixelsPerMeter());

        camera.setViewWidth(40.0);

        assertEquals(40.0, camera.getViewWidth());
        assertEquals(16.0, camera.getPixelsPerMeter());

        assertRefused(camera, () -> camera.setFrameSize(0, 360), "Frame size must be positive: 0 x 360");
        assertRefused(camera, () -> camera.setFrameSize(640, -1), "Frame size must be positive: 640 x -1");
        assertRefused(camera, () -> camera.setViewWidth(0.0), "View width must be finite and positive: 0.0");
        assertRefused(camera,
                      () -> camera.setViewWidth(Double.POSITIVE_INFINITY),
                      "View width must be finite and positive: Infinity");
        assertRefused(camera, () -> camera.setViewWidth(Double.NaN), "View width must be finite and positive: NaN");
        assertEquals(640, camera.getFrameWidth());
        assertEquals(360, camera.getFrameHeight());
        assertEquals(40.0, camera.getViewWidth());
    }

    /**
     * The constructor refuses a frame size below 1 and a view width that is not positive and finite.
     */
    @Test
    void testRefusedConstruction()
    {
        final IllegalArgumentException width = assertThrows(IllegalArgumentException.class,
                                                            () -> new Camera(0, 240, 20.0));
        final IllegalArgumentException height = assertThrows(IllegalArgumentException.class,
                                                             () -> new Camera(320, 0, 20.0));
        final IllegalArgumentException view = assertThrows(IllegalArgumentException.class,
                                                           () -> new Camera(320, 240, -20.0));
        final IllegalArgumentException nan = assertThrows(IllegalArgumentException.class,
                                                          () -> new Camera(320, 240, Double.NaN));

        assertEquals("Frame size must be positive: 0 x 240", width.getMessage());
        assertEquals("Frame size must be positive: 320 x 0", height.getMessage());
        assertEquals("View width must be finite and positive: -20.0", view.getMessage());
        assertEquals("View width must be finite and positive: NaN", nan.getMessage());
    }

    /**
     * An {@code alpha} outside [0, 1] is refused by every frame read.
     *
     * @param alpha The factor.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -0.1, -1.0E-300, 1.0000001, 2.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testRefusedAlpha(double alpha)
    {
        final Camera camera = create();
        final String message = "Alpha must be in [0, 1]: " + alpha;

        assertRefused(camera, () -> camera.getViewTransform(alpha), message);
        assertRefused(camera, () -> camera.getViewRectangle(alpha), message);
        assertRefused(camera, () -> camera.getPixelX(alpha), message);
        assertRefused(camera, () -> camera.getPixelY(alpha), message);
        final CameraView view = camera.getView();
        assertRefused(camera, () -> view.getScale(alpha), message);
        assertRefused(camera, () -> view.getOffsetX(alpha), message);
        assertRefused(camera, () -> view.getOffsetY(alpha), message);
        assertRefused(camera, () -> view.getPickingOffsetX(alpha), message);
        assertRefused(camera, () -> view.getPickingOffsetY(alpha), message);
        assertRefused(camera, () -> view.getLeft(alpha), message);
        assertRefused(camera, () -> view.getBottom(alpha), message);
        assertRefused(camera, () -> view.getWidth(alpha), message);
        assertRefused(camera, () -> view.getHeight(alpha), message);
    }

    /**
     * The primitive reads of {@link CameraView} give the components of the view transform and of the view rectangle bit for bit, with and
     * without the shake, while scrolling, zooming and shaking (ADR-0156).
     *
     * @param alpha The factor.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, 0.25, 0.5, 0.75, 1.0
    })
    void testPrimitiveReads(double alpha)
    {
        final Camera camera = create();
        camera.setPosition(2.0, 3.0);
        camera.shake(0.5, 30.0, 10.0);
        camera.update(1.0 / 60.0);
        camera.capture();
        camera.translate(1.5, -0.75);
        camera.setZoom(2.0);
        camera.update(1.0 / 60.0);
        final ViewTransform shaken = camera.getViewTransform(alpha, true);
        final ViewTransform steady = camera.getViewTransform(alpha, false);
        final ViewRectangle rectangle = camera.getViewRectangle(alpha);

        final CameraView view = camera.getView();

        assertTrue(camera.isShaking());
        assertSame(view, camera.getView());
        assertNotEquals(shaken, steady);
        assertEquals(shaken.scale(), view.getScale(alpha));
        assertEquals(shaken.offsetX(), view.getOffsetX(alpha));
        assertEquals(shaken.offsetY(), view.getOffsetY(alpha));
        assertEquals(steady.offsetX(), view.getPickingOffsetX(alpha));
        assertEquals(steady.offsetY(), view.getPickingOffsetY(alpha));
        assertEquals(rectangle.x(), view.getLeft(alpha));
        assertEquals(rectangle.y(), view.getBottom(alpha));
        assertEquals(rectangle.width(), view.getWidth(alpha));
        assertEquals(rectangle.height(), view.getHeight(alpha));
    }

    /**
     * The pixel rectangle is the view's left and bottom edges at the camera scale, rounded down, also for negative
     * values.
     *
     * @param x The center horizontal coordinate.
     * @param y The center vertical coordinate.
     * @param zoom The zoom.
     * @param pixelX The expected left edge.
     * @param pixelY The expected bottom edge.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "10, 5, 1, 0, -40", "10.03, 5, 1, 0, -40", "9.97, 5, 1, -1, -40", "10, 7.5, 1, 0, 0", "10, 7.53, 1, 0, 0",
        "10, 7.47, 1, 0, -1", "10, 7.5, 2, 160, 120", "0, 0, 1, -160, -120", "0, 0, 0.5, -160, -120",
        "100.5, 20.25, 1, 1448, 204"
    })
    void testPixelRectangle(double x, double y, double zoom, int pixelX, int pixelY)
    {
        final Camera camera = create();
        camera.setPosition(x, y);
        camera.capture();
        camera.setZoom(zoom);

        assertEquals(pixelX, camera.getPixelX(0.0));
        assertEquals(pixelY, camera.getPixelY(0.0));
    }

    /**
     * The pixel rectangle follows the interpolated position, and its left edge is the opposite of the horizontal offset
     * of the view transform, rounded down; its bottom edge is the vertical offset minus the frame height, rounded down.
     *
     * @param alpha The presentation factor.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, 0.125, 0.3, 0.5, 0.71, 0.999, 1.0
    })
    void testPixelRectangleMatchesTransform(double alpha)
    {
        final Camera camera = create();
        camera.setPosition(-3.3, 12.7);
        camera.capture();
        camera.setPosition(5.1, -0.9);
        final ViewTransform transform = camera.getViewTransform(alpha);

        assertEquals((int) Math.floor(-transform.offsetX()), camera.getPixelX(alpha));
        final int bottom = (int) Math.floor(transform.offsetY() - FRAME_HEIGHT);
        final int pixelY = camera.getPixelY(alpha);
        assertTrue(Math.abs(bottom - pixelY) <= 1, () -> bottom + " vs " + pixelY);
    }

    /**
     * The pixel rectangle of a position far outside the {@code int} range saturates; a transform that overflows
     * {@code double} is refused.
     */
    @Test
    void testPixelSaturationAndOverflow()
    {
        final Camera camera = create();
        camera.setPosition(1.0E300, -1.0E300);
        camera.capture();

        assertEquals(Integer.MAX_VALUE, camera.getPixelX(0.0));
        assertEquals(Integer.MIN_VALUE, camera.getPixelY(0.0));

        camera.setPosition(Double.MAX_VALUE, 0.0);
        camera.capture();

        assertThrows(IllegalArgumentException.class, () -> camera.getViewTransform(0.0));
    }

    /**
     * Reading the view does not change the camera (REQ-CAM-008): the same reads give the same values.
     */
    @Test
    void testReadsDoNotChangeState()
    {
        final Camera camera = create();
        camera.setPosition(2.0, 3.0);
        camera.capture();
        camera.translate(1.0, 1.0);
        camera.setZoom(2.0);
        final ViewTransform transform = camera.getViewTransform(0.5);
        final ViewRectangle rectangle = camera.getViewRectangle(0.5);
        final int pixelX = camera.getPixelX(0.5);
        final int pixelY = camera.getPixelY(0.5);

        for (int i = 0; i < 3; i++)
        {
            assertEquals(transform, camera.getViewTransform(0.5));
            assertEquals(rectangle, camera.getViewRectangle(0.5));
            assertEquals(pixelX, camera.getPixelX(0.5));
            assertEquals(pixelY, camera.getPixelY(0.5));
        }
        assertEquals(3.0, camera.getX());
        assertEquals(4.0, camera.getY());
        assertEquals(2.0, camera.getZoom());
    }
}
