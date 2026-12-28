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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.Easing;

/**
 * Test the rotation of a {@link Camera}: its angle, its interpolation and its animation, what a {@link CameraView}
 * shows of it, and the follow, the framing and the bounds of a camera that is turned (REQ-CAM-012, ADR-0557).
 */
final class CameraRotationTest
{
    /** Width of the frame, in pixels: 16 per meter. */
    private static final int WIDTH = 320;
    /** Height of the frame, in pixels. */
    private static final int HEIGHT = 160;
    /** Width of the view, in meters; its height is 10. */
    private static final double VIEW = 20.0;
    /** Comparison precision. */
    private static final double TOLERANCE = 1.0E-9;

    /** The camera. */
    private final Camera camera = new Camera(WIDTH, HEIGHT, VIEW);
    /** Its rotation. */
    private final CameraRotation rotation = camera.getRotation();
    /** The reader. */
    private final CameraView view = new CameraView();

    /**
     * Creates the test.
     */
    CameraRotationTest()
    {
        super();
    }

    /**
     * Samples the camera and returns the angle shown.
     *
     * @param alpha The presentation factor.
     * @return The angle, in degrees.
     */
    private double shown(double alpha)
    {
        view.sample(camera, alpha);
        return view.getRotation();
    }

    /**
     * Not turned at first; an angle set is shown whole, an angle turned to is interpolated, across a whole turn too.
     */
    @Test
    void testSetAndTurn()
    {
        assertSame(rotation, camera.getRotation());
        assertEquals(0.0, rotation.getValue());
        assertEquals(0.0, shown(0.5));

        rotation.set(350.0);
        assertEquals(350.0, shown(0.0));

        camera.capture();
        rotation.turn(20.0);
        assertEquals(370.0, rotation.getValue());
        assertEquals(350.0, shown(0.0));
        assertEquals(0.0, shown(0.5), TOLERANCE);
        assertEquals(10.0, shown(1.0), TOLERANCE);

        camera.capture();
        assertEquals(10.0, shown(0.0), TOLERANCE);
    }

