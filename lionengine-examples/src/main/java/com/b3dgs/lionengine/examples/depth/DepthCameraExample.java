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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A 2D game in front of a scene with depth: one {@link Camera} follows the hero, shakes and zooms, and the scene in
 * depth follows it by one call, {@link Projection#setCamera(Camera, double, double)} (REQ-DEPTH-001, ADR-0250,
 * ADR-0271, ADR-0481).
 *
 * <p>
 * The hero walks along X on the plane {@link #PLAY_Z}, drawn in 2D with a {@link CameraView} of the camera, as in
 * any side view game. The pillars and the mountains are those of {@link DepthSceneExample}. The camera of the
 * projection stands at the depth 0, so that the plane of the hero is at the reference depth of the projection, 20 m:
 * there a world point has the same place and the same scale on screen for the camera and for the projection, whatever
 * the position, the shake and the zoom. The first pillar stands on that plane, 3 m left of the origin: the hero passes
 * in front of it and never slides against its foot. The pillars behind move less, by their depth.
 * </p>
 *
 * <p>
 * A game that sets the projection by coordinates ({@link Projection#setCamera(double, double, double)}) would read
 * the interpolated center of the view, add the shake and convert the zoom at each frame; the call does the three.
 * </p>
 *
 * <p>
 * Headless; the images belong to this example and are released by {@link #close()}. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthCameraExample
{
    /** Depth of the plane the hero walks on, in meters: the reference depth of the scene. */
    public static final double PLAY_Z = DepthSceneExample.FIRST_Z;
    /** Height of the camera above the floor, in meters. */
    public static final double CAMERA_Y = 1.5;
    /** Width of the hero, in pixels of its image: half a meter. */
    public static final int HERO_WIDTH = 8;
    /** Height of the hero, in pixels of its image: one meter. */
    public static final int HERO_HEIGHT = 16;
    /** Speed of the hero, in meters per second. */
    public static final double SPEED = 4.0;
    /** Zoom of the camera while the hero aims. */
    public static final double AIM_ZOOM = 1.5;
    /** Tint of the hero, packed {@code 0xAARRGGBB}: it is a part of the image of a pillar. */
    public static final int HERO_COLOR = 0xFFE04030;

    /** Duration of a zoom, in seconds. */
    private static final double ZOOM_SECONDS = 0.5;
    /** Amplitude of the shake of a landing, in meters. */
    private static final double SHAKE_AMPLITUDE = 0.25;
    /** Frequency of the shake, in hertz. */
    private static final double SHAKE_FREQUENCY = 12.0;
    /** Duration of the shake, in seconds. */
    private static final double SHAKE_SECONDS = 0.5;

    /** The 2D camera of the game. */
    private final Camera camera = new Camera(DepthSceneExample.WIDTH,
                                             DepthSceneExample.HEIGHT,
                                             DepthSceneExample.VIEW_WIDTH);
    /** The reader of the camera, sampled once per frame. */
    private final CameraView view = new CameraView();
    /** The image the hero is cut from. */
    private final Image image;
    /** The scene with depth. */
    private final DepthSceneExample scene;
    /** The horizontal position of the hero, in meters. */
    private double x;
    /** The horizontal position of the hero before the last step, in meters. */
    private double previousX;

    /**
     * Creates the game, the hero at the origin.
     *
     * @param cache The image cache of the game, holding the images of {@link DepthSceneExample} (never {@code null}).
     */
    public DepthCameraExample(ImageCache cache)
    {
        super();

        scene = new DepthSceneExample(cache);
        image = cache.load(DepthSceneExample.PILLAR);
        camera.setPosition(0.0, CAMERA_Y);
        camera.getFollow().setTarget(0.0, CAMERA_Y);
        camera.snap();
    }

    /**
     * Lands heavily: the camera shakes.
     */
    public void land()
    {
        camera.getShake().start(SHAKE_AMPLITUDE, SHAKE_FREQUENCY, SHAKE_SECONDS);
    }

    /**
     * Aims: the camera zooms in.
     */
    public void aim()
    {
        camera.getZoom().animate(AIM_ZOOM, ZOOM_SECONDS);
    }

    /**
     * Runs a step: the hero walks to the right and the camera follows it.
     *
     * @param stepSeconds The step, in seconds.
     */
    public void update(double stepSeconds)
    {
        camera.capture();
        previousX = x;
        x += SPEED * stepSeconds;
        camera.getFollow().setTarget(x, CAMERA_Y);
        camera.update(stepSeconds);
    }

    /**
     * Draws a frame: the scene with depth seen from the camera, then the hero in 2D.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param alpha The presentation factor of the frame, in [0, 1].
     */
    public void render(CommandBuffer commands, double alpha)
    {
        scene.render(commands, camera, alpha, 0.0);

        view.sample(camera, alpha);
        final double center = previousX + (x - previousX) * alpha;
        final float scale = (float) (view.getScale() / getProjection().getPixelsPerUnit());
        image.draw(commands, 0, 0, HERO_WIDTH, HERO_HEIGHT)
             .pivot((float) (HERO_WIDTH / 2.0), HERO_HEIGHT)
             .position((float) view.toScreenX(center), (float) view.toScreenY(0.0))
             .scale(scale, scale)
             .tint(HERO_COLOR)
             .layer(DepthSceneExample.SCENE_LAYER);
    }

    /**
     * Returns the 2D camera of the game.
     *
     * @return The camera.
     */
    public Camera getCamera()
    {
        return camera;
    }

    /**
     * Returns the projection of the scene with depth.
     *
     * @return The projection, its camera the one of the last frame.
     */
    public Projection getProjection()
    {
        return scene.getProjection();
    }

    /**
     * Releases the images.
     */
    public void close()
    {
        scene.close();
        image.release();
    }
}
