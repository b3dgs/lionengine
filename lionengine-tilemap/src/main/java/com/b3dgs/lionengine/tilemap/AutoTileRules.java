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

/**
 * An ordered list of auto-tiling rules: each rule gives the tile of a cell from the cells around it (REQ-MAP-006,
 * ADR-0009, ADR-0028, ADR-0032, ADR-0089).
 *
 * <p>
 * A rule has three values: {@code neighbors}, the expected neighbors, {@code care}, the neighbors that matter, and
 * {@code tile}, the tile it gives. Both masks are in {@code [0, 255]}, one bit per neighbor of the cell: bit {@code 0}
 * ({@link #NORTH}) is the cell above ({@code ty + 1}, Y up), then clockwise: {@link #NORTH_EAST}, {@link #EAST},
 * {@link #SOUTH_EAST}, {@link #SOUTH}, {@link #SOUTH_WEST}, {@link #WEST} and {@link #NORTH_WEST} (bit {@code 7}). A
 * bit of the neighbors of a cell is set when that neighbor is not empty, or outside the map. A rule matches when
 * {@code (neighbors & care) == (cellNeighbors & care)}; the bits of {@code neighbors} outside {@code care} are
 * ignored, and a rule whose {@code care} is {@code 0} matches every cell. 4-neighbor tiling is a list of rules whose
 * {@code care} leaves out the corners. {@link #match(int)} returns the tile of the first matching rule, in the order of
 * the list, or {@link #NO_MATCH}.
 * </p>
 *
 * <p>
 * The rules come from a {@code lionengine.autotile} file ({@link AutoTileRulesLoader}), named by the Tiled tileset
 * property {@code autotile} ({@link TiledMapLoader}), or are built in code with a {@link Builder}; they are attached to
 * a tileset with {@link Tileset#setAutoTileRules(AutoTileRules)} and used by {@link TileMap#destroy(int, int)}. A rule
 * list is immutable, so any thread may read it once published, and one list may serve several tilesets;
 * {@link #match(int)} allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class AutoTileRules
{
    /** Bit of the neighbor above the cell, {@code (tx, ty + 1)}. */
    public static final int NORTH = 1;
    /** Bit of the neighbor above and right of the cell, {@code (tx + 1, ty + 1)}. */
    public static final int NORTH_EAST = 1 << 1;
    /** Bit of the neighbor right of the cell, {@code (tx + 1, ty)}. */
    public static final int EAST = 1 << 2;
    /** Bit of the neighbor below and right of the cell, {@code (tx + 1, ty - 1)}. */
    public static final int SOUTH_EAST = 1 << 3;
    /** Bit of the neighbor below the cell, {@code (tx, ty - 1)}. */
    public static final int SOUTH = 1 << 4;
    /** Bit of the neighbor below and left of the cell, {@code (tx - 1, ty - 1)}. */
    public static final int SOUTH_WEST = 1 << 5;
    /** Bit of the neighbor left of the cell, {@code (tx - 1, ty)}. */
    public static final int WEST = 1 << 6;
    /** Bit of the neighbor above and left of the cell, {@code (tx - 1, ty + 1)}. */
    public static final int NORTH_WEST = 1 << 7;
    /** Every neighbor: the largest mask. */
    public static final int ALL = 0xFF;
    /** Result of {@link #match(int)} when no rule matches: the tile is left unchanged. */
    public static final int NO_MATCH = -1;
    /** The empty rule list, the default of a tileset: no rule ever matches. */
    public static final AutoTileRules NONE = new Builder().build();

    /** Name of a neighbor mask, for the messages. */
    private static final String NEIGHBORS_NAME = "Neighbors";
    /** Initial capacity of a builder, in rules. */
    private static final int INITIAL_CAPACITY = 8;

    /** Expected neighbors of each rule. */
    private final int[] neighbors;
    /** Neighbors that matter, for each rule. */
    private final int[] care;
    /** Tile given by each rule. */
    private final int[] tiles;
    /** Largest tile of the rules, {@link #NO_MATCH} if there is no rule. */
    private final int maxTile;

    /**
     * Creates a rule list, the arrays owned by the list.
     *
     * @param neighbors The expected neighbors of each rule.
     * @param care The neighbors that matter, for each rule.
     * @param tiles The tile given by each rule.
     */
    private AutoTileRules(int[] neighbors, int[] care, int[] tiles)
    {
        super();

        this.neighbors = neighbors;
        this.care = care;
        this.tiles = tiles;
        int max = NO_MATCH;
        for (final int tile : tiles)
        {
            max = Math.max(max, tile);
        }
        maxTile = max;
    }

    /**
     * Checks that a value is a mask of neighbors.
     *
     * @param mask The value.
     * @param name The name of the value, for the message.
     * @throws IllegalArgumentException If the value is outside {@code [0, 255]}.
     */
    static void checkMask(int mask, String name)
    {
        if (mask < 0 || mask > ALL)
        {
            throw new IllegalArgumentException(name + " outside [0, 255]: " + mask);
        }
    }

    /**
     * Returns the number of rules.
     *
     * @return The number of rules, at least {@code 0}.
     */
    public int size()
    {
        return tiles.length;
    }

    /**
     * Returns the expected neighbors of a rule.
     *
     * @param index The index of the rule, from {@code 0} in the order of the list.
     * @return The mask of the expected neighbors, in {@code [0, 255]}.
     * @throws IndexOutOfBoundsException If {@code index} is not the index of a rule.
     */
    public int getNeighbors(int index)
    {
        return neighbors[checkIndex(index)];
    }

    /**
     * Returns the neighbors that matter for a rule.
     *
     * @param index The index of the rule, from {@code 0} in the order of the list.
     * @return The care mask, in {@code [0, 255]}.
     * @throws IndexOutOfBoundsException If {@code index} is not the index of a rule.
     */
    public int getCare(int index)
    {
        return care[checkIndex(index)];
    }

    /**
     * Returns the tile given by a rule.
     *
     * @param index The index of the rule, from {@code 0} in the order of the list.
     * @return The tile, at least {@code 0}.
     * @throws IndexOutOfBoundsException If {@code index} is not the index of a rule.
     */
    public int getTile(int index)
    {
        return tiles[checkIndex(index)];
    }

    /**
     * Returns the tile of the first rule that matches the neighbors of a cell. Allocates nothing.
     *
     * @param cellNeighbors The neighbors of the cell, in {@code [0, 255]}: a bit set for each neighbor that is not
     *            empty or is outside the map.
     * @return The tile of the first rule with {@code (neighbors & care) == (cellNeighbors & care)}, or
     *         {@link #NO_MATCH} if none matches.
     * @throws IllegalArgumentException If {@code cellNeighbors} is outside {@code [0, 255]}.
     */
    public int match(int cellNeighbors)
    {
        checkMask(cellNeighbors, NEIGHBORS_NAME);
        final int count = tiles.length;
        for (int i = 0; i < count; i++)
        {
            final int mask = care[i];
            if ((neighbors[i] & mask) == (cellNeighbors & mask))
            {
                return tiles[i];
            }
        }
        return NO_MATCH;
    }

    /**
     * Returns the largest tile of the rules, to check them against a tileset.
     *
     * @return The largest tile, {@link #NO_MATCH} if there is no rule.
     */
    int getMaxTile()
    {
        return maxTile;
    }

    /**
     * Checks the index of a rule.
     *
     * @param index The index.
     * @return The index.
     * @throws IndexOutOfBoundsException If {@code index} is not the index of a rule.
     */
    private int checkIndex(int index)
    {
        if (index < 0 || index >= tiles.length)
        {
            throw new IndexOutOfBoundsException("Rule outside the list: " + index + " (rules: " + tiles.length + ')');
        }
        return index;
    }

    /**
     * Builds a rule list in code, rule after rule, in the order of matching (ADR-0089).
     *
     * <p>
     * Each {@link #add(int, int, int)} checks its rule and appends it; {@link #build()} returns an immutable list of
     * the rules added so far, and the builder can go on adding rules for another list. Runtime thread only, or one
     * thread at a time; the builder is not meant for a per-frame path.
     * </p>
     *
     * @since 11.0.0
     */
    public static final class Builder
    {
        /** Expected neighbors of each rule. */
        private int[] neighbors = new int[INITIAL_CAPACITY];
        /** Neighbors that matter, for each rule. */
        private int[] care = new int[INITIAL_CAPACITY];
        /** Tile given by each rule. */
        private int[] tiles = new int[INITIAL_CAPACITY];
        /** Number of rules added. */
        private int count;

        /**
         * Creates a builder without rules.
         */
        public Builder()
        {
            super();
        }

        /**
         * Appends a rule, matched after the rules added before it.
         *
         * @param neighbors The expected neighbors, in {@code [0, 255]}; the bits outside {@code care} are ignored.
         * @param care The neighbors that matter, in {@code [0, 255]}; {@code 0} matches every cell.
         * @param tile The tile the rule gives, at least {@code 0}; checked against the tileset when the list is
         *            attached to it ({@link Tileset#setAutoTileRules(AutoTileRules)}).
         * @return This builder.
         * @throws IllegalArgumentException If a mask is outside {@code [0, 255]} or the tile is negative; nothing is
         *             added.
         */
        public Builder add(int neighbors, int care, int tile)
        {
            checkMask(neighbors, NEIGHBORS_NAME);
            checkMask(care, "Care");
            if (tile < 0)
            {
                throw new IllegalArgumentException("Tile negative: " + tile);
            }
            if (count == tiles.length)
            {
                final int capacity = count * 2;
                this.neighbors = Arrays.copyOf(this.neighbors, capacity);
                this.care = Arrays.copyOf(this.care, capacity);
                tiles = Arrays.copyOf(tiles, capacity);
            }
            this.neighbors[count] = neighbors;
            this.care[count] = care;
            tiles[count] = tile;
            count++;
            return this;
        }

        /**
         * Returns an immutable list of the rules added so far, in their order.
         *
         * @return The rule list; empty if no rule was added.
         */
        public AutoTileRules build()
        {
            return new AutoTileRules(Arrays.copyOf(neighbors, count),
                                     Arrays.copyOf(care, count),
                                     Arrays.copyOf(tiles, count));
        }
    }
}
