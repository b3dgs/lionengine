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
package com.b3dgs.lionengine.tilemap;

import java.util.Arrays;

import com.b3dgs.lionengine.RandomSource;

/**
 * A rule set of 47 shapes and its reference, computed apart from {@link AutoTileRules#match(int)} and from
 * {@link TileMap} (REQ-MAP-016, ADR-0275): the shape of a filled cell is its mask of 8 neighbors with each corner kept
 * only when the two sides beside it are filled, which leaves 47 masks; the tile of a shape is its rank among them, in
 * increasing order. A neighbor outside the layer counts as filled, as in the map.
 */
final class BlobTiles
{
    /** Number of shapes. */
    static final int SHAPES = 47;
    /** Number of tiles of the tileset of the tests: the 47 shapes and one tile placed before the rules apply. */
    static final int TILE_COUNT = 48;
    /** The tile placed before the rules apply, not a shape. */
    static final int PLAIN = 47;

    /** The masks of the four sides: north, east, south, west. */
    private static final int SIDES = AutoTileRules.NORTH | AutoTileRules.EAST | AutoTileRules.SOUTH | AutoTileRules.WEST;
    /** Horizontal offset of each neighbor, by bit: north, then clockwise. */
    static final int[] DX =
    {
        0, 1, 1, 1, 0, -1, -1, -1
    };
    /** Vertical offset of each neighbor, by bit: north, then clockwise. */
    static final int[] DY =
    {
        1, 1, 0, -1, -1, -1, 0, 1
    };
    /** The 47 shape masks, in increasing order. */
    private static final int[] MASKS = createMasks();

    /**
     * Private constructor.
     */
    private BlobTiles()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the shape of a mask: its sides, and each corner whose two sides are set.
     *
     * @param mask The mask of the 8 neighbors.
     * @return The shape mask.
     */
    static int shape(int mask)
    {
        int shape = mask & SIDES;
        for (int corner = 1; corner < DX.length; corner += 2)
        {
            final int before = 1 << corner - 1;
            final int after = 1 << (corner + 1) % DX.length;
            final boolean sides = (mask & before) != 0 && (mask & after) != 0;
            if (sides && (mask & 1 << corner) != 0)
            {
                shape |= 1 << corner;
            }
        }
        return shape;
    }

    /**
     * Returns the reference tile of a mask: the rank of its shape among the 47.
     *
     * @param mask The mask of the 8 neighbors.
     * @return The tile, from {@code 0} to {@code 46}.
     */
    static int tile(int mask)
    {
        return Arrays.binarySearch(MASKS, shape(mask));
    }

    /**
     * Creates the rules of the 47 shapes: for each shape, its mask, a care of its sides and of the corners whose two
     * sides it has, and its tile.
     *
     * @return The rules.
     */
    static AutoTileRules createRules()
    {
        final AutoTileRules.Builder builder = new AutoTileRules.Builder();
        for (int i = 0; i < MASKS.length; i++)
        {
            builder.add(MASKS[i], shape(MASKS[i] | ~SIDES & AutoTileRules.ALL) | SIDES, i);
        }
        return builder.build();
    }

    /**
     * Adds the rules of the 47 shapes of a terrain to a builder: for each shape, its mask, a care of its sides and of
     * the corners whose two sides it has, and its tile, the first tile of the terrain plus its rank (ADR-0318).
     *
     * @param builder The builder, the terrain declared with the 47 tiles from {@code first}.
     * @param terrain The terrain.
     * @param first The tile of the first shape.
     */
    static void addRules(AutoTileRules.Builder builder, int terrain, int first)
    {
        for (int i = 0; i < MASKS.length; i++)
        {
            builder.add(terrain, MASKS[i], shape(MASKS[i] | ~SIDES & AutoTileRules.ALL) | SIDES, first + i);
        }
    }

    /**
     * Returns the mask of a cell of a layer, computed from the layer: a bit set for each neighbor that is filled or
     * outside.
     *
     * @param layer The layer, {@code layer[ty][tx]}, {@link TileMap#EMPTY} for an empty cell.
     * @param tx The horizontal coordinate.
     * @param ty The vertical coordinate.
     * @return The mask.
     */
    static int mask(int[][] layer, int tx, int ty)
    {
        int mask = 0;
        for (int bit = 0; bit < DX.length; bit++)
        {
            final int x = tx + DX[bit];
            final int y = ty + DY[bit];
            final boolean outside = y < 0 || y >= layer.length || x < 0 || x >= layer[0].length;
            if (outside || layer[y][x] != TileMap.EMPTY)
            {
                mask |= 1 << bit;
            }
        }
        return mask;
    }

    /**
     * Returns the reference of a layer: each filled cell the tile of its mask, empty cells empty.
     *
     * @param layer The layer, {@code layer[ty][tx]}.
     * @return The reference, a new array.
     */
    static int[][] reference(int[][] layer)
    {
        final int[][] expected = new int[layer.length][layer[0].length];
        for (int ty = 0; ty < layer.length; ty++)
        {
            for (int tx = 0; tx < layer[0].length; tx++)
            {
                expected[ty][tx] = layer[ty][tx] == TileMap.EMPTY ? TileMap.EMPTY : tile(mask(layer, tx, ty));
            }
        }
        return expected;
    }

    /**
     * Creates a random layer: cells empty or filled with any tile of the tileset, the filled share drawn per layer.
     *
     * @param random The random source.
     * @param width The width in cells.
     * @param height The height in cells.
     * @return The layer, {@code layer[ty][tx]}.
     */
    static int[][] randomLayer(RandomSource random, int width, int height)
    {
        final double filled = 0.2 + random.nextDouble() * 0.7;
        final int[][] layer = new int[height][width];
        for (int ty = 0; ty < height; ty++)
        {
            for (int tx = 0; tx < width; tx++)
            {
                layer[ty][tx] = random.nextDouble() < filled ? random.nextInt(TILE_COUNT) : TileMap.EMPTY;
            }
        }
        return layer;
    }

    /**
     * Creates the 47 shape masks, in increasing order.
     *
     * @return The masks.
     */
    private static int[] createMasks()
    {
        final int[] masks = new int[SHAPES];
        int count = 0;
        for (int mask = 0; mask <= AutoTileRules.ALL; mask++)
        {
            if (shape(mask) == mask)
            {
                masks[count] = mask;
                count++;
            }
        }
        if (count != SHAPES)
        {
            throw new IllegalStateException("Shapes: " + count);
        }
        return masks;
    }
}
