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
package com.b3dgs.lionengine.examples.composition;

import java.util.List;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraFollow;
import com.b3dgs.lionengine.composition.WorldFollowLookup;
import com.b3dgs.lionengine.composition.view.View;
import com.b3dgs.lionengine.composition.view.Views;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The view of {@link LevelSceneExample}: one camera over the whole frame, kept inside the map, following the runner.
 */
final class LevelSceneView
{
    /** The camera. */
    private final Camera camera = new Camera(LevelSceneExample.WIDTH,
                                             LevelSceneExample.HEIGHT,
                                             LevelSceneExample.VIEW_WIDTH);
    /** The views of the scene. */
    private final Views views = new Views(List.of(new View(camera,
                                                           new Viewport(0,
                                                                        0,
                                                                        LevelSceneExample.WIDTH,
                                                                        LevelSceneExample.HEIGHT))));

    /**
     * Creates the view, centered on the runner.
     *
     * @param world The world of the runner.
     * @param runner The runner.
     * @param map The tile map of the level, the bounds of the camera.
     */
    LevelSceneView(LevelSceneWorld world, long runner, TileMap map)
    {
        super();

        camera.getBounds().set(0.0, 0.0, map.getWidth(), map.getHeight());
        final CameraFollow follow = camera.getFollow();
        follow.setLookup(new WorldFollowLookup(world.getWorld(), world.getTransformables()));
        follow.start(runner);
        camera.snap();
    }

    /**
     * Returns the camera.
     *
     * @return The camera.
     */
    Camera getCamera()
    {
        return camera;
    }

    /**
     * Returns the views of the scene.
     *
     * @return The views.
     */
    Views getViews()
    {
        return views;
    }
}
