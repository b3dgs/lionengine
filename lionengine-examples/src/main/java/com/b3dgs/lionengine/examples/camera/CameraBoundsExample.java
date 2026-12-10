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
package com.b3dgs.lionengine.examples.camera;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraFollow;
import com.b3dgs.lionengine.camera.FollowLookup;
import com.b3dgs.lionengine.camera.ViewRectangle;

/**
 * A camera kept inside a level by its bounds, following a running hero with a dead zone and a look-ahead offset, then
 * shaken at the end of the level (REQ-CAM-010, ADR-0017, ADR-0029, ADR-0034, ADR-0095).
 *
 * <p>
 * The level is {@link #LEVEL_WIDTH} by {@link #LEVEL_HEIGHT} m, the bounds of the camera; the view is 20 by 15 m. The
 * hero starts at {@code (4, 1.5)} and runs right at {@link #HERO_SPEED} m/s until the wall at {@link #WALL_X}. The
 * camera follows it with a dead zone of a quarter of the view width and half its height, a follow offset of
 * {@link #LOOK_AHEAD} m ahead of the hero and a time constant of {@link #TIME_CONSTANT} s. The snap at the start puts
 * the view on the bottom-left corner of the level, centered on {@code (10, 7.5)}, instead of showing outside it. The
 * camera stays still while the point ahead of the hero runs inside the dead zone, 2.5 m on each side of the center: 41
 * steps. Then it scrolls, and stops with the view on the right edge of the level, centered on {@code 64 - 10 = 54},
 * the frames never showing beyond the level. A shake at the end shows a little beyond it, the position staying on the
 * edge. Each update step is: {@link Camera#capture()}, the hero moved, then {@link Camera#update(double)}. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class CameraBoundsExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Steps of the run: eight seconds. */
    public static final int STEPS = 480;
    /** Width of the level, in meters. */
    public static final double LEVEL_WIDTH = 64.0;
    /** Height of the level, in meters. */
    public static final double LEVEL_HEIGHT = 16.0;
    /** Speed of the hero, in meters per second. */
    public static final double HERO_SPEED = 8.0;
    /** Horizontal position where the hero stops, in meters. */
    public static final double WALL_X = 62.0;
    /** Follow offset ahead of the hero, in meters. */
    public static final double LOOK_AHEAD = 3.0;
    /** Time constant of the camera smoothing, in seconds. */
    public static final double TIME_CONSTANT = 0.1;

    /** Key of the hero. */
    private static final long HERO = 1L;
    /** Initial horizontal position of the hero, in meters. */
    private static final double START_X = 4.0;
    /** Vertical position of the hero center, in meters. */
    private static final double START_Y = 1.5;
    /** Width of the dead zone, as a fraction of the view width. */
    private static final double DEAD_ZONE_WIDTH = 0.25;
    /** Height of the dead zone, as a fraction of the view height. */
    private static final double DEAD_ZONE_HEIGHT = 0.5;
    /** Width of the logical frame, in pixels. */
    private static final int FRAME_WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    private static final int FRAME_HEIGHT = 240;
    /** Width of the view, in meters. */
    private static final double VIEW_WIDTH = 20.0;
    /** The presentation factor of the frames of the example, half-way between two steps. */
    private static final double ALPHA = 0.5;
    /** Amplitude of the shake, in meters. */
    private static final double SHAKE_AMPLITUDE = 0.5;
    /** Frequency of the shake, in Hz. */
    private static final double SHAKE_FREQUENCY = 12.0;
    /** Duration of the shake, in seconds. */
    private static final double SHAKE_DURATION = 0.5;

    /**
     * Private constructor.
     */
    private CameraBoundsExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example.
     *
     * @return The values of the run.
     */
    public static Result run()
    {
        final double[] hero =
        {
            START_X, START_Y
        };
        final FollowLookup lookup = (key, position) ->
        {
            position[0] = hero[0];
            position[1] = hero[1];
            return key == HERO;
        };
        final Camera camera = createCamera(lookup);
        camera.snap();
        final double startX = camera.getX();
        final double startY = camera.getY();

        int stillSteps = 0;
        double rightEdge = Double.NEGATIVE_INFINITY;
        for (int step = 1; step <= STEPS; step++)
        {
            camera.capture();
            hero[0] = Math.min(START_X + HERO_SPEED * step * STEP_SECONDS, WALL_X);
            camera.update(STEP_SECONDS);
            if (Double.compare(camera.getX(), startX) == 0 && stillSteps == step - 1)
            {
                stillSteps = step;
            }
            final ViewRectangle frame = camera.getViewRectangle(ALPHA);
            rightEdge = Math.max(rightEdge, frame.x() + frame.width());
        }
        final double endX = camera.getX();
        final double shakenRightEdge = shake(camera);
        return new Result(startX, startY, stillSteps, endX, rightEdge, shakenRightEdge, camera.getX());
    }

    // #region camera-bounds
    /**
     * Creates the camera inside the level, following the hero with a dead zone, a look-ahead offset and smoothing.
     *
     * @param lookup The lookup of the hero.
     * @return The camera.
     */
    private static Camera createCamera(FollowLookup lookup)
    {
        final Camera camera = new Camera(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH);
        camera.setBounds(0.0, 0.0, LEVEL_WIDTH, LEVEL_HEIGHT);
        final CameraFollow follow = camera.getFollow();
        follow.setLookup(lookup);
        follow.setDeadZone(DEAD_ZONE_WIDTH, DEAD_ZONE_HEIGHT);
        follow.setOffset(LOOK_AHEAD, 0.0);
        follow.setTimeConstant(TIME_CONSTANT);
        follow.start(HERO);
        return camera;
    }
    // #endregion camera-bounds

    /**
     * Shakes the camera at the end of the level until the shake ends: the frames show a little beyond the level, the
     * position stays on the edge.
     *
     * @param camera The camera.
     * @return The rightmost edge the frames showed, in meters.
     */
    private static double shake(Camera camera)
    {
        camera.shake(SHAKE_AMPLITUDE, SHAKE_FREQUENCY, SHAKE_DURATION);
        double rightEdge = Double.NEGATIVE_INFINITY;
        while (camera.isShaking())
        {
            camera.capture();
            camera.update(STEP_SECONDS);
            final ViewRectangle frame = camera.getViewRectangle(ALPHA);
            rightEdge = Math.max(rightEdge, frame.x() + frame.width());
        }
        return rightEdge;
    }

    /**
     * Result of the example.
     *
     * @param startX The horizontal position of the camera after the snap at the start, in meters.
     * @param startY The vertical position of the camera after the snap at the start, in meters.
     * @param stillSteps The steps the camera stayed still at the start, the point ahead of the hero in the dead zone.
     * @param endX The horizontal position of the camera at the end of the run, in meters.
     * @param rightEdge The rightmost edge the frames showed during the run, in meters.
     * @param shakenRightEdge The rightmost edge the frames showed during the shake, in meters.
     * @param shakenX The horizontal position of the camera after the shake, in meters.
     * @since 11.0.0
     */
    public record Result(double startX,
                         double startY,
                         int stillSteps,
                         double endX,
                         double rightEdge,
                         double shakenRightEdge,
                         double shakenX)
    {
        // Value type of the example.
    }
}
