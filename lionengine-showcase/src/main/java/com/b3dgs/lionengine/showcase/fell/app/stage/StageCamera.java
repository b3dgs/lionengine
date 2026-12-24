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

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraFraming;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.showcase.fell.Tuning;

/**
 * The camera of the fight: it keeps the two soldiers in the frame, moves back when they part and closer when they
 * meet, comes near the last blow, and shakes with the strong ones.
 *
 * <p>
 * The engine camera frames the soldiers on the line of the fight. Its zoom is not given to the projection as a zoom,
 * which would magnify the mountains as much as the soldiers: it is turned into a distance, the camera going back along
 * the depth, so that the near things shrink much and the far ones hardly do. At the closest view the eye is
 * {@value #DISTANCE} m from the soldiers and the frame shows as many meters of the fight.
 * </p>
 */
final class StageCamera
{
    /** Width of the frame, in pixels. */
    static final int WIDTH = 640;
    /** Height of the frame, in pixels. */
    static final int HEIGHT = 360;
    /** Line of the horizon. */
    static final double HORIZON = 196.0;
    /** Meters of the fight the frame shows at the closest view, and distance of the eye from it. */
    static final double DISTANCE = 10.0;
    /** Height of the eye above the ground, in meters: the feet of the soldiers are on the line 298. */
    static final double EYE = 1.59375;

    /** Half the height of the world the camera moves in: more than the view at the widest zoom. */
    private static final double BOUND_Y = 4.0;
    /** Meters kept between a soldier and the side of the frame: a raised weapon and a step. */
    private static final double MARGIN = 1.6;
    /** Zoom of the whole arena. */
    private static final double WIDEST = DISTANCE / (2.0 * Tuning.ARENA_HALF);
    /** Zoom of the closest view of the fight. */
    private static final double CLOSEST = 1.0;
    /** Zoom of the view of the last blow. */
    private static final double CLOSE_UP = 1.4;
    /** Part of the height of a hop the camera follows. */
    private static final double HOP = 0.25;
    /** Time constant of the center, in seconds. */
    private static final double CENTER_TIME = 0.20;
    /** Time constant of the zoom, in seconds: slower than the center, so that the picture never pumps. */
    private static final double ZOOM_TIME = 0.38;
    /** Time constant of the zoom toward the last blow, in seconds. */
    private static final double CLOSE_TIME = 0.16;
    /** Amplitude of the weakest shake, in meters. */
    private static final double SHAKE_LOW = 0.02;
    /** Amplitude added by a blow of full strength, in meters. */
    private static final double SHAKE_GAIN = 0.11;
    /** Frequency of a shake, in hertz. */
    private static final double SHAKE_FREQUENCY = 17.0;
    /** Duration of the weakest shake, in seconds. */
    private static final double SHAKE_TIME = 0.16;
    /** Duration added by a blow of full strength, in seconds. */
    private static final double SHAKE_MORE = 0.26;

    /** The camera on the line of the fight. */
    private final Camera camera = new Camera(WIDTH, HEIGHT, DISTANCE);
    /** Reader of the camera at a frame. */
    private final CameraView view = new CameraView();
    /** The projection every picture is drawn through. */
    private final Projection projection = new Projection(WIDTH, HEIGHT, DISTANCE);
    /** Place of the left soldier. */
    private double leftX;
    /** Height of the left soldier. */
    private double leftHeight;
    /** Place of the right soldier. */
    private double rightX;
    /** Height of the right soldier. */
    private double rightHeight;
    /** Place of the last blow. */
    private double closeX;
    /** Seconds the camera stays close, {@code 0} when it frames the soldiers. */
    private double closeTime;
    /** Zoom of the last frame. */
    private double zoom = CLOSEST;

    /**
     * Creates the camera on the middle of the arena at the closest view.
     */
    StageCamera()
    {
        super();

        camera.getBounds().set(-Tuning.ARENA_HALF, -BOUND_Y, Tuning.ARENA_HALF, BOUND_Y);
        final CameraFraming framing = camera.getFraming();
        framing.setMargin(MARGIN, 0.0);
        framing.setCenterTimeConstant(CENTER_TIME);
        framing.start();
        projection.setVanishingPoint(WIDTH / 2.0, HORIZON);
        start(0);
    }

