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
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;

/**
 * A lake painted in Tiled with the terrain brush of a corner wang set: the tileset gives the terrain rules of its wang
 * set, without a rules file, the auto-tiling keeps the painting and shapes the canal the game digs (REQ-MAP-019,
 * REQ-MAP-018, ADR-0318, ADR-0319).
 *
 * <p>
 * The map {@link #MAP} and its tileset {@code wang/shore.tsj}, packaged with the classes under {@link #ROOT}
 * ({@link #createResources()}), hold 20 by 12 cells of 16 pixels and 18 tiles. The tileset has no property
 * {@code autotile}: {@code TiledMapLoader} reads the terrain rules of its first wang set, {@code shore}, of type
 * {@code corner} and of two colors. The grass, the first color, is the terrain {@code 0}: tile {@code 0} and its
 * variant {@code 17}, with flowers. The water, the second color, is the terrain {@code 1}: the tiles {@code 1} to
 * {@code 15}, tile {@code k} showing water at its top-right corner for bit {@code 0} of {@code k}, at its bottom-right
 * corner for bit {@code 1}, at its bottom-left corner for bit {@code 2} and at its top-left corner for bit {@code 3},
 * and {@code 16}, with waves, a variant of the open water {@link #OPEN_WATER}. The grass joins the water, so only the
 * water draws the shore: one rule for the grass, one per shape of a cell of water with a corner of water, 31. A
 * tileset of more than one wang set names the one to read with its property {@code autotile.wangset}; a tileset with
 * the property {@code autotile} reads its rules file and no wang set.
 * </p>
 *
 * <p>
 * The map was painted vertex by vertex, the way Tiled paints a corner set: {@link TileMap#autoTile()} changes no cell,
 * the rules read giving each cell the tile Tiled painted, and the waves and flowers stay. In the update phase, the game
 * digs a canal two cells wide from the east bank of the lake to the east edge of the map, its cells placed with
 * {@link TileMap#place(int, int, int)}: the north row of the canal takes the shore of its north side, the south row the
 * shore of its south side, and the bank opens to the canal; the listener counts every change. In the render phase, the
 * map draws every cell. Headless; the commands are recorded, nothing is shown.
 * </p>
 *
 * @since 11.0.0
 */
public final class TiledWangSetExample
{
    /** Folder of the packaged files of the example, the root of its resources. */
    public static final String ROOT = "com/b3dgs/lionengine/examples/tilemap";
    /** The Tiled map. */
    public static final ResourceKey MAP = new ResourceKey("wang/shore.tmj");
    /** The tile of open water: four corners of water. */
    public static final int OPEN_WATER = 15;
    /** First column of the canal, east of the bank. */
    public static final int CANAL_FIRST = 14;
    /** Row of the south side of the canal, from the bottom. */
    public static final int CANAL_SOUTH = 5;
    /** Row of the north side of the canal, from the bottom. */
    public static final int CANAL_NORTH = CANAL_SOUTH + 1;
    /** Column of the cells of the canal returned by the example. */
    public static final int CANAL_X = 16;
    /** Column of the bank of the lake, west of the canal. */
    public static final int BANK_X = CANAL_FIRST - 1;

    /** The tile of the waves, a variant of the open water. */
    private static final int WAVES = 16;

    /**
     * Private constructor.
     */
    private TiledWangSetExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the resources of the example: the files of {@link #ROOT}, packaged with the classes.
     *
     * @return The resources holding {@link #MAP}, its tileset and its image.
     */
    public static Resources createResources()
    {
        return new Resources(new ClassPathProvider(TiledWangSetExample.class.getClassLoader(), ROOT));
    }

    /**
     * Runs the example: loads the map, auto-tiles it, digs the canal, renders one frame, then closes the map and
     * releases the scene's handle.
     *
     * @param resources The resources, holding the map, its tileset and its image.
     * @param cache The image cache of the game, over the same resources.
     * @return The rules read, the changes, some tiles and the commands of the frame.
     */
    public static Result run(Resources resources, ImageCache cache)
    {
        final SheetGroup scene = new SheetGroup(cache);
        final TileMap map = new TiledMapLoader(resources).load(scene, MAP);
        final AutoTileRules rules = map.getTileset().getAutoTileRules();

        // Update phase: the listener counts the changes of each step.
        final int[] changes = new int[1];
        map.setTileChangedListener((tx, ty, oldTile, newTile) -> changes[0]++);
        map.autoTile();
        final int tiled = changes[0];
        final int waves = count(map, WAVES);
        changes[0] = 0;
        for (int tx = CANAL_FIRST; tx < map.getWidth(); tx++)
        {
            map.place(tx, CANAL_SOUTH, OPEN_WATER);
            map.place(tx, CANAL_NORTH, OPEN_WATER);
        }
        final int canal = changes[0];

        // Render phase: one command per cell.
        final int width = map.getWidth() * map.getTileWidth();
        final int height = map.getHeight() * map.getTileHeight();
        final CommandBuffer commands = new CommandBuffer(width, height, map.getWidth() * map.getHeight());
        map.render(commands, 0, 0, width, height);

        final Result result = new Result(rules.size(),
                                         tiled,
                                         waves,
                                         canal,
                                         map.get(CANAL_X, CANAL_NORTH),
                                         map.get(CANAL_X, CANAL_SOUTH),
                                         map.get(BANK_X, CANAL_NORTH),
                                         commands.size());
        map.close();
        scene.release();
        return result;
    }

    /**
     * Counts the cells of a tile.
     *
     * @param map The map.
     * @param tile The tile.
     * @return The number of cells holding the tile.
     */
    private static int count(TileMap map, int tile)
    {
        int count = 0;
        for (int ty = 0; ty < map.getHeight(); ty++)
        {
            for (int tx = 0; tx < map.getWidth(); tx++)
            {
                count += map.get(tx, ty) == tile ? 1 : 0;
            }
        }
        return count;
    }

    /**
     * Result of the example.
     *
     * @param rules The number of rules read from the wang set: one of the grass, 31 of the water.
     * @param tiled The number of cells changed by the auto-tiling of the painted map: none.
     * @param waves The number of cells of waves kept by the auto-tiling, where open water is due.
     * @param canal The number of changes of the places of the canal: its cells and the bank they open.
     * @param north A cell of the north row of the canal: water at its two bottom corners, the shore to the north.
     * @param south A cell of the south row of the canal: water at its two top corners, the shore to the south.
     * @param bank The cell of the bank west of the north row of the canal: open to the canal.
     * @param commands The number of render commands of the frame: every cell.
     * @since 11.0.0
     */
    public record Result(int rules, int tiled, int waves, int canal, int north, int south, int bank, int commands)
    {
        // Value type of the example.
    }
}
