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
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link CameraView}: the values of a frame and its conversions both ways, with the shake for what a frame shows
 * and without it for picking, the values kept until the next sample, and every refusal (REQ-CAM-001, REQ-CAM-007,
 * REQ-CAM-009, ADR-0014, ADR-0029, ADR-0034, ADR-0484).
 */
final class CameraViewTest
{
    /** Tolerance of a round trip. */
    private static final double TOLERANCE = 1e-9;

    /** The camera, moved, zoomed and shaken between two steps. */
    private final Camera camera = new Camera(320, 180, 20.0);
    /** The reader. */
    private final CameraView view = new CameraView();

    /**
     * Creates the test.
     */
    CameraViewTest()
    {
        super();
    }

    /**
     * Creates a reader of the current state of a camera at rest, of a frame of 320 by 240 pixels.
     *
     * @param scale The scale, in pixels per meter.
     * @param x The horizontal coordinate of the center, in meters.
     * @param y The vertical coordinate of the center, in meters.
     * @return The reader.
     */
    private static CameraView still(double scale, double x, double y)
    {
        final Camera still = new Camera(320, 240, 320.0 / scale);
        still.setPosition(x, y);
        return CameraSamples.view(still, 1.0);
    }

    /**
     * Moves the camera between two steps, zooming and shaking.
     */
    @BeforeEach
    void move()
    {
        camera.setPosition(3.25, -1.5);
        camera.getShake().start(0.7, 15.0, 2.0);
        camera.getZoom().animate(2.0, 0.5);
        camera.update(0.1);
        camera.capture();
        camera.translate(1.3, 0.4);
        camera.update(0.1);
    }

    /**
     * World to screen follows {@code screenX = x * scale + offsetX} and {@code screenY = offsetY - y * scale}: the
     * world origin is at the offset and Y grows down on the screen; screen to world is the inverse.
     */
    @Test
    void testConversions()
    {
        final CameraView still = still(16.0, 9.5, 5.0);

        assertEquals(16.0, still.getScale());
        assertEquals(8.0, still.getOffsetX());
        assertEquals(200.0, still.getOffsetY());
        assertEquals(8.0, still.toScreenX(0.0));
        assertEquals(200.0, still.toScreenY(0.0));
        assertEquals(8.0 + 2.5 * 16.0, still.toScreenX(2.5));
        assertEquals(200.0 - 2.5 * 16.0, still.toScreenY(2.5));
        assertEquals(8.0 - 16.0, still.toScreenX(-1.0));
        assertEquals(200.0 + 16.0, still.toScreenY(-1.0));
        assertEquals(-0.5, still.toWorldX(0.0));
        assertEquals(12.5, still.toWorldY(0.0));
        assertEquals(0.0, still.toWorldX(8.0));
        assertEquals(0.0, still.toWorldY(200.0));
        assertEquals(2.5, still.toWorldX(48.0));
        assertEquals(2.5, still.toWorldY(160.0));
    }

    /**
     * World to screen then screen to world gives the point back, and the other way too, within the rounding of
     * {@code double}.
     *
     * @param scale The scale.
     * @param centerX The horizontal coordinate of the center.
     * @param centerY The vertical coordinate of the center.
     * @param x The world point horizontal coordinate.
     * @param y The world point vertical coordinate.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "16, 0, 0, 3.25, -7.5", "32, 10, 5, 10, 5", "4, 80, 160, -1000.125, 2048", "0.3, 13.7, -42.1, 0.1, -0.7",
        "64.5, -1234.567, 89.01, 1.0E6, -1.0E6", "1.0E-3, 1.0E3, -1.0E3, 33.3, 66.6"
    })
    void testRoundTrip(double scale, double centerX, double centerY, double x, double y)
    {
        final CameraView still = still(scale, centerX, centerY);
        final double tolerance = TOLERANCE * Math.max(1.0, Math.max(Math.abs(x), Math.abs(y)));

        final double screenX = still.toScreenX(x);
        final double screenY = still.toScreenY(y);

        assertEquals(x, still.toWorldX(screenX), tolerance);
        assertEquals(y, still.toWorldY(screenY), tolerance);
        assertEquals(screenX, still.toScreenX(still.toWorldX(screenX)), tolerance * scale);
        assertEquals(screenY, still.toScreenY(still.toWorldY(screenY)), tolerance * scale);
    }

    /**
     * A frame of a moving, zooming and shaking camera: the offsets, the area and the pixel rectangle are those of the
     * same center and the same scale, and the conversions go through them.
     *
     * @param alpha The presentation factor.
     */
    @ParameterizedTest
    @ValueSource(doubles = {0.0, 0.25, 0.3, 0.5, 0.75, 1.0})
    void testFrame(double alpha)
    {
        view.sample(camera, alpha);
        final double scale = view.getScale();
        final double centerX = camera.getFrameCenterX(alpha) + camera.getShake().getOffsetX(alpha);
        final double centerY = camera.getFrameCenterY(alpha) + camera.getShake().getOffsetY(alpha);

        assertEquals(camera.getFrameScale(alpha), scale);
        assertEquals(160.0 - centerX * scale, view.getOffsetX());
        assertEquals(90.0 + centerY * scale, view.getOffsetY());
        assertEquals(320.0 / scale, view.getWidth());
        assertEquals(180.0 / scale, view.getHeight());
        assertEquals(centerX - view.getWidth() / 2.0, view.getLeft());
        assertEquals(centerY - view.getHeight() / 2.0, view.getBottom());
        assertEquals((int) Math.floor(centerX * scale - 160.0), view.getPixelX());
        assertEquals((int) Math.floor(centerY * scale - 90.0), view.getPixelY());
        assertEquals(0.0, view.toScreenX(view.getLeft()), TOLERANCE);
        assertEquals(180.0, view.toScreenY(view.getBottom()), TOLERANCE);
        assertEquals(41.0, view.toScreenX(view.toWorldX(41.0)), TOLERANCE);
        assertEquals(97.0, view.toScreenY(view.toWorldY(97.0)), TOLERANCE);
    }

