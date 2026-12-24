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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.showcase.fell.Tuning;

/**
 * Tests of {@link StageCamera}: the framing of the soldiers and its ends, the pull back as a distance, the close-up and
 * the shakes.
 */
final class StageCameraTest
{
    /** Tolerance of a place on the frame, in pixels. */
    private static final double PIXEL = 0.5;
    /** Steps the camera settles in. */
    private static final int SETTLED = 600;
    /** Zoom of the whole arena. */
    private static final double WIDEST = 10.0 / 13.0;

    /** The camera. */
    private final StageCamera camera = new StageCamera();

    /**
     * Creates the test.
     */
    StageCameraTest()
    {
        super();
    }

    /**
     * Holds the soldiers at two places.
     *
     * @param left The place of the left one.
     * @param right The place of the right one.
     * @param steps The number of steps.
     */
    private void hold(double left, double right, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            camera.frame(left, 0.0, right, 0.0);
            camera.update(StageRig.STEP);
        }
        camera.sample(1.0);
    }

    /**
     * Returns the column of a place of the fight.
     *
     * @param x The place, in meters.
     * @return The column.
     */
    private double column(double x)
    {
        return camera.getProjection().toScreenX(x, 0.0);
    }

    /**
     * The camera starts on the middle at the closest view, the feet of the soldiers on the line 298.
     */
    @Test
    void testStart()
    {
        hold(-6.0, 6.0, SETTLED);
        camera.start(1);

        assertEquals(1.0, camera.getZoom(), 1.0e-9);
        assertEquals(320.0, column(0.0), 1.0e-9);
        assertEquals(298.0, camera.getProjection().toScreenY(0.0, 0.0), 1.0e-9);
        assertEquals(0.0, camera.getScrollX(), 1.0e-9);
        assertEquals(0.0, camera.getScrollY(), 1.0e-9);
    }

    /**
     * Close soldiers are seen at the closest view, the camera on their middle, inside the arena.
     *
     * @param left The place of the left one.
     * @param right The place of the right one.
     * @param center The place of the camera.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-1.0, 1.0, 0.0", "0.2, 1.8, 1.0", "-6.15, -5.0, -1.5", "4.8, 6.15, 1.5"
    })
    void testClose(double left, double right, double center)
    {
        hold(left, right, SETTLED);

        assertEquals(1.0, camera.getZoom(), 1.0e-6);
        assertEquals(center, camera.getProjection().getCameraX(), 1.0e-6);
        assertTrue(column(left) > 0.0);
        assertTrue(column(right) < StageCamera.WIDTH);
    }

    /**
     * Soldiers who part make the view open until both are inside with their margin, and the camera go back: the feet
     * climb on the frame, the horizon stays, and a far thing moves less than the soldiers.
     */
    @Test
    void testApart()
    {
        hold(-4.0, 4.0, SETTLED);

        final double zoom = 10.0 / (8.0 + 3.2);
        assertEquals(zoom, camera.getZoom(), 1.0e-6);
        assertTrue(column(-4.0) >= 1.6 * 64.0 * zoom - PIXEL);
        assertTrue(column(4.0) <= StageCamera.WIDTH - 1.6 * 64.0 * zoom + PIXEL);
        final Projection projection = camera.getProjection();
        assertEquals(196.0 + 102.0 * zoom, projection.toScreenY(0.0, 0.0), 1.0e-6);
        assertEquals(1.0, projection.getZoom(), 0.0);
        assertEquals(zoom, projection.getScale(0.0), 1.0e-6);
        final double far = projection.getScale(35.0) / (10.0 / 45.0);
        assertTrue(far > 0.95);
    }

    /**
     * At both ends of the arena, the whole of it is shown, and no more.
     */
    @Test
    void testEnds()
    {
        hold(-6.15, 6.15, SETTLED);

        assertEquals(WIDEST, camera.getZoom(), 1.0e-6);
        assertEquals(0.0, column(-Tuning.ARENA_HALF), PIXEL);
        assertEquals(StageCamera.WIDTH, column(Tuning.ARENA_HALF), PIXEL);
    }

    /**
     * The zoom and the center follow without a jump: a step never moves the ground by more than a few pixels.
     */
    @Test
    void testSmooth()
    {
        hold(-1.0, 1.0, SETTLED);
        double line = camera.getProjection().toScreenY(0.0, 0.0);
        double middle = column(0.0);
        for (int i = 0; i < SETTLED; i++)
        {
            hold(-1.0 - Math.min(5.0, i * 3.2 / 60.0), 1.0, 1);
            final double newLine = camera.getProjection().toScreenY(0.0, 0.0);
            final double newMiddle = column(0.0);
            assertTrue(Math.abs(newLine - line) < 1.0);
            assertTrue(Math.abs(newMiddle - middle) < 3.0);
            line = newLine;
            middle = newMiddle;
        }
    }

    /**
     * A hop lifts the camera a little.
     */
    @Test
    void testHop()
    {
        for (int i = 0; i < SETTLED; i++)
        {
            camera.frame(-1.0, 0.6, 1.0, 0.0);
            camera.update(StageRig.STEP);
        }
        camera.sample(1.0);

        assertTrue(camera.getScrollY() > 2.0);
        assertTrue(camera.getScrollY() < 8.0);
    }

    /**
     * A close-up brings the camera near a place for its time, then the framing takes the camera back.
     */
    @Test
    void testCloseUp()
    {
        hold(1.0, 3.0, SETTLED);
        camera.closeUp(2.0, 1.0);
        hold(1.0, 3.0, 55);

        assertTrue(camera.getZoom() > 1.35);
        assertEquals(320.0, column(2.0), 2.0);

        hold(1.0, 3.0, SETTLED);

        assertEquals(1.0, camera.getZoom(), 1.0e-6);
    }

    /**
     * The start of a match ends a close-up.
     */
    @Test
    void testCloseUpStopped()
    {
        camera.closeUp(2.0, 10.0);
        hold(0.0, 0.0, 30);
        camera.start(3);
        hold(-1.0, 1.0, 30);

        assertEquals(1.0, camera.getZoom(), 1.0e-9);
        assertEquals(320.0, column(0.0), 1.0e-6);
    }

    /**
     * A shake moves the view, a strong one more than a weak one, then ends; a strength of zero shakes nothing.
     */
    @Test
    void testShake()
    {
        assertEquals(0.0, sway(0.0), 0.0);
        final double weak = sway(0.2);
        final double strong = sway(1.0);

        assertTrue(weak > 0.0);
        assertTrue(strong > 2.0 * weak);
        assertTrue(strong < 12.0);
        assertEquals(320.0, column(0.0), 1.0e-9);
    }

    /**
     * Shakes the camera, until it is still.
     *
     * @param strength The strength.
     * @return The largest move of the middle of the arena, in pixels.
     */
    private double sway(double strength)
    {
        camera.start(7);
        camera.shake(strength);
        double most = 0.0;
        for (int i = 0; i < 60; i++)
        {
            hold(0.0, 0.0, 1);
            most = Math.max(most, Math.abs(column(0.0) - 320.0));
        }
        return most;
    }
}
