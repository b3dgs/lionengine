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
 * What an {@link AutoTileRules.Builder} holds before it builds a list: the rules, the ranges of tiles of the terrains,
 * their joins and the variants, each checked against what was added before it (REQ-MAP-006, REQ-MAP-018, ADR-0089,
 * ADR-0318).
 *
 * <p>
 * Package-private, owned by its builder; a call that throws adds nothing. The terrains are declared before any rule
 * or variant, so that every rule gives a tile of its own terrain and every variant has the terrain of its tile: a rule
 * then never changes the terrain of a cell. Runtime thread only, or one thread at a time.
 * </p>
 */
final class AutoTileDraft
{
    /** Initial capacity of the arrays, in rules, ranges or variants. */
    private static final int INITIAL_CAPACITY = 8;
    /** Start of the message of a tile. */
    private static final String TILE = "Tile ";
    /** Start of the message of a variant. */
    private static final String VARIANT = "Variant ";
    /** End of the range of a message, before the value. */
    private static final String RANGE_END = "): ";

    /** Expected neighbors of each rule. */
    private int[] neighbors = new int[INITIAL_CAPACITY];
    /** Neighbors that matter, for each rule. */
    private int[] care = new int[INITIAL_CAPACITY];
    /** Tile given by each rule. */
    private int[] tiles = new int[INITIAL_CAPACITY];
    /** Terrain of each rule. */
    private int[] ruleTerrains = new int[INITIAL_CAPACITY];
    /** Number of rules added. */
    private int count;
    /** Terrain of each range of tiles. */
    private int[] rangeTerrains = new int[INITIAL_CAPACITY];
    /** First tile of each range. */
    private int[] rangeFirsts = new int[INITIAL_CAPACITY];
    /** Last tile of each range. */
    private int[] rangeLasts = new int[INITIAL_CAPACITY];
    /** Number of ranges added. */
    private int ranges;
    /** Terrains each terrain joins, one bit per terrain; {@code 0} for a terrain not declared. */
    private final int[] joined = new int[AutoTileRules.MAX_TERRAINS];
    /** Each variant. */
    private int[] variantTiles = new int[INITIAL_CAPACITY];
    /** The tile of each variant. */
    private int[] variantBases = new int[INITIAL_CAPACITY];
    /** Number of variants added. */
    private int variants;
    /** Largest tile added, {@link AutoTileRules#NO_MATCH} if none. */
    private int maxTile = AutoTileRules.NO_MATCH;

    /**
     * Creates an empty draft.
     */
    AutoTileDraft()
    {
        super();
    }

    /**
     * Checks the masks and the tile of a rule.
     *
     * @param neighbors The expected neighbors.
     * @param care The neighbors that matter.
     * @param tile The tile.
     * @throws IllegalArgumentException If a mask is outside {@code [0, 255]} or the tile is negative.
     */
    private static void checkRule(int neighbors, int care, int tile)
    {
        AutoTileRules.checkMask(neighbors, AutoTileRules.NEIGHBORS_NAME);
        AutoTileRules.checkMask(care, "Care");
        if (tile < 0)
        {
            throw new IllegalArgumentException("Tile negative: " + tile);
        }
    }

    /**
     * Checks a tile of a terrain or of a variant.
     *
     * @param tile The tile.
     * @throws IllegalArgumentException If the tile is negative or not below {@link TileMap#MAX_TILES}.
     */
    private static void checkTile(int tile)
    {
        if (tile < 0 || tile >= TileMap.MAX_TILES)
        {
            throw new IllegalArgumentException("Tile outside [0, " + TileMap.MAX_TILES + RANGE_END + tile);
        }
    }

    /**
     * Checks the value of a terrain.
     *
     * @param terrain The terrain.
     * @throws IllegalArgumentException If the terrain is outside {@code [0, MAX_TERRAINS)}.
     */
    private static void checkTerrain(int terrain)
    {
        if (terrain < 0 || terrain >= AutoTileRules.MAX_TERRAINS)
        {
            throw new IllegalArgumentException("Terrain outside [0, "
                                               + AutoTileRules.MAX_TERRAINS
                                               + RANGE_END
                                               + terrain);
        }
    }

