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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test the conversions of {@link CameraView}: the bits of {@link ViewTransform}, with the shake for what a frame shows
 * and without it for picking (REQ-CAM-007, ADR-0461).
 */
final class CameraViewTest
{
    /** Tolerance of a round trip. */
    private static final double TOLERANCE = 1e-9;

    /** The camera, moved, zoomed and shaken between two steps. */
    private final Camera camera = new Camera(320, 180, 20.0);
    /** Its view. */
    private final CameraView view = camera.getView();

    /**
     * Creates the test.
     */
    CameraViewTest()
    {
        super();
    }

    /**
     * Moves the camera between two steps, zooming and shaking.
     */
    @BeforeEach
    void move()
    {
        camera.setPosition(3.25, -1.5);
        camera.shake(0.7, 15.0, 2.0);
        camera.zoomTo(2.0, 0.5);
        camera.update(0.1);
        camera.capture();
        camera.translate(1.3, 0.4);
        camera.update(0.1);
    }

    /**
     * The conversions of a frame are those of its view transform, to the bit.
     *
     * @param alpha The presentation factor.
     */
    @ParameterizedTest
    @ValueSource(doubles = {0.0, 0.3, 1.0})
    void testScreen(double alpha)
    {
        final ViewTransform transform = camera.getViewTransform(alpha);

        assertEquals(transform.toScreenX(4.7), view.toScreenX(4.7, alpha));
        assertEquals(transform.toScreenY(-2.1), view.toScreenY(-2.1, alpha));
        assertEquals(transform.toWorldX(41.0), view.toWorldX(41.0, alpha));
        assertEquals(transform.toWorldY(97.0), view.toWorldY(97.0, alpha));
        assertEquals(41.0, view.toScreenX(view.toWorldX(41.0, alpha), alpha), TOLERANCE);
        assertEquals(97.0, view.toScreenY(view.toWorldY(97.0, alpha), alpha), TOLERANCE);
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
        final ViewTransform transform = camera.getViewTransform(alpha, false);

        assertEquals(transform.toWorldX(41.0), view.toPickingX(41.0, alpha));
        assertEquals(transform.toWorldY(97.0), view.toPickingY(97.0, alpha));
        assertNotEquals(view.toWorldX(41.0, alpha), view.toPickingX(41.0, alpha));
    }

    /**
     * Without a shake, picking gives the point the frame shows.
     */
    @Test
    void testPickingStill()
    {
        final Camera still = new Camera(320, 180, 20.0);
        still.setPosition(5.0, 2.0);

        assertEquals(5.0, still.getView().toPickingX(160.0, 1.0));
        assertEquals(2.0, still.getView().toPickingY(90.0, 1.0));
        assertEquals(still.getView().toWorldX(12.0, 0.5), still.getView().toPickingX(12.0, 0.5));
        assertEquals(still.getView().toWorldY(12.0, 0.5), still.getView().toPickingY(12.0, 0.5));
    }

    /**
     * A presentation factor outside [0, 1] is refused.
     */
    @Test
    void testAlpha()
    {
        assertThrows(IllegalArgumentException.class, () -> view.toScreenX(0.0, -0.1));
        assertThrows(IllegalArgumentException.class, () -> view.toScreenY(0.0, 1.1));
        assertThrows(IllegalArgumentException.class, () -> view.toWorldX(0.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> view.toWorldY(0.0, 1.1));
        assertThrows(IllegalArgumentException.class, () -> view.toPickingX(0.0, -0.1));
        assertThrows(IllegalArgumentException.class, () -> view.toPickingY(0.0, 1.1));
    }
}
