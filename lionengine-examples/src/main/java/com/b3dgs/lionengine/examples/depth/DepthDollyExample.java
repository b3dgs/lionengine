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
import com.b3dgs.lionengine.camera.CameraFraming;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.scenery.DepthLayer;

/**
 * Two fighters on the ground of a scene in depth, kept in the frame by a camera that pulls back when they part and
 * moves closer when they meet: the zoom of the {@link CameraFraming} becomes a distance by one call,
 * {@link Projection#setCameraDolly(Camera, double, double)} (REQ-DEPTH-006, REQ-DOC-001, ADR-0507).
 *
 * <p>
 * The scene is that of {@link DepthFloorExample}: slabs, pillars and mountains, seen {@link DepthFloorExample#EYE}
 * meters above the ground. The fighters stand on the plane {@code z = 0}, 10 m from the camera at a zoom of {@code 1}.
 * {@link #APART} meters on each side of the middle, they need a zoom of {@code 10 / 13}: the camera is then 13 m from
 * them. They shrink by that zoom, almost a quarter, and stay on their slabs; the farthest pillars, 21 m away instead of
 * 18, shrink by a seventh, and the mountains keep their size and their place on the horizon. Followed by
 * {@link Projection#setCamera(Camera, double, double)}, the pillars would shrink as much as the fighters.
 * </p>
 *
 * <p>
 * Headless; the images belong to this example and are released by {@link #close()}. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthDollyExample implements AutoCloseable
{
    /** Distance of each fighter from the middle when they are close, in meters. */
    public static final double NEAR = 1.0;
    /** Distance of each fighter from the middle when they are apart, in meters. */
    public static final double APART = 5.5;
    /** Speed of each fighter, in meters per second. */
    public static final double SPEED = 3.0;
    /** Room kept beside each fighter, in meters. */
    public static final double MARGIN = 1.0;
    /** Tint of the fighters, packed {@code 0xAARRGGBB}: they are small pillars. */
    public static final int FIGHTER_COLOR = 0xFFE04030;
    /** Render layer of the fighters, before the pillars, which are all farther. */
    public static final int FIGHTERS_LAYER = DepthFloorExample.SCENE_LAYER + 1;

    /** Lowest zoom of the framing. */
    private static final double LOWEST_ZOOM = 0.5;
    /** Highest zoom of the framing. */
    private static final double HIGHEST_ZOOM = 1.0;
    /** Time constant of the framing, in seconds. */
    private static final double SMOOTH_SECONDS = 0.2;

    /** The 2D camera, on the plane of the fighters. */
    private final Camera camera = new Camera(DepthFloorExample.WIDTH,
                                             DepthFloorExample.HEIGHT,
                                             DepthFloorExample.VIEW_WIDTH);
    /** The scene behind the fighters. */
    private final DepthFloorExample scenery;
    /** The projection of the scene. */
    private final Projection projection;
    /** The fighters. */
    private final DepthLayer fighters;
    /** The image of the fighters. */
    private final Image image;
    /** The left fighter. */
    private final int left;
    /** The right fighter. */
    private final int right;
    /** The distance of each fighter from the middle, in meters. */
    private double place = NEAR;
    /** The distance before the last step, in meters. */
    private double previous = NEAR;

    /**
     * Creates the scene, the fighters close.
     *
     * @param cache The image cache of the game, serving the files of the examples ({@link DepthArt}), on the thread
     *            that owns it (never {@code null}).
     */
    public DepthDollyExample(ImageCache cache)
    {
        super();

        scenery = new DepthFloorExample(cache);
        projection = scenery.getProjection();
        image = cache.load(DepthArt.PILLAR);
        fighters = new DepthLayer(projection, 2);
        fighters.setLayer(FIGHTERS_LAYER);
        final Sprite sprite = new Sprite(image);
        sprite.setTint(FIGHTER_COLOR);
        left = fighters.add(sprite, -NEAR, 0.0, 0.0);
        right = fighters.add(sprite, NEAR, 0.0, 0.0);

        final CameraFraming framing = camera.getFraming();
        framing.setMargin(MARGIN, 0.0);
        framing.setZoomRange(LOWEST_ZOOM, HIGHEST_ZOOM);
        framing.setCenterTimeConstant(SMOOTH_SECONDS);
        framing.setZoomTimeConstant(SMOOTH_SECONDS);
        frame();
        framing.start();
        camera.snap();
    }

    /**
     * Gives the places of the fighters to the framing, at the height of the eye.
     */
    private void frame()
    {
        final CameraFraming framing = camera.getFraming();
        framing.clear();
        framing.add(-place, DepthFloorExample.EYE);
        framing.add(place, DepthFloorExample.EYE);
    }

    /**
     * Runs a step in which the fighters walk away from each other, and the camera frames them.
     *
     * @param stepSeconds The step, in seconds.
     */
    public void part(double stepSeconds)
    {
        walk(stepSeconds, Math.min(place + SPEED * stepSeconds, APART));
    }

    /**
     * Runs a step in which the fighters walk toward each other, and the camera frames them.
     *
     * @param stepSeconds The step, in seconds.
     */
    public void meet(double stepSeconds)
    {
        walk(stepSeconds, Math.max(place - SPEED * stepSeconds, NEAR));
    }

    /**
     * Runs a step that brings the fighters to a distance from the middle, the camera framing them.
     *
     * @param stepSeconds The step, in seconds.
     * @param reached The distance of each fighter from the middle at the end of the step, in meters.
     */
    private void walk(double stepSeconds, double reached)
    {
        camera.capture();
        previous = place;
        place = reached;
        frame();
        camera.update(stepSeconds);
    }

    /**
     * Draws a frame: the projection takes the camera, then everything is drawn through it.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param alpha The presentation factor of the frame, in [0, 1].
     */
    public void render(CommandBuffer commands, double alpha)
    {
        projection.setCameraDolly(camera, alpha, -projection.getReferenceDepth());
        scenery.draw(commands);

        final double x = previous + (place - previous) * alpha;
        fighters.setPosition(left, -x, 0.0, 0.0);
        fighters.setPosition(right, x, 0.0, 0.0);
        fighters.render(commands);
    }

    /**
     * Returns the 2D camera.
     *
     * @return The camera.
     */
    public Camera getCamera()
    {
        return camera;
    }

    /**
     * Returns the projection.
     *
     * @return The projection, its camera the one of the last frame.
     */
    public Projection getProjection()
    {
        return projection;
    }

    /**
     * Returns the distance of each fighter from the middle.
     *
     * @return The distance, in meters, from {@link #NEAR} to {@link #APART}.
     */
    public double getPlace()
    {
        return place;
    }

    /**
     * Releases the images. Idempotent.
     */
    @Override
    public void close()
    {
        if (!image.isReleased())
        {
            scenery.close();
            image.release();
        }
    }
}