    /**
     * Appends a rule without terrain.
     *
     * @param neighbors The expected neighbors, in {@code [0, 255]}.
     * @param care The neighbors that matter, in {@code [0, 255]}.
     * @param tile The tile, at least {@code 0}.
     * @throws IllegalArgumentException If a mask is outside {@code [0, 255]} or the tile is negative.
     * @throws IllegalStateException If a terrain was declared.
     */
    void addRule(int neighbors, int care, int tile)
    {
        checkRule(neighbors, care, tile);
        if (ranges > 0)
        {
            throw new IllegalStateException("Rule without terrain in a list of terrains");
        }
        append(AutoTileRules.NO_TERRAIN, neighbors, care, tile);
    }

    /**
     * Appends a rule of a terrain.
     *
     * @param terrain The terrain, declared.
     * @param neighbors The expected neighbors, in {@code [0, 255]}.
     * @param care The neighbors that matter, in {@code [0, 255]}.
     * @param tile The tile, a tile of the terrain.
     * @throws IllegalArgumentException If the terrain is not declared, a mask is outside {@code [0, 255]}, or the tile
     *             is negative or not of the terrain.
     */
    void addRule(int terrain, int neighbors, int care, int tile)
    {
        checkDeclared(terrain);
        checkRule(neighbors, care, tile);
        if (findTerrain(tile) != terrain)
        {
            throw new IllegalArgumentException(TILE + tile + " of the rule not of its terrain " + terrain);
        }
        append(terrain, neighbors, care, tile);
    }

    /**
     * Appends a range of tiles of a terrain, declaring the terrain.
     *
     * @param terrain The terrain, in {@code [0, MAX_TERRAINS)}.
     * @param firstTile The first tile, in {@code [0, MAX_TILES)}.
     * @param lastTile The last tile, from {@code firstTile} to {@code MAX_TILES - 1}.
     * @throws IllegalArgumentException If a value is outside its range, the range is empty, or a tile of the range is
     *             already of another terrain.
     * @throws IllegalStateException If a rule or a variant was added.
     */
    void addRange(int terrain, int firstTile, int lastTile)
    {
        checkTerrain(terrain);
        checkTile(firstTile);
        checkTile(lastTile);
        if (lastTile < firstTile)
        {
            throw new IllegalArgumentException("Range of tiles empty: " + firstTile + " to " + lastTile);
        }
        if (count > 0 || variants > 0)
        {
            throw new IllegalStateException("Terrain declared after a rule or a variant: " + terrain);
        }
        checkFree(terrain, firstTile, lastTile);
        if (ranges == rangeTerrains.length)
        {
            final int capacity = ranges * 2;
            rangeTerrains = Arrays.copyOf(rangeTerrains, capacity);
            rangeFirsts = Arrays.copyOf(rangeFirsts, capacity);
            rangeLasts = Arrays.copyOf(rangeLasts, capacity);
        }
        rangeTerrains[ranges] = terrain;
        rangeFirsts[ranges] = firstTile;
        rangeLasts[ranges] = lastTile;
        ranges++;
        joined[terrain] |= 1 << terrain;
        maxTile = Math.max(maxTile, lastTile);
    }

    /**
     * Makes a terrain join another.
     *
     * @param terrain The terrain, declared.
     * @param other The terrain it joins, declared.
     * @throws IllegalArgumentException If a terrain is not declared.
     */
    void join(int terrain, int other)
    {
        checkDeclared(terrain);
        checkDeclared(other);
        joined[terrain] |= 1 << other;
    }

    /**
     * Appends a variant of a tile.
     *
     * @param tile The tile, no variant itself.
     * @param variant The variant, another tile, not a variant yet, without variants, of the terrain of the tile.
     * @throws IllegalArgumentException If the variant is not allowed.
     */
    void addVariant(int tile, int variant)
    {
        checkTile(tile);
        checkTile(variant);
        checkVariant(tile, variant);
        if (variants == variantTiles.length)
        {
            final int capacity = variants * 2;
            variantTiles = Arrays.copyOf(variantTiles, capacity);
            variantBases = Arrays.copyOf(variantBases, capacity);
        }
        variantTiles[variants] = variant;
        variantBases[variants] = tile;
        variants++;
        maxTile = Math.max(maxTile, Math.max(tile, variant));
    }

