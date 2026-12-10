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
import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;

/**
 * The translation of a Tiled wang set into the terrain rules of a tileset (REQ-MAP-019, REQ-MAP-018, ADR-0318,
 * ADR-0319).
 *
 * <p>
 * Tiled paints the colors of the corners and edges of the tiles; the engine shapes a cell of a terrain by which of its
 * 8 neighbors it joins. Each color {@code c} is the terrain {@code c - 1}. A tile of one color, with or without
 * positions of no color, is of that terrain. A tile of two colors shows the border between them, drawn in the cells of
 * one of them, the drawer of the pair, whose terrain the tile is; the other color joins the drawer (one way, ADR-0318
 * decision 3), so its cells stay full up to it. The drawer is the color later in the set, unless a tile of the pair
 * could not be shown by its cells while the earlier color's cells show them all (a mixed set drawn the other way): a
 * cell of a terrain shows its color at an edge when the neighbor of that side is joined, and at a corner when the two
 * sides and the diagonal neighbor of the corner are joined, so a corner of its color always has its two edges of its
 * color. Every other position of the cell shows the other color of the terrain: the one color it draws its borders
 * over, or no color. Tiles of one wang id are one tile and its variants, the first one the tile of the rules.
 * </p>
 *
 * <p>
 * The rules of a terrain, in the order of the terrains: one per shape of a cell, the 47 shapes of the masks (the sides,
 * and each corner whose two sides are set) for a corner or a mixed set, the 16 sets of sides for an edge set, each in
 * increasing order of its mask, when a tile of the terrain has the colors of the shape. A cell of a shape without
 * such a tile keeps its tile. Refused, located at the wang id of the tile: a tile of more than two colors, no color
 * counted as one, and a terrain that draws its borders over two colors; the auto-tiling tells a joined neighbor from
 * one that is not, not which terrain it is.
 * </p>
 */
final class TiledWangRules
{
    /** Bits of a color in a packed wang id. */
    private static final int COLOR_BITS = 8;
    /** No other color known for a terrain. */
    private static final int UNKNOWN = -1;
    /** Flag of a pair of colors that share a tile. */
    private static final int PAIR = 1;
    /** Flag of a pair with a tile the cells of its earlier color cannot show. */
    private static final int EARLIER_MISSES = 2;
    /** Flag of a pair with a tile the cells of its later color cannot show. */
    private static final int LATER_MISSES = 4;
    /** Number of colors of a pair. */
    private static final int PAIR_COLORS = 2;

    /** The wang set. */
    private final TiledWangSet set;
    /** The flags of each pair of colors, by earlier then later color. */
    private final int[][] pairs;
    /** The color whose terrain each tile is, {@link TiledWangSet#NONE} for a tile of no terrain. */
    private final int[] owners;
    /** The color each color draws its borders over, {@link #UNKNOWN} when none is known. */
    private final int[] others;
    /** The colors each color joins, one bit per color from bit {@code 0} for color {@code 1}. */
    private final int[] joins;
    /** The first tile of each packed wang id of a terrain, the tile of its rules. */
    private final Map<Long, Integer> bases = new HashMap<>();

    /**
     * Creates the translation of a wang set.
     *
     * @param set The wang set.
     */
    private TiledWangRules(TiledWangSet set)
    {
        super();

        this.set = set;
        final int colors = set.getColorCount() + 1;
        pairs = new int[colors][colors];
        owners = new int[set.getTileCount()];
        others = new int[colors];
        joins = new int[colors];
        Arrays.fill(others, UNKNOWN);
    }

    /**
     * Creates the terrain rules of a wang set.
     *
     * @param set The wang set.
     * @return The rules.
     * @throws DefinitionException If a tile has more than two colors or a terrain draws its borders over two colors.
     */
    static AutoTileRules create(TiledWangSet set)
    {
        final TiledWangRules rules = new TiledWangRules(set);
        for (int tile = 0; tile < set.getTileCount(); tile++)
        {
            rules.readPair(tile);
        }
        for (int tile = 0; tile < set.getTileCount(); tile++)
        {
            rules.readOwner(tile);
        }
        return rules.build();
    }

    /**
     * Returns the colors of a wang id.
     *
     * @param wangId The wang id.
     * @return The colors present, one bit per color from bit {@code 0} for color {@code 1}, {@link TiledWangSet#NONE}
     *         excluded.
     */
    private static int getColors(int[] wangId)
    {
        int colors = 0;
        for (final int color : wangId)
        {
            if (color != TiledWangSet.NONE)
            {
                colors |= 1 << color - 1;
            }
        }
        return colors;
    }

    /**
     * Returns the shape of a mask of neighbors: the mask whose rule gives the tile of a cell.
     *
     * @param mask The mask, in {@code [0, 255]}.
     * @param edges {@code true} for an edge set: the sides only.
     * @return The sides of the mask, and for a set with corners each corner whose two sides are set.
     */
    private static int shape(int mask, boolean edges)
    {
        int shape = mask & TiledWangSet.EDGES;
        if (!edges)
        {
            for (int corner = 1; corner < TiledWangSet.POSITIONS; corner += 2)
            {
                final int sides = 1 << corner - 1 | 1 << (corner + 1) % TiledWangSet.POSITIONS;
                final boolean kept = (mask & sides) == sides;
                if (kept && (mask & 1 << corner) != 0)
                {
                    shape |= 1 << corner;
                }
            }
        }
        return shape;
    }

