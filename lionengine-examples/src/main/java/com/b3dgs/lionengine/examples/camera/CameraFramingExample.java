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
import com.b3dgs.lionengine.camera.CameraFraming;
import com.b3dgs.lionengine.camera.CameraView;

/**
 * A camera framing the two fighters of a versus game: centered between them, zooming out when they go apart and back in
 * when they come close, inside the arena (REQ-CAM-011, ADR-0502).
 *
 * <p>
 * The camera shows a logical frame of 640 x 360 pixels for a view of 10 m at zoom {@code 1}, in an arena of 13 m. The
 * fighters start {@code 2} m apart, walk away from each other at {@link #SPEED} m/s until they are {@code 11} m apart,
 * wait, then walk back. Each update step is {@link Camera#capture()}, the move of the fighters, whose points replace
 * those of the step before, then {@link Camera#update(double)}; each frame samples a {@link CameraView}. The view is
 * smoothed: the center with a time constant of {@link #CENTER_SECONDS} s and the zoom with {@link #ZOOM_SECONDS} s.
 * Apart, the zoom settles at {@code 10 / 13}, where the view shows both fighters with {@link #MARGIN} m beside each;
 * close, it settles at {@code 1}, never closer. Headless.
 * </p>
 *
 * <p>
 * A game with a perspective gives this camera to its projection at each frame: as a lens with
 * {@link com.b3dgs.lionengine.camera.Projection#setCamera(Camera, double, double)}, which scales every depth alike, or
 * as a distance with {@link com.b3dgs.lionengine.camera.Projection#setCameraDolly(Camera, double, double)}, the far
 * layers then hardly changing while the near ones follow the zoom.
 * </p>
 *
 * @since 11.0.0
 */
public final class CameraFramingExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Speed of each fighter, in meters per second. */
    public static final double SPEED = 3.0;
    /** Margin on the left and on the right of the fighters, in meters. */
    public static final double MARGIN = 1.0;
    /** Time constant of the center, in seconds. */
    public static final double CENTER_SECONDS = 0.15;
    /** Time constant of the zoom, in seconds. */
    public static final double ZOOM_SECONDS = 0.3;

    /** Width of the logical frame, in pixels. */
    private static final int FRAME_WIDTH = 640;
    /** Height of the logical frame, in pixels. */
    private static final int FRAME_HEIGHT = 360;
    /** Width of the view at zoom 1, in meters. */
    private static final double VIEW_WIDTH = 10.0;
    /** Half of the width of the arena, in meters. */
    private static final double ARENA_HALF_WIDTH = 6.5;
    /** Height of the arena, in meters: more than the view shows at its lowest zoom. */
    private static final double ARENA_HEIGHT = 20.0;
    /** Lowest zoom of the framing. */
    private static final double LOWEST_ZOOM = 0.5;
    /** Highest zoom of the framing. */
    private static final double HIGHEST_ZOOM = 1.0;
    /** Distance of each fighter from the middle when they are close, in meters. */
    private static final double CLOSE = 1.0;
    /** Distance of each fighter from the middle when they are apart, in meters. */
    private static final double APART = 5.5;
    /** Steps of a walk and of the wait after it: four seconds. */
    private static final int STEPS = 240;

    /**
     * Private constructor.
     */
    private CameraFramingExample()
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
        // #region camera-framing
        final Camera camera = new Camera(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH);
        camera.getBounds().set(-ARENA_HALF_WIDTH, 0.0, ARENA_HALF_WIDTH, ARENA_HEIGHT);
        final CameraFraming framing = camera.getFraming();
        framing.setMargin(MARGIN, 0.0);
        framing.setZoomRange(LOWEST_ZOOM, HIGHEST_ZOOM);
        framing.setCenterTimeConstant(CENTER_SECONDS);
        framing.setZoomTimeConstant(ZOOM_SECONDS);
        place(framing, CLOSE);
        framing.start();
        camera.snap();
        // #endregion camera-framing
        final CameraView view = new CameraView();
        view.sample(camera, 1.0);
        final double closeZoom = camera.getZoom().getValue();
        final double closePixels = view.toScreenX(CLOSE) - view.toScreenX(-CLOSE);

        double lowestInset = walk(camera, view, CLOSE, APART);
        final double apartZoom = camera.getZoom().getValue();
        final double apartLeft = view.toScreenX(-APART);
        final double apartRight = view.toScreenX(APART);

        lowestInset = Math.min(lowestInset, walk(camera, view, APART, CLOSE));

        return new Result(closeZoom,
                          closePixels,
                          apartZoom,
                          apartLeft,
                          apartRight,
                          lowestInset,
                          camera.getZoom().getValue());
    }

    /**
     * Walks both fighters to a distance from the middle, then lets the camera settle.
     *
     * @param camera The camera.
     * @param view The reader of the frames, left on the last one.
     * @param from The distance of each fighter from the middle at the start, in meters.
     * @param to The distance at the end, in meters.
     * @return The smallest distance of a fighter from a side of the frame, in pixels.
     */
    private static double walk(Camera camera, CameraView view, double from, double to)
    {
        final double direction = Math.signum(to - from);
        double inset = FRAME_WIDTH;
        for (int step = 1; step <= STEPS; step++)
        {
            camera.capture();
            final double walked = Math.min(step * STEP_SECONDS * SPEED, Math.abs(to - from));
            final double distance = from + direction * walked;
            place(camera.getFraming(), distance);
            camera.update(STEP_SECONDS);

            view.sample(camera, 1.0);
            inset = Math.min(inset, Math.min(view.toScreenX(-distance), FRAME_WIDTH - view.toScreenX(distance)));
        }
        return inset;
    }

    /**
     * Gives the points of the step: the feet of both fighters, on the ground.
     *
     * @param framing The framing.
     * @param distance The distance of each fighter from the middle, in meters.
     */
    private static void place(CameraFraming framing, double distance)
    {
        framing.clear();
        framing.add(-distance, 0.0);
        framing.add(distance, 0.0);
    }

    /**
     * Result of the example.
     *
     * @param closeZoom The zoom at the start, the fighters close.
     * @param closePixels The distance of the fighters on the screen at the start, in pixels.
     * @param apartZoom The zoom once the fighters are apart.
     * @param apartLeft The horizontal pixel of the left fighter once they are apart.
     * @param apartRight The horizontal pixel of the right fighter once they are apart.
     * @param lowestInset The smallest distance of a fighter from a side of the frame in the whole run, in pixels.
     * @param finalZoom The zoom at the end, the fighters close again.
     * @since 11.0.0
     */
    public record Result(double closeZoom,
                         double closePixels,
                         double apartZoom,
                         double apartLeft,
                         double apartRight,
                         double lowestInset,
                         double finalZoom)
    {
        // Value type of the example.
    }
}