    /**
     * Returns the expected neighbors of the rules.
     *
     * @return A copy, one value per rule.
     */
    int[] getNeighbors()
    {
        return Arrays.copyOf(neighbors, count);
    }

    /**
     * Returns the neighbors that matter for the rules.
     *
     * @return A copy, one value per rule.
     */
    int[] getCare()
    {
        return Arrays.copyOf(care, count);
    }

    /**
     * Returns the tiles of the rules.
     *
     * @return A copy, one value per rule.
     */
    int[] getTiles()
    {
        return Arrays.copyOf(tiles, count);
    }

    /**
     * Returns the terrains of the rules.
     *
     * @return A copy, one value per rule, {@link AutoTileRules#NO_TERRAIN} for a rule without terrain.
     */
    int[] getRuleTerrains()
    {
        return Arrays.copyOf(ruleTerrains, count);
    }

    /**
     * Creates the start of the rules of each terrain in the order of {@link #createRuleOrder()}.
     *
     * @return The starts, {@code MAX_TERRAINS + 2} values: the rules of terrain {@code t} from index
     *         {@code starts[t + 1]} to index {@code starts[t + 2]} excluded, {@link AutoTileRules#NO_TERRAIN} included.
     */
    int[] createRuleStarts()
    {
        final int[] starts = new int[AutoTileRules.MAX_TERRAINS + 2];
        for (int i = 0; i < count; i++)
        {
            starts[ruleTerrains[i] + 2]++;
        }
        for (int i = 1; i < starts.length; i++)
        {
            starts[i] += starts[i - 1];
        }
        return starts;
    }

    /**
     * Creates the index of each rule grouped by terrain, {@link AutoTileRules#NO_TERRAIN} first, the rules of a
     * terrain in the order they were added.
     *
     * @return The indexes, one per rule.
     */
    int[] createRuleOrder()
    {
        final int[] next = createRuleStarts();
        final int[] order = new int[count];
        for (int i = 0; i < count; i++)
        {
            final int key = ruleTerrains[i] + 1;
            order[next[key]] = i;
            next[key]++;
        }
        return order;
    }

    /**
     * Returns the joins of the terrains.
     *
     * @return A copy, one mask per terrain, its own bit included; {@code 0} for a terrain not declared.
     */
    int[] getJoined()
    {
        return joined.clone();
    }

    /**
     * Tells whether a terrain was declared.
     *
     * @return {@code true} if a range of tiles was added.
     */
    boolean hasTerrains()
    {
        return ranges > 0;
    }

    /**
     * Returns the largest tile added.
     *
     * @return The largest tile of the rules, the ranges and the variants, {@link AutoTileRules#NO_MATCH} if none.
     */
    int getMaxTile()
    {
        return maxTile;
    }

    /**
     * Creates the table of the terrain of each tile, up to the last tile of a terrain.
     *
     * @return The table, {@link AutoTileRules#NO_TERRAIN} for a tile of no terrain.
     */
    int[] createTileTerrains()
    {
        int length = 0;
        for (int i = 0; i < ranges; i++)
        {
            length = Math.max(length, rangeLasts[i] + 1);
        }
        final int[] table = new int[length];
        Arrays.fill(table, AutoTileRules.NO_TERRAIN);
        for (int i = 0; i < ranges; i++)
        {
            Arrays.fill(table, rangeFirsts[i], rangeLasts[i] + 1, rangeTerrains[i]);
        }
        return table;
    }

    /**
     * Creates the table of the tile of each variant, up to the last variant.
     *
     * @return The table, {@link AutoTileRules#NO_BASE} for a tile that is no variant.
     */
    int[] createBases()
    {
        int length = 0;
        for (int i = 0; i < variants; i++)
        {
            length = Math.max(length, variantTiles[i] + 1);
        }
        final int[] table = new int[length];
        Arrays.fill(table, AutoTileRules.NO_BASE);
        for (int i = 0; i < variants; i++)
        {
            table[variantTiles[i]] = variantBases[i];
        }
        return table;
    }

