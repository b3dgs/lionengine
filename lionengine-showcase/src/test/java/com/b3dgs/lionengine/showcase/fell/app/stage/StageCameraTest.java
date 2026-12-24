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

import com.b3dgs.lionengine.RandomSource;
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
    /** Farthest place the rules let a soldier stand at. */
    private static final double END = Tuning.ARENA_HALF - Tuning.BODY_HALF;
    /** Length of a fallen body and of its weapon beyond its feet, in meters. */
    private static final double FALLEN = 2.53;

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
     * Close soldiers are seen at the closest view, the camera on their middle, which it follows to
     * 15 % of the view and no farther.
     *
     * @param left The place of the left one.
     * @param right The place of the right one.
     * @param center The place of the camera.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-1.0, 1.0, 0.0", "0.2, 1.8, 1.0", "-3.0, -1.0, -1.5", "3.0, 4.05, 1.5"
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
        hold(-3.9, 3.9, SETTLED);

        final double zoom = 10.0 / (7.8 + 3.2);
        assertEquals(zoom, camera.getZoom(), 1.0e-6);
        assertTrue(column(-3.9) >= 1.6 * 64.0 * zoom - PIXEL);
        assertTrue(column(3.9) <= StageCamera.WIDTH - 1.6 * 64.0 * zoom + PIXEL);
        final Projection projection = camera.getProjection();
        assertEquals(196.0 + 102.0 * zoom, projection.toScreenY(0.0, 0.0), 1.0e-6);
        assertEquals(1.0, projection.getZoom(), 0.0);
        assertEquals(zoom, projection.getScale(0.0), 1.0e-6);
        final double far = projection.getScale(35.0) / (10.0 / 45.0);
        assertTrue(far > 0.95);
    }

    /**
     * At the farthest place the rules allow, a soldier is inside the frame with a margin, and so is the whole of its
     * body when it falls away from the fight: at the closest view, against an end, and at the farthest one, the other
     * soldier at the other end.
     *
     * @param left The place of the left soldier, a part of the farthest one.
     * @param right The place of the right one.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-1.0, -0.824", "0.824, 1.0", "-1.0, 1.0"
    })
    void testEnds(double left, double right)
    {
        hold(left * END, right * END, SETTLED);

        final double scale = camera.getProjection().getScale(0.0) * 64.0;
        final double margin = 0.1 * scale - PIXEL;
        assertTrue(left > -1.0 || column(-END - FALLEN) >= margin);
        assertTrue(right < 1.0 || column(END + FALLEN) <= StageCamera.WIDTH - margin);
    }

    /**
     * The farthest view shows the whole arena and the bodies beyond its ends, the soldiers still large.
     */
    @Test
    void testWidest()
    {
        hold(-END, END, SETTLED);

        assertEquals(10.0 / (2.0 * (END + 1.1 + 1.6)), camera.getZoom(), 1.0e-6);
        assertTrue(camera.getZoom() > 0.57);
        assertEquals(320.0, column(0.0), 1.0e-6);
    }

    /**
     * A fight against an end is seen by going back, not by scrolling: the camera stays at its limit, and both soldiers
     * are in the frame.
     */
    @Test
    void testCorner()
    {
        hold(END - Tuning.BODY, END, SETTLED);

        assertEquals(1.5, camera.getProjection().getCameraX(), 1.0e-6);
        assertEquals(10.0 / (2.0 * (END + 1.1 + 1.6 - 1.5)), camera.getZoom(), 1.0e-6);
        assertTrue(column(END - Tuning.BODY) > StageCamera.WIDTH / 2.0);
    }

    /**
     * Wherever the soldiers go in the arena, and however fast, the camera never scrolls beyond its limit, and never
     * comes closer than the closest view.
     */
    @Test
    void testScroll()
    {
        final RandomSource random = new RandomSource(9L);
        double farthest = 0.0;
        for (int i = 0; i < 400; i++)
        {
            final double left = random.nextDouble(-END, END);
            final double right = i % 2 == 0 ? random.nextDouble(-END, END) : Math.clamp(left + 1.2, -END, END);
            for (int j = 0; j < 40; j++)
            {
                hold(left, right, 1);
                farthest = Math.max(farthest, Math.abs(camera.getProjection().getCameraX()));
                assertTrue(camera.getZoom() <= 1.0 + 1.0e-9);
            }
        }

        assertTrue(farthest <= 1.5 + 1.0e-9);
        assertTrue(farthest > 1.4);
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
     * At an end of the arena the close-up goes to the blow, the body that falls there in the frame, then the camera
     * comes back within its limit.
     */
    @Test
    void testCloseUpAtEnd()
    {
        hold(END - Tuning.BODY, END, SETTLED);
        camera.closeUp(END, 1.5);
        hold(END - Tuning.BODY, END, 85);

        assertTrue(camera.getZoom() > 1.35);
        assertTrue(column(END - Tuning.BODY) > 0.0);
        assertTrue(column(END + FALLEN) < StageCamera.WIDTH);

        hold(END - Tuning.BODY, END, SETTLED);

        assertEquals(1.5, camera.getProjection().getCameraX(), 1.0e-6);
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
