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

/**
 * An ordered list of auto-tiling rules: each rule gives the tile of a cell from the cells around it (REQ-MAP-006,
 * REQ-MAP-018, ADR-0009, ADR-0028, ADR-0032, ADR-0089, ADR-0318).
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
 * Terrains (REQ-MAP-018, ADR-0318): a list may instead shape the cells by terrain, for a layer where every cell is
 * filled, such as a ground of grass, mud and peat, where "filled or not" tells nothing. Each tile belongs to at most
 * one terrain, an {@code int} from {@code 0} to {@link #MAX_TERRAINS} minus {@code 1} ({@link #getTerrain(int)},
 * {@link #NO_TERRAIN} for none), declared by ranges of tiles ({@link Builder#terrain(int, int, int)}), and each rule to
 * one terrain ({@link #getRuleTerrain(int)}). For a cell of terrain {@code t}, the bit of a neighbor is set when the
 * neighbor holds a tile of a terrain that {@code t} joins ({@link #joins(int, int)}: {@code t} itself and the terrains
 * declared with {@link Builder#join(int, int)}), or is outside the map; an empty cell and a tile of no terrain join no
 * terrain. A cell takes the tile of the first rule of its own terrain that matches ({@link #match(int, int)}); a cell
 * of no terrain is never changed. A rule gives a tile of its own terrain, so a rule never changes the terrain of a
 * cell and the masks do not change while a map is auto-tiled. The joins also say which of two terrains draws the edge
 * between them: a terrain that joins the other shows no edge against it, a terrain that does not join it takes the
 * shapes of its edge. A list either has terrains, every rule then of a terrain, or none ({@link #hasTerrains()}).
 * </p>
 *
 * <p>
 * Variants (ADR-0318): a tile may be a variant of another ({@link Builder#variant(int, int)},
 * {@link #getBaseTile(int)}), such as a second drawing of a plain ground. A cell that holds a variant of the tile its
 * rule gives is left as it is, as a cell that holds that tile, so a map keeps the variants drawn in it; in a list of
 * terrains a variant has the terrain of its tile.
 * </p>
 *
 * <p>
 * The rules come from a {@code lionengine.autotile} file ({@link AutoTileRulesLoader}), named by the Tiled tileset
 * property {@code autotile} ({@link TiledMapLoader}), from the wang set of a Tiled tileset without that property, its
 * colors as terrains (REQ-MAP-019, ADR-0319), or are built in code with a {@link Builder}; they are attached to
 * a tileset with {@link Tileset#setAutoTileRules(AutoTileRules)} and used by {@link TileMap#destroy(int, int)},
 * {@link TileMap#autoTile()}, {@link TileMap#autoTile(int, int, int, int)} and {@link TileMap#place(int, int, int)}. A
 * rule list is immutable, so any thread may read it once published, and one list may serve several tilesets; its
 * queries allocate nothing.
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
    /**
     * Terrain of a tile that belongs to no terrain, and of the rules of a list without terrains (ADR-0318).
     *
     * @since 11.0.0
     */
    public static final int NO_TERRAIN = -1;
    /**
     * Number of terrains a list may declare: the terrains are {@code 0} to {@code 31} (ADR-0318).
     *
     * @since 11.0.0
     */
    public static final int MAX_TERRAINS = 32;
    /** The empty rule list, the default of a tileset: no rule ever matches. */
    public static final AutoTileRules NONE = new Builder().build();

    /** Name of a neighbor mask, for the messages. */
    static final String NEIGHBORS_NAME = "Neighbors";
    /** Value of a tile that is no variant, in the table of the bases. */
    static final int NO_BASE = -1;

    /** Expected neighbors of each rule. */
    private final int[] neighbors;
    /** Neighbors that matter, for each rule. */
    private final int[] care;
    /** Tile given by each rule. */
    private final int[] tiles;
    /** Terrain of each rule, {@link #NO_TERRAIN} in a list without terrains. */
    private final int[] ruleTerrains;
    /** Index of each rule, grouped by terrain, {@link #NO_TERRAIN} first, in the order of the list in a terrain. */
    private final int[] order;
    /** Start of the rules of each terrain plus one in {@link #order}, then the number of rules. */
    private final int[] starts;
    /** Terrain of each tile, up to the last tile of a terrain. */
    private final int[] tileTerrains;
    /** Terrains each terrain joins, one bit per terrain, its own included; {@code 0} for a terrain not declared. */
    private final int[] joined;
    /** Tile each variant stands for, {@link #NO_BASE} for a tile that is no variant, up to the last variant. */
    private final int[] bases;
    /** {@code true} for a list of terrains. */
    private final boolean terrains;
    /** Largest tile of the rules, the terrains and the variants, {@link #NO_MATCH} if there is none. */
    private final int maxTile;

    /**
     * Creates a rule list from what a builder holds, the arrays copied.
     *
     * @param draft What the builder holds.
     */
    private AutoTileRules(AutoTileDraft draft)
    {
        super();

        neighbors = draft.getNeighbors();
        care = draft.getCare();
        tiles = draft.getTiles();
        ruleTerrains = draft.getRuleTerrains();
        order = draft.createRuleOrder();
        starts = draft.createRuleStarts();
        tileTerrains = draft.createTileTerrains();
        joined = draft.getJoined();
        bases = draft.createBases();
        terrains = draft.hasTerrains();
        maxTile = draft.getMaxTile();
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
     * Returns the terrain of a rule (ADR-0318).
     *
     * @param index The index of the rule, from {@code 0} in the order of the list.
     * @return The terrain whose cells the rule shapes, {@link #NO_TERRAIN} in a list without terrains.
     * @throws IndexOutOfBoundsException If {@code index} is not the index of a rule.
     * @since 11.0.0
     */
    public int getRuleTerrain(int index)
    {
        return ruleTerrains[checkIndex(index)];
    }

    /**
     * Tells whether the list shapes the cells by terrain (ADR-0318).
     *
     * @return {@code true} if the list declares terrains, every rule then of a terrain; {@code false} for a list whose
     *         masks tell the filled neighbors.
     * @since 11.0.0
     */
    public boolean hasTerrains()
    {
        return terrains;
    }

    /**
     * Returns the terrain of a tile (ADR-0318). Allocates nothing.
     *
     * @param tile The tile, any value: {@link TileMap#EMPTY} and a tile of no terrain give {@link #NO_TERRAIN}.
     * @return The terrain, from {@code 0} to {@link #MAX_TERRAINS} minus {@code 1}, or {@link #NO_TERRAIN}.
     * @since 11.0.0
     */
    public int getTerrain(int tile)
    {
        final int terrain;
        if (tile >= 0 && tile < tileTerrains.length)
        {
            terrain = tileTerrains[tile];
        }
        else
        {
            terrain = NO_TERRAIN;
        }
        return terrain;
    }

    /**
     * Tells whether the cells of a terrain count a neighbor of another terrain as their own (ADR-0318): a terrain
     * joins itself and the terrains declared with {@link Builder#join(int, int)}. Allocates nothing.
     *
     * @param terrain The terrain of the cell, any value.
     * @param other The terrain of the neighbor, any value.
     * @return {@code true} if both are declared terrains and {@code terrain} joins {@code other}; {@code false} for
     *         {@link #NO_TERRAIN} or a terrain not declared.
     * @since 11.0.0
     */
    public boolean joins(int terrain, int other)
    {
        final boolean declared = terrain >= 0 && terrain < MAX_TERRAINS && other >= 0 && other < MAX_TERRAINS;
        return declared && (joined[terrain] & 1 << other) != 0;
    }

    /**
     * Returns the tile a tile stands for (ADR-0318). Allocates nothing.
     *
     * @param tile The tile, any value.
     * @return The tile it is a variant of, or {@code tile} itself if it is no variant.
     * @since 11.0.0
     */
    public int getBaseTile(int tile)
    {
        int base = tile;
        if (tile >= 0 && tile < bases.length && bases[tile] != NO_BASE)
        {
            base = bases[tile];
        }
        return base;
    }

    /**
     * Returns the tile of the first rule without terrain that matches the neighbors of a cell: in a list without
     * terrains, the first rule that matches. Allocates nothing.
     *
     * @param cellNeighbors The neighbors of the cell, in {@code [0, 255]}: a bit set for each neighbor that is not
     *            empty or is outside the map.
     * @return The tile of the first rule with {@code (neighbors & care) == (cellNeighbors & care)}, or
     *         {@link #NO_MATCH} if none matches, always in a list of terrains ({@link #match(int, int)}).
     * @throws IllegalArgumentException If {@code cellNeighbors} is outside {@code [0, 255]}.
     */
    public int match(int cellNeighbors)
    {
        return match(NO_TERRAIN, cellNeighbors);
    }

    /**
     * Returns the tile of the first rule of a terrain that matches the neighbors of a cell (ADR-0318). Allocates
     * nothing.
     *
     * @param terrain The terrain of the cell, any value; {@link #NO_TERRAIN} for the rules of a list without terrains.
     * @param cellNeighbors The neighbors of the cell, in {@code [0, 255]}: a bit set for each neighbor of a terrain
     *            that {@code terrain} joins, or outside the map.
     * @return The tile of the first rule of {@code terrain} with {@code (neighbors & care) == (cellNeighbors & care)},
     *         or {@link #NO_MATCH} if none matches.
     * @throws IllegalArgumentException If {@code cellNeighbors} is outside {@code [0, 255]}.
     * @since 11.0.0
     */
    public int match(int terrain, int cellNeighbors)
    {
        checkMask(cellNeighbors, NEIGHBORS_NAME);
        final boolean known = terrain >= NO_TERRAIN && terrain < MAX_TERRAINS;
        final int last = known ? starts[terrain + 2] : 0;
        for (int i = known ? starts[terrain + 1] : 0; i < last; i++)
        {
            final int rule = order[i];
            final int mask = care[rule];
            if ((neighbors[rule] & mask) == (cellNeighbors & mask))
            {
                return tiles[rule];
            }
        }
        return NO_MATCH;
    }

    /**
     * Returns the largest tile of the rules, the terrains and the variants, to check them against a tileset.
     *
     * @return The largest tile, {@link #NO_MATCH} if there is none.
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
     * Builds a rule list in code, rule after rule, in the order of matching (ADR-0089, ADR-0318).
     *
     * <p>
     * A list without terrains takes its rules with {@link #add(int, int, int)}. A list of terrains declares the tiles
     * of its terrains first ({@link #terrain(int, int, int)}), then their joins ({@link #join(int, int)}, at any time),
     * then its variants ({@link #variant(int, int)}) and the rules of each terrain ({@link #add(int, int, int, int)}).
     * Each call checks its values against what was added before it and adds nothing when it throws; {@link #build()}
     * returns an immutable list of what was added so far, and the builder can go on adding for another list. Runtime
     * thread only, or one thread at a time; the builder is not meant for a per-frame path.
     * </p>
     *
     * @since 11.0.0
     */
    public static final class Builder
    {
        /** What was added, checked as it came. */
        private final AutoTileDraft draft = new AutoTileDraft();

        /**
         * Creates a builder without rules.
         */
        public Builder()
        {
            super();
        }

        /**
         * Appends a rule, matched after the rules added before it, in a list without terrains.
         *
         * @param neighbors The expected neighbors, in {@code [0, 255]}; the bits outside {@code care} are ignored.
         * @param care The neighbors that matter, in {@code [0, 255]}; {@code 0} matches every cell.
         * @param tile The tile the rule gives, at least {@code 0}; checked against the tileset when the list is
         *            attached to it ({@link Tileset#setAutoTileRules(AutoTileRules)}).
         * @return This builder.
         * @throws IllegalArgumentException If a mask is outside {@code [0, 255]} or the tile is negative; nothing is
         *             added.
         * @throws IllegalStateException If a terrain was declared: every rule of a list of terrains is of a terrain
         *             ({@link #add(int, int, int, int)}); nothing is added.
         */
        public Builder add(int neighbors, int care, int tile)
        {
            draft.addRule(neighbors, care, tile);
            return this;
        }

        /**
         * Appends a rule of a terrain, matched for the cells of that terrain after the rules of the terrain added
         * before it (ADR-0318).
         *
         * @param terrain The terrain whose cells the rule shapes, declared by {@link #terrain(int, int, int)}.
         * @param neighbors The expected neighbors, in {@code [0, 255]}: a bit for each neighbor of a terrain that
         *            {@code terrain} joins, or outside the map; the bits outside {@code care} are ignored.
         * @param care The neighbors that matter, in {@code [0, 255]}; {@code 0} matches every cell of the terrain.
         * @param tile The tile the rule gives, a tile of {@code terrain}.
         * @return This builder.
         * @throws IllegalArgumentException If the terrain is not declared, a mask is outside {@code [0, 255]}, or the
         *             tile is negative or not of the terrain; nothing is added.
         * @since 11.0.0
         */
        public Builder add(int terrain, int neighbors, int care, int tile)
        {
            draft.addRule(terrain, neighbors, care, tile);
            return this;
        }

        /**
         * Puts a range of tiles in a terrain, before any rule or variant (ADR-0318). A terrain is declared by its
         * first range; it may have several, and joins itself.
         *
         * @param terrain The terrain, from {@code 0} to {@link #MAX_TERRAINS} minus {@code 1}.
         * @param firstTile The first tile of the range, at least {@code 0}.
         * @param lastTile The last tile of the range, from {@code firstTile} to {@link TileMap#MAX_TILES} minus
         *            {@code 1}; checked against the tileset when the list is attached to it.
         * @return This builder.
         * @throws IllegalArgumentException If the terrain is outside its range, the range is empty or outside
         *             {@code [0, MAX_TILES)}, or a tile of the range is already of another terrain; nothing is added.
         * @throws IllegalStateException If a rule or a variant was added; nothing is added.
         * @since 11.0.0
         */
        public Builder terrain(int terrain, int firstTile, int lastTile)
        {
            draft.addRange(terrain, firstTile, lastTile);
            return this;
        }

        /**
         * Makes the cells of a terrain count the neighbors of another terrain as their own (ADR-0318): they draw no
         * edge against it. A join goes one way; joining both ways merges the two for their shapes.
         *
         * @param terrain The terrain whose cells are shaped, declared.
         * @param other The terrain it joins, declared.
         * @return This builder.
         * @throws IllegalArgumentException If a terrain is not declared; nothing is added.
         * @since 11.0.0
         */
        public Builder join(int terrain, int other)
        {
            draft.join(terrain, other);
            return this;
        }

        /**
         * Makes a tile a variant of another (ADR-0318): a cell holding the variant is kept where a rule gives the
         * tile, as a cell holding the tile.
         *
         * @param tile The tile, at least {@code 0}, itself no variant.
         * @param variant The variant, at least {@code 0}, another tile, not already a variant, without variants of its
         *            own; in a list of terrains, of the terrain of {@code tile}.
         * @return This builder.
         * @throws IllegalArgumentException If a tile is outside {@code [0, MAX_TILES)}, the two are the same tile,
         *             {@code tile} is a variant, {@code variant} is a variant or has variants, or the two are of
         *             different terrains; nothing is added.
         * @since 11.0.0
         */
        public Builder variant(int tile, int variant)
        {
            draft.addVariant(tile, variant);
            return this;
        }

        /**
         * Returns an immutable list of what was added so far, in its order.
         *
         * @return The rule list; empty if nothing was added.
         */
        public AutoTileRules build()
        {
            return new AutoTileRules(draft);
        }
    }
}
