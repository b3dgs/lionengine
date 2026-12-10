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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The shapes of the dirt of the ground (ADR-0314): a cell of dirt (mud, a puddle or peat) takes the shape of its 8
 * neighbours that are dirt, under the water or outside the map, the grass of the others growing over its edge. The
 * rules are the auto-tiling rules of the tileset of the ground ({@code levels/ground.autotile}, REQ-MAP-016, ADR-0275),
 * read with {@link AutoTileRules#match(int)}: the engine's auto-tiling counts every neighbour that is not empty, and
 * every cell of the ground is filled, so the game reads the rules over the mask of the dirt instead of auto-tiling the
 * layer. The rules give the 47 shapes of the mud from {@value #MUD_EDGE}; the peat takes the same shape from
 * {@value #PEAT_EDGE}; a cell of the full shape keeps its own tile (its variant), the plain tile of its dirt when it
 * held a shape. The asset script writes the drawn maps already shaped by the same rule, so shaping them again changes
 * nothing; the random map is shaped once written. No allocation.
 */
final class Dirt
{
    /** The first tile of the shapes of the mud, the shape of rank {@code 0}. */
    static final int MUD_EDGE = 32;
    /** The first tile of the shapes of the peat. */
    static final int PEAT_EDGE = 80;
    /** The plain peat. */
    static final int PEAT = 8;
    /** The rank of the full shape: every neighbour is dirt. */
    static final int FULL = Level.SHAPES - 1;
    /** The last plain mud. */
    private static final int MUD_LAST = 7;
    /** The last plain peat. */
    private static final int PEAT_LAST = 9;
    /** The first puddle, mud with water. */
    private static final int PUDDLE = 14;
    /** The last puddle. */
    private static final int PUDDLE_LAST = 15;
    /** Not dirt. */
    private static final int NONE = -1;
    /** Horizontal offset of each neighbour, by bit of the mask: north, then clockwise. */
    private static final int[] NEIGHBOUR_X =
    {
        0, 1, 1, 1, 0, -1, -1, -1
    };
    /** Vertical offset of each neighbour, by bit of the mask: north, then clockwise. */
    private static final int[] NEIGHBOUR_Y =
    {
        1, 1, 0, -1, -1, -1, 0, 1
    };

    /**
     * Gives each cell of dirt of a ground its shape.
     *
     * @param ground The layer of the ground, its tileset holding the rules of the dirt; nothing changes without rules.
     * @param water The layer of the water, of the same size.
     */
    static void shape(TileMap ground, TileMap water)
    {
        final AutoTileRules rules = ground.getTileset().getAutoTileRules();
        if (rules.size() > 0)
        {
            for (int y = 0; y < ground.getHeight(); y++)
            {
                for (int x = 0; x < ground.getWidth(); x++)
                {
                    shape(ground, water, rules, x, y);
                }
            }
        }
    }

    /**
     * Gives a cell its shape if it is dirt.
     *
     * @param ground The layer of the ground.
     * @param water The layer of the water.
     * @param rules The rules of the dirt.
     * @param x The column.
     * @param y The row.
     */
    private static void shape(TileMap ground, TileMap water, AutoTileRules rules, int x, int y)
    {
        final int tile = ground.isEmpty(x, y) ? NONE : ground.get(x, y);
        final int family = getFamily(tile);
        if (family != NONE)
        {
            final int matched = rules.match(getMask(ground, water, x, y));
            final int shaped = matched == AutoTileRules.NO_MATCH ? tile : getShaped(tile, family, matched - MUD_EDGE);
            if (shaped != tile)
            {
                ground.set(x, y, shaped);
            }
        }
    }

    /**
     * Returns the tile of a cell of dirt of a shape.
     *
     * @param tile The tile of the cell.
     * @param family Its dirt, {@link Level#MUD} or {@link #PEAT}.
     * @param rank The rank of its shape.
     * @return The tile of the shape of its dirt; for the full shape, its tile, or the plain tile of its dirt when it
     *         held a shape.
     */
    private static int getShaped(int tile, int family, int rank)
    {
        final int shaped;
        if (rank == FULL)
        {
            shaped = isShape(tile) ? family : tile;
        }
        else
        {
            shaped = (family == PEAT ? PEAT_EDGE : MUD_EDGE) + rank;
        }
        return shaped;
    }

    /**
     * Returns the mask of the dirt around a cell: a bit for each neighbour, north then clockwise, set when it is dirt,
     * under the water or outside the map.
     *
     * @param ground The layer of the ground.
     * @param water The layer of the water.
     * @param x The column.
     * @param y The row.
     * @return The mask.
     */
    static int getMask(TileMap ground, TileMap water, int x, int y)
    {
        int mask = 0;
        for (int bit = 0; bit < NEIGHBOUR_X.length; bit++)
        {
            if (isDirtLike(ground, water, x + NEIGHBOUR_X[bit], y + NEIGHBOUR_Y[bit]))
            {
                mask |= 1 << bit;
            }
        }
        return mask;
    }

    /**
     * Tells whether a neighbour counts as dirt: dirt, under the water or outside the map.
     *
     * @param ground The layer of the ground.
     * @param water The layer of the water.
     * @param x The column.
     * @param y The row.
     * @return {@code true} if it counts.
     */
    private static boolean isDirtLike(TileMap ground, TileMap water, int x, int y)
    {
        final boolean outside = x < 0 || y < 0 || x >= ground.getWidth() || y >= ground.getHeight();
        return outside || !water.isEmpty(x, y) || !ground.isEmpty(x, y) && getFamily(ground.get(x, y)) != NONE;
    }

    /**
     * Returns the dirt of a tile of the ground.
     *
     * @param tile The tile.
     * @return {@link Level#MUD} for the mud and the puddles, {@link #PEAT} for the peat, plain or of a shape;
     *         {@code -1} for another ground.
     */
    static int getFamily(int tile)
    {
        final int family;
        if (isIn(tile, Level.MUD, MUD_LAST) || isIn(tile, PUDDLE, PUDDLE_LAST) || isMudShape(tile))
        {
            family = Level.MUD;
        }
        else if (isIn(tile, PEAT, PEAT_LAST) || isIn(tile, PEAT_EDGE, PEAT_EDGE + FULL))
        {
            family = PEAT;
        }
        else
        {
            family = NONE;
        }
        return family;
    }

    /**
     * Tells whether a tile lies in a range.
     *
     * @param tile The tile.
     * @param first The first tile of the range.
     * @param last The last tile of the range.
     * @return {@code true} if in it.
     */
    private static boolean isIn(int tile, int first, int last)
    {
        return tile >= first && tile <= last;
    }

    /**
     * Tells whether a tile is a shape of the mud.
     *
     * @param tile The tile.
     * @return {@code true} for a shape of the mud.
     */
    private static boolean isMudShape(int tile)
    {
        return isIn(tile, MUD_EDGE, MUD_EDGE + FULL);
    }

    /**
     * Tells whether a tile is a shape of the mud or of the peat.
     *
     * @param tile The tile.
     * @return {@code true} for a shape.
     */
    static boolean isShape(int tile)
    {
        return isMudShape(tile) || isIn(tile, PEAT_EDGE, PEAT_EDGE + FULL);
    }

    /**
     * Private constructor.
     */
    private Dirt()
    {
        throw new UnsupportedOperationException();
    }
}
