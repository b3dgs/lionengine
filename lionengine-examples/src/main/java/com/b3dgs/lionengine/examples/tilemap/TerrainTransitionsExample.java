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
 * Shapes the borders between grass, mud and water of a layer where every cell is filled, with the terrains of the
 * auto-tiling rules (REQ-MAP-018, REQ-MAP-016, ADR-0318).
 *
 * <p>
 * The map is 24 by 16 tiles of 16 by 16 pixels over the tileset of {@link PondTiles}: grass of no terrain, mud with a
 * puddle, and water. A program writes the whole layer the way a random map does: grass everywhere, a patch of full
 * mud with puddles, then a pond of open water over the east of the patch. Every cell is filled, so the shape of a
 * cell cannot come from its filled neighbors: with terrains, a cell of mud counts as set the neighbors of mud, of water
 * (the mud joins the water) and outside the map, a cell of water those of water and outside, and the grass is never
 * changed. Then {@link TileMap#autoTile()} gives each cell of mud and water the shape of its terrain in one call: the
 * edges of the mud against the grass, the banks of the water against the grass and the mud, the mud full up to the
 * water; a puddle stays where full mud is due and takes the shape of the edge elsewhere. A second call changes
 * nothing.
 * </p>
 *
 * <p>
 * In the update phase, the game lays a path of mud from the east bank of the pond to the east edge of the map, five
 * cells placed with {@link TileMap#place(int, int, int)}: each cell takes its shape and its neighbors of a terrain take
 * theirs. The listener counts every change. In the render phase, the map draws every cell.
 * </p>
 *
 * @since 11.0.0
 */
public final class TerrainTransitionsExample
{
    /** Key of the tileset image, in the game data: 160 by 160 pixels, 10 by 10 tiles. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/pond.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/pond");
    /** Width of the map in tiles. */
    public static final int WIDTH = 24;
    /** Height of the map in tiles. */
    public static final int HEIGHT = 16;
    /** Row of the middle of the mud patch, of the pond and of the path. */
    public static final int ROW = 8;
    /** Column of the middle of the mud patch. */
    public static final int MUD_X = 9;
    /** Column of the middle of the pond. */
    public static final int POND_X = 14;
    /** First column of the path, east of the bank. */
    public static final int PATH_FIRST = 19;
    /** Last column of the path, at the east edge. */
    public static final int PATH_LAST = WIDTH - 1;

    /** Radius of the mud patch, in cells. */
    private static final double MUD_RADIUS = 5.5;
    /** Radius of the pond, in cells. */
    private static final double POND_RADIUS = 4.5;
    /** Spacing of the puddles: a puddle where {@code (3 tx + 5 ty) % 11 == 0}. */
    private static final int PUDDLE_SPACING = 11;
    /** Size of a tile in pixels. */
    private static final int TILE_SIZE = 16;

    /**
     * Private constructor.
     */
    private TerrainTransitionsExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the map, writes and auto-tiles the layer, lays the path, renders one frame, then releases the scene's
     * handle and closes the map.
     *
     * @param resources The resources holding {@link #TILES_IMAGE}.
     * @param textures The texture store of the render backend.
     * @return The counts of the changes and of the puddles kept, two tiles and the commands of the frame.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final SheetGroup scene = new SheetGroup(cache);
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap map = new TileMap(scene, TILES, WIDTH, HEIGHT);
        map.getTileset().setAutoTileRules(PondTiles.createRules());
        write(map);

        // Update phase: the listener counts the changes of each call.
        final int[] changes = new int[1];
        map.setTileChangedListener((tx, ty, oldTile, newTile) -> changes[0]++);
        map.autoTile();
        final int tiled = changes[0];
        changes[0] = 0;
        map.autoTile();
        final int again = changes[0];
        final int kept = countPuddles(map);
        changes[0] = 0;
        for (int tx = PATH_FIRST; tx <= PATH_LAST; tx++)
        {
            map.place(tx, ROW, PondTiles.MUD_FULL);
        }
        final int path = changes[0];

        // Render phase: one command per cell.
        final CommandBuffer commands = new CommandBuffer(WIDTH * TILE_SIZE, HEIGHT * TILE_SIZE, WIDTH * HEIGHT);
        commands.clear();
        map.render(commands, 0, 0, WIDTH * TILE_SIZE, HEIGHT * TILE_SIZE);

        final Result result = new Result(tiled,
                                         again,
                                         path,
                                         kept,
                                         map.get(POND_X - 5, ROW),
                                         map.get(POND_X - 4, ROW),
                                         commands.size());
        scene.release();
        map.close();
        return result;
    }

    /**
     * Writes the layer: grass everywhere, then a patch of full mud with puddles, then a pond of open water.
     *
     * @param map The map, every cell written.
     */
    private static void write(TileMap map)
    {
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                int tile = PondTiles.GRASS + (tx + ty) % 2;
                if (Math.hypot((double) tx - POND_X, (double) ty - ROW) < POND_RADIUS)
                {
                    tile = PondTiles.WATER_FULL;
                }
                else if (Math.hypot((double) tx - MUD_X, (double) ty - ROW) < MUD_RADIUS)
                {
                    final boolean puddle = (tx * 3 + ty * 5) % PUDDLE_SPACING == 0;
                    tile = puddle ? PondTiles.PUDDLE : PondTiles.MUD_FULL;
                }
                map.set(tx, ty, tile);
            }
        }
    }

    /**
     * Counts the puddles of the map.
     *
     * @param map The map.
     * @return The number of cells holding a puddle.
     */
    private static int countPuddles(TileMap map)
    {
        int count = 0;
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                count += map.get(tx, ty) == PondTiles.PUDDLE ? 1 : 0;
            }
        }
        return count;
    }

    /**
     * Result of the example.
     *
     * @param tiled The number of cells changed by the first auto-tiling: the cells of mud and water not full, and the
     *            puddles where full mud is not due; never a cell of grass.
     * @param again The number of cells changed by the second auto-tiling: none.
     * @param path The number of cells changed by the five places: the path and the neighbors it shapes.
     * @param kept The number of puddles kept by the auto-tiling, where full mud is due.
     * @param bank The tile of the mud west of the pond: full mud, the mud joining the water.
     * @param shore The tile of the water at the west of the pond: a bank open to the west.
     * @param commands The number of render commands of the frame: every cell.
     * @since 11.0.0
     */
    public record Result(int tiled,
                         int again,
                         int path,
                         int kept,
                         int bank,
                         int shore,
                         int commands)
    {
        // Value type of the example.
    }
}