    /**
     * The nearest angle of a direction is at most half a turn away, whatever the turns made before.
     *
     * @param from The angle.
     * @param direction The direction.
     * @param expected The nearest angle.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 90, 90", "0, 270, -90", "0, 180, 180", "0, -180, 180", "350, 10, 370", "10, 350, -10", "720, 0, 720",
        "725, -10, 710", "-90, 90, 90"
    })
    void testNearest(double from, double direction, double expected)
    {
        rotation.set(from);
        assertEquals(expected, rotation.getNearest(direction), TOLERANCE);

        camera.capture();
        rotation.turnTo(direction);
        assertEquals(expected, rotation.getValue(), TOLERANCE);
    }

    /**
     * An animation reaches its target exactly at its duration whatever the number of steps per second, along its curve,
     * and is replaced by a new request.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testAnimate(int rate)
    {
        rotation.animate(450.0, 2.0, Easing.LINEAR);
        assertTrue(rotation.isRunning());
        assertEquals(450.0, rotation.getTarget());
        for (int i = 0; i < rate; i++)
        {
            camera.capture();
            camera.update(1.0 / rate);
        }
        assertEquals(225.0, rotation.getValue(), TOLERANCE);
        for (int i = 0; i < rate; i++)
        {
            assertTrue(rotation.isRunning());
            camera.update(1.0 / rate);
        }
        assertFalse(rotation.isRunning());
        assertEquals(450.0, rotation.getValue());
        assertEquals(450.0, rotation.getTarget());

        rotation.animate(0.0, 1.0);
        camera.update(0.5);
        assertEquals(225.0, rotation.getValue(), TOLERANCE);
        rotation.turn(1.0);
        assertFalse(rotation.isRunning());
        rotation.animate(30.0, 0.0);
        assertFalse(rotation.isRunning());
        assertEquals(30.0, shown(0.0), TOLERANCE);
    }

    /**
     * An angle, a duration or a curve that is not valid is refused and changes nothing.
     */
    @Test
    void testRefusals()
    {
        rotation.set(15.0);

        assertThrows(IllegalArgumentException.class, () -> rotation.set(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> rotation.turn(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> rotation.turnTo(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> rotation.getNearest(Double.NEGATIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> rotation.animate(Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> rotation.animate(1.0, -1.0));
        assertThrows(IllegalArgumentException.class, () -> rotation.animate(1.0, 1.0, null));

        assertEquals(15.0, rotation.getValue());
        assertFalse(rotation.isRunning());
    }

    /**
     * A camera turned a quarter counter-clockwise shows what is at its right at the bottom of the frame and what is over
     * it at the right; the place of drawing does not change.
     */
    @Test
    void testQuarterView()
    {
        camera.setPosition(100.0, 50.0);
        rotation.set(90.0);
        view.sample(camera, 1.0);

        assertEquals(224.0, view.toScreenX(104.0));
        assertEquals(160.0, view.toScreenX(104.0, 50.0));
        assertEquals(144.0, view.toScreenY(104.0, 50.0));
        assertEquals(192.0, view.toScreenX(100.0, 52.0));
        assertEquals(80.0, view.toScreenY(100.0, 52.0));
        assertEquals(104.0, view.toWorldX(160.0, 144.0));
        assertEquals(50.0, view.toWorldY(160.0, 144.0));
        assertEquals(10.0, view.getWidth());
        assertEquals(20.0, view.getHeight());
        assertEquals(95.0, view.getLeft());
        assertEquals(40.0, view.getBottom());
        assertEquals(0, view.getMarginX());
        assertEquals(80, view.getMarginY());
        assertEquals(1440, view.getPixelX());
        assertEquals(720, view.getPixelY());
    }

    /**
     * At any angle, the conversions are the inverse of each other, the picking ignores the shake, and the corners of
     * the frame are inside the area shown and the margins.
     *
     * @param angle The angle, in degrees.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, 30.0, 45.0, 101.0, 180.0, 263.5, -20.0
    })
    void testConversions(double angle)
    {
        camera.setPosition(-7.0, 3.0);
        camera.getZoom().set(1.5);
        rotation.set(angle);
        camera.getShake().start(0.5, 20.0, 1.0);
        camera.update(0.1);
        view.sample(camera, 1.0);

        for (int corner = 0; corner < 4; corner++)
        {
            final double x = (corner & 1) * WIDTH;
            final double y = (corner >> 1) * HEIGHT;
            final double worldX = view.toWorldX(x, y);
            final double worldY = view.toWorldY(x, y);
            assertEquals(x, view.toScreenX(worldX, worldY), TOLERANCE);
            assertEquals(y, view.toScreenY(worldX, worldY), TOLERANCE);
            assertTrue(worldX >= view.getLeft() - TOLERANCE);
            assertTrue(worldX <= view.getLeft() + view.getWidth() + TOLERANCE);
            assertTrue(worldY >= view.getBottom() - TOLERANCE);
            assertTrue(worldY <= view.getBottom() + view.getHeight() + TOLERANCE);
            assertTrue(view.toScreenX(worldX) >= -view.getMarginX() - TOLERANCE);
            assertTrue(view.toScreenX(worldX) <= WIDTH + view.getMarginX() + TOLERANCE);
            assertTrue(view.toScreenY(worldY) >= -view.getMarginY() - TOLERANCE);
            assertTrue(view.toScreenY(worldY) <= HEIGHT + view.getMarginY() + TOLERANCE);
        }
        assertEquals(-7.0, view.toPickingX(WIDTH / 2.0, HEIGHT / 2.0), TOLERANCE);
        assertEquals(3.0, view.toPickingY(WIDTH / 2.0, HEIGHT / 2.0), TOLERANCE);
    }

    /**
     * A camera that is not turned, or turned by whole turns, gives the same values with both kinds of conversions, bit
     * for bit, and no margin.
     */
    @Test
    void testNotTurned()
    {
        camera.setPosition(0.1, 0.7);
        rotation.set(-720.0);
        view.sample(camera, 1.0);

        assertEquals(0.0, view.getRotation());
        assertEquals(view.toScreenX(3.3), view.toScreenX(3.3, 1.1));
        assertEquals(view.toScreenY(1.1), view.toScreenY(3.3, 1.1));
        assertEquals(view.toWorldX(17.3), view.toWorldX(17.3, 99.1));
        assertEquals(view.toWorldY(99.1), view.toWorldY(17.3, 99.1));
        assertEquals(view.toPickingX(17.3), view.toPickingX(17.3, 99.1));
        assertEquals(view.toPickingY(99.1), view.toPickingY(17.3, 99.1));
        assertEquals(0, view.getMarginX());
        assertEquals(0, view.getMarginY());
        assertEquals(VIEW, view.getWidth());
    }

    /**
     * The bounds hold the turned view: a view of 20 by 10 meters turned a quarter takes 10 by 20.
     */
    @Test
    void testBounds()
    {
        camera.getBounds().set(0.0, 0.0, 100.0, 100.0);
        rotation.set(90.0);
        camera.setPosition(0.0, 0.0);
        camera.update(0.1);
        assertEquals(5.0, camera.getX(), TOLERANCE);
        assertEquals(10.0, camera.getY(), TOLERANCE);

        rotation.set(45.0);
        camera.setPosition(100.0, 100.0);
        camera.update(0.1);
        final double half = 15.0 * Math.sqrt(0.5);
        assertEquals(100.0 - half, camera.getX(), TOLERANCE);
        assertEquals(100.0 - half, camera.getY(), TOLERANCE);
    }

    /**
     * The dead zone turns with the view: half the view is 10 by 5 meters along the sides of the frame.
     */
    @Test
    void testDeadZone()
    {
        camera.getFollow().setDeadZone(0.5, 0.5);
        rotation.set(90.0);

        camera.getFollow().setTarget(2.0, 4.0);
        camera.update(0.1);
        assertEquals(0.0, camera.getX(), TOLERANCE);
        assertEquals(0.0, camera.getY(), TOLERANCE);

        camera.getFollow().setTarget(4.0, 7.0);
        camera.update(0.1);
        assertEquals(1.5, camera.getX(), TOLERANCE);
        assertEquals(2.0, camera.getY(), TOLERANCE);
    }

    /**
     * The framing shows its points in the turned view: points 20 meters apart on the vertical fill the width of a view
     * turned a quarter, and would need twice the view when it is not turned.
     */
    @Test
    void testFraming()
    {
        camera.getFraming().add(5.0, -10.0);
        camera.getFraming().add(5.0, 10.0);
        camera.getFraming().start();
        camera.update(0.1);
        assertEquals(0.5, camera.getZoom().getValue(), TOLERANCE);

        rotation.set(90.0);
        camera.update(0.1);
        assertEquals(1.0, camera.getZoom().getValue(), TOLERANCE);
        assertEquals(5.0, camera.getX(), TOLERANCE);
    }
}