    /**
     * Returns the neighbors that matter for the rule of a shape.
     *
     * @param shape The shape.
     * @param edges {@code true} for an edge set.
     * @return The sides, and for a set with corners each corner whose two sides the shape has.
     */
    private static int getCare(int shape, boolean edges)
    {
        return shape(shape | TiledWangSet.CORNERS, edges) | TiledWangSet.EDGES;
    }

    /**
     * Returns the later color of a tile of two colors.
     *
     * @param colors The colors of the tile, two bits set.
     * @return The color of the higher bit.
     */
    private static int getLater(int colors)
    {
        return Integer.numberOfTrailingZeros(colors & colors - 1) + 1;
    }

    /**
     * Packs a wang id into a key.
     *
     * @param wangId The wang id.
     * @return The key, one byte per position.
     */
    private static long pack(int[] wangId)
    {
        long key = 0L;
        for (int position = 0; position < TiledWangSet.POSITIONS; position++)
        {
            key |= (long) wangId[position] << COLOR_BITS * position;
        }
        return key;
    }

    /**
     * Records the pair of colors of a tile of two colors, and which of the two can show it.
     *
     * @param tile The tile.
     * @throws DefinitionException If the tile has more than two colors, no color counted as one.
     */
    private void readPair(int tile)
    {
        final int[] wangId = set.getWangId(tile);
        if (wangId != null)
        {
            final int colors = getColors(wangId);
            final int none = hasNone(wangId) ? 1 : 0;
            if (Integer.bitCount(colors) + none > PAIR_COLORS)
            {
                throw set.createError(tile, "Wang tile of more than two colors: tile " + tile);
            }
            if (Integer.bitCount(colors) == PAIR_COLORS)
            {
                final int earlier = Integer.numberOfTrailingZeros(colors) + 1;
                final int later = getLater(colors);
                pairs[earlier][later] |= PAIR;
                pairs[earlier][later] |= isShown(wangId, earlier) ? 0 : EARLIER_MISSES;
                pairs[earlier][later] |= isShown(wangId, later) ? 0 : LATER_MISSES;
            }
        }
    }

    /**
     * Records the terrain of a tile, the other color its terrain draws its borders over and the join of the other
     * color to it.
     *
     * @param tile The tile, after the pairs of every tile were recorded.
     * @throws DefinitionException If the terrain of the tile draws its borders over another color for another tile.
     */
    private void readOwner(int tile)
    {
        final int[] wangId = set.getWangId(tile);
        final int colors = wangId == null ? 0 : getColors(wangId);
        if (Integer.bitCount(colors) == PAIR_COLORS)
        {
            final int earlier = Integer.numberOfTrailingZeros(colors) + 1;
            final int later = getLater(colors);
            final int owner = getDrawer(earlier, later);
            final int other = owner == later ? earlier : later;
            joins[other] |= 1 << owner - 1;
            owners[tile] = owner;
            setOther(tile, owner, other);
        }
        else if (colors != 0)
        {
            final int owner = Integer.numberOfTrailingZeros(colors) + 1;
            owners[tile] = owner;
            setOther(tile, owner, hasNone(wangId) ? TiledWangSet.NONE : UNKNOWN);
        }
    }

    /**
     * Returns the color that draws the border between two colors: the later one, unless a tile of the pair cannot be
     * shown by its cells while the cells of the earlier one show them all.
     *
     * @param earlier The earlier color of the pair.
     * @param later The later color of the pair.
     * @return The color whose cells show the tiles of the pair.
     */
    private int getDrawer(int earlier, int later)
    {
        final int flags = pairs[earlier][later];
        final boolean earlierDraws = (flags & LATER_MISSES) != 0 && (flags & EARLIER_MISSES) == 0;
        return earlierDraws ? earlier : later;
    }

    /**
     * Records the color a color draws its borders over.
     *
     * @param tile The tile that shows it, for the message.
     * @param color The color.
     * @param other The color it draws its borders over in the tile, {@link #UNKNOWN} for a tile of the color alone.
     * @throws DefinitionException If the color draws its borders over another color in another tile.
     */
    private void setOther(int tile, int color, int other)
    {
        if (other != UNKNOWN)
        {
            if (others[color] != UNKNOWN && others[color] != other)
            {
                throw set.createError(tile,
                                      "Wang color "
                                            + set.describe(color)
                                            + " draws its borders over two colors: "
                                            + set.describe(others[color])
                                            + " and "
                                            + set.describe(other)
                                            + " (tile "
                                            + tile
                                            + ')');
            }
            others[color] = other;
        }
    }

