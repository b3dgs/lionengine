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
package com.b3dgs.lionengine.examples.dynamics;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * The map of {@link SledgeHillExample}, of tiles of 1 m: its ground at {@link SledgeHillExample#GROUND}, a hill at the
 * left whose top is at {@link SledgeHillExample#HILL}, made of slope tiles, and a one-way plank whose top is at
 * {@link SledgeHillExample#PLANK} (REQ-MAP-014, ADR-0591).
 *
 * @since 11.0.0
 */
final class SledgeHillMap
{
    /** The image of the tiles. */
    static final ResourceKey TILES_IMAGE = new ResourceKey("images/sledge-tiles.png");
    /** The key of the tiles. */
    private static final ResourceKey TILES_KEY = new ResourceKey("tiles/sledge");
    /** The solid tile. */
    private static final int ROCK = 0;
    /** The low half of the slope. */
    private static final int LOW = 1;
    /** The high half of the slope. */
    private static final int HIGH = 2;
    /** The one-way tile. */
    private static final int WOOD = 3;
    /** Size of a tile, in pixels. */
    private static final int TILE_SIZE = 16;
    /** Width of the map, in tiles. */
    private static final int WIDTH = 24;
    /** Height of the map, in tiles. */
    private static final int HEIGHT = 8;
    /** Columns of the top of the hill. */
    private static final int TOP = 2;
    /** Columns of a slope of one tile high. */
    private static final int RUN = 2;
    /** First column of the plank. */
    private static final int PLANK_LEFT = 17;
    /** Columns of the plank. */
    private static final int PLANK_WIDTH = 3;
    /** Height of a slope at the middle of the hill side, in tiles. */
    private static final double MIDDLE = 0.5;

    /** The images of the map. */
    private final SheetGroup scene;
    /** The tiles. */
    private final TileMap tiles;

    /**
     * Creates the map.
     *
     * @param cache The image cache of the game, its resources holding {@link #TILES_IMAGE}.
     */
    SledgeHillMap(ImageCache cache)
    {
        super();

        scene = new SheetGroup(cache);
        scene.add(TILES_KEY, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        tiles = create(scene);
    }

    /**
     * Creates the map: the ground, the hill, its slope falling one tile over two, and the plank.
     *
     * @param scene The images.
     * @return The map.
     */
    private static TileMap create(SheetGroup scene)
    {
        final TileMap map = new TileMap(scene, TILES_KEY, WIDTH, HEIGHT);
        final Tileset tileset = map.getTileset();
        tileset.setCollision(ROCK, TileCollision.SOLID);
        tileset.setCollision(WOOD, TileCollision.ONE_WAY);
        tileset.setSlope(LOW, 0.0, MIDDLE);
        tileset.setSlope(HIGH, MIDDLE, 1.0);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            final int step = Math.max(0, tx - TOP) / RUN;
            final int height = Math.max(1, (int) SledgeHillExample.HILL - step);
            for (int ty = 0; ty < height; ty++)
            {
                map.set(tx, ty, ROCK);
            }
            if (tx >= TOP && tx < SledgeHillExample.FOOT_X)
            {
                map.set(tx, height - 1, tx % RUN == 0 ? HIGH : LOW, TileOrientation.FLIP_HORIZONTAL);
            }
        }
        for (int i = 0; i < PLANK_WIDTH; i++)
        {
            map.set(PLANK_LEFT + i, (int) SledgeHillExample.PLANK - 1, WOOD);
        }
        map.setPlacement(0.0, 0.0, 1.0);
        return map;
    }

    /**
     * Returns the tiles.
     *
     * @return The tiles.
     */
    TileMap getTiles()
    {
        return tiles;
    }

    /**
     * Releases the images and closes the tiles.
     */
    void close()
    {
        scene.release();
        tiles.close();
    }
}
