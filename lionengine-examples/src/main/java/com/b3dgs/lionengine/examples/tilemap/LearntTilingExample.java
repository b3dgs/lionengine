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
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileAdjacency;
import com.b3dgs.lionengine.tilemap.TileBlock;
import com.b3dgs.lionengine.tilemap.TileChangedListener;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TileFill;
import com.b3dgs.lionengine.tilemap.TileFillResult;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Learnt tiling and blocks, headless (REQ-MAP-024, REQ-MAP-025, ADR-0434): the neighbour pairs of a ground are learnt
 * from the map itself; a hole is dug through its grass, its dirt and a plank of its ledge, then filled back from the
 * collision of each erased cell, every pair of the filled cells seen in the map; then the ledge is cut as a block with
 * named sides and put further on, the second ledge meeting nothing but air.
 *
 * <p>
 * The map is {@value #WIDTH} by {@value #HEIGHT} cells of 16 pixels, rows from the bottom: rock on row {@code 0}, dirt
 * and roots alternating on row {@code 1}, grass on row {@code 2}, a ledge of three planks on row {@value #LEDGE_Y},
 * clouds above. Rock, dirt, roots and grass are solid, so the four share one class: only the learnt pairs tell the
 * fill which goes where.
 * </p>
 */
public final class LearntTilingExample
{
    /** Key of the image of the tiles: {@value #TILE_COUNT} tiles of 16 pixels on one row. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/learnt.png");
    /** Id of the tile sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/learnt");
    /** Number of tiles of the sheet. */
    public static final int TILE_COUNT = 6;
    /** Tile of rock, solid. */
    public static final int ROCK = 0;
    /** Tile of grass, solid. */
    public static final int GRASS = 1;
    /** Tile of dirt, solid. */
    public static final int DIRT = 2;
    /** Tile of dirt with roots, solid. */
    public static final int ROOTS = 3;
    /** Tile of cloud, without collision. */
    public static final int CLOUD = 4;
    /** Tile of plank, one way. */
    public static final int PLANK = 5;
    /** Width of the map in cells. */
    public static final int WIDTH = 16;
    /** Height of the map in cells. */
    public static final int HEIGHT = 8;
    /** Row of the ledge. */
    public static final int LEDGE_Y = 4;
    /** First column of the ledge. */
    public static final int LEDGE_X = 2;
    /** Width of the ledge in cells. */
    public static final int LEDGE_WIDTH = 3;
    /** First column of the ledge put. */
    public static final int PUT_X = 10;
    /** First column of the hole. */
    public static final int HOLE_X = 3;
    /** First row of the hole. */
    public static final int HOLE_Y = 1;
    /** Width of the hole in cells. */
    public static final int HOLE_WIDTH = 4;
    /** Height of the hole in cells. */
    public static final int HOLE_HEIGHT = 4;
    /** Seed of the fill. */
    public static final long SEED = 42L;

    /** Side name of the open air beside a ledge. */
    private static final String AIR = "air";

    /**
     * Private constructor.
     */
    private LearntTilingExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Learns the map, digs a hole and fills it back, then puts a copy of the ledge; once, headless.
     *
     * @param resources The resources holding the image of the tiles.
     * @param textures The texture store.
     * @return The result.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final SheetGroup scene = new SheetGroup(cache);
        final TileMap map = LearntGround.create(scene);

        // Learn the pairs of the map as drawn.
        final TileClasses classes = new TileClasses(map.getTileset());
        final TileAdjacency adjacency = new TileAdjacency(classes);
        adjacency.learn(map);

        // Dig the hole, keeping the class of each erased cell: rows from the bottom, each from the left.
        final int[] hole = new int[HOLE_WIDTH * HOLE_HEIGHT];
        final int[] before = new int[hole.length];
        for (int i = 0; i < hole.length; i++)
        {
            final int tx = HOLE_X + i % HOLE_WIDTH;
            final int ty = HOLE_Y + i / HOLE_WIDTH;
            before[i] = TileClasses.valueAt(map, tx, ty);
            hole[i] = classes.classOf(before[i]);
            map.set(tx, ty, TileMap.EMPTY, TileOrientation.NONE);
        }

        // Fill it back: the same seed gives the same cells.
        final TileFillResult filled = new TileFill(adjacency).fill(map,
                                                                   HOLE_X,
                                                                   HOLE_Y,
                                                                   HOLE_WIDTH,
                                                                   HOLE_HEIGHT,
                                                                   hole,
                                                                   SEED);
        int restored = 0;
        for (int i = 0; i < hole.length; i++)
        {
            if (TileClasses.valueAt(map, HOLE_X + i % HOLE_WIDTH, HOLE_Y + i / HOLE_WIDTH) == before[i])
            {
                restored++;
            }
        }

        // Cut the ledge as a block with named sides, and put it further on the same row.
        final TileBlock ledge = TileBlock.cut("ledge", map, null, LEDGE_X, LEDGE_Y, LEDGE_WIDTH, 1)
                                         .withSide(TileSides.LEFT, AIR)
                                         .withSide(TileSides.RIGHT, AIR);
        final int[] changes = new int[1];
        final TileChangedListener counter = (tx, ty, oldTile, newTile) -> changes[0]++;
        map.addTileChangedListener(counter);
        ledge.put(map, null, PUT_X, LEDGE_Y);
        map.removeTileChangedListener(counter);

        final Result result = new Result(filled.getChanged(),
                                         filled.getReported(),
                                         restored,
                                         changes[0],
                                         ledge.meets(TileSides.RIGHT, ledge),
                                         map.get(PUT_X + LEDGE_WIDTH - 1, LEDGE_Y));
        scene.release();
        map.close();
        return result;
    }

    /**
     * Result of the example.
     *
     * @param filled The number of cells the fill changed.
     * @param reported The number of cells the fill reported (a pair never seen).
     * @param restored The number of cells of the hole holding their value before the hole was dug.
     * @param put The number of cells the block changed.
     * @param meets {@code true} if the right side of the ledge meets the left side of another ledge.
     * @param end The tile at the last cell of the ledge put.
     */
    public record Result(int filled, int reported, int restored, int put, boolean meets, int end)
    {
        // Value type of the example.
    }
}
