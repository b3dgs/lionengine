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

import com.b3dgs.lionengine.tilemap.TileChangedListener;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The wood of the trees of a match (ADR-0272, "Economy"): {@value #WOOD} wood in each tree of the {@code forest}
 * layer at the start, kept by cell.
 *
 * <p>
 * A stroke takes one wood. A felled tree (wood {@code 0}) is destroyed in the {@code forest} layer
 * ({@link TileMap#destroy(int, int)}: its 8 neighbours take their new shapes from the rules of the layer,
 * ADR-0089), leaves a stump in the {@code ground} layer and opens its cell: the listener of the layer
 * ({@link TileChangedListener}) empties the cell of the passability, so that every change of the forest, from the rules
 * or from a distant world, reaches the paths the same way. The listener is set on the layer when the match is made
 * and removed by {@link #close()}.
 * </p>
 */
final class Woods implements TileChangedListener
{
    /** Wood in a tree at the start. */
    static final int WOOD = 40;
    /** The first of the two stump tiles of the ground (ADR-0283 decision 4, the free row of the tileset). */
    static final int STUMP = 16;
    /** Number of stump tiles. */
    static final int STUMPS = 2;

    /** The wood of each cell, row by row from the bottom. */
    private final int[] amounts;
    /** The forest layer. */
    private final TileMap forest;
    /** The ground layer. */
    private final TileMap groundLayer;
    /** The passability. */
    private final Ground ground;
    /** The trees at the start. */
    private final int count;
    /** The trees with wood. */
    private int standing;

    /**
     * Reads the trees of a level.
     *
     * @param level The level.
     * @param ground The passability.
     */
    private Woods(Level level, Ground ground)
    {
        this.ground = ground;
        forest = level.getMap(Level.FOREST_LAYER);
        groundLayer = level.getMap(Level.GROUND_LAYER);
        amounts = new int[Level.SIZE * Level.SIZE];
        int trees = 0;
        for (int y = 0; y < Level.SIZE; y++)
        {
            for (int x = 0; x < Level.SIZE; x++)
            {
                if (!forest.isEmpty(x, y))
                {
                    amounts[y * Level.SIZE + x] = WOOD;
                    trees++;
                }
            }
        }
        count = trees;
        standing = trees;
    }

    /**
     * Reads the trees of a level and listens to its forest layer.
     *
     * @param level The level.
     * @param ground The passability.
     * @return The woods.
     */
    static Woods create(Level level, Ground ground)
    {
        final Woods woods = new Woods(level, ground);
        level.getMap(Level.FOREST_LAYER).setTileChangedListener(woods);
        return woods;
    }

    /**
     * Tells whether a cell holds a tree with wood.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if a tree with wood.
     */
    boolean isTree(int x, int y)
    {
        return ground.isInside(x, y) && amounts[y * Level.SIZE + x] > 0;
    }

    /**
     * Returns the wood of a cell.
     *
     * @param x The column, inside the map.
     * @param y The row, inside the map.
     * @return The wood, {@code 0} without a tree.
     */
    int getWood(int x, int y)
    {
        return amounts[y * Level.SIZE + x];
    }

    /**
     * Takes one wood from a tree; the last one fells it.
     *
     * @param x The column of a tree with wood.
     * @param y The row of a tree with wood.
     * @return {@code true} if the tree was felled.
     */
    boolean take(int x, int y)
    {
        final int cell = y * Level.SIZE + x;
        amounts[cell]--;
        final boolean felled = amounts[cell] == 0;
        if (felled)
        {
            fell(x, y);
        }
        return felled;
    }

    /**
     * Fells a tree: destroyed in the forest layer, a stump in the ground layer.
     *
     * @param x The column.
     * @param y The row.
     */
    private void fell(int x, int y)
    {
        amounts[y * Level.SIZE + x] = 0;
        standing--;
        forest.destroy(x, y);
        groundLayer.set(x, y, STUMP + Math.floorMod(x + y, STUMPS));
    }

    /**
     * Returns the number of trees at the start.
     *
     * @return The count.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the number of trees with wood.
     *
     * @return The count.
     */
    int getStanding()
    {
        return standing;
    }

    /**
     * Stops listening to the forest layer.
     */
    void close()
    {
        forest.setTileChangedListener(null);
    }

    @Override
    public void onTileChanged(int tx, int ty, int oldTile, int newTile)
    {
        if (newTile == TileMap.EMPTY)
        {
            final int cell = ty * Level.SIZE + tx;
            if (amounts[cell] > 0)
            {
                amounts[cell] = 0;
                standing--;
            }
            ground.fill(tx, ty, false);
        }
    }
}
