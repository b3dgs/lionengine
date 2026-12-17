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

import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * The ground of {@link LearntTilingExample}: its tiles, their collision and the map drawn.
 */
final class LearntGround
{
    /** Size of a tile in pixels. */
    private static final int TILE_SIZE = 16;
    /** Row of the clouds. */
    private static final int CLOUD_Y = 6;
    /** First column of the clouds. */
    private static final int CLOUD_X = 8;
    /** Width of the clouds in cells. */
    private static final int CLOUD_WIDTH = 4;

    /**
     * Private constructor.
     */
    private LearntGround()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the map of the example, its tiles in the given scene, and draws it.
     *
     * @param scene The group of the sheets.
     * @return The map drawn.
     */
    static TileMap create(SheetGroup scene)
    {
        scene.add(LearntTilingExample.TILES, LearntTilingExample.TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap map = new TileMap(scene,
                                        LearntTilingExample.TILES,
                                        LearntTilingExample.WIDTH,
                                        LearntTilingExample.HEIGHT);
        configure(map.getTileset());
        draw(map);
        return map;
    }

    /**
     * Gives the collision of the tiles.
     *
     * @param tileset The tileset of the map.
     */
    private static void configure(Tileset tileset)
    {
        tileset.setCollision(LearntTilingExample.ROCK, TileCollision.SOLID);
        tileset.setCollision(LearntTilingExample.GRASS, TileCollision.SOLID);
        tileset.setCollision(LearntTilingExample.DIRT, TileCollision.SOLID);
        tileset.setCollision(LearntTilingExample.ROOTS, TileCollision.SOLID);
        tileset.setCollision(LearntTilingExample.PLANK, TileCollision.ONE_WAY);
    }

    /**
     * Draws the ground, the ledge and the clouds.
     *
     * @param map The map.
     */
    private static void draw(TileMap map)
    {
        for (int tx = 0; tx < LearntTilingExample.WIDTH; tx++)
        {
            map.set(tx, 0, LearntTilingExample.ROCK, TileOrientation.NONE);
            map.set(tx, 1, tx % 2 == 0 ? LearntTilingExample.DIRT : LearntTilingExample.ROOTS, TileOrientation.NONE);
            map.set(tx, 2, LearntTilingExample.GRASS, TileOrientation.NONE);
        }
        final int ledgeEnd = LearntTilingExample.LEDGE_X + LearntTilingExample.LEDGE_WIDTH;
        for (int tx = LearntTilingExample.LEDGE_X; tx < ledgeEnd; tx++)
        {
            map.set(tx, LearntTilingExample.LEDGE_Y, LearntTilingExample.PLANK, TileOrientation.NONE);
        }
        for (int tx = CLOUD_X; tx < CLOUD_X + CLOUD_WIDTH; tx++)
        {
            map.set(tx, CLOUD_Y, LearntTilingExample.CLOUD, TileOrientation.NONE);
        }
    }
}