    /**
     * Tells whether a wang id has a position of no color among the positions the set uses.
     *
     * @param wangId The wang id.
     * @return {@code true} if a used position has no color.
     */
    private boolean hasNone(int[] wangId)
    {
        boolean none = false;
        for (int position = 0; position < TiledWangSet.POSITIONS; position++)
        {
            final boolean used = (set.getPositions() & 1 << position) != 0;
            none |= used && wangId[position] == TiledWangSet.NONE;
        }
        return none;
    }

    /**
     * Tells whether the cells of a color can show a wang id: in a mixed set, each corner of that color has its two
     * edges of that color; in a corner or an edge set, always.
     *
     * @param wangId The wang id.
     * @param color The color.
     * @return {@code true} if a cell of the color shows the wang id for some neighbors.
     */
    private boolean isShown(int[] wangId, int color)
    {
        boolean shown = true;
        if (set.getPositions() == AutoTileRules.ALL)
        {
            for (int corner = 1; corner < TiledWangSet.POSITIONS; corner += 2)
            {
                final boolean edges = wangId[corner - 1] == color
                                      && wangId[(corner + 1) % TiledWangSet.POSITIONS] == color;
                shown &= wangId[corner] != color || edges;
            }
        }
        return shown;
    }

    /**
     * Builds the rules: the tiles of each terrain, the joins, the variants, then the rules of each terrain.
     *
     * @return The rules.
     */
    private AutoTileRules build()
    {
        final AutoTileRules.Builder builder = new AutoTileRules.Builder();
        int first = 0;
        for (int tile = 1; tile <= owners.length; tile++)
        {
            if (tile == owners.length || owners[tile] != owners[first])
            {
                if (owners[first] != TiledWangSet.NONE)
                {
                    builder.terrain(owners[first] - 1, first, tile - 1);
                }
                first = tile;
            }
        }
        for (int color = 1; color < joins.length; color++)
        {
            addJoins(builder, color);
        }
        for (int tile = 0; tile < owners.length; tile++)
        {
            if (owners[tile] != TiledWangSet.NONE)
            {
                addBase(builder, tile);
            }
        }
        for (int color = 1; color < others.length; color++)
        {
            addRules(builder, color);
        }
        return builder.build();
    }

    /**
     * Adds the joins of a color whose terrain has tiles to the terrains of tiles.
     *
     * @param builder The builder, the terrains declared.
     * @param color The color.
     */
    private void addJoins(AutoTileRules.Builder builder, int color)
    {
        final boolean declared = hasTiles(color);
        for (int other = 1; declared && other < joins.length; other++)
        {
            if ((joins[color] & 1 << other - 1) != 0 && hasTiles(other))
            {
                builder.join(color - 1, other - 1);
            }
        }
    }

    /**
     * Records a tile as the tile of its wang id, or as a variant of the tile recorded before it for that wang id.
     *
     * @param builder The builder, the terrains declared.
     * @param tile The tile, of a terrain.
     */
    private void addBase(AutoTileRules.Builder builder, int tile)
    {
        final Long key = Long.valueOf(pack(set.getWangId(tile)));
        final Integer base = bases.get(key);
        if (base == null)
        {
            bases.put(key, Integer.valueOf(tile));
        }
        else
        {
            builder.variant(base.intValue(), tile);
        }
    }

    /**
     * Adds the rules of the terrain of a color: one per shape whose colors a tile of the terrain has.
     *
     * @param builder The builder, the terrains declared.
     * @param color The color.
     */
    private void addRules(AutoTileRules.Builder builder, int color)
    {
        final boolean edges = set.getPositions() == TiledWangSet.EDGES;
        for (int mask = 0; mask <= AutoTileRules.ALL; mask++)
        {
            final Integer tile = shape(mask, edges) == mask ? bases.get(Long.valueOf(getKey(color, mask))) : null;
            if (tile != null && owners[tile.intValue()] == color)
            {
                builder.add(color - 1, mask, getCare(mask, edges), tile.intValue());
            }
        }
    }

    /**
     * Returns the packed wang id a cell of a color shows for a shape.
     *
     * @param color The color.
     * @param shape The shape.
     * @return The key: at each position the set uses, the color where the shape has the bit, the other color of the
     *         color elsewhere; {@code -1} if a position needs an other color and none is known.
     */
    private long getKey(int color, int shape)
    {
        long key = 0L;
        for (int position = 0; position < TiledWangSet.POSITIONS; position++)
        {
            final int bit = 1 << position;
            final int shown = (shape & bit) == 0 ? others[color] : color;
            if ((set.getPositions() & bit) != 0)
            {
                if (shown == UNKNOWN)
                {
                    return UNKNOWN;
                }
                key |= (long) shown << COLOR_BITS * position;
            }
        }
        return key;
    }

    /**
     * Tells whether the terrain of a color has tiles.
     *
     * @param color The color.
     * @return {@code true} if a tile is of its terrain.
     */
    private boolean hasTiles(int color)
    {
        boolean found = false;
        for (int tile = 0; tile < owners.length && !found; tile++)
        {
            found = owners[tile] == color;
        }
        return found;
    }
}
