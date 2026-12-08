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

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The tiles of a lake tileset of 47 shapes and their auto-tiling rules, for {@link AutoTileAreaExample} (REQ-MAP-016,
 * ADR-0089, ADR-0275).
 *
 * <p>
 * The shape of a water cell is its mask of 8 neighbors (bit {@code 0} north, then clockwise, a bit set for a neighbor
 * that is water or outside the map) with each corner kept only when the two sides beside it are water: a shore, a
 * corner, an inner corner or open water. That leaves 47 shapes; the tile of a shape is its rank among them, by
 * increasing mask, so open water (every neighbor set) is the last one, {@link #OPEN_WATER}. The tileset has one more
 * tile, {@link #WATER}, the plain water a program writes before the rules give each cell its shape. The rules are
 * written in code here; a game writes them in a {@code lionengine.autotile} file next to its tileset (ADR-0032), one
 * rule per shape: its mask, a care mask of the four sides and of the corners the shape keeps, and its tile.
 * </p>
 *
 * @since 11.0.0
 */
public final class LakeTiles
{
    /** Number of shapes, the tiles {@code 0} to {@code 46}. */
    public static final int SHAPES = 47;
    /** Tile of open water, every neighbor water: the last shape. */
    public static final int OPEN_WATER = SHAPES - 1;
    /** Tile of plain water, written before the auto-tiling: the cell after the shapes. */
    public static final int WATER = SHAPES;
    /** Number of tiles of the tileset. */
    public static final int TILE_COUNT = SHAPES + 1;

    /** Mask of the four sides. */
    private static final int SIDES = AutoTileRules.NORTH
                                     | AutoTileRules.EAST
                                     | AutoTileRules.SOUTH
                                     | AutoTileRules.WEST;
    /** Number of neighbors. */
    private static final int NEIGHBORS = 8;

    /**
     * Private constructor.
     */
    private LakeTiles()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the auto-tiling rules of the lake: one rule per shape, by increasing mask.
     *
     * @return The rules, in matching order.
     */
    public static AutoTileRules createRules()
    {
        final AutoTileRules.Builder builder = new AutoTileRules.Builder();
        int tile = 0;
        for (int mask = 0; mask <= AutoTileRules.ALL; mask++)
        {
            if (shape(mask) == mask)
            {
                builder.add(mask, shape(mask | ~SIDES & AutoTileRules.ALL) | SIDES, tile);
                tile++;
            }
        }
        return builder.build();
    }

    /**
     * Draws a lake in plain water, the way a program writes a random map before it auto-tiles it: the cells whose
     * center is within the radius of the middle, the shore moved by up to one cell at random.
     *
     * @param map The map, its cells of the lake overwritten.
     * @param centerX The horizontal coordinate of the middle, in cells.
     * @param centerY The vertical coordinate of the middle, in cells.
     * @param radius The radius, in cells.
     * @param seed The seed of the shore: the same seed draws the same lake.
     * @return The number of water cells.
     */
    public static int drawLake(TileMap map, int centerX, int centerY, double radius, long seed)
    {
        final RandomSource random = new RandomSource(seed);
        int count = 0;
        for (int ty = 0; ty < map.getHeight(); ty++)
        {
            for (int tx = 0; tx < map.getWidth(); tx++)
            {
                final double distance = Math.hypot((double) tx - centerX, (double) ty - centerY);
                if (distance < radius + random.nextDouble() * 2.0 - 1.0)
                {
                    map.set(tx, ty, WATER);
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Returns the shape of a mask: its sides, and each corner whose two sides are set.
     *
     * @param mask The mask of the 8 neighbors.
     * @return The shape mask.
     */
    private static int shape(int mask)
    {
        int shape = mask & SIDES;
        for (int corner = 1; corner < NEIGHBORS; corner += 2)
        {
            final int sides = 1 << corner - 1 | 1 << (corner + 1) % NEIGHBORS;
            final boolean kept = (mask & sides) == sides;
            if (kept && (mask & 1 << corner) != 0)
            {
                shape |= 1 << corner;
            }
        }
        return shape;
    }
}
