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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import java.util.List;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraFollow;
import com.b3dgs.lionengine.composition.WorldFollowLookup;
import com.b3dgs.lionengine.composition.view.View;
import com.b3dgs.lionengine.composition.view.Views;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The camera of the game: one view over the whole frame, following the fox, kept inside the level.
 *
 * <p>
 * The camera shows {@link #VIEW_WIDTH} meters across the {@link Platformer#WIDTH} pixels of the frame: 32 pixels per
 * meter, the size of a tile. It follows the fox through a {@link WorldFollowLookup}, which reads the position of the
 * fox in the world at each step; the fox moves freely inside a dead zone around the center before the camera moves,
 * and the camera catches up smoothly, the same at any step rate. Its bounds keep it inside the map, so nothing outside
 * the level is shown.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlatformerCamera
{
    /** View width, in meters: 20 tiles. */
    public static final double VIEW_WIDTH = 20.0;
    /** Width of the dead zone, a part of the view width. */
    private static final double DEAD_WIDTH = 0.1;
    /** Height of the dead zone, a part of the view height. */
    private static final double DEAD_HEIGHT = 0.3;
    /** Time constant of the follow, in seconds. */
    private static final double SMOOTHING = 0.1;

    /** The camera. */
    private final Camera camera;
    /** The views: one, over the whole frame. */
    private final Views views;

    // #region camera
    /**
     * Creates the camera, centered on the fox at once.
     *
     * @param world The world of the fox.
     * @param fox The ID of the fox, alive in the world.
     * @param map The tile map of the level, placed at the origin with tiles of 1 meter.
     */
    public PlatformerCamera(LevelWorld world, long fox, TileMap map)
    {
        super();

        camera = new Camera(Platformer.WIDTH, Platformer.HEIGHT, VIEW_WIDTH);
        camera.getBounds().set(0.0, 0.0, map.getWidth(), map.getHeight());
        final CameraFollow follow = camera.getFollow();
        follow.setLookup(new WorldFollowLookup(world.getWorld(), world.getTransformables()));
        follow.setDeadZone(DEAD_WIDTH, DEAD_HEIGHT);
        follow.setTimeConstant(SMOOTHING);
        follow.start(fox);
        camera.snap();
        views = new Views(List.of(new View(camera, new Viewport(0, 0, Platformer.WIDTH, Platformer.HEIGHT))));
    }
    // #endregion camera

    /**
     * Returns the camera.
     *
     * @return The camera.
     */
    public Camera getCamera()
    {
        return camera;
    }

    /**
     * Returns the views, for the scene.
     *
     * @return The views.
     */
    public Views getViews()
    {
        return views;
    }
}
