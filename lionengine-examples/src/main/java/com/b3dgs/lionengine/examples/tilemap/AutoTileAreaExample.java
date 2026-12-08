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
 * Auto-tiles a lake drawn by a program at once, then places and destroys water cells with their neighbors
 * (REQ-MAP-016, REQ-MAP-006, REQ-MAP-007, ADR-0089, ADR-0272, ADR-0275).
 *
 * <p>
 * The map is 20 by 15 tiles of 16 by 16 pixels over a tileset of 47 shapes of water and one plain water tile
 * ({@link LakeTiles}). A program draws a lake from a seed, a disc of radius 5 cells around {@code (10, 7)} with a
 * ragged shore, in plain water, the way a random map or a fog layer is written; then {@link TileMap#autoTile()} gives
 * every water cell the shape of its neighbors in one call: shores, corners and open water. A second call changes
 * nothing, since the map follows the rules; {@link TileMap#autoTile(int, int, int, int)} does the same for an area
 * only, when a program rewrites a part of a layer.
 * </p>
 *
 * <p>
 * In the update phase, the game digs a channel east of the lake, four cells placed with
 * {@link TileMap#place(int, int, int)}: each cell takes its shape and its water neighbors take theirs, the reverse of
 * {@link TileMap#destroy(int, int)}; then it destroys the middle of the lake, an island, whose 8 neighbors become
 * shores. The listener counts every change, in the order of the visits. In the render phase, the map draws the water
 * cells.
 * </p>
 *
 * @since 11.0.0
 */
public final class AutoTileAreaExample
{
    /** Key of the tileset image, in the game data: 128 by 96 pixels, 8 by 6 tiles. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/lake.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/lake");
    /** Width of the map in tiles. */
    public static final int WIDTH = 20;
    /** Height of the map in tiles. */
    public static final int HEIGHT = 15;
    /** Horizontal coordinate of the middle of the lake, the island. */
    public static final int CENTER_X = 10;
    /** Vertical coordinate of the middle of the lake, the island. */
    public static final int CENTER_Y = 7;
    /** Row of the channel. */
    public static final int CHANNEL_ROW = CENTER_Y;
    /** First column of the channel, beyond the shore. */
    public static final int CHANNEL_FIRST = 16;
    /** Last column of the channel, at the east edge. */
    public static final int CHANNEL_LAST = WIDTH - 1;

    /** Seed of the lake. */
    private static final long SEED = 42L;
    /** Radius of the lake, in cells. */
    private static final double RADIUS = 5.0;
    /** Size of a tile in pixels. */
    private static final int TILE_SIZE = 16;
    /** Initial capacity of the command buffer. */
    private static final int CAPACITY = 128;

    /**
     * Private constructor.
     */
    private AutoTileAreaExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the map, draws and auto-tiles the lake, digs the channel, destroys the island, renders one frame, then
     * releases the scene's handle and closes the map.
     *
     * @param resources The resources holding {@link #TILES_IMAGE}.
     * @param textures The texture store of the render backend.
     * @return The counts of the changes, the tile north of the island and the commands of the frame.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final SheetGroup scene = new SheetGroup(cache);
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap map = new TileMap(scene, TILES, WIDTH, HEIGHT);
        map.getTileset().setAutoTileRules(LakeTiles.createRules());
        final int lake = LakeTiles.drawLake(map, CENTER_X, CENTER_Y, RADIUS, SEED);

        // Update phase: the listener counts the changes of each call.
        final int[] changes = new int[1];
        map.setTileChangedListener((tx, ty, oldTile, newTile) -> changes[0]++);
        map.autoTile();
        final int tiled = changes[0];
        changes[0] = 0;
        map.autoTile();
        final int again = changes[0];
        changes[0] = 0;
        for (int tx = CHANNEL_FIRST; tx <= CHANNEL_LAST; tx++)
        {
            map.place(tx, CHANNEL_ROW, LakeTiles.WATER);
        }
        final int channel = changes[0];
        changes[0] = 0;
        map.destroy(CENTER_X, CENTER_Y);
        final int island = changes[0];

        // Render phase: one command per water cell.
        final CommandBuffer commands = new CommandBuffer(WIDTH * TILE_SIZE, HEIGHT * TILE_SIZE, CAPACITY);
        commands.clear();
        map.render(commands, 0, 0, WIDTH * TILE_SIZE, HEIGHT * TILE_SIZE);

        final Result result = new Result(lake,
                                         tiled,
                                         again,
                                         channel,
                                         island,
                                         map.get(CENTER_X, CENTER_Y + 1),
                                         commands.size());
        scene.release();
        map.close();
        return result;
    }

    /**
     * Result of the example.
     *
     * @param lake The number of water cells drawn.
     * @param tiled The number of cells changed by the first auto-tiling: every water cell, plain water being no shape.
     * @param again The number of cells changed by the second auto-tiling: none.
     * @param channel The number of cells changed by the four places: the channel cells and the shore cells they join.
     * @param island The number of cells changed by the destroy: the island and its 8 neighbors.
     * @param north The tile north of the island, a shore whose south side is open.
     * @param commands The number of render commands of the frame: the water cells.
     * @since 11.0.0
     */
    public record Result(int lake,
                         int tiled,
                         int again,
                         int channel,
                         int island,
                         int north,
                         int commands)
    {
        // Value type of the example.
    }
}
