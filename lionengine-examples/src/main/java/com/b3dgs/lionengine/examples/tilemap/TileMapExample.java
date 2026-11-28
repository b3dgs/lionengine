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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Creates a tile map over a tileset, edits it by tile coordinates, reads it back, then closes it after its scene
 * released the tileset (REQ-MAP-001, REQ-MAP-003, REQ-RES-003, ADR-0028, ADR-0086).
 *
 * <p>
 * A scene adds the tileset to a {@link SheetGroup}, like any sprite sheet: here an image of two tiles of 16 by 16
 * pixels, the ground ({@link #GROUND}, cell {@code 0}) and a platform ({@link #PLATFORM}, cell {@code 1}). It creates a
 * {@link TileMap} of 10 by 4 tiles with the group and the id of the sheet; the map is empty ({@link TileMap#EMPTY}) and
 * holds its own handle on the group. Tile coordinates start at the bottom-left cell with Y up: the scene fills the
 * bottom row with ground, puts a platform of four tiles on the third row, and digs a hole in the ground by clearing a
 * cell. A cell outside the map would throw an {@link IndexOutOfBoundsException}.
 * </p>
 *
 * <p>
 * On exit, the scene releases its handle on the group and closes the map; the tileset image leaves the cache with the
 * last of the two, whichever comes first.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileMapExample
{
    /** Key of the tileset image, in the game data: 32 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/ground.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/ground");
    /** Tile of the ground: the first cell of the tileset. */
    public static final int GROUND = 0;
    /** Tile of the platform: the second cell of the tileset. */
    public static final int PLATFORM = 1;
    /** Width of the map in tiles. */
    public static final int WIDTH = 10;
    /** Height of the map in tiles. */
    public static final int HEIGHT = 4;
    /** Horizontal tile coordinate of the hole in the ground. */
    public static final int HOLE = 7;
    /** Row of the platform, from {@code 0} at the bottom. */
    public static final int PLATFORM_ROW = 2;
    /** First column of the platform. */
    public static final int PLATFORM_START = 3;

    /** Size of a tile in pixels. */
    private static final int TILE_SIZE = 16;
    /** Length of the platform in tiles. */
    private static final int PLATFORM_LENGTH = 4;

    /**
     * Private constructor.
     */
    private TileMapExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the map, edits it, reads it back, then releases the scene's handle and closes the map.
     *
     * @param resources The resources holding {@link #TILES_IMAGE}.
     * @param textures The texture store of the render backend.
     * @return What the map holds and the number of cached images after the scene and at the end.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final SheetGroup scene = new SheetGroup(cache);
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));

        final TileMap map = new TileMap(scene, TILES, WIDTH, HEIGHT);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 0, GROUND);
        }
        for (int tx = PLATFORM_START; tx < PLATFORM_START + PLATFORM_LENGTH; tx++)
        {
            map.set(tx, PLATFORM_ROW, PLATFORM);
        }
        map.clear(HOLE, 0);

        final int tiles = countTiles(map);
        final int platform = map.get(PLATFORM_START, PLATFORM_ROW);
        final boolean hole = map.isEmpty(HOLE, 0);
        final int tileWidth = map.getTileWidth();

        scene.release();
        final int cachedAfterScene = cache.size();
        map.close();
        return new Result(tileWidth, tiles, platform, hole, cachedAfterScene, cache.size());
    }

    /**
     * Counts the cells holding a tile.
     *
     * @param map The map.
     * @return The number of cells that are not empty.
     */
    private static int countTiles(TileMap map)
    {
        int count = 0;
        for (int ty = 0; ty < map.getHeight(); ty++)
        {
            for (int tx = 0; tx < map.getWidth(); tx++)
            {
                if (!map.isEmpty(tx, ty))
                {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Result of the example.
     *
     * @param tileWidth The width of a tile in pixels, the cell width of the tileset.
     * @param tiles The number of cells holding a tile: the ground but the hole, and the platform.
     * @param platform The tile at the first cell of the platform.
     * @param hole {@code true} if the cleared cell of the ground is empty.
     * @param cachedAfterScene The number of cached images once the scene released its handle, the map still holding
     *            its own.
     * @param cachedAtEnd The number of cached images once the map is closed.
     * @since 11.0.0
     */
    public record Result(int tileWidth, int tiles, int platform, boolean hole, int cachedAfterScene, int cachedAtEnd)
    {
        // Value type of the example.
    }
}
