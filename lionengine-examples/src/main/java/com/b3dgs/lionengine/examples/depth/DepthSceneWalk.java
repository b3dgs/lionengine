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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Walks the camera of {@link DepthSceneExample} with the keys: the scene of pillars and mountains seen from a camera
 * the player moves on the three axes (REQ-DEPTH-002, REQ-DEPTH-003, REQ-DOC-001, ADR-0250, ADR-0254).
 *
 * <p>
 * The camera starts on the axis of the way, {@link #START_HEIGHT} m above the floor, and moves at {@link #SPEED} m
 * per second: {@link DepthKeys#LEFT} and {@link DepthKeys#RIGHT} sideways, {@link DepthKeys#FORWARD} and
 * {@link DepthKeys#BACK} in depth, {@link DepthKeys#RISE} and {@link DepthKeys#SINK} in height. Nothing else is
 * needed to walk through the scene: the camera of the projection is set each frame, between the place it had at the
 * start of the last step and the one it has at its end, and the depth layer places, scales, hides and orders the
 * pillars for it. Walking forward makes each pillar grow until it passes the near limit and disappears; walking
 * sideways moves the near pillars much more than the far ones, and the mountains, 400 m away, hardly at all.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthSceneWalk implements DepthPlay
{
    /** Speed of the camera on each axis, in meters per second. */
    public static final double SPEED = 6.0;
    /** Height of the camera at the start, in meters: half the height of a pillar. */
    public static final double START_HEIGHT = 1.5;

    /** The scene. */
    private final DepthSceneExample scene;
    /** Horizontal position of the camera, in meters. */
    private double x;
    /** Height of the camera, in meters. */
    private double y = START_HEIGHT;
    /** Depth of the camera, in meters. */
    private double z;
    /** Horizontal position of the camera at the start of the last step. */
    private double previousX;
    /** Height of the camera at the start of the last step. */
    private double previousY = START_HEIGHT;
    /** Depth of the camera at the start of the last step. */
    private double previousZ;

    /**
     * Creates the scene and its camera.
     *
     * @param cache The image cache of the game, holding the images of {@link DepthSceneExample} (never
     *            {@code null}).
     */
    public DepthSceneWalk(ImageCache cache)
    {
        super();

        scene = new DepthSceneExample(cache);
    }

    /**
     * Returns the scene.
     *
     * @return The scene.
     */
    public DepthSceneExample getScene()
    {
        return scene;
    }

    /**
     * Returns the horizontal position of the camera at the end of the last step.
     *
     * @return The horizontal position, in meters.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the height of the camera at the end of the last step.
     *
     * @return The height, in meters.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Returns the depth of the camera at the end of the last step.
     *
     * @return The depth, in meters.
     */
    public double getZ()
    {
        return z;
    }

    @Override
    public void update(InputState input, double stepSeconds)
    {
        previousX = x;
        previousY = y;
        previousZ = z;
        final double distance = SPEED * stepSeconds;
        x += DepthKeys.axis(input, DepthKeys.LEFT, DepthKeys.RIGHT) * distance;
        y += DepthKeys.axis(input, DepthKeys.SINK, DepthKeys.RISE) * distance;
        z += DepthKeys.axis(input, DepthKeys.BACK, DepthKeys.FORWARD) * distance;
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        scene.render(commands,
                     previousX + (x - previousX) * alpha,
                     previousY + (y - previousY) * alpha,
                     previousZ + (z - previousZ) * alpha);
    }

    @Override
    public void close()
    {
        scene.close();
    }
}
