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
import com.b3dgs.lionengine.camera.CameraShake;
import com.b3dgs.lionengine.camera.CameraView;

/**
 * A camera shaken by an explosion, a weaker shake ignored meanwhile, and a tap picked without the shake (REQ-CAM-006,
 * REQ-CAM-007, ADR-0017, ADR-0029, ADR-0034, ADR-0094).
 *
 * <p>
 * The camera shows a logical frame of 320 x 240 pixels for a view of 20 m, centered on {@code (10, 5)}; the hero stands
 * at {@code (12, 1.5)}, drawn at the pixel {@code (192, 176)}. An explosion shakes the view by {@link #AMPLITUDE} m at
 * {@link #FREQUENCY} Hz for {@link #DURATION} s; on step {@link #WEAK_STEP} a weaker shake of {@link #WEAK_AMPLITUDE} m
 * is asked and ignored, the explosion being stronger. Each update step is {@link Camera#capture()} then
 * {@link Camera#update(double)}; each frame samples the camera at the {@code alpha} of the loop with one
 * {@link CameraView}, draws with its conversions, which include the shake, and converts a tap at the center of the
 * frame with those of picking, which ignore it: the tap lands on {@code (10, 5)} in every frame while the hero moves on
 * the screen by up to {@code 0.5 * 16 = 8} pixels. The shake ends on step {@code 0.5 * 60 = 30}, the hero back on its
 * pixel; the camera position never moved. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class CameraShakeExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Amplitude of the explosion shake, in meters. */
    public static final double AMPLITUDE = 0.5;
    /** Frequency of the explosion shake, in Hz. */
    public static final double FREQUENCY = 12.0;
    /** Duration of the explosion shake, in seconds. */
    public static final double DURATION = 0.5;
    /** Amplitude of the weaker shake, in meters. */
    public static final double WEAK_AMPLITUDE = 0.1;
    /** Step on which the weaker shake is asked. */
    public static final int WEAK_STEP = 10;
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
    /** Horizontal position of the camera center, in meters. */
    private static final double CENTER_X = 10.0;
    /** Vertical position of the camera center, in meters. */
    private static final double CENTER_Y = 5.0;
    /** The presentation factor of the frames of the example, half-way between two steps. */
    private static final double ALPHA = 0.5;
    /** The tap, at the center of the frame, in pixels. */
    private static final double TAP_X = FRAME_WIDTH / 2.0;
    /** The tap, at the center of the frame, in pixels. */
    private static final double TAP_Y = FRAME_HEIGHT / 2.0;

    /**
     * Private constructor.
     */
    private CameraShakeExample()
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
        camera.setPosition(CENTER_X, CENTER_Y);
        camera.capture();
        final CameraView view = new CameraView();
        view.sample(camera, ALPHA);
        final double stillX = view.toScreenX(HERO_X);
        final double stillY = view.toScreenY(HERO_Y);

        final CameraShake shake = camera.getShake();
        shake.start(AMPLITUDE, FREQUENCY, DURATION);
        int steps = 0;
        double weakAmplitude = 0.0;
        double heroMove = 0.0;
        double tapJitter = 0.0;
        while (shake.isRunning())
        {
            camera.capture();
            camera.update(STEP_SECONDS);
            steps++;
            if (steps == WEAK_STEP)
            {
                shake.start(WEAK_AMPLITUDE, FREQUENCY, DURATION);
                weakAmplitude = shake.getAmplitude();
            }
            // The frame draws with the shake and picks the tap without it.
            view.sample(camera, ALPHA);
            heroMove = Math.max(heroMove, Math.abs(view.toScreenX(HERO_X) - stillX));
            heroMove = Math.max(heroMove, Math.abs(view.toScreenY(HERO_Y) - stillY));
            tapJitter = Math.max(tapJitter, Math.abs(view.toPickingX(TAP_X) - CENTER_X));
            tapJitter = Math.max(tapJitter, Math.abs(view.toPickingY(TAP_Y) - CENTER_Y));
        }
        camera.capture();
        view.sample(camera, ALPHA);

        return new Result(steps,
                          weakAmplitude,
                          heroMove,
                          tapJitter,
                          camera.getX(),
                          camera.getY(),
                          view.toScreenX(HERO_X),
                          view.toScreenY(HERO_Y));
    }

    /**
     * Result of the example.
     *
     * @param steps The steps of the shake.
     * @param weakAmplitude The amplitude of the shake right after the weaker one was asked, in meters.
     * @param heroMove The largest move of the hero on the screen during the shake, in pixels.
     * @param tapJitter The largest distance of the picked tap from the camera center, in meters.
     * @param cameraX The horizontal position of the camera after the shake, in meters.
     * @param cameraY The vertical position of the camera after the shake, in meters.
     * @param heroScreenX The horizontal pixel of the hero after the shake.
     * @param heroScreenY The vertical pixel of the hero after the shake.
     * @since 11.0.0
     */
    public record Result(int steps,
                         double weakAmplitude,
                         double heroMove,
                         double tapJitter,
                         double cameraX,
                         double cameraY,
                         double heroScreenX,
                         double heroScreenY)
    {
        // Value type of the example.
    }
}
