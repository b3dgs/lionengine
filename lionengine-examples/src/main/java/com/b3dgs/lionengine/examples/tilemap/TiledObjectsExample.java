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
package com.b3dgs.lionengine.examples.tilemap;

import java.util.List;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;
import com.b3dgs.lionengine.tilemap.TiledObject;

/**
 * A level drawn in Tiled with its objects: the tile layer and an object layer of spawns, read together
 * (REQ-MAP-010, ADR-0088, ADR-0136).
 *
 * <p>
 * {@code TiledMapLoader.loadLayers} gives the tile maps and the objects of the object layers, in tiles from the
 * bottom-left of the map, Y up, like the cells: the start of the player (a point), the enemies (tile objects, with a
 * custom property {@code kind}) and the goal (a rectangle). The map is placed in the world at {@value #TILE_METERS} m
 * per tile, so an object coordinate {@code c} is {@code c * }{@value #TILE_METERS} meters. Headless; nothing is
 * rendered.
 * </p>
 *
 * @since 11.0.0
 */
public final class TiledObjectsExample
{
    /** The level, in the game data. */
    public static final ResourceKey LEVEL = new ResourceKey("levels/forest.tmj");
    /** Size of a tile in the world, in meters. */
    public static final double TILE_METERS = 0.5;

    /**
     * Private constructor.
     */
    private TiledObjectsExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example.
     *
     * @param resources The resources, holding the level, its tileset and its image.
     * @param textures The textures of the render backend.
     * @return What the level holds.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final SheetGroup scene = new SheetGroup(new ImageCache(resources, textures));
        final TiledLayers level = new TiledMapLoader(resources).loadLayers(scene, LEVEL);
        level.layers().getMaps().get(0).setPlacement(0.0, 0.0, TILE_METERS);

        final TiledObject start = level.getObjects("player").get(0);
        final List<TiledObject> enemies = level.getObjects("enemy");
        final TiledObject goal = level.getObjects("goal").get(0);
        final Result result = new Result(start.x() * TILE_METERS,
                                         start.y() * TILE_METERS,
                                         enemies.size(),
                                         enemies.get(0).getProperty("kind", ""),
                                         goal.getCenterX() * TILE_METERS);
        level.layers().close();
        scene.release();
        return result;
    }

    /**
     * What the level holds.
     *
     * @param startX The start of the player, in meters.
     * @param startY The start of the player, in meters, Y up.
     * @param enemies The number of enemies.
     * @param firstKind The kind of the first enemy.
     * @param goalX The center of the goal, in meters.
     */
    public record Result(double startX, double startY, int enemies, String firstKind, double goalX)
    {
        // Value type of the example.
    }
}
