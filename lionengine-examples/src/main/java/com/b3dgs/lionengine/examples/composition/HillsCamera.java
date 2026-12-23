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
 * The camera of {@link PlatformGameExample}: one view over the whole frame, following the hero through the world
 * follow lookup, kept inside the map.
 */
final class HillsCamera
{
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

    /**
     * Creates the camera, following the hero from its start.
     *
     * @param hero The world of the hero.
     * @param map The tile map, placed at the origin with tiles of 1 meter.
     */
    HillsCamera(HillsHero hero, TileMap map)
    {
        super();

        camera = new Camera(PlatformGameExample.WIDTH, PlatformGameExample.HEIGHT, PlatformGameExample.VIEW_WIDTH);
        camera.getBounds().set(0.0, 0.0, map.getWidth(), map.getHeight());
        final CameraFollow follow = camera.getFollow();
        follow.setLookup(new WorldFollowLookup(hero.getWorld(), hero.getTransformables()));
        follow.setDeadZone(DEAD_WIDTH, DEAD_HEIGHT);
        follow.setTimeConstant(SMOOTHING);
        follow.start(hero.getId());
        camera.snap();
        views = new Views(List.of(new View(camera,
                                           new Viewport(0, 0, PlatformGameExample.WIDTH, PlatformGameExample.HEIGHT))));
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
     * Returns the views.
     *
     * @return The views.
     */
    Views getViews()
    {
        return views;
    }
}