    /**
     * Cuts to the middle of the arena at the closest view.
     *
     * @param seed The seed of the shakes.
     */
    void start(int seed)
    {
        frame(0.0, 0.0, 0.0, 0.0);
        release();
        camera.getShake().reseed(seed);
        camera.getFraming().clear();
        camera.getFraming().add(0.0, 0.0);
        camera.snap();
        sample(1.0);
    }

    /**
     * Gives the places of the soldiers.
     *
     * @param firstX The place of the left soldier, in meters.
     * @param firstHeight Its height, in meters.
     * @param secondX The place of the right soldier, in meters.
     * @param secondHeight Its height, in meters.
     */
    void frame(double firstX, double firstHeight, double secondX, double secondHeight)
    {
        leftX = firstX;
        leftHeight = firstHeight;
        rightX = secondX;
        rightHeight = secondHeight;
    }

    /**
     * Advances the camera by a step.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        camera.capture();
        final CameraFraming framing = camera.getFraming();
        framing.clear();
        if (closeTime > 0.0)
        {
            framing.add(closeX, 0.0);
            closeTime -= step;
            if (closeTime <= 0.0)
            {
                release();
            }
        }
        else
        {
            framing.add(leftX, leftHeight * HOP);
            framing.add(rightX, rightHeight * HOP);
        }
        camera.update(step);
    }

    /**
     * Gives the camera back to the framing of the soldiers.
     */
    private void release()
    {
        closeTime = 0.0;
        camera.getFraming().setZoomRange(WIDEST, CLOSEST);
        camera.getFraming().setZoomTimeConstant(ZOOM_TIME);
    }

    /**
     * Shakes the view.
     *
     * @param strength The strength, in {@code [0, 1]}, clamped; nothing at {@code 0}.
     */
    void shake(double strength)
    {
        final double force = Math.clamp(strength, 0.0, 1.0);
        if (force > 0.0)
        {
            camera.getShake().start(SHAKE_LOW + SHAKE_GAIN * force, SHAKE_FREQUENCY, SHAKE_TIME + SHAKE_MORE * force);
        }
    }

    /**
     * Brings the camera close to a place.
     *
     * @param x The place, in meters.
     * @param seconds The time it stays, in seconds.
     */
    void closeUp(double x, double seconds)
    {
        closeX = x;
        closeTime = seconds;
        camera.getFraming().setZoomRange(WIDEST, CLOSE_UP);
        camera.getFraming().setZoomTimeConstant(CLOSE_TIME);
    }

    /**
     * Places the projection for a frame.
     *
     * @param alpha The position of the frame between the last two steps.
     */
    void sample(double alpha)
    {
        view.sample(camera, alpha);
        zoom = view.getScale() * DISTANCE / WIDTH;
        projection.setCamera(view.toWorldX(WIDTH / 2.0), EYE + view.toWorldY(HEIGHT / 2.0), -DISTANCE / zoom);
    }

    /**
     * Returns the projection.
     *
     * @return The projection of the last frame.
     */
    Projection getProjection()
    {
        return projection;
    }

    /**
     * Returns the zoom of the fight.
     *
     * @return The zoom of the last frame: {@code 1} at the closest view of the fight, more near the last blow.
     */
    double getZoom()
    {
        return zoom;
    }

    /**
     * Returns the scroll of the far layers, at the closest view.
     *
     * @return The place of the camera, in pixels.
     */
    double getScrollX()
    {
        return projection.getCameraX() * projection.getPixelsPerUnit();
    }

    /**
     * Returns the vertical scroll of the far layers.
     *
     * @return The height of the camera above the height of the eye, in pixels.
     */
    double getScrollY()
    {
        return (projection.getCameraY() - EYE) * projection.getPixelsPerUnit();
    }
}
