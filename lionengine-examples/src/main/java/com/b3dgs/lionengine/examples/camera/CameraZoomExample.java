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

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.camera.CameraZoom;

/**
 * A camera zooming towards a hero, its anchor, then back out on its center (REQ-CAM-002, ADR-0017, ADR-0029, ADR-0034,
 * ADR-0093).
 *
 * <p>
 * The camera shows a logical frame of 320 x 240 pixels for a view of 20 m, centered on {@code (10, 5)}; the hero stands
 * at {@code (12, 1.5)}, drawn at the pixel {@code (192, 176)}. The game asks a zoom to {@link #ZOOM_IN} over
 * {@link #ZOOM_IN_SECONDS} s with the default curve, smoothstep, anchored on the hero. Each update step is
 * {@link Camera#capture()} then {@link Camera#update(double)}; each frame samples the camera with a {@link CameraView}
 * at the {@code alpha} of the loop. The hero stays on its pixel in every frame, and the animation ends on step
 * {@code 0.5 * 60 = 30}, with the center moved to {@code (11, 3.25)}. Then the game zooms back to {@code 1} over
 * {@link #ZOOM_OUT_SECONDS} s with {@link Easing#QUAD_OUT}, pivoting on the center, which does not move. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class CameraZoomExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Zoom of the zoom in. */
    public static final double ZOOM_IN = 2.0;
    /** Duration of the zoom in, in seconds. */
    public static final double ZOOM_IN_SECONDS = 0.5;
    /** Duration of the zoom out, in seconds. */
    public static final double ZOOM_OUT_SECONDS = 0.25;
    /** Horizontal position of the hero, in meters. */
    public static final double HERO_X = 12.0;
    /** Vertical position of the hero center, in meters. */
    public static final double HERO_Y = 1.5;

    /** Width of the logical frame, in pixels. */
    private static final int FRAME_WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    private static final int FRAME_HEIGHT = 240;
    /** Width of the view, in meters. */
    private static final double VIEW_WIDTH = 20.0;
    /** Initial horizontal position of the camera center, in meters. */
    private static final double START_X = 10.0;
    /** Initial vertical position of the camera center, in meters. */
    private static final double START_Y = 5.0;
    /** The presentation factor of the frames of the example, half-way between two steps. */
    private static final double ALPHA = 0.5;

    /**
     * Private constructor.
     */
    private CameraZoomExample()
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
        final Camera camera = new Camera(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH);
        camera.setPosition(START_X, START_Y);
        camera.capture();

        final CameraZoom zoom = camera.getZoom();
        zoom.animate(ZOOM_IN, ZOOM_IN_SECONDS, CameraZoom.DEFAULT_CURVE, HERO_X, HERO_Y);
        int steps = 0;
        double driftX = 0.0;
        double driftY = 0.0;
        final CameraView view = new CameraView();
        view.sample(camera, ALPHA);
        final double startX = view.toScreenX(HERO_X);
        final double startY = view.toScreenY(HERO_Y);
        while (zoom.isRunning())
        {
            camera.capture();
            camera.update(STEP_SECONDS);
            steps++;
            // The frame between this step and the previous one: the hero keeps its pixel.
            view.sample(camera, ALPHA);
            driftX = Math.max(driftX, Math.abs(view.toScreenX(HERO_X) - startX));
            driftY = Math.max(driftY, Math.abs(view.toScreenY(HERO_Y) - startY));
        }
        view.sample(camera, 1.0);
        final double zoomedX = camera.getX();
        final double zoomedY = camera.getY();

        zoom.animate(CameraZoom.DEFAULT_VALUE, ZOOM_OUT_SECONDS, Easing.QUAD_OUT);
        int outSteps = 0;
        while (zoom.isRunning())
        {
            camera.capture();
            camera.update(STEP_SECONDS);
            outSteps++;
        }

        return new Result(steps,
                          zoomedX,
                          zoomedY,
                          view.toScreenX(HERO_X),
                          view.toScreenY(HERO_Y),
                          Math.max(driftX, driftY),
                          outSteps,
                          zoom.getValue());
    }

    /**
     * Result of the example.
     *
     * @param steps The steps of the zoom in.
     * @param zoomedX The horizontal position of the camera center after the zoom in, in meters.
     * @param zoomedY The vertical position of the camera center after the zoom in, in meters.
     * @param heroScreenX The horizontal pixel of the hero after the zoom in.
     * @param heroScreenY The vertical pixel of the hero after the zoom in.
     * @param drift The largest distance of the hero from its first pixel in the frames of the zoom in, in pixels.
     * @param outSteps The steps of the zoom out.
     * @param finalZoom The zoom after the zoom out.
     * @since 11.0.0
     */
    public record Result(int steps,
                         double zoomedX,
                         double zoomedY,
                         double heroScreenX,
                         double heroScreenY,
                         double drift,
                         int outSteps,
                         double finalZoom)
    {
        // Value type of the example.
    }
}
