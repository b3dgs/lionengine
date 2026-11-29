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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Destroys a tile of a platform: the tile is emptied, its neighbors take their new end tiles from auto-tiling rules,
 * each change is reported to the tile-changed listener, and the next frame draws the hole (REQ-MAP-006, REQ-MAP-007,
 * REQ-MAP-002, ADR-0009, ADR-0032, ADR-0089).
 *
 * <p>
 * The map is 8 by 3 tiles of 16 by 16 pixels, with a platform of five tiles on the middle row, columns 1 to 5: a left
 * end, three middle tiles and a right end. The rules are given in code ({@link PlatformTiles#createRules()}) and
 * attached to the tileset; they look only at the east and west neighbors (the care mask), so a platform tile with a
 * hole on its east side becomes a right end and one with a hole on its west side a left end. A map loaded from Tiled
 * gets the same rules from the file named by the tileset property {@code autotile} ({@code lionengine.autotile},
 * ADR-0032).
 * </p>
 *
 * <p>
 * In the update phase, the game destroys the middle tile, {@code (3, 1)}: the map empties it, then re-evaluates its
 * non-empty neighbors, from north clockwise: {@code (4, 1)} becomes a left end, {@code (2, 1)} a right end. The
 * listener, called synchronously for each change with the cell, the old and the new tile, is where a game would update
 * what depends on the tiles (an effect, a score); it must not change the map itself. In the render phase, the map
 * draws the four remaining tiles.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileMapDestroyExample
{
    /** Key of the tileset image, in the game data: 48 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/platform.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/platform");
    /** Width of the map in tiles. */
    public static final int WIDTH = 8;
    /** Height of the map in tiles. */
    public static final int HEIGHT = 3;
    /** Row of the platform, from {@code 0} at the bottom. */
    public static final int ROW = 1;
    /** Column of the destroyed tile. */
    public static final int DESTROYED = 3;

    /** Size of a tile in pixels. */
    private static final int TILE_SIZE = 16;
    /** First column of the platform. */
    private static final int FIRST = 1;
    /** Last column of the platform. */
    private static final int LAST = 5;
    /** Initial capacity of the command buffer. */
    private static final int CAPACITY = 16;

    /**
     * Private constructor.
     */
    private TileMapDestroyExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the map, destroys the middle tile of the platform, renders one frame, then releases the scene's handle
     * and closes the map.
     *
     * @param resources The resources holding {@link #TILES_IMAGE}.
     * @param textures The texture store of the render backend.
     * @return The changes and the commands of the frame.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final SheetGroup scene = new SheetGroup(cache);
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap map = new TileMap(scene, TILES, WIDTH, HEIGHT);
        for (int tx = FIRST; tx <= LAST; tx++)
        {
            map.set(tx, ROW, PlatformTiles.MIDDLE);
        }
        map.set(FIRST, ROW, PlatformTiles.LEFT_END);
        map.set(LAST, ROW, PlatformTiles.RIGHT_END);
        map.getTileset().setAutoTileRules(PlatformTiles.createRules());

        // Update phase: the listener receives the destroyed cell first, then each neighbor that changed.
        final int[] changes = new int[1];
        map.setTileChangedListener((tx, ty, oldTile, newTile) -> changes[0]++);
        map.destroy(DESTROYED, ROW);

        // Render phase: the hole is drawn at once.
        final CommandBuffer commands = new CommandBuffer(WIDTH * TILE_SIZE, HEIGHT * TILE_SIZE, CAPACITY);
        commands.clear();
        map.render(commands, 0, 0, WIDTH * TILE_SIZE, HEIGHT * TILE_SIZE);

        final Result result = new Result(changes[0],
                                         map.get(DESTROYED - 1, ROW),
                                         map.get(DESTROYED + 1, ROW),
                                         map.isEmpty(DESTROYED, ROW),
                                         commands.size());
        scene.release();
        map.close();
        return result;
    }

    /**
     * Result of the example.
     *
     * @param changes The number of cells reported to the listener: the destroyed cell and its two changed neighbors.
     * @param west The tile west of the hole.
     * @param east The tile east of the hole.
     * @param hole {@code true} if the destroyed cell is empty.
     * @param commands The number of render commands of the frame: the remaining platform tiles.
     * @since 11.0.0
     */
    public record Result(int changes, int west, int east, boolean hole, int commands)
    {
        // Value type of the example.
    }
}