    /**
     * The conversions of picking ignore the shake.
     *
     * @param alpha The presentation factor.
     */
    @ParameterizedTest
    @ValueSource(doubles = {0.0, 0.3, 1.0})
    void testPicking(double alpha)
    {
        view.sample(camera, alpha);
        final double centerX = camera.getFrameCenterX(alpha);
        final double centerY = camera.getFrameCenterY(alpha);

        assertEquals(160.0 - centerX * view.getScale(), view.getPickingOffsetX());
        assertEquals(90.0 + centerY * view.getScale(), view.getPickingOffsetY());
        assertEquals(centerX, view.toPickingX(160.0), TOLERANCE);
        assertEquals(centerY, view.toPickingY(90.0), TOLERANCE);
        assertNotEquals(view.toWorldX(41.0), view.toPickingX(41.0));
        assertNotEquals(view.toWorldY(41.0), view.toPickingY(41.0));
    }

    /**
     * Without a shake, picking gives the point the frame shows.
     */
    @Test
    void testPickingStill()
    {
        final CameraView still = still(16.0, 5.0, 2.0);

        assertEquals(5.0, still.toPickingX(160.0));
        assertEquals(2.0, still.toPickingY(120.0));
        assertEquals(still.toWorldX(12.0), still.toPickingX(12.0));
        assertEquals(still.toWorldY(12.0), still.toPickingY(12.0));
    }

    /**
     * The values stay those of the sample while the camera changes; the next sample, of the same camera or of another
     * one, replaces them all.
     */
    @Test
    void testSampleReplaced()
    {
        view.sample(camera, 1.0);
        final double offset = view.getOffsetX();
        final double scale = view.getScale();

        camera.translate(5.0, 0.0);
        camera.getZoom().set(4.0);
        camera.setFrameSize(640, 360);

        assertEquals(offset, view.getOffsetX());
        assertEquals(scale, view.getScale());

        view.sample(camera, 1.0);

        assertNotEquals(offset, view.getOffsetX());
        assertEquals(128.0, view.getScale());

        view.sample(new Camera(320, 180, 20.0), 0.0);

        assertEquals(16.0, view.getScale());
        assertEquals(160.0, view.getOffsetX());
        assertEquals(-160, view.getPixelX());
    }

    /**
     * Every read before the first sample is refused.
     */
    @Test
    void testNotSampled()
    {
        final List<Executable> reads = List.of(view::getScale,
                                               view::getOffsetX,
                                               view::getOffsetY,
                                               view::getPickingOffsetX,
                                               view::getPickingOffsetY,
                                               view::getLeft,
                                               view::getBottom,
                                               view::getWidth,
                                               view::getHeight,
                                               view::getPixelX,
                                               view::getPixelY,
                                               () -> view.toScreenX(1.0),
                                               () -> view.toScreenY(1.0),
                                               () -> view.toWorldX(1.0),
                                               () -> view.toWorldY(1.0),
                                               () -> view.toPickingX(1.0),
                                               () -> view.toPickingY(1.0));
        for (final Executable read : reads)
        {
            final IllegalStateException error = assertThrows(IllegalStateException.class, read);

            assertEquals("Camera view not sampled", error.getMessage());
        }
    }

    /**
     * A missing camera is refused, and the reader stays without values.
     */
    @Test
    void testRefusedCamera()
    {
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> view.sample(null, 0.5));

        assertEquals("Camera must not be null", error.getMessage());
        assertThrows(IllegalStateException.class, view::getScale);
    }

    /**
     * An {@code alpha} outside [0, 1] is refused, and the values of the previous sample are kept.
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
        view.sample(camera, 0.5);
        final double offset = view.getOffsetX();
        camera.translate(1.0, 0.0);

        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> view.sample(camera, alpha));

        assertEquals("Alpha must be in [0, 1]: " + alpha, error.getMessage());
        assertEquals(offset, view.getOffsetX());
    }

    /**
     * A view that overflows {@code double} is refused, and the values of the previous sample are kept: a scale or a
     * size out of range, an offset beyond the largest value.
     *
     * @param frame The size of the frame, in pixels.
     * @param viewWidth The width of the view, in meters.
     * @param x The horizontal coordinate of the center, in meters.
     * @param y The vertical coordinate of the center, in meters.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1, 4.9E-324, 0, 0, View scale must be finite and positive: Infinity",
        "320, 20, 1.7E308, 0, View offset must be finite: Infinity",
        "320, 20, 0, -1.7E308, View offset must be finite: 0.0"
    })
    void testRefusedOverflow(int frame, double viewWidth, double x, double y, String message)
    {
        view.sample(camera, 0.5);
        final double offset = view.getOffsetX();
        final Camera far = new Camera(frame, frame, viewWidth);
        far.setPosition(x, y);
        far.capture();

        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> view.sample(far, 1.0));

        assertEquals(message, error.getMessage().substring(0, message.length()));
        assertEquals(offset, view.getOffsetX());
    }
}