    /**
     * Appends a rule checked by the caller.
     *
     * @param terrain The terrain of the rule.
     * @param neighbors The expected neighbors.
     * @param care The neighbors that matter.
     * @param tile The tile.
     */
    private void append(int terrain, int neighbors, int care, int tile)
    {
        if (count == tiles.length)
        {
            final int capacity = count * 2;
            this.neighbors = Arrays.copyOf(this.neighbors, capacity);
            this.care = Arrays.copyOf(this.care, capacity);
            tiles = Arrays.copyOf(tiles, capacity);
            ruleTerrains = Arrays.copyOf(ruleTerrains, capacity);
        }
        this.neighbors[count] = neighbors;
        this.care[count] = care;
        tiles[count] = tile;
        ruleTerrains[count] = terrain;
        count++;
        maxTile = Math.max(maxTile, tile);
    }

    /**
     * Checks a variant against the variants and the terrains added.
     *
     * @param tile The tile.
     * @param variant The variant.
     * @throws IllegalArgumentException If the variant is not allowed.
     */
    private void checkVariant(int tile, int variant)
    {
        if (tile == variant)
        {
            throw new IllegalArgumentException(TILE + tile + " given as its own variant");
        }
        if (findBase(tile) != AutoTileRules.NO_BASE)
        {
            throw new IllegalArgumentException(TILE + tile + " is a variant itself");
        }
        if (findBase(variant) != AutoTileRules.NO_BASE)
        {
            throw new IllegalArgumentException(VARIANT + variant + " already a variant");
        }
        if (hasVariants(variant))
        {
            throw new IllegalArgumentException(VARIANT + variant + " has variants");
        }
        if (findTerrain(tile) != findTerrain(variant))
        {
            throw new IllegalArgumentException(VARIANT + variant + " not of the terrain of tile " + tile);
        }
    }

    /**
     * Checks that a range of tiles holds no tile of another terrain.
     *
     * @param terrain The terrain of the range.
     * @param firstTile The first tile.
     * @param lastTile The last tile.
     * @throws IllegalArgumentException If a range of another terrain overlaps it.
     */
    private void checkFree(int terrain, int firstTile, int lastTile)
    {
        for (int i = 0; i < ranges; i++)
        {
            final boolean overlaps = rangeFirsts[i] <= lastTile && rangeLasts[i] >= firstTile;
            if (overlaps && rangeTerrains[i] != terrain)
            {
                throw new IllegalArgumentException(TILE
                                                   + Math.max(firstTile, rangeFirsts[i])
                                                   + " already of terrain "
                                                   + rangeTerrains[i]);
            }
        }
    }

    /**
     * Checks that a terrain is declared.
     *
     * @param terrain The terrain.
     * @throws IllegalArgumentException If the terrain is outside its range or has no tile.
     */
    private void checkDeclared(int terrain)
    {
        checkTerrain(terrain);
        if (joined[terrain] == 0)
        {
            throw new IllegalArgumentException("Terrain not declared: " + terrain);
        }
    }

    /**
     * Returns the terrain of a tile among the ranges added.
     *
     * @param tile The tile.
     * @return The terrain, {@link AutoTileRules#NO_TERRAIN} if none.
     */
    private int findTerrain(int tile)
    {
        int terrain = AutoTileRules.NO_TERRAIN;
        for (int i = 0; i < ranges && terrain == AutoTileRules.NO_TERRAIN; i++)
        {
            if (tile >= rangeFirsts[i] && tile <= rangeLasts[i])
            {
                terrain = rangeTerrains[i];
            }
        }
        return terrain;
    }

    /**
     * Returns the tile of a variant among the variants added.
     *
     * @param variant The variant.
     * @return The tile, {@link AutoTileRules#NO_BASE} if it is no variant.
     */
    private int findBase(int variant)
    {
        int base = AutoTileRules.NO_BASE;
        for (int i = 0; i < variants && base == AutoTileRules.NO_BASE; i++)
        {
            if (variantTiles[i] == variant)
            {
                base = variantBases[i];
            }
        }
        return base;
    }

    /**
     * Tells whether a tile has variants among the variants added.
     *
     * @param tile The tile.
     * @return {@code true} if a variant of it was added.
     */
    private boolean hasVariants(int tile)
    {
        boolean found = false;
        for (int i = 0; i < variants && !found; i++)
        {
            found = variantBases[i] == tile;
        }
        return found;
    }
}
